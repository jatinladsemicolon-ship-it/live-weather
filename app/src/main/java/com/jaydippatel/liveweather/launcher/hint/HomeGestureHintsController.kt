package com.jaydippatel.liveweather.launcher.hint

import android.os.Handler
import android.os.Looper
import com.jaydippatel.liveweather.launcher.adapter.HomePagerAdapter
import com.jaydippatel.liveweather.launcher.setup.SetupFlowLauncher
import com.jaydippatel.liveweather.launcher.store.HomeGridStore

/**
 * State machine that drives the first-launch gesture-hint tutorial.
 *
 * The controller is owned by [HomeShellActivity] and communicates with the
 * activity through the [Host] interface to avoid tight coupling.
 *
 * Tour flow:
 *   1. Start: show SWIPE_RIGHT_WEATHER hint on the Desktop.
 *   2. User swipes right (or taps "Next"): navigate to weather/onboarding, return to Desktop, show SWIPE_LEFT_LIBRARY.
 *   3. User swipes left (or taps "Next"):  navigate to App Library, return to Desktop, show SWIPE_UP_DRAWER.
 *   4. User swipes up (or taps "Done"):    complete the tour; mark persisted flag so it never shows again.
 *
 * While onboarding is incomplete the right-swipe hint doubles as the prompt to
 * resume onboarding — the actual navigation is handled by [HomeShellActivity].
 */
