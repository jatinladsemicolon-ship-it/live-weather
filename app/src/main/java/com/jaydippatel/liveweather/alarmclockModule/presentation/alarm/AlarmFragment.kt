package com.jaydippatel.liveweather.alarmclockModule.presentation.alarm

import android.content.Intent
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
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.presentation.adapter.AlarmAdapter
import com.jaydippatel.liveweather.alarmclockModule.presentation.editalarm.EditAlarmActivity
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.AlarmListViewModel
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.EditAlarmViewModel
import com.jaydippatel.liveweather.databinding.FragmentAlarmBinding
import com.jaydippatel.liveweather.presentation.common.GenericPopupMenu
import com.jaydippatel.liveweather.presentation.common.PopupMenuItem
import com.jaydippatel.liveweather.presentation.common.PopupMenuPlacement
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AlarmFragment : BaseFragment<FragmentAlarmBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentAlarmBinding
        get() = FragmentAlarmBinding::inflate

    private val viewModel: AlarmListViewModel by viewModels()
    private lateinit var listAdapter: AlarmAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        listAdapter = AlarmAdapter(
            onToggle = { alarm, enabled -> viewModel.onToggle(alarm.id, enabled) },
            onClick = ::openEditor,
            onLongClick = ::showDeleteMenu
        )
        binding.rvAlarms.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = listAdapter
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: AlarmUiState) = with(binding) {
        rvAlarms.isVisible = !state.isEmpty
        tvEmpty.isVisible = state.isEmpty
        listAdapter.submitList(state.alarms)
    }

    private fun openEditor(alarm: Alarm) {
        startActivity(
            Intent(requireContext(), EditAlarmActivity::class.java)
                .putExtra(EditAlarmViewModel.EXTRA_ALARM_ID, alarm.id)
        )
    }

    private fun showDeleteMenu(alarm: Alarm, anchor: View) {
        GenericPopupMenu.show(
            anchor = anchor,
            animateAnchor = false,
            placement = PopupMenuPlacement.BELOW_ANCHOR_END,
            items = listOf(
                PopupMenuItem(
                    iconRes = R.drawable.ic_popup_delete,
                    title = getString(R.string.alarm_clock_delete),
                    onClick = { viewModel.onDelete(alarm.id) }
                )
            )
        )
    }
}
