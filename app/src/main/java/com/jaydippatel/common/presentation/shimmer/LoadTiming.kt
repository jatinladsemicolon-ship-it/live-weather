package com.jaydippatel.common.presentation.shimmer

object LoadTiming {

    const val DEFAULT_SHOW_DELAY_MS = 200L
    const val DEFAULT_MIN_VISIBLE_MS = 500L
    const val DEFAULT_CROSSFADE_MS = 200L

    fun shouldSkipSkeleton(
        elapsedSinceLoadStartMs: Long,
        delayMs: Long = DEFAULT_SHOW_DELAY_MS
    ): Boolean = elapsedSinceLoadStartMs < delayMs

    fun remainingMinVisibleMs(
        skeletonShownForMs: Long,
        minVisibleMs: Long = DEFAULT_MIN_VISIBLE_MS
    ): Long = (minVisibleMs - skeletonShownForMs).coerceAtLeast(0L)
}
