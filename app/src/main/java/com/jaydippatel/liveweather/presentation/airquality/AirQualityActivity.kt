package com.jaydippatel.liveweather.presentation.airquality

import android.os.Bundle
import android.view.LayoutInflater
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.databinding.ActivityAirQualityBinding
import com.jaydippatel.liveweather.domain.model.AirQualityLevel
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class AirQualityActivity : BaseActivity<ActivityAirQualityBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityAirQualityBinding
        get() = ActivityAirQualityBinding::inflate

    override fun onCreated(savedInstanceState: Bundle?) {
        val score = intent.getIntExtra(EXTRA_AQI_SCORE, INVALID_SCORE)
        val levelName = intent.getStringExtra(EXTRA_AQI_LEVEL)
        val level = AirQualityLevel.entries.firstOrNull { it.name == levelName }
        if (score < 0 || level == null) {
            finish()
            return
        }

        setupToolbar()
        bindCurrentAirQuality(score, level)
        setupCategoryList(level)
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
    }

    private fun bindCurrentAirQuality(score: Int, level: AirQualityLevel) {
        val category = AirQualityCategories.forLevel(level)
        val color = ContextCompat.getColor(this, category.colorRes)
        binding.progressAqi.progress = score.coerceIn(0, MAX_AQI_SCORE)
        binding.tvAqiScore.text = String.format(Locale.getDefault(), "%d", score)
        binding.tvAqiStatus.setText(category.titleRes)
        binding.tvAqiStatus.setTextColor(color)
        binding.tvAqiDescription.setText(category.summaryRes)
        binding.progressAqi.setIndicatorColor(color)
        binding.progressAqi.trackColor =
            ContextCompat.getColor(this, category.trackColorRes)
        binding.tvAqiLabel.setText(R.string.aqi_label)
    }

    private fun setupCategoryList(level: AirQualityLevel) {
        binding.rvAqiCategories.apply {
            layoutManager = LinearLayoutManager(this@AirQualityActivity)
            adapter = AirQualityCategoryAdapter(level).also {
                it.submitList(AirQualityCategories.all)
            }
            isNestedScrollingEnabled = false
        }
    }

    companion object {
        const val EXTRA_AQI_SCORE = "extra_aqi_score"
        const val EXTRA_AQI_LEVEL = "extra_aqi_level"

        private const val INVALID_SCORE = -1
        private const val MAX_AQI_SCORE = 500
    }
}
