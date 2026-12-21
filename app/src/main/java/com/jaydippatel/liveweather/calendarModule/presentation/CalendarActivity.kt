package com.jaydippatel.liveweather.calendarModule.presentation

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.Settings
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDayKey
import com.jaydippatel.liveweather.databinding.ActivityCalendarBinding
import dagger.hilt.android.AndroidEntryPoint
import java.util.Calendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CalendarActivity :
    BaseActivity<ActivityCalendarBinding>(),
    CalendarPermissionDialogFragment.Host,
    CalendarMonthPickerDialogFragment.Host {

    override val bindingInflater: (LayoutInflater) -> ActivityCalendarBinding
        get() = ActivityCalendarBinding::inflate

    private val viewModel: CalendarViewModel by viewModels()
    private lateinit var monthPagerAdapter: CalendarMonthPagerAdapter
    private lateinit var monthStripAdapter: CalendarMonthStripAdapter
    private var permissionRequested = false
    private var stripCenteredKey: String? = null
    private var pagerReady = false
    private var openingPage = false
    private var programmaticPage = false
    private var monthChangeFromPager = false
    private var calendarObserver: ContentObserver? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionRefresh(hasCalendarPermission())
        val permanentlyDenied = !granted &&
            permissionRequested &&
            !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)
        if (permanentlyDenied) openAppSettings()
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        monthPagerAdapter = CalendarMonthPagerAdapter { eventId -> viewModel.onEventClicked(eventId) }
        monthStripAdapter = CalendarMonthStripAdapter { year, month ->
            viewModel.onMonthSelected(year, month)
        }
        setupChrome()
        setupLists()
        observeViewModel()
        lifecycleScope.launch {
            if (appPreferences.getBoolean(KEY_PERMISSION_REQUESTED, false).first()) {
                permissionRequested = true
            }
        }
        viewModel.onPermissionRefresh(hasCalendarPermission())
    }

    override fun onStart() {
        super.onStart()
        registerCalendarObserver()
    }

    override fun onResume() {
        super.onResume()
        registerCalendarObserver()
        viewModel.onScreenResumed(hasCalendarPermission())
    }

    override fun onStop() {
        unregisterCalendarObserver()
        super.onStop()
    }

    override fun onCalendarPermissionAllow() {
        viewModel.onPromptDismissed()
        if (permissionRequested &&
            !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)
        ) {
            openAppSettings()
            return
        }
        permissionRequested = true
        lifecycleScope.launch { appPreferences.putBoolean(KEY_PERMISSION_REQUESTED, true) }
        permissionLauncher.launch(Manifest.permission.READ_CALENDAR)
    }

    override fun onCalendarPermissionDontAllow() {
        viewModel.onPromptDismissed()
    }

    override fun onMonthPicked(year: Int, month: Int) {
        viewModel.onMonthSelected(year, month)
    }

    private fun setupChrome() = with(binding) {
        btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        btnMonthTitle.setOnClickListener { showMonthPicker() }
        btnToday.setOnClickListener { viewModel.onTodayClicked() }
        btnAddEvent.setOnClickListener { viewModel.onAddClicked() }
    }

    private fun setupLists() = with(binding) {
        rvMonths.layoutManager = LinearLayoutManager(this@CalendarActivity, LinearLayoutManager.HORIZONTAL, false)
        rvMonths.adapter = monthStripAdapter
        rvMonths.itemAnimator = null
        monthPager.adapter = monthPagerAdapter
        monthPager.offscreenPageLimit = ViewPager2.OFFSCREEN_PAGE_LIMIT_DEFAULT
        monthPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                if (!pagerReady) return
                scrollStripWithPager(position, positionOffset)
            }

            override fun onPageSelected(position: Int) {
                // Page 0 is the start of the range, not the month the screen opened on.
                if (!pagerReady || programmaticPage) return
                val page = monthPagerAdapter.pageAt(position) ?: return
                monthChangeFromPager = true
                viewModel.onMonthSelected(page.year, page.month)
            }

            override fun onPageScrollStateChanged(state: Int) {
                if (state == ViewPager2.SCROLL_STATE_IDLE) programmaticPage = false
            }
        })
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.effects.collect(::handleEffect) }
            }
        }
    }

    private fun render(state: CalendarUiState): Unit = with(binding) {
        tvMonthTitle.text = state.title
        btnToday.text = state.todayBadge
        val fromPager = monthChangeFromPager
        monthChangeFromPager = false
        monthPagerAdapter.submit(state.pages)
        val pageIndex = pageIndex(state)
        if (pageIndex >= 0 && !fromPager) {
            if (!pagerReady) {
                openOnPage(pageIndex)
            } else if (monthPager.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
                val distance = abs(monthPager.currentItem - pageIndex)
                movePager(pageIndex, distance in 1..NEAR_PAGE_DISTANCE)
            }
        }
        monthStripAdapter.setSelected(state.visibleYear, state.visibleMonth)
        val previousStripCount = monthStripAdapter.currentList.size
        monthStripAdapter.submitList(state.strip) {
            monthStripAdapter.setSelected(state.visibleYear, state.visibleMonth)
            if (stripCenteredKey != null && previousStripCount == state.strip.size) return@submitList
            centerSelectedChip(state.visibleYear, state.visibleMonth)
            stripCenteredKey = "${state.visibleYear}-${state.visibleMonth}"
        }
        syncPermissionDialog(state.showPermissionDialog)
    }

    private fun pageIndex(state: CalendarUiState): Int {
        return state.pages.indexOfFirst { page ->
            page.year == state.visibleYear && page.month == state.visibleMonth
        }
    }

    private fun openOnPage(index: Int) = with(binding) {
        if (openingPage) return@with
        openingPage = true
        programmaticPage = true
        monthPager.setCurrentItem(index, false)
        monthPager.post {
            val state = viewModel.uiState.value
            val indexNow = pageIndex(state)
            if (indexNow >= 0 && monthPager.currentItem != indexNow) {
                programmaticPage = true
                monthPager.setCurrentItem(indexNow, false)
            }
            pagerReady = true
            programmaticPage = false
            centerSelectedChip(state.visibleYear, state.visibleMonth)
        }
    }

    private fun movePager(index: Int, smooth: Boolean) = with(binding) {
        if (monthPager.currentItem == index) return@with
        programmaticPage = true
        monthPager.setCurrentItem(index, smooth)
        if (!smooth) {
            programmaticPage = false
            val state = viewModel.uiState.value
            centerSelectedChip(state.visibleYear, state.visibleMonth)
        }
    }

    private fun scrollStripWithPager(position: Int, offset: Float) = with(binding) {
        val state = viewModel.uiState.value
        val page = state.pages.getOrNull(position) ?: return@with
        val manager = rvMonths.layoutManager as? LinearLayoutManager ?: return@with
        val currentIndex = stripIndex(state.strip, page.year, page.month)
        if (currentIndex < 0) return@with
        val currentView = manager.findViewByPosition(currentIndex)
        if (currentView == null) {
            if (rvMonths.width > 0) manager.scrollToPositionWithOffset(currentIndex, rvMonths.width / 3)
            return@with
        }
        val nextPage = if (offset > 0f) state.pages.getOrNull(position + 1) else null
        val nextIndex = if (nextPage == null) -1 else stripIndex(state.strip, nextPage.year, nextPage.month)
        val nextView = if (nextIndex >= 0) manager.findViewByPosition(nextIndex) else null
        val currentCenter = currentView.left + currentView.width / 2f
        val nextCenter = when {
            nextView != null -> nextView.left + nextView.width / 2f
            nextIndex > currentIndex -> currentCenter + currentView.width * (nextIndex - currentIndex)
            else -> currentCenter
        }
        val dx = (currentCenter + (nextCenter - currentCenter) * offset - rvMonths.width / 2f).toInt()
        if (dx != 0) rvMonths.scrollBy(dx, 0)
    }

    private fun centerSelectedChip(year: Int, month: Int) = with(binding) {
        val index = stripIndex(viewModel.uiState.value.strip, year, month)
        if (index < 0) return@with
        val manager = rvMonths.layoutManager as? LinearLayoutManager ?: return@with
        val chip = manager.findViewByPosition(index)
        if (chip != null && rvMonths.width > 0) {
            val dx = (chip.left + chip.width / 2) - rvMonths.width / 2
            if (abs(dx) > 2) rvMonths.scrollBy(dx, 0)
            return@with
        }
        rvMonths.post {
            if (rvMonths.width == 0) return@post
            val offset = (rvMonths.width / 2) - (56 * resources.displayMetrics.density).toInt()
            manager.scrollToPositionWithOffset(index, offset.coerceAtLeast(0))
        }
    }

    private fun stripIndex(strip: List<CalendarStripItem>, year: Int, month: Int): Int {
        return strip.indexOfFirst { item ->
            item is CalendarStripItem.Month && item.year == year && item.month == month
        }
    }

    private fun syncPermissionDialog(show: Boolean) {
        val existing = supportFragmentManager.findFragmentByTag(PERMISSION_TAG)
        if (show) {
            if (existing != null || supportFragmentManager.isStateSaved) return
            CalendarPermissionDialogFragment().show(supportFragmentManager, PERMISSION_TAG)
        } else if (existing != null && !supportFragmentManager.isStateSaved) {
            (existing as? CalendarPermissionDialogFragment)?.dismiss()
        }
    }

    private fun showMonthPicker() {
        if (supportFragmentManager.findFragmentByTag(PICKER_TAG) != null) return
        val state = viewModel.uiState.value
        CalendarMonthPickerDialogFragment
            .newInstance(state.visibleYear, state.visibleMonth)
            .show(supportFragmentManager, PICKER_TAG)
    }

    private fun handleEffect(effect: CalendarEffect) {
        when (effect) {
            is CalendarEffect.CreateEvent -> openCreateEvent(effect.day)
            is CalendarEffect.ViewEvent -> openEvent(effect.eventId)
            is CalendarEffect.ShowMessage -> showSnackbar(getString(effect.messageRes))
        }
    }

    private fun openCreateEvent(day: CalendarDayKey) {
        val start = startMillisForNewEvent(day)
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + ONE_HOUR_MS)
        }
        launchCalendarIntent(intent)
    }

    private fun openEvent(eventId: Long) {
        val uri = android.content.ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        launchCalendarIntent(Intent(Intent.ACTION_VIEW).setData(uri))
    }

    private fun launchCalendarIntent(intent: Intent) {
        try {
            if (intent.resolveActivity(packageManager) == null) {
                showSnackbar(getString(R.string.calendar_no_app))
                return
            }
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.calendar_no_app))
        }
    }

    private fun startMillisForNewEvent(day: CalendarDayKey): Long {
        val nineAm = Calendar.getInstance().apply {
            clear()
            set(day.year, day.month - 1, day.day, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val today = CalendarDayKey.today()
        if (day != today || nineAm >= System.currentTimeMillis()) return nineAm
        return Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }

    private fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun registerCalendarObserver() {
        if (calendarObserver != null || !hasCalendarPermission()) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                viewModel.onCalendarContentChanged()
            }
        }
        contentResolver.registerContentObserver(CalendarContract.Events.CONTENT_URI, true, observer)
        calendarObserver = observer
    }

    private fun unregisterCalendarObserver() {
        val observer = calendarObserver ?: return
        contentResolver.unregisterContentObserver(observer)
        calendarObserver = null
    }

    private companion object {
        const val PERMISSION_TAG = "calendar_permission"
        const val PICKER_TAG = "calendar_month_picker"
        const val KEY_PERMISSION_REQUESTED = "calendar_permission_requested"
        const val ONE_HOUR_MS = 60 * 60 * 1000L
        const val NEAR_PAGE_DISTANCE = 6
    }
}
