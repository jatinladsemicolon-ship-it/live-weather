package com.jaydippatel.liveweather.launcher.views

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.util.AttributeSet
import android.util.TypedValue
import android.view.DragEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.model.HomeScreenGridItem
import com.jaydippatel.liveweather.launcher.model.PackageDragPayload
import com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu
import com.jaydippatel.liveweather.launcher.util.DOCK_COLUMNS
import com.jaydippatel.liveweather.launcher.util.FolderPopupMenu
import com.jaydippatel.liveweather.launcher.util.GamesFolder
import com.jaydippatel.liveweather.launcher.util.PKG_APP_DRAWER_ACTION
import kotlin.math.abs

class HomeScreenGrid @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    var cols: Int = 5
        set(value) {
            field = value
            requestLayout()
        }

    var rows: Int = 4
        set(value) {
            field = value
            requestLayout()
        }

    var showLabels: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                updateItemStyles()
            }
        }

    var textSizeSp: Float = 12f
        set(value) {
            if (field != value) {
                field = value
                updateItemStyles()
            }
        }

    var iconSizeDp: Int = 48
        set(value) {
            if (field != value) {
                field = value
                updateItemStyles()
            }
        }

    var topReservedPx: Int = 0
        set(value) {
            val next = value.coerceAtLeast(0)
            if (field != next) {
                field = next
                requestLayout()
            }
        }

    var onItemClick: ((AppItem) -> Unit)? = null
    var onItemLongClick: ((AppItem, View, Boolean) -> Unit)? = null
    var onItemDropped: ((pkgName: String, col: Int, row: Int, isDocked: Boolean) -> Unit)? = null
    var onFolderClick: ((folderItem: HomeScreenGridItem, subItems: List<AppItem>) -> Unit)? = null
    var onFolderLongClick: ((folderItem: HomeScreenGridItem, View) -> Unit)? = null
    var onMergeAppsToFolder: ((draggedPkg: String, targetApp: AppItem, col: Int, row: Int, isDocked: Boolean) -> Unit)? = null
    var onAddAppToFolder: ((draggedPkg: String, folderId: Long) -> Unit)? = null
    var onSearchClick: (() -> Unit)? = null
    var onMicClick: (() -> Unit)? = null

    var onToolClick:((HomeTool)-> Unit)? = null
    var onSearchSettingsClick: (() -> Unit)? = null
    var onDrawerHintClick: (() -> Unit)? = null

    var lastDropPayload: PackageDragPayload? = null
        private set

    fun consumeDropPayload(): PackageDragPayload? {
        val payload = lastDropPayload
        lastDropPayload = null
        return payload
    }

    private val drawingArea = HomeScreenGridDrawingArea(context)
    private val dockBackground: View
    private val searchBar: View
    private val drawerHint: ImageView
    private var drawerHintAnimator: ObjectAnimator? = null
    private var blockedRect: Rect? = null
    var band: HomeScreenBandMetrics? = null
    val totalGridRows: Int get() = (band ?: currentBand(width.coerceAtLeast(1), height.coerceAtLeast(1))).totalRows

    fun setBlockedRect(rect: Rect?) {
        val next = rect?.takeIf { !it.isEmpty }?.let { Rect(it) }
        if (blockedRect == next) return
        blockedRect = next
        drawingArea.clearHighlight()
        requestLayout()
    }

    fun isCellBlocked(col: Int, row: Int, isDocked: Boolean): Boolean {
        if (isDocked) return false
        val metrics = band ?: currentBand(width.coerceAtLeast(1), height.coerceAtLeast(1))
        if (row < 0 || row >= metrics.totalRows || col < 0 || col >= cols) return true
        val blocked = blockedRect ?: return false
        val left = col * metrics.cellWidth
        val top = metrics.workspaceTop(row)
        val right = left + metrics.cellWidth
        val bottom = metrics.workspaceBottom(row)
        return Rect.intersects(blocked, Rect(left, top, right, bottom))
    }

    data class ItemHolder(
        val gridItem: GridItem,
        val view: View
    ) {
        val col: Int get() = gridItem.col
        val row: Int get() = gridItem.row
        val isDocked: Boolean get() = gridItem.isDocked
    }

    private val items = mutableListOf<ItemHolder>()

    init {
        clipChildren = true
        clipToPadding = true
        val inflater = LayoutInflater.from(context)
        drawingArea.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(drawingArea, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        dockBackground = View(context).apply {
            setBackgroundResource(R.drawable.bg_home_dock)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            isClickable = false
            isFocusable = false
        }
        addView(dockBackground)
        searchBar = inflater.inflate(R.layout.item_home_search_bar, this, false)
        addView(searchBar)
        drawerHint = ImageView(context).apply {
            setImageResource(R.drawable.ic_home_drawer_caret)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            isClickable = true
            isFocusable = true
            contentDescription = context.getString(R.string.app_drawer)
        }
        addView(drawerHint)
        wireChromeClicks()
        setupDragListener()
    }

    fun hasInteractiveViewAtScreen(rawX: Float, rawY: Float): Boolean {
        val loc = IntArray(2)
        fun hit(view: View?): Boolean {
            if (view == null || view.visibility != View.VISIBLE) return false
            view.getLocationOnScreen(loc)
            return rawX >= loc[0] && rawX < loc[0] + view.width &&
                rawY >= loc[1] && rawY < loc[1] + view.height
        }
        if (items.any { it.gridItem !is GridItem.Empty && hit(it.view) }) return true
        if (hit(searchBar) || hit(drawerHint)) return true
        return false
    }

    fun setSearchPlaceholder(text: CharSequence) {
        searchBar.findViewById<TextView>(R.id.tvSearchPlaceholder)?.text = text
    }

    private fun wireChromeClicks() {
        searchBar.setOnClickListener { onSearchClick?.invoke() }
        searchBar.findViewById<View>(R.id.btnGoogleMic)?.setOnClickListener {
            onMicClick?.invoke() ?: onSearchClick?.invoke()
        }
        searchBar.findViewById<View>(R.id.btnSearchSettings)?.setOnClickListener {
            onSearchSettingsClick?.invoke()
        }
        drawerHint.setOnClickListener { onDrawerHintClick?.invoke() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (windowVisibility == VISIBLE) {
            startDrawerHintAnimation()
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && isAttachedToWindow) {
            startDrawerHintAnimation()
        } else {
            stopDrawerHintAnimation()
        }
    }

    override fun onDetachedFromWindow() {
        stopDrawerHintAnimation()
        super.onDetachedFromWindow()
    }

    private fun startDrawerHintAnimation() {
        if (drawerHintAnimator?.isRunning == true) return
        val floatDistance = resources.getDimension(R.dimen._4sdp)
        drawerHintAnimator = ObjectAnimator.ofPropertyValuesHolder(
            drawerHint,
            PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, -floatDistance),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.78f, 1f)
        ).apply {
            duration = 1_100L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = PathInterpolator(0.42f, 0f, 0.58f, 1f)
            start()
        }
    }

    private fun stopDrawerHintAnimation() {
        drawerHintAnimator?.cancel()
        drawerHintAnimator = null
        drawerHint.translationY = 0f
        drawerHint.alpha = 1f
    }

    fun setGridItems(gridItems: List<GridItem>) {
        drawingArea.clearHighlight()
        val toRemove = mutableListOf<View>()
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (!isChromeView(child)) {
                toRemove.add(child)
            }
        }
        toRemove.forEach { removeView(it) }
        items.clear()

        val itemMap = mutableMapOf<Triple<Int, Int, Boolean>, GridItem>()
        for (gi in gridItems) {
            itemMap[Triple(gi.col, gi.row, gi.isDocked)] = gi
        }

        val totalR = (band ?: currentBand(width, height)).totalRows
        val fullGridItems = mutableListOf<GridItem>()
        for (c in 0 until DOCK_COLUMNS) {
            val key = Triple(c, 0, true)
            fullGridItems.add(itemMap[key] ?: GridItem.Empty(c, 0, isDocked = true))
        }
        for (r in 0 until totalR) {
            for (c in 0 until cols) {
                val key = Triple(c, r, false)
                fullGridItems.add(itemMap[key] ?: GridItem.Empty(c, r, isDocked = false))
            }
        }

        val inflater = LayoutInflater.from(context)
        for (gridItem in fullGridItems) {
            when (gridItem) {
                is GridItem.SingleApp -> {
                    val view = inflater.inflate(R.layout.item_app_icon, this, false)
                    bindAppItemView(view, gridItem.app, gridItem.isDocked)
                    addView(view)
                    items.add(ItemHolder(gridItem, view))
                }
                is GridItem.Folder -> {
                    val view = inflater.inflate(R.layout.item_home_folder, this, false)
                    bindFolderItemView(view, gridItem)
                    addView(view)
                    items.add(ItemHolder(gridItem, view))
                }
                is GridItem.Empty -> {
                    val view = View(context).apply {
                        isClickable = false
                        isFocusable = false
                    }
                    addView(view)
                    items.add(ItemHolder(gridItem, view))
                }
            }
        }
        dockBackground.bringToFront()
        items.forEach { it.view.bringToFront() }
        searchBar.bringToFront()
        drawerHint.bringToFront()
        updateItemStyles()
    }

    private fun isChromeView(child: View): Boolean {
        return child === drawingArea || child === dockBackground || child === searchBar || child === drawerHint
    }

    fun updateFolderTitle(folderId: Long, newTitle: String) {
        for (item in items) {
            val gi = item.gridItem
            if (gi is GridItem.Folder && gi.folderDbItem.id == folderId) {
                if (GamesFolder.isFolder(gi.folderDbItem)) return
                val cleanTitle = newTitle.ifBlank { "Folder" }
                gi.folderDbItem.title = cleanTitle
                val tvFolderLabel = item.view.findViewById<TextView>(R.id.tvFolderLabel)
                tvFolderLabel?.text = cleanTitle
                break
            }
        }
    }

    private fun updateItemStyles() {
        val density = resources.displayMetrics.density
        val iconPx = (iconSizeDp * density).toInt()
        for (item in items) {
            when (val gi = item.gridItem) {
                is GridItem.SingleApp -> {
                    val tvLabel = item.view.findViewById<TextView>(R.id.tvAppLabel)
                    val ivIcon = item.view.findViewById<ImageView>(R.id.ivAppIcon)
                    styleHomeAppItemView(item.view, tvLabel, ivIcon, gi.isDocked, iconPx)
                }
                is GridItem.Folder -> {
                    val tvFolderLabel = item.view.findViewById<TextView>(R.id.tvFolderLabel)
                    val flFolderPreview = item.view.findViewById<FrameLayout>(R.id.flFolderPreview)
                    tvFolderLabel?.isVisible = if (gi.isDocked) false else showLabels
                    tvFolderLabel?.includeFontPadding = false
                    tvFolderLabel?.isSingleLine = true
                    tvFolderLabel?.maxLines = 1
                    tvFolderLabel?.ellipsize = android.text.TextUtils.TruncateAt.END
                    tvFolderLabel?.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                    flFolderPreview?.let { applyIconSize(it, iconPx) }
                }
                is GridItem.Empty -> {
                }
            }
        }
        requestLayout()
    }

    private fun styleHomeAppItemView(
        itemView: View,
        tvLabel: TextView?,
        ivIcon: ImageView?,
        isDocked: Boolean,
        iconPx: Int
    ) {
        val pad4 = resources.getDimensionPixelSize(R.dimen._4sdp)
        val pad2 = resources.getDimensionPixelSize(R.dimen._2sdp)
        itemView.setPadding(pad4, pad4, pad4, pad4)
        tvLabel?.apply {
            isVisible = if (isDocked) false else showLabels
            includeFontPadding = false
            isSingleLine = true
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            setShadowLayer(2f, 0f, 1f, 0x99000000.toInt())
            (layoutParams as? MarginLayoutParams)?.let { lp ->
                if (lp.topMargin != pad2) {
                    lp.topMargin = pad2
                    layoutParams = lp
                }
            }
        }
        ivIcon?.let { applyIconSize(it, iconPx) }
    }

    private fun applyIconSize(view: View, iconPx: Int) {
        val lp = view.layoutParams ?: return
        if (lp.width != iconPx || lp.height != iconPx) {
            lp.width = iconPx
            lp.height = iconPx
            view.layoutParams = lp
        }
    }

    private fun bindAppItemView(view: View, app: AppItem, isDocked: Boolean) {
        val ivIcon = view.findViewById<ImageView>(R.id.ivAppIcon)
        val tvLabel = view.findViewById<TextView>(R.id.tvAppLabel)

        val density = resources.displayMetrics.density
        val iconPx = (iconSizeDp * density).toInt()
        tvLabel.text = app.label
        styleHomeAppItemView(view, tvLabel, ivIcon, isDocked, iconPx)
        ivIcon.setImageDrawable(app.icon)

        if (app.packageName == PKG_APP_DRAWER_ACTION) {
            view.setOnClickListener { onItemClick?.invoke(app) }
            view.setOnLongClickListener {
                isDragOrLongPressActive = true
                true
            }
            return
        }

        var startX = 0f
        var startY = 0f
        var isLongPressed = false
        var isDragStarted = false
        val dragThresholdPx = 12f * density

        view.setOnTouchListener { v, event ->
            if (isDocked) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    isLongPressed = false
                    isDragStarted = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isLongPressed && !isDragStarted) {
                        val dx = abs(event.x - startX)
                        val dy = abs(event.y - startY)
                        if (dx > dragThresholdPx || dy > dragThresholdPx) {
                            isDragStarted = true
                            AppIconPopupMenu.dismissCurrent()
                            FolderPopupMenu.dismissCurrent()
                            startPackageDrag(
                                v,
                                app.packageName,
                                PackageDragPayload.SOURCE_HOME_SCREEN
                            )
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!isDragStarted) {
                        isDragOrLongPressActive = false
                    }
                    isLongPressed = false
                    isDragStarted = false
                }
            }
            false
        }

        view.setOnClickListener {
            if (AppIconPopupMenu.consumeTapIfShowingOrRecent()) return@setOnClickListener
            onItemClick?.invoke(app)
        }
        view.setOnLongClickListener { v ->
            isLongPressed = true
            isDragOrLongPressActive = true
            v.parent?.requestDisallowInterceptTouchEvent(true)
            try {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            } catch (_: Exception) {
            }
            onItemLongClick?.invoke(app, v, isDocked)
                ?: AppIconPopupMenu.show(v, app, isHomeScreen = true, isDocked = isDocked)
            true
        }
    }

    private fun bindFolderItemView(view: View, folder: GridItem.Folder) {
        val tvFolderLabel = view.findViewById<TextView>(R.id.tvFolderLabel)
        val flFolderPreview = view.findViewById<FrameLayout>(R.id.flFolderPreview)
        val subIcons = listOf(
            view.findViewById<ImageView>(R.id.ivSubIcon1),
            view.findViewById<ImageView>(R.id.ivSubIcon2),
            view.findViewById<ImageView>(R.id.ivSubIcon3),
            view.findViewById<ImageView>(R.id.ivSubIcon4)
        )

        tvFolderLabel.text = folder.folderDbItem.title.ifBlank { context.getString(com.jaydippatel.liveweather.R.string.folder) }
        tvFolderLabel.isVisible = if (folder.isDocked) false else showLabels
        tvFolderLabel.includeFontPadding = false
        tvFolderLabel.isSingleLine = true
        tvFolderLabel.maxLines = 1
        tvFolderLabel.ellipsize = android.text.TextUtils.TruncateAt.END
        tvFolderLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)

        val density = resources.displayMetrics.density
        flFolderPreview?.let { applyIconSize(it, (iconSizeDp * density).toInt()) }

        subIcons.forEachIndexed { i, iv ->
            if (i < folder.subItems.size) {
                iv?.setImageDrawable(folder.subItems[i].icon)
                iv?.isVisible = true
            } else {
                iv?.setImageDrawable(null)
                iv?.isVisible = false
            }
        }

        var startX = 0f
        var startY = 0f
        var isLongPressed = false
        var isDragStarted = false
        val dragThresholdPx = 12f * density

        view.setOnTouchListener { v, event ->
            if (folder.isDocked) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    isLongPressed = false
                    isDragStarted = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isLongPressed && !isDragStarted) {
                        val dx = abs(event.x - startX)
                        val dy = abs(event.y - startY)
                        if (dx > dragThresholdPx || dy > dragThresholdPx) {
                            isDragStarted = true
                            AppIconPopupMenu.dismissCurrent()
                            FolderPopupMenu.dismissCurrent()
                            val pkg = folder.folderDbItem.packageName
                            if (pkg.isNotBlank()) {
                                startPackageDrag(
                                    v,
                                    pkg,
                                    PackageDragPayload.SOURCE_HOME_FOLDER
                                )
                            }
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!isDragStarted) {
                        isDragOrLongPressActive = false
                    }
                    isLongPressed = false
                    isDragStarted = false
                }
            }
            false
        }

        view.setOnClickListener {
            if (AppIconPopupMenu.consumeTapIfShowingOrRecent()) return@setOnClickListener
            onFolderClick?.invoke(folder.folderDbItem, folder.subItems)
        }
        view.setOnLongClickListener { v ->
            isLongPressed = true
            isDragOrLongPressActive = true
            v.parent?.requestDisallowInterceptTouchEvent(true)
            try {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            } catch (_: Exception) {
            }
            onFolderLongClick?.invoke(folder.folderDbItem, v)
            true
        }
    }

    private fun currentBand(widthPx: Int, heightPx: Int): HomeScreenBandMetrics {
        val computed = HomeScreenBandMetrics(
            context = context,
            width = widthPx,
            height = heightPx,
            cols = cols,
            rows = rows,
            showLabels = showLabels,
            textSizeSp = textSizeSp,
            iconSizeDp = iconSizeDp,
            topReservedPx = topReservedPx,
            bottomReservedPx = paddingBottom
        )
        band = computed
        drawingArea.metrics = computed
        return computed
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        if (width <= 0 || height <= 0) {
            setMeasuredDimension(width.coerceAtLeast(0), height.coerceAtLeast(0))
            return
        }
        val metrics = currentBand(width, height)

        drawingArea.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        )
        dockBackground.measure(
            MeasureSpec.makeMeasureSpec(metrics.dockInnerWidth.coerceAtLeast(0), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(metrics.dockHeight, MeasureSpec.EXACTLY)
        )
        searchBar.measure(
            MeasureSpec.makeMeasureSpec(
                (width - metrics.searchHMargin * 2).coerceAtLeast(0),
                MeasureSpec.EXACTLY
            ),
            MeasureSpec.makeMeasureSpec(metrics.searchHeight, MeasureSpec.EXACTLY)
        )
        val arrowHitWidth = resources.getDimensionPixelSize(R.dimen._48sdp)
        drawerHint.measure(
            MeasureSpec.makeMeasureSpec(arrowHitWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(metrics.arrowHeight, MeasureSpec.EXACTLY)
        )

        for (item in items) {
            val w = (if (item.isDocked) metrics.dockCellWidth else metrics.cellWidth).coerceAtLeast(1)
            val h = (if (item.isDocked) {
                (metrics.dockHeight - metrics.dockItemInset * 2)
            } else {
                metrics.rowHeight
            }).coerceAtLeast(1)
            item.view.measure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
            )
        }
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        if (width <= 0 || height <= 0) return
        val metrics = currentBand(width, height)

        drawingArea.layout(0, 0, width, height)

        dockBackground.layout(
            metrics.dockHMargin,
            metrics.dockTop,
            metrics.dockHMargin + dockBackground.measuredWidth,
            metrics.dockTop + dockBackground.measuredHeight
        )

        val searchLeft = metrics.searchHMargin
        searchBar.layout(
            searchLeft,
            metrics.searchTop.coerceAtLeast(0),
            searchLeft + searchBar.measuredWidth,
            metrics.searchTop.coerceAtLeast(0) + searchBar.measuredHeight
        )

        val arrowLeft = (width - drawerHint.measuredWidth) / 2
        val arrowTop = metrics.arrowTop + (metrics.arrowHeight - drawerHint.measuredHeight) / 2
        drawerHint.layout(
            arrowLeft,
            arrowTop.coerceAtLeast(0),
            arrowLeft + drawerHint.measuredWidth,
            (arrowTop + drawerHint.measuredHeight).coerceAtLeast(0)
        )

        for (item in items) {
            if (item.isDocked) {
                val left = metrics.dockHMargin + item.col * metrics.dockCellWidth
                item.view.layout(
                    left,
                    metrics.dockTop + metrics.dockItemInset,
                    left + metrics.dockCellWidth,
                    metrics.dockBottom - metrics.dockItemInset
                )
            } else {
                val left = item.col * metrics.cellWidth
                val top = metrics.workspaceTop(item.row).coerceAtLeast(metrics.workspaceCeiling)
                item.view.layout(
                    left,
                    top,
                    left + metrics.cellWidth,
                    top + metrics.rowHeight
                )
            }
        }
    }

    private fun resolveDropCell(x: Float, y: Float): Triple<Int, Int, Boolean> {
        val metrics = band ?: currentBand(width, height)
        return metrics.resolveCell(x, y)
    }

    private fun setupDragListener() {
        setOnDragListener { _, event ->
            val payload = PackageDragPayload.fromDragEvent(event)
            val pkgName = payload?.packageName.orEmpty()

            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> payload != null && pkgName.isNotBlank()
                DragEvent.ACTION_DRAG_ENTERED -> true
                DragEvent.ACTION_DRAG_LOCATION -> {
                    val metrics = band ?: currentBand(width.coerceAtLeast(1), height.coerceAtLeast(1))
                    val (col, row, isDocked) = resolveDropCell(event.x, event.y)
                    val isFolderDrag = payload?.sourceType == PackageDragPayload.SOURCE_HOME_FOLDER
                    val occupied = items.any {
                        it.col == col && it.row == row && it.isDocked == isDocked && it.gridItem !is GridItem.Empty
                    }
                    val isBlockedTarget = !isDocked &&
                        (event.y < metrics.workspaceCeiling || isCellBlocked(col, row, isDocked))
                    if (isBlockedTarget || (isFolderDrag && (isDocked || occupied))) {
                        drawingArea.clearHighlight()
                    } else {
                        drawingArea.setHighlightCell(col, row, isDocked)
                    }
                    true
                }
                DragEvent.ACTION_DRAG_EXITED -> {
                    drawingArea.clearHighlight()
                    true
                }
                DragEvent.ACTION_DROP -> {
                    drawingArea.clearHighlight()
                    drawingArea.post { drawingArea.clearHighlight() }
                    if (payload != null && pkgName.isNotBlank()) {
                        val metrics = band ?: currentBand(width.coerceAtLeast(1), height.coerceAtLeast(1))
                        val (col, row, isDocked) = resolveDropCell(event.x, event.y)
                        val isBlockedTarget = !isDocked &&
                            (event.y < metrics.workspaceCeiling || isCellBlocked(col, row, isDocked))
                        if (isBlockedTarget) {
                            lastDropPayload = null
                            requestLayout()
                            return@setOnDragListener false
                        }
                        lastDropPayload = payload
                        val isFolderDrag =
                            payload.sourceType == PackageDragPayload.SOURCE_HOME_FOLDER
                        val existing = items.find { it.col == col && it.row == row && it.isDocked == isDocked }
                        if (isFolderDrag && isDocked) {
                            lastDropPayload = null
                            requestLayout()
                        } else if (existing != null && existing.gridItem !is GridItem.Empty) {
                            when (val gi = existing.gridItem) {
                                is GridItem.SingleApp -> {
                                    if (!isFolderDrag && gi.app.packageName != pkgName && !isDocked) {
                                        onMergeAppsToFolder?.invoke(pkgName, gi.app, col, row, isDocked)
                                    } else {
                                        lastDropPayload = null
                                        requestLayout()
                                    }
                                }
                                is GridItem.Folder -> {
                                    val folderId = gi.folderDbItem.id
                                    if (!isFolderDrag &&
                                        gi.folderDbItem.packageName != pkgName &&
                                        folderId != null &&
                                        !isDocked &&
                                        !GamesFolder.isFolder(gi.folderDbItem)
                                    ) {
                                        onAddAppToFolder?.invoke(pkgName, folderId)
                                    } else {
                                        lastDropPayload = null
                                        requestLayout()
                                    }
                                }
                                is GridItem.Empty -> {
                                    onItemDropped?.invoke(pkgName, col, row, isDocked)
                                }
                            }
                        } else {
                            onItemDropped?.invoke(pkgName, col, row, isDocked)
                        }
                    }
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    isDragOrLongPressActive = false
                    drawingArea.clearHighlight()
                    drawingArea.post { drawingArea.clearHighlight() }
                    if (!event.result) {
                        lastDropPayload = null
                    }
                    true
                }
                else -> false
            }
        }
    }

    companion object {
        @Volatile
        var isDragOrLongPressActive: Boolean = false

        fun startPackageDrag(
            view: View,
            packageName: String,
            sourceType: String = PackageDragPayload.SOURCE_ALL_APPS,
            sourceFolderId: Long? = null
        ): Boolean {
            if (packageName.isBlank()) return false
            return try {
                isDragOrLongPressActive = true
                view.parent?.requestDisallowInterceptTouchEvent(true)
                val payload = PackageDragPayload(packageName, sourceType, sourceFolderId)
                val clipData = PackageDragPayload.toClipData(payload)
                val shadow = DragShadowBuilder(view)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    view.startDragAndDrop(clipData, shadow, payload, 0)
                } else {
                    @Suppress("DEPRECATION")
                    view.startDrag(clipData, shadow, payload, 0)
                }
            } catch (_: Exception) {
                false
            }
        }
    }

}
