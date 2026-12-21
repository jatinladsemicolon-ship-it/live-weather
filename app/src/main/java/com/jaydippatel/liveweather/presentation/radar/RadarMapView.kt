package com.jaydippatel.liveweather.presentation.radar

import android.content.Context
import android.util.AttributeSet
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapView

internal class RadarMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : MapView(initializeMapLibre(context), attrs) {

    companion object {
        private fun initializeMapLibre(context: Context): Context {
            // MapView validates SDK initialization from its constructor.
            MapLibre.getInstance(context.applicationContext)
            return context
        }
    }
}
