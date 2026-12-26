package com.jaydippatel.liveweather.launcher

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.viewpager2.widget.ViewPager2
import com.jaydippatel.common.extension.hideSystemNavigationBar
import com.jaydippatel.common.extension.showSystemNavigationBar
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.Receivers.PackageChangeReceiver
import com.jaydippatel.liveweather.databinding.ActivityLauncherBinding
import com.jaydippatel.liveweather.launcher.adapter.HomePagerAdapter
import com.jaydippatel.liveweather.launcher.adapter.LauncherPageTransformer
import com.jaydippatel.liveweather.launcher.hint.HomeGestureHintAction
import com.jaydippatel.liveweather.launcher.hint.HomeGestureHintStep
import com.jaydippatel.liveweather.launcher.hint.HomeGestureHintsController
import com.jaydippatel.liveweather.launcher.hint.HomeGestureHintsOverlay
import com.jaydippatel.liveweather.launcher.model.HomeScreenGridItem
import com.jaydippatel.liveweather.launcher.setup.LauncherHelper
import com.jaydippatel.liveweather.launcher.setup.SetupFlowIntents
import com.jaydippatel.liveweather.launcher.setup.SetupFlowLauncher
import com.jaydippatel.liveweather.launcher.setup.SetupPrefs
import com.jaydippatel.liveweather.launcher.store.HomeGridStore
import com.jaydippatel.liveweather.launcher.ui.LauncherShellHost
import com.jaydippatel.liveweather.launcher.ui.drawer.AppDrawerFragment
import com.jaydippatel.liveweather.launcher.ui.main.MainFragment
import com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu
import com.jaydippatel.liveweather.launcher.util.AppManager
import com.jaydippatel.liveweather.launcher.util.FolderPopupMenu
import com.jaydippatel.liveweather.launcher.util.HOME_ADD_ADDED
import com.jaydippatel.liveweather.launcher.util.HOME_ADD_ALREADY
import com.jaydippatel.liveweather.launcher.util.HOME_ADD_FULL
import com.jaydippatel.liveweather.launcher.util.ITEM_TYPE_ICON
import com.jaydippatel.liveweather.launcher.util.LauncherWallpaperHelper
import com.jaydippatel.liveweather.launcher.views.HomeScreenGrid
import com.jaydippatel.liveweather.recentAppsModule.presentation.RecentAppsNavController
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import kotlin.math.abs

/**
 * Main host activity for the two-page launcher ([HomePagerAdapter.PAGE_HOME] and
 * [HomePagerAdapter.PAGE_APP_LIBRARY]), overlaid [AppDrawerFragment], virtual
 * [MainFragment] (swipe-right from Page 0), and first-launch gesture hints.
 */
