package com.jaydippatel.common.presentation.shimmer

import android.content.Context
import android.provider.Settings

internal object ShimmerMotion {

    fun areAnimatorsEnabled(context: Context): Boolean {
        val durationScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        return durationScale > 0f
    }
}
