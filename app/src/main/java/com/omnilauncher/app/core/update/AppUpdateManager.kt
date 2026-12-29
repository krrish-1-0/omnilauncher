package com.omnilauncher.app.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schema for `version.json` hosted in GitHub repository.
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
    data class Available(
        val manifest: UpdateManifest,
        val cachedApkFile: File? = null
    ) : UpdateUiState
    data class Downloading(
        val manifest: UpdateManifest,
        val progressPercent: Int?,
        val downloadedMb: Float = 0f,
        val totalMb: Float = 0f
    ) : UpdateUiState
    data class Installing(
        val manifest: UpdateManifest,
        val apkFile: File
    ) : UpdateUiState
    data class NeedsInstallPermission(val manifest: UpdateManifest, val apkFile: File) : UpdateUiState
    data class ReadyToInstall(val manifest: UpdateManifest, val apkFile: File) : UpdateUiState
    data class Error(
        val message: String,
        val manifest: UpdateManifest? = null,
        val cachedApkFile: File? = null
    ) : UpdateUiState
}

/**
 * Direct in-app GitHub Releases self-updater for Loom Launcher.
 *
 * Key guarantees:
 * 1. Persistent APK cache in `filesDir/updates/loom-v<versionCode>.apk` — never redownloads an
 *    already verified APK when retrying or resuming after granting install permission.
 * 2. Uses Android's modern `PackageInstaller.Session` API for direct in-app installation with
 *    exact OS status reporting (`UpdateInstallReceiver`), plus automatic fallback to FileProvider
 *    `ACTION_VIEW` if needed.
 * 3. Automatically resumes installation in `onResumeHost()` the moment the user enables
 *    "Allow from this source" and returns to Loom.
 */
