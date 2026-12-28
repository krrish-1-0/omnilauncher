package com.omnilauncher.app.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.omnilauncher.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schema for `version.json` hosted in your GitHub repository.
 * Required fields:
 * - `latest_version`: integer Android versionCode (e.g. 8)
 * - `apk_url`: direct HTTPS download link to your GitHub Releases `.apk` asset
 * Optional fields:
 * - `version_name`: human-readable version label (e.g. "7.1.0")
 * - `changelog`: release notes shown in the Update Available dialog
 */
@Serializable
data class UpdateManifest(
    @SerialName("latest_version") val latestVersion: Int,
    @SerialName("apk_url") val apkUrl: String,
    @SerialName("version_name") val versionName: String = "",
    @SerialName("changelog") val changelog: String = ""
) {
    val displayVersion: String
        get() = versionName.takeIf { it.isNotBlank() } ?: "v$latestVersion"
}

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersionName: String, val currentVersionCode: Int) : UpdateUiState
    data class Available(val manifest: UpdateManifest) : UpdateUiState
    data class Downloading(val manifest: UpdateManifest, val progressPercent: Int?) : UpdateUiState
    data class NeedsInstallPermission(val manifest: UpdateManifest, val apkFile: File) : UpdateUiState
    data class ReadyToInstall(val manifest: UpdateManifest, val apkFile: File) : UpdateUiState
    data class Error(val message: String, val manifest: UpdateManifest? = null) : UpdateUiState
}

/**
 * Free GitHub Releases self-updater for OmniLauncher.
 *
 * Flow:
 * 1. Fetches `version.json` from `BuildConfig.UPDATE_MANIFEST_URL` (set via `OMNI_UPDATE_MANIFEST_URL` in gradle.properties).
 * 2. Compares `latest_version` against `BuildConfig.VERSION_CODE`.
 * 3. Streams the APK from `apk_url` into `cacheDir/updates/`.
 * 4. Triggers Android's package installer via `FileProvider` + `Intent.ACTION_VIEW`.
 */
