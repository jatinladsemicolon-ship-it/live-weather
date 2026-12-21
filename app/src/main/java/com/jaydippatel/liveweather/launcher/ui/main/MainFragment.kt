package com.jaydippatel.liveweather.launcher.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.launcher.setup.SetupFlowLauncher
import com.jaydippatel.liveweather.launcher.setup.SetupPrefs
import com.jaydippatel.liveweather.launcher.setup.SetupStateValidator
import com.jaydippatel.liveweather.launcher.ui.LauncherShellHost
import com.jaydippatel.liveweather.launcher.ui.SwipeCloseLayout

/**
 * Virtual PAGE_MAIN (-1) host fragment shown when swiping right from [DesktopPageFragment].
 *
 * Because `:launcher` cannot depend on `:app` directly, `:app` registers
 * [contentFragmentFactory] during initialization (Phase 7) to embed the 4-tab
 * Live Weather UI inside this fragment's container.
 */
class MainFragment : Fragment() {

    private var containerView: FrameLayout? = null
    private var pendingTabIndex: Int? = null

    interface WeatherTabHost {
        fun selectWeatherTab(tabIndex: Int)
        fun handleBackPress(): Boolean
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val swipeLayout = SwipeCloseLayout(ctx).apply {
            setBackgroundColor(0xFFF7F9FC.toInt())
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            onSwipeClose = {
                (activity as? LauncherShellHost)?.closeMainFragment()
            }
        }
        val contentContainer = FrameLayout(ctx).apply {
            id = R.id.mainWeatherContentContainer
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        swipeLayout.addView(contentContainer)
        containerView = contentContainer
        return swipeLayout
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
        attachContentFragmentIfNeeded()
        val ctx = requireContext()
        SetupStateValidator.markMainIntroCompleted(ctx)
        SetupPrefs.markOnboardingCompleted(ctx)
    }

    override fun onResume() {
        super.onResume()
        val shell = activity as? LauncherShellHost ?: return
        if (shell.isMainFragmentSelected() && shell.refreshLocaleIfNeeded()) return
        scheduleSetupIfNeeded()
    }

    fun handleBackPress(): Boolean {
        val child = childFragmentManager.findFragmentByTag(TAG_WEATHER_CONTENT) as? WeatherTabHost
        return child?.handleBackPress() == true
    }

    fun selectWeatherTab(tabIndex: Int) {
        val child = childFragmentManager.findFragmentByTag(TAG_WEATHER_CONTENT) as? WeatherTabHost
        if (child != null) {
            pendingTabIndex = null
            child.selectWeatherTab(tabIndex)
        } else {
            pendingTabIndex = tabIndex
        }
    }

    private fun attachContentFragmentIfNeeded() {
        val container = containerView ?: return
        var child = childFragmentManager.findFragmentByTag(TAG_WEATHER_CONTENT)
        if (child == null) {
            child = contentFragmentFactory?.invoke() ?: return
            childFragmentManager.beginTransaction()
                .replace(container.id, child, TAG_WEATHER_CONTENT)
                .commitAllowingStateLoss()
        }
        val targetTab = pendingTabIndex
        if (targetTab != null && child is WeatherTabHost) {
            pendingTabIndex = null
            child.selectWeatherTab(targetTab)
        }
    }

    private var hasAttemptedSetupThisSession = false

    fun resetSetupAttempt() {
        hasAttemptedSetupThisSession = false
    }

    private fun scheduleSetupIfNeeded() {
        view?.post { runSetupIfNeeded() } ?: runSetupIfNeeded()
    }

    private fun runSetupIfNeeded() {
        if (!isAdded || !isVisible) return
        if (hasAttemptedSetupThisSession) return
        if (!SetupFlowLauncher.isSetupIncomplete(requireContext())) return
        val shell = activity as? LauncherShellHost ?: return
        if (shell.shouldDeferMainPageSetup()) return
        if (!shell.isMainFragmentSelected()) return
        hasAttemptedSetupThisSession = true
        shell.launchSetupForMainPage()
    }

    override fun onDestroyView() {
        containerView = null
        super.onDestroyView()
    }

    companion object {
        const val TAB_HOME = 0
        const val TAB_HOURLY = 1
        const val TAB_DAILY = 2
        const val TAB_RADAR = 3

        private const val TAG_WEATHER_CONTENT = "launcher_main_weather_content"

        /**
         * Registered by `:app` to provide the embedded weather home fragment.
         */
        var contentFragmentFactory: (() -> Fragment)? = null
    }
}
