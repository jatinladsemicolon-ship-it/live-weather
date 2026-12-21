package com.jaydippatel.liveweather.presentation.cities

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.ConfirmationDialogFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityCityAddedBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CityAddedActivity : BaseActivity<ActivityCityAddedBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCityAddedBinding
        get() = ActivityCityAddedBinding::inflate

    private val viewModel: CityAddedViewModel by viewModels()

    override fun onCreated(savedInstanceState: Bundle?) {
        val cityId = intent.getStringExtra(EXTRA_CITY_ID).orEmpty()
        val cityName = intent.getStringExtra(EXTRA_CITY_NAME).orEmpty()
        binding.tvCityName.text = cityName
        setupDialogResults()
        binding.btnDone.setOnClickListener { showDefaultPrompt(cityId, cityName) }
        observeEvents()
    }

    private fun showDefaultPrompt(cityId: String, cityName: String) {
        if (supportFragmentManager.findFragmentByTag(ConfirmationDialogFragment.TAG) != null) return

        ConfirmationDialogFragment.newInstance(
            title = getString(R.string.set_city_as_default_title, cityName),
            iconRes = R.drawable.ic_start,
            iconTintRes = 0,
            positiveLabel = getString(R.string.set_default),
            negativeLabel = getString(R.string.not_now),
            resultKey = SET_DEFAULT_RESULT_KEY,
            resultPayload = Bundle().apply { putString(RESULT_CITY_ID, cityId) }
        ).show(supportFragmentManager, ConfirmationDialogFragment.TAG)
    }

    private fun setupDialogResults() {
        supportFragmentManager.setFragmentResultListener(
            SET_DEFAULT_RESULT_KEY,
            this
        ) { _, result ->
            val cityId = result.getBundle(ConfirmationDialogFragment.RESULT_PAYLOAD)
                ?.getString(RESULT_CITY_ID)
            if (result.getBoolean(ConfirmationDialogFragment.RESULT_CONFIRMED) && cityId != null) {
                viewModel.setAsDefault(cityId)
            } else {
                viewModel.returnWithoutSettingDefault()
            }
        }
    }

    private fun observeEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEvent.collect { event ->
                    when (event) {
                        CityAddedUiEvent.ReturnToManageCities -> finish()
                        CityAddedUiEvent.ShowError ->
                            showSnackbar(getString(R.string.manage_cities_action_error))
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_CITY_ID = "extra_saved_city_id"
        const val EXTRA_CITY_NAME = "extra_saved_city_name"
        private const val SET_DEFAULT_RESULT_KEY = "set_default_city_confirmation"
        private const val RESULT_CITY_ID = "city_id"
    }
}