@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastAutoCheckMs = 0L

    suspend fun checkForUpdate(manual: Boolean = false) {
        if (!manual) {
            val currentState = _uiState.value
            if (currentState !is UpdateUiState.Idle && currentState !is UpdateUiState.UpToDate) return
            val now = System.currentTimeMillis()
            if (lastAutoCheckMs != 0L && (now - lastAutoCheckMs) < AUTO_CHECK_INTERVAL_MS) return
        }
        val manifestUrl = BuildConfig.UPDATE_MANIFEST_URL.trim()

        if (!isConfiguredManifestUrl(manifestUrl)) {
            if (manual) {
                _uiState.value = UpdateUiState.Error(
                    "Update URL is not set yet. Add OMNI_UPDATE_MANIFEST_URL in gradle.properties pointing to your GitHub raw version.json file."
                )
            }
            return
        }

        lastAutoCheckMs = System.currentTimeMillis()
        if (manual) {
            _uiState.value = UpdateUiState.Checking
        }

        val result = withContext(Dispatchers.IO) {
            runCatching {
                val rawJson = fetchText(manifestUrl)
                parseManifestJson(rawJson)
                    ?: error("Invalid version.json format or missing HTTPS apk_url.")
            }
        }

        result.onSuccess { manifest ->
            if (isUpdateAvailable(manifest, BuildConfig.VERSION_CODE)) {
                _uiState.value = UpdateUiState.Available(manifest)
            } else if (manual) {
                _uiState.value = UpdateUiState.UpToDate(
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE
                )
            }
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
            if (manual) {
                _uiState.value = UpdateUiState.Error(
                    message = throwable.message?.takeIf { it.isNotBlank() }
                        ?: "Could not check for updates. Check your internet connection."
                )
            }
        }
    }

    suspend fun downloadAndInstall(manifest: UpdateManifest) {
        if (!isValidHttpsUrl(manifest.apkUrl)) {
            _uiState.value = UpdateUiState.Error(
                message = "Invalid APK link in version.json (must use HTTPS).",
                manifest = manifest
            )
            return
        }

        _uiState.value = UpdateUiState.Downloading(manifest, progressPercent = 0)

        val downloadResult = withContext(Dispatchers.IO) {
            runCatching {
                val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply {
                    if (!exists()) mkdirs()
                }
                updatesDir.listFiles()?.forEach { old ->
                    if (old.isFile && old.name.endsWith(".apk")) old.delete()
                }

                val targetFile = File(updatesDir, "omnilauncher-v${manifest.latestVersion}.apk")
                downloadFileWithProgress(manifest.apkUrl, targetFile) { percent ->
                    _uiState.value = UpdateUiState.Downloading(manifest, progressPercent = percent)
                }
                targetFile
            }
        }

        downloadResult.onSuccess { apkFile ->
            if (!context.packageManager.canRequestPackageInstalls()) {
                _uiState.value = UpdateUiState.NeedsInstallPermission(manifest, apkFile)
            } else {
                _uiState.value = UpdateUiState.ReadyToInstall(manifest, apkFile)
                triggerInstall(apkFile, manifest)
            }
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
            _uiState.value = UpdateUiState.Error(
                message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Failed to download APK.",
                manifest = manifest
            )
        }
    }

    fun triggerInstall(apkFile: File, manifest: UpdateManifest? = null) {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            _uiState.value = UpdateUiState.Error("Downloaded APK file is missing.", manifest)
            return
        }

        if (!context.packageManager.canRequestPackageInstalls()) {
            if (manifest != null) {
                _uiState.value = UpdateUiState.NeedsInstallPermission(manifest, apkFile)
            }
            openInstallPermissionSettings()
            return
        }

        runCatching {
            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }.onFailure { throwable ->
            _uiState.value = UpdateUiState.Error(
                message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Could not open Android package installer.",
                manifest = manifest
            )
        }
    }

    fun openInstallPermissionSettings() {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun dismiss() {
        _uiState.value = UpdateUiState.Idle
    }

    private fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "OmniLauncher/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "*/*")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    error("Redirect response ($code) without Location header.")
                }
                val resolved = URL(URL(currentUrl), location).toString()
                if (!isValidHttpsUrl(resolved)) {
                    error("Blocked non-HTTPS redirect target.")
                }
                currentUrl = resolved
            } else if (code in 200..299) {
                return connection
            } else {
                connection.disconnect()
                error("Server returned HTTP $code.")
            }
        }
        error("Too many redirects while fetching update.")
    }

    private fun fetchText(url: String): String {
        val separator = if ('?' in url) '&' else '?'
        val cacheBustedUrl = "$url${separator}t=${System.currentTimeMillis()}"
        val connection = openFollowingRedirects(cacheBustedUrl)
        return try {
            val buffer = ByteArray(8 * 1024)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            connection.inputStream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > MAX_MANIFEST_BYTES) error("Update manifest exceeded size limit.")
                    out.write(buffer, 0, read)
                }
            }
            out.toString(Charsets.UTF_8.name())
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadFileWithProgress(
        url: String,
        targetFile: File,
        onProgress: (Int?) -> Unit
    ) {
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        val connection = openFollowingRedirects(url)
        try {
            val totalBytes = connection.contentLengthLong
            if (totalBytes > MAX_APK_BYTES) {
                error("APK exceeds maximum allowed size.")
            }
            var downloadedBytes = 0L
            var lastReportedPct = -1
            val buffer = ByteArray(16 * 1024)
            val header = ByteArray(4)
            var headerFilled = 0

            connection.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        if (headerFilled < header.size) {
                            val copyLen = minOf(read, header.size - headerFilled)
                            System.arraycopy(buffer, 0, header, headerFilled, copyLen)
                            headerFilled += copyLen
                        }
                        downloadedBytes += read
                        if (downloadedBytes > MAX_APK_BYTES) {
                            error("APK download exceeded maximum allowed size.")
                        }
                        output.write(buffer, 0, read)
                        if (totalBytes > 0L) {
                            val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct)
                            }
                        } else if (lastReportedPct == -1) {
                            lastReportedPct = 0
                            onProgress(null)
                        }
                    }
                    output.flush()
                }
            }

            if (downloadedBytes == 0L || headerFilled < 4 || !hasApkZipHeader(header)) {
                tmpFile.delete()
                error("Downloaded file is not a valid APK archive.")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
        } catch (t: Throwable) {
            tmpFile.delete()
            throw t
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val UPDATES_SUBDIR = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_REDIRECTS = 5
        private const val MAX_MANIFEST_BYTES = 512 * 1024
        private const val MAX_APK_BYTES = 150L * 1024L * 1024L
        private const val AUTO_CHECK_INTERVAL_MS = 30L * 60L * 1000L
        private const val HTTPS_PREFIX = "https://"

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun isConfiguredManifestUrl(url: String): Boolean {
            return isValidHttpsUrl(url)
        }

        fun isValidHttpsUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (!trimmed.startsWith(HTTPS_PREFIX, ignoreCase = true) || trimmed.length <= HTTPS_PREFIX.length) {
                return false
            }
            return runCatching {
                val parsed = URL(trimmed)
                parsed.protocol.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
            }.getOrDefault(false)
        }

        fun hasApkZipHeader(bytes: ByteArray): Boolean {
            return bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte() &&
                bytes[2] == 0x03.toByte() &&
                bytes[3] == 0x04.toByte()
        }

        fun parseManifestJson(rawJson: String): UpdateManifest? {
            return runCatching {
                val parsed = json.decodeFromString<UpdateManifest>(rawJson.trim())
                if (parsed.latestVersion <= 0 || !isValidHttpsUrl(parsed.apkUrl)) null else parsed
            }.getOrNull()
        }

        fun isUpdateAvailable(manifest: UpdateManifest, currentVersionCode: Int): Boolean {
            return manifest.latestVersion > currentVersionCode
        }
    }
}
