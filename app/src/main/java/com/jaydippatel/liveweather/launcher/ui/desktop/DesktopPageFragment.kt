package com.jaydippatel.liveweather.launcher.ui.desktop

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.Receivers.LockDeviceAdminReceiver
import com.jaydippatel.liveweather.Receivers.PackageChangeReceiver
import com.jaydippatel.liveweather.alarmclockModule.presentation.shell.AlarmClockActivity
import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.CalculatorActivity
import com.jaydippatel.liveweather.calendarModule.presentation.CalendarActivity
import com.jaydippatel.liveweather.databinding.FragmentHomeScreenBinding
import com.jaydippatel.liveweather.databinding.PopupHomeLongPressBinding
import com.jaydippatel.liveweather.flashlightModule.FlashLightActivity
import com.jaydippatel.liveweather.launcher.config.launcherConfig
import com.jaydippatel.liveweather.launcher.dialogs.AppFolderDialog
import com.jaydippatel.liveweather.launcher.dialogs.GameAppsDialog
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.model.HomeScreenGridItem
import com.jaydippatel.liveweather.launcher.settings.LauncherOptionsActivity
import com.jaydippatel.liveweather.launcher.setup.SetupFlowIntents
import com.jaydippatel.liveweather.launcher.store.HomeGridStore
import com.jaydippatel.liveweather.launcher.ui.LauncherShellHost
import com.jaydippatel.liveweather.launcher.ui.WebBrowseActivity
import com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu
import com.jaydippatel.liveweather.launcher.util.AppManager
import com.jaydippatel.liveweather.launcher.util.DOCK_COLUMNS
import com.jaydippatel.liveweather.launcher.util.DeviceIconShape
import com.jaydippatel.liveweather.launcher.util.FolderPopupMenu
import com.jaydippatel.liveweather.launcher.util.GamesFolder
import com.jaydippatel.liveweather.launcher.util.ITEM_TYPE_FOLDER
import com.jaydippatel.liveweather.launcher.util.ITEM_TYPE_ICON
import com.jaydippatel.liveweather.launcher.util.PKG_MESSAGES_SELF
import com.jaydippatel.liveweather.launcher.util.PKG_PHONE_ACTION
import com.jaydippatel.liveweather.contactModule.presentation.navigation.DialerEntryLauncher
import com.jaydippatel.liveweather.smsModule.presentation.navigation.SmsEntryLauncher
import com.jaydippatel.liveweather.launcher.util.WallpaperPicker
import com.jaydippatel.liveweather.launcher.views.GridItem
import com.jaydippatel.liveweather.launcher.views.HomeTool
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Launcher home screen (Page 0 of the ViewPager2).
 *
 * Manages the desktop clock widget, [HomeScreenGrid] icon/folder layout and drag-and-drop,
 * swipe-up to open [AppDrawerFragment], long-press desktop menu, and [PackageChangeReceiver].
 */
class DesktopPageFragment : Fragment() {

    private var _binding: FragmentHomeScreenBinding? = null
    private val binding get() = _binding!!

    private val executor = Executors.newSingleThreadExecutor()
    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockTick = object : Runnable {
        override fun run() {
            updateHomeClock()
            val format = context?.launcherConfig?.clockTimeFormat.orEmpty()
            val delayMs = if (format.contains("ss", ignoreCase = true) || format.contains("Seconds", ignoreCase = true)) {
                1000L
            } else {
                60_000L - (System.currentTimeMillis() % 60_000L)
            }
            clockHandler.postDelayed(this, delayMs.coerceAtLeast(250L))
        }
    }

