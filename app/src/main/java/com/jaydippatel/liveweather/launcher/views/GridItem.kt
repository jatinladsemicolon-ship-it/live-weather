package com.jaydippatel.liveweather.launcher.views

import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.model.HomeScreenGridItem

/**
 * Sealed hierarchy representing different types of grid cells on the launcher home screen.
 * Used by HomeScreenGrid to render app icons, folders, or empty cells.
 */
sealed class GridItem {
    abstract val col: Int
    abstract val row: Int
    abstract val isDocked: Boolean

    /**
     * A single app icon on the grid.
     */
    data class SingleApp(
        val app: AppItem,
        override val col: Int,
        override val row: Int,
        override val isDocked: Boolean
    ) : GridItem()

    /**
     * A folder containing multiple apps.
     */
    data class Folder(
        val folderDbItem: HomeScreenGridItem,
        val subItems: List<AppItem>,
        override val col: Int,
        override val row: Int,
        override val isDocked: Boolean
    ) : GridItem()

    /**
     * An empty grid cell.
     */
    data class Empty(
        override val col: Int,
        override val row: Int,
        override val isDocked: Boolean = false
    ) : GridItem()
}
