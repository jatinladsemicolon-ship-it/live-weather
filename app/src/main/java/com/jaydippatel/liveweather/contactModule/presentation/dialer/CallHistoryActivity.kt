package com.jaydippatel.liveweather.contactModule.presentation.dialer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityCallHistoryBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CallHistoryActivity : BaseActivity<ActivityCallHistoryBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCallHistoryBinding
        get() = ActivityCallHistoryBinding::inflate

    private val viewModel: CallHistoryViewModel by viewModels()
    private val listAdapter = CallHistoryAdapter()

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
        viewModel.load()
    }

    private fun setupViews() {
        with(binding) {
            rvCallHistory.adapter = listAdapter
            btnHistoryBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
            btnHistoryDelete.setOnClickListener { showDeleteConfirmation() }
            tvHistoryName.text = viewModel.title.ifBlank { viewModel.number }
            tvHistoryNumber.text = viewModel.number
            tvHistoryNumber.isVisible = viewModel.title.isNotBlank() &&
                viewModel.number.isNotBlank() &&
                viewModel.title != viewModel.number
            val photo = viewModel.photoUri
            if (photo.isNullOrBlank()) {
                ivHistoryAvatar.isVisible = false
                tvHistoryAvatarLetter.isVisible = true
                tvHistoryAvatarLetter.text = avatarLetter(viewModel.title.ifBlank { viewModel.number })
            } else {
                tvHistoryAvatarLetter.isVisible = false
                ivHistoryAvatar.isVisible = true
                ivHistoryAvatar.load(photo) {
                    transformations(CircleCropTransformation())
                    listener(onError = { _, _ ->
                        ivHistoryAvatar.isVisible = false
                        tvHistoryAvatarLetter.isVisible = true
                        tvHistoryAvatarLetter.text = avatarLetter(viewModel.title.ifBlank { viewModel.number })
                    })
                }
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

    private fun renderState(state: CallHistoryUiState) {
        with(binding) {
            progressHistory.isVisible = state is CallHistoryUiState.Loading
            tvHistoryEmpty.isVisible = state is CallHistoryUiState.Empty
            val ready = state as? CallHistoryUiState.Ready
            rvCallHistory.isVisible = ready != null
            listAdapter.submitList(ready?.rows.orEmpty())
            btnHistoryDelete.isEnabled = ready != null
            btnHistoryDelete.alpha = if (ready != null) 1f else 0.4f
        }
    }

    private fun handleEvent(event: CallHistoryEvent) {
        when (event) {
            is CallHistoryEvent.ShowMessage -> showSnackbar(getString(event.messageRes))
        }
    }

    private fun showDeleteConfirmation() {
        if (supportFragmentManager.findFragmentByTag(TAG_DELETE) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_history_delete_title),
            message = getString(R.string.contact_history_delete_message),
            positiveLabel = getString(R.string.contact_history_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteHistory() })
        }.show(supportFragmentManager, TAG_DELETE)
    }

    private fun avatarLetter(seed: String): String {
        val letter = seed.firstOrNull { it.isLetter() }
        return letter?.uppercaseChar()?.toString() ?: "#"
    }

    companion object {
        const val EXTRA_NUMBER = "extra_call_history_number"
        const val EXTRA_TITLE = "extra_call_history_title"
        const val EXTRA_PHOTO = "extra_call_history_photo"
        private const val TAG_DELETE = "tag_call_history_delete"

        fun createIntent(context: Context, call: RecentListItem.Call): Intent {
            return Intent(context, CallHistoryActivity::class.java).apply {
                putExtra(EXTRA_NUMBER, call.number)
                putExtra(EXTRA_TITLE, call.title)
                putExtra(EXTRA_PHOTO, call.photoUri)
            }
        }
    }
}
