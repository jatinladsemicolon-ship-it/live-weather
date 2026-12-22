package com.jaydippatel.liveweather.contactModule.presentation.dialer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.profile.NumberProfileActivity
import com.jaydippatel.liveweather.databinding.FragmentRecentCallsBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RecentCallsFragment : BaseFragment<FragmentRecentCallsBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentRecentCallsBinding
        get() = FragmentRecentCallsBinding::inflate

    private val viewModel: DialerViewModel by activityViewModels()

    private val listAdapter = RecentCallAdapter(
        onPlaceCall = { call -> viewModel.onPlaceCall(call.number) },
        onOpenHistory = { call ->
            startActivity(CallHistoryActivity.createIntent(requireContext(), call))
        },
        onOpenProfile = { call ->
            startActivity(
                NumberProfileActivity.createIntent(requireContext(), call.number, call.title)
            )
        },
        onOpenMessage = { call ->
            startActivity(
                ComposeActivity.createIntent(
                    context = requireContext(),
                    conversationId = call.number.filter { it.isDigit() || it == '+' }.ifBlank { call.number },
                    title = call.title,
                    recipientAddress = call.number
                )
            )
        },
        onStartSelection = { call -> viewModel.startSelection(call.groupedIds) },
        onToggleSelection = { call -> viewModel.toggleSelection(call.groupedIds) }
    )

    private var permissionDeniedOpensSettings = false
    private val callLogObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            if (isAdded) reloadIfVisible()
        }
    }

    private val callLogPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.READ_CALL_LOG] == true || hasCallLogPermission()) {
            registerCallLogObserver()
            viewModel.load()
        } else {
            permissionDeniedOpensSettings = !shouldShowRequestPermissionRationale(
                Manifest.permission.READ_CALL_LOG
            )
            viewModel.onPermissionDenied(permissionDeniedOpensSettings)
        }
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
        ensureCallLogPermission()
    }

    override fun onResume() {
        super.onResume()
        reloadIfVisible()
    }

    override fun onStart() {
        super.onStart()
        registerCallLogObserver()
    }

    override fun onStop() {
        requireContext().contentResolver.unregisterContentObserver(callLogObserver)
        super.onStop()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            reloadIfVisible()
        }
    }

    private fun setupViews() {
        with(binding) {
            rvRecentCalls.adapter = listAdapter
            btnFilterAll.setOnClickListener { viewModel.onFilterSelected(DialerCallFilter.ALL) }
            btnFilterMissed.setOnClickListener { viewModel.onFilterSelected(DialerCallFilter.MISSED) }
            btnFilterIncoming.setOnClickListener { viewModel.onFilterSelected(DialerCallFilter.INCOMING) }
            btnFilterOutgoing.setOnClickListener { viewModel.onFilterSelected(DialerCallFilter.OUTGOING) }
            btnCallLogPermission.setOnClickListener {
                if (permissionDeniedOpensSettings) {
                    openAppSettings()
                } else {
                    callLogPermissionLauncher.launch(CALL_LOG_PERMISSIONS)
                }
            }
            btnCloseSelection.setOnClickListener { viewModel.clearSelection() }
            btnSelectAll.setOnClickListener { viewModel.toggleSelectAll() }
            btnDeleteSelected.setOnClickListener { confirmDeleteSelected() }
            btnBlockSelected.setOnClickListener { confirmBlockSelected() }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { renderState(it) }
            }
        }
    }

    private fun renderState(state: DialerUiState) {
        with(binding) {
            progressRecent.isVisible = state is DialerUiState.Loading
            layoutCallLogPermission.isVisible = state is DialerUiState.PermissionDenied
            val ready = state as? DialerUiState.Ready
            val hasRows = ready != null && ready.items.isNotEmpty()
            rvRecentCalls.isVisible = hasRows
            tvRecentEmpty.isVisible = ready != null && ready.items.isEmpty()
            val selectedIds = ready?.selectedIds.orEmpty()
            listAdapter.submitList(if (hasRows) ready.items else emptyList()) {
                listAdapter.setSelection(selectedIds)
            }
            selectionBar.isVisible = selectedIds.isNotEmpty()
            tvSelectedCount.text = getString(R.string.contact_recent_selected, selectedIds.size)
            val visibleIds = ready?.items
                ?.filterIsInstance<RecentListItem.Call>()
                ?.flatMap { it.groupedIds }
                .orEmpty()
            val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }
            btnSelectAll.imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(
                    requireContext(),
                    if (allSelected) R.color.sms_primary else R.color.dark
                )
            )
            renderFilters(ready?.filter ?: DialerCallFilter.ALL)
            if (state is DialerUiState.PermissionDenied) {
                permissionDeniedOpensSettings = state.openSettings
                btnCallLogPermission.setText(
                    if (state.openSettings) {
                        R.string.contact_call_log_permission_settings
                    } else {
                        R.string.contact_call_log_permission_allow
                    }
                )
            }
        }
    }

    private fun confirmDeleteSelected() {
        if (childFragmentManager.findFragmentByTag(TAG_DELETE) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_recent_delete_title),
            message = getString(R.string.contact_recent_delete_message),
            positiveLabel = getString(R.string.contact_history_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(requireContext(), R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteSelected() })
        }.show(childFragmentManager, TAG_DELETE)
    }

    private fun confirmBlockSelected() {
        if (childFragmentManager.findFragmentByTag(TAG_BLOCK) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_recent_block_title),
            message = getString(R.string.contact_recent_block_message),
            positiveLabel = getString(R.string.contact_profile_block_action),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(requireContext(), R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.blockSelected() })
        }.show(childFragmentManager, TAG_BLOCK)
    }

    private fun renderFilters(selected: DialerCallFilter) {
        listOf(
            FilterChip(binding.btnFilterAll, DialerCallFilter.ALL, null),
            FilterChip(binding.btnFilterMissed, DialerCallFilter.MISSED, R.color.sms_red),
            FilterChip(binding.btnFilterIncoming, DialerCallFilter.INCOMING, R.color.sms_primary),
            FilterChip(binding.btnFilterOutgoing, DialerCallFilter.OUTGOING, R.color.sms_link)
        ).forEach { chip ->
            renderFilter(chip.button, chip.filter == selected, chip.iconColorRes)
        }
    }

    private fun renderFilter(button: MaterialButton, selected: Boolean, iconColorRes: Int?) {
        val background = if (selected) R.color.sms_primary else R.color.white
        val textColor = if (selected) R.color.white else R.color.dark
        button.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(requireContext(), background)
        )
        button.setTextColor(ContextCompat.getColor(requireContext(), textColor))
        if (iconColorRes != null) {
            val tint = if (selected) R.color.white else iconColorRes
            button.iconTint = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), tint))
        }
    }

    private fun ensureCallLogPermission() {
        if (hasCallLogPermission()) {
            viewModel.load()
            if (!hasCallLogWritePermission()) {
                callLogPermissionLauncher.launch(arrayOf(Manifest.permission.WRITE_CALL_LOG))
            }
        } else {
            callLogPermissionLauncher.launch(CALL_LOG_PERMISSIONS)
        }
    }

    private fun reloadIfVisible() {
        if (!isHidden && hasCallLogPermission()) {
            viewModel.load()
        }
    }

    private fun registerCallLogObserver() {
        if (!hasCallLogPermission()) return
        requireContext().contentResolver.unregisterContentObserver(callLogObserver)
        requireContext().contentResolver.registerContentObserver(
            CallLog.Calls.CONTENT_URI,
            true,
            callLogObserver
        )
    }

    private fun hasCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasCallLogWritePermission(): Boolean =
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.WRITE_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", requireContext().packageName, null)
        )
        try {
            startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            showSnackbar(getString(R.string.contact_call_log_permission_message))
        }
    }

    private companion object {
        const val TAG_DELETE = "tag_recent_delete_selected"
        const val TAG_BLOCK = "tag_recent_block_selected"
        val CALL_LOG_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG
        )
    }

    private data class FilterChip(
        val button: MaterialButton,
        val filter: DialerCallFilter,
        @param:ColorRes val iconColorRes: Int?
    )
}
