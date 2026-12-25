package com.omnilauncher.app.core.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.omnilauncher.app.BuildConfig
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.local.AppDatabase
import com.omnilauncher.app.data.local.entity.AppOverrideEntity
import com.omnilauncher.app.data.local.entity.FocusSessionEntity
import com.omnilauncher.app.data.local.entity.FolderAppCrossRef
import com.omnilauncher.app.data.local.entity.FolderEntity
import com.omnilauncher.app.data.local.entity.HomeItemEntity
import com.omnilauncher.app.data.local.entity.QuickTaskEntity
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.data.prefs.LauncherSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class OmniBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: LauncherSettings,
    val appOverrides: List<AppOverrideEntity>,
    val folders: List<FolderEntity>,
    val folderCrossRefs: List<FolderAppCrossRef>,
    val homeItems: List<HomeItemEntity>,
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val quickTasks: List<QuickTaskEntity> = emptyList()
) {
    companion object {
        const val MIN_SUPPORTED_SCHEMA_VERSION = 1
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

data class BackupPreviewSummary(
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAtMillis: Long,
    val homeItemCount: Int,
    val folderCount: Int,
    val appOverrideCount: Int,
    val customIconCount: Int,
    val focusSessionCount: Int,
    val quickTaskCount: Int
)

/**
 * Validated, staged, transactional backup & restore manager.
 * Enforces schema version checks, ZIP-slip prevention, ZIP-bomb size/entry limits,
 * duplicate-entry rejection, and full validation before touching live Room/DataStore/icon files.
 */
@Singleton
class BackupRestoreManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val preferences: LauncherPreferences,
    private val iconCache: IconCache,
    private val json: Json
) {
    companion object {
        const val MAX_ZIP_ENTRIES = 500
        const val MAX_JSON_BYTES = 10L * 1024L * 1024L          // 10 MB
        const val MAX_SINGLE_ICON_BYTES = 4L * 1024L * 1024L    // 4 MB
        const val MAX_TOTAL_UNCOMPRESSED_BYTES = 50L * 1024L * 1024L // 50 MB

        private val PNG_MAGIC = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )

        fun validateEntryName(entryName: String): Boolean {
            if (entryName.isBlank()) return false
            if (entryName.contains('\\') || entryName.startsWith("/") || entryName.contains("..")) return false
            return entryName == "backup.json" ||
                (entryName.startsWith("icons/") && entryName.count { it == '/' } == 1 && entryName.endsWith(".png", true))
        }

        fun validateSchemaVersion(schemaVersion: Int): Boolean =
            schemaVersion in OmniBackupPayload.MIN_SUPPORTED_SCHEMA_VERSION..OmniBackupPayload.CURRENT_SCHEMA_VERSION

        fun hasPngHeader(bytes: ByteArray): Boolean {
            if (bytes.size < PNG_MAGIC.size) return false
            for (i in PNG_MAGIC.indices) {
                if (bytes[i] != PNG_MAGIC[i]) return false
            }
            return true
        }
    }

    suspend fun getCurrentExportSummary(): BackupPreviewSummary = withContext(Dispatchers.IO) {
        val icons = iconCache.customIconsDir.listFiles { f -> f.isFile && f.name.endsWith(".png", true) }
            .orEmpty().size
        BackupPreviewSummary(
            schemaVersion = OmniBackupPayload.CURRENT_SCHEMA_VERSION,
            appVersion = BuildConfig.VERSION_NAME,
            exportedAtMillis = System.currentTimeMillis(),
            homeItemCount = database.homeItemDao().getAll().size,
            folderCount = database.folderDao().getAllFolders().size,
            appOverrideCount = database.appOverrideDao().getAll().size,
            customIconCount = icons,
            focusSessionCount = database.focusDao().getAllSessions().size,
            quickTaskCount = database.focusDao().getAllQuickTasks().size
        )
    }

    suspend fun exportBackupToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = OmniBackupPayload(
                schemaVersion = OmniBackupPayload.CURRENT_SCHEMA_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                exportedAtMillis = System.currentTimeMillis(),
                settings = preferences.getSettings(),
                appOverrides = database.appOverrideDao().getAll(),
                folders = database.folderDao().getAllFolders(),
                folderCrossRefs = database.folderDao().getAllCrossRefs(),
                homeItems = database.homeItemDao().getAll(),
                focusSessions = database.focusDao().getAllSessions(),
                quickTasks = database.focusDao().getAllQuickTasks()
            )
            var fileCount = 1
            val out = context.contentResolver.openOutputStream(uri) ?: error("Unable to open output stream")
            ZipOutputStream(out.buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("backup.json"))
                zos.write(json.encodeToString(payload).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                iconCache.customIconsDir.listFiles { f -> f.isFile && f.name.endsWith(".png", true) }
                    .orEmpty()
                    .forEach { iconFile ->
                        zos.putNextEntry(ZipEntry("icons/${iconFile.name}"))
                        iconFile.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                        fileCount++
                    }
            }
            fileCount
        }
    }

    /**
     * Validates a backup archive without modifying live data, returning a summary for confirmation.
     */
    suspend fun inspectBackupUri(uri: Uri): Result<BackupPreviewSummary> = withContext(Dispatchers.IO) {
        val stageDir = File(context.cacheDir, "omni_inspect_${UUID.randomUUID()}")
        try {
            runCatching {
                val staged = stageAndValidateArchive(uri, stageDir)
                BackupPreviewSummary(
                    schemaVersion = staged.payload.schemaVersion,
                    appVersion = staged.payload.appVersion,
                    exportedAtMillis = staged.payload.exportedAtMillis,
                    homeItemCount = staged.payload.homeItems.size,
                    folderCount = staged.payload.folders.size,
                    appOverrideCount = staged.payload.appOverrides.size,
                    customIconCount = staged.stagedIconFiles.size,
                    focusSessionCount = staged.payload.focusSessions.size,
                    quickTaskCount = staged.payload.quickTasks.size
                )
            }
        } finally {
            stageDir.deleteRecursively()
        }
    }

    suspend fun importBackupFromUri(uri: Uri): Result<OmniBackupPayload> = withContext(Dispatchers.IO) {
        val stageDir = File(context.cacheDir, "omni_restore_stage_${UUID.randomUUID()}")
        val rollbackIconsDir = File(context.cacheDir, "omni_restore_rollback_${UUID.randomUUID()}")
        try {
            runCatching {
                // Step 1: Extract & strictly validate everything in an isolated staging folder first
                val staged = stageAndValidateArchive(uri, stageDir)
                val parsed = staged.payload

                // Step 2: Capture rollback snapshot before modifying any live state
                val previousSettings = preferences.getSettings()
                val previousOverrides = database.appOverrideDao().getAll()
                val previousFolders = database.folderDao().getAllFolders()
                val previousCrossRefs = database.folderDao().getAllCrossRefs()
                val previousHomeItems = database.homeItemDao().getAll()
                val previousSessions = database.focusDao().getAllSessions()
                val previousTasks = database.focusDao().getAllQuickTasks()

                val iconsDir = iconCache.customIconsDir
                iconsDir.mkdirs()
                rollbackIconsDir.mkdirs()
                iconsDir.listFiles()?.forEach { f ->
                    if (f.isFile) f.copyTo(File(rollbackIconsDir, f.name), overwrite = true)
                }

                // Remap icon paths only against validated staged icon files
                val stagedNames = staged.stagedIconFiles.map { it.name }.toSet()
                val remappedOverrides = parsed.appOverrides.map { ov ->
                    val fixedIcon = ov.customIconPath?.let { oldPath ->
                        val name = File(oldPath).name
                        if (name in stagedNames) File(iconsDir, name).absolutePath else null
                    }
                    ov.copy(customIconPath = fixedIcon)
                }

                try {
                    // Step 3: Commit Room database transaction FIRST
                    val validFolderIds = parsed.folders.map { it.folderId }.toSet()
                    val safeCrossRefs = parsed.folderCrossRefs.filter { it.folderId in validFolderIds }
                    database.withTransaction {
                        database.appOverrideDao().clearAll()
                        database.folderDao().clearAllCrossRefs()
                        database.folderDao().clearAllFolders()
                        database.homeItemDao().clearAll()
                        database.focusDao().clearAllSessions()
                        database.focusDao().clearAllTasks()

                        database.appOverrideDao().upsertAll(remappedOverrides)
                        database.folderDao().upsertFolders(parsed.folders)
                        database.folderDao().upsertCrossRefs(safeCrossRefs)
                        database.homeItemDao().upsertAll(parsed.homeItems)
                        database.focusDao().upsertSessions(parsed.focusSessions)
                        database.focusDao().upsertTasks(parsed.quickTasks)
                    }

                    // Step 4: Swap icons only after DB commit succeeded
                    iconsDir.listFiles()?.forEach { if (it.isFile) it.delete() }
                    staged.stagedIconFiles.forEach { src ->
                        src.copyTo(File(iconsDir, src.name), overwrite = true)
                    }

                    // Step 5: Apply DataStore preferences LAST
                    preferences.applySettings(parsed.settings)
                    iconCache.clear()
                    parsed.copy(appOverrides = remappedOverrides)
                } catch (commitError: Throwable) {
                    // Rollback live state if any commit step fails
                    runCatching {
                        database.withTransaction {
                            database.appOverrideDao().clearAll()
                            database.folderDao().clearAllCrossRefs()
                            database.folderDao().clearAllFolders()
                            database.homeItemDao().clearAll()
                            database.focusDao().clearAllSessions()
                            database.focusDao().clearAllTasks()

                            database.appOverrideDao().upsertAll(previousOverrides)
                            database.folderDao().upsertFolders(previousFolders)
                            database.folderDao().upsertCrossRefs(previousCrossRefs)
                            database.homeItemDao().upsertAll(previousHomeItems)
                            database.focusDao().upsertSessions(previousSessions)
                            database.focusDao().upsertTasks(previousTasks)
                        }
                        iconsDir.listFiles()?.forEach { if (it.isFile) it.delete() }
                        rollbackIconsDir.listFiles()?.forEach { src ->
                            src.copyTo(File(iconsDir, src.name), overwrite = true)
                        }
                        preferences.applySettings(previousSettings)
                        iconCache.clear()
                    }
                    throw commitError
                }
            }
        } finally {
            stageDir.deleteRecursively()
            rollbackIconsDir.deleteRecursively()
        }
    }

    private data class StagedBackup(
        val payload: OmniBackupPayload,
        val stagedIconFiles: List<File>
    )

    private fun stageAndValidateArchive(uri: Uri, stageDir: File): StagedBackup {
        stageDir.mkdirs()
        val stagedIconsDir = File(stageDir, "icons").apply { mkdirs() }
        val stagedIconsCanonical = stagedIconsDir.canonicalPath + File.separator

        val input = context.contentResolver.openInputStream(uri) ?: error("Unable to open backup file.")
        var payloadJson: String? = null
        val stagedIcons = ArrayList<File>()
        val seenEntries = HashSet<String>()
        var entryCount = 0
        var totalUncompressed = 0L

        ZipInputStream(input.buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw ZipException("Backup archive exceeds maximum allowed entry count ($MAX_ZIP_ENTRIES).")
                }
                val name = entry.name
                if (!entry.isDirectory) {
                    if (!seenEntries.add(name)) {
                        throw ZipException("Duplicate entry detected in backup archive: $name")
                    }
                    if (!validateEntryName(name)) {
                        throw ZipException("Unsupported or unsafe ZIP entry path: $name")
                    }
                    when {
                        name == "backup.json" -> {
                            val bytes = readBounded(zis, MAX_JSON_BYTES, totalUncompressed)
                            totalUncompressed += bytes.size
                            payloadJson = bytes.toString(Charsets.UTF_8)
                        }
                        name.startsWith("icons/") -> {
                            val safeName = File(name).name
                            val target = File(stagedIconsDir, safeName)
                            if (!target.canonicalPath.startsWith(stagedIconsCanonical)) {
                                throw ZipException("Illegal ZIP icon path: $name")
                            }
                            val bytes = readBounded(zis, MAX_SINGLE_ICON_BYTES, totalUncompressed)
                            totalUncompressed += bytes.size
                            if (!hasPngHeader(bytes)) {
                                throw ZipException("Corrupted or non-PNG icon file in archive: $safeName")
                            }
                            FileOutputStream(target).use { it.write(bytes) }
                            stagedIcons.add(target)
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val jsonText = payloadJson ?: error("backup.json not found in archive.")
        val parsed = json.decodeFromString<OmniBackupPayload>(jsonText)
        if (!validateSchemaVersion(parsed.schemaVersion)) {
            error(
                "Unsupported backup schema version ${parsed.schemaVersion} " +
                    "(supported: ${OmniBackupPayload.MIN_SUPPORTED_SCHEMA_VERSION}..${OmniBackupPayload.CURRENT_SCHEMA_VERSION})."
            )
        }
        return StagedBackup(payload = parsed, stagedIconFiles = stagedIcons)
    }

    private fun readBounded(input: InputStream, maxEntryBytes: Long, alreadyReadTotal: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var entryBytes = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            entryBytes += read
            if (entryBytes > maxEntryBytes) {
                throw ZipException("Archive entry exceeds size limit (${maxEntryBytes / (1024 * 1024)} MB).")
            }
            if (alreadyReadTotal + entryBytes > MAX_TOTAL_UNCOMPRESSED_BYTES) {
                throw ZipException("Backup archive exceeds total uncompressed size limit (${MAX_TOTAL_UNCOMPRESSED_BYTES / (1024 * 1024)} MB).")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}