class HomeGestureHintsController(
    private val activity: android.app.Activity
) {
    companion object {
        private const val START_DELAY_MS      = 500L
        private const val RETURN_HOME_DELAY_MS = 550L
        private const val REDIRECT_HOLD_MS    = 900L
        private const val SHOW_NEXT_AFTER_HOME = 320L
    }

    // ── Host interface ─────────────────────────────────────────────────────────

    interface Host {
        fun currentSlide(): Int
        fun isHomeIdle(): Boolean
        fun showHomeSlide(animate: Boolean)
        fun redirectToHintStep(step: HomeGestureHintStep)
        fun overlay(): HomeGestureHintsOverlay?
    }

    var host: Host? = null

    // ── Internal state ─────────────────────────────────────────────────────────

    private val settingsStore by lazy { HomeGridStore(activity) }
    private val handler = Handler(Looper.getMainLooper())
    private var started = false
    private var awaitingReturnHome = false
    private var pausedForSetupFlow = false
    private var currentStep: HomeGestureHintStep = HomeGestureHintStep.SWIPE_RIGHT_WEATHER
    private var ignoreSetupIncompleteForStart = false

    private val startRunnable = Runnable { tryShowNow() }

    // ── Public API ─────────────────────────────────────────────────────────────

    fun isActive(): Boolean = started && !settingsStore.homeGestureHintsCompleted

    fun pauseHintsForSetupFlow() {
        pausedForSetupFlow = true
        handler.removeCallbacksAndMessages(null)
        awaitingReturnHome = false
        host?.overlay()?.hide(animate = true)
    }

    fun maybeStart(ignoreSetupIncomplete: Boolean = false) {
        if (!ignoreSetupIncomplete && SetupFlowLauncher.isSetupIncomplete(activity)) return
        if (settingsStore.homeGestureHintsCompleted) return
        if (!settingsStore.homeGestureHintsUnlocked) return
        if (started && HomeGestureHintsRegistry.isActive) return
        ignoreSetupIncompleteForStart = ignoreSetupIncomplete
        HomeGestureHintsRegistry.tourInProgress = true
        handler.removeCallbacks(startRunnable)
        handler.postDelayed(startRunnable, START_DELAY_MS)
    }

    fun onHomeIntentWhileActive() {
        if (settingsStore.homeGestureHintsCompleted) {
            HomeGestureHintsRegistry.markTourFinished(); return
        }
        if (!isActive()) return
        handler.removeCallbacksAndMessages(null)
        awaitingReturnHome = false
        host?.showHomeSlide(animate = false)
        refreshOverlayForCurrentStep(animateIn = false)
    }

    fun onUserGesture(action: HomeGestureHintAction) {
        if (settingsStore.homeGestureHintsCompleted || !settingsStore.homeGestureHintsUnlocked) return
        ensureTourStarted()
        if (!isActive() || awaitingReturnHome) return
        val expected = when (currentStep) {
            HomeGestureHintStep.SWIPE_RIGHT_WEATHER -> HomeGestureHintAction.SWIPE_RIGHT_TO_WEATHER
            HomeGestureHintStep.SWIPE_LEFT_LIBRARY  -> HomeGestureHintAction.SWIPE_LEFT_TO_LIBRARY
            HomeGestureHintStep.SWIPE_UP_DRAWER     -> HomeGestureHintAction.SWIPE_UP_TO_DRAWER
        }
        if (action != expected) return
        completeCurrentStep(fromGesture = true)
    }

    fun onSkip() {
        if (settingsStore.homeGestureHintsCompleted) return
        pausedForSetupFlow = false
        awaitingReturnHome = false
        completeAll()
    }

    fun onHomeSurfaceReady() {
        if (settingsStore.homeGestureHintsCompleted) HomeGestureHintsRegistry.markTourFinished()
    }

    fun onNext() {
        if (!isActive() || awaitingReturnHome) return
        val step = currentStep
        awaitingReturnHome = true
        host?.overlay()?.hide(animate = true)
        HomeGestureHintsRegistry.isActive = true
        handler.removeCallbacksAndMessages(null)
        host?.redirectToHintStep(step)
        handler.postDelayed({ advanceAfterRedirect(step) }, REDIRECT_HOLD_MS)
    }

    fun onResumeHomeIdle() {
        if (settingsStore.homeGestureHintsCompleted) {
            HomeGestureHintsRegistry.markTourFinished(); return
        }
        if (pausedForSetupFlow) {
            if (host?.currentSlide() != HomePagerAdapter.PAGE_HOME) {
                host?.overlay()?.hide(animate = false); return
            }
            pausedForSetupFlow = false
        }
        if (!started) maybeStart()
        else if (isActive() && !awaitingReturnHome) refreshOverlayForCurrentStep(animateIn = false)
    }

    fun onUserReturnedToDesktop() {
        if (host?.currentSlide() != HomePagerAdapter.PAGE_HOME) return
        pausedForSetupFlow = false
        if (settingsStore.homeGestureHintsCompleted || !settingsStore.homeGestureHintsUnlocked) return
        ensureTourStarted()
        if (awaitingReturnHome) return
        currentStep = HomeGestureHintStep.fromIndex(settingsStore.homeGestureHintsStep)
        refreshOverlayForCurrentStep(animateIn = true)
    }

    fun destroy() {
        handler.removeCallbacksAndMessages(null)
        awaitingReturnHome = false
        started = false
        HomeGestureHintsRegistry.markTourFinished()
        host?.overlay()?.hide(animate = false)
    }

    // ── Private state machine ──────────────────────────────────────────────────

    private fun advanceAfterRedirect(finishedStep: HomeGestureHintStep) {
        val next = when (finishedStep) {
            HomeGestureHintStep.SWIPE_RIGHT_WEATHER -> HomeGestureHintStep.SWIPE_LEFT_LIBRARY
            HomeGestureHintStep.SWIPE_LEFT_LIBRARY  -> HomeGestureHintStep.SWIPE_UP_DRAWER
            HomeGestureHintStep.SWIPE_UP_DRAWER     -> { completeAll(); return }
        }
        currentStep = next
        settingsStore.homeGestureHintsStep = next.index
        host?.showHomeSlide(animate = true)
        handler.postDelayed({
            awaitingReturnHome = false
            refreshOverlayForCurrentStep(animateIn = true)
        }, SHOW_NEXT_AFTER_HOME)
    }

    private fun completeCurrentStep(fromGesture: Boolean) {
        val finishedStep = currentStep
        val next = when (finishedStep) {
            HomeGestureHintStep.SWIPE_RIGHT_WEATHER -> HomeGestureHintStep.SWIPE_LEFT_LIBRARY
            HomeGestureHintStep.SWIPE_LEFT_LIBRARY  -> HomeGestureHintStep.SWIPE_UP_DRAWER
            HomeGestureHintStep.SWIPE_UP_DRAWER     -> { completeAll(); return }
        }
        currentStep = next
        settingsStore.homeGestureHintsStep = next.index
        when (finishedStep) {
            HomeGestureHintStep.SWIPE_RIGHT_WEATHER,
            HomeGestureHintStep.SWIPE_LEFT_LIBRARY  -> {
                awaitingReturnHome = true
                host?.overlay()?.hide(animate = true)
                HomeGestureHintsRegistry.isActive = true
                handler.removeCallbacksAndMessages(null)
                val delay = if (fromGesture) RETURN_HOME_DELAY_MS else 120L
                handler.postDelayed({
                    host?.showHomeSlide(animate = true)
                    handler.postDelayed({
                        awaitingReturnHome = false
                        refreshOverlayForCurrentStep(animateIn = true)
                    }, SHOW_NEXT_AFTER_HOME)
                }, delay)
            }
            HomeGestureHintStep.SWIPE_UP_DRAWER -> completeAll()
        }
    }

    private fun ensureTourStarted() {
        if (settingsStore.homeGestureHintsCompleted || !settingsStore.homeGestureHintsUnlocked) return
        currentStep = HomeGestureHintStep.fromIndex(settingsStore.homeGestureHintsStep)
        if (!started) {
            started = true
            HomeGestureHintsRegistry.markTourStarted()
        }
    }

    private fun tryShowNow() {
        if (activity.isFinishing || activity.isDestroyed) return
        if (!ignoreSetupIncompleteForStart && SetupFlowLauncher.isSetupIncomplete(activity)) return
        if (settingsStore.homeGestureHintsCompleted) return
        if (!settingsStore.homeGestureHintsUnlocked) return
        val h = host ?: return
        if (!h.isHomeIdle()) {
            handler.postDelayed(startRunnable, 350L); return
        }
        if (h.currentSlide() != HomePagerAdapter.PAGE_HOME) h.showHomeSlide(animate = false)
        currentStep = HomeGestureHintStep.fromIndex(settingsStore.homeGestureHintsStep)
        started = true
        HomeGestureHintsRegistry.markTourStarted()
        refreshOverlayForCurrentStep(animateIn = true)
    }

    private fun refreshOverlayForCurrentStep(animateIn: Boolean) {
        if (settingsStore.homeGestureHintsCompleted) return
        if (pausedForSetupFlow) { host?.overlay()?.hide(animate = false); return }
        if (host?.currentSlide() != HomePagerAdapter.PAGE_HOME) {
            host?.overlay()?.hide(animate = false); return
        }
        val overlay = host?.overlay() ?: return
        overlay.callbacks = object : HomeGestureHintsOverlay.Callbacks {
            override fun onSkipClicked() = onSkip()
            override fun onNextClicked() = onNext()
        }
        HomeGestureHintsRegistry.markTourStarted()
        overlay.showStep(currentStep, animateIn)
        settingsStore.homeGestureHintsStep = currentStep.index
    }

    private fun completeAll() {
        handler.removeCallbacksAndMessages(null)
        awaitingReturnHome = false
        started = false
        settingsStore.homeGestureHintsCompleted = true
        settingsStore.homeGestureHintsStep = 0
        HomeGestureHintsRegistry.tourInProgress = true
        HomeGestureHintsRegistry.isActive = false
        host?.overlay()?.hide(animate = true)
    }
}
