package com.jaydippatel.liveweather.launcher.adapter

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.model.PackageDragPayload
import com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu
import com.jaydippatel.liveweather.launcher.util.AppManager

/**
 * Grid adapter for app icons in the app drawer.
 * Phase 3: Minimal stub — drag-and-drop and popup menu wiring deferred to Phase 5.
 */
class IconGridAdapter(
    private var apps: List<AppItem>,
    private var highlightedSectionKey: String? = null,
    private val lightTheme: Boolean = false,
    private var iconSizePx: Int? = null,
    private var textSizeSp: Float? = null,
    private var showLabels: Boolean = true,
    private var itemWidthPx: Int? = null,
    @LayoutRes private val iconRes: Int = R.layout.item_app_icon,
    private val labelMaxLines: Int = 1,
    private val onItemClick: ((AppItem) -> Unit)? = null,
    private val onItemLongClick: ((AppItem, View) -> Unit)? = null
) : RecyclerView.Adapter<IconGridAdapter.ViewHolder>() {

    fun setHighlightedSectionKey(key: String?) {
        if (highlightedSectionKey == key) return
        highlightedSectionKey = key
        if (apps.isNotEmpty()) {
            notifyItemRangeChanged(0, apps.size, PAYLOAD_HIGHLIGHT)
        }
    }

    fun updateData(
        newApps: List<AppItem>,
        showLabels: Boolean = this.showLabels,
        textSizeSp: Float? = this.textSizeSp,
        iconSizePx: Int? = this.iconSizePx,
        itemWidthPx: Int? = this.itemWidthPx
    ) {
        this.apps = newApps
        this.showLabels = showLabels
        this.textSizeSp = textSizeSp
        this.iconSizePx = iconSizePx
        this.itemWidthPx = itemWidthPx
        notifyDataSetChanged()
    }

    class ViewHolder(
        parent: ViewGroup,
        @LayoutRes iconRes: Int,
        lightTheme: Boolean
    ) : RecyclerView.ViewHolder(
        LayoutInflater.from(parent.context).inflate(
            iconRes,
            parent,
            false
        )
    ) {
        val ivAppIcon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        val tvAppLabel: TextView = itemView.findViewById(R.id.tvAppLabel)
    }

    var isDraggingOrLongPressed: Boolean = false
        private set

    fun clearLongPressState() {
        isDraggingOrLongPressed = false
    }

    var startDragFromItem: Boolean = true
    var dragSourceType: String = PackageDragPayload.SOURCE_ALL_APPS
    var dragSourceFolderId: Long? = null
    var onDragStarted: (() -> Unit)? = null
    var onItemDragStarted: ((AppItem) -> Unit)? = null
    var onItemDragStartedWithView: ((AppItem, View) -> Unit)? = null
    var onLongPressWithoutDrag: ((AppItem) -> Unit)? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(parent, iconRes, lightTheme)
    }

    override fun onBindViewHolder(
        holder: ViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_HIGHLIGHT)) {
            val app = apps.getOrNull(position) ?: return
            applyHighlightAlpha(holder.itemView, app.label)
            return
        }
        itemWidthPx?.let { width ->
            val params = holder.itemView.layoutParams
            if (params != null && params.width != width) {
                params.width = width
                holder.itemView.layoutParams = params
            }
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = apps.getOrNull(position) ?: return
        applyHighlightAlpha(holder.itemView, app.label)
        holder.tvAppLabel.text = app.label
        if (lightTheme) {
            holder.tvAppLabel.setTextColor(0xFFFFFFFF.toInt())
            holder.tvAppLabel.setShadowLayer(3f, 0f, 1f, 0xCC000000.toInt())
        }
        holder.ivAppIcon.setImageDrawable(app.icon)
        iconSizePx?.let { size ->
            val params = holder.ivAppIcon.layoutParams
            params.width = size
            params.height = size
            holder.ivAppIcon.layoutParams = params
        }
        textSizeSp?.let { holder.tvAppLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, it) }
        holder.tvAppLabel.maxLines = labelMaxLines.coerceAtLeast(1)
        holder.tvAppLabel.isVisible = showLabels

        var startX = 0f
        var startY = 0f
        var isLongPressed = false
        var isDragStarted = false
        val density = holder.itemView.resources.displayMetrics.density
        val dragThresholdPx = 10f * density

        holder.itemView.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    isLongPressed = false
                    isDragStarted = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isLongPressed && !isDragStarted) {
                        val dx = kotlin.math.abs(event.x - startX)
                        val dy = kotlin.math.abs(event.y - startY)
                        if (dx > dragThresholdPx || dy > dragThresholdPx) {
                            isDragStarted = true
                            onItemDragStartedWithView?.invoke(app, v) ?: onItemDragStarted?.invoke(app)
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isLongPressed = false
                    isDragStarted = false
                }
            }
            false
        }

        holder.itemView.setOnClickListener {
            if (AppIconPopupMenu.consumeTapIfShowingOrRecent()) return@setOnClickListener
            val act = holder.itemView.context.findActivity()
            if (act != null) {
                onItemClick?.invoke(app) ?: AppManager.launchApp(act, app.packageName)
            } else {
                onItemClick?.invoke(app)
            }
        }
        holder.itemView.setOnLongClickListener { view ->
            isLongPressed = true
            isDraggingOrLongPressed = true
            view.parent?.requestDisallowInterceptTouchEvent(true)
            (view.parent as? RecyclerView)?.stopScroll()
            try {
                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            } catch (_: Exception) {}
            onItemLongClick?.invoke(app, view)
            true
        }
    }

    override fun getItemCount(): Int = apps.size

    private fun applyHighlightAlpha(view: View, label: String) {
        val key = highlightedSectionKey
        val matches = key == null || sectionKeyFor(label) == key
        view.alpha = if (matches) 1f else 0.25f
    }

    private fun sectionKeyFor(label: String): String {
        val first = label.trimStart().firstOrNull()?.uppercaseChar() ?: return "#"
        return if (first in 'A'..'Z') first.toString() else "#"
    }

    companion object {
        private const val PAYLOAD_HIGHLIGHT = "payload_highlight"
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
