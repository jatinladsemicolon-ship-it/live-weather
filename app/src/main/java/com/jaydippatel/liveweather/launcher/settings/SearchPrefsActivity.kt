package com.jaydippatel.liveweather.launcher.settings

import android.os.Bundle
import com.jaydippatel.liveweather.launcher.config.launcherConfig
import com.jaydippatel.liveweather.databinding.ActivitySearchSettingBinding
import com.jaydippatel.liveweather.R

class SearchPrefsActivity :
    BaseSettingsActivity<ActivitySearchSettingBinding>(ActivitySearchSettingBinding::inflate) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.btnBack.setOnClickListener { finish() }
        setupSearchEngine()
    }

    private fun setupSearchEngine() {
        val engines = listOf("Google", "Bing", "DuckDuckGo", "Yahoo")
        binding.tvSearchEngineValue.text = launcherConfig.searchEngine
        binding.cardSearchEngine.setOnClickListener {
            val currentEngine = launcherConfig.searchEngine
            val initialIndex = engines.indexOfFirst { it.equals(currentEngine, ignoreCase = true) }
                .coerceAtLeast(0)
            OptionRadioDialog(
                activity = this,
                title = getString(R.string.search_engine),
                options = engines,
                selectedIndex = initialIndex
            ) { selectedIndex ->
                val chosenEngine = engines[selectedIndex]
                launcherConfig.searchEngine = chosenEngine
                binding.tvSearchEngineValue.text = chosenEngine
            }.show()
        }
    }
}
