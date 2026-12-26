package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityPinMsgBinding
import com.jaydippatel.liveweather.databinding.DialogSmsResetPinOptionsBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class PinMsgActivity : BaseActivity<ActivityPinMsgBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityPinMsgBinding
        get() = ActivityPinMsgBinding::inflate

    private val viewModel: PrivateVaultViewModel by viewModels()
    private var hasPromptedBiometric = false
    private var returnResultOnly = false

    override fun onCreated(savedInstanceState: Bundle?) {
        PrivateVaultSession.ensureInitialized(this)
        val modeName = intent.getStringExtra(EXTRA_MODE) ?: PinMode.UNLOCK.name
        val mode = runCatching { PinMode.valueOf(modeName) }.getOrDefault(PinMode.UNLOCK)
        returnResultOnly = intent.getBooleanExtra(EXTRA_RETURN_RESULT_ONLY, false)
        viewModel.initPinMode(mode)

        setupToolbar(mode)
        setupKeypad()
        observeViewModel()
    }

    private fun setupToolbar(mode: PinMode) {
        with(binding.toolbar) {
            setTitle(
                when (mode) {
                    PinMode.UNLOCK -> R.string.sms_private_title
                    PinMode.SETUP -> R.string.sms_pin_create_title
                    PinMode.CHANGE -> R.string.sms_pin_change_title
                }
            )
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
        }
    }

    private fun setupKeypad() {
        with(binding) {
            val digitKeys = listOf(
                key0 to '0',
                key1 to '1',
                key2 to '2',
                key3 to '3',
                key4 to '4',
                key5 to '5',
                key6 to '6',
                key7 to '7',
                key8 to '8',
                key9 to '9'
            )
            digitKeys.forEach { (view, digit) ->
                view.setOnClickListener { viewModel.onDigitPressed(digit) }
            }
            keyBackspace.setOnClickListener {
                viewModel.onBackspacePressed()
            }
            keyBiometric.setOnClickListener {
                launchBiometricPrompt()
            }
            tvForgotPin.setOnClickListener {
                showResetOptions()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.pinState.collect { state ->
                        renderState(state)
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        handleEvent(event)
                    }
                }
            }
        }
    }

    private fun renderState(state: PinUiState) {
        with(binding) {
            when (state.mode) {
                PinMode.UNLOCK -> {
                    tvPinTitle.setText(R.string.sms_pin_enter_title)
                    tvPinSubtitle.setText(R.string.sms_pin_enter_subtitle)
                }
                PinMode.SETUP,
                PinMode.CHANGE -> {
                    if (state.isConfirmStep) {
                        tvPinTitle.setText(R.string.sms_pin_confirm_title)
                        tvPinSubtitle.setText(R.string.sms_pin_confirm_subtitle)
                    } else {
                        tvPinTitle.setText(R.string.sms_pin_create_title)
                        tvPinSubtitle.setText(R.string.sms_pin_create_subtitle)
                    }
                }
            }

            val dots = listOf(dot1, dot2, dot3, dot4)
            dots.forEachIndexed { index, dot ->
                dot.setBackgroundResource(
                    if (index < state.enteredLength) {
                        R.drawable.bg_sms_pin_dot_filled
                    } else {
                        R.drawable.bg_sms_pin_dot_empty
                    }
                )
            }

            if (state.errorResId != null) {
                tvPinError.setText(state.errorResId)
                tvPinError.visibility = View.VISIBLE
            } else {
                tvPinError.visibility = View.INVISIBLE
            }

            val hasQuestion = !state.vaultStatus?.securityQuestion.isNullOrBlank() &&
                state.vaultStatus?.hasSecurityAnswer == true
            val hasEmail = !state.vaultStatus?.recoveryEmail.isNullOrBlank()
            tvForgotPin.isVisible = state.mode == PinMode.UNLOCK && (hasQuestion || hasEmail)

            val showBiometric = state.mode == PinMode.UNLOCK &&
                state.vaultStatus?.isBiometricEnabled == true &&
                canAuthenticateWithBiometric()
            keyBiometric.isInvisible = !showBiometric
            if (showBiometric && !hasPromptedBiometric) {
                hasPromptedBiometric = true
                launchBiometricPrompt()
            }
        }
    }

    private fun handleEvent(event: PrivateVaultEvent) {
        when (event) {
            PrivateVaultEvent.OpenPrivateConversations -> {
                PrivateVaultSession.markUnlocked()
                if (returnResultOnly) {
                    setResult(RESULT_OK)
                } else {
                    startActivity(Intent(this, PrivateConversationsMsgActivity::class.java))
                }
                finish()
            }
            PrivateVaultEvent.OpenRecoveryEmailSetup -> {
                startActivity(
                    RecoveryEmailMsgActivity.createIntent(
                        context = this,
                        mode = RecoveryEmailMode.SETUP,
                        openVaultAfter = true
                    )
                )
                finish()
            }
            PrivateVaultEvent.OpenSecurityQuestionSetup -> {
                startActivity(
                    SecurityQuestionMsgActivity.createIntent(
                        context = this,
                        mode = SecurityQuestionMode.SETUP,
                        openVaultAfter = true
                    )
                )
                finish()
            }
            PrivateVaultEvent.FinishWithSuccess -> {
                setResult(RESULT_OK)
                finish()
            }
            else -> Unit
        }
    }

    private fun showResetOptions() {
        val status = viewModel.pinState.value.vaultStatus
        val hasEmail = !status?.recoveryEmail.isNullOrBlank()
        val hasQuestion = !status?.securityQuestion.isNullOrBlank() && status?.hasSecurityAnswer == true
        if (!hasEmail && !hasQuestion) {
            showSnackbar(getString(R.string.sms_reset_unavailable))
            return
        }
        if (hasEmail && !hasQuestion) {
            startActivity(
                RecoveryEmailMsgActivity.createIntent(this, RecoveryEmailMode.VERIFY)
            )
            return
        }
        if (hasQuestion && !hasEmail) {
            startActivity(
                SecurityQuestionMsgActivity.createIntent(
                    context = this,
                    mode = SecurityQuestionMode.VERIFY
                )
            )
            return
        }

        val dialog = BottomSheetDialog(this)
        val sheetBinding = DialogSmsResetPinOptionsBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)
        dialog.setOnShowListener {
            val sheet = dialog.findViewById<android.view.View>(
                com.google.android.material.R.id.design_bottom_sheet
            )
            sheet?.setBackgroundResource(android.R.color.transparent)
        }
        sheetBinding.cardVerifyEmail.setOnClickListener {
            dialog.dismiss()
            startActivity(RecoveryEmailMsgActivity.createIntent(this, RecoveryEmailMode.VERIFY))
        }
        sheetBinding.cardVerifyQuestion.setOnClickListener {
            dialog.dismiss()
            startActivity(
                SecurityQuestionMsgActivity.createIntent(
                    context = this,
                    mode = SecurityQuestionMode.VERIFY
                )
            )
        }
        dialog.show()
    }

    private fun canAuthenticateWithBiometric(): Boolean {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        return BiometricManager.from(this).canAuthenticate(authenticators) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun launchBiometricPrompt() {
        if (!canAuthenticateWithBiometric()) return
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.onBiometricSucceeded()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.sms_pin_biometric_title))
            .setSubtitle(getString(R.string.sms_pin_biometric_subtitle))
            .setNegativeButtonText(getString(R.string.sms_pin_biometric_negative))
            .build()
        prompt.authenticate(info)
    }

    companion object {
        const val EXTRA_MODE = "extra_pin_mode"
        const val EXTRA_RETURN_RESULT_ONLY = "extra_return_result_only"

        fun createIntent(
            context: Context,
            mode: PinMode,
            returnResultOnly: Boolean = false
        ): Intent = Intent(context, PinMsgActivity::class.java).apply {
            putExtra(EXTRA_MODE, mode.name)
            putExtra(EXTRA_RETURN_RESULT_ONLY, returnResultOnly)
        }
    }
}
