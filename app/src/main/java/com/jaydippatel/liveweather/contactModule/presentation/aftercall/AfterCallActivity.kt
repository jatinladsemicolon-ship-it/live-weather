package com.jaydippatel.liveweather.contactModule.presentation.aftercall

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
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
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.databinding.ActivityAfterCallBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.abs
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AfterCallActivity : BaseActivity<ActivityAfterCallBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityAfterCallBinding
        get() = ActivityAfterCallBinding::inflate

    private val viewModel: AfterCallViewModel by viewModels()

    override fun onCreated(savedInstanceState: Bundle?) {
        with(binding) {
            toolbar.setTitle(R.string.contact_after_call_title)
            toolbar.setDefaultButtonBackground(R.drawable.bg_sms_round_button)
            toolbar.setLeftAction(R.drawable.ic_arrow_back) { finish() }
            btnCallAgain.setOnClickListener { viewModel.callAgain() }
            btnMessage.setOnClickListener { openMessage() }
        }
        observeViewModel()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: AfterCallUiState) {
        with(binding) {
            progressAfterCall.isVisible = state is AfterCallUiState.Loading
            tvAfterCallEmpty.isVisible = state is AfterCallUiState.Empty
            val content = state as? AfterCallUiState.Content
            groupContent.isVisible = content != null
            if (content == null) return@with
            tvCaller.text = content.displayName
            tvCallType.text = callTypeName(content.callType)
            val seconds = content.durationSeconds.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            tvDuration.text = getString(R.string.contact_after_call_duration, seconds)
            bindAvatar(content)
        }
    }

    private fun handleEvent(event: AfterCallEvent) {
        when (event) {
            is AfterCallEvent.ShowMessage -> showSnackbar(getString(event.messageRes))
        }
    }

    private fun bindAvatar(content: AfterCallUiState.Content) {
        with(binding) {
            tvAvatarLetter.text = avatarLetter(content.displayName)
            tvAvatarLetter.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(this@AfterCallActivity, avatarColor(content.displayName)))
            }
            val photo = content.photoUri
            if (photo.isNullOrBlank()) {
                ivAvatar.isVisible = false
                tvAvatarLetter.isVisible = true
                return@with
            }
            tvAvatarLetter.isVisible = true
            ivAvatar.isVisible = true
            ivAvatar.load(photo) {
                transformations(CircleCropTransformation())
                listener(
                    onSuccess = { _, _ -> tvAvatarLetter.isVisible = false },
                    onError = { _, _ ->
                        ivAvatar.isVisible = false
                        tvAvatarLetter.isVisible = true
                    }
                )
            }
        }
    }

    private fun openMessage() {
        val content = viewModel.uiState.value as? AfterCallUiState.Content ?: return
        val conversationId = content.number.filter { it.isDigit() }
        if (conversationId.isEmpty()) return
        startActivity(
            ComposeActivity.createIntent(
                context = this,
                conversationId = conversationId,
                title = content.displayName,
                recipientAddress = content.number
            )
        )
    }

    private fun callTypeName(type: CallType): String =
        type.name.lowercase().replaceFirstChar { it.uppercase() }

    private fun avatarLetter(seed: String): String {
        val letter = seed.firstOrNull { it.isLetter() }
        return letter?.uppercaseChar()?.toString() ?: "#"
    }

    private fun avatarColor(seed: String): Int {
        val index = abs(seed.hashCode()).mod(AVATAR_COLORS.size)
        return AVATAR_COLORS[index]
    }

    companion object {
        const val EXTRA_NUMBER = "extra_after_call_number"

        private val AVATAR_COLORS = intArrayOf(
            R.color.sms_avatar_purple,
            R.color.sms_avatar_pink,
            R.color.sms_avatar_blue,
            R.color.sms_avatar_orange,
            R.color.sms_avatar_red,
            R.color.sms_avatar_cyan
        )

        fun createIntent(context: Context, number: String? = null): Intent {
            return Intent(context, AfterCallActivity::class.java).apply {
                if (!number.isNullOrBlank()) {
                    putExtra(EXTRA_NUMBER, number)
                }
            }
        }
    }
}
