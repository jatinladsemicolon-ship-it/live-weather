package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySecurityQuestionMsgBinding
import com.jaydippatel.liveweather.databinding.DialogSmsSecurityQuestionPickerBinding
import com.jaydippatel.liveweather.smsModule.domain.catalog.SecurityQuestionCatalog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SecurityQuestionMsgActivity : BaseActivity<ActivitySecurityQuestionMsgBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySecurityQuestionMsgBinding
        get() = ActivitySecurityQuestionMsgBinding::inflate

    private val viewModel: PrivateVaultViewModel by viewModels()

    private lateinit var mode: SecurityQuestionMode
    private var openVaultAfter: Boolean = false
    private var selectedQuestion: String = SecurityQuestionCatalog.defaultQuestion()
    private var hasInitializedQuestion = false

    override fun onCreated(savedInstanceState: Bundle?) {
        val modeName = intent.getStringExtra(EXTRA_MODE) ?: SecurityQuestionMode.SETUP.name
        mode = runCatching { SecurityQuestionMode.valueOf(modeName) }
            .getOrDefault(SecurityQuestionMode.SETUP)
        openVaultAfter = intent.getBooleanExtra(EXTRA_OPEN_VAULT_AFTER, false)

        setupToolbar()
        setupViews()
        setupImeInsets()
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
        val isSetup = mode == SecurityQuestionMode.SETUP
        with(binding) {
            tvHeading.setText(
                if (isSetup) R.string.sms_security_setup_heading
                else R.string.sms_security_verify_heading
            )
            tvSubtitle.setText(
                if (isSetup) R.string.sms_security_setup_subtitle
                else R.string.sms_security_verify_subtitle
            )
            btnAction.setText(if (isSetup) R.string.sms_security_save else R.string.sms_security_verify)
            tvQuestionLabel.setText(
                if (isSetup) R.string.sms_security_question_label_setup
                else R.string.sms_security_answer_saved_hint
            )
            ivQuestionDropdown.isVisible = isSetup
            cardSelectQuestion.isClickable = isSetup
            cardSelectQuestion.isFocusable = isSetup
            bindSelectedQuestion()

            cardSelectQuestion.setOnClickListener {
                if (isSetup) showQuestionPicker()
            }
            btnAction.setOnClickListener { submit() }
            etAnswer.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submit()
                    true
                } else {
                    false
                }
            }
            etAnswer.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) scrollAnswerIntoView()
            }
        }
    }

    private fun setupImeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = ime.bottom > systemBars.bottom
            view.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right,
                bottom = maxOf(systemBars.bottom, ime.bottom)
            )
            binding.ivIllustration.isVisible = !imeVisible
            if (imeVisible) {
                scrollAnswerIntoView()
            }
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun scrollAnswerIntoView() {
        binding.scrollSecurityQuestion.post {
            binding.scrollSecurityQuestion.smoothScrollTo(0, binding.tilAnswer.bottom)
        }
    }

    private fun questionChoices(): List<String> = listOf(
        getString(R.string.sms_security_question_friend),
        getString(R.string.sms_security_question_cartoon),
        getString(R.string.sms_security_question_nickname),
        getString(R.string.sms_security_question_food),
        getString(R.string.sms_security_question_movie)
    )

    private fun bindSelectedQuestion() {
        binding.tvSelectedQuestion.text = selectedQuestion
    }

    private fun showQuestionPicker() {
        val dialog = BottomSheetDialog(this)
        val sheetBinding = DialogSmsSecurityQuestionPickerBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)
        dialog.setOnShowListener {
            val sheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            sheet?.setBackgroundResource(android.R.color.transparent)
        }
        val adapter = SecurityQuestionAdapter { question ->
            selectedQuestion = question
            bindSelectedQuestion()
            dialog.dismiss()
        }
        sheetBinding.rvSecurityQuestions.layoutManager = LinearLayoutManager(this)
        sheetBinding.rvSecurityQuestions.adapter = adapter
        adapter.submitList(questionChoices())
        dialog.show()
    }

    private fun submit() {
        val answer = binding.etAnswer.text?.toString().orEmpty()
        if (answer.isBlank()) {
            binding.tilAnswer.error = getString(R.string.sms_security_empty_error)
            return
        }
        binding.tilAnswer.error = null
        if (mode == SecurityQuestionMode.SETUP) {
            if (selectedQuestion.isBlank()) {
                showSnackbar(getString(R.string.sms_security_empty_error))
                return
            }
            viewModel.saveSecurityQuestion(selectedQuestion, answer, openVaultAfter)
        } else {
            viewModel.verifySecurityAnswer(answer)
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.vaultStatus.collect { status ->
                        if (status == null || hasInitializedQuestion) return@collect
                        hasInitializedQuestion = true
                        val saved = status.securityQuestion?.takeIf { it.isNotBlank() }
                        selectedQuestion = when {
                            mode == SecurityQuestionMode.VERIFY && saved != null -> saved
                            saved != null && questionChoices().contains(saved) -> saved
                            saved != null -> saved
                            else -> questionChoices().first()
                        }
                        bindSelectedQuestion()
                        if (mode == SecurityQuestionMode.SETUP && status.hasSecurityAnswer) {
                            binding.tvAnswerLabel.setText(R.string.sms_security_answer_already_saved)
                        }
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            PrivateVaultEvent.OpenPrivateConversations -> {
                                PrivateVaultSession.markUnlocked()
                                startActivity(
                                    Intent(
                                        this@SecurityQuestionMsgActivity,
                                        PrivateConversationsMsgActivity::class.java
                                    )
                                )
                                finish()
                            }
                            PrivateVaultEvent.OpenResetPin -> {
                                startActivity(
                                    PinMsgActivity.createIntent(
                                        this@SecurityQuestionMsgActivity,
                                        PinMode.CHANGE
                                    )
                                )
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
