package com.jaydippatel.liveweather.contactModule.presentation.search

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.LayoutInflater
import android.view.inputmethod.EditorInfo
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.profile.NumberProfileActivity
import com.jaydippatel.liveweather.databinding.ActivityDialerSearchBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DialerSearchActivity : BaseActivity<ActivityDialerSearchBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityDialerSearchBinding
        get() = ActivityDialerSearchBinding::inflate

    private val viewModel: DialerSearchViewModel by viewModels()

    private val listAdapter = DialerSearchAdapter(
        onHeaderToggle = { section -> viewModel.toggleSection(section) },
        onContactClick = { contact ->
            startActivity(NumberProfileActivity.createIntent(this, contact.number, contact.name))
        },
        onRecentClick = { recent ->
            startActivity(NumberProfileActivity.createIntent(this, recent.number, recent.title))
        }
    )

    private val voiceSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            with(binding) {
                etSearch.setText(spoken)
                etSearch.setSelection(spoken.length)
            }
        }
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
        applyInitialQuery()
    }

    private fun applyInitialQuery() {
        val query = intent.getStringExtra(EXTRA_QUERY).orEmpty()
        if (query.isBlank()) return
        with(binding) {
            etSearch.setText(query)
            etSearch.setSelection(query.length)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh(
            canReadContacts = hasPermission(Manifest.permission.READ_CONTACTS),
            canReadCallLogs = hasPermission(Manifest.permission.READ_CALL_LOG)
        )
    }

    private fun setupViews() {
        with(binding) {
            rvSearchResults.adapter = listAdapter
            btnBack.setOnClickListener { finish() }
            btnClear.setOnClickListener {
                etSearch.setText("")
                rvSearchResults.scrollToPosition(0)
            }
            btnMic.setOnClickListener { launchVoiceSearch() }
            etSearch.doOnTextChanged { text, _, _, _ ->
                val value = text?.toString().orEmpty()
                btnClear.isVisible = value.isNotEmpty()
                viewModel.onQueryChanged(value)
            }
            etSearch.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    viewModel.onQueryChanged(etSearch.text?.toString().orEmpty())
                    true
                } else {
                    false
                }
            }
            etSearch.requestFocus()
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderState(state)
                }
            }
        }
    }

    private fun renderState(state: DialerSearchUiState) {
        with(binding) {
            progressLoading.isVisible = state is DialerSearchUiState.Loading
            rvSearchResults.isVisible = state is DialerSearchUiState.Content
            tvEmptyState.isVisible = state is DialerSearchUiState.Empty

            when (state) {
                DialerSearchUiState.Loading -> Unit
                is DialerSearchUiState.Empty -> {
                    tvEmptyState.text = if (state.query.isBlank()) {
                        getString(R.string.contact_search_empty)
                    } else {
                        getString(R.string.contact_search_empty_query, state.query)
                    }
                    listAdapter.submitList(emptyList())
                }
                is DialerSearchUiState.Content -> {
                    listAdapter.submitList(state.items)
                }
            }
        }
    }

    private fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.contact_search_voice_prompt))
        }
        try {
            voiceSearchLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.contact_search_voice_unavailable))
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val EXTRA_QUERY = "extra_query"

        fun createIntent(context: android.content.Context, query: String): Intent {
            return Intent(context, DialerSearchActivity::class.java).apply {
                putExtra(EXTRA_QUERY, query)
            }
        }
    }
}
