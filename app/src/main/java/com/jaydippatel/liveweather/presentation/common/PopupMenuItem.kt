package com.jaydippatel.liveweather.presentation.common

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes

data class PopupMenuItem(
    @DrawableRes val iconRes: Int,
    val title: CharSequence,
    @ColorRes val iconTintRes: Int? = null,
    @ColorRes val titleColorRes: Int? = null,
    val onClick: () -> Unit
)
