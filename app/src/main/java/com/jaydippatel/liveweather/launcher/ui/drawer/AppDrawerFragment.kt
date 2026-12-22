package com.jaydippatel.liveweather.launcher.ui.drawer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.PopupMenu
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.common.extension.popVisible
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.launcher.adapter.IconGridAdapter
import com.jaydippatel.liveweather.launcher.config.launcherConfig
import com.jaydippatel.liveweather.databinding.FragmentAllAppsBinding
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.model.PackageDragPayload
import com.jaydippatel.liveweather.Receivers.PackageChangeReceiver
import com.jaydippatel.liveweather.launcher.settings.LauncherOptionsActivity
import com.jaydippatel.liveweather.launcher.ui.LauncherShellHost
import com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu
import com.jaydippatel.liveweather.launcher.util.AppManager
import com.jaydippatel.liveweather.launcher.util.WebSearchHelper
import com.jaydippatel.liveweather.launcher.util.applySystemBarPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class AppDrawerFragment : Fragment() {

    private var _binding: FragmentAllAppsBinding? = null
    private val binding get() = _binding!!

    private var allApps: List<AppItem> = emptyList()
    private var adapter: IconGridAdapter? = null

    private var recentsAdapter: IconGridAdapter? = null

    private var touchDownY = -1f
    private var pendingShowKeyboard: Runnable? = null

    private val packageChangeListener: (Context, String, String) -> Unit = { _, _, _ ->
        view?.post {
            if (isAdded) loadApps(forceRefresh = true)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAllAppsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.root.applySystemBarPadding(applyBottom = false)
        applyDrawerSettings()
        binding.etSearchApps.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString().orEmpty()
                applyFilter(query)
            }
        })
        binding.btnClearSearch.setOnClickListener {
            if (!binding.etSearchApps.text.isNullOrEmpty()) {
                binding.etSearchApps.text?.clear()
            }
            hideSearchKeyboard()
        }
        binding.etSearchApps.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideSearchKeyboard()
                binding.etSearchApps.clearFocus()
                true
            } else {
                false
            }
        }
        binding.btnSearchSettings.setOnClickListener {
            openLauncherSettings()
        }
        binding.btnSearchOnWeb.setOnClickListener {
            val query = binding.etSearchApps.text?.toString()?.trim().orEmpty()
            if (query.isNotEmpty()) {
                hideSearchKeyboard()
                WebSearchHelper.openWebSearch(requireContext(), query)
            }
        }
        binding.btnSearchInStore.setOnClickListener {
            val query = binding.etSearchApps.text?.toString()?.trim().orEmpty()
            if (query.isNotEmpty()) {
                hideSearchKeyboard()
                openAppStoreSearch(query)
            }
        }
        setupSwipeDownToClose()
        setupSearchKeyboardBehavior()
        binding.fastScroller.attachTo(binding.rvAllApps)
        binding.fastScroller.onScrubLetterChanged = { letter ->
            adapter?.setHighlightedSectionKey(letter)
        }
        bindCachedApps()
        loadApps(forceRefresh = AppManager.peekInstalledApps() == null)
    }

    private fun isDrawerVisibleToUser(): Boolean {
        val shell = activity as? LauncherShellHost ?: return false
        return shell.isAllAppsOpen() && isAdded && view?.isShown == true
    }

    override fun onStart() {
        super.onStart()
        PackageChangeReceiver.addListener(packageChangeListener)
    }

    override fun onStop() {
        PackageChangeReceiver.removeListener(packageChangeListener)
        super.onStop()
    }

    private fun setupSwipeDownToClose() {
        var touchStartedAtTop = false
        val touchSlop = (ViewConfiguration.get(requireContext()).scaledTouchSlop * 2.5f).coerceAtLeast(80f)

        val flingDetector = GestureDetector(
            requireContext(),
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (_binding == null) return false
                    if (adapter?.isDraggingOrLongPressed == true) return false
                    if (e1 == null) return false
                    val dy = e2.y - e1.y
                    val dx = abs(e2.x - e1.x)
                    val isAtTop = !binding.rvAllApps.canScrollVertically(-1)
                    if (isAtTop && dy > 120 && dy > dx * 1.2f && velocityY > 300) {
                        (activity as? LauncherShellHost)?.hideAllApps()
                        return true
                    }
                    return false
                }
            }
        )

        binding.rvAllApps.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (_binding == null) return false
                if (adapter?.isDraggingOrLongPressed == true) {
                    if (!com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu.isShowing()) {
                        adapter?.clearLongPressState()
                    } else {
                        rv.requestDisallowInterceptTouchEvent(true)
                        rv.stopScroll()
                        return false
                    }
                }
                val isAtTop = !rv.canScrollVertically(-1)
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        touchDownY = e.y
                        touchStartedAtTop = isAtTop
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (touchStartedAtTop && isAtTop && touchDownY >= 0f) {
                            val distanceY = e.y - touchDownY
                            if (distanceY > touchSlop) {
                                touchDownY = -1f
                                touchStartedAtTop = false
                                (activity as? LauncherShellHost)?.hideAllApps()
                                return true
                            }
                        } else if (!isAtTop) {
                            touchStartedAtTop = false
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        touchDownY = -1f
                        touchStartedAtTop = false
                    }
                }
                flingDetector.onTouchEvent(e)
                return false
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (_binding == null || !isAdded) return
        binding.etSearchApps.setHint(R.string.search)
        applyDrawerSettings()
        loadApps(forceRefresh = AppManager.peekInstalledApps() == null)
        val host = activity as? LauncherShellHost
        if (host?.isAllAppsOpen() == true && view?.isShown == true) {
            scheduleAutoSearchKeyboardIfEnabled()
        } else {
            hideSearchKeyboard()
        }
    }

    fun onDrawerOpened() {
        if (_binding == null || !isAdded) return
        touchDownY = -1f
        adapter?.clearLongPressState()
        recentsAdapter?.clearLongPressState()
        (activity as? LauncherShellHost)?.applyAllAppsSystemBars()
        hideSearchKeyboard()
        binding.etSearchApps.clearFocus()
        if (binding.etSearchApps.text.isNotEmpty()) {
            binding.etSearchApps.setText("")
        }
        applyDrawerSettings()
        loadApps(forceRefresh = false)
        binding.rvAllApps.scrollToPosition(0)
        scheduleAutoSearchKeyboardIfEnabled()
    }

    fun onDrawerClosed() {
        if (_binding == null) return
        touchDownY = -1f
        adapter?.clearLongPressState()
        recentsAdapter?.clearLongPressState()
        hideSearchKeyboard()
        if (binding.etSearchApps.text.isNotEmpty()) {
            binding.etSearchApps.setText("")
        }
        binding.etSearchApps.clearFocus()
        binding.rvAllApps.scrollToPosition(0)
    }

    private fun applyDrawerSettings() {
        val ctx = context ?: return
        val b = _binding ?: return
        val cfg = ctx.launcherConfig
        val columns = cfg.drawerColumnCount.coerceIn(3, 7)
        val layoutManager = b.rvAllApps.layoutManager as? GridLayoutManager
        if (layoutManager == null) {
            b.rvAllApps.layoutManager = GridLayoutManager(ctx, columns)
        } else if (layoutManager.spanCount != columns) {
            layoutManager.spanCount = columns
        }
        b.searchBar.isVisible = cfg.showSearchBar
        if (!cfg.showSearchBar) {
            hideSearchKeyboard()
        }
        if (cfg.wasDrawerSettingsChanged) {
            cfg.wasDrawerSettingsChanged = false
            applyFilter(b.etSearchApps.text?.toString().orEmpty())
        }
    }

    private fun setupSearchKeyboardBehavior() {
        val search = binding.etSearchApps
        search.setOnClickListener { showSearchKeyboardForUser() }
        search.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                showSearchKeyboardForUser()
            }
            applyFilter(search.text?.toString().orEmpty())
        }
    }

    private fun scheduleAutoSearchKeyboardIfEnabled() {
        val ctx = context ?: return
        val cfg = ctx.launcherConfig
        if (!cfg.showSearchBar || !cfg.autoShowKeyboardInAppDrawer) return
        if (!isDrawerVisibleToUser()) return
        cancelPendingShowKeyboard()
        val show = Runnable {
            pendingShowKeyboard = null
            if (isDrawerVisibleToUser()) showSearchKeyboardForUser()
        }
        pendingShowKeyboard = show
        binding.root.postDelayed(show, 340L)
    }

    private fun showSearchKeyboardForUser() {
        val ctx = context ?: return
        val host = activity as? LauncherShellHost
        if (host?.isAllAppsOpen() != true || view?.isShown != true) return
        val b = _binding ?: return
        val search = b.etSearchApps
        cancelPendingShowKeyboard()
        search.requestFocus()
        search.post {
            if (_binding == null || !isAdded || host.isAllAppsOpen() != true) {
                search.clearFocus()
                return@post
            }
            val imm = ctx.getSystemService(InputMethodManager::class.java)
            imm?.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    fun hideSearchKeyboard() {
        cancelPendingShowKeyboard()
        val b = _binding
        b?.etSearchApps?.clearFocus()
        val ctx = context ?: return
        val imm = ctx.getSystemService(InputMethodManager::class.java) ?: return
        val tokens = listOfNotNull(
            b?.etSearchApps?.windowToken,
            b?.root?.windowToken,
            activity?.currentFocus?.windowToken,
            activity?.window?.decorView?.windowToken
        )
        for (token in tokens) {
            imm.hideSoftInputFromWindow(token, 0)
        }
    }

    private fun cancelPendingShowKeyboard() {
        val b = _binding ?: return
        pendingShowKeyboard?.let { runnable ->
            b.etSearchApps.removeCallbacks(runnable)
            b.root.removeCallbacks(runnable)
            pendingShowKeyboard = null
        }
    }

    private fun appsForDrawer(raw: List<AppItem>): List<AppItem> {
        val selfPkg = context?.applicationContext?.packageName ?: return raw
        return raw.filter { it.packageName != selfPkg }
    }

    private fun bindCachedApps() {
        val cached = AppManager.peekInstalledApps() ?: return
        if (_binding == null) return
        allApps = appsForDrawer(cached)
        applyFilter(binding.etSearchApps.text?.toString().orEmpty())
    }

    private fun loadApps(forceRefresh: Boolean) {
        val appContext = context?.applicationContext ?: return
        if (!forceRefresh) {
            bindCachedApps()
            if (allApps.isNotEmpty()) return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val apps = withContext(Dispatchers.Default) {
                AppManager.getInstalledApps(appContext, forceRefresh)
            }
            if (_binding == null || !isAdded) return@launch
            allApps = appsForDrawer(apps)
            applyFilter(binding.etSearchApps.text?.toString().orEmpty())
        }
    }

    private fun applyFilter(query: String) {
        val ctx = context ?: return
        val b = _binding ?: return
        val filtered = if (query.isBlank()) {
            allApps
        } else {
            val q = query.trim().lowercase()
            allApps.filter { it.label.lowercase().contains(q) }
        }
        val cfg = ctx.launcherConfig
        val iconPx = (cfg.drawerIconSize.coerceIn(32, 120) * resources.displayMetrics.density).toInt()
        val textSp = cfg.drawerTextSize.coerceIn(8, 28).toFloat()
        val current = adapter
        if (current == null) {
            adapter = IconGridAdapter(
                apps = filtered,
                lightTheme = false,
                iconSizePx = iconPx,
                textSizeSp = textSp,
                showLabels = cfg.showDrawerAppLabels,
                onItemClick = { app ->
                    handleAppClick(app)
                },
                onItemLongClick = { app, anchor ->
                    AppIconPopupMenu.show(
                        anchor = anchor,
                        app = app,
                        onDismiss = { adapter?.clearLongPressState() }
                    )
                }
            ).apply {
                startDragFromItem = true
                dragSourceType = PackageDragPayload.SOURCE_ALL_APPS
                onItemDragStartedWithView = { app, v ->
                    AppIconPopupMenu.dismissCurrent()
                    hideSearchKeyboard()
                    com.jaydippatel.liveweather.launcher.views.HomeScreenGrid.startPackageDrag(
                        v,
                        app.packageName,
                        PackageDragPayload.SOURCE_ALL_APPS
                    )
                    (activity as? LauncherShellHost)?.hideAllApps()
                }
            }
            b.rvAllApps.adapter = adapter
        } else {
            current.updateData(
                newApps = filtered,
                showLabels = cfg.showDrawerAppLabels,
                textSizeSp = textSp,
                iconSizePx = iconPx
            )
        }
        val trimmedQuery = query.trim()
        val isEmpty = filtered.isEmpty()
        val isSearchEmpty = trimmedQuery.isEmpty()
        val isSearchFocused = b.etSearchApps.hasFocus()

        b.btnClearSearch.popVisible(isSearchFocused || !isSearchEmpty)

        when {
            isSearchEmpty && !isSearchFocused -> {
                b.llRecents.isVisible = false
                b.layoutEmptyApps.isVisible = false
                b.rvAllApps.isVisible = !isEmpty
                val showFastScroller = cfg.showDrawerFastScroller && filtered.size > 12
                updateAllAppsEndPadding(showFastScroller)
                b.fastScroller.submitApps(filtered, visible = showFastScroller)
                if (isEmpty) {
                    b.tvNoApps.text = getString(R.string.no_apps_found)
                    b.btnSearchOnWeb.isVisible = false
                    b.btnSearchInStore.isVisible = false
                }
            }
            isSearchEmpty && isSearchFocused -> {
                val recentApps = getRecentApps()
                val showRecents = recentApps.isNotEmpty()
                b.llRecents.isVisible = showRecents
                if (showRecents) {
                    bindRecents(recentApps, iconPx, textSp, cfg.showDrawerAppLabels)
                }
                b.layoutEmptyApps.isVisible = false
                b.rvAllApps.isVisible = false
                b.fastScroller.submitApps(emptyList(), visible = false)
            }
            else -> {
                b.llRecents.isVisible = false
                b.layoutEmptyApps.isVisible = isEmpty
                b.rvAllApps.isVisible = !isEmpty
                updateAllAppsEndPadding(showFastScroller = false)
                b.fastScroller.submitApps(filtered, visible = false)
                if (isEmpty) {
                    b.tvNoApps.text = getString(R.string.no_apps_found)
                    b.btnSearchOnWeb.isVisible = true
                    b.tvSearchWebLabel.text = getString(R.string.search_the_web)
                    b.btnSearchInStore.isVisible = true
                    b.tvSearchStoreLabel.text = getString(R.string.search_in_store)
                }
            }
        }
    }

    private fun updateAllAppsEndPadding(showFastScroller: Boolean) {
        val b = _binding ?: return
        val endPad = resources.getDimensionPixelSize(
            if (showFastScroller) com.jaydippatel.liveweather.R.dimen._24sdp else com.jaydippatel.liveweather.R.dimen._12sdp
        )
        b.rvAllApps.setPaddingRelative(
            b.rvAllApps.paddingStart,
            b.rvAllApps.paddingTop,
            endPad,
            b.rvAllApps.paddingBottom
        )
    }

    private fun handleAppClick(app: AppItem) {
        val ctx = context ?: return
        hideSearchKeyboard()
        AppManager.launchApp(ctx, app.packageName)
        if (ctx.launcherConfig.closeAppDrawer) {
            (activity as? LauncherShellHost)?.hideAllApps()
        }
    }

    private fun showAppPopupMenu(anchor: View, app: AppItem) {
        val ctx = context ?: return
        val popup = PopupMenu(ctx, anchor)
        popup.menu.add(0, MENU_APP_INFO, 0, getString(R.string.app_info))
        popup.menu.add(0, MENU_UNINSTALL, 1, getString(R.string.uninstall))
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_APP_INFO -> {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${app.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { startActivity(intent) }
                    true
                }
                MENU_UNINSTALL -> {
                    val intent = Intent(Intent.ACTION_DELETE).apply {
                        data = Uri.parse("package:${app.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { startActivity(intent) }
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun openAppStoreSearch(query: String) {
        val ctx = context ?: return
        val encoded = Uri.encode(query)
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://search?q=$encoded&c=apps")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedMarket = runCatching {
            ctx.startActivity(marketIntent)
        }.isSuccess
        if (!launchedMarket) {
            val webStoreIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { ctx.startActivity(webStoreIntent) }
        }
    }

    private fun openLauncherSettings() {
        val ctx = context ?: return
        startActivity(Intent(ctx, LauncherOptionsActivity::class.java))
    }

    override fun onDestroyView() {
        cancelPendingShowKeyboard()
        super.onDestroyView()
        _binding = null
        adapter = null
        recentsAdapter = null
    }

    companion object {
        private const val DEFAULT_DRAWER_COLUMNS = 4
        private const val DEFAULT_ICON_SIZE_DP = 52
        private const val DEFAULT_TEXT_SIZE_SP = 12f
        private const val MENU_APP_INFO = 1
        private const val MENU_UNINSTALL = 2
    }

    private fun getRecentApps(): List<AppItem> {
        val ctx = context ?: return emptyList()
        val recentPackages = ctx.launcherConfig.recentPackages
        if (recentPackages.isEmpty() || allApps.isEmpty()) return emptyList()
        val byPackage = allApps.associateBy { it.packageName }
        return recentPackages.mapNotNull { byPackage[it] }
    }

    private fun bindRecents(
        recentApps: List<AppItem>,
        iconSizePx: Int,
        textSizeSp: Float,
        showLabels: Boolean
    ) {
        val b = _binding ?: return
        val ctx = context ?: return

        if (b.rvRecents.layoutManager !is LinearLayoutManager) {
            b.rvRecents.layoutManager = LinearLayoutManager(ctx, RecyclerView.HORIZONTAL, false)
        }

        val availableWidth = b.rvRecents.width - b.rvRecents.paddingStart - b.rvRecents.paddingEnd
        if (availableWidth <= 0) {
            b.rvRecents.post {
                if (_binding != null && isAdded) {
                    bindRecents(recentApps, iconSizePx, textSizeSp, showLabels)
                }
            }
            return
        }
        val cfg = ctx.launcherConfig
        val visibleColumns = cfg.drawerColumnCount.coerceIn(3, 7)
        val itemWidth = (availableWidth / visibleColumns).coerceAtLeast(1)

        val current = recentsAdapter
        if (current == null || (current.itemCount == 0 && recentApps.isNotEmpty())) {
            recentsAdapter = IconGridAdapter(
                apps = recentApps,
                lightTheme = false,
                iconSizePx = iconSizePx,
                textSizeSp = textSizeSp,
                iconRes = R.layout.item_app_icon_recents,
                showLabels = showLabels,
                itemWidthPx = itemWidth,
                onItemClick = { app -> handleAppClick(app) },
                onItemLongClick = { app, anchor ->
                    AppIconPopupMenu.show(
                        anchor = anchor,
                        app = app,
                        onDismiss = { recentsAdapter?.clearLongPressState() }
                    )
                }
            ).apply {
                startDragFromItem = true
                dragSourceType = PackageDragPayload.SOURCE_ALL_APPS
                onItemDragStartedWithView = { app, v ->
                    AppIconPopupMenu.dismissCurrent()
                    hideSearchKeyboard()
                    com.jaydippatel.liveweather.launcher.views.HomeScreenGrid.startPackageDrag(
                        v,
                        app.packageName,
                        PackageDragPayload.SOURCE_ALL_APPS
                    )
                    (activity as? LauncherShellHost)?.hideAllApps()
                }
            }
            b.rvRecents.adapter = recentsAdapter
        } else {
            current.updateData(
                newApps = recentApps,
                showLabels = showLabels,
                textSizeSp = textSizeSp,
                iconSizePx = iconSizePx,
                itemWidthPx = itemWidth
            )
        }
    }
}
