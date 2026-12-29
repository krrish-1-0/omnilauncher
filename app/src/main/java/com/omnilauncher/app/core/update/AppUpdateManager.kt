package com.omnilauncher.app.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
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
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * APK integrity and compatibility metadata in Manifest v2.
 */
@Serializable
data class UpdateApkMetadata(
    @SerialName("package_name") val packageName: String = "",
    @SerialName("url") val url: String = "",
    @SerialName("sha256") val sha256: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0L,
    @SerialName("min_sdk") val minSdk: Int = 0,
    @SerialName("signing_certificate_sha256") val signingCertificateSha256: String = ""
)

/**
 * Backward-compatible schema for `version.json` hosted in GitHub repository.
 * Supports both legacy v1 (`latest_version`, `apk_url`, `changelog`) and v2
 * (`schema_version`, `latest_version_code`, `min_supported_version_code`, `force_update`, `apk`).
 */
@Serializable
data class UpdateManifest(
    @SerialName("latest_version") val latestVersion: Int = 0,
    @SerialName("apk_url") val apkUrl: String = "",
    @SerialName("version_name") val versionName: String = "",
    @SerialName("changelog") val changelog: String = "",
    @SerialName("schema_version") val schemaVersion: Int = 1,
    @SerialName("product_id") val productId: String = "omnilauncher",
    @SerialName("channel") val channel: String = "stable",
    @SerialName("latest_version_code") val latestVersionCode: Int = 0,
    @SerialName("min_supported_version_code") val minSupportedVersionCode: Int = 0,
    @SerialName("force_update") val forceUpdate: Boolean = false,
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("release_notes") val releaseNotes: String = "",
    @SerialName("apk") val apk: UpdateApkMetadata? = null
) {
    val displayVersion: String
        get() = versionName.takeIf { it.isNotBlank() } ?: "v$latestVersion"

    val apkSha256: String?
        get() = apk?.sha256?.let { AppUpdateManager.normalizeSha256(it) }?.takeIf { it.isNotEmpty() }

    val expectedSizeBytes: Long?
        get() = apk?.sizeBytes?.takeIf { it > 0L }

    val expectedPackageName: String?
        get() = apk?.packageName?.trim()?.takeIf { it.isNotEmpty() }

    val expectedMinSdk: Int?
        get() = apk?.minSdk?.takeIf { it > 0 }

    val expectedSigningCertSha256: String?
        get() = apk?.signingCertificateSha256?.let { AppUpdateManager.normalizeSha256(it) }?.takeIf { it.isNotEmpty() }

    fun isCriticalFor(currentVersionCode: Int): Boolean {
        return forceUpdate || (minSupportedVersionCode > 0 && currentVersionCode < minSupportedVersionCode)
    }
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
 * 2. Trusted GitHub host pinning on manifest, APK download, and all HTTP redirects.
 * 3. Full SHA-256 integrity verification, package-name check, downgrade blocking, minSdk check,
 *    and signing-certificate verification before invoking Android's PackageInstaller.
 * 4. Attempts Android's `USER_ACTION_NOT_REQUIRED` self-update path on API 31+ (with
 *    `UPDATE_PACKAGES_WITHOUT_USER_ACTION`) and handles `STATUS_PENDING_USER_ACTION` cleanly.
 * 5. Automatically resumes installation in `onResumeHost()` when the user enables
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

    private val downloadInProgress = AtomicBoolean(false)

    init {
        activeInstance = this
        cleanupInstalledApks(context)
    }

    private fun updatesDirectory(): File = updatesDirectory(context)

    private fun apkFileForVersion(versionCode: Int): File =
        File(updatesDirectory(), "loom-v$versionCode.apk")

    /**
     * Returns the already-downloaded APK for [manifest] if it exists on disk, passes ZIP header,
     * optional size and SHA-256 checks, matches package name / minSdk / versionCode (no downgrade),
     * and matches the installed signing certificate (and manifest pinned certificate if provided).
     */
    fun getVerifiedCachedApk(manifest: UpdateManifest): File? {
        val candidate = apkFileForVersion(manifest.latestVersion)
        if (!candidate.exists() || candidate.length() < MIN_VALID_APK_BYTES) return null

        val expectedSize = manifest.expectedSizeBytes
        if (expectedSize != null && candidate.length() != expectedSize) {
            candidate.delete()
            return null
        }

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

        val expectedSha = manifest.apkSha256
        if (expectedSha != null) {
            if (!isValidSha256Hex(expectedSha)) {
                candidate.delete()
                return null
            }
            val actualSha = runCatching { computeFileSha256(candidate) }.getOrNull()
            if (actualSha == null || !actualSha.equals(expectedSha, ignoreCase = true)) {
                candidate.delete()
                return null
            }
        }

        val archiveInfo = readPackageArchiveInfo(candidate) ?: run {
            candidate.delete()
            return null
        }

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }

        val expectedPkg = manifest.expectedPackageName ?: context.packageName
        if (archiveInfo.packageName != context.packageName ||
            archiveInfo.packageName != expectedPkg ||
            archiveVersionCode < manifest.latestVersion.toLong() ||
            archiveVersionCode <= BuildConfig.VERSION_CODE.toLong()
        ) {
            candidate.delete()
            return null
        }

        val archiveMinSdk = archiveInfo.applicationInfo?.minSdkVersion ?: manifest.expectedMinSdk ?: 0
        if (archiveMinSdk > Build.VERSION.SDK_INT) {
            candidate.delete()
            return null
        }

        val archiveCerts = extractSigningCertSha256s(archiveInfo)
        val installedCerts = getInstalledSigningCertSha256s()
        if (archiveCerts.isNotEmpty() && installedCerts.isNotEmpty() &&
            archiveCerts.none { it in installedCerts }
        ) {
            candidate.delete()
            return null
        }

        val pinnedCert = manifest.expectedSigningCertSha256
        if (pinnedCert != null && isValidSha256Hex(pinnedCert) &&
            archiveCerts.isNotEmpty() && pinnedCert !in archiveCerts
        ) {
            candidate.delete()
            return null
        }

        return candidate
    }

    @Suppress("DEPRECATION")
    private fun readPackageArchiveInfo(apkFile: File): PackageInfo? {
        return runCatching {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            } else {
                PackageManager.GET_SIGNATURES.toLong()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags)
                )
            } else {
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags.toInt())
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getInstalledSigningCertSha256s(): Set<String> {
        return runCatching {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
            } else {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES
                )
            }
            extractSigningCertSha256s(pkgInfo)
        }.getOrDefault(emptySet())
    }

    @Suppress("DEPRECATION")
    private fun extractSigningCertSha256s(pkgInfo: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            when {
                signingInfo == null -> emptyArray()
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners.orEmpty()
                else -> signingInfo.signingCertificateHistory.orEmpty()
            }
        } else {
            pkgInfo.signatures.orEmpty()
        }
        return signatures.mapNotNull { sig ->
            runCatching { sha256Hex(sig.toByteArray()) }.getOrNull()
        }.toSet()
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

    /**
     * Background check entry point used by [UpdateCheckWorker].
     * Checks the manifest and pre-downloads/verifies the APK silently when eligible.
     */
    suspend fun checkInBackground(): Boolean {
        val manifestUrl = BuildConfig.UPDATE_MANIFEST_URL.trim()
        if (!isTrustedUpdateUrl(manifestUrl)) return false

        val manifest = withContext(Dispatchers.IO) {
            runCatching {
                val rawJson = fetchText(manifestUrl)
                parseManifestJson(rawJson)
            }.getOrNull()
        } ?: return false

        if (!isUpdateAvailable(manifest, BuildConfig.VERSION_CODE)) return true
        val minSdk = manifest.expectedMinSdk
        if (minSdk != null && minSdk > Build.VERSION.SDK_INT) return true

        val existing = withContext(Dispatchers.IO) { getVerifiedCachedApk(manifest) }
        if (existing != null) {
            if (_uiState.value is UpdateUiState.Idle || _uiState.value is UpdateUiState.UpToDate) {
                _uiState.value = UpdateUiState.Available(manifest, cachedApkFile = existing)
            }
            return true
        }

        if (!isTrustedUpdateUrl(manifest.apkUrl)) return false
        if (!downloadInProgress.compareAndSet(false, true)) return true

        return try {
            val verified = withContext(Dispatchers.IO) {
                runCatching {
                    val targetFile = apkFileForVersion(manifest.latestVersion)
                    downloadFileWithProgress(manifest, targetFile) { _, _, _ -> }
                    getVerifiedCachedApk(manifest)
                }.getOrNull()
            }
            if (verified != null) {
                _uiState.value = UpdateUiState.Available(manifest, cachedApkFile = verified)
            }
            verified != null
        } finally {
            downloadInProgress.set(false)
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

        if (!isConfiguredManifestUrl(manifestUrl) || !isTrustedUpdateUrl(manifestUrl)) {
            if (manual) {
                _uiState.value = UpdateUiState.Error(
                    "Update URL is not configured or points to an untrusted host."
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
            val minSdk = manifest.expectedMinSdk
            if (minSdk != null && minSdk > Build.VERSION.SDK_INT) {
                if (manual) {
                    _uiState.value = UpdateUiState.Error(
                        "Update ${manifest.displayVersion} requires Android API $minSdk (this device is API ${Build.VERSION.SDK_INT})."
                    )
                }
                return@onSuccess
            }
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

        if (!isTrustedUpdateUrl(manifest.apkUrl)) {
            _uiState.value = UpdateUiState.Error(
                message = "Blocked untrusted APK download host in version.json.",
                manifest = manifest
            )
            return
        }

        val minSdk = manifest.expectedMinSdk
        if (minSdk != null && minSdk > Build.VERSION.SDK_INT) {
            _uiState.value = UpdateUiState.Error(
                message = "This update requires Android API $minSdk.",
                manifest = manifest
            )
            return
        }

        if (!downloadInProgress.compareAndSet(false, true)) {
            return
        }

        _uiState.value = UpdateUiState.Downloading(manifest, progressPercent = 0)

        try {
            val downloadResult = withContext(Dispatchers.IO) {
                runCatching {
                    val targetFile = apkFileForVersion(manifest.latestVersion)
                    downloadFileWithProgress(manifest, targetFile) { percent, dlMb, totMb ->
                        _uiState.value = UpdateUiState.Downloading(
                            manifest = manifest,
                            progressPercent = percent,
                            downloadedMb = dlMb,
                            totalMb = totMb
                        )
                    }
                    // Verify downloaded APK integrity, package, version, and signing certificate
                    getVerifiedCachedApk(manifest)
                        ?: error("Downloaded APK failed integrity or signature verification. Please try again.")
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
        } finally {
            downloadInProgress.set(false)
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
     * Requests `USER_ACTION_NOT_REQUIRED` on API 31+ where permitted by Android, and falls back
     * seamlessly to the OS confirmation dialog or FileProvider `ACTION_VIEW` if needed.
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

    private fun handlePendingUserActionFallback(message: String) {
        val manifest = activeInstallManifest
        val apkFile = activeInstallFile
        if (manifest != null && apkFile != null && apkFile.exists()) {
            _uiState.value = UpdateUiState.ReadyToInstall(manifest, apkFile)
        } else {
            _uiState.value = UpdateUiState.Error(
                message = message,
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
        if (!isTrustedUpdateUrl(initialUrl)) {
            error("Blocked untrusted update host.")
        }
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
                if (!isTrustedUpdateUrl(resolved)) {
                    error("Blocked redirect to untrusted host.")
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
        manifest: UpdateManifest,
        targetFile: File,
        onProgress: (Int?, Float, Float) -> Unit
    ) {
        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
        val connection = openFollowingRedirects(manifest.apkUrl)
        try {
            val totalBytes = connection.contentLengthLong
            if (totalBytes > MAX_APK_BYTES) {
                error("APK exceeds maximum allowed size.")
            }
            val expectedSize = manifest.expectedSizeBytes
            if (expectedSize != null && totalBytes > 0L && totalBytes != expectedSize) {
                error("APK size mismatch with release manifest.")
            }
            val totalMb = if (totalBytes > 0L) totalBytes / (1024f * 1024f) else 0f
            var downloadedBytes = 0L
            var lastReportedPct = -1
            val buffer = ByteArray(32 * 1024)
            val header = ByteArray(4)
            var headerFilled = 0
            val digest = MessageDigest.getInstance("SHA-256")

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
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
                        digest.update(buffer, 0, read)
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
                partFile.delete()
                error("Downloaded file is not a valid APK archive.")
            }

            if (expectedSize != null && downloadedBytes != expectedSize) {
                partFile.delete()
                error("Downloaded APK byte size did not match manifest.")
            }

            val expectedSha = manifest.apkSha256
            if (expectedSha != null) {
                val actualSha = bytesToHex(digest.digest())
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    partFile.delete()
                    error("APK SHA-256 integrity check failed.")
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
        } catch (t: Throwable) {
            partFile.delete()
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

        private val TRUSTED_UPDATE_HOSTS = setOf(
            "github.com",
            "raw.githubusercontent.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "github-releases.githubusercontent.com",
            "codeload.github.com"
        )

        @Volatile
        private var activeInstance: AppUpdateManager? = null

        fun dispatchSessionResult(status: Int, message: String) {
            activeInstance?.handleSessionResult(status, message)
        }

        fun dispatchPendingUserActionFallback(message: String) {
            activeInstance?.handlePendingUserActionFallback(message)
        }

        fun onPackageReplaced(context: Context) {
            cleanupInstalledApks(context)
            activeInstance?._uiState?.value = UpdateUiState.Idle
        }

        private fun updatesDirectory(context: Context): File =
            File(context.filesDir, UPDATES_SUBDIR).apply { if (!exists()) mkdirs() }

        private fun cleanupInstalledApks(context: Context) {
            runCatching {
                updatesDirectory(context).listFiles()?.forEach { f ->
                    if (!f.isFile) return@forEach
                    if (f.name.endsWith(".part") || f.name.endsWith(".tmp")) {
                        f.delete()
                        return@forEach
                    }
                    val match = Regex("""^(?:loom|omnilauncher)-v(\d+)\.apk$""").find(f.name)
                    val ver = match?.groupValues?.getOrNull(1)?.toIntOrNull()
                    if (ver != null && ver <= BuildConfig.VERSION_CODE) {
                        f.delete()
                    }
                }
                File(context.cacheDir, UPDATES_SUBDIR).listFiles()?.forEach { it.delete() }
            }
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

        fun isTrustedUpdateUrl(url: String): Boolean {
            if (!isValidHttpsUrl(url)) return false
            val host = runCatching { URL(url.trim()).host.lowercase(Locale.ROOT) }.getOrNull() ?: return false
            return host in TRUSTED_UPDATE_HOSTS || host.endsWith(".githubusercontent.com")
        }

        fun normalizeSha256(raw: String): String =
            raw.trim().replace(":", "").replace(" ", "").lowercase(Locale.ROOT)

        fun isValidSha256Hex(raw: String): Boolean {
            val normalized = normalizeSha256(raw)
            return normalized.length == 64 && normalized.all { it in '0'..'9' || it in 'a'..'f' }
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return bytesToHex(digest)
        }

        fun computeFileSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    digest.update(buf, 0, read)
                }
            }
            return bytesToHex(digest.digest())
        }

        private fun bytesToHex(bytes: ByteArray): String {
            val hex = CharArray(bytes.size * 2)
            val chars = "0123456789abcdef"
            for (i in bytes.indices) {
                val v = bytes[i].toInt() and 0xFF
                hex[i * 2] = chars[v ushr 4]
                hex[i * 2 + 1] = chars[v and 0x0F]
            }
            return String(hex)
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
                val resolvedVersion = when {
                    parsed.latestVersionCode > 0 -> parsed.latestVersionCode
                    parsed.latestVersion > 0 -> parsed.latestVersion
                    else -> 0
                }
                val resolvedUrl = parsed.apk?.url?.trim()?.takeIf { it.isNotEmpty() }
                    ?: parsed.apkUrl.trim()
                val resolvedNotes = parsed.releaseNotes.trim().takeIf { it.isNotEmpty() }
                    ?: parsed.changelog.trim()

                if (resolvedVersion <= 0 || !isValidHttpsUrl(resolvedUrl)) {
                    null
                } else {
                    parsed.copy(
                        latestVersion = resolvedVersion,
                        latestVersionCode = resolvedVersion,
                        apkUrl = resolvedUrl,
                        changelog = resolvedNotes,
                        releaseNotes = resolvedNotes
                    )
                }
            }.getOrNull()
        }

        fun isUpdateAvailable(manifest: UpdateManifest, currentVersionCode: Int): Boolean {
            return manifest.latestVersion > currentVersionCode
        }
    }
}
