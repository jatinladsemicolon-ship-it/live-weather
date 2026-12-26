package com.jaydippatel.liveweather.contactModule.presentation.dialer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.commit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.call.OutgoingCallLauncher
import com.jaydippatel.liveweather.contactModule.presentation.call.OutgoingCallViewModel
import com.jaydippatel.liveweather.contactModule.presentation.incall.InCallActivity
import com.jaydippatel.liveweather.contactModule.presentation.search.DialerSearchActivity
import com.jaydippatel.liveweather.contactModule.presentation.settings.DialerSettingsActivity
import com.jaydippatel.liveweather.databinding.ActivityDialerBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DialerActivity : BaseActivity<ActivityDialerBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityDialerBinding
        get() = ActivityDialerBinding::inflate

    private val viewModel: DialerViewModel by viewModels()
    private val outgoingCallViewModel: OutgoingCallViewModel by viewModels()
    private var selectedTab = DialerTab.RECENT
    private var pendingCallNumber: String? = null
    private var isLaunchingCall: Boolean = false

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val number = pendingCallNumber
        pendingCallNumber = null
        if (grants[Manifest.permission.CALL_PHONE] == true && !number.isNullOrBlank()) {
            placeCallAfterPermission(number)
        } else {
            showSnackbar(getString(R.string.contact_call_permission_needed))
        }
    }

    override fun shouldHideNavigationBar(): Boolean = true

    override fun onCreated(savedInstanceState: Bundle?) {
        selectedTab = savedInstanceState?.getString(KEY_TAB)
            ?.let { runCatching { DialerTab.valueOf(it) }.getOrNull() }
            ?: resolveStartTab(intent)
        setupToolbar()
        setupTabs()
        binding.bannerReturnToCall.setOnClickListener { openActiveCallScreen() }
        if (savedInstanceState == null) {
            showTab(selectedTab)
        } else {
            renderTabs(selectedTab)
        }
        observeCalls()
        observeActiveCallBanner()
        observeSelection()
        handleTelIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        isLaunchingCall = false
        renderReturnToCallBanner(viewModel.activeCalls.value)
    }

    override fun onBackPress(): Boolean {
        if (viewModel.isSelecting()) {
            viewModel.clearSelection()
            return true
        }
        return false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_TAB, selectedTab.name)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTelIntent(intent)
        if (intent.getStringExtra(EXTRA_START_TAB) == TAB_CONTACTS) {
            showTab(DialerTab.CONTACTS)
        }
    }

    private fun resolveStartTab(source: Intent?): DialerTab {
        return if (source?.getStringExtra(EXTRA_START_TAB) == TAB_CONTACTS) {
            DialerTab.CONTACTS
        } else {
            DialerTab.RECENT
        }
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.contact_dialer_title)
            hideLeftAction()
            setDefaultButtonBackground(R.drawable.bg_sms_round_button)
            setRightAction1(
                iconRes = R.drawable.ic_search_tool,
                contentDescription = getString(R.string.contact_search_cd),
                onClick = { launchActivity<DialerSearchActivity>() }
            )
            setRightAction2(
                iconRes = R.drawable.ic_sms_settings,
                contentDescription = getString(R.string.contact_settings_cd),
                onClick = { launchActivity<DialerSettingsActivity>() }
            )
            hideRightAction3()
        }
    }

    private fun setupTabs() {
        with(binding) {
            tabKeypad.setOnClickListener { launchActivity<KeypadActivity>() }
            tabRecent.setOnClickListener { showTab(DialerTab.RECENT) }
            tabContacts.setOnClickListener { showTab(DialerTab.CONTACTS) }
        }
    }

    private fun showTab(tab: DialerTab) {
        selectedTab = tab
        val recent = supportFragmentManager.findFragmentByTag(TAG_RECENT) as? RecentCallsFragment
        val contacts = supportFragmentManager.findFragmentByTag(TAG_CONTACTS) as? ContactsFragment
        supportFragmentManager.commit {
            val recentFragment = recent ?: RecentCallsFragment().also {
                add(R.id.dialerContent, it, TAG_RECENT)
            }
            val contactsFragment = contacts ?: ContactsFragment().also {
                add(R.id.dialerContent, it, TAG_CONTACTS)
            }
            if (tab == DialerTab.RECENT) {
                show(recentFragment)
                hide(contactsFragment)
            } else {
                show(contactsFragment)
                hide(recentFragment)
            }
        }
        renderTabs(tab)
        renderSelectionChrome()
    }

    private fun renderTabs(tab: DialerTab) = with(binding) {
        val selectedGreen = ContextCompat.getColor(this@DialerActivity, R.color.alarm_primary)
        val unselected = ContextCompat.getColor(this@DialerActivity, R.color.dark)

        fun tintTab(icon: ImageView, label: TextView, pill: View, selected: Boolean) {
            if (selected) {
                icon.setColorFilter(selectedGreen)
                label.setTextColor(selectedGreen)
            } else {
                icon.clearColorFilter()
                label.setTextColor(unselected)
            }
            pill.isSelected = selected
        }

        tintTab(ivTabKeypad, tvTabKeypad, layoutTabKeypad, false)
        tintTab(ivTabRecent, tvTabRecent, layoutTabRecent, tab == DialerTab.RECENT)
        tintTab(ivTabContacts, tvTabContacts, layoutTabContacts, tab == DialerTab.CONTACTS)
        toolbar.setTitle(
            if (tab == DialerTab.CONTACTS) {
                R.string.contact_tab_title
            } else {
                R.string.contact_dialer_title
            }
        )
    }

    private fun observeSelection() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { renderSelectionChrome() }
            }
        }
    }

    private fun renderSelectionChrome() {
        val selecting = viewModel.isSelecting() && selectedTab == DialerTab.RECENT
        with(binding) {
            toolbar.isVisible = !selecting
            layoutDialerNav.isVisible = !selecting
        }
    }

    private fun observeCalls() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is DialerEvent.PlaceCall -> placeCall(event.number)
                    }
                }
            }
        }
    }

    private fun observeActiveCallBanner() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.activeCalls.collect { calls ->
                    renderReturnToCallBanner(calls)
                }
            }
        }
    }

    private fun renderReturnToCallBanner(calls: List<com.jaydippatel.liveweather.contactModule.domain.model.InCallSnapshot>) {
        // Only show when a real connected/held call exists and we aren't actively launching a call
        // (avoids the brief 0.1s flash right before InCallActivity opens).
        val hasEstablishedCall = calls.any {
            it.state.equals(STATE_ACTIVE, ignoreCase = true) ||
                it.state.equals(STATE_HOLDING, ignoreCase = true)
        }
        binding.bannerReturnToCall.isVisible = hasEstablishedCall && !isLaunchingCall
    }

    private fun openActiveCallScreen() {
        val intent = Intent(this, InCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
    }

    private fun handleTelIntent(source: Intent?) {
        if (source?.action != Intent.ACTION_CALL) return
        val number = source.data?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: return
        placeCall(number)
    }

    private fun placeCall(number: String) {
        if (!hasPermission(Manifest.permission.CALL_PHONE) ||
            !hasPermission(Manifest.permission.READ_PHONE_STATE)
        ) {
            pendingCallNumber = number
            callPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CALL_PHONE,
                    Manifest.permission.READ_PHONE_STATE
                )
            )
            return
        }
        placeCallAfterPermission(number)
    }

    private fun placeCallAfterPermission(number: String) {
        isLaunchingCall = true
        binding.bannerReturnToCall.isVisible = false
        OutgoingCallLauncher.place(
            activity = this,
            viewModel = outgoingCallViewModel,
            number = number
        ) {
            isLaunchingCall = false
            renderReturnToCallBanner(viewModel.activeCalls.value)
            showSnackbar(getString(R.string.contact_call_unavailable))
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private enum class DialerTab {
        RECENT,
        CONTACTS
    }

    companion object {
        const val EXTRA_START_TAB = "extra_dialer_start_tab"
        const val TAB_CONTACTS = "CONTACTS"
        private const val KEY_TAB = "dialer_selected_tab"
        private const val TAG_RECENT = "dialer_recent"
        private const val TAG_CONTACTS = "dialer_contacts"
        private const val STATE_ACTIVE = "ACTIVE"
        private const val STATE_HOLDING = "HOLDING"
    }
}
