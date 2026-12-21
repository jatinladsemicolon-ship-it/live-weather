package com.jaydippatel.liveweather.smsModule.presentation.quickreply

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.jaydippatel.liveweather.databinding.BottomSheetQuickReplyBinding
import com.jaydippatel.liveweather.smsModule.domain.model.QuickMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class QuickReplyBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetQuickReplyBinding? = null
    private val binding get() = _binding!!

    private val viewModel: QuickMessageViewModel by viewModels()

    private lateinit var listAdapter: QuickReplyOptionAdapter
    private var selectedId: String? = null
    private var latestMessages: List<QuickMessage> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetQuickReplyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (view.parent as? View)?.setBackgroundResource(android.R.color.transparent)
        setupViews()
        observeQuickMessages()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun setupViews() {
        listAdapter = QuickReplyOptionAdapter { option ->
            selectedId = option.id
            submitMappedOptions(latestMessages)
        }
        with(binding) {
            rvQuickReplies.adapter = listAdapter
            layoutAddQuickMessage.setOnClickListener {
                startActivity(Intent(requireContext(), QuickMessageActivity::class.java))
            }
            btnSendQuickReply.setOnClickListener {
                val chosen = latestMessages.firstOrNull { it.id == selectedId }
                    ?: latestMessages.firstOrNull()
                    ?: return@setOnClickListener
                setFragmentResult(REQUEST_KEY, bundleOf(RESULT_TEXT to chosen.text))
                dismiss()
            }
        }
    }

    private fun observeQuickMessages() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.quickMessages.collect { messages ->
                    latestMessages = messages
                    if (selectedId == null || messages.none { it.id == selectedId }) {
                        selectedId = messages.firstOrNull()?.id
                    }
                    submitMappedOptions(messages)
                    with(binding) {
                        rvQuickReplies.isVisible = messages.isNotEmpty()
                        tvEmptyState.isVisible = messages.isEmpty()
                        btnSendQuickReply.isEnabled = messages.isNotEmpty()
                        btnSendQuickReply.alpha = if (messages.isNotEmpty()) 1f else 0.45f
                    }
                }
            }
        }
    }

    private fun submitMappedOptions(messages: List<QuickMessage>) {
        val mapped = messages.map { message ->
            QuickReplyOptionUiModel(
                id = message.id,
                text = message.text,
                isSelected = message.id == selectedId
            )
        }
        listAdapter.submitList(mapped)
    }

    companion object {
        const val TAG = "QuickReplyBottomSheet"
        const val REQUEST_KEY = "quick_reply_request"
        const val RESULT_TEXT = "quick_reply_text"

        fun newInstance(): QuickReplyBottomSheet = QuickReplyBottomSheet()
    }
}
