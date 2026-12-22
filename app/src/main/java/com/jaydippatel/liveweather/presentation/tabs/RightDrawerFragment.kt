package com.jaydippatel.liveweather.presentation.tabs

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.widget.ViewPager2
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.profile.NumberProfileActivity
import com.jaydippatel.liveweather.databinding.FragmentTabContainerBinding
import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.defaultrole.SetDefaultSmsActivity
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RightDrawerFragment : BaseFragment<FragmentTabContainerBinding>() {

    private val viewModel: RightDrawerViewModel by viewModels()
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null

    private val listAdapter = UnifiedSearchAdapter(
        onContactClick = { contact ->
            hideKeyboard()
            startActivity(
                NumberProfileActivity.createIntent(
                    requireContext(),
                    contact.number,
                    contact.name
                )
            )
        },
        onConversationClick = { conversation ->
            hideKeyboard()
            openConversation(conversation.id, conversation.title, conversation.address)
        },
        onMessageClick = { message ->
            hideKeyboard()
            openConversation(message.conversationId, message.address, message.address)
        }
    )

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            val openSettings = !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)
            syncPermissions(contactsOpenSettings = openSettings)
        } else {
            syncPermissions()
        }
    }

    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            val openSettings = !shouldShowRequestPermissionRationale(Manifest.permission.READ_SMS)
            syncPermissions(smsOpenSettings = openSettings)
        } else {
            syncPermissions()
        }
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchVoiceSearch()
        } else {
            showToast(getString(R.string.drawer_search_voice_permission))
        }
    }

    private val voiceSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            .orEmpty()
        if (spoken.isNotBlank()) {
            with(binding) {
                etSearch.setText(spoken)
                etSearch.setSelection(spoken.length)
            }
        }
    }

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentTabContainerBinding
        get() = FragmentTabContainerBinding::inflate

    override fun onCreated(savedInstanceState: Bundle?) {
        with(binding) {
            viewPager.adapter = TabPagerAdapter(this@RightDrawerFragment)

            val callback = object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    tabIndicator.setCurrentPage(position)
                }
            }
            pageChangeCallback = callback
            viewPager.registerOnPageChangeCallback(callback)
            tabIndicator.onTabClicked = { position ->
                viewPager.setCurrentItem(position, true)
            }

            searchResultsCard.rvSearchResults.adapter = listAdapter
            etSearch.doOnTextChanged { text, _, _, _ ->
                viewModel.onQueryChanged(text?.toString().orEmpty())
            }
            etSearch.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    hideKeyboard()
                    true
                } else {
                    false
                }
            }
            btnSearchMic.setOnClickListener { onMicClicked() }
            searchResultsCard.btnContactsPermission.setOnClickListener {
                if (viewModel.uiState.value.contactsOpenSettings) {
                    openAppSettings()
                } else {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
            }
            searchResultsCard.btnSmsPermission.setOnClickListener {
                if (viewModel.uiState.value.smsOpenSettings) {
                    openAppSettings()
                } else {
                    smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                }
            }
        }
        observeViewModel()
        syncPermissions()
    }

    override fun onResume() {
        super.onResume()
        syncPermissions()
    }

    override fun onDestroyView() {
        pageChangeCallback?.let { binding.viewPager.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        binding.tabIndicator.onTabClicked = null
        binding.searchResultsCard.rvSearchResults.adapter = null
        super.onDestroyView()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { renderState(it) }
            }
        }
    }

    private fun renderState(state: RightDrawerUiState) {
        with(binding.searchResultsCard) {
            layoutSearchResultsCard.isVisible = state.showResultsCard
            tvSearchLoading.isVisible = state.showResultsCard && state.isSearching
            layoutContactsPermission.isVisible =
                state.showResultsCard && !state.hasContactsPermission
            layoutSmsPermission.isVisible =
                state.showResultsCard && !state.hasSmsPermission
            btnContactsPermission.setText(
                if (state.contactsOpenSettings) {
                    R.string.contact_call_log_permission_settings
                } else {
                    R.string.contact_call_log_permission_allow
                }
            )
            btnSmsPermission.setText(
                if (state.smsOpenSettings) {
                    R.string.contact_call_log_permission_settings
                } else {
                    R.string.contact_call_log_permission_allow
                }
            )
            val showList = state.showResultsCard &&
                !state.isSearching &&
                !state.isError &&
                state.items.isNotEmpty()
            scrollSearchResults.isVisible = showList
            tvSearchEmpty.isVisible = state.showResultsCard &&
                !state.isSearching &&
                state.isEmpty
            tvSearchError.isVisible = state.showResultsCard &&
                !state.isSearching &&
                state.isError
            listAdapter.submitList(state.items)
            if (showList) {
                capResultsHeight()
            }
        }
    }

    private fun capResultsHeight() {
        val scrollView = binding.searchResultsCard.scrollSearchResults
        scrollView.updateLayoutParams { height = ViewGroup.LayoutParams.WRAP_CONTENT }
        scrollView.post {
            val maxHeight = resources.getDimensionPixelSize(R.dimen.drawer_search_results_max_height)
            if (scrollView.height > maxHeight) {
                scrollView.updateLayoutParams { height = maxHeight }
            }
        }
    }

    private fun syncPermissions(
        contactsOpenSettings: Boolean = viewModel.uiState.value.contactsOpenSettings,
        smsOpenSettings: Boolean = viewModel.uiState.value.smsOpenSettings
    ) {
        val contactsGranted = hasPermission(Manifest.permission.READ_CONTACTS)
        val smsGranted = hasPermission(Manifest.permission.READ_SMS)
        viewModel.onPermissionsChanged(
            hasContactsPermission = contactsGranted,
            contactsOpenSettings = !contactsGranted &&
                contactsOpenSettings &&
                !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS),
            hasSmsPermission = smsGranted,
            smsOpenSettings = !smsGranted &&
                smsOpenSettings &&
                !shouldShowRequestPermissionRationale(Manifest.permission.READ_SMS)
        )
    }

    private fun onMicClicked() {
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
            launchVoiceSearch()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.drawer_search_voice_prompt))
        }
        try {
            voiceSearchLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.contact_search_voice_unavailable))
        }
    }

    private fun openConversation(conversationId: String, title: String, address: String) {
        if (!DefaultSmsRoleHelper(requireContext().applicationContext).isDefaultSmsApp()) {
            startActivity(Intent(requireContext(), SetDefaultSmsActivity::class.java))
            return
        }
        if (conversationId.startsWith(GROUP_CONVERSATION_PREFIX)) {
            startActivity(
                GroupChatActivity.createIntent(
                    context = requireContext(),
                    groupId = conversationId.removePrefix(GROUP_CONVERSATION_PREFIX),
                    title = title
                )
            )
        } else {
            startActivity(
                ComposeActivity.createIntent(
                    context = requireContext(),
                    conversationId = conversationId,
                    title = title.ifBlank { address },
                    recipientAddress = address
                )
            )
        }
    }

    private fun openAppSettings() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", requireContext().packageName, null)
            )
        )
    }

    private fun hideKeyboard() {
        val focused = binding.etSearch
        focused.clearFocus()
        val imm = ContextCompat.getSystemService(requireContext(), InputMethodManager::class.java)
        imm?.hideSoftInputFromWindow(focused.windowToken, 0)
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        const val GROUP_CONVERSATION_PREFIX = "group_"
    }
}
