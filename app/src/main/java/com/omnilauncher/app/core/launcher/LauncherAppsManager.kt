package com.omnilauncher.app.core.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import com.omnilauncher.app.data.model.AppCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class InstalledAppRaw(
    val packageName: String,
    val activityName: String,
    val label: String,
    val userHandle: UserHandle,
    val category: AppCategory,
    val phoneCategory: String = "Other Apps",
    val isSystemApp: Boolean,
    val userSerialNumber: Long = AppIdentity.PRIMARY_USER_SERIAL,
    val isPrimaryProfile: Boolean = true
) {
    val appKey: String get() = AppIdentity.key(packageName, activityName, userSerialNumber, isPrimaryProfile)
}

@Singleton
class LauncherAppsManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val primaryUserSerial: Long by lazy {
        runCatching { userManager.getSerialNumberForUser(Process.myUserHandle()) }
            .getOrDefault(AppIdentity.PRIMARY_USER_SERIAL)
    }
    private val selfPackage = context.packageName
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _installedApps = MutableStateFlow<List<InstalledAppRaw>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppRaw>> = _installedApps.asStateFlow()

    private val activityInfoCache = ConcurrentHashMap<String, LauncherActivityInfo>()
    private val _shortcutsByPackage = MutableStateFlow<Map<String, List<ShortcutInfo>>>(emptyMap())
    val shortcutsByPackage: StateFlow<Map<String, List<ShortcutInfo>>> = _shortcutsByPackage.asStateFlow()

    private var refreshJob: kotlinx.coroutines.Job? = null

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refreshApps(debounced = true)
        override fun onPackageAdded(packageName: String, user: UserHandle) = refreshApps(debounced = true)
        override fun onPackageChanged(packageName: String, user: UserHandle) = refreshApps(debounced = true)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refreshApps(debounced = true)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refreshApps(debounced = true)
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) {
            _shortcutsByPackage.value = _shortcutsByPackage.value + (packageName to shortcuts.filter { it.isEnabled })
        }
    }

    init {
        runCatching { launcherApps.registerCallback(launcherCallback, mainHandler) }
        refreshApps(debounced = false)
    }

    fun refreshApps(debounced: Boolean = false) {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            if (debounced) kotlinx.coroutines.delay(120L)
            val profiles = userManager.userProfiles.ifEmpty { listOf(Process.myUserHandle()) }
            val result = ArrayList<InstalledAppRaw>()
            val nextCache = HashMap<String, LauncherActivityInfo>()
            for (profile in profiles) {
                val serial = getUserSerial(profile)
                val isPrimary = isPrimaryUser(profile)
                val list = runCatching { launcherApps.getActivityList(null, profile) }.getOrDefault(emptyList())
                for (info in list) {
                    val pkg = info.componentName.packageName
                    if (pkg == selfPackage) continue
                    val label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    val isSystem = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val key = AppIdentity.key(pkg, info.componentName.className, serial, isPrimary)
                    nextCache[key] = info
                    result.add(
                        InstalledAppRaw(
                            packageName = pkg,
                            activityName = info.componentName.className,
                            label = label,
                            userHandle = profile,
                            category = categorizeApp(info.applicationInfo, pkg, label),
                            phoneCategory = resolvePhoneDefaultCategory(info.applicationInfo, isSystem),
                            isSystemApp = isSystem,
                            userSerialNumber = serial,
                            isPrimaryProfile = isPrimary
                        )
                    )
                }
            }
            result.sortBy { it.label.lowercase(Locale.ROOT) }
            activityInfoCache.putAll(nextCache)
            activityInfoCache.keys.retainAll(nextCache.keys)
            _installedApps.value = result
        }
    }

    fun launchApp(
        packageName: String,
        activityName: String,
        userHandle: UserHandle = Process.myUserHandle(),
        sourceBounds: Rect? = null
    ): Boolean {
        return try {
            launcherApps.startMainActivity(ComponentName(packageName, activityName), userHandle, sourceBounds, null)
            true
        } catch (_: Exception) {
            runCatching {
                val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }

    fun launchShortcut(shortcut: ShortcutInfo, sourceBounds: Rect? = null): Boolean = runCatching {
        launcherApps.startShortcut(shortcut, sourceBounds, null)
        true
    }.getOrDefault(false)

    fun getShortcuts(packageName: String, userHandle: UserHandle = Process.myUserHandle()): List<ShortcutInfo> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        return runCatching {
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            }
            launcherApps.getShortcuts(query, userHandle).orEmpty().filter { it.isEnabled }
        }.getOrDefault(emptyList())
    }

    fun getUserSerial(userHandle: UserHandle): Long =
        runCatching { userManager.getSerialNumberForUser(userHandle) }.getOrDefault(primaryUserSerial)

    fun isPrimaryUser(userHandle: UserHandle): Boolean =
        userHandle == Process.myUserHandle() || getUserSerial(userHandle) == primaryUserSerial

    fun getActivityInfo(packageName: String, activityName: String, userHandle: UserHandle = Process.myUserHandle()): LauncherActivityInfo? {
        val key = AppIdentity.key(packageName, activityName, getUserSerial(userHandle), isPrimaryUser(userHandle))
        activityInfoCache[key]?.let { return it }
        return runCatching {
            launcherApps.getActivityList(packageName, userHandle)
                .firstOrNull { it.componentName.className == activityName }
                ?.also { activityInfoCache[key] = it }
        }.getOrNull()
    }

    fun openAppInfo(packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun uninstallApp(packageName: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun categorizeApp(appInfo: ApplicationInfo, packageName: String, label: String): AppCategory {
        when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
            ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.WORK
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_IMAGE, ApplicationInfo.CATEGORY_NEWS -> return AppCategory.MEDIA
            ApplicationInfo.CATEGORY_MAPS, ApplicationInfo.CATEGORY_ACCESSIBILITY -> return AppCategory.UTILITIES
        }
        val h = "${packageName.lowercase(Locale.ROOT)} ${label.lowercase(Locale.ROOT)}"
        return when {
            FINANCE_KEYWORDS.any { h.contains(it) } -> AppCategory.FINANCE
            SOCIAL_KEYWORDS.any { h.contains(it) } -> AppCategory.SOCIAL
            GAME_KEYWORDS.any { h.contains(it) } -> AppCategory.GAMES
            WORK_KEYWORDS.any { h.contains(it) } -> AppCategory.WORK
            MEDIA_KEYWORDS.any { h.contains(it) } -> AppCategory.MEDIA
            else -> AppCategory.UTILITIES
        }
    }

    companion object {
        private val SOCIAL_KEYWORDS = listOf("whatsapp", "instagram", "facebook", "telegram", "signal", "snapchat", "twitter", "reddit", "discord", "threads", "linkedin", "tiktok", "messenger", "contacts", "dialer", "sms")
        private val WORK_KEYWORDS = listOf("gmail", "outlook", "mail", "slack", "teams", "zoom", "meet", "docs", "sheets", "slides", "drive", "notion", "obsidian", "keep", "notes", "calendar", "github", "office", "pdf")
        private val MEDIA_KEYWORDS = listOf("spotify", "youtube", "music", "netflix", "primevideo", "disney", "twitch", "vlc", "photos", "gallery", "camera", "canva", "podcast", "kindle")
        private val GAME_KEYWORDS = listOf("game", "pubg", "bgmi", "minecraft", "roblox", "supercell", "clash", "genshin", "pokemon", "chess", "sudoku", "unity")
        private val FINANCE_KEYWORDS = listOf("bank", "pay", "wallet", "upi", "gpay", "phonepe", "paytm", "paypal", "revolut", "wise", "coinbase", "crypto", "stock", "invest", "finance", "budget", "splitwise")
    }

    private fun resolvePhoneDefaultCategory(appInfo: ApplicationInfo, isSystemApp: Boolean): String {
        return when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> "Games"
            ApplicationInfo.CATEGORY_AUDIO -> "Audio"
            ApplicationInfo.CATEGORY_VIDEO -> "Video"
            ApplicationInfo.CATEGORY_IMAGE -> "Photo & Image"
            ApplicationInfo.CATEGORY_SOCIAL -> "Social"
            ApplicationInfo.CATEGORY_NEWS -> "News"
            ApplicationInfo.CATEGORY_MAPS -> "Maps & Navigation"
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    appInfo.category == ApplicationInfo.CATEGORY_ACCESSIBILITY
                ) {
                    "Accessibility"
                } else if (isSystemApp) {
                    "System & Tools"
                } else {
                    "Other Apps"
                }
            }
        }
    }
}
