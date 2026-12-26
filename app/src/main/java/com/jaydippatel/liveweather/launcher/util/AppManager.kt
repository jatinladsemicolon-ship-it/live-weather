package com.jaydippatel.liveweather.launcher.util

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.jaydippatel.liveweather.launcher.config.launcherConfig
import com.jaydippatel.liveweather.launcher.model.AppCategoryGroup
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.recentAppsModule.data.RecentAppsLaunchRecorder

/**
 * Thread-safe singleton for querying and caching the list of installed launchable apps,
 * categorising them into folders for the [AppFolderFragment], and launching apps.
 *
 * Cache notes:
 *  - [getInstalledApps] caches results in memory; call [invalidateInstalledAppsCache] from
 *    [PackageChangeReceiver] to bust it after installs / uninstalls.
 *  - [preloadInstalledApps] starts a background thread on first launcher open so the app
 *    list is ready before the user swipes to the library.
 *
 * Ad calls from the reference are removed — Live Weather has no ad SDK.
 */
object AppManager {

    private val cacheLock = Any()

    @Volatile
    private var cachedApps: List<AppItem>? = null

    @Volatile
    private var preloadStarted = false

    fun peekInstalledApps(): List<AppItem>? = cachedApps

    fun invalidateInstalledAppsCache() {
        synchronized(cacheLock) {
            cachedApps = null
            preloadStarted = false
        }
    }

    fun preloadInstalledApps(context: Context) {
        if (cachedApps != null || preloadStarted) return
        preloadStarted = true
        val appContext = context.applicationContext
        Thread({
            try {
                getInstalledApps(appContext)
            } catch (_: Exception) {
                synchronized(cacheLock) {
                    if (cachedApps == null) preloadStarted = false
                }
            }
        }, "launcher-apps-preload").start()
    }

    fun getInstalledApps(context: Context, forceRefresh: Boolean = false): List<AppItem> {
        if (!forceRefresh) cachedApps?.let { return it }
        synchronized(cacheLock) {
            if (!forceRefresh) cachedApps?.let { return it }
            val list = queryInstalledApps(context.applicationContext)
            cachedApps = list
            preloadStarted = true
            return list
        }
    }

