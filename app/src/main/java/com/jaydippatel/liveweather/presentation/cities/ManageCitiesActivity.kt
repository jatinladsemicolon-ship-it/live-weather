package com.jaydippatel.liveweather.presentation.cities

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.ConfirmationDialogFragment
import com.jaydippatel.common.presentation.dialog.NoInternetDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityManageCitiesBinding
import com.jaydippatel.liveweather.domain.model.SavedCity
import com.jaydippatel.liveweather.presentation.common.LocationAcquiringController
import com.jaydippatel.liveweather.presentation.home.MainActivity
import com.jaydippatel.liveweather.presentation.settings.WeatherSettingsPreferences
import com.jaydippatel.liveweather.presentation.search.SearchLocationActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ManageCitiesActivity : BaseActivity<ActivityManageCitiesBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityManageCitiesBinding
        get() = ActivityManageCitiesBinding::inflate

    private val viewModel: ManageCitiesViewModel by viewModels()
    private val weatherSettings by lazy { WeatherSettingsPreferences(appPreferences) }
    private val cityAdapter: SavedCityAdapter by lazy {
        SavedCityAdapter(
            onRemoveClick = ::showRemoveCityConfirmation,
            onCityClick = ::selectCity,
            onDefaultClick = ::showDefaultCityConfirmation,
            onDragHandleTouch = { holder ->
                if (viewModel.uiState.value.isEditing) {
                    cityAdapter.beginReorder()
                    itemTouchHelper.startDrag(holder)
                }
            }
        )
    }

    private lateinit var itemTouchHelper: ItemTouchHelper
    private val locationAcquiringController by lazy {
        LocationAcquiringController(
            activity = this,
            onCoordinatesAcquired = viewModel::addCityFromCoordinates,
            onErrorMessage = ::showSnackbar,
            onSearchManuallyClicked = { launchActivity<ManageCitySearchActivity>() }
        )
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        locationAcquiringController
        setupViews()
        setupDialogResults()
        observeState()
        observeEvents()
        observeDisplaySettings()
    }

    override fun onResume() {
        super.onResume()
        locationAcquiringController.onResume()
        if (::itemTouchHelper.isInitialized) viewModel.refreshWeatherIfStale()
    }

    private fun setupViews() {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnEdit.setOnClickListener {
            viewModel.setEditing(!viewModel.uiState.value.isEditing)
        }
        binding.cardCitySearch.setOnClickListener {
            launchActivity<ManageCitySearchActivity>()
        }
        binding.chipLocation.setOnClickListener {
            locationAcquiringController.start()
        }

        binding.rvSavedCities.adapter = cityAdapter
        itemTouchHelper = ItemTouchHelper(object : ItemTouchHelper.Callback() {
            override fun getMovementFlags(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int {
                if (!viewModel.uiState.value.isEditing) return makeMovementFlags(0, 0)
                return makeMovementFlags(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0)
            }

            override fun onMove(
                recyclerView: RecyclerView,
                source: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                if (source.itemViewType != target.itemViewType) return false
                cityAdapter.moveItem(source.bindingAdapterPosition, target.bindingAdapterPosition)
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun isLongPressDragEnabled(): Boolean = false

            override fun clearView(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ) {
                super.clearView(recyclerView, viewHolder)
                viewModel.saveOrder(cityAdapter.finishReorder())
            }
        })
        itemTouchHelper.attachToRecyclerView(binding.rvSavedCities)
    }

    private fun showRemoveCityConfirmation(city: SavedCity) {
        if (viewModel.uiState.value.cities.size <= 1) return
        if (supportFragmentManager.findFragmentByTag(ConfirmationDialogFragment.TAG) != null) return

        ConfirmationDialogFragment.newInstance(
            title = getString(R.string.remove_city_confirmation_title, city.name),
            iconRes = R.drawable.ic_delete,
            iconTintRes = R.color.city_remove,
            positiveLabel = getString(R.string.remove),
            negativeLabel = getString(R.string.cancel),
            positiveColorRes = R.color.city_remove,
            resultKey = REMOVE_CITY_RESULT_KEY,
            resultPayload = Bundle().apply { putString(RESULT_CITY_ID, city.id) }
        ).show(supportFragmentManager, ConfirmationDialogFragment.TAG)
    }

    private fun showDefaultCityConfirmation(city: SavedCity) {
        if (supportFragmentManager.findFragmentByTag(ConfirmationDialogFragment.TAG) != null) return

        ConfirmationDialogFragment.newInstance(
            title = getString(R.string.set_city_as_default_title, city.name),
            iconRes = R.drawable.ic_start,
            iconTintRes = 0,
            positiveLabel = getString(R.string.set_default),
            negativeLabel = getString(R.string.cancel),
            resultKey = SET_DEFAULT_RESULT_KEY,
            resultPayload = Bundle().apply { putString(RESULT_CITY_ID, city.id) }
        ).show(supportFragmentManager, ConfirmationDialogFragment.TAG)
    }

    private fun selectCity(city: SavedCity) {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(SearchLocationActivity.EXTRA_LAT, city.lat)
                putExtra(SearchLocationActivity.EXTRA_LON, city.lon)
                putExtra(SearchLocationActivity.EXTRA_CITY_NAME, city.name)
            }
        )
        finish()
    }

    private fun setupDialogResults() {
        supportFragmentManager.setFragmentResultListener(
            REMOVE_CITY_RESULT_KEY,
            this
        ) { _, result ->
            val cityId = result.getBundle(ConfirmationDialogFragment.RESULT_PAYLOAD)
                ?.getString(RESULT_CITY_ID)
            if (result.getBoolean(ConfirmationDialogFragment.RESULT_CONFIRMED) && cityId != null) {
                viewModel.removeCity(cityId)
            }
        }
        supportFragmentManager.setFragmentResultListener(
            SET_DEFAULT_RESULT_KEY,
            this
        ) { _, result ->
            val cityId = result.getBundle(ConfirmationDialogFragment.RESULT_PAYLOAD)
                ?.getString(RESULT_CITY_ID)
            if (result.getBoolean(ConfirmationDialogFragment.RESULT_CONFIRMED) && cityId != null) {
                viewModel.setDefaultCity(cityId)
            }
        }
        supportFragmentManager.setFragmentResultListener(
            NoInternetDialog.REQUEST_KEY,
            this
        ) { _, result ->
            if (result.getString(NoInternetDialog.RESULT_ACTION) == NoInternetDialog.ACTION_REFRESH) {
                viewModel.refreshWeatherIfStale()
            }
        }
    }

    private companion object {
        const val REMOVE_CITY_RESULT_KEY = "remove_saved_city_confirmation"
        const val SET_DEFAULT_RESULT_KEY = "set_saved_city_default_confirmation"
        const val RESULT_CITY_ID = "city_id"
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    cityAdapter.isEditing = state.isEditing
                    cityAdapter.submitList(state.cities)
                    binding.btnEdit.text = getString(
                        if (state.isEditing) R.string.done else R.string.edit
                    )
                    binding.chipLocation.isVisible = !state.isEditing
                    binding.cardEditTips.isVisible = state.isEditing && state.cities.isNotEmpty()
                    binding.tvEmptyCities.isVisible = !state.isLoading && state.cities.isEmpty()
                    binding.rvSavedCities.isVisible = state.cities.isNotEmpty()
                }
            }
        }
    }
    private fun observeDisplaySettings() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                weatherSettings.observeDisplaySettings().collect(cityAdapter::updateDisplaySettings)
            }
        }
    }


    private fun observeEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEvent.collect { event ->
                    when (event) {
                        ManageCitiesUiEvent.ShowActionError ->
                            showSnackbar(getString(R.string.manage_cities_action_error))
                        ManageCitiesUiEvent.ShowWeatherRefreshError ->
                            NoInternetDialog.showIfOffline(
                                context = this@ManageCitiesActivity,
                                fragmentManager = supportFragmentManager,
                                cancelable = true
                            ) {
                                showSnackbar(
                                    getString(R.string.city_weather_refresh_error),
                                    duration = Snackbar.LENGTH_LONG
                                )
                            }
                        is ManageCitiesUiEvent.GpsCityResolved ->
                            locationAcquiringController.showResolvedAndDismiss(event.displayName) {
                                finalizeAcquiredCityFlow(event)
                            }
                        ManageCitiesUiEvent.GpsResolveFailed -> {
                            locationAcquiringController.dismissAcquiringDialog()
                            NoInternetDialog.showIfOffline(
                                context = this@ManageCitiesActivity,
                                fragmentManager = supportFragmentManager,
                                cancelable = true
                            ) {
                                showSnackbar(getString(R.string.search_location_error))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun finalizeAcquiredCityFlow(event: ManageCitiesUiEvent.GpsCityResolved) {
        if (!event.added) {
            Toast.makeText(this, R.string.city_already_saved, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, R.string.city_added_successfully, Toast.LENGTH_SHORT).show()
        val cityId = event.cityId ?: return
        if (supportFragmentManager.findFragmentByTag(ConfirmationDialogFragment.TAG) != null) return

        ConfirmationDialogFragment.newInstance(
            title = getString(R.string.set_city_as_default_title, event.cityName),
            iconRes = R.drawable.ic_start,
            iconTintRes = 0,
            positiveLabel = getString(R.string.set_default),
            negativeLabel = getString(R.string.not_now),
            resultKey = SET_DEFAULT_RESULT_KEY,
            resultPayload = Bundle().apply { putString(RESULT_CITY_ID, cityId) }
        ).show(supportFragmentManager, ConfirmationDialogFragment.TAG)
    }

    override fun onDestroy() {
        locationAcquiringController.destroy()
        super.onDestroy()
    }
}
