package com.jaydippatel.liveweather.contactModule.presentation.quickcall

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ListAdapter
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.QuickCallResponse
import com.jaydippatel.liveweather.databinding.ActivityQuickCallBinding
import com.jaydippatel.liveweather.smsModule.presentation.quickreply.AddQuickResponseDialogFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class QuickCallActivity : BaseActivity<ActivityQuickCallBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityQuickCallBinding
        get() = ActivityQuickCallBinding::inflate

    private val viewModel: QuickCallViewModel by viewModels()

    private val listAdapter: ListAdapter<QuickCallResponse, QuickCallAdapter.QuickCallViewHolder> =
        QuickCallAdapter { response -> onDelete(response) }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        setupAddDialogResultListener()
        observeResponses()
    }

    private fun setupViews() {
        with(binding) {
            toolbar.setTitle(R.string.contact_quick_title)
            toolbar.hideRightAction1()
            toolbar.hideRightAction2()
            toolbar.hideRightAction3()
            toolbar.hideRightTextAction()
            rvQuickResponses.adapter = listAdapter
            btnAddMessage.setOnClickListener { showAddDialog() }
        }
    }

    private fun setupAddDialogResultListener() {
        supportFragmentManager.setFragmentResultListener(
            AddQuickResponseDialogFragment.REQUEST_KEY,
            this
        ) { _, bundle ->
            val text = bundle.getString(AddQuickResponseDialogFragment.RESULT_TEXT).orEmpty()
            if (text.isNotBlank()) {
                viewModel.add(text)
            }
        }
    }

    private fun observeResponses() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    listAdapter.submitList(state.responses)
                }
            }
        }
    }

    private fun onDelete(response: QuickCallResponse) {
        if (!response.canDelete) {
            showSnackbar(getString(R.string.contact_quick_cannot_delete))
            return
        }
        if (supportFragmentManager.findFragmentByTag(TAG_DELETE_QUICK_DIALOG) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_quick_delete_confirm_title),
            message = getString(R.string.contact_quick_delete_confirm_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.delete(response.id) })
        }.show(supportFragmentManager, TAG_DELETE_QUICK_DIALOG)
    }

    private fun showAddDialog() {
        if (supportFragmentManager.findFragmentByTag(AddQuickResponseDialogFragment.TAG) == null) {
            AddQuickResponseDialogFragment.newInstance()
                .show(supportFragmentManager, AddQuickResponseDialogFragment.TAG)
        }
    }

    private companion object {
        const val TAG_DELETE_QUICK_DIALOG = "tag_delete_quick_call_dialog"
    }
}
