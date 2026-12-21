package com.jaydippatel.liveweather.contactModule.presentation.dialer

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.ContactsContract
import android.view.LayoutInflater
import android.view.View
import androidx.activity.viewModels
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityKeypadBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class KeypadActivity : BaseActivity<ActivityKeypadBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityKeypadBinding
        get() = ActivityKeypadBinding::inflate

    private val viewModel: KeypadViewModel by viewModels()

    private val listAdapter = KeypadMatchAdapter(
        onItemClick = { item -> viewModel.placeCall(item.number) },
        onCallClick = { item -> viewModel.placeCall(item.number) }
    )

    override fun shouldHideNavigationBar(): Boolean = true

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
    }

    private fun setupViews() {
        with(binding) {
            btnBack.setOnClickListener { finish() }
            rvKeypadMatches.adapter = listAdapter

            val digitButtons: List<Pair<View, String>> = listOf(
                btnKeypad1 to "1",
                btnKeypad2 to "2",
                btnKeypad3 to "3",
                btnKeypad4 to "4",
                btnKeypad5 to "5",
                btnKeypad6 to "6",
                btnKeypad7 to "7",
                btnKeypad8 to "8",
                btnKeypad9 to "9",
                btnKeypadStar to "*",
                btnKeypad0 to "0",
                btnKeypadHash to "#"
            )
            digitButtons.forEach { (view, digit) ->
                view.setOnClickListener { viewModel.onDigit(digit) }
            }
            btnKeypad0.setOnLongClickListener { viewModel.onDigit("+"); true }
            btnKeypad1.setOnLongClickListener { viewModel.onSpeedDial(1); true }
            btnKeypad2.setOnLongClickListener { viewModel.onSpeedDial(2); true }
            btnKeypad3.setOnLongClickListener { viewModel.onSpeedDial(3); true }
            btnKeypad4.setOnLongClickListener { viewModel.onSpeedDial(4); true }
            btnKeypad5.setOnLongClickListener { viewModel.onSpeedDial(5); true }
            btnKeypad6.setOnLongClickListener { viewModel.onSpeedDial(6); true }
            btnKeypad7.setOnLongClickListener { viewModel.onSpeedDial(7); true }
            btnKeypad8.setOnLongClickListener { viewModel.onSpeedDial(8); true }
            btnKeypad9.setOnLongClickListener { viewModel.onSpeedDial(9); true }

            btnKeypadBackspace.setOnClickListener { viewModel.onBackspace() }
            btnKeypadBackspace.setOnLongClickListener { viewModel.onClear(); true }
            btnKeypadCall.setOnClickListener { viewModel.onCall() }

            rowAddToContacts.setOnClickListener { openAddToContacts(viewModel.uiState.value.number) }
            rowSendMessage.setOnClickListener { openSendMessage(viewModel.uiState.value.number) }
            rowCallNumber.setOnClickListener { viewModel.onCall() }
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

    private fun renderState(state: KeypadUiState) {
        with(binding) {
            val number = state.number
            val hasNumber = number.isNotEmpty()
            val hasMatches = state.matches.isNotEmpty()

            tvKeypadNumber.text = number
            btnKeypadBackspace.isInvisible = !hasNumber
            rvKeypadMatches.isVisible = hasNumber && hasMatches
            layoutNoMatchActions.isVisible = hasNumber && !hasMatches
            tvCallNumberAction.text = getString(R.string.contact_keypad_call_number, number)
            listAdapter.submitMatches(if (hasNumber) state.matches else emptyList(), number)
        }
    }

    private fun handleEvent(event: KeypadEvent) {
        when (event) {
            KeypadEvent.PlaceFailed -> showSnackbar(getString(R.string.contact_call_unavailable))
        }
    }

    private fun openAddToContacts(number: String) {
        if (number.isBlank()) return
        val intent = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).apply {
            putExtra(ContactsContract.Intents.Insert.PHONE, number)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.contact_call_unavailable))
        }
    }

    private fun openSendMessage(number: String) {
        if (number.isBlank()) return
        startActivity(
            ComposeActivity.createIntent(
                context = this,
                conversationId = number.filter { it.isDigit() || it == '+' }.ifBlank { number },
                title = number,
                recipientAddress = number
            )
        )
    }
}
