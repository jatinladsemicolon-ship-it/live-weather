package com.jaydippatel.liveweather.alarmclockModule.presentation.worldclock

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.presentation.adapter.WorldClockAdapter
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.WorldClockViewModel
import com.jaydippatel.liveweather.databinding.FragmentWorldClockBinding
import com.jaydippatel.liveweather.presentation.common.GenericPopupMenu
import com.jaydippatel.liveweather.presentation.common.PopupMenuItem
import com.jaydippatel.liveweather.presentation.common.PopupMenuPlacement
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.TimeZone

@AndroidEntryPoint
class WorldClockFragment : BaseFragment<FragmentWorldClockBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentWorldClockBinding
        get() = FragmentWorldClockBinding::inflate

    private val viewModel: WorldClockViewModel by viewModels()
    private lateinit var listAdapter: WorldClockAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        listAdapter = WorldClockAdapter { item, anchor ->
            showDeleteMenu(item, anchor)
        }
        binding.rvWorldClocks.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = listAdapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.startTicker()
    }

    override fun onStop() {
        viewModel.stopTicker()
        super.onStop()
    }

    private fun render(state: WorldClockUiState) = with(binding) {
        analogLocalClock.timezoneId = TimeZone.getDefault().id
        analogLocalClock.timeMillis = state.nowMillis
        tvLocalTime.text = state.localTimeHourMinute
        tvLocalSeconds.text = state.localSeconds
        tvLocalAmPm.text = state.localAmPm
        tvLocalTimezone.text = state.localTimezone
        tvLocalDate.text = state.localDate
        rvWorldClocks.isVisible = !state.isEmpty
        tvEmpty.isVisible = state.isEmpty
        listAdapter.submitList(state.clocks)
    }

    private fun showDeleteMenu(item: WorldClockItemUi, anchor: View) {
        GenericPopupMenu.show(
            anchor = anchor,
            animateAnchor = false,
            placement = PopupMenuPlacement.BELOW_ANCHOR_END,
            items = listOf(
                PopupMenuItem(
                    iconRes = R.drawable.ic_popup_delete,
                    title = getString(R.string.alarm_clock_delete),
                    onClick = { viewModel.onDeleteClock(item.id) }
                )
            )
        )
    }
}
