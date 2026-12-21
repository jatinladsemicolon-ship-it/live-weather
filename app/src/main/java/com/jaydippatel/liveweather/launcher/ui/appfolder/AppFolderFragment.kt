package com.jaydippatel.liveweather.launcher.ui.appfolder

import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.launcher.adapter.FeedCardAdapter
import com.jaydippatel.liveweather.launcher.adapter.FolderGridAdapter
import com.jaydippatel.liveweather.databinding.FragmentCategoryFolderBinding
import com.jaydippatel.liveweather.databinding.ItemNewsSourceOptionBinding
import com.jaydippatel.liveweather.databinding.PopupNewsSourceMenuBinding
import com.jaydippatel.liveweather.launcher.dialogs.AppFolderDialog
import com.jaydippatel.liveweather.launcher.model.AppCategoryGroup
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.model.HomeScreenGridItem
import com.jaydippatel.liveweather.launcher.model.NewsCategory
import com.jaydippatel.liveweather.Receivers.PackageChangeReceiver
import com.jaydippatel.liveweather.launcher.ui.LauncherShellHost
import com.jaydippatel.liveweather.launcher.ui.main.MainFragment
import com.jaydippatel.liveweather.launcher.util.AppManager
import com.jaydippatel.liveweather.launcher.util.ITEM_TYPE_FOLDER
import com.jaydippatel.liveweather.launcher.util.NewsFeedProvider
import com.jaydippatel.liveweather.launcher.util.NewsPrefs
import com.jaydippatel.liveweather.launcher.util.applySystemBarPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppFolderFragment : Fragment() {

    private var _binding: FragmentCategoryFolderBinding? = null
    private val binding get() = _binding!!
    private var isTorchOn = false
    private var torchCallback: CameraManager.TorchCallback? = null
    private var receiverRegistered = false
    private var newsJob: Job? = null
    private lateinit var newsAdapter: FeedCardAdapter
    private var folderAdapter: FolderGridAdapter? = null
    private var cachedApps: List<AppItem> = emptyList()
    private var newsSourcePopup: PopupWindow? = null

    private val quickSettingsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (_binding == null || !isAdded) return
            updateQuickToggleStates()
        }
    }

    private val packageChangeListener: (Context, String, String) -> Unit = { _, _, _ ->
        view?.post { if (isAdded) setupDynamicFolderApps() }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCategoryFolderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.root.applySystemBarPadding()
        setupDynamicFolderApps()
        setupNewsFeed()

        binding.btnDaily.setOnClickListener {
            (activity as? LauncherShellHost)?.openWeatherTab(MainFragment.TAB_DAILY)
        }
        binding.btnRadar.setOnClickListener {
            (activity as? LauncherShellHost)?.openWeatherTab(MainFragment.TAB_RADAR)
        }

        binding.btnToggleFlashlight.setOnClickListener { toggleFlashlight() }
        binding.btnToggleWifi.setOnClickListener { openInternetPanelOrSettings() }
        binding.btnToggleData.setOnClickListener { redirectToInternet() }
        binding.btnToggleBluetooth.setOnClickListener { openBluetoothPanelOrSettings() }
        updateQuickToggleStates()
        binding.root.post { updateQuickToggleStates() }
    }

    override fun onStart() {
        super.onStart()
        registerQuickSettingsReceiver()
        registerTorchCallback()
        PackageChangeReceiver.addListener(packageChangeListener)
        updateQuickToggleStates()
    }

    override fun onStop() {
        hideKeyboard()
        unregisterQuickSettingsReceiver()
        unregisterTorchCallback()
        PackageChangeReceiver.removeListener(packageChangeListener)
        super.onStop()
    }

    override fun onPause() {
        hideKeyboard()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        updateQuickToggleStates()
        setupDynamicFolderApps()
    }

    private fun registerQuickSettingsReceiver() {
        if (receiverRegistered) return
        val ctx = context ?: return
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
            @Suppress("DEPRECATION")
            addAction(ConnectivityManager.CONNECTIVITY_ACTION)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ctx.registerReceiver(quickSettingsReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                ctx.registerReceiver(quickSettingsReceiver, filter)
            }
            receiverRegistered = true
        } catch (_: Exception) {}
    }

    private fun unregisterQuickSettingsReceiver() {
        if (!receiverRegistered) return
        try { context?.unregisterReceiver(quickSettingsReceiver) } catch (_: Exception) {}
        receiverRegistered = false
    }

    private fun registerTorchCallback() {
        if (torchCallback != null) return
        try {
            val cm = context?.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val cb = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    isTorchOn = enabled
                    val b = _binding ?: return
                    if (!isAdded) return
                    applyToggleStyle(b.btnToggleFlashlight, b.ivToggleFlashlight, enabled)
                }
            }
            cm.registerTorchCallback(cb, Handler(Looper.getMainLooper()))
            torchCallback = cb
        } catch (_: Exception) {}
    }

    private fun unregisterTorchCallback() {
        val cb = torchCallback ?: return
        try {
            (context?.getSystemService(Context.CAMERA_SERVICE) as? CameraManager)
                ?.unregisterTorchCallback(cb)
        } catch (_: Exception) {}
        torchCallback = null
    }

    private fun applyToggleStyle(button: View, icon: ImageView, selected: Boolean) {
        if (_binding == null) return
        button.isSelected = selected
        button.refreshDrawableState()
        icon.imageTintList = ColorStateList.valueOf(
            if (selected) TOGGLE_ICON_ON else TOGGLE_ICON_OFF
        )
    }

    private fun updateQuickToggleStates() {
        val b = _binding ?: return
        val ctx = context ?: return
        try {
            applyToggleStyle(b.btnToggleFlashlight, b.ivToggleFlashlight, isTorchOn)
            applyToggleStyle(b.btnToggleWifi, b.ivToggleWifi, isWifiEnabled(ctx))
            applyToggleStyle(b.btnToggleData, b.ivToggleData, isMobileDataOn(ctx))
            applyToggleStyle(b.btnToggleBluetooth, b.ivToggleBluetooth, isBluetoothEnabled(ctx))
        } catch (_: Exception) {}
    }

    private fun isWifiEnabled(ctx: Context): Boolean {
        return try {
            (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)?.isWifiEnabled == true
        } catch (_: Exception) { globalSettingOn(ctx, Settings.Global.WIFI_ON) }
    }

    private fun isMobileDataOn(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                if (tm != null) return tm.isDataEnabled
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        return globalSettingOn(ctx, "mobile_data")
    }

    private fun isBluetoothEnabled(ctx: Context): Boolean {
        return try {
            (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true
        } catch (_: Exception) { globalSettingOn(ctx, Settings.Global.BLUETOOTH_ON) }
    }

    private fun globalSettingOn(ctx: Context, name: String): Boolean {
        return try { Settings.Global.getInt(ctx.contentResolver, name, 0) != 0 } catch (_: Exception) { false }
    }

    private fun openInternetPanelOrSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try { startActivity(Intent("android.settings.PANEL_INTERNET")); return } catch (_: Exception) {}
        }
        try { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)); return } catch (_: Exception) {}
        openSettings(Settings.ACTION_SETTINGS)
    }

    private fun redirectToInternet() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try { startActivity(Intent("android.settings.PANEL_INTERNET")); return } catch (_: Exception) {}
        }
        try { startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)); return } catch (_: Exception) {}
        openSettings(Settings.ACTION_SETTINGS)
    }

    private fun openBluetoothPanelOrSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try { startActivity(Intent("android.settings.PANEL_BLUETOOTH")); return } catch (_: Exception) {}
        }
        try { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); return } catch (_: Exception) {}
        openSettings(Settings.ACTION_SETTINGS)
    }

    private fun openSettings(action: String) {
        try { startActivity(Intent(action)) } catch (_: Exception) {}
    }

    private fun toggleFlashlight() {
        val b = _binding ?: return
        try {
            val cm = requireContext().getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            val cameraId = cm?.cameraIdList?.firstOrNull()
            if (cameraId != null) {
                isTorchOn = !isTorchOn
                cm.setTorchMode(cameraId, isTorchOn)
                applyToggleStyle(b.btnToggleFlashlight, b.ivToggleFlashlight, isTorchOn)
            }
        } catch (_: Exception) {
            isTorchOn = false
            applyToggleStyle(b.btnToggleFlashlight, b.ivToggleFlashlight, false)
            Toast.makeText(requireContext(), com.jaydippatel.liveweather.R.string.flashlight_not_available, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupDynamicFolderApps() {
        val ctx = context ?: return
        val b = _binding ?: return
        val groups = AppManager.getLibraryCategoryFolders(ctx)
        cachedApps = groups.flatMap { it.apps }.distinctBy { it.packageName }
        val existing = folderAdapter
        if (existing == null) {
            val adapter = FolderGridAdapter(
                onFolderClick = { openLibraryFolder(it) },
                onAppClick = { launchFolderApp(it) },
            )
            folderAdapter = adapter
            b.rvCategoryFolders.layoutManager = GridLayoutManager(ctx, 2)
            b.rvCategoryFolders.isNestedScrollingEnabled = false
            b.rvCategoryFolders.adapter = adapter
            adapter.submit(groups)
        } else {
            existing.submit(groups)
        }
    }

    private fun openLibraryFolder(group: AppCategoryGroup) {
        val act = activity ?: return
        AppFolderDialog(
            act,
            HomeScreenGridItem(
                title = group.categoryName,
                packageName = "folder_library_${group.categoryName}",
                type = ITEM_TYPE_FOLDER,
            ),
            group.apps,
            onItemClick = { launchFolderApp(it) },
            onRemoveAppFromFolder = {},
        ).show()
    }

    private fun launchFolderApp(app: AppItem) {
        val ctx = context ?: return
        if (app.packageName.startsWith("game_link_")) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/category/GAME"))
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                ctx.startActivity(intent)
            } catch (_: Exception) {}
            return
        }
        val launchIntent = ctx.packageManager.getLaunchIntentForPackage(app.packageName)
        if (launchIntent != null) {
            AppManager.launchApp(ctx, app.packageName)
        } else if (app.packageName.lowercase().contains("settings")) {
            AppManager.launchIntent(ctx, Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun setupNewsFeed() {
        val b = _binding ?: return
        newsAdapter = FeedCardAdapter()
        b.rvNewsFeed.layoutManager = LinearLayoutManager(requireContext())
        b.rvNewsFeed.adapter = newsAdapter
        b.btnNewsSource.setOnClickListener { showNewsSourcePicker() }
        newsCategoryChips().forEach { (chip, category) ->
            chip.setOnClickListener { selectNewsCategory(category) }
        }
        bindNewsFilters()
        loadNewsFeed()
    }

    private fun newsCategoryChips(): List<Pair<TextView, NewsCategory>> {
        val b = _binding ?: return emptyList()
        return listOf(
            b.chipNewsTech to NewsCategory.TECH,
            b.chipNewsSports to NewsCategory.SPORTS,
            b.chipNewsBusiness to NewsCategory.BUSINESS,
            b.chipNewsIndia to NewsCategory.INDIA,
        )
    }

    private fun selectNewsCategory(category: NewsCategory) {
        val ctx = context ?: return
        if (NewsPrefs.category(ctx) == category) return
        NewsPrefs.setCategory(ctx, category)
        bindNewsFilters()
        loadNewsFeed()
    }

    private fun bindNewsFilters() {
        val b = _binding ?: return
        val ctx = context ?: return
        val selected = NewsPrefs.category(ctx)
        newsCategoryChips().forEach { (chip, category) ->
            val on = category == selected
            chip.setBackgroundResource(
                if (on) R.drawable.bg_news_chip_selected else R.drawable.bg_news_chip
            )
            chip.setTextColor(if (on) 0xFFFFFFFF.toInt() else 0xFF111E2B.toInt())
        }
        b.tvNewsSourceName.text = NewsFeedProvider.selectedSource(ctx).name
    }

    private fun showNewsSourcePicker() {
        val b = _binding ?: return
        val ctx = context ?: return
        val category = NewsPrefs.category(ctx)
        val sources = NewsFeedProvider.sourcesFor(category)
        if (sources.isEmpty()) return
        val selectedId = NewsFeedProvider.selectedSource(ctx).id

        newsSourcePopup?.dismiss()
        val inflater = LayoutInflater.from(ctx)
        val popupBinding = PopupNewsSourceMenuBinding.inflate(inflater)
        val popup = PopupWindow(
            popupBinding.root,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        )
        popup.elevation = 16f
        popup.isOutsideTouchable = true
        popup.animationStyle = android.R.style.Animation_Dialog
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.setOnDismissListener { newsSourcePopup = null }
        newsSourcePopup = popup

        val primaryBlue = ContextCompat.getColor(ctx, R.color.primaryBlue)
        val textDark = ContextCompat.getColor(ctx, R.color.text_dark)
        sources.forEach { source ->
            val rowBinding = ItemNewsSourceOptionBinding.inflate(inflater, popupBinding.containerNewsSources, false)
            val isSelected = source.id == selectedId
            rowBinding.tvSourceName.text = source.name
            rowBinding.tvSourceName.setTextColor(if (isSelected) primaryBlue else textDark)
            rowBinding.ivSourceSelected.isVisible = isSelected
            rowBinding.root.setOnClickListener {
                popup.dismiss()
                if (!isSelected) {
                    NewsPrefs.setSourceId(ctx, category, source.id)
                    bindNewsFilters()
                    loadNewsFeed()
                }
            }
            popupBinding.containerNewsSources.addView(rowBinding.root)
        }

        val density = resources.displayMetrics.density
        popupBinding.root.measure(
            View.MeasureSpec.makeMeasureSpec((240 * density).toInt(), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupWidth = popupBinding.root.measuredWidth.coerceAtLeast((180 * density).toInt())
        popup.width = popupWidth
        popup.height = popupBinding.root.measuredHeight

        val xOffset = -(popupWidth - b.btnNewsSource.width).coerceAtLeast(0)
        val yOffset = (6 * density).toInt()
        popup.showAsDropDown(b.btnNewsSource, xOffset, yOffset)
    }

    private fun loadNewsFeed() {
        val b = _binding ?: return
        val ctx = context ?: return
        if (!::newsAdapter.isInitialized) return
        val source = NewsFeedProvider.selectedSource(ctx)
        b.tvNewsSourceName.text = source.name
        newsJob?.cancel()
        newsJob = viewLifecycleOwner.lifecycleScope.launch {
            val news = withContext(Dispatchers.IO) { NewsFeedProvider.loadNews(source) }
            if (_binding == null || !isAdded) return@launch
            newsAdapter.submit(news)
        }
    }

    private fun hideKeyboard() {
        val windowToken = view?.windowToken ?: _binding?.root?.windowToken ?: return
        val imm = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(windowToken, 0)
    }

    override fun onDestroyView() {
        newsSourcePopup?.dismiss()
        newsSourcePopup = null
        unregisterQuickSettingsReceiver()
        unregisterTorchCallback()
        newsJob?.cancel()
        PackageChangeReceiver.removeListener(packageChangeListener)
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TOGGLE_ICON_ON = 0xFFFFFFFF.toInt()
        private const val TOGGLE_ICON_OFF = 0xFF111E2B.toInt()
    }
}