@AndroidEntryPoint
open class LauncherHostActivity :
    AppCompatActivity(),
    LauncherShellHost,
    HomeGestureHintsController.Host {

    protected lateinit var binding: ActivityLauncherBinding
        private set

    private lateinit var wallpaperHelper: LauncherWallpaperHelper
    protected lateinit var gestureHintsController: HomeGestureHintsController
        private set

    private var allAppsOpen = false
    private var returnHomeUnderDrawer = false
    private var mainFragmentOpen = false
    private var drawerBlurAnimator: ValueAnimator? = null
    private var drawerBlurProgress = 0f
    private var attachedLanguageTag: String = ""
    private val isRtl: Boolean
        get() = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    private var deferMainSetup = false
    private lateinit var recentAppsNavController: RecentAppsNavController
    private var swipeDownX = 0f
    private var swipeDownY = 0f
    private var trackingSwipeRight = false
    private var swipeRightTriggered = false
    private val swipeRightTriggerPx by lazy { ViewConfiguration.get(this).scaledTouchSlop * 3.5f }

    private val pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            applyWallpaperBarsIfCurrentPage()
            if (position == HomePagerAdapter.PAGE_APP_LIBRARY) {
                gestureHintsController.onUserGesture(HomeGestureHintAction.SWIPE_LEFT_TO_LIBRARY)
            } else if (position == HomePagerAdapter.PAGE_HOME && !allAppsOpen) {
                gestureHintsController.onUserReturnedToDesktop()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent.getBooleanExtra(EXTRA_NO_TRANSITION, false)) {
            suppressActivityTransition()
        }

        attachedLanguageTag = savedLanguageCode()
        binding = ActivityLauncherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            v.setPadding(0, 0, 0, 0)
            insets
        }

        wallpaperHelper = LauncherWallpaperHelper(this)
        gestureHintsController = HomeGestureHintsController(this).apply {
            host = this@LauncherHostActivity
        }

        setupPager()
        setupBackNavigation()
        applyWallpaperBarsIfCurrentPage()
        recentAppsNavController = RecentAppsNavController(this, this)
        openLanguageAfterDefaultPicker()
        handleRecentAppsLaunchIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        wallpaperHelper.start()
        PackageChangeReceiver.register(this)
        if (::recentAppsNavController.isInitialized) {
            recentAppsNavController.onStart()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (openLanguageAfterDefaultPicker()) return
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (::recentAppsNavController.isInitialized) {
                recentAppsNavController.onHomeIntent()
            }
            showHomeSlide(animate = false)
            gestureHintsController.onHomeIntentWhileActive()
        }
        handleRecentAppsLaunchIntent(intent)
        unlockAndStartHintsIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        if (openLanguageAfterDefaultPicker()) return
        if (!LauncherHelper.isDefaultLauncher(this) && SetupFlowLauncher.launchPendingStep(this)) {
            finish()
            return
        }
        refreshLocaleIfNeeded()
        wallpaperHelper.apply()
        applyWallpaperBarsIfCurrentPage()
        gestureHintsController.onResumeHomeIdle()
        unlockAndStartHintsIfNeeded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (allAppsOpen) {
                showSystemNavigationBar()
            } else {
                hideSystemNavigationBar()
            }
        }
    }

    private fun openLanguageAfterDefaultPicker(): Boolean {
        val isDefault = LauncherHelper.isDefaultLauncher(this)
        if (!SetupPrefs.consumeDefaultPickerSuccess(this, isDefault)) return false
        val nextStep = SetupFlowLauncher.resolveNextStep(this)
        if (nextStep == SetupFlowLauncher.SetupStep.COMPLETED ||
            nextStep == SetupFlowLauncher.SetupStep.LAUNCHER_PERMISSION
        ) {
            return false
        }
        gestureHintsController.pauseHintsForSetupFlow()
        val intent = SetupFlowIntents.intentForStep(this, nextStep)
            ?.apply {
                putExtra(EXTRA_NO_TRANSITION, true)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            } ?: return false
        startActivity(intent)
        return true
    }

    private fun unlockAndStartHintsIfNeeded() {
        if (!isHomeIdle()) {
            overlay()?.hide(animate = false)
            return
        }
        val store = HomeGridStore(this)
        if (store.homeGestureHintsCompleted) return
        store.homeGestureHintsUnlocked = true
        binding.root.post {
            if (!isFinishing && !isDestroyed && isHomeIdle() && !store.homeGestureHintsCompleted) {
                gestureHintsController.maybeStart(ignoreSetupIncomplete = true)
            }
        }
    }

    override fun onPause() {
        if (::recentAppsNavController.isInitialized) {
            recentAppsNavController.onPause()
        }
        super.onPause()
    }

    override fun onStop() {
        if (::recentAppsNavController.isInitialized) {
            recentAppsNavController.onStop()
        }
        PackageChangeReceiver.unregister(this)
        wallpaperHelper.stop()
        super.onStop()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::recentAppsNavController.isInitialized &&
            recentAppsNavController.dispatchKeyEvent(event)
        ) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null &&
            ::recentAppsNavController.isInitialized &&
            recentAppsNavController.dispatchKeyEvent(event)
        ) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleRecentAppsLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_ALL_APPS, false) != true) return
        intent.removeExtra(EXTRA_OPEN_ALL_APPS)
        binding.root.post { showAllApps() }
    }

    override fun onDestroy() {
        drawerBlurAnimator?.cancel()
        drawerBlurAnimator = null
        binding.viewPager.unregisterOnPageChangeCallback(pageChangeCallback)
        gestureHintsController.destroy()
        if (::recentAppsNavController.isInitialized) {
            recentAppsNavController.onDestroy()
        }
        super.onDestroy()
    }

    private fun setupPager() {
        binding.viewPager.adapter = HomePagerAdapter(this)
        binding.viewPager.offscreenPageLimit = 1
        binding.viewPager.setPageTransformer(LauncherPageTransformer())
        binding.viewPager.setCurrentItem(HomePagerAdapter.PAGE_HOME, false)
        binding.viewPager.registerOnPageChangeCallback(pageChangeCallback)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                HomeScreenGrid.isDragOrLongPressActive = false
                swipeRightTriggered = false
                val canTrack = binding.viewPager.currentItem == HomePagerAdapter.PAGE_HOME &&
                        !allAppsOpen &&
                        !mainFragmentOpen
                trackingSwipeRight = canTrack
                if (canTrack) {
                    swipeDownX = ev.rawX
                    swipeDownY = ev.rawY
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (trackingSwipeRight &&
                    binding.viewPager.currentItem == HomePagerAdapter.PAGE_HOME &&
                    !allAppsOpen &&
                    !mainFragmentOpen
                ) {
                    val interactionBlocked = HomeScreenGrid.isDragOrLongPressActive ||
                            AppIconPopupMenu.isShowing() ||
                            FolderPopupMenu.isShowing()
                    if (!swipeRightTriggered && !interactionBlocked) {
                        val dx = ev.rawX - swipeDownX
                        val dy = ev.rawY - swipeDownY
                        val triggered = if (isRtl) {
                            dx < -swipeRightTriggerPx && abs(dx) > abs(dy) * 1.3f
                        } else {
                            dx > swipeRightTriggerPx && dx > abs(dy) * 1.3f
                        }
                        if (triggered) {
                            swipeRightTriggered = true
                            trackingSwipeRight = false
                            gestureHintsController.onUserGesture(HomeGestureHintAction.SWIPE_RIGHT_TO_WEATHER)
                            openWeatherOrResumeSetup()
                            return true
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                HomeScreenGrid.isDragOrLongPressActive = false
                trackingSwipeRight = false
                swipeRightTriggered = false
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        allAppsOpen -> hideAllApps()
                        mainFragmentOpen -> {
                            val mainFrag = supportFragmentManager
                                .findFragmentByTag(TAG_MAIN_FRAGMENT) as? MainFragment
                            if (mainFrag?.handleBackPress() != true) {
                                closeMainFragment()
                            }
                        }
                        binding.viewPager.currentItem != HomePagerAdapter.PAGE_HOME -> showHomeSlide(true)
                        else -> Unit // Home screen consumes back press
                    }
                }
            }
        )
    }

    override fun openMainOrSetup() {
        openWeatherOrResumeSetup()
    }

    override fun openWeatherTab(tabIndex: Int) {
        if (SetupFlowLauncher.isSetupIncomplete(this)) {
            launchSetupForMainPage()
        } else {
            openMainFragment(tabIndex)
        }
    }

    protected fun openWeatherOrResumeSetup() {
        if (SetupFlowLauncher.isSetupIncomplete(this)) {
            launchSetupForMainPage()
        } else {
            openMainFragment()
        }
    }

    fun openMainFragment(tabIndex: Int? = null) {
        val container = binding.mainContainer
        var mainFragment = supportFragmentManager.findFragmentByTag(TAG_MAIN_FRAGMENT) as? MainFragment
        if (mainFragment == null) {
            mainFragment = MainFragment()
            supportFragmentManager.beginTransaction()
                .replace(container.id, mainFragment, TAG_MAIN_FRAGMENT)
                .commitNowAllowingStateLoss()
        }
        if (tabIndex != null) {
            mainFragment.selectWeatherTab(tabIndex)
        }
        if (mainFragmentOpen) return
        mainFragmentOpen = true
        gestureHintsController.pauseHintsForSetupFlow()
        overlay()?.hide(animate = false)
        container.animate().cancel()
        container.isVisible = true
        container.alpha = 0f
        container.animate().setListener(null).alpha(1f).setDuration(200L).start()
        applyWallpaperBarsIfCurrentPage()
    }

    override fun closeMainFragment() {
        if (!mainFragmentOpen) return
        mainFragmentOpen = false
        val container = binding.mainContainer
        container.animate().cancel()
        container.animate()
            .alpha(0f)
            .setDuration(180L)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    container.animate().setListener(null)
                    if (!mainFragmentOpen) {
                        container.isVisible = false
                        applyWallpaperBarsIfCurrentPage()
                        gestureHintsController.onUserReturnedToDesktop()
                    }
                }
            })
            .start()
    }

    // ── LauncherShellHost ──────────────────────────────────────────────────────

    override fun openAppLibrary() {
        val leaveRightDrawer = binding.viewPager.currentItem != HomePagerAdapter.PAGE_HOME
        if (allAppsOpen) {
            if (leaveRightDrawer) showHomeUnderDrawer()
            return
        }
        // Switch the pager only after the drawer covers it. Doing both in one frame
        // lays out the desktop during the slide, which drops frames on slower devices.
        returnHomeUnderDrawer = leaveRightDrawer
        showAllApps()
    }

    override fun showAllApps() {
        if (allAppsOpen) return
        allAppsOpen = true
        applyAllAppsSystemBars()
        gestureHintsController.onUserGesture(HomeGestureHintAction.SWIPE_UP_TO_DRAWER)

        val container = binding.allAppsContainer
        var drawer = supportFragmentManager.findFragmentByTag(TAG_ALL_APPS) as? AppDrawerFragment
        if (drawer == null) {
            drawer = AppDrawerFragment()
            supportFragmentManager.beginTransaction()
                .replace(container.id, drawer, TAG_ALL_APPS)
                .commitNowAllowingStateLoss()
        }

        val height = binding.root.height.takeIf { it > 0 }?.toFloat()
            ?: resources.displayMetrics.heightPixels.toFloat()
        container.animate().cancel()
        if (container.visibility != View.VISIBLE) {
            container.translationY = height
            container.alpha = 0f
            container.visibility = View.VISIBLE
        }
        animateDrawerBackgroundBlur(targetProgress = 1f, durationMs = 240L)
        container.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(240L)
            .setInterpolator(DecelerateInterpolator())
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    container.animate().setListener(null)
                    if (returnHomeUnderDrawer && allAppsOpen) {
                        returnHomeUnderDrawer = false
                        showHomeUnderDrawer()
                    }
                    drawer.onDrawerOpened()
                }
            })
            .start()
    }

    override fun hideAllApps() {
        if (!allAppsOpen) return
        if (returnHomeUnderDrawer) {
            returnHomeUnderDrawer = false
            showHomeUnderDrawer()
        }
        allAppsOpen = false
        val container = binding.allAppsContainer
        val drawer = supportFragmentManager.findFragmentByTag(TAG_ALL_APPS) as? AppDrawerFragment
        drawer?.onDrawerClosed()

        val height = binding.root.height.takeIf { it > 0 }?.toFloat()
            ?: resources.displayMetrics.heightPixels.toFloat()
        container.animate().cancel()
        animateDrawerBackgroundBlur(targetProgress = 0f, durationMs = 200L)
        container.animate()
            .translationY(height)
            .alpha(0f)
            .setDuration(200L)
            .setInterpolator(DecelerateInterpolator())
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    container.animate().setListener(null)
                    if (!allAppsOpen) {
                        container.visibility = View.INVISIBLE
                        container.alpha = 1f
                        applyDrawerBackgroundBlur(0f)
                        applyWallpaperBarsIfCurrentPage()
                    }
                }
            })
            .start()
    }

    private fun showHomeUnderDrawer() {
        if (binding.viewPager.currentItem == HomePagerAdapter.PAGE_HOME) return
        binding.viewPager.setCurrentItem(HomePagerAdapter.PAGE_HOME, false)
    }

    private fun animateDrawerBackgroundBlur(targetProgress: Float, durationMs: Long) {
        drawerBlurAnimator?.cancel()
        drawerBlurAnimator = ValueAnimator.ofFloat(drawerBlurProgress, targetProgress).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                applyDrawerBackgroundBlur(anim.animatedValue as Float)
            }
            start()
        }
    }

    private fun applyDrawerBackgroundBlur(progress: Float) {
        if (isFinishing || isDestroyed) return
        val clamped = progress.coerceIn(0f, 1f)
        drawerBlurProgress = clamped
        val scale = 1f - 0.04f * clamped
        binding.viewPager.scaleX = scale
        binding.viewPager.scaleY = scale
        binding.viewPager.alpha = (1f - clamped * 1.35f).coerceIn(0f, 1f)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radiusPx = (24f * resources.displayMetrics.density * clamped).toInt()
            runCatching {
                window.setBackgroundBlurRadius(if (radiusPx <= 0) 0 else radiusPx)
            }
        }
    }

    override fun isAllAppsOpen(): Boolean = allAppsOpen

    override fun applyAllAppsSystemBars() {
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        WindowCompat.getInsetsController(window, binding.root).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        showSystemNavigationBar()
        window.decorView.post { if (allAppsOpen) showSystemNavigationBar() }
    }

    override fun applyWallpaperBarsIfCurrentPage() {
        if (allAppsOpen) {
            applyAllAppsSystemBars()
            return
        }
        val isLightSurface = mainFragmentOpen
        // The right drawer page uses a light surface, so it needs dark status-bar icons
        // even though the bar itself stays transparent (the page pads for the inset).
        val lightStatusIcons = isLightSurface || isLightDrawerPageShown()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        @Suppress("DEPRECATION")
        window.statusBarColor = if (isLightSurface) 0xFFF7F9FC.toInt() else Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = if (isLightSurface) Color.WHITE else Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightStatusIcons
            isAppearanceLightNavigationBars = isLightSurface
        }
        hideSystemNavigationBar()
        window.decorView.post { hideSystemNavigationBar() }
    }

    private fun isLightDrawerPageShown(): Boolean =
        binding.viewPager.currentItem == HomePagerAdapter.PAGE_APP_LIBRARY

    override fun isMainFragmentSelected(): Boolean = mainFragmentOpen

    override fun refreshLocaleIfNeeded(): Boolean {
        if (isFinishing || isDestroyed) return false
        val current = savedLanguageCode()
        if (current == attachedLanguageTag) return false
        recreate()
        return true
    }

    override fun shouldDeferMainPageSetup(): Boolean = deferMainSetup

    override fun launchSetupForMainPage() {
        gestureHintsController.pauseHintsForSetupFlow()
        SetupFlowLauncher.launchPendingStep(this)
    }

    override fun addAppToHomeScreen(packageName: String): Int {
        val store = HomeGridStore(this)
        val existing = store.getAllItems()
        if (existing.any { it.packageName == packageName && it.parentId == null }) {
            return HOME_ADD_ALREADY
        }
        val occupied = existing
            .filter { it.parentId == null && !it.docked }
            .map { it.left to it.top }
            .toSet()

        val homeGrid = binding.viewPager.findViewById<HomeScreenGrid>(R.id.homeScreenGrid)
        val maxCols = homeGrid?.cols?.takeIf { it > 0 } ?: DEFAULT_GRID_COLS
        val maxRows = homeGrid?.totalGridRows?.takeIf { it > 0 } ?: DEFAULT_GRID_ROWS

        var targetCol = -1
        var targetRow = -1
        outer@ for (r in 0 until maxRows) {
            for (c in 0 until maxCols) {
                val blocked = homeGrid?.isCellBlocked(c, r, isDocked = false) == true
                if (!blocked && (c to r) !in occupied) {
                    targetCol = c
                    targetRow = r
                    break@outer
                }
            }
        }
        if (targetCol < 0 || targetRow < 0) return HOME_ADD_FULL

        val label = AppManager.peekInstalledApps()
            ?.find { it.packageName == packageName }?.label ?: packageName
        store.insert(
            HomeScreenGridItem(
                left = targetCol,
                top = targetRow,
                right = targetCol + 1,
                bottom = targetRow + 1,
                page = 0,
                packageName = packageName,
                title = label,
                type = ITEM_TYPE_ICON,
                docked = false,
                parentId = null
            )
        )
        return HOME_ADD_ADDED
    }

    // ── HomeGestureHintsController.Host ────────────────────────────────────────

    override fun currentSlide(): Int = binding.viewPager.currentItem

    override fun isHomeIdle(): Boolean =
        !allAppsOpen && !mainFragmentOpen && binding.viewPager.currentItem == HomePagerAdapter.PAGE_HOME

    override fun showHomeSlide(animate: Boolean) {
        if (allAppsOpen) hideAllApps()
        if (mainFragmentOpen) closeMainFragment()
        binding.viewPager.setCurrentItem(HomePagerAdapter.PAGE_HOME, animate)
        if (!animate) {
            binding.viewPager.requestTransform()
            binding.viewPager.post { binding.viewPager.requestTransform() }
        }
    }

    override fun redirectToHintStep(step: HomeGestureHintStep) {
        when (step) {
            HomeGestureHintStep.SWIPE_RIGHT_WEATHER -> openWeatherOrResumeSetup()
            HomeGestureHintStep.SWIPE_LEFT_LIBRARY ->
                binding.viewPager.setCurrentItem(HomePagerAdapter.PAGE_APP_LIBRARY, true)
            HomeGestureHintStep.SWIPE_UP_DRAWER -> showAllApps()
        }
    }

    override fun overlay(): HomeGestureHintsOverlay? =
        binding.overlayHomeGestureHints.root as? HomeGestureHintsOverlay

    protected fun suppressActivityTransition() {
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun savedLanguageCode(): String =
        LauncherHelper.getSelectedLanguageCode(this, Locale.getDefault().language)

    companion object {
        const val EXTRA_NO_TRANSITION = "extra_no_transition"
        const val EXTRA_OPEN_ALL_APPS = "extra_open_all_apps"
        private const val TAG_ALL_APPS = "launcher_all_apps"
        private const val TAG_MAIN_FRAGMENT = "launcher_main_fragment"
        private const val DEFAULT_GRID_COLS = 5
        private const val DEFAULT_GRID_ROWS = 4
    }
}