package com.jaydippatel.liveweather.smsModule.presentation.inbox

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.SimpleItemAnimator
import com.jaydippatel.common.extension.hideSystemNavigationBar
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.extension.setVisibleAnimated
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsInboxBinding
import com.jaydippatel.liveweather.launcher.util.applySystemBarPadding
import com.jaydippatel.liveweather.presentation.common.GenericPopupMenu
import com.jaydippatel.liveweather.presentation.common.PopupMenuItem
import com.jaydippatel.liveweather.smsModule.presentation.archive.ArchiveActivity
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.defaultrole.SetDefaultSmsActivity
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PinMode
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PinMsgActivity
import com.jaydippatel.liveweather.smsModule.presentation.quickreply.QuickMessageActivity
import com.jaydippatel.liveweather.smsModule.presentation.scheduled.ScheduledMessagesActivity
import com.jaydippatel.liveweather.smsModule.presentation.search.SearchMessagesActivity
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactActivity
import com.jaydippatel.liveweather.smsModule.presentation.settings.OverlayInstructionActivity
import com.jaydippatel.liveweather.smsModule.presentation.settings.SmsSettingsActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.core.content.edit

@AndroidEntryPoint
class SmsInboxActivity : BaseActivity<ActivitySmsInboxBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsInboxBinding
        get() = ActivitySmsInboxBinding::inflate

    private val viewModel: SmsInboxViewModel by viewModels()

    private lateinit var listAdapter: SmsConversationAdapter
    private var hasPromptedContactsThisSession = false
    private var isSmsPermissionPermanentlyDenied = false
    private var lastRenderedSelectionMode: Boolean? = null
    private var renderedPinState: Map<String, Boolean> = emptyMap()
    private var renderedDraftState: Map<String, String> = emptyMap()
    private var pendingScrollToId: String? = null

    private val requiredPermissions = arrayOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.READ_CONTACTS
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val smsGranted = results[Manifest.permission.READ_SMS] == true || hasSmsPermission()
        if (!smsGranted && !shouldShowRequestPermissionRationale(Manifest.permission.READ_SMS)) {
            isSmsPermissionPermanentlyDenied = true
        }
        viewModel.onPermissionsResult(smsGranted)
    }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onRetrySync()
        }
    }

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        updateOtpBannerVisibility()
    }

    override fun onBackPress(): Boolean {
        if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            return true
        }
        val current = viewModel.uiState.value as? SmsInboxUiState.Content
        if (current?.isSelectionMode == true) {
            viewModel.clearSelection()
            return true
        }
        return false
    }

    override fun shouldHideNavigationBar(): Boolean = true

    override fun onCreated(savedInstanceState: Bundle?) {
        setupSystemBarsPadding()
        setupRecyclerView()
        setupClickListeners()
        setupDrawerListeners()
        observeViewModel()
    }

    private fun setupSystemBarsPadding() {
        val screenBg = ContextCompat.getColor(this, R.color.white)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(screenBg, screenBg),
            navigationBarStyle = SystemBarStyle.light(screenBg, screenBg)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
            true
        binding.drawerLayout.setBackgroundColor(screenBg)
        binding.root.setPadding(0, 0, 0, 0)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets -> insets }
        binding.mainContentLayout.applySystemBarPadding(
            applyTop = true,
            applyBottom = false,
            applyLeft = true,
            applyRight = true
        )
        binding.navigationView.applySystemBarPadding(
            applyTop = true,
            applyBottom = false,
            applyLeft = true,
            applyRight = true
        )
        hideSystemNavigationBar()
    }

    override fun onResume() {
        super.onResume()
        val hasSms = hasSmsPermission()
        if (hasSms) {
            isSmsPermissionPermanentlyDenied = false
        }
        viewModel.onResumeCheck(hasRequiredPermissions = hasSms)
        bindColoredAvatarSwitch()
        updateOtpBannerVisibility()
        if (hasSms && !hasContactsPermission() && !hasPromptedContactsThisSession) {
            hasPromptedContactsThisSession = true
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun setupRecyclerView() {
        listAdapter = SmsConversationAdapter(
            onItemClick = click@{ item ->
                if (GenericPopupMenu.consumeTapIfShowingOrRecent()) return@click
                val isSelection =
                    (viewModel.uiState.value as? SmsInboxUiState.Content)?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    openConversation(item.id, item.title, item.recipientAddress)
                }
            },
            onItemLongClick = longClick@{ _, item ->
                if (GenericPopupMenu.consumeTapIfShowingOrRecent()) return@longClick
                val isSelection =
                    (viewModel.uiState.value as? SmsInboxUiState.Content)?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.enterSelectionMode(item.id)
                }
            }
        )
        with(binding) {
            rvConversations.adapter = listAdapter
            (rvConversations.itemAnimator as? SimpleItemAnimator)?.apply {
                supportsChangeAnimations = false
                moveDuration = 160L
            }
            val swipeCallback = SmsInboxSwipeCallback(
                context = this@SmsInboxActivity,
                isSelectionMode = {
                    (viewModel.uiState.value as? SmsInboxUiState.Content)?.isSelectionMode == true
                },
                getItemAt = { position ->
                    listAdapter.currentList.getOrNull(position)
                },
                onSwipeRightOptions = { rowView, item ->
                    val popupAnchor = rowView.findViewById<View>(R.id.viewDivider) ?: rowView
                    showSwipeOptionsMenu(popupAnchor, item)
                },
                onSwipeLeftDelete = { item ->
                    showSwipeDeleteConfirmation(item)
                }
            )
            ItemTouchHelper(swipeCallback).attachToRecyclerView(rvConversations)
        }
    }

    private fun setupClickListeners() {
        applyNormalToolbar()
        with(binding) {
            fabNewMessage.setOnClickListener {
                launchActivity<SelectContactActivity>()
            }
            cardOtpBanner.setOnClickListener {
                requestOverlayPermission()
            }
            btnEnableOtp.setOnClickListener {
                requestOverlayPermission()
            }
        }
    }

    private fun setupDrawerListeners() {
        bindColoredAvatarSwitch()
        with(binding) {
            drawerRowColoredIcon.setOnClickListener {
                switchColoredIcon.toggle()
            }
            drawerRowPlayGame.setOnClickListener {
                drawerLayout.closeDrawer(GravityCompat.START)
                showToast(getString(R.string.sms_inbox_coming_soon))
            }
            drawerRowScheduled.setOnClickListener {
                drawerLayout.closeDrawer(GravityCompat.START)
                launchActivity<ScheduledMessagesActivity>()
            }
            drawerRowArchive.setOnClickListener {
                drawerLayout.closeDrawer(GravityCompat.START)
                launchActivity<ArchiveActivity>()
            }
            drawerRowPrivate.setOnClickListener {
                drawerLayout.closeDrawer(GravityCompat.START)
                viewModel.onPrivateVaultClicked()
            }
            drawerRowMarkAllRead.setOnClickListener {
                drawerLayout.closeDrawer(GravityCompat.START)
                viewModel.markAllRead()
            }
            drawerRowSettings.setOnClickListener {
                drawerLayout.closeDrawer(GravityCompat.START)
                launchActivity<SmsSettingsActivity>()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        renderState(state)
                    }
                }
                launch {
                    viewModel.quickOtpEnabled.collect {
                        updateOtpBannerVisibility()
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

    private fun renderState(state: SmsInboxUiState) {
        with(binding) {
            rvConversations.isVisible = state is SmsInboxUiState.Content
            layoutEmptyState.isVisible = state is SmsInboxUiState.Empty
            layoutSyncingBar.setVisibleAnimated(state is SmsInboxUiState.Empty && state.isSyncing)
            layoutStateAction.setVisibleAnimated(
                state is SmsInboxUiState.PermissionRequired || state is SmsInboxUiState.Error
            )
            fabNewMessage.isVisible =
                (state is SmsInboxUiState.Content && !state.isSelectionMode) ||
                        state is SmsInboxUiState.Empty
            updateOtpBannerVisibility()

            when (state) {
                is SmsInboxUiState.Content -> {
                    val modeChanged = lastRenderedSelectionMode != state.isSelectionMode
                    if (modeChanged) {
                        lastRenderedSelectionMode = state.isSelectionMode
                        if (state.isSelectionMode) {
                            applySelectionToolbar(state.selectedCount)
                        } else {
                            applyNormalToolbar()
                        }
                    } else if (state.isSelectionMode) {
                        toolbar.setTitle(
                            getString(
                                R.string.sms_inbox_selected_count,
                                state.selectedCount
                            )
                        )
                    }
                    val hasPreviousSnapshot = renderedPinState.isNotEmpty()
                    val newlyPinnedId = if (hasPreviousSnapshot) {
                        state.conversations.withIndex()
                            .filter { (_, item) ->
                                item.isPinned && renderedPinState[item.id] == false
                            }
                            .minByOrNull { it.index }
                            ?.value
                            ?.id
                    } else {
                        null
                    }
                    val newlyDraftedId = if (hasPreviousSnapshot) {
                        state.conversations.withIndex()
                            .filter { (_, item) ->
                                item.hasDraft && renderedDraftState[item.id] != item.snippet
                            }
                            .minByOrNull { it.index }
                            ?.value
                            ?.id
                    } else {
                        null
                    }
                    renderedPinState = state.conversations.associate { it.id to it.isPinned }
                    renderedDraftState = state.conversations
                        .filter { it.hasDraft }
                        .associate { it.id to it.snippet }
                    (newlyPinnedId ?: newlyDraftedId)?.let { targetId ->
                        pendingScrollToId = targetId
                    }
                    listAdapter.updateSelection(state.isSelectionMode, state.selectedIds)
                    listAdapter.submitList(state.conversations) {
                        scrollToPendingConversation()
                    }
                }

                SmsInboxUiState.PermissionRequired -> {
                    if (lastRenderedSelectionMode != false) {
                        lastRenderedSelectionMode = false
                        applyNormalToolbar()
                    }
                    tvStateTitle.setText(R.string.sms_inbox_permission_title)
                    tvStateSubtitle.setText(R.string.sms_inbox_permission_subtitle)
                    if (isSmsPermissionPermanentlyDenied) {
                        btnStateAction.setText(R.string.sms_inbox_open_settings)
                        btnStateAction.setOnClickListener {
                            openAppSettings()
                        }
                    } else {
                        btnStateAction.setText(R.string.sms_inbox_grant_permission)
                        btnStateAction.setOnClickListener {
                            permissionLauncher.launch(requiredPermissions)
                        }
                    }
                }

                is SmsInboxUiState.Error -> {
                    applyNormalToolbar()
                    tvStateTitle.setText(state.messageResId)
                    tvStateSubtitle.text = ""
                    btnStateAction.setText(R.string.sms_inbox_retry)
                    btnStateAction.setOnClickListener {
                        viewModel.onRetrySync()
                    }
                }

                SmsInboxUiState.Loading,
                is SmsInboxUiState.Empty -> {
                    if (lastRenderedSelectionMode != false) {
                        lastRenderedSelectionMode = false
                        applyNormalToolbar()
                    }
                }
            }
        }
    }

    private fun scrollToPendingConversation() {
        val conversationId = pendingScrollToId ?: return
        pendingScrollToId = null
        if (isDestroyed || isFinishing) return
        val index = listAdapter.currentList.indexOfFirst { it.id == conversationId }
        if (index < 0) return

        val recyclerView = binding.rvConversations
        val lm = recyclerView.layoutManager as? LinearLayoutManager ?: return
        val firstVisible = lm.findFirstVisibleItemPosition()
        val firstComplete = lm.findFirstCompletelyVisibleItemPosition()
        if (firstComplete >= 0 && index in firstComplete..firstComplete) {
            return
        }

        recyclerView.stopScroll()
        if (firstVisible >= 0 && kotlin.math.abs(index - firstVisible) > MAX_SMOOTH_SCROLL_DISTANCE) {
            val anchor = (index + SMOOTH_SCROLL_PRE_JUMP).coerceAtMost(listAdapter.itemCount - 1)
            lm.scrollToPositionWithOffset(anchor, 0)
        }
        val smoothScroller = object : LinearSmoothScroller(this) {
            override fun getVerticalSnapPreference(): Int = SNAP_TO_START
        }.apply {
            targetPosition = index
        }
        lm.startSmoothScroll(smoothScroller)
    }

    private fun handleEvent(event: SmsInboxEvent) {
        when (event) {
            SmsInboxEvent.NavigateToDefaultRole -> {
                launchActivity<SetDefaultSmsActivity>(finishCurrent = true)
            }

            is SmsInboxEvent.OpenPrivateVault -> {
                val mode = if (event.isPinSet) PinMode.UNLOCK else PinMode.SETUP
                startActivity(PinMsgActivity.createIntent(this, mode))
            }

            is SmsInboxEvent.ShowMessage -> {
                showSnackbar(getString(event.messageResId))
            }
        }
    }

    private fun applyNormalToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_inbox_title)
            setDefaultButtonBackground(R.drawable.bg_sms_round_button)
            setLeftAction(
                iconRes = R.drawable.ic_drawer_menu,
                contentDescription = getString(R.string.sms_inbox_menu_cd)
            ) {
                binding.drawerLayout.openDrawer(GravityCompat.START)
            }
            setRightAction1(
                iconRes = R.drawable.ic_search_tool,
                contentDescription = getString(R.string.sms_inbox_search_cd)
            ) {
                launchActivity<SearchMessagesActivity>()
            }
            setRightAction2(
                iconRes = R.drawable.ic_sms_more,
                contentDescription = getString(R.string.sms_inbox_more_cd)
            ) {
                showNormalOverflowMenu(rightAction2View)
            }
            hideRightAction3()
        }
    }

    private fun openConversation(conversationId: String, title: String, recipientAddress: String) {
        if (conversationId.startsWith(GROUP_CONVERSATION_PREFIX)) {
            startActivity(
                GroupChatActivity.createIntent(
                    context = this,
                    groupId = conversationId.removePrefix(GROUP_CONVERSATION_PREFIX),
                    title = title
                )
            )
        } else {
            startActivity(
                ComposeActivity.createIntent(
                    context = this,
                    conversationId = conversationId,
                    title = title,
                    recipientAddress = recipientAddress
                )
            )
        }
    }

    private fun showNormalOverflowMenu(anchor: View) {
        val hasUnread = listAdapter.currentList.any { it.isUnread }
        val items = buildList {
            if (hasUnread) {
                add(
                    PopupMenuItem(
                        iconRes = R.drawable.ic_sms_mark_all_read,
                        title = getString(R.string.sms_inbox_menu_mark_all_read),
                        onClick = { viewModel.markAllRead() }
                    )
                )
            }
            add(
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_select_conversations,
                    title = getString(R.string.sms_inbox_menu_select_conversations),
                    onClick = { viewModel.enterSelectionMode() }
                )
            )
            add(
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_quick_reply_menu,
                    title = getString(R.string.sms_inbox_menu_add_quick_reply),
                    onClick = { launchActivity<QuickMessageActivity>() }
                )
            )
        }
        GenericPopupMenu.show(anchor = anchor, items = items, animateAnchor = false)
    }

    private fun applySelectionToolbar(selectedCount: Int) {
        with(binding.toolbar) {
            setDefaultButtonBackground(android.R.color.transparent)
            setLeftAction(
                iconRes = R.drawable.ic_sms_close,
                contentDescription = getString(R.string.sms_inbox_clear_selection_cd)
            ) {
                viewModel.clearSelection()
            }
            setTitle(getString(R.string.sms_inbox_selected_count, selectedCount))
            setRightAction1(
                iconRes = R.drawable.ic_sms_block,
                contentDescription = getString(R.string.sms_profile_block)
            ) {
                showBlockSelectedConfirmation()
            }
            setRightAction2(
                iconRes = R.drawable.ic_sms_delete_outline,
                contentDescription = getString(R.string.sms_inbox_action_delete)
            ) {
                showDeleteSelectedConfirmation()
            }
            setRightAction3(
                iconRes = R.drawable.ic_sms_more,
                contentDescription = getString(R.string.sms_inbox_more_cd)
            ) { anchor ->
                showSelectionOverflowMenu(anchor)
            }
        }
    }

    private fun showSelectionOverflowMenu(anchor: View) {
        val state = viewModel.uiState.value as? SmsInboxUiState.Content ?: return
        val selectedItems = state.conversations.filter { it.id in state.selectedIds }
        val allSelected = state.conversations.isNotEmpty() &&
            state.selectedIds.size == state.conversations.size
        val items = buildList {
            if (state.conversations.isNotEmpty()) {
                add(
                    PopupMenuItem(
                        iconRes = R.drawable.ic_sms_select_conversations,
                        title = getString(
                            if (allSelected) {
                                R.string.sms_inbox_action_deselect_all
                            } else {
                                R.string.sms_inbox_action_select_all
                            }
                        ),
                        onClick = { viewModel.selectAll() }
                    )
                )
            }
            if (selectedItems.isEmpty()) return@buildList
            val shouldPin = selectedItems.any { !it.isPinned }
            val hasUnread = selectedItems.any { it.isUnread }
            add(
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_pin,
                    title = getString(
                        if (shouldPin) {
                            R.string.sms_inbox_action_pin_conversation
                        } else {
                            R.string.sms_inbox_action_unpin_conversation
                        }
                    ),
                    onClick = { viewModel.pinSelected() }
                )
            )
            add(
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_archive,
                    title = getString(R.string.sms_inbox_action_archive),
                    onClick = { viewModel.archiveSelected() }
                )
            )
            add(
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_lock,
                    title = getString(R.string.sms_private_move_to),
                    onClick = { viewModel.moveSelectedToPrivate() }
                )
            )
            add(
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_mark_read,
                    title = getString(
                        if (hasUnread) {
                            R.string.sms_inbox_action_mark_read
                        } else {
                            R.string.sms_inbox_action_mark_unread
                        }
                    ),
                    onClick = {
                        if (hasUnread) {
                            viewModel.markSelectedAsRead()
                        } else {
                            viewModel.markSelectedAsUnread()
                        }
                    }
                )
            )
        }
        GenericPopupMenu.show(anchor = anchor, items = items, animateAnchor = false)
    }

    private fun openAppSettings() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
        )
    }

    private fun showBlockSelectedConfirmation() {
        val state = viewModel.uiState.value as? SmsInboxUiState.Content ?: return
        if (state.selectedCount == 0) {
            showToast(getString(R.string.sms_inbox_select_at_least_one))
            return
        }
        if (supportFragmentManager.findFragmentByTag(TAG_BLOCK_SELECTED) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_inbox_block_selected_title),
            message = getString(R.string.sms_inbox_block_selected_message),
            positiveLabel = getString(R.string.sms_profile_block),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.blockSelected() })
        }.show(supportFragmentManager, TAG_BLOCK_SELECTED)
    }

    private fun showSwipeOptionsMenu(anchor: View, item: SmsConversationUiModel) {
        val items = listOf(
            PopupMenuItem(
                iconRes = R.drawable.ic_sms_pin,
                title = getString(
                    if (item.isPinned) {
                        R.string.sms_inbox_action_unpin_conversation
                    } else {
                        R.string.sms_inbox_action_pin_conversation
                    }
                ),
                onClick = { viewModel.togglePin(item) }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_sms_mute,
                title = getString(
                    if (item.isMuted) {
                        R.string.sms_inbox_action_unmute_notifications
                    } else {
                        R.string.sms_inbox_action_mute_notifications
                    }
                ),
                onClick = { viewModel.toggleMute(item) }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_sms_mark_read,
                title = getString(
                    if (item.isUnread) {
                        R.string.sms_inbox_action_mark_read
                    } else {
                        R.string.sms_inbox_action_mark_unread
                    }
                ),
                onClick = { viewModel.toggleRead(item) }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_sms_lock,
                title = getString(R.string.sms_private_move_to),
                onClick = { viewModel.moveToPrivate(item) }
            )
        )
        GenericPopupMenu.show(anchor = anchor, items = items, animateAnchor = false)
    }

    private fun showSwipeDeleteConfirmation(item: SmsConversationUiModel) {
        GenericDialog.newInstance(
            title = getString(R.string.sms_profile_delete_confirm_title),
            message = getString(R.string.sms_profile_delete_confirm_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.trashConversation(item) })
        }.show(supportFragmentManager, TAG_SWIPE_DELETE)
    }

    private fun showDeleteSelectedConfirmation() {
        val state = viewModel.uiState.value as? SmsInboxUiState.Content ?: return
        if (state.selectedCount == 0) {
            showToast(getString(R.string.sms_inbox_select_at_least_one))
            return
        }
        if (supportFragmentManager.findFragmentByTag(TAG_DELETE_SELECTED) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_inbox_delete_selected_title),
            message = getString(R.string.sms_inbox_delete_selected_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteSelected() })
        }.show(supportFragmentManager, TAG_DELETE_SELECTED)
    }

    private fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun bindColoredAvatarSwitch() {
        val enabled = getSharedPreferences(SmsUiPrefs.NAME, MODE_PRIVATE)
            .getBoolean(SmsUiPrefs.KEY_COLORED_AVATAR, true)
        viewModel.setUseColoredAvatar(enabled)
        with(binding.switchColoredIcon) {
            setOnCheckedChangeListener(null)
            isChecked = enabled
            setOnCheckedChangeListener { _, isChecked ->
                this@SmsInboxActivity.getSharedPreferences(SmsUiPrefs.NAME, MODE_PRIVATE)
                    .edit {
                        putBoolean(SmsUiPrefs.KEY_COLORED_AVATAR, isChecked)
                    }
                viewModel.setUseColoredAvatar(isChecked)
            }
        }
    }

    private fun updateOtpBannerVisibility() {
        val state = viewModel.uiState.value
        val showForState = (state is SmsInboxUiState.Content && !state.isSelectionMode) ||
                state is SmsInboxUiState.Empty
        val shouldShow = showForState &&
                viewModel.quickOtpEnabled.value &&
                !Settings.canDrawOverlays(this)
        binding.cardOtpBanner.isVisible = shouldShow
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            updateOtpBannerVisibility()
            return
        }
        val packageIntent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:$packageName".toUri()
        )
        try {
            overlayPermissionLauncher.launch(packageIntent)
        } catch (_: Exception) {
            runCatching {
                overlayPermissionLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
        }
        lifecycleScope.launch {
            delay(400)
            if (isFinishing || isDestroyed || Settings.canDrawOverlays(this@SmsInboxActivity)) {
                return@launch
            }
            startActivity(OverlayInstructionActivity.createIntent(this@SmsInboxActivity))
        }
    }

    private fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        const val MAX_SMOOTH_SCROLL_DISTANCE = 12
        const val SMOOTH_SCROLL_PRE_JUMP = 6
        const val TAG_BLOCK_SELECTED = "tag_inbox_block_selected"
        const val TAG_DELETE_SELECTED = "tag_inbox_delete_selected"
        const val TAG_SWIPE_DELETE = "tag_inbox_swipe_delete"
        const val GROUP_CONVERSATION_PREFIX = "group_"
    }
}
