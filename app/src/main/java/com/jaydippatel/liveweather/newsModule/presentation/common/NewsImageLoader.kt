package com.jaydippatel.liveweather.newsModule.presentation.common

import android.view.View
import android.widget.ImageView
import androidx.core.view.isVisible
import coil.dispose
import coil.load
import coil.transform.RoundedCornersTransformation
import com.jaydippatel.liveweather.newsModule.core.NewsConstants

object NewsImageLoader {

    fun loadOptionalImage(
        imageView: ImageView,
        containerView: View,
        imageUrl: String?,
        topCornerRadiusDp: Float = 0f,
        getBoundUrl: () -> String?
    ) {
        val cleanUrl = imageUrl?.trim()?.takeIf { it.isNotEmpty() }
        imageView.dispose()
        imageView.setImageDrawable(null)

        if (cleanUrl == null) {
            containerView.isVisible = false
            return
        }

        containerView.isVisible = true
        imageView.isVisible = true
        val topRadiusPx = topCornerRadiusDp * imageView.resources.displayMetrics.density
        imageView.load(cleanUrl) {
            addHeader("User-Agent", NewsConstants.HTTP_USER_AGENT)
            if (topRadiusPx > 0f) {
                transformations(RoundedCornersTransformation(topRadiusPx, topRadiusPx, 0f, 0f))
            }
            crossfade(true)
            listener(
                onError = { _, _ ->
                    if (getBoundUrl() == cleanUrl) {
                        imageView.setImageDrawable(null)
                        containerView.isVisible = false
                    }
                }
            )
        }
    }

    fun loadImageWithPlaceholder(
        imageView: ImageView,
        placeholderView: View,
        imageUrl: String?,
        topCornerRadiusDp: Float = 0f,
        getBoundUrl: () -> String?
    ) {
        val cleanUrl = imageUrl?.trim()?.takeIf { it.isNotEmpty() }
        imageView.dispose()
        imageView.setImageDrawable(null)
        placeholderView.isVisible = true

        if (cleanUrl == null) {
            imageView.isVisible = false
            return
        }

        imageView.isVisible = true
        val topRadiusPx = topCornerRadiusDp * imageView.resources.displayMetrics.density
        imageView.load(cleanUrl) {
            addHeader("User-Agent", NewsConstants.HTTP_USER_AGENT)
            if (topRadiusPx > 0f) {
                transformations(RoundedCornersTransformation(topRadiusPx, topRadiusPx, 0f, 0f))
            }
            crossfade(true)
            listener(
                onSuccess = { _, _ ->
                    if (getBoundUrl() == cleanUrl) {
                        placeholderView.isVisible = false
                    }
                },
                onError = { _, _ ->
                    if (getBoundUrl() == cleanUrl) {
                        imageView.setImageDrawable(null)
                        imageView.isVisible = false
                        placeholderView.isVisible = true
                    }
                }
            )
        }
    }

    fun clear(imageView: ImageView, containerView: View) {
        imageView.dispose()
        imageView.setImageDrawable(null)
        containerView.isVisible = false
    }

    fun clearWithPlaceholder(imageView: ImageView, placeholderView: View) {
        imageView.dispose()
        imageView.setImageDrawable(null)
        imageView.isVisible = false
        placeholderView.isVisible = true
    }
}