    private fun queryInstalledApps(context: Context): List<AppItem> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(intent, 0)
        val appList = ArrayList<AppItem>(resolveInfos.size)
        for (info in resolveInfos) {
            try {
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString()
                val icon = info.loadIcon(pm)
                val category = getCategoryForApp(pm, pkg)
                appList.add(AppItem(label, pkg, icon, category))
            } catch (_: Exception) {
            }
        }
        return appList.sortedBy { it.label.lowercase() }
    }

    // ── Category folder building ───────────────────────────────────────────────

    fun getLibraryCategoryFolders(context: Context): List<AppCategoryGroup> {
        val selfPkg = context.packageName
        val allApps = getInstalledApps(context).filter { it.packageName != selfPkg }
        val pm = context.packageManager
        val folders = mutableListOf<AppCategoryGroup>()

        fun addFolder(title: String, iconRes: Int, apps: List<AppItem>, minCount: Int = 1) {
            val unique = apps.distinctBy { it.packageName }
            if (unique.size >= minCount) folders.add(AppCategoryGroup(title, iconRes, unique))
        }

        addFolder("Suggestions",       android.R.drawable.ic_menu_gallery, suggestionApps(allApps))
        addFolder("Recently Added",    android.R.drawable.ic_menu_recent_history, recentlyAddedApps(pm, allApps))
        addFolder("Productivity",      android.R.drawable.ic_menu_edit, allApps.filter { isProductivityApp(it) })
        addFolder("Health & Fitness",  android.R.drawable.ic_menu_add, allApps.filter { isHealthApp(it) })

        val installedGames = allApps.filter { isGameApp(it) }
        val games = if (installedGames.size >= 4) installedGames
                    else (installedGames + GamesFolder.appItems(context)).distinctBy { it.packageName }
        addFolder("Games", android.R.drawable.ic_menu_gallery, games)

        addFolder("Creativity", android.R.drawable.ic_menu_camera, allApps.filter { isCreativityApp(it) })

        val usedPkgs = folders.flatMap { g -> g.apps.map { it.packageName } }.toHashSet()
        listOf(
            "Social & Communication" to android.R.drawable.ic_menu_share,
            "Tools & Utilities"      to android.R.drawable.ic_menu_manage,
            "System Apps"            to android.R.drawable.ic_menu_preferences,
            "Other Apps"             to android.R.drawable.ic_menu_gallery,
        ).forEach { (name, icon) ->
            val remaining = allApps.filter { it.categoryName == name && it.packageName !in usedPkgs }
            addFolder(name, icon, remaining, minCount = 2)
        }
        return folders
    }

    // ── App-launch helpers ─────────────────────────────────────────────────────

    fun launchApp(context: Context, packageName: String) {
        try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                context.launcherConfig.recordRecentApp(packageName)
                RecentAppsLaunchRecorder.recordOpened(context, packageName)
                startInOwnTask(context, launchIntent)
            }
        } catch (_: Exception) { }
    }

    fun launchIntent(context: Context, intent: Intent) {
        try {
            RecentAppsLaunchRecorder.recordFromIntent(context, intent)
            startInOwnTask(context, intent)
        } catch (_: Exception) { }
    }

    private fun startInOwnTask(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.applicationContext.startActivity(intent)
    }

    // ── Categorisation helpers ─────────────────────────────────────────────────

    private fun suggestionApps(allApps: List<AppItem>): List<AppItem> {
        val preferred = listOf(
            "com.android.chrome", "com.whatsapp", "com.google.android.youtube",
            "com.android.vending", "com.google.android.gm", "com.instagram.android",
            "com.facebook.katana", "com.google.android.apps.maps",
            "com.google.android.googlequicksearchbox", "com.samsung.android.messaging",
        )
        val picked = LinkedHashMap<String, AppItem>()
        preferred.forEach { pkg ->
            allApps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
                ?.let { picked[it.packageName] = it }
        }
        allApps.filter {
            it.categoryName == "Social & Communication" || it.categoryName == "Productivity"
        }.forEach { app ->
            if (picked.size >= 8) return@forEach
            picked.putIfAbsent(app.packageName, app)
        }
        if (picked.size < 4) {
            allApps.forEach { app ->
                if (picked.size >= 4) return@forEach
                picked.putIfAbsent(app.packageName, app)
            }
        }
        return picked.values.toList()
    }

    private fun recentlyAddedApps(pm: PackageManager, allApps: List<AppItem>): List<AppItem> {
        return allApps.map { app ->
            val installedAt = runCatching {
                pm.getPackageInfo(app.packageName, 0).firstInstallTime
            }.getOrDefault(0L)
            app to installedAt
        }.sortedByDescending { it.second }.map { it.first }.take(12)
    }

    private fun isProductivityApp(app: AppItem): Boolean {
        if (app.categoryName == "Productivity") return true
        val pkg = app.packageName.lowercase(); val lbl = app.label.lowercase()
        return PRODUCTIVITY_KEYWORDS.any { pkg.contains(it) || lbl.contains(it) }
    }

    private fun isHealthApp(app: AppItem): Boolean {
        val pkg = app.packageName.lowercase(); val lbl = app.label.lowercase()
        return HEALTH_KEYWORDS.any { pkg.contains(it) || lbl.contains(it) }
    }

    private fun isGameApp(app: AppItem): Boolean {
        if (app.categoryName.equals("Games", ignoreCase = true)) return true
        val pkg = app.packageName.lowercase(); val lbl = app.label.lowercase()
        return pkg.contains("game") || lbl.contains("game")
    }

    private fun isCreativityApp(app: AppItem): Boolean {
        if (app.categoryName.equals("Creativity", ignoreCase = true)) return true
        val pkg = app.packageName.lowercase(); val lbl = app.label.lowercase()
        return CREATIVITY_KEYWORDS.any { pkg.contains(it) || lbl.contains(it) }
    }

    fun getCategoryForApp(pm: PackageManager, packageName: String): String {
        val lowerPkg = packageName.lowercase()
        if (lowerPkg.any { c -> listOf("whatsapp","facebook","instagram","telegram",
                "dialer","contacts","call","message","twitter","snapchat").any { lowerPkg.contains(it) } })
            return "Social & Communication"
        if (listOf("calculator","clock","calendar","file","camera","gallery","weather")
                .any { lowerPkg.contains(it) }) return "Tools & Utilities"
        if (listOf("chrome","browser","drive","mail","docs","sheets")
                .any { lowerPkg.contains(it) }) return "Productivity"
        if (listOf("youtube","music","video","game","media","player")
                .any { lowerPkg.contains(it) }) return "Media & Games"
        try {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                return when (appInfo.category) {
                    ApplicationInfo.CATEGORY_GAME                            -> "Games"
                    ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> "Media & Games"
                    ApplicationInfo.CATEGORY_IMAGE                           -> "Creativity"
                    ApplicationInfo.CATEGORY_SOCIAL, ApplicationInfo.CATEGORY_NEWS -> "Social & Communication"
                    ApplicationInfo.CATEGORY_PRODUCTIVITY                   -> "Productivity"
                    ApplicationInfo.CATEGORY_MAPS                           -> "Tools & Utilities"
                    else -> if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) "System Apps" else "Other Apps"
                }
            }
            if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) return "System Apps"
        } catch (_: Exception) { }
        return "Other Apps"
    }

    private val PRODUCTIVITY_KEYWORDS = listOf(
        "chrome","browser","drive","mail","docs","sheet","slides","calendar",
        "keep","office","word","excel","outlook","notion","slack","teams","zoom","meet","notes",
    )
    private val HEALTH_KEYWORDS = listOf(
        "health","fitness","fitbit","shealth","workout","yoga","pedometer",
        "heart","sleep","wellbeing","well-being","myfitnesspal","stride","period","flo",
    )
    private val CREATIVITY_KEYWORDS = listOf(
        "adobe","canva","picsart","lightroom","photoshop","illustrator","sketch",
        "gallery","camera","snapseed","vsco","capcut","inshot","pinterest",
        "xd","premiere","aftereffects","procreate",
    )
}
