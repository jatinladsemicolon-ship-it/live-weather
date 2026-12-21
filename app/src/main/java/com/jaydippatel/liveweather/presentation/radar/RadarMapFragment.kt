package com.jaydippatel.liveweather.presentation.radar

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.SeekBar
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jaydippatel.common.extension.setSafeClickListener
import com.jaydippatel.common.extension.setVisibleAnimated
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.data.radar.WeatherMapTileUrlBuilder
import com.jaydippatel.liveweather.databinding.DialogRadarLayersBinding
import com.jaydippatel.liveweather.databinding.FragmentRadarMapBinding
import com.jaydippatel.liveweather.domain.model.RadarWeatherLayer
import com.jaydippatel.liveweather.domain.model.WeatherOverview
import com.jaydippatel.liveweather.presentation.home.HomeViewModel
import com.jaydippatel.liveweather.presentation.search.SearchLocationActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Radar is intentionally a self-contained map feature. MapLibre is confined to this
 * fragment, and WeatherAPI tile construction lives behind WeatherMapTileUrlBuilder.
 */
@AndroidEntryPoint
internal class RadarMapFragment : BaseFragment<FragmentRadarMapBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentRadarMapBinding
        get() = FragmentRadarMapBinding::inflate

    private val radarViewModel: RadarViewModel by activityViewModels()
    private val homeViewModel: HomeViewModel by activityViewModels()
    private val radarLayerChipAdapter by lazy {
        RadarLayerChipAdapter(radarViewModel::selectLayer)
    }

    private var mapView: MapView? = null
    private var map: MapLibreMap? = null
    private var mapStyle: Style? = null
    private var mapInitializationRequested = false
    private var latestState = RadarUiState()
    private var latestWeather: WeatherOverview? = null
    private var lastCameraLocation: RadarLocation? = null
    private var isFullscreen = false
    private var hasShownNowHint = false

    private val searchLocationLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        if (data.getBooleanExtra(
                SearchLocationActivity.EXTRA_RADAR_USE_CURRENT_WEATHER_LOCATION,
                false
            )
        ) {
            radarViewModel.clearLocation()
            lastCameraLocation = null
            currentLocation()?.let { centerMap(it.latitude, it.longitude) }
            return@registerForActivityResult
        }
        val latitude = data.getDoubleExtra(SearchLocationActivity.EXTRA_RADAR_LATITUDE, Double.NaN)
        val longitude = data.getDoubleExtra(SearchLocationActivity.EXTRA_RADAR_LONGITUDE, Double.NaN)
        if (!latitude.isFinite() || !longitude.isFinite()) return@registerForActivityResult

        val name = data.getStringExtra(SearchLocationActivity.EXTRA_RADAR_LOCATION_NAME)
            .orEmpty()
            .ifBlank { getString(R.string.radar_search_result_location) }
        radarViewModel.selectLocation(RadarLocation(name, latitude, longitude))
        centerMap(latitude, longitude)
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        mapView = binding.radarMapView
        mapView?.onCreate(savedInstanceState)
        setupLayerChips()
        setupMapControls()
        observeRadarState()
        observeWeather()
    }

    override fun onStart() {
        super.onStart()
        mapView?.onStart()
    }

    override fun onResume() {
        super.onResume()
        mapView?.onResume()
    }

    override fun onPause() {
        mapView?.onPause()
        super.onPause()
    }

    override fun onStop() {
        radarViewModel.stopPlayback()
        mapView?.onStop()
        super.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView?.onLowMemory()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        mapView?.onSaveInstanceState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        binding.tvRadarNowHint.animate().cancel()
        mapView?.onDestroy()
        mapView = null
        map = null
        mapStyle = null
        mapInitializationRequested = false
        super.onDestroyView()
    }

    private fun setupMapControls() {
        binding.btnRadarSearch.setSafeClickListener {
            searchLocationLauncher.launch(
                Intent(requireContext(), SearchLocationActivity::class.java).putExtra(
                    SearchLocationActivity.EXTRA_RETURN_TO_RADAR,
                    true
                )
            )
        }
        binding.btnRadarLayers.setSafeClickListener { showLayersSheet() }
        binding.btnRadarRecenter.setSafeClickListener {
            currentLocation()?.let { centerMap(it.latitude, it.longitude) }
        }
        binding.btnRadarZoomIn.setSafeClickListener {
            map?.animateCamera(CameraUpdateFactory.zoomIn())
        }
        binding.btnRadarZoomOut.setSafeClickListener {
            map?.animateCamera(CameraUpdateFactory.zoomOut())
        }
        binding.btnRadarFullscreen.setSafeClickListener {
            isFullscreen = !isFullscreen
            binding.rvRadarLayers.isVisible = true
            binding.cardRadarTimeline.isVisible = true
            binding.layoutRadarTopBar.setVisibleAnimated(!isFullscreen)
            binding.cardRadarLegend.setVisibleAnimated(!isFullscreen)
            binding.layoutRadarTimeLabels.setVisibleAnimated(!isFullscreen)
            binding.llTrack.setVisibleAnimated(!isFullscreen)
            binding.btnRadarFullscreen.setImageResource(
                if (isFullscreen) R.drawable.ic_screen_min else R.drawable.ic_screen_full
            )
            binding.btnRadarFullscreen.contentDescription =
                getString(
                    if (isFullscreen) {
                        R.string.radar_exit_fullscreen
                    } else {
                        R.string.radar_toggle_fullscreen
                    }
                )
        }
        binding.btnRadarPlayback.setSafeClickListener { radarViewModel.togglePlayback() }
        binding.seekRadarTime.max = MAX_FORECAST_HOURS
        binding.seekRadarTime.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) radarViewModel.selectHourOffset(progress)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            }
        )
        showNowHint()
    }

    private fun setupLayerChips() {
        binding.rvRadarLayers.layoutManager = LinearLayoutManager(
            requireContext(),
            LinearLayoutManager.HORIZONTAL,
            false
        )
        binding.rvRadarLayers.adapter = radarLayerChipAdapter
        binding.rvRadarLayers.addOnItemTouchListener(
            object : androidx.recyclerview.widget.RecyclerView.SimpleOnItemTouchListener() {
                override fun onInterceptTouchEvent(
                    rv: androidx.recyclerview.widget.RecyclerView,
                    e: android.view.MotionEvent
                ): Boolean {
                    when (e.actionMasked) {
                        android.view.MotionEvent.ACTION_DOWN,
                        android.view.MotionEvent.ACTION_MOVE ->
                            rv.parent?.requestDisallowInterceptTouchEvent(true)
                        android.view.MotionEvent.ACTION_UP,
                        android.view.MotionEvent.ACTION_CANCEL ->
                            rv.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    return false
                }
            }
        )
        radarLayerChipAdapter.submitList(
            RADAR_LAYER_CHIPS.map { it.copy(isSelected = it.layer == latestState.layer) }
        )
    }

    private fun showNowHint() {
        if (hasShownNowHint) return
        hasShownNowHint = true
        binding.tvRadarNowHint.apply {
            alpha = 1f
            isVisible = true
            animate()
                .alpha(0f)
                .setStartDelay(NOW_HINT_VISIBLE_DURATION_MS)
                .setDuration(NOW_HINT_FADE_DURATION_MS)
                .withEndAction {
                    isVisible = false
                    alpha = 1f
                }
        }
    }

    private fun observeRadarState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                radarViewModel.uiState.collect { state ->
                    val themeChanged = latestState.theme != state.theme
                    latestState = state
                    bindRadarState(state)
                    when {
                        map == null -> initializeMap()
                        themeChanged -> loadMapTheme(state.theme)
                        else -> updateMapLayers()
                    }

                    currentLocation()?.let { location ->
                        if (lastCameraLocation != location) {
                            lastCameraLocation = location
                            centerMap(location.latitude, location.longitude)
                        }
                    }
                }
            }
        }
    }

    private fun observeWeather() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                homeViewModel.uiState.collect { state ->
                    latestWeather = state.weather
                    bindRadarLocationLabel()
                    val location = currentLocation()
                    if (location != null && lastCameraLocation != location) {
                        lastCameraLocation = location
                        centerMap(location.latitude, location.longitude)
                    }
                    updateMapLayers()
                }
            }
        }
    }

    private fun initializeMap() {
        if (mapInitializationRequested) return
        mapInitializationRequested = true
        mapView?.getMapAsync { readyMap ->
            map = readyMap
            readyMap.uiSettings.isAttributionEnabled = true
            readyMap.uiSettings.isLogoEnabled = true
            currentLocation()?.let { location ->
                lastCameraLocation = location
                readyMap.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(location.latitude, location.longitude),
                        INITIAL_ZOOM
                    )
                )
            } ?: readyMap.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(DEFAULT_LATITUDE, DEFAULT_LONGITUDE),
                    DEFAULT_ZOOM
                )
            )
            loadMapTheme(latestState.theme)
        }
    }

    private fun loadMapTheme(theme: RadarMapTheme) {
        map?.setStyle(Style.Builder().fromUri(theme.styleUrl)) { loadedStyle ->
            if (latestState.theme != theme) return@setStyle
            mapStyle = loadedStyle
            updateMapLayers()
        }
    }

    private fun updateMapLayers() {
        val style = mapStyle ?: return
        val location = currentLocation()

        style.getLayer(WEATHER_LAYER_ID)?.let(style::removeLayer)
        style.getSource(WEATHER_SOURCE_ID)?.let(style::removeSource)

        val frameTime = WeatherMapTileUrlBuilder.frameTimeMillis(latestState.hourOffset)
        val tileUrl = WeatherMapTileUrlBuilder.build(latestState.layer, frameTime)
        val tileSet = TileSet(TILE_JSON_VERSION, tileUrl).apply {
            name = latestState.layer.title
            attribution = getString(R.string.radar_attribution)
            scheme = XYZ_TILE_SCHEME
        }
        style.addSource(RasterSource(WEATHER_SOURCE_ID, tileSet, TILE_SIZE))
        style.addLayer(
            RasterLayer(WEATHER_LAYER_ID, WEATHER_SOURCE_ID).withProperties(
                PropertyFactory.rasterOpacity(WEATHER_LAYER_OPACITY),
                PropertyFactory.rasterResampling(Property.RASTER_RESAMPLING_LINEAR),
                PropertyFactory.rasterFadeDuration(0f)
            )
        )

        style.getLayer(LOCATION_LAYER_ID)?.let(style::removeLayer)
        style.getSource(LOCATION_SOURCE_ID)?.let(style::removeSource)
        if (location != null) {
            style.addSource(
                GeoJsonSource(
                    LOCATION_SOURCE_ID,
                    Feature.fromGeometry(Point.fromLngLat(location.longitude, location.latitude))
                )
            )
            style.addLayer(
                CircleLayer(LOCATION_LAYER_ID, LOCATION_SOURCE_ID).withProperties(
                    PropertyFactory.circleRadius(LOCATION_MARKER_RADIUS),
                    PropertyFactory.circleColor(LOCATION_MARKER_COLOR),
                    PropertyFactory.circleStrokeColor(LOCATION_MARKER_STROKE_COLOR),
                    PropertyFactory.circleStrokeWidth(LOCATION_MARKER_STROKE_WIDTH)
                )
            )
        }
    }

    private fun bindRadarState(state: RadarUiState) {
        bindLayerChips(state.layer)
        bindRadarLegend(state.layer)
        binding.cardRadarLegend.isVisible = !isFullscreen
        binding.seekRadarTime.progress = state.hourOffset
        binding.btnRadarPlayback.setImageResource(
            if (state.isPlaying) R.drawable.ic_radar_pause else R.drawable.ic_radar_play
        )
        binding.btnRadarPlayback.contentDescription = getString(
            if (state.isPlaying) R.string.radar_pause else R.string.radar_play
        )
        val frameTime = WeatherMapTileUrlBuilder.frameTimeMillis(state.hourOffset)
        val utcTime = SimpleDateFormat(TIME_PATTERN, Locale.getDefault())
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(frameTime))
        binding.tvRadarSelectedTime.text = if (state.hourOffset == 0) {
            getString(R.string.radar_time_now_format, utcTime)
        } else {
            getString(R.string.radar_time_offset_format, state.hourOffset, utcTime)
        }
        bindRadarLocationLabel()
    }

    private fun bindRadarLegend(layer: RadarWeatherLayer) {
        val gradientColors: IntArray
        val labels: Array<String>
        val tickColors: IntArray
        val descriptionRes: Int

        when (layer) {
            RadarWeatherLayer.PRECIPITATION -> {
                gradientColors = intArrayOf(
                    Color.rgb(38, 112, 244),
                    Color.rgb(30, 190, 118),
                    Color.rgb(255, 220, 48),
                    Color.rgb(242, 82, 45),
                    Color.rgb(177, 42, 196)
                )
                labels = arrayOf(
                    getString(R.string.radar_intensity_light),
                    getString(R.string.radar_intensity_moderate),
                    getString(R.string.radar_intensity_heavy),
                    getString(R.string.radar_intensity_extreme)
                )
                tickColors = intArrayOf(
                    Color.rgb(38, 112, 244),
                    Color.rgb(30, 190, 118),
                    Color.rgb(255, 220, 48),
                    Color.rgb(177, 42, 196)
                )
                descriptionRes = R.string.radar_precipitation_legend_description
            }

            RadarWeatherLayer.TEMPERATURE -> {
                gradientColors = intArrayOf(
                    Color.rgb(0, 2, 133),
                    Color.rgb(0, 51, 183),
                    Color.rgb(0, 106, 241),
                    Color.rgb(78, 190, 255),
                    Color.rgb(137, 255, 197),
                    Color.rgb(231, 255, 22),
                    Color.rgb(255, 119, 0),
                    Color.rgb(255, 8, 0)
                )
                labels = resources.getStringArray(R.array.radar_temperature_legend_ticks)
                tickColors = intArrayOf(
                    Color.rgb(0, 2, 133),
                    Color.rgb(0, 106, 241),
                    Color.rgb(137, 255, 197),
                    Color.rgb(255, 8, 0)
                )
                descriptionRes = R.string.radar_temperature_legend_description
            }

            RadarWeatherLayer.WIND -> {
                gradientColors = intArrayOf(
                    Color.rgb(239, 248, 255),
                    Color.rgb(137, 194, 255),
                    Color.rgb(65, 156, 255),
                    Color.rgb(255, 198, 0),
                    Color.rgb(244, 60, 0),
                    Color.rgb(206, 0, 58),
                    Color.rgb(165, 0, 102),
                    Color.rgb(142, 0, 119)
                )
                labels = resources.getStringArray(R.array.radar_wind_legend_ticks)
                tickColors = intArrayOf(
                    Color.rgb(65, 156, 255),
                    Color.rgb(255, 198, 0),
                    Color.rgb(206, 0, 58),
                    Color.rgb(142, 0, 119)
                )
                descriptionRes = R.string.radar_wind_legend_description
            }

            RadarWeatherLayer.PRESSURE -> {
                gradientColors = intArrayOf(
                    Color.rgb(122, 21, 141),
                    Color.rgb(162, 34, 154),
                    Color.rgb(94, 73, 193),
                    Color.rgb(0, 130, 242),
                    Color.rgb(98, 201, 255),
                    Color.rgb(223, 236, 212),
                    Color.rgb(251, 166, 66),
                    Color.rgb(223, 59, 33)
                )
                labels = resources.getStringArray(R.array.radar_pressure_legend_ticks)
                tickColors = intArrayOf(
                    Color.rgb(122, 21, 141),
                    Color.rgb(0, 130, 242),
                    Color.rgb(98, 201, 255),
                    Color.rgb(223, 59, 33)
                )
                descriptionRes = R.string.radar_pressure_legend_description
            }
        }

        binding.viewRadarLegendGradient.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            gradientColors
        ).apply {
            cornerRadius = resources.displayMetrics.density * 4
        }
        binding.viewRadarLegendGradient.contentDescription = getString(descriptionRes)

        listOf(
            binding.tvRadarLegendStart to binding.viewRadarLegendStartDot,
            binding.tvRadarLegendSecond to binding.viewRadarLegendSecondDot,
            binding.tvRadarLegendThird to binding.viewRadarLegendThirdDot,
            binding.tvRadarLegendEnd to binding.viewRadarLegendEndDot
        ).forEachIndexed { index, (label, dot) ->
            label.text = labels[index]
            dot.backgroundTintList = ColorStateList.valueOf(tickColors[index])
        }
    }

    private fun bindRadarLocationLabel() {
        val selectedLocation = currentLocation()
        binding.btnRadarSearch.text = selectedLocation?.name
            ?: getString(R.string.radar_search_location)
    }

    private fun showLayersSheet() {
        val sheetBinding = DialogRadarLayersBinding.inflate(layoutInflater)
        val sheet = BottomSheetDialog(requireContext())
        sheet.setContentView(sheetBinding.root)
        bindLayerSheetSelection(sheetBinding, latestState.layer, latestState.theme)

        sheetBinding.textRadarThemeLight.setSafeClickListener {
            radarViewModel.selectTheme(RadarMapTheme.LIGHT)
            bindLayerSheetSelection(sheetBinding, latestState.layer, RadarMapTheme.LIGHT)
            closeBottomSheet(sheet)
        }
        sheetBinding.cardRadarThemePreviewLight.setSafeClickListener {
            sheetBinding.textRadarThemeLight.performClick()
            closeBottomSheet(sheet)
        }
        sheetBinding.textRadarThemeDark.setSafeClickListener {
            radarViewModel.selectTheme(RadarMapTheme.DARK)
            bindLayerSheetSelection(sheetBinding, latestState.layer, RadarMapTheme.DARK)
            closeBottomSheet(sheet)
        }
        sheetBinding.cardRadarThemePreviewDark.setSafeClickListener {
            sheetBinding.textRadarThemeDark.performClick()
            closeBottomSheet(sheet)
        }
        sheetBinding.textRadarThemeGrayscale.setSafeClickListener {
            radarViewModel.selectTheme(RadarMapTheme.GRAYSCALE)
            bindLayerSheetSelection(sheetBinding, latestState.layer, RadarMapTheme.GRAYSCALE)
            closeBottomSheet(sheet)
        }
        sheetBinding.cardRadarThemePreviewGrayscale.setSafeClickListener {
            sheetBinding.textRadarThemeGrayscale.performClick()
            closeBottomSheet(sheet)
        }
        sheetBinding.cardRadarLayerPrecipitation.setSafeClickListener {
            radarViewModel.selectLayer(RadarWeatherLayer.PRECIPITATION)
            bindLayerSheetSelection(sheetBinding, RadarWeatherLayer.PRECIPITATION, latestState.theme)
            closeBottomSheet(sheet)
        }
        sheetBinding.cardRadarLayerTemperature.setSafeClickListener {
            radarViewModel.selectLayer(RadarWeatherLayer.TEMPERATURE)
            bindLayerSheetSelection(sheetBinding, RadarWeatherLayer.TEMPERATURE, latestState.theme)
            closeBottomSheet(sheet)
        }
        sheetBinding.cardRadarLayerWind.setSafeClickListener {
            radarViewModel.selectLayer(RadarWeatherLayer.WIND)
            bindLayerSheetSelection(sheetBinding, RadarWeatherLayer.WIND, latestState.theme)
            closeBottomSheet(sheet)
        }
        sheetBinding.cardRadarLayerPressure.setSafeClickListener {
            radarViewModel.selectLayer(RadarWeatherLayer.PRESSURE)
            bindLayerSheetSelection(sheetBinding, RadarWeatherLayer.PRESSURE, latestState.theme)
            closeBottomSheet(sheet)
        }
        sheet.show()
    }

    private fun closeBottomSheet(sheet: BottomSheetDialog) {
        lifecycleScope.launch {
            delay(500L)
            sheet.dismiss()
        }
    }

    private fun bindLayerChips(layer: RadarWeatherLayer) {
        radarLayerChipAdapter.submitList(
            RADAR_LAYER_CHIPS.map { it.copy(isSelected = it.layer == layer) }
        )
    }

    private fun bindLayerSheetSelection(
        sheet: DialogRadarLayersBinding,
        layer: RadarWeatherLayer,
        theme: RadarMapTheme
    ) {
        val selectedColor = ContextCompat.getColor(requireContext(), R.color.dialog_primary)
        val unselectedThemeColor = Color.parseColor("#1B1F2A")

        listOf(
            sheet.textRadarThemeLight to (theme == RadarMapTheme.LIGHT),
            sheet.textRadarThemeDark to (theme == RadarMapTheme.DARK),
            sheet.textRadarThemeGrayscale to (theme == RadarMapTheme.GRAYSCALE)
        ).forEach { (label, isSelected) ->
            label.setTextColor(if (isSelected) selectedColor else unselectedThemeColor)
            label.isSelected = isSelected
        }
        listOf(
            sheet.cardRadarThemePreviewLight to (theme == RadarMapTheme.LIGHT),
            sheet.cardRadarThemePreviewDark to (theme == RadarMapTheme.DARK),
            sheet.cardRadarThemePreviewGrayscale to (theme == RadarMapTheme.GRAYSCALE)
        ).forEach { (card, isSelected) ->
            card.strokeColor = if (isSelected) {
                selectedColor
            } else {
                ContextCompat.getColor(requireContext(), R.color.card_border_unselected)
            }
            card.strokeWidth = resources.displayMetrics.density
                .times(if (isSelected) 2f else 1f)
                .toInt()
            card.isSelected = isSelected
        }

        val layerCards = listOf(
            Triple(sheet.cardRadarLayerPrecipitation, sheet.indicatorRadarLayerPrecipitation, RadarWeatherLayer.PRECIPITATION),
            Triple(sheet.cardRadarLayerTemperature, sheet.indicatorRadarLayerTemperature, RadarWeatherLayer.TEMPERATURE),
            Triple(sheet.cardRadarLayerWind, sheet.indicatorRadarLayerWind, RadarWeatherLayer.WIND),
            Triple(sheet.cardRadarLayerPressure, sheet.indicatorRadarLayerPressure, RadarWeatherLayer.PRESSURE)
        )
        layerCards.forEach { (card, indicator, cardLayer) ->
            val isSelected = cardLayer == layer
            card.strokeWidth = 0
            card.setCardBackgroundColor(Color.WHITE)
            card.isSelected = isSelected
            indicator.setImageResource(
                if (isSelected) {
                    R.drawable.ic_radio_selected
                } else {
                    R.drawable.ic_radio_unselected
                }
            )
        }
    }

    private fun centerMap(latitude: Double, longitude: Double) {
        map?.animateCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(latitude, longitude),
                INITIAL_ZOOM
            )
        )
    }

    private fun currentLocation(): RadarLocation? =
        latestState.location ?: latestWeather?.let { weather ->
            RadarLocation(
                name = weather.cityRegionDisplay.ifBlank {
                    getString(R.string.radar_current_location)
                },
                latitude = weather.latitude,
                longitude = weather.longitude
            )
        }

    private companion object {
        const val WEATHER_SOURCE_ID = "weather-api-forecast-source"
        const val WEATHER_LAYER_ID = "weather-api-forecast-layer"
        const val LOCATION_SOURCE_ID = "selected-weather-location-source"
        const val LOCATION_LAYER_ID = "selected-weather-location-layer"
        const val TILE_SIZE = 256
        const val TILE_JSON_VERSION = "2.2.0"
        const val XYZ_TILE_SCHEME = "xyz"
        const val INITIAL_ZOOM = 6.5
        const val DEFAULT_LATITUDE = 22.0
        const val DEFAULT_LONGITUDE = 79.0
        const val DEFAULT_ZOOM = 4.5
        const val MAX_FORECAST_HOURS = 72
        const val NOW_HINT_VISIBLE_DURATION_MS = 1_600L
        const val NOW_HINT_FADE_DURATION_MS = 350L
        const val TIME_PATTERN = "HH:mm"
        const val WEATHER_LAYER_OPACITY = 0.72f
        const val LOCATION_MARKER_RADIUS = 8f
        const val LOCATION_MARKER_COLOR = "#1685FF"
        const val LOCATION_MARKER_STROKE_COLOR = "#FFFFFF"
        const val LOCATION_MARKER_STROKE_WIDTH = 2f

        val RADAR_LAYER_CHIPS = listOf(
            RadarLayerChipItem(
                RadarWeatherLayer.PRECIPITATION,
                R.string.radar_chip_rain,
                R.drawable.ic_st_weather
            ),
            RadarLayerChipItem(
                RadarWeatherLayer.TEMPERATURE,
                R.string.radar_layer_temperature,
                R.drawable.ic_detail_dew_point
            ),
            RadarLayerChipItem(
                RadarWeatherLayer.WIND,
                R.string.radar_layer_wind,
                R.drawable.ic_st_wind
            ),
            RadarLayerChipItem(
                RadarWeatherLayer.PRESSURE,
                R.string.radar_layer_pressure,
                R.drawable.ic_detail_visibility
            )
        )
    }
}
