package com.jaydippatel.liveweather.presentation.tabs

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.jaydippatel.liveweather.contactModule.presentation.call.OutgoingCallLauncher
import com.jaydippatel.liveweather.contactModule.presentation.call.OutgoingCallViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.navigation.DialerEntryLauncher
import com.jaydippatel.liveweather.contactModule.presentation.profile.NumberProfileActivity
import com.jaydippatel.liveweather.databinding.FragmentDialerBinding
import com.jaydippatel.liveweather.launcher.util.AppManager
import com.jaydippatel.liveweather.newsModule.presentation.article.NewsArticleActivity
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleMapper
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel
import com.jaydippatel.liveweather.newsModule.presentation.list.NewsActivity
import com.jaydippatel.liveweather.newsModule.presentation.preview.NewsPreviewUiState
import com.jaydippatel.liveweather.newsModule.presentation.preview.NewsPreviewViewModel
import com.jaydippatel.liveweather.newsModule.presentation.preview.NewsVerticalPreviewAdapter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DialerFragment : BaseFragment<FragmentDialerBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentDialerBinding
        get() = FragmentDialerBinding::inflate

    private val viewModel: DialerTabViewModel by viewModels()
    private val newsViewModel: NewsPreviewViewModel by viewModels()
    private lateinit var newsListAdapter: NewsVerticalPreviewAdapter
    private var writeCallLogPermissionRequested = false
    private val callLogObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            if (isAdded && hasPermission(Manifest.permission.READ_CALL_LOG)) {
                viewModel.loadRecentCalls()
            }
        }
    }
    private val outgoingCallViewModel: OutgoingCallViewModel by viewModels()
    private var pendingCallNumber: String? = null
    private var pendingOpenContacts = false

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val number = pendingCallNumber
        pendingCallNumber = null
        if (grants[Manifest.permission.CALL_PHONE] == true && !number.isNullOrBlank()) {
            placeOutgoingCallAfterPermission(number)
        } else {
            showToast(getString(R.string.contact_call_permission_needed))
        }
    }

    private val recentAdapter = DialerHomeRecentAdapter(
        onRowClick = { call ->
            startActivity(NumberProfileActivity.createIntent(requireContext(), call.number, call.title))
        },
        onCallClick = { call -> viewModel.placeCall(call.number) }
    )

    private val favoriteAdapter = DialerFavoriteAdapter(
        onContactClick = { contact ->
            startActivity(
                NumberProfileActivity.createIntent(
                    requireContext(),
                    contact.phoneNumber,
                    contact.name.ifBlank { contact.phoneNumber }
                )
            )
        },
        onAddClick = { openAddContact() }
    )

    private val callLogPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.READ_CALL_LOG] == true || hasPermission(Manifest.permission.READ_CALL_LOG)) {
            viewModel.loadRecentCalls()
        } else {
            val openSettings = !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG)
            viewModel.onCallLogPermissionDenied(openSettings)
        }
    }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.loadFavorites()
            if (pendingOpenContacts) {
                pendingOpenContacts = false
                DialerEntryLauncher.openContacts(requireContext())
            }
        } else {
            val openSettings = !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)
            viewModel.onContactsPermissionDenied(openSettings)
            if (pendingOpenContacts && openSettings) {
                pendingOpenContacts = false
                openAppSettings()
            } else {
                pendingOpenContacts = false
            }
        }
    }

    override fun onCreated(savedInstanceState: Bundle?) = with(binding) {
        bindDynamicAppIcons()
        rvRecentCalls.adapter = recentAdapter
        rvFavorites.adapter = favoriteAdapter
        rvFavorites.itemAnimator = null
        rvFavorites.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS

        newsListAdapter = NewsVerticalPreviewAdapter(::openNewsArticle)
        rvNewsFeed.layoutManager = LinearLayoutManager(requireContext())
        rvNewsFeed.adapter = newsListAdapter
        rvNewsFeed.isNestedScrollingEnabled = false
        rvNewsFeed.itemAnimator = null

        btnRecentSeeAll.setOnClickListener { DialerEntryLauncher.openDialer(requireContext()) }
        btnFavoritesMore.setOnClickListener { DialerEntryLauncher.openDialer(requireContext()) }
        btnNewsSeeAll.setOnClickListener {
            startActivity(NewsActivity.createIntent(requireContext()))
        }

        btnRecentPermission.setOnClickListener {
            if (viewModel.uiState.value.callLogOpenSettings) {
                openAppSettings()
            } else {
                callLogPermissionLauncher.launch(CALL_LOG_PERMISSIONS)
            }
        }
        btnFavoritesPermission.setOnClickListener {
            if (viewModel.uiState.value.contactsOpenSettings) {
                openAppSettings()
            } else {
                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            }
        }

        layoutQuickPhone.setOnClickListener {
            DialerEntryLauncher.openDialer(requireContext())
        }
        layoutQuickContact.setOnClickListener {
            openOurContacts()
        }
        layoutQuickAddContact.setOnClickListener {
            openAddContact()
        }
        btnAppChrome.setOnClickListener {
            launchAppOrFallback(
                packages = CHROME_PACKAGES,
                fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_HOME_URL))
            )
        }
        btnAppSettings.setOnClickListener {
            launchSystemIntent(Intent(Settings.ACTION_SETTINGS))
        }
        btnAppPlayStore.setOnClickListener {
            launchAppOrFallback(packages = PLAY_STORE_PACKAGES)
        }
        btnAppCamera.setOnClickListener {
            launchSystemIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        }
        btnAppYoutube.setOnClickListener {
            launchAppOrFallback(packages = YOUTUBE_PACKAGES)
        }
        btnAppGmail.setOnClickListener {
            launchAppOrFallback(
                packages = GMAIL_PACKAGES,
                fallbackIntent = Intent.makeMainSelectorActivity(
                    Intent.ACTION_MAIN,
                    Intent.CATEGORY_APP_EMAIL
                )
            )
        }
        btnAppGallery.setOnClickListener {
            launchAppOrFallback(
                packages = GALLERY_PACKAGES,
                fallbackIntent = Intent.makeMainSelectorActivity(
                    Intent.ACTION_MAIN,
                    Intent.CATEGORY_APP_GALLERY
                )
            )
        }
        btnAppDrive.setOnClickListener {
            launchAppOrFallback(packages = DRIVE_PACKAGES)
        }
        observeViewModel()
        syncDataWithPermissions()
    }

    override fun onResume() {
        super.onResume()
        syncDataWithPermissions()
        resetFavoritesScroll()
    }

    override fun onStart() {
        super.onStart()
        if (hasPermission(Manifest.permission.READ_CALL_LOG)) {
            requireContext().contentResolver.registerContentObserver(
                CallLog.Calls.CONTENT_URI,
                true,
                callLogObserver
            )
        }
    }

    override fun onStop() {
        requireContext().contentResolver.unregisterContentObserver(callLogObserver)
        super.onStop()
    }

    private fun syncDataWithPermissions() {
        if (hasPermission(Manifest.permission.READ_CALL_LOG)) {
            viewModel.loadRecentCalls()
            if (!writeCallLogPermissionRequested &&
                !hasPermission(Manifest.permission.WRITE_CALL_LOG)
            ) {
                writeCallLogPermissionRequested = true
                callLogPermissionLauncher.launch(arrayOf(Manifest.permission.WRITE_CALL_LOG))
            }
        } else {
            val openSettings = viewModel.uiState.value.callLogOpenSettings &&
                !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG)
            viewModel.onCallLogPermissionDenied(openSettings)
        }

        if (hasPermission(Manifest.permission.READ_CONTACTS)) {
            viewModel.loadFavorites()
        } else {
            val openSettings = viewModel.uiState.value.contactsOpenSettings &&
                !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)
            viewModel.onContactsPermissionDenied(openSettings)
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is DialerTabEvent.PlaceCall -> placeOutgoingCall(event.number)
                            DialerTabEvent.CallUnavailable ->
                                showToast(getString(R.string.contact_call_unavailable))
                        }
                    }
                }
                launch {
                    newsViewModel.uiState.collect { state ->
                        when (state) {
                            NewsPreviewUiState.Loading -> Unit
                            NewsPreviewUiState.Hidden -> {
                                binding.layoutNewsSection.isVisible = false
                            }
                            is NewsPreviewUiState.Content -> {
                                binding.layoutNewsSection.isVisible = state.articles.isNotEmpty()
                                newsListAdapter.submitList(state.articles)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openNewsArticle(item: NewsArticleUiModel) {
        val context = context ?: return
        val validated = newsViewModel.validateArticleForOpen(item) ?: return
        val mapped = NewsArticleMapper.toUiModel(context, validated)
        startActivity(NewsArticleActivity.createIntent(context, mapped))
    }

    private fun renderState(state: DialerTabUiState) {
        with(binding) {
            layoutRecentPermission.isVisible = !state.hasCallLogPermission
            btnRecentPermission.setText(
                if (state.callLogOpenSettings) {
                    R.string.contact_call_log_permission_settings
                } else {
                    R.string.contact_call_log_permission_allow
                }
            )
            val hasRecentCalls = state.hasCallLogPermission && state.recentCalls.isNotEmpty()
            rvRecentCalls.isVisible = hasRecentCalls
            tvRecentEmpty.isVisible = state.hasCallLogPermission && state.recentCalls.isEmpty()
            recentAdapter.submitList(state.recentCalls)

            layoutFavoritesPermission.isVisible = !state.hasContactsPermission
            btnFavoritesPermission.setText(
                if (state.contactsOpenSettings) {
                    R.string.contact_call_log_permission_settings
                } else {
                    R.string.contact_call_log_permission_allow
                }
            )
            rvFavorites.isVisible = state.hasContactsPermission
            favoriteAdapter.submitList(state.favoriteItems) {
                resetFavoritesScroll()
            }
        }
    }

    private fun resetFavoritesScroll() {
        val recyclerView = binding.rvFavorites
        recyclerView.post {
            (recyclerView.layoutManager as? LinearLayoutManager)
                ?.scrollToPositionWithOffset(0, 0)
        }
    }

    private fun placeOutgoingCall(number: String) {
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
        placeOutgoingCallAfterPermission(number)
    }

    private fun placeOutgoingCallAfterPermission(number: String) {
        OutgoingCallLauncher.place(
            fragment = this,
            viewModel = outgoingCallViewModel,
            number = number
        ) {
            showToast(getString(R.string.contact_call_unavailable))
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", requireContext().packageName, null)
        )
        launchSystemIntent(intent)
    }

    private fun openOurContacts() {
        if (hasPermission(Manifest.permission.READ_CONTACTS)) {
            DialerEntryLauncher.openContacts(requireContext())
            return
        }
        pendingOpenContacts = true
        if (viewModel.uiState.value.contactsOpenSettings) {
            pendingOpenContacts = false
            openAppSettings()
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun openAddContact() {
        launchSystemIntent(
            Intent(ContactsContract.Intents.Insert.ACTION).apply {
                type = ContactsContract.RawContacts.CONTENT_TYPE
            }
        )
    }

    private fun bindDynamicAppIcons() = with(binding) {
        loadAppIcon(
            target = ivAppChrome,
            packages = CHROME_PACKAGES,
            fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_HOME_URL))
        )
        loadIntentIcon(ivAppSettings, Intent(Settings.ACTION_SETTINGS))
        loadAppIcon(ivAppPlayStore, PLAY_STORE_PACKAGES)
        loadIntentIcon(ivAppCamera, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        loadAppIcon(ivAppYoutube, YOUTUBE_PACKAGES)
        loadAppIcon(
            target = ivAppGmail,
            packages = GMAIL_PACKAGES,
            fallbackIntent = Intent.makeMainSelectorActivity(
                Intent.ACTION_MAIN,
                Intent.CATEGORY_APP_EMAIL
            )
        )
        loadAppIcon(
            target = ivAppGallery,
            packages = GALLERY_PACKAGES,
            fallbackIntent = Intent.makeMainSelectorActivity(
                Intent.ACTION_MAIN,
                Intent.CATEGORY_APP_GALLERY
            )
        )
        loadAppIcon(ivAppDrive, DRIVE_PACKAGES)
    }

    private fun loadAppIcon(
        target: ImageView,
        packages: List<String>,
        fallbackIntent: Intent? = null
    ) {
        val pm = requireContext().packageManager
        val pkgIcon = packages.firstNotNullOfOrNull { pkg ->
            try {
                if (pm.getLaunchIntentForPackage(pkg) != null) {
                    pm.getApplicationIcon(pkg)
                } else {
                    null
                }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
        val icon = pkgIcon ?: fallbackIntent?.let { resolveIntentIcon(pm, it) }
        if (icon != null) {
            target.setImageDrawable(icon)
        }
    }

    private fun loadIntentIcon(target: ImageView, intent: Intent) {
        val icon = resolveIntentIcon(requireContext().packageManager, intent)
        if (icon != null) {
            target.setImageDrawable(icon)
        }
    }

    private fun resolveIntentIcon(pm: PackageManager, intent: Intent): Drawable? {
        return try {
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.loadIcon(pm)
        } catch (_: Exception) {
            null
        }
    }

    private fun launchAppOrFallback(
        packages: List<String>,
        fallbackIntent: Intent? = null
    ) {
        val context = requireContext()
        val pm = context.packageManager
        val matchedPackage = packages.firstOrNull { pm.getLaunchIntentForPackage(it) != null }
        if (matchedPackage != null) {
            AppManager.launchApp(context, matchedPackage)
            return
        }
        if (fallbackIntent != null && launchSystemIntent(fallbackIntent)) {
            return
        }
        showToast(getString(R.string.dialer_app_not_installed))
    }

    private fun launchSystemIntent(intent: Intent): Boolean {
        val context = requireContext()
        if (intent.resolveActivity(context.packageManager) == null) {
            showToast(getString(R.string.dialer_app_not_installed))
            return false
        }
        AppManager.launchIntent(context, intent)
        return true
    }

    private companion object {
        val CALL_LOG_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG
        )
        const val GOOGLE_HOME_URL = "https://www.google.com"
        val CHROME_PACKAGES = listOf("com.android.chrome", "com.chrome.beta")
        val PLAY_STORE_PACKAGES = listOf("com.android.vending")
        val YOUTUBE_PACKAGES = listOf("com.google.android.youtube", "com.google.android.apps.youtube.mango")
        val GMAIL_PACKAGES = listOf("com.google.android.gm", "com.google.android.gm.lite")
        val GALLERY_PACKAGES = listOf(
            "com.google.android.apps.photos",
            "com.google.android.apps.photosgo",
            "com.sec.android.gallery3d",
            "com.android.gallery3d"
        )
        val DRIVE_PACKAGES = listOf("com.google.android.apps.docs")
    }
}