    private val clockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateHomeClock()
        }
    }
    private var clockReceiverRegistered = false

    private val packageChangeListener: (Context, String, String) -> Unit = { _, _, _ ->
        view?.post { if (isAdded) applyHomeSettings() }
    }

    private val topSectionLayoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        syncWorkspaceTopReserve()
    }

    private var homeLongPressPopup: PopupWindow? = null
    private var latestInboxUnread: Int = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeScreenBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupSystemBarInsets()
        setupStickyWeatherTab()
        setupRootAndGridCallbacks()
        binding.topSection.addOnLayoutChangeListener(topSectionLayoutListener)
        binding.stickyWeatherTab.addOnLayoutChangeListener(topSectionLayoutListener)
        binding.homeScreenGrid.addOnLayoutChangeListener(topSectionLayoutListener)
        syncWorkspaceTopReserve()
        applyHomeSettings()
        startHomeClock()
        observeHomeMessageCount()
        renderHomeMessagesSubtitle()
    }

    private fun setupSystemBarInsets() {
        val clockLayout = binding.clockLayout
        val initialClockTop = clockLayout.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            clockLayout.setPadding(
                clockLayout.paddingLeft,
                initialClockTop + bars.top,
                clockLayout.paddingRight,
                clockLayout.paddingBottom
            )
            binding.homeScreenGrid.setPadding(bars.left, 0, bars.right, 0)
            binding.homeScreenGrid.requestLayout()
            syncWorkspaceTopReserve()
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun setupStickyWeatherTab() {
        val ctx = context ?: return
        runCatching {
            val icon = ctx.getDrawable(R.drawable.app_icon_round)
            binding.ivStickyWeatherIcon.setImageDrawable(icon)
            DeviceIconShape.clip(binding.ivStickyWeatherIcon)
        }
        binding.stickyWeatherTab.setOnClickListener {
            val currentCtx = context ?: return@setOnClickListener
            runCatching {
                startActivity(SetupFlowIntents.splashIntent(currentCtx))
            }
        }

        binding.btnQuickFlashlight.setOnClickListener {
            binding.homeScreenGrid.onToolClick?.invoke(HomeTool.Torch)
        }
        binding.btnQuickCalculator.setOnClickListener {
            binding.homeScreenGrid.onToolClick?.invoke(HomeTool.Calculator)
        }
        binding.btnQuickClock.setOnClickListener {
            binding.homeScreenGrid.onToolClick?.invoke(HomeTool.Clock)
        }
        binding.btnQuickCalendar.setOnClickListener {
            binding.homeScreenGrid.onToolClick?.invoke(HomeTool.Calendar)
        }
        binding.cardRecentCall.setOnClickListener {
            val currentCtx = context ?: return@setOnClickListener
            DialerEntryLauncher.openDialer(currentCtx)
        }
        binding.cardMessages.setOnClickListener {
            val currentCtx = context ?: return@setOnClickListener
            SmsEntryLauncher.openSms(currentCtx)
        }
    }

    private fun isPointInView(view: View, rawX: Float, rawY: Float): Boolean {
        if (!view.isVisible) return false
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        return rawX >= loc[0] && rawX < loc[0] + view.width &&
            rawY >= loc[1] && rawY < loc[1] + view.height
    }

    private fun setupRootAndGridCallbacks() {
        binding.homeRoot.onSwipeUp = {
            (activity as? LauncherShellHost)?.showAllApps()
        }
        binding.homeRoot.onDoubleTapEmpty = { lockScreenIfEnabled() }
        binding.homeRoot.isEmptyLongPressArea = { rawX, rawY ->
            !binding.homeScreenGrid.hasInteractiveViewAtScreen(rawX, rawY) &&
                !isPointInView(binding.stickyWeatherTab, rawX, rawY)
        }
        binding.homeRoot.onLongPressEmpty = { rawX, rawY ->
            showHomeLongPressPopup(rawX.toInt(), rawY.toInt())
        }

        val grid = binding.homeScreenGrid
        grid.onSearchClick = { startBrowseActivity(startVoice = false) }
        grid.onMicClick = { startBrowseActivity(startVoice = true) }
        grid.onSearchSettingsClick = { openLauncherSettings() }
        grid.onDrawerHintClick = { (activity as? LauncherShellHost)?.showAllApps() }

        grid.onItemClick = { app ->
            val ctx = context
            if (ctx != null) {
                when (app.packageName) {
                    ctx.packageName -> (activity as? LauncherShellHost)?.openMainOrSetup()
                    PKG_APP_DRAWER_ACTION -> (activity as? LauncherShellHost)?.showAllApps()
                    PKG_PHONE_ACTION -> DialerEntryLauncher.openDialer(ctx)
                    PKG_MESSAGES_SELF -> SmsEntryLauncher.openSms(ctx)
                    else -> AppManager.launchApp(ctx, app.packageName)
                }
            }
        }
        grid.onItemLongClick = { app, anchor, isDocked ->
            if (app.packageName != PKG_APP_DRAWER_ACTION) {
                AppIconPopupMenu.show(
                    anchor = anchor,
                    app = app,
                    isHomeScreen = true,
                    isDocked = isDocked,
                    onHomeStateChanged = { removeAppFromHomeScreen(app.packageName) }
                )
            }
        }
        grid.onFolderClick = { folderItem, subItems ->
            openFolder(folderItem, subItems)
        }
        grid.onFolderLongClick = { folderItem, anchor ->
            if (!GamesFolder.isFolder(folderItem)) {
                FolderPopupMenu.show(anchor) {
                    deleteFolder(folderItem)
                }
            }
        }
        grid.onItemDropped = { pkgName, col, row, isDocked ->
            handleItemDropped(pkgName, col, row, isDocked)
        }
        grid.onMergeAppsToFolder = { draggedPkg, targetApp, col, row, isDocked ->
            mergeAppsIntoFolder(draggedPkg, targetApp, col, row, isDocked)
        }
        grid.onAddAppToFolder = { draggedPkg, folderId ->
            addAppToFolder(draggedPkg, folderId)
        }

        grid.onToolClick = { tool ->
            when (tool) {
                HomeTool.Torch -> activity?.launchActivity<FlashLightActivity>()
                HomeTool.Clock -> activity?.launchActivity<AlarmClockActivity>()
                HomeTool.Calendar -> activity?.launchActivity<CalendarActivity>()
                HomeTool.Calculator -> activity?.launchActivity<CalculatorActivity>()
            }
        }
    }

    private fun syncWorkspaceTopReserve() {
        val b = _binding ?: return
        val gridTop = b.homeScreenGrid.top
        val gridLeft = b.homeScreenGrid.left
        b.homeScreenGrid.topReservedPx = if (b.topSection.isVisible && b.topSection.height > 0) {
            (b.topSection.bottom - gridTop).coerceAtLeast(0)
        } else {
            0
        }
        val stickyRect = if (b.stickyWeatherTab.isVisible &&
            b.stickyWeatherTab.width > 0 &&
            b.stickyWeatherTab.height > 0
        ) {
            Rect(
                b.stickyWeatherTab.left - gridLeft,
                b.stickyWeatherTab.top - gridTop,
                b.stickyWeatherTab.right - gridLeft,
                b.stickyWeatherTab.bottom - gridTop
            )
        } else {
            null
        }
        b.homeScreenGrid.setBlockedRect(stickyRect)
    }

    override fun onStart() {
        super.onStart()
        PackageChangeReceiver.addListener(packageChangeListener)
        startHomeClock()
    }

    override fun onStop() {
        PackageChangeReceiver.removeListener(packageChangeListener)
        stopHomeClock()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (_binding == null || !isAdded) return
        (activity as? LauncherShellHost)?.applyWallpaperBarsIfCurrentPage()
        applyHomeSettings()
        updateHomeClock()
        renderHomeMessagesSubtitle()
    }

    private fun observeHomeMessageCount() {
        val appContext = context?.applicationContext ?: return
        val observeConversations = EntryPointAccessors.fromApplication(
            appContext,
            HomeMessagesEntryPoint::class.java
        ).observeConversationsUseCase()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                observeConversations().collect { conversations ->
                    latestInboxUnread = conversations.sumOf { conversation ->
                        conversation.unreadCount.coerceAtLeast(0)
                    }
                    renderHomeMessagesSubtitle()
                }
            }
        }
    }

    private fun renderHomeMessagesSubtitle() {
        val messageView = _binding?.tvMessage ?: return
        val ctx = context ?: return
        if (!canShowHomeMessageCount(ctx)) {
            messageView.setText(R.string.home_no_unread_messages)
            return
        }
        messageView.text = if (latestInboxUnread <= 0) {
            getString(R.string.home_no_unread_messages)
        } else {
            getString(R.string.home_unread_messages_count, latestInboxUnread)
        }
    }

    private fun canShowHomeMessageCount(ctx: Context): Boolean {
        val readGranted = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!readGranted) return false
        val roleHelper = EntryPointAccessors.fromApplication(
            ctx.applicationContext,
            HomeMessagesEntryPoint::class.java
        ).defaultSmsRoleHelper()
        return roleHelper.isDefaultSmsApp()
    }

    private fun startHomeClock() {
        val ctx = context ?: return
        if (!clockReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(
                ctx,
                clockReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            clockReceiverRegistered = true
        }
        clockHandler.removeCallbacks(clockTick)
        updateHomeClock()
        clockHandler.post(clockTick)
    }

    private fun stopHomeClock() {
        clockHandler.removeCallbacks(clockTick)
        if (clockReceiverRegistered) {
            runCatching { context?.unregisterReceiver(clockReceiver) }
            clockReceiverRegistered = false
        }
    }

    private fun updateHomeClock() {
        val b = _binding ?: return
        val ctx = context ?: return
        val cfg = ctx.launcherConfig
        b.clockLayout.isVisible = cfg.showTimeDateAtHome
        if (!cfg.showTimeDateAtHome) return

        val now = Date()
        val locale = Locale.getDefault()
        val timeFmt = cfg.clockTimeFormat
        val is24Hour = timeFmt.contains("24")
        val showSeconds = timeFmt.contains("ss", ignoreCase = true) || timeFmt.contains("Seconds", ignoreCase = true)

        val dateFormat = runCatching { SimpleDateFormat(cfg.clockDateFormat, locale) }
            .getOrElse { SimpleDateFormat("EEE, d MMMM", locale) }
        val timePattern = when {
            is24Hour && showSeconds -> "HH:mm:ss"
            is24Hour -> "HH:mm"
            showSeconds -> "h:mm:ss"
            else -> "h:mm"
        }
        val timeFormat = SimpleDateFormat(timePattern, locale)

        b.clockDateMain.text = dateFormat.format(now)
        b.clockDateMain.setTextColor(cfg.clockDateColor)
        b.clockTimeMain.text = timeFormat.format(now)
        b.clockTimeMain.setTextColor(cfg.clockTimeColor)
        b.clockAmPm.setTextColor(cfg.clockTimeColor)
        if (is24Hour) {
            b.clockAmPm.isVisible = false
        } else {
            b.clockAmPm.isVisible = true
            b.clockAmPm.text = SimpleDateFormat("a", locale).format(now)
        }
    }

    private fun applyHomeSettings() {
        val appContext = context?.applicationContext ?: return
        val cfg = appContext.launcherConfig
        binding.homeScreenGrid.apply {
            cols = cfg.homeColumnCount
            rows = cfg.homeRowCount
            showLabels = cfg.showHomeAppLabels
            iconSizeDp = cfg.homeIconSize
            textSizeSp = cfg.homeTextSize.toFloat()
        }
        binding.clockLayout.isVisible = cfg.showTimeDateAtHome

        executor.execute {
            val store = HomeGridStore(appContext)
            val savedItems = store.getAllItems()
            val installedApps = AppManager.getInstalledApps(appContext, false)
            if (savedItems.isEmpty() && installedApps.isNotEmpty()) {
                seedDefaultDock(appContext, store, installedApps)
                seedDefaultWorkspaceApps(appContext, store, installedApps, cfg.homeColumnCount)
            } else {
                migrateDockDialerAndMessagesOnce(appContext, store, installedApps)
                migrateDockCenterAppDrawerOnce(appContext, store)
                removeGamesFolderIfPresent(store)
                if (installedApps.isNotEmpty() && shouldSeedWorkspaceDefaultsOnce(appContext, store.getAllItems())) {
                    seedDefaultWorkspaceApps(appContext, store, installedApps, cfg.homeColumnCount)
                }
            }
            val finalItems = store.getAllItems()
            view?.post {
                if (_binding == null || !isAdded) return@post
                bindGridSnapshot(finalItems, installedApps)
            }
        }
    }

    private fun seedDefaultDock(
        appContext: Context,
        store: HomeGridStore,
        installedApps: List<AppItem>
    ) {
        val dialer = customDialerDockItem(appContext)
        val messages = customMessagesDockItem(appContext)
        val selfApp = resolveSelfAppItem(appContext, installedApps)
        val excludedPkgs = setOfNotNull(
            selfApp?.packageName,
            resolveSystemDialerPackage(appContext),
            resolveSystemMessagesPackage(appContext)
        )
        val others = installedApps.filter { it.packageName !in excludedPkgs }
        val appDrawerItem = customAppDrawerDockItem(appContext)
        val dockApps = (listOfNotNull(dialer, messages, appDrawerItem) + others).take(DOCK_COLUMNS)

        dockApps.forEachIndexed { index, app ->
            store.insert(
                HomeScreenGridItem(
                    left = index,
                    top = 0,
                    right = index + 1,
                    bottom = 1,
                    page = 0,
                    packageName = app.packageName,
                    title = app.label,
                    type = ITEM_TYPE_ICON,
                    docked = true,
                    parentId = null
                )
            )
        }
        markDockDialerMessagesMigrated(appContext)
    }

    private fun migrateDockCenterAppDrawerOnce(appContext: Context, store: HomeGridStore) {
        val prefs = appContext.getSharedPreferences(DOCK_MIGRATION_PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DOCK_APP_DRAWER_CENTER_V1, false)) return
        store.updateItems { list ->
            if (list.any { it.docked && it.packageName == PKG_APP_DRAWER_ACTION }) {
                return@updateItems false
            }
            list.removeAll { it.docked && it.left == 2 && it.parentId == null }
            list.add(
                HomeScreenGridItem(
                    id = store.allocateId(),
                    left = 2,
                    top = 0,
                    right = 3,
                    bottom = 1,
                    page = 0,
                    packageName = PKG_APP_DRAWER_ACTION,
                    title = "Apps",
                    type = ITEM_TYPE_ICON,
                    docked = true,
                    parentId = null
                )
            )
            true
        }
        prefs.edit().putBoolean(KEY_DOCK_APP_DRAWER_CENTER_V1, true).apply()
    }

    private fun migrateDockDialerAndMessagesOnce(
        appContext: Context,
        store: HomeGridStore,
        installedApps: List<AppItem>
    ) {
        val prefs = appContext.getSharedPreferences(DOCK_MIGRATION_PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DOCK_DIALER_MESSAGES_V3, false)) return

        val dialer = customDialerDockItem(appContext)
        val messages = customMessagesDockItem(appContext)
        val dialerRealPkg = resolveSystemDialerPackage(appContext)
        val messagesRealPkg = resolveSystemMessagesPackage(appContext)

        store.updateItems { list ->
            val replacements = listOf(0 to dialer, 1 to messages)
            for ((slot, app) in replacements) {
                list.removeAll { it.docked && it.left == slot && it.parentId == null }
                list.removeAll {
                    it.docked && it.parentId == null && (
                        it.packageName == app.packageName ||
                            (slot == 0 && it.packageName == dialerRealPkg) ||
                            (slot == 1 && it.packageName == messagesRealPkg)
                        )
                }
                list.add(
                    HomeScreenGridItem(
                        id = store.allocateId(),
                        left = slot,
                        top = 0,
                        right = slot + 1,
                        bottom = 1,
                        page = 0,
                        packageName = app.packageName,
                        title = app.label,
                        type = ITEM_TYPE_ICON,
                        docked = true,
                        parentId = null
                    )
                )
            }
            true
        }
        markDockDialerMessagesMigrated(appContext)
    }

    private fun shouldSeedWorkspaceDefaultsOnce(
        appContext: Context,
        savedItems: List<HomeScreenGridItem>
    ): Boolean {
        val prefs = appContext.getSharedPreferences(DOCK_MIGRATION_PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_WORKSPACE_DEFAULTS_SEEDED_V1, false)) return false
        val hasWorkspaceItems = savedItems.any { !it.docked && it.parentId == null }
        if (hasWorkspaceItems) {
            prefs.edit().putBoolean(KEY_WORKSPACE_DEFAULTS_SEEDED_V1, true).apply()
            return false
        }
        return true
    }

    private fun markWorkspaceDefaultsSeeded(appContext: Context) {
        appContext.getSharedPreferences(DOCK_MIGRATION_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WORKSPACE_DEFAULTS_SEEDED_V1, true)
            .apply()
    }

    private fun seedDefaultWorkspaceApps(
        appContext: Context,
        store: HomeGridStore,
        installedApps: List<AppItem>,
        cols: Int
    ) {
        val safeCols = cols.coerceAtLeast(1)
        val appByPkg = installedApps.associateBy { it.packageName }
        val dockPackages = store.getAllItems()
            .filter { it.docked }
            .map { it.packageName }
            .toSet() + setOfNotNull(resolveSystemDialerPackage(appContext))

        val socialPackages = SOCIAL_APP_CANDIDATES.mapNotNull { candidates ->
            candidates.firstOrNull { pkg -> pkg in appByPkg }
        }
        val googlePackages = GOOGLE_FOLDER_PACKAGES
            .filter { pkg -> pkg in appByPkg }
            .filter { pkg -> pkg !in dockPackages && pkg !in socialPackages }
            .distinct()

        var col = 0
        val row = 0

        if (googlePackages.isNotEmpty() && col < safeCols) {
            if (googlePackages.size == 1) {
                val pkg = googlePackages[0]
                store.insert(
                    HomeScreenGridItem(
                        left = col,
                        top = row,
                        right = col + 1,
                        bottom = row + 1,
                        page = 0,
                        packageName = pkg,
                        title = appByPkg[pkg]?.label ?: pkg,
                        type = ITEM_TYPE_ICON,
                        docked = false,
                        parentId = null
                    )
                )
            } else {
                val folderId = store.insert(
                    HomeScreenGridItem(
                        left = col,
                        top = row,
                        right = col + 1,
                        bottom = row + 1,
                        page = 0,
                        packageName = FOLDER_GOOGLE_PACKAGE,
                        title = "Google",
                        type = ITEM_TYPE_FOLDER,
                        docked = false,
                        parentId = null
                    )
                )
                googlePackages.forEach { pkg ->
                    store.insert(
                        HomeScreenGridItem(
                            packageName = pkg,
                            title = appByPkg[pkg]?.label ?: pkg,
                            type = ITEM_TYPE_ICON,
                            parentId = folderId
                        )
                    )
                }
            }
            col++
        }

        for (pkg in socialPackages) {
            if (col >= safeCols) break
            store.insert(
                HomeScreenGridItem(
                    left = col,
                    top = row,
                    right = col + 1,
                    bottom = row + 1,
                    page = 0,
                    packageName = pkg,
                    title = appByPkg[pkg]?.label ?: pkg,
                    type = ITEM_TYPE_ICON,
                    docked = false,
                    parentId = null
                )
            )
            col++
        }

        markWorkspaceDefaultsSeeded(appContext)
    }

    private fun removeGamesFolderIfPresent(store: HomeGridStore) {
        store.updateItems { list ->
            val gameFolderIds = list
                .filter { it.packageName == GamesFolder.PACKAGE_NAME }
                .mapNotNull { it.id }
                .toSet()
            if (gameFolderIds.isEmpty()) {
                false
            } else {
                list.removeAll { it.id in gameFolderIds || it.parentId in gameFolderIds }
                true
            }
        }
    }

    private fun markDockDialerMessagesMigrated(appContext: Context) {
        appContext.getSharedPreferences(DOCK_MIGRATION_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DOCK_DIALER_MESSAGES_V3, true)
            .apply()
    }

    private fun customAppDrawerDockItem(ctx: Context): AppItem = AppItem(
        label = "Apps",
        packageName = PKG_APP_DRAWER_ACTION,
        icon = DeviceIconShape.createAdaptiveIcon(
            ctx,
            R.drawable.ic_grid,
            Color.WHITE,
            insetFraction = 0.04f
        )
    )

    private fun customDialerDockItem(ctx: Context): AppItem = AppItem(
        label = getStringSafe(ctx, R.string.phone, "Phone"),
        packageName = PKG_PHONE_ACTION,
        icon = ContextCompat.getDrawable(ctx, R.drawable.ic_dial)
            ?: ColorDrawable(Color.TRANSPARENT)
    )

    private fun customMessagesDockItem(ctx: Context): AppItem = AppItem(
        label = getStringSafe(ctx, R.string.messages, "Messages"),
        packageName = PKG_MESSAGES_SELF,
        icon = ContextCompat.getDrawable(ctx, R.drawable.ic_message)
            ?: ColorDrawable(Color.TRANSPARENT)
    )

    private fun getStringSafe(ctx: Context, resId: Int, fallback: String): String =
        runCatching { ctx.getString(resId) }.getOrDefault(fallback)

    private fun resolveSystemDialerPackage(appContext: Context): String? {
        val telecomPkg = runCatching {
            appContext.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        }.getOrNull()
        val dialIntentPkg = runCatching {
            appContext.packageManager
                .resolveActivity(Intent(Intent.ACTION_DIAL), 0)
                ?.activityInfo
                ?.packageName
        }.getOrNull()
        val candidates = listOfNotNull(
            telecomPkg,
            dialIntentPkg,
            "com.samsung.android.dialer",
            "com.google.android.dialer",
            "com.android.dialer"
        ).distinct()
        return candidates.firstOrNull { pkg ->
            pkg.isNotBlank() && pkg != "android" && pkg != appContext.packageName &&
                runCatching { appContext.packageManager.getApplicationInfo(pkg, 0) }.isSuccess
        }
    }

    private fun resolveSystemMessagesPackage(appContext: Context): String? {
        val defaultSmsPkg = runCatching { Telephony.Sms.getDefaultSmsPackage(appContext) }.getOrNull()
        val categorySmsPkg = runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            appContext.packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName
        }.getOrNull()
        val candidates = listOfNotNull(
            defaultSmsPkg,
            categorySmsPkg,
            "com.samsung.android.messaging",
            "com.google.android.apps.messaging",
            "com.android.mms"
        ).distinct()
        return candidates.firstOrNull { pkg ->
            pkg.isNotBlank() && pkg != "android" && pkg != appContext.packageName &&
                runCatching { appContext.packageManager.getApplicationInfo(pkg, 0) }.isSuccess
        }
    }

    private fun resolveSelfAppItem(
        appContext: Context,
        installedApps: List<AppItem>
    ): AppItem? {
        val selfPkg = appContext.packageName
        installedApps.find { it.packageName == selfPkg }?.let { return it }
        return runCatching {
            val pm = appContext.packageManager
            val info = pm.getApplicationInfo(selfPkg, 0)
            AppItem(
                label = pm.getApplicationLabel(info).toString(),
                packageName = selfPkg,
                icon = pm.getApplicationIcon(info)
            )
        }.getOrNull()
    }

    private fun bindGridSnapshot(
        items: List<HomeScreenGridItem>,
        installedApps: List<AppItem>
    ) {
        val b = _binding ?: return
        val appByPkg = installedApps.associateBy { it.packageName }
        val childrenByFolderId = items.filter { it.parentId != null }.groupBy { it.parentId!! }
        val gridItems = mutableListOf<GridItem>()

        for (dbItem in items) {
            if (dbItem.parentId != null) continue
            if (dbItem.type == ITEM_TYPE_FOLDER) {
                val subItems = if (GamesFolder.isFolder(dbItem)) {
                    context?.let { GamesFolder.appItems(it) }.orEmpty()
                } else {
                    childrenByFolderId[dbItem.id].orEmpty()
                        .mapNotNull { child -> appByPkg[child.packageName] }
                }
                gridItems.add(
                    GridItem.Folder(
                        folderDbItem = dbItem,
                        subItems = subItems,
                        col = dbItem.left.coerceAtLeast(0),
                        row = dbItem.top.coerceAtLeast(0),
                        isDocked = dbItem.docked
                    )
                )
            } else {
                val ctx = context
                val app = when (dbItem.packageName) {
                    PKG_PHONE_ACTION -> ctx?.let { customDialerDockItem(it) }
                    PKG_MESSAGES_SELF -> ctx?.let { customMessagesDockItem(it) }
                    PKG_APP_DRAWER_ACTION -> ctx?.let { customAppDrawerDockItem(it) }
                    else -> appByPkg[dbItem.packageName]
                } ?: continue
                gridItems.add(
                    GridItem.SingleApp(
                        app = app,
                        col = dbItem.left.coerceAtLeast(0),
                        row = dbItem.top.coerceAtLeast(0),
                        isDocked = dbItem.docked
                    )
                )
            }
        }
        b.homeScreenGrid.setGridItems(gridItems)
    }

    private fun openFolder(folderItem: HomeScreenGridItem, subItems: List<AppItem>) {
        val act = activity ?: return
        if (GamesFolder.isFolder(folderItem)) {
            GameAppsDialog(act, subItems).show()
            return
        }
        AppFolderDialog(
            activity = act,
            folder = folderItem,
            apps = subItems,
            onItemClick = { app -> AppManager.launchApp(act, app.packageName) },
            onRemoveAppFromFolder = { app ->
                val folderId = folderItem.id ?: return@AppFolderDialog
                removeAppFromFolder(app.packageName, folderId)
            },
            onFolderTitleChanged = { newTitle ->
                val folderId = folderItem.id ?: return@AppFolderDialog
                updateFolderTitle(folderId, newTitle)
            }
        ).show()
    }

    private fun updateFolderTitle(folderId: Long, newTitle: String) {
        val appContext = context?.applicationContext ?: return
        val cleanTitle = newTitle.trim().ifBlank { "Folder" }
        binding.homeScreenGrid.updateFolderTitle(folderId, cleanTitle)
        executor.execute {
            HomeGridStore(appContext).updateItems { list ->
                val folder = list.find { it.id == folderId && it.type == ITEM_TYPE_FOLDER }
                if (folder != null) {
                    folder.title = cleanTitle
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun removeAppFromHomeScreen(packageName: String) {
        val appContext = context?.applicationContext ?: return
        executor.execute {
            HomeGridStore(appContext).updateItems { list ->
                list.removeAll { it.packageName == packageName && it.parentId == null }
            }
            view?.post { if (isAdded) applyHomeSettings() }
        }
    }

    private fun deleteFolder(folderItem: HomeScreenGridItem) {
        val folderId = folderItem.id ?: return
        val appContext = context?.applicationContext ?: return
        executor.execute {
            HomeGridStore(appContext).updateItems { list ->
                val removedChildren = list.removeAll { it.parentId == folderId }
                val removedFolder = list.removeAll { it.id == folderId }
                removedChildren || removedFolder
            }
            view?.post { if (isAdded) applyHomeSettings() }
        }
    }

    private fun removeAppFromFolder(packageName: String, folderId: Long) {
        val appContext = context?.applicationContext ?: return
        executor.execute {
            HomeGridStore(appContext).updateItems { list ->
                list.removeAll { it.packageName == packageName && it.parentId == folderId }
                cleanupFolderIfNeeded(list, folderId)
                true
            }
            view?.post { if (isAdded) applyHomeSettings() }
        }
    }

    private fun cleanupFolderIfNeeded(list: MutableList<HomeScreenGridItem>, folderId: Long) {
        val remainingChildren = list.filter { it.parentId == folderId }
        when (remainingChildren.size) {
            0 -> {
                list.removeAll { it.id == folderId }
            }
            1 -> {
                val singleChild = remainingChildren.first()
                val folderItem = list.find { it.id == folderId && it.type == ITEM_TYPE_FOLDER }
                if (folderItem != null) {
                    singleChild.parentId = null
                    singleChild.left = folderItem.left
                    singleChild.top = folderItem.top
                    singleChild.right = folderItem.right
                    singleChild.bottom = folderItem.bottom
                    singleChild.docked = folderItem.docked
                    list.removeAll { it.id == folderId }
                }
            }
        }
    }

    private fun handleItemDropped(pkgName: String, col: Int, row: Int, isDocked: Boolean) {
        val appContext = context?.applicationContext ?: return
        val payload = binding.homeScreenGrid.consumeDropPayload()
        val sourceFolderId = payload?.sourceFolderId
        executor.execute {
            val store = HomeGridStore(appContext)
            store.updateItems { list ->
                if (sourceFolderId != null) {
                    list.removeAll { it.packageName == pkgName && it.parentId == sourceFolderId }
                }
                val existing = list.find {
                    it.packageName == pkgName && it.parentId == null
                }
                if (existing != null) {
                    existing.left = col
                    existing.top = row
                    existing.right = col + 1
                    existing.bottom = row + 1
                    existing.docked = isDocked
                } else {
                    val label = AppManager.peekInstalledApps()
                        ?.find { it.packageName == pkgName }?.label ?: pkgName
                    list.add(
                        HomeScreenGridItem(
                            id = store.allocateId(),
                            left = col,
                            top = row,
                            right = col + 1,
                            bottom = row + 1,
                            page = 0,
                            packageName = pkgName,
                            title = label,
                            type = ITEM_TYPE_ICON,
                            docked = isDocked,
                            parentId = null
                        )
                    )
                }
                if (sourceFolderId != null) {
                    cleanupFolderIfNeeded(list, sourceFolderId)
                }
                true
            }
            view?.post { if (isAdded) applyHomeSettings() }
        }
    }

    private fun mergeAppsIntoFolder(
        draggedPkg: String,
        targetApp: AppItem,
        col: Int,
        row: Int,
        isDocked: Boolean
    ) {
        val appContext = context?.applicationContext ?: return
        executor.execute {
            val store = HomeGridStore(appContext)
            store.updateItems { list ->
                list.removeAll { it.packageName == draggedPkg && it.parentId == null }
                list.removeAll { it.packageName == targetApp.packageName && it.parentId == null }
                val folderId = store.allocateId()
                list.add(
                    HomeScreenGridItem(
                        id = folderId,
                        left = col,
                        top = row,
                        right = col + 1,
                        bottom = row + 1,
                        page = 0,
                        packageName = "folder_$folderId",
                        title = "Folder",
                        type = ITEM_TYPE_FOLDER,
                        docked = isDocked,
                        parentId = null
                    )
                )
                list.add(
                    HomeScreenGridItem(
                        id = store.allocateId(),
                        packageName = targetApp.packageName,
                        title = targetApp.label,
                        type = ITEM_TYPE_ICON,
                        parentId = folderId
                    )
                )
                list.add(
                    HomeScreenGridItem(
                        id = store.allocateId(),
                        packageName = draggedPkg,
                        title = draggedPkg,
                        type = ITEM_TYPE_ICON,
                        parentId = folderId
                    )
                )
                true
            }
            view?.post { if (isAdded) applyHomeSettings() }
        }
    }

    private fun addAppToFolder(draggedPkg: String, folderId: Long) {
        val appContext = context?.applicationContext ?: return
        val payload = binding.homeScreenGrid.consumeDropPayload()
        val sourceFolderId = payload?.sourceFolderId
        executor.execute {
            val store = HomeGridStore(appContext)
            store.updateItems { list ->
                if (sourceFolderId != null) {
                    list.removeAll { it.packageName == draggedPkg && it.parentId == sourceFolderId }
                } else {
                    list.removeAll { it.packageName == draggedPkg && it.parentId == null }
                }
                val alreadyInFolder = list.any {
                    it.packageName == draggedPkg && it.parentId == folderId
                }
                if (!alreadyInFolder) {
                    list.add(
                        HomeScreenGridItem(
                            id = store.allocateId(),
                            packageName = draggedPkg,
                            title = draggedPkg,
                            type = ITEM_TYPE_ICON,
                            parentId = folderId
                        )
                    )
                }
                if (sourceFolderId != null) {
                    cleanupFolderIfNeeded(list, sourceFolderId)
                }
                true
            }
            view?.post { if (isAdded) applyHomeSettings() }
        }
    }

    private fun showHomeLongPressPopup(rawX: Int, rawY: Int) {
        val ctx = context ?: return
        val b = _binding ?: return
        homeLongPressPopup?.dismiss()

        val popupBinding = PopupHomeLongPressBinding.inflate(LayoutInflater.from(ctx))
        val density = resources.displayMetrics.density
        val popup = PopupWindow(
            popupBinding.root,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            elevation = 16f
            isOutsideTouchable = true
            isFocusable = false
            isClippingEnabled = true
            animationStyle = android.R.style.Animation_Dialog
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setOnDismissListener { homeLongPressPopup = null }
        }

        popupBinding.rowWallpaper.setOnClickListener {
            popup.dismiss()
            val host = activity ?: ctx
            b.homeRoot.post { WallpaperPicker.openSystemWallpaperPicker(host) }
        }
        popupBinding.rowSettings.setOnClickListener {
            popup.dismiss()
            openLauncherSettings()
        }

        val screen = android.graphics.Rect()
        b.homeRoot.getWindowVisibleDisplayFrame(screen)
        val maxWidth = (240 * density).toInt()
        popupBinding.root.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupWidth = popupBinding.root.measuredWidth.coerceAtLeast((200 * density).toInt())
        val popupHeight = popupBinding.root.measuredHeight
        popup.width = popupWidth
        popup.height = popupHeight

        val margin = (12 * density).toInt()
        val minX = screen.left + margin
        val maxX = (screen.right - popupWidth - margin).coerceAtLeast(minX)
        val minY = screen.top + margin
        val maxY = (screen.bottom - popupHeight - margin).coerceAtLeast(minY)
        val x = (rawX - popupWidth / 2f).toInt().coerceIn(minX, maxX)
        val y = (rawY - popupHeight / 2f).toInt().coerceIn(minY, maxY)

        popup.showAtLocation(b.homeRoot, Gravity.NO_GRAVITY, x, y)
        homeLongPressPopup = popup
    }

    private fun lockScreenIfEnabled() {
        val ctx = context ?: return
        val dpm = ctx.getSystemService(DevicePolicyManager::class.java) ?: return
        val admin = ComponentName(ctx, LockDeviceAdminReceiver::class.java)
        if (dpm.isAdminActive(admin)) {
            runCatching { dpm.lockNow() }
        }
    }

    private fun startBrowseActivity(startVoice: Boolean) {
        val ctx = context ?: return
        runCatching {
            startActivity(
                Intent(ctx, WebBrowseActivity::class.java).apply {
                    putExtra(WebBrowseActivity.EXTRA_START_VOICE, startVoice)
                }
            )
        }
    }

    private fun startFlashLightActivity() {
        val ctx = context ?: return
        runCatching {
            ctx.launchActivity<FlashLightActivity>()
        }
    }

    private fun openLauncherSettings() {
        val ctx = context ?: return
        startActivity(Intent(ctx, LauncherOptionsActivity::class.java))
    }

    override fun onDestroyView() {
        homeLongPressPopup?.dismiss()
        homeLongPressPopup = null
        binding.topSection.removeOnLayoutChangeListener(topSectionLayoutListener)
        binding.stickyWeatherTab.removeOnLayoutChangeListener(topSectionLayoutListener)
        binding.homeScreenGrid.removeOnLayoutChangeListener(topSectionLayoutListener)
        stopHomeClock()
        super.onDestroyView()
        _binding = null
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val DOCK_MIGRATION_PREFS = "launcher_dock_migration"
        private const val KEY_DOCK_DIALER_MESSAGES_V3 = "dock_dialer_messages_v3"
        private const val KEY_DOCK_APP_DRAWER_CENTER_V1 = "dock_app_drawer_center_v1"
        private const val KEY_WORKSPACE_DEFAULTS_SEEDED_V1 = "workspace_defaults_seeded_v1"
        private const val PKG_APP_DRAWER_ACTION = "com.jaydippatel.liveweather.launcher.action.APP_DRAWER"
        private const val FOLDER_GOOGLE_PACKAGE = "folder_google"

        private val SOCIAL_APP_CANDIDATES = listOf(
            listOf("com.facebook.katana", "com.facebook.lite"),
            listOf("com.whatsapp", "com.whatsapp.w4b"),
            listOf("com.instagram.android"),
            listOf("com.twitter.android", "com.x.android"),
            listOf("com.pinterest"),
            listOf("com.google.android.youtube", "com.google.android.apps.youtube.mango")
        )

        private val GOOGLE_FOLDER_PACKAGES = listOf(
            "com.google.android.gm",
            "com.google.android.gm.lite",
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.maps",
            "com.google.android.calendar",
            "com.android.calendar",
            "com.android.chrome",
            "com.chrome.beta",
            "com.google.android.apps.docs",
            "com.google.android.apps.photos",
            "com.google.android.apps.photosgo",
            "com.google.android.apps.youtube.music",
            "com.google.android.apps.tachyon",
            "com.google.android.keep",
            "com.google.android.apps.translate",
            "com.google.android.apps.nbu.paisa.user",
            "com.google.android.videos"
        )
    }
}
