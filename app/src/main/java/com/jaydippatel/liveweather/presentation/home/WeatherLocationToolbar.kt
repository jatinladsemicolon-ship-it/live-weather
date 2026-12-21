package com.jaydippatel.liveweather.presentation.home

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import com.jaydippatel.liveweather.databinding.ViewWeatherLocationToolbarBinding

class WeatherLocationToolbar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val binding = ViewWeatherLocationToolbarBinding.inflate(
        LayoutInflater.from(context),
        this
    )

    fun bindLocation(cityRegion: String, country: String) {
        binding.tvCityRegion.text = cityRegion
        binding.tvCountry.text = country
    }

    fun setOnLocationClickListener(listener: View.OnClickListener?) {
        binding.layoutLocationHeader.setOnClickListener(listener)
    }

    fun setOnSearchClickListener(listener: View.OnClickListener?) {
        binding.btnSearch.setOnClickListener(listener)
    }

    fun setOnSettingsClickListener(listener: View.OnClickListener?) {
        binding.btnSettings.setOnClickListener(listener)
    }
}
