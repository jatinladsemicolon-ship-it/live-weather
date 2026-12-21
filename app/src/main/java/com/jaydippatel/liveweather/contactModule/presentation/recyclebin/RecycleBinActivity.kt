package com.jaydippatel.liveweather.contactModule.presentation.recyclebin

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityRecycleBinBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RecycleBinActivity : BaseActivity<ActivityRecycleBinBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityRecycleBinBinding
        get() = ActivityRecycleBinBinding::inflate

    private val viewModel: RecycleBinViewModel by viewModels()
    private val listAdapter = RecycleBinAdapter { row -> showRestoreConfirmation(row) }
    private var ignoreSwitchChange = false

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
    }

    private fun setupViews() {
        with(binding) {
            toolbar.setTitle(R.string.contact_recycle_title)
            toolbar.setDefaultButtonBackground(R.drawable.bg_sms_round_button)
            toolbar.hideRightAction1()
            toolbar.hideRightAction2()
            toolbar.hideRightAction3()
            rvRecycleBin.adapter = listAdapter
            switchAutoDelete.setOnCheckedChangeListener { _, isChecked ->
                if (!ignoreSwitchChange) {
                    viewModel.onAutoDeleteChanged(isChecked)
                }
            }
            cardAutoDelete.setOnClickListener {
                switchAutoDelete.isChecked = !switchAutoDelete.isChecked
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: RecycleBinUiState) {
        with(binding) {
            ignoreSwitchChange = true
            switchAutoDelete.isChecked = state.autoDeleteEnabled
            ignoreSwitchChange = false
            val hasRows = state.rows.isNotEmpty()
            rvRecycleBin.isVisible = hasRows
            tvRecycleEmpty.isVisible = !hasRows
            listAdapter.submitList(state.rows)
            if (hasRows) {
                toolbar.setRightTextAction(
                    textRes = R.string.contact_recycle_clear,
                    textColorRes = R.color.sms_red,
                    onClick = { showClearConfirmation() }
                )
            } else {
                toolbar.hideRightTextAction()
            }
        }
    }

    private fun handleEvent(event: RecycleBinEvent) {
        when (event) {
            is RecycleBinEvent.ShowMessage -> {
                val message = if (event.message.isBlank()) {
                    getString(R.string.contact_recycle_restore_failed)
                } else {
                    getString(R.string.contact_recycle_restored, event.message)
                }
                showSnackbar(message)
            }
        }
    }

    private fun showRestoreConfirmation(row: RecycleBinRow) {
        if (supportFragmentManager.findFragmentByTag(TAG_RESTORE) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_recycle_restore_title),
            message = getString(R.string.contact_recycle_restore_message, row.name),
            positiveLabel = getString(R.string.contact_recycle_restore),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_primary)
        ).apply {
            setListeners(onConfirm = { viewModel.restore(row.id) })
        }.show(supportFragmentManager, TAG_RESTORE)
    }

    private fun showClearConfirmation() {
        if (supportFragmentManager.findFragmentByTag(TAG_CLEAR) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_recycle_clear_title),
            message = getString(R.string.contact_recycle_clear_message),
            positiveLabel = getString(R.string.contact_recycle_clear),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.clearAll() })
        }.show(supportFragmentManager, TAG_CLEAR)
    }

    private companion object {
        const val TAG_RESTORE = "tag_recycle_restore"
        const val TAG_CLEAR = "tag_recycle_clear"
    }
}
