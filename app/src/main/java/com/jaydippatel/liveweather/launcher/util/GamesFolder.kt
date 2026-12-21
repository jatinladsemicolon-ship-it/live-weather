package com.jaydippatel.liveweather.launcher.util

import android.content.Context
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.model.HomeScreenGridItem

/**
 * Manages the special Games folder containing web-link game placeholders.
 * Games are pre-defined with drawable icons and launch via custom tab browser.
 * 
 * Note: Game drawable resources will be added in Batch 2 (layouts & resources).
 */
object GamesFolder {
    const val PACKAGE_NAME = "folder_games"

    data class Game(
        val drawableRes: Int,
        val name: String
    )

    // TODO: Add game drawable resources (img_game1-9, ic_gamepad) in Batch 2
    val GAMES = listOf(
        Game(android.R.drawable.ic_menu_gallery, "Arrows Puzzle Escape"),
        Game(android.R.drawable.ic_menu_gallery, "Ninja Fruits Slice"),
        Game(android.R.drawable.ic_menu_gallery, "Water Color Sort"),
        Game(android.R.drawable.ic_menu_gallery, "Ludo Royal"),
        Game(android.R.drawable.ic_menu_gallery, "Moto Hill Climbing"),
        Game(android.R.drawable.ic_menu_gallery, "Snake Go"),
        Game(android.R.drawable.ic_menu_gallery, "Feed The Frog"),
        Game(android.R.drawable.ic_menu_gallery, "Princess Dress Up"),
        Game(android.R.drawable.ic_menu_gallery, "Find Fruits")
    )

    val DRAWABLES: List<Int> get() = GAMES.map { it.drawableRes }
    val gameNames: List<String> get() = GAMES.map { it.name }

    fun nameAt(index: Int): String {
        return GAMES.getOrNull(index)?.name ?: "Game ${index + 1}"
    }

    fun drawableAt(index: Int): Int {
        return GAMES.getOrNull(index)?.drawableRes ?: android.R.drawable.ic_menu_gallery
    }

    fun isFolder(item: HomeScreenGridItem): Boolean {
        return item.packageName == PACKAGE_NAME
    }

    fun isGameApp(app: AppItem): Boolean {
        return app.packageName == PACKAGE_NAME ||
            app.packageName.startsWith("game_link_") ||
            app.categoryName.equals("Games", ignoreCase = true)
    }

    fun appItems(context: Context): List<AppItem> {
        val fallback = ContextCompat.getDrawable(context, android.R.drawable.ic_menu_gallery)
        return GAMES.mapIndexedNotNull { index, game ->
            val icon = ContextCompat.getDrawable(context, game.drawableRes) ?: fallback ?: return@mapIndexedNotNull null
            AppItem(
                label = game.name,
                packageName = "game_link_${index + 1}",
                icon = icon,
                categoryName = "Games"
            )
        }
    }
}
