package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySecurityQuestionMsgBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SecurityQuestionMsgActivity : BaseActivity<ActivitySecurityQuestionMsgBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySecurityQuestionMsgBinding
        get() = ActivitySecurityQuestionMsgBinding::inflate

    private val viewModel: PrivateVaultViewModel by viewModels()

    private lateinit var mode: SecurityQuestionMode
    private var openVaultAfter: Boolean = false
    private var hasInitializedQuestionText = false

    override fun onCreated(savedInstanceState: Bundle?) {
        val modeName = intent.getStringExtra(EXTRA_MODE) ?: SecurityQuestionMode.SETUP.name
        mode = runCatching { SecurityQuestionMode.valueOf(modeName) }
            .getOrDefault(SecurityQuestionMode.SETUP)
        openVaultAfter = intent.getBooleanExtra(EXTRA_OPEN_VAULT_AFTER, false)

        setupToolbar()
        setupViews()
        observeViewModel()
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(
                if (mode == SecurityQuestionMode.SETUP) {
                    R.string.sms_security_title
                } else {
                    R.string.sms_security_verify_title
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
            val isSetup = mode == SecurityQuestionMode.SETUP
            tilQuestion.isVisible = isSetup
            tvSavedQuestion.isVisible = !isSetup
            btnAction.setText(if (isSetup) R.string.sms_security_save else R.string.sms_security_verify)

            btnAction.setOnClickListener { submit() }
            etAnswer.setOnEditorActionListener { _, actionId, _ ->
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
            val answer = etAnswer.text?.toString().orEmpty()
            if (mode == SecurityQuestionMode.SETUP) {
                val question = etQuestion.text?.toString().orEmpty()
                if (question.isBlank() || answer.isBlank()) {
                    showSnackbar(getString(R.string.sms_security_empty_error))
                    return
                }
                viewModel.saveSecurityQuestion(question, answer, openVaultAfter)
            } else {
                if (answer.isBlank()) {
                    tilAnswer.error = getString(R.string.sms_security_wrong_answer)
                    return
                }
                tilAnswer.error = null
                viewModel.verifySecurityAnswer(answer)
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.vaultStatus.collect { status ->
                        if (status == null) return@collect
                        with(binding) {
                            if (mode == SecurityQuestionMode.SETUP && !hasInitializedQuestionText) {
                                hasInitializedQuestionText = true
                                etQuestion.setText(
                                    status.securityQuestion?.takeIf { it.isNotBlank() }
                                        ?: getString(R.string.sms_security_default_question)
                                )
                            } else if (mode == SecurityQuestionMode.VERIFY) {
                                tvSavedQuestion.text = status.securityQuestion.orEmpty()
                            }
                        }
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            PrivateVaultEvent.OpenPrivateConversations -> {
                                PrivateVaultSession.markUnlocked()
                                startActivity(
                                    Intent(this@SecurityQuestionMsgActivity, PrivateConversationsMsgActivity::class.java)
                                )
                                finish()
                            }
                            PrivateVaultEvent.OpenResetPin -> {
                                startActivity(PinMsgActivity.createIntent(this@SecurityQuestionMsgActivity, PinMode.CHANGE))
                                finish()
                            }
                            PrivateVaultEvent.FinishWithSuccess -> {
                                setResult(RESULT_OK)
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
        private const val EXTRA_MODE = "extra_security_mode"
        private const val EXTRA_OPEN_VAULT_AFTER = "extra_open_vault_after"

        fun createIntent(
            context: Context,
            mode: SecurityQuestionMode,
            openVaultAfter: Boolean = false
        ): Intent = Intent(context, SecurityQuestionMsgActivity::class.java).apply {
            putExtra(EXTRA_MODE, mode.name)
            putExtra(EXTRA_OPEN_VAULT_AFTER, openVaultAfter)
        }
    }
}
