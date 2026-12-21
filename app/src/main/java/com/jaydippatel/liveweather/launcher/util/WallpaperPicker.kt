package com.jaydippatel.liveweather.launcher.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.jaydippatel.liveweather.R

object WallpaperPicker {

    private val preferredPackages = listOf(
        "com.google.android.apps.wallpaper",
        "com.samsung.android.app.dressroom",
        "com.samsung.android.app.wallpaper.crater",
        "com.sec.android.app.wallpaperchooser",
        "com.samsung.android.themestore",
        "com.android.wallpaper",
        "com.android.wallpaperpicker",
        "com.android.thememanager",
        "com.miui.android.fashiongallery",
        "com.huawei.android.thememanager",
        "com.oplus.wallpapers",
        "com.coloros.wallpaper",
        "com.coloros.gallery3d",
        "com.oneplus.wallpaper",
        "com.bbk.theme",
        "com.vivo.gallery"
    )

    private val oemIntents = listOf(
        // Oppo / ColorOS / OnePlus
        Intent(Intent.ACTION_SET_WALLPAPER).setClassName(
            "com.oplus.wallpapers",
            "com.oplus.wallpapers.home.HomeActivity"
        ),
        Intent(Intent.ACTION_MAIN).setClassName(
            "com.oplus.wallpapers",
            "com.oplus.wallpapers.home.HomeActivity"
        ),
        Intent(Intent.ACTION_SET_WALLPAPER).setPackage("com.oplus.wallpapers"),
        Intent(Intent.ACTION_SET_WALLPAPER).setClassName(
            "com.nearme.themespace",
            "com.nearme.themespace.ThemeSpaceActivity"
        ),
        Intent(Intent.ACTION_SET_WALLPAPER).setClassName(
            "com.coloros.wallpaper",
            "com.coloros.wallpaper.WallpaperActivity"
        ),
        // Vivo / iQOO
        Intent().setClassName("com.bbk.theme", "com.bbk.theme.CuteResListActivity"),
        Intent().setClassName("com.bbk.theme", "com.bbk.theme.Theme"),
        Intent().setClassName("com.vivo.gallery", "com.vivo.gallery.wallpaper.WallpaperActivity"),
        // Samsung / OneUI
        Intent("android.settings.WALLPAPER_SETTINGS"),
        Intent().setClassName(
            "com.android.settings",
            "com.android.settings.wallpaper.WallpaperSuggestionActivity"
        ),
        Intent("com.samsung.intent.action.WALLPAPER_SETTING"),
        Intent().setClassName(
            "com.samsung.android.themestore",
            "com.samsung.android.themestore.activity.MainActivity"
        ),
        Intent().setClassName(
            "com.samsung.android.app.dressroom",
            "com.samsung.android.app.dressroom.presentation.settings.WallpaperSettingActivity"
        ),
        Intent().setClassName(
            "com.samsung.android.app.dressroom",
            "com.samsung.android.app.dressroom.presentation.library.ui.WallpaperLibraryActivity"
        ),
        Intent("com.samsung.android.app.dressroom.ACTION_WALLPAPER_SETTING"),
        Intent().setClassName(
            "com.samsung.android.app.dressroom",
            "com.samsung.android.app.dressroom.wallpaper.WallpaperMain"
        ),
        Intent().setClassName(
            "com.samsung.android.app.wallpaper.crater",
            "com.samsung.android.app.wallpaper.crater.WallpaperPickerActivity"
        ),
        Intent().setClassName(
            "com.sec.android.app.wallpaperchooser",
            "com.sec.android.app.wallpaperchooser.WallpaperChooser"
        )
    )

    private val extraActions = listOf(
        "com.samsung.android.app.dressroom.presentation.library.ui.WallpaperLibraryActivity",
        "com.samsung.intent.action.WALLPAPER_SETTING",
        "com.samsung.android.app.dressroom.ACTION_WALLPAPER_SETTING",
        "android.settings.WALLPAPER_SETTINGS"
    )

    fun openSystemWallpaperPicker(context: Context) {
        val pm = context.packageManager
        val setWallpaper = Intent(Intent.ACTION_SET_WALLPAPER)
        val resolved = pm.queryIntentActivities(setWallpaper, PackageManager.MATCH_DEFAULT_ONLY)
            .filter { it.activityInfo.packageName != context.packageName }

        for (pkg in preferredPackages) {
            val match = resolved.find {
                it.activityInfo.packageName.equals(pkg, ignoreCase = true)
            } ?: continue
            val intent = Intent(Intent.ACTION_SET_WALLPAPER).setClassName(
                match.activityInfo.packageName,
                match.activityInfo.name
            )
            if (launchIfResolved(context, pm, intent)) return
        }

        if (resolved.size == 1) {
            val match = resolved.first()
            val intent = Intent(Intent.ACTION_SET_WALLPAPER).setClassName(
                match.activityInfo.packageName,
                match.activityInfo.name
            )
            if (launchIfResolved(context, pm, intent)) return
        }

        if (resolved.isNotEmpty()) {
            val chooser = Intent.createChooser(setWallpaper, context.getString(R.string.wallpaper))
            if (context !is Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(chooser) }.isSuccess) return
        }

        for (intent in oemIntents) {
            if (launchIfResolved(context, pm, Intent(intent))) return
        }

        for (action in extraActions) {
            if (launchIfResolved(context, pm, Intent(action))) return
        }
    }

    private fun launchIfResolved(context: Context, pm: PackageManager, intent: Intent): Boolean {
        return try {
            intent.resolveActivity(pm) ?: return false
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
