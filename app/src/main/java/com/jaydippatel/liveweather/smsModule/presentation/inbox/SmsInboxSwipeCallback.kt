package com.jaydippatel.liveweather.smsModule.presentation.inbox

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R

class SmsInboxSwipeCallback(
    context: Context,
    private val isSelectionMode: () -> Boolean,
    private val getItemAt: (Int) -> SmsConversationUiModel?,
    private val onSwipeRightOptions: (View, SmsConversationUiModel) -> Unit,
    private val onSwipeLeftDelete: (SmsConversationUiModel) -> Unit
) : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {

    private val backgroundPaint = Paint().apply {
        color = ContextCompat.getColor(context, R.color.sms_primary)
    }
    private val editIcon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_sms_swipe_edit)
    private val deleteIcon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_sms_delete_outline)
        ?.mutate()
        ?.also { DrawableCompat.setTint(it, ContextCompat.getColor(context, R.color.white)) }

    private val density = context.resources.displayMetrics.density
    private val iconSizePx = (24 * density).toInt()
    private val maxSwipePx = 84f * density
    private val triggerThresholdPx = 56f * density
    private val iconMarginPx = ((maxSwipePx - iconSizePx) / 2f).toInt()

    private var activeHolder: RecyclerView.ViewHolder? = null
    private var pendingDirection: Int = 0

    override fun getSwipeDirs(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder
    ): Int {
        if (isSelectionMode()) return 0
        return super.getSwipeDirs(recyclerView, viewHolder)
    }

    override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder): Float = Float.MAX_VALUE

    override fun getSwipeEscapeVelocity(defaultValue: Float): Float = Float.MAX_VALUE

    override fun onMove(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        target: RecyclerView.ViewHolder
    ): Boolean = false

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

    override fun onChildDraw(
        c: Canvas,
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        dX: Float,
        dY: Float,
        actionState: Int,
        isCurrentlyActive: Boolean
    ) {
        if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
            if (isCurrentlyActive) {
                activeHolder = viewHolder
                pendingDirection = when {
                    dX >= triggerThresholdPx -> ItemTouchHelper.RIGHT
                    dX <= -triggerThresholdPx -> ItemTouchHelper.LEFT
                    else -> 0
                }
            } else if (activeHolder === viewHolder && pendingDirection != 0) {
                val direction = pendingDirection
                pendingDirection = 0
                activeHolder = null
                val position = viewHolder.bindingAdapterPosition
                val item = if (position != RecyclerView.NO_POSITION) getItemAt(position) else null
                if (item != null) {
                    when (direction) {
                        ItemTouchHelper.RIGHT -> onSwipeRightOptions(viewHolder.itemView, item)
                        ItemTouchHelper.LEFT -> onSwipeLeftDelete(item)
                    }
                }
            }
        }

        val itemView = viewHolder.itemView
        val clampedDx = dX.coerceIn(-maxSwipePx, maxSwipePx)

        if (clampedDx > 0f) {
            c.drawRect(
                itemView.left.toFloat(),
                itemView.top.toFloat(),
                itemView.left + clampedDx,
                itemView.bottom.toFloat(),
                backgroundPaint
            )
            drawIcon(c, editIcon, itemView, isLeft = true)
        } else if (clampedDx < 0f) {
            c.drawRect(
                itemView.right + clampedDx,
                itemView.top.toFloat(),
                itemView.right.toFloat(),
                itemView.bottom.toFloat(),
                backgroundPaint
            )
            drawIcon(c, deleteIcon, itemView, isLeft = false)
        }
        super.onChildDraw(c, recyclerView, viewHolder, clampedDx, dY, actionState, isCurrentlyActive)
    }

    override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
        super.clearView(recyclerView, viewHolder)
        if (activeHolder === viewHolder) {
            activeHolder = null
            pendingDirection = 0
        }
        viewHolder.itemView.translationX = 0f
    }

    private fun drawIcon(canvas: Canvas, icon: Drawable?, itemView: View, isLeft: Boolean) {
        if (icon == null) return
        val top = itemView.top + (itemView.height - iconSizePx) / 2
        val bottom = top + iconSizePx
        val left = if (isLeft) {
            itemView.left + iconMarginPx
        } else {
            itemView.right - iconMarginPx - iconSizePx
        }
        val right = left + iconSizePx
        icon.setBounds(left, top, right, bottom)
        icon.draw(canvas)
    }
}
