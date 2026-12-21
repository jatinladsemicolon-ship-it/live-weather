package com.jaydippatel.liveweather.launcher.model

import com.jaydippatel.liveweather.launcher.util.ITEM_TYPE_ICON

/**
 * Represents a single item on the launcher home screen grid.
 * Can be an app icon, folder, or empty cell.
 * Supports both grid positioning (left, top, right, bottom) and dock positioning.
 */
data class HomeScreenGridItem(
    var id: Long? = null,
    var left: Int = -1,
    var top: Int = -1,
    var right: Int = -1,
    var bottom: Int = -1,
    var page: Int = 0,
    var packageName: String = "",
    var title: String = "",
    var type: Int = ITEM_TYPE_ICON,
    var docked: Boolean = false,
    var parentId: Long? = null
)