@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastAutoCheckMs = 0L

    @Volatile
    private var activeInstallManifest: UpdateManifest? = null

    @Volatile
    private var activeInstallFile: File? = null

    init {
        activeInstance = this
        // Clean up APKs for versions <= currently running build so storage stays tidy
        cleanupInstalledApks()
    }

    private fun updatesDirectory(): File =
        File(context.filesDir, UPDATES_SUBDIR).apply { if (!exists()) mkdirs() }

    private fun apkFileForVersion(versionCode: Int): File =
        File(updatesDirectory(), "loom-v$versionCode.apk")

    private fun cleanupInstalledApks() {
        runCatching {
            updatesDirectory().listFiles()?.forEach { f ->
                if (!f.isFile) return@forEach
                val match = Regex("""^(?:loom|omnilauncher)-v(\d+)\.apk$""").find(f.name)
                val ver = match?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (ver != null && ver <= BuildConfig.VERSION_CODE) {
                    f.delete()
                }
            }
            // Also purge any stale legacy cacheDir/updates files
            File(context.cacheDir, UPDATES_SUBDIR).listFiles()?.forEach { it.delete() }
        }
    }

    /**
     * Returns the already-downloaded APK for [manifest] if it exists on disk, has a valid ZIP header,
     * and Android's PackageManager confirms its package name & versionCode match [manifest].
     * Guarantees ZERO redownload on retry or permission resume.
     */
    fun getVerifiedCachedApk(manifest: UpdateManifest): File? {
        val candidate = apkFileForVersion(manifest.latestVersion)
        if (!candidate.exists() || candidate.length() < MIN_VALID_APK_BYTES) return null

        val headerOk = runCatching {
            FileInputStream(candidate).use { fis ->
                val buf = ByteArray(4)
                fis.read(buf) == 4 && hasApkZipHeader(buf)
            }
        }.getOrDefault(false)
        if (!headerOk) {
            candidate.delete()
            return null
        }

        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    candidate.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(candidate.absolutePath, 0)
            }
        }.getOrNull() ?: return null

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }

        if (archiveInfo.packageName != context.packageName || archiveVersionCode < manifest.latestVersion.toLong()) {
            candidate.delete()
            return null
        }
        return candidate
    }

    /**
     * Called from [com.omnilauncher.app.MainActivity.onResume].
     * If the user just enabled "Allow from this source" in Android Settings, automatically
     * resumes the in-app install without needing another tap or redownload.
     */
    fun onResumeHost() {
        val current = _uiState.value
        if (current is UpdateUiState.NeedsInstallPermission && context.packageManager.canRequestPackageInstalls()) {
            triggerInstall(current.apkFile, current.manifest)
        }
    }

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
                    "Update URL is not configured yet."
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
                val cached = withContext(Dispatchers.IO) { getVerifiedCachedApk(manifest) }
                _uiState.value = UpdateUiState.Available(manifest, cachedApkFile = cached)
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
        // 1. Check persistent verified cache FIRST — zero redownload!
        val cachedApk = withContext(Dispatchers.IO) { getVerifiedCachedApk(manifest) }
        if (cachedApk != null) {
            proceedToInstall(cachedApk, manifest)
            return
        }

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
                val targetFile = apkFileForVersion(manifest.latestVersion)
                downloadFileWithProgress(manifest.apkUrl, targetFile) { percent, dlMb, totMb ->
                    _uiState.value = UpdateUiState.Downloading(
                        manifest = manifest,
                        progressPercent = percent,
                        downloadedMb = dlMb,
                        totalMb = totMb
                    )
                }
                // Verify downloaded APK integrity before invoking installer
                getVerifiedCachedApk(manifest)
                    ?: error("Downloaded APK could not be verified. Please try again.")
            }
        }

        downloadResult.onSuccess { apkFile ->
            proceedToInstall(apkFile, manifest)
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
            _uiState.value = UpdateUiState.Error(
                message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Failed to download APK.",
                manifest = manifest
            )
        }
    }

    private fun proceedToInstall(apkFile: File, manifest: UpdateManifest) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            _uiState.value = UpdateUiState.NeedsInstallPermission(manifest, apkFile)
        } else {
            triggerInstall(apkFile, manifest)
        }
    }

    /**
     * Installs [apkFile] directly in-app using Android's [PackageInstaller.Session] API.
     * Falls back seamlessly to FileProvider `ACTION_VIEW` if PackageInstaller fails to open.
     */
    fun triggerInstall(apkFile: File, manifest: UpdateManifest? = null) {
        if (!apkFile.exists() || apkFile.length() < MIN_VALID_APK_BYTES) {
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

        activeInstallManifest = manifest
        activeInstallFile = apkFile
        if (manifest != null) {
            _uiState.value = UpdateUiState.Installing(manifest, apkFile)
        }

        val sessionResult = runCatching {
            installViaPackageInstallerSession(apkFile)
        }
        if (sessionResult.isFailure) {
            // Automatic fallback to FileProvider system installer (still zero redownload)
            triggerLegacySystemInstaller(apkFile, manifest)
        }
    }

    private fun installViaPackageInstallerSession(apkFile: File) {
        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = packageInstaller.createSession(params)
        val session = packageInstaller.openSession(sessionId)
        try {
            session.openWrite("loom_update.apk", 0, apkFile.length()).use { out ->
                FileInputStream(apkFile).use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                    }
                }
                session.fsync(out)
            }

            val callbackIntent = Intent(context, UpdateInstallReceiver::class.java).apply {
                action = UpdateInstallReceiver.ACTION_INSTALL_RESULT
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
            session.commit(pendingIntent.intentSender)
        } catch (t: Throwable) {
            runCatching { session.abandon() }
            throw t
        } finally {
            runCatching { session.close() }
        }
    }

    fun triggerLegacySystemInstaller(apkFile: File, manifest: UpdateManifest? = null) {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            _uiState.value = UpdateUiState.Error("Downloaded APK file is missing.", manifest)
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
            if (manifest != null) {
                _uiState.value = UpdateUiState.ReadyToInstall(manifest, apkFile)
            }
            context.startActivity(installIntent)
        }.onFailure { throwable ->
            _uiState.value = UpdateUiState.Error(
                message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Could not open Android package installer.",
                manifest = manifest,
                cachedApkFile = apkFile
            )
        }
    }

    private fun handleSessionResult(status: Int, rawMessage: String) {
        val manifest = activeInstallManifest
        val apkFile = activeInstallFile
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> {
                _uiState.value = UpdateUiState.Idle
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                if (manifest != null && apkFile != null && apkFile.exists()) {
                    _uiState.value = UpdateUiState.ReadyToInstall(manifest, apkFile)
                } else {
                    _uiState.value = UpdateUiState.Error(
                        message = "Installation was cancelled. Tap Install APK to try again (no redownload needed).",
                        manifest = manifest,
                        cachedApkFile = apkFile
                    )
                }
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                _uiState.value = UpdateUiState.Error(
                    message = "App signature conflict with the currently installed build. Uninstall the older test build once, then install this release (all future updates will upgrade seamlessly).",
                    manifest = manifest,
                    cachedApkFile = apkFile
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                _uiState.value = UpdateUiState.Error(
                    message = "Not enough free storage space to install the update.",
                    manifest = manifest,
                    cachedApkFile = apkFile
                )
            }

            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                if (manifest != null && apkFile != null && apkFile.exists()) {
                    // Fallback to system installer intent if OEM blocked direct session commit
                    triggerLegacySystemInstaller(apkFile, manifest)
                } else {
                    _uiState.value = UpdateUiState.Error(
                        message = "Android blocked the direct install. Enable 'Allow from this source' for Loom and tap Install APK.",
                        manifest = manifest,
                        cachedApkFile = apkFile
                    )
                }
            }

            else -> {
                val detail = rawMessage.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                _uiState.value = UpdateUiState.Error(
                    message = "Install did not complete$detail. Tap Install APK or System Installer below — your APK is already saved.",
                    manifest = manifest,
                    cachedApkFile = apkFile
                )
            }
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
                setRequestProperty("User-Agent", "LoomLauncher/${BuildConfig.VERSION_NAME}")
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
        onProgress: (Int?, Float, Float) -> Unit
    ) {
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        val connection = openFollowingRedirects(url)
        try {
            val totalBytes = connection.contentLengthLong
            if (totalBytes > MAX_APK_BYTES) {
                error("APK exceeds maximum allowed size.")
            }
            val totalMb = if (totalBytes > 0L) totalBytes / (1024f * 1024f) else 0f
            var downloadedBytes = 0L
            var lastReportedPct = -1
            val buffer = ByteArray(32 * 1024)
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
                        val dlMb = downloadedBytes / (1024f * 1024f)
                        if (totalBytes > 0L) {
                            val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct, dlMb, totalMb)
                            }
                        } else if (lastReportedPct == -1) {
                            lastReportedPct = 0
                            onProgress(null, dlMb, 0f)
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
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val MAX_REDIRECTS = 5
        private const val MAX_MANIFEST_BYTES = 512 * 1024
        private const val MIN_VALID_APK_BYTES = 1024L * 1024L
        private const val MAX_APK_BYTES = 200L * 1024L * 1024L
        private const val AUTO_CHECK_INTERVAL_MS = 30L * 60L * 1000L
        private const val HTTPS_PREFIX = "https://"

        @Volatile
        private var activeInstance: AppUpdateManager? = null

        fun dispatchSessionResult(status: Int, message: String) {
            activeInstance?.handleSessionResult(status, message)
        }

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
