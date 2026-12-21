package com.jaydippatel.liveweather.launcher.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.liveweather.launcher.adapter.RecentSearchAdapter
import com.jaydippatel.liveweather.databinding.ActivityBrowseBinding
import com.jaydippatel.liveweather.launcher.model.SearchHistory
import com.jaydippatel.liveweather.launcher.settings.BaseSettingsActivity
import com.jaydippatel.liveweather.launcher.util.SmartSearchHistory
import com.jaydippatel.liveweather.launcher.util.WebSearchHelper

class WebBrowseActivity :
    BaseSettingsActivity<ActivityBrowseBinding>(ActivityBrowseBinding::inflate) {

    private lateinit var historyAdapter: RecentSearchAdapter
    private val history = mutableListOf<SearchHistory>()

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val query = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (query.isNotEmpty()) {
                binding.etSearch.setText(query)
                performSearch(query)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.btnBack.setOnClickListener { finish() }
        setupHistoryRecyclerView()
        loadSavedHistory()

        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                val query = binding.etSearch.text.toString().trim()
                if (query.isNotEmpty()) performSearch(query)
                true
            } else {
                false
            }
        }
        binding.ivSearchIcon.setOnClickListener {
            val query = binding.etSearch.text.toString().trim()
            if (query.isNotEmpty()) performSearch(query)
        }
        binding.ivMicIcon.setOnClickListener { startVoiceSearch() }

        if (intent.getBooleanExtra(EXTRA_START_VOICE, false)) {
            binding.root.post { startVoiceSearch() }
        } else {
            binding.etSearch.requestFocus()
            binding.etSearch.postDelayed({ showKeyboard(binding.etSearch) }, 200)
        }
    }

    private fun startVoiceSearch() {
        runCatching {
            speechLauncher.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                }
            )
        }.onFailure {
            binding.etSearch.requestFocus()
            showKeyboard(binding.etSearch)
        }
    }

    private fun showKeyboard(view: View) {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun setupHistoryRecyclerView() {
        historyAdapter = RecentSearchAdapter(
            items = emptyList(),
            onItemClick = { item ->
                binding.etSearch.setText(item.query)
                binding.etSearch.setSelection(item.query.length)
                performSearch(item.query)
            },
            onFillClick = { item ->
                binding.etSearch.setText(item.query)
                binding.etSearch.setSelection(item.query.length)
                binding.etSearch.requestFocus()
                showKeyboard(binding.etSearch)
            },
            onDeleteClick = { item ->
                SmartSearchHistory.remove(this, item.query)
                history.removeAll { it.query == item.query }
                historyAdapter.updateData(history.toList())
            }
        )
        binding.rvHistory.layoutManager = LinearLayoutManager(this)
        binding.rvHistory.adapter = historyAdapter
    }

    private fun loadSavedHistory() {
        history.clear()
        SmartSearchHistory.load(this).forEach { query ->
            history.add(SearchHistory(query = query, timestamp = System.currentTimeMillis()))
        }
        historyAdapter.updateData(history.toList())
    }

    private fun performSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        history.removeAll { it.query.equals(trimmed, ignoreCase = true) }
        history.add(0, SearchHistory(query = trimmed, timestamp = System.currentTimeMillis()))
        historyAdapter.updateData(history.toList())
        WebSearchHelper.openWebSearch(this, trimmed)
    }

    companion object {
        const val EXTRA_START_VOICE = "extra_start_voice"
    }
}
