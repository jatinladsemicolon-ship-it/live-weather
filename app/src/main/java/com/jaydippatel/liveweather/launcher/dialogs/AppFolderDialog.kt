package com.jaydippatel.liveweather.launcher.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.GridLayoutManager
import com.jaydippatel.liveweather.launcher.adapter.IconGridAdapter
import com.jaydippatel.liveweather.databinding.DialogHomeFolderBinding
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.model.HomeScreenGridItem
import com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu

/**
 * Bottom sheet dialog showing apps in a folder.
 * Used by both DesktopPageFragment (home screen folders) and AppFolderFragment (library folders).
 */
class AppFolderDialog(
    private val activity: Activity,
    private val folder: HomeScreenGridItem,
    private val apps: List<AppItem>,
    private val onItemClick: (AppItem) -> Unit,
    private val onRemoveAppFromFolder: (AppItem) -> Unit,
    private val onFolderTitleChanged: ((newTitle: String) -> Unit)? = null
) : Dialog(activity, android.R.style.Theme_Material_Light_Dialog) {

    private lateinit var binding: DialogHomeFolderBinding
    private var lastSavedTitle: String = folder.title
    private var popupDismissedAtMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        binding = DialogHomeFolderBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setCanceledOnTouchOutside(true)

        window?.apply {
            val density = activity.resources.displayMetrics.density
            val screenWidth = activity.resources.displayMetrics.widthPixels
            val maxWidth = (420 * density).toInt()
            setLayout(
                minOf((screenWidth * 0.90f).toInt(), maxWidth),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.68f)
            setWindowAnimations(android.R.style.Animation_Dialog)
            WindowCompat.setDecorFitsSystemWindows(this, false)
            @Suppress("DEPRECATION")
            statusBarColor = Color.TRANSPARENT
            @Suppress("DEPRECATION")
            navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isNavigationBarContrastEnforced = false
            }
        }

        binding.tvFolderTitle.setText(folder.title)

        fun saveTitleAndHideKeyboard() {
            val rawTitle = binding.tvFolderTitle.text?.toString()?.trim().orEmpty()
            val newTitle = rawTitle.ifBlank { "Folder" }
            if (newTitle != lastSavedTitle) {
                lastSavedTitle = newTitle
                onFolderTitleChanged?.invoke(newTitle)
            }
            binding.tvFolderTitle.clearFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(binding.tvFolderTitle.windowToken, 0)
        }

        binding.tvFolderTitle.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_NULL) {
                saveTitleAndHideKeyboard()
                true
            } else {
                false
            }
        }

        setOnDismissListener {
            AppIconPopupMenu.dismissCurrent()
            saveTitleAndHideKeyboard()
        }

        val folderApps = apps.toMutableList()
        lateinit var folderAdapter: IconGridAdapter

        fun removeAppFromOpenFolder(app: AppItem) {
            val removed = folderApps.removeAll { it.packageName == app.packageName }
            if (!removed) return
            folderAdapter.updateData(folderApps)
            onRemoveAppFromFolder(app)
            if (folderApps.size < 2) {
                dismiss()
            }
        }

        folderAdapter = IconGridAdapter(
            apps = folderApps,
            lightTheme = false,
            showLabels = true,
            onItemClick = { app ->
                onItemClick(app)
                dismiss()
            },
            onItemLongClick = { app, anchor ->
                AppIconPopupMenu.show(
                    anchor = anchor,
                    app = app,
                    isHomeScreen = true,
                    onHomeStateChanged = {
                        removeAppFromOpenFolder(app)
                    },
                    onDismiss = {
                        popupDismissedAtMs = SystemClock.uptimeMillis()
                        folderAdapter.clearLongPressState()
                    }
                )
            }
        )

        binding.rvFolderApps.layoutManager = GridLayoutManager(context, 4)
        binding.rvFolderApps.adapter = folderAdapter
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val action = ev.actionMasked
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_OUTSIDE) {
            if (AppIconPopupMenu.isShowing()) {
                AppIconPopupMenu.dismissCurrent()
                popupDismissedAtMs = SystemClock.uptimeMillis()
                return true
            }
            if (popupDismissedAtMs > 0L && (SystemClock.uptimeMillis() - popupDismissedAtMs) < 250L) {
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
