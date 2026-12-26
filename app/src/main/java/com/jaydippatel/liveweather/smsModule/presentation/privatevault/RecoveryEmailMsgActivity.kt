package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityRecoveryEmailMsgBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RecoveryEmailMsgActivity : BaseActivity<ActivityRecoveryEmailMsgBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityRecoveryEmailMsgBinding
        get() = ActivityRecoveryEmailMsgBinding::inflate

    private val viewModel: PrivateVaultViewModel by viewModels()
    private var hasPrepopulatedEmail = false
    private lateinit var mode: RecoveryEmailMode
    private var openVaultAfter: Boolean = false

    override fun onCreated(savedInstanceState: Bundle?) {
        val modeName = intent.getStringExtra(EXTRA_MODE) ?: RecoveryEmailMode.EDIT.name
        mode = runCatching { RecoveryEmailMode.valueOf(modeName) }
            .getOrDefault(RecoveryEmailMode.EDIT)
        openVaultAfter = intent.getBooleanExtra(EXTRA_OPEN_VAULT_AFTER, false)
        setupToolbar()
        setupViews()
        observeViewModel()
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(
                if (mode == RecoveryEmailMode.VERIFY) {
                    R.string.sms_recovery_email_verify_title
                } else {
                    R.string.sms_recovery_email_title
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

    private fun setupViews() {
        with(binding) {
            btnSaveEmail.setText(
                when (mode) {
                    RecoveryEmailMode.VERIFY -> R.string.sms_recovery_email_verify
                    RecoveryEmailMode.SETUP -> R.string.sms_recovery_email_continue
                    RecoveryEmailMode.EDIT -> R.string.sms_security_save
                }
            )
            btnSaveEmail.setOnClickListener { submit() }
            etRecoveryEmail.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submit()
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun submit() {
        with(binding) {
            val email = etRecoveryEmail.text?.toString()?.trim().orEmpty()
            if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tilRecoveryEmail.error = getString(R.string.sms_recovery_email_invalid)
                return
            }
            tilRecoveryEmail.error = null
            if (mode == RecoveryEmailMode.VERIFY) {
                viewModel.verifyRecoveryEmail(email)
            } else {
                viewModel.saveRecoveryEmail(
                    email = email,
                    continueToQuestion = mode == RecoveryEmailMode.SETUP
                )
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.vaultStatus.collect { status ->
                        if (status != null && !hasPrepopulatedEmail && mode != RecoveryEmailMode.VERIFY) {
                            hasPrepopulatedEmail = true
                            binding.etRecoveryEmail.setText(status.recoveryEmail.orEmpty())
                        }
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            PrivateVaultEvent.OpenSecurityQuestionSetup -> {
                                startActivity(
                                    SecurityQuestionMsgActivity.createIntent(
                                        context = this@RecoveryEmailMsgActivity,
                                        mode = SecurityQuestionMode.SETUP,
                                        openVaultAfter = openVaultAfter
                                    )
                                )
                                finish()
                            }
                            PrivateVaultEvent.OpenResetPin -> {
                                startActivity(
                                    PinMsgActivity.createIntent(
                                        this@RecoveryEmailMsgActivity,
                                        PinMode.CHANGE
                                    )
                                )
                                finish()
                            }
                            PrivateVaultEvent.FinishWithSuccess -> {
                                showToast(getString(R.string.sms_recovery_email_saved))
                                finish()
                            }
                            is PrivateVaultEvent.ShowMessage -> {
                                showSnackbar(getString(event.messageResId))
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_MODE = "extra_recovery_email_mode"
        private const val EXTRA_OPEN_VAULT_AFTER = "extra_open_vault_after"

        fun createIntent(
            context: Context,
            mode: RecoveryEmailMode,
            openVaultAfter: Boolean = false
        ): Intent = Intent(context, RecoveryEmailMsgActivity::class.java).apply {
            putExtra(EXTRA_MODE, mode.name)
            putExtra(EXTRA_OPEN_VAULT_AFTER, openVaultAfter)
        }
    }
}
