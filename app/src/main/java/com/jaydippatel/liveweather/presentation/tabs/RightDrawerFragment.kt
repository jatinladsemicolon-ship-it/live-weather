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
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ScrollView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.widget.ViewPager2
import com.jaydippatel.common.extension.fadeVisible
import com.jaydippatel.common.extension.popVisible
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.profile.NumberProfileActivity
import com.jaydippatel.liveweather.contactModule.presentation.search.DialerSearchActivity
import com.jaydippatel.liveweather.databinding.FragmentTabContainerBinding
import com.jaydippatel.liveweather.launcher.adapter.HomePagerAdapter
import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.defaultrole.SetDefaultSmsActivity
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import com.jaydippatel.liveweather.smsModule.presentation.search.SearchMessagesActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RightDrawerFragment : BaseFragment<FragmentTabContainerBinding>() {

    private val viewModel: RightDrawerViewModel by viewModels()
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
    private var hasShownResultsCard = false
    private var resultsHeightRetryCount = 0

    private val listAdapter = UnifiedSearchAdapter(
        onContactClick = { contact: UnifiedSearchRow.Contact ->
            hideKeyboard()
            startActivity(
                NumberProfileActivity.createIntent(
                    requireContext(),
                    contact.number,
                    contact.name
                )
            )
        },
        onConversationClick = { conversation: UnifiedSearchRow.Conversation ->
            hideKeyboard()
            openConversation(conversation.id, conversation.title, conversation.address)
        },
        onMessageClick = { message: UnifiedSearchRow.Message ->
            hideKeyboard()
            openConversation(message.conversationId, message.address, message.address)
        },
        onShowMoreClick = { section ->
            hideKeyboard()
            openFullSearch(section)
        },
        onToggleSection = { section ->
            viewModel.toggleSection(section)
            binding.searchResultsCard.scrollSearchResults.postDelayed({
                capResultsHeight()
            }, 250L)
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

                override fun onPageScrollStateChanged(state: Int) {
                    if (state == ViewPager2.SCROLL_STATE_DRAGGING && isSearchActive()) {
                        clearSearch()
                    }
                }
            }
            pageChangeCallback = callback
            viewPager.registerOnPageChangeCallback(callback)
            tabIndicator.onTabClicked = { position ->
                if (isSearchActive()) {
                    clearSearch()
                }
                viewPager.setCurrentItem(position, true)
            }

            searchResultsCard.rvSearchResults.adapter = listAdapter
            searchResultsCard.rvSearchResults.itemAnimator = null
            searchResultsCard.scrollSearchBar.attach(searchResultsCard.scrollSearchResults)
            etSearch.doOnTextChanged { text, _, _, _ ->
                val query = text?.toString().orEmpty()
                updateSearchActions(query.isNotEmpty())
                viewModel.onQueryChanged(query)
            }
            etSearch.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    hideKeyboard()
                    true
                } else {
                    false
                }
            }
            btnSearchClear.setOnClickListener { clearSearch() }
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

    override fun onPause() {
        super.onPause()
        view?.post {
            if (shouldResetWhenLeavingDrawer()) {
                resetDrawerUi()
            }
        }
    }

    override fun onDestroyView() {
        pageChangeCallback?.let { binding.viewPager.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        binding.tabIndicator.onTabClicked = null
        binding.searchResultsCard.rvSearchResults.adapter = null
        hasShownResultsCard = false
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
            val keepPreviousResults = state.isSearching && hasShownResultsCard
            val showCard = state.showResultsCard && (!state.isSearching || keepPreviousResults)
            tvSearchLoading.isVisible = false
            layoutContactsPermission.isVisible =
                showCard && !state.isSearching && !state.hasContactsPermission
            layoutSmsPermission.isVisible =
                showCard && !state.isSearching && !state.hasSmsPermission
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
            val showList = showCard &&
                !state.isError &&
                state.items.isNotEmpty() &&
                (!state.isSearching || keepPreviousResults)
            val showEmpty = showCard && !state.isSearching && state.isEmpty
            val showError = showCard && !state.isSearching && state.isError
            scrollSearchResults.isVisible = showList
            layoutSearchResultsScroll.isVisible = showList
            if (!showList) {
                scrollSearchBar.hideImmediately()
            }
            tvSearchEmpty.isVisible = showEmpty
            tvSearchError.isVisible = showError
            if (!state.isSearching) {
                listAdapter.updateHighlightQuery(state.query)
                listAdapter.submitList(state.items) {
                    if (showList) {
                        capResultsHeight()
                    }
                    updateResultsCardVisibility(showCard)
                }
            } else {
                updateResultsCardVisibility(showCard)
            }
        }
    }

    private fun updateResultsCardVisibility(showCard: Boolean) {
        val card = binding.searchResultsCard.layoutSearchResultsCard
        if (!showCard) {
            hasShownResultsCard = false
            card.animate().cancel()
            card.fadeVisible(false)
            card.updateLayoutParams { height = ViewGroup.LayoutParams.WRAP_CONTENT }
            return
        }

        val firstShow = !hasShownResultsCard
        hasShownResultsCard = true
        card.updateLayoutParams { height = ViewGroup.LayoutParams.WRAP_CONTENT }
        card.visibility = View.VISIBLE
        if (firstShow) {
            card.alpha = 0f
            card.fadeVisible(true)
        } else {
            card.alpha = 1f
        }
    }

    private fun capResultsHeight() {
        val scrollView = binding.searchResultsCard.scrollSearchResults
        if (!scrollView.isVisible) return
        resultsHeightRetryCount = 0
        scrollView.post { applyResultsHeightCap() }
    }

    private fun applyResultsHeightCap() {
        val scrollView = binding.searchResultsCard.scrollSearchResults
        if (!scrollView.isVisible) return
        val content = scrollView.getChildAt(0) ?: return
        val maxHeight = resources.getDimensionPixelSize(R.dimen.drawer_search_results_max_height)
        val contentHeight = content.height.takeIf { it > 0 } ?: content.measuredHeight
        if (contentHeight <= 0) {
            if (resultsHeightRetryCount < RESULTS_HEIGHT_MAX_RETRIES) {
                resultsHeightRetryCount++
                scrollView.post { applyResultsHeightCap() }
            }
            return
        }
        resultsHeightRetryCount = 0
        val overflows = contentHeight > maxHeight
        scrollView.updateLayoutParams {
            height = if (overflows) maxHeight else ViewGroup.LayoutParams.WRAP_CONTENT
        }
        val scrollBar = binding.searchResultsCard.scrollSearchBar
        if (overflows) {
            scrollView.post { scrollBar.showTemporarily() }
        } else {
            scrollBar.hideImmediately()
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

    private fun openFullSearch(section: UnifiedSearchSection) {
        val query = viewModel.uiState.value.query
        if (query.isBlank()) return
        when (section) {
            UnifiedSearchSection.CONTACTS -> {
                startActivity(DialerSearchActivity.createIntent(requireContext(), query))
            }
            UnifiedSearchSection.CONVERSATIONS,
            UnifiedSearchSection.MESSAGES -> {
                if (!DefaultSmsRoleHelper(requireContext().applicationContext).isDefaultSmsApp()) {
                    startActivity(Intent(requireContext(), SetDefaultSmsActivity::class.java))
                    return
                }
                startActivity(SearchMessagesActivity.createIntent(requireContext(), query))
            }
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

    private fun isSearchActive(): Boolean {
        return binding.etSearch.hasFocus() || !binding.etSearch.text.isNullOrBlank()
    }

    private fun clearSearch() {
        with(binding) {
            etSearch.setText("")
            etSearch.clearFocus()
            updateSearchActions(hasQuery = false)
        }
        hideKeyboard()
        updateResultsCardVisibility(false)
    }

    private fun updateSearchActions(hasQuery: Boolean) {
        with(binding) {
            btnSearchClear.popVisible(hasQuery)
            btnSearchMic.popVisible(!hasQuery)
        }
    }

    private fun shouldResetWhenLeavingDrawer(): Boolean {
        val hostActivity = activity ?: return false
        if (hostActivity.isChangingConfigurations) return false
        val launcherPager = hostActivity.findViewById<ViewPager2>(R.id.viewPager) ?: return false
        return launcherPager.currentItem != HomePagerAdapter.PAGE_APP_LIBRARY
    }

    private fun resetDrawerUi() {
        if (view == null) return
        clearSearch()
        resetScrollPositions(binding.root)
        binding.searchResultsCard.scrollSearchResults.scrollTo(0, 0)
    }

    private fun resetScrollPositions(view: View) {
        when (view) {
            is ScrollView -> view.scrollTo(0, 0)
            is NestedScrollView -> view.scrollTo(0, 0)
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                resetScrollPositions(view.getChildAt(index))
            }
        }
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
        const val RESULTS_HEIGHT_MAX_RETRIES = 5
    }
}
