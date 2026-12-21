package com.jaydippatel.liveweather.smsModule.presentation.quickreply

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
import com.jaydippatel.liveweather.databinding.ActivityQuickMessageBinding
import com.jaydippatel.liveweather.smsModule.domain.model.QuickMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class QuickMessageActivity : BaseActivity<ActivityQuickMessageBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityQuickMessageBinding
        get() = ActivityQuickMessageBinding::inflate

    private val viewModel: QuickMessageViewModel by viewModels()

    private lateinit var listAdapter: QuickMessageManageAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        setupToolbar()
        setupRecyclerView()
        setupAddDialogResultListener()
        observeViewModel()
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_quick_title)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            setRightTextAction(
                textRes = R.string.sms_quick_add_cta,
                textColorRes = R.color.sms_primary
            ) {
                showAddQuickResponseDialog()
            }
        }
    }

    private fun setupRecyclerView() {
        listAdapter = QuickMessageManageAdapter { item ->
            showDeleteConfirmation(item)
        }
        with(binding) {
            rvQuickMessages.adapter = listAdapter
        }
    }

    private fun setupAddDialogResultListener() {
        supportFragmentManager.setFragmentResultListener(
            AddQuickResponseDialogFragment.REQUEST_KEY,
            this
        ) { _, bundle ->
            val text = bundle.getString(AddQuickResponseDialogFragment.RESULT_TEXT).orEmpty()
            if (text.isNotBlank()) {
                viewModel.addQuickMessage(text)
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.quickMessages.collect { items ->
                        listAdapter.submitList(items)
                        with(binding) {
                            rvQuickMessages.isVisible = items.isNotEmpty()
                            tvEmptyState.isVisible = items.isEmpty()
                        }
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is QuickMessageEvent.ShowMessage -> showSnackbar(getString(event.messageResId))
                        }
                    }
                }
            }
        }
    }

    private fun showAddQuickResponseDialog() {
        if (supportFragmentManager.findFragmentByTag(AddQuickResponseDialogFragment.TAG) == null) {
            AddQuickResponseDialogFragment.newInstance()
                .show(supportFragmentManager, AddQuickResponseDialogFragment.TAG)
        }
    }

    private fun showDeleteConfirmation(item: QuickMessage) {
        GenericDialog.newInstance(
            title = getString(R.string.sms_quick_delete_confirm_title),
            message = getString(R.string.sms_quick_delete_confirm_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteQuickMessage(item.id) })
        }.show(supportFragmentManager, TAG_DELETE_QUICK_DIALOG)
    }

    private companion object {
        const val TAG_DELETE_QUICK_DIALOG = "tag_delete_quick_dialog"
    }
}
