package com.jaydippatel.liveweather.launcher.dialogs

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.WindowManager
import androidx.recyclerview.widget.GridLayoutManager
import com.jaydippatel.liveweather.launcher.adapter.IconGridAdapter
import com.jaydippatel.liveweather.databinding.DialogGamesFolderFullscreenBinding
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.util.GamesFolder
import com.jaydippatel.liveweather.R

class GameAppsDialog(
    private val activity: Activity,
    @Suppress("UNUSED_PARAMETER") subItems: List<AppItem> = emptyList()
) {
    private val dialog: AlertDialog

    init {
        val binding = DialogGamesFolderFullscreenBinding.inflate(LayoutInflater.from(activity))
        binding.root.clipToOutline = true
        binding.tvDialogTitle.setTextColor(0xFFFFFFFF.toInt())
        binding.tvDialogTitle.text = activity.getString(R.string.folder_cat_games)

        val games = GamesFolder.appItems(activity)
        binding.rvGamesGrid.layoutManager = GridLayoutManager(activity, 3)
        binding.rvGamesGrid.adapter = IconGridAdapter(
            apps = games,
            lightTheme = true,
            labelMaxLines = 1,
            textSizeSp = 11f,
            onItemClick = {
                dialog.dismiss()
                runCatching {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/category/GAME")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    activity.startActivity(intent)
                }
            },
            onItemLongClick = { _, _ -> }
        ).apply {
            startDragFromItem = false
            onLongPressWithoutDrag = null
        }

        val maxGridHeight = (activity.resources.displayMetrics.heightPixels * 0.52f).toInt()
        binding.scrollGames.post {
            if (binding.scrollGames.height > maxGridHeight) {
                binding.scrollGames.layoutParams = binding.scrollGames.layoutParams.apply {
                    height = maxGridHeight
                }
                binding.scrollGames.requestLayout()
            }
        }

        dialog = AlertDialog.Builder(activity, android.R.style.Theme_Material_Light_Dialog)
            .setView(binding.root)
            .create()
        dialog.setCanceledOnTouchOutside(true)
        dialog.setOnShowListener {
            styleFolderWindow()
        }
    }

    fun show() {
        dialog.show()
    }

    private fun styleFolderWindow() {
        val window = dialog.window ?: return
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setDimAmount(0.28f)
        val width = (activity.resources.displayMetrics.widthPixels * 0.82f).toInt()
        window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = 32
                }
                window.setBackgroundBlurRadius(40)
            } catch (_: Exception) {
            }
        }
    }
}
