package com.jaydippatel.liveweather.calculatorModule.presentation.calculator

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.text.InputType
import android.text.Selection
import android.text.Spannable
import android.text.method.ArrowKeyMovementMethod
import android.util.AttributeSet
import android.util.TypedValue
import android.view.ActionMode
import android.view.Gravity
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.widget.HorizontalScrollView
import android.widget.TextView
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.widget.AppCompatEditText
import kotlin.math.ceil
import kotlin.math.max

/**
 * Text caret that can be tapped and moved.
 * The soft keyboard, selection highlight, drag handles, and Cut/Copy toolbar stay off.
 * The calculator keypad writes the expression.
 *
 * Short text stays large and right-aligned. When it no longer fits, the text drops one
 * step and this view grows with the expression so the parent can scroll to the caret.
 */
class CalculatorExpressionField @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.editTextStyle
) : AppCompatEditText(context, attrs, defStyleAttr) {

    var suppressSelectionCallback: Boolean = false
    var onCursorChanged: ((Int) -> Unit)? = null

    init {
        showSoftInputOnFocus = false
        isCursorVisible = true
        isLongClickable = false
        isSingleLine = true
        setHorizontallyScrolling(false)
        highlightColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO
        }
        customSelectionActionModeCallback = NoActionMode
        customInsertionActionModeCallback = NoActionMode
        movementMethod = CursorOnlyMovement
        setRawInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        outAttrs.inputType = InputType.TYPE_NULL
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        return null
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) return
        isCursorVisible = true
        hideSoftInput()
    }

    override fun onFocusChanged(focused: Boolean, direction: Int, previouslyFocusedRect: android.graphics.Rect?) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect)
        if (focused) hideSoftInput()
    }

    override fun performLongClick(): Boolean = true

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) return false
        return true
    }

    override fun startActionMode(callback: ActionMode.Callback): ActionMode? = null

    override fun startActionMode(callback: ActionMode.Callback, type: Int): ActionMode? = null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), heightMeasureSpec)
        val textWidth = ceil(paint.measureText(text?.toString().orEmpty())).toInt()
        val desired = textWidth + totalPaddingLeft + totalPaddingRight + caretPaddingPx()
        val viewport = viewportWidth()
        setMeasuredDimension(max(desired, viewport), measuredHeight)
    }

    /**
     * Keeps short expressions right-aligned at the large size.
     * Once they no longer fit, the text drops one step and the parent scrolls to the caret.
     */
    fun fitLongExpression() {
        val viewport = viewportWidth()
        if (viewport <= 0) return
        val content = text?.toString().orEmpty()
        val largePx = sp(LARGE_TEXT_SP)
        val compactPx = sp(COMPACT_TEXT_SP)
        val previousSize = paint.textSize
        paint.textSize = largePx
        val largeWidth = if (content.isEmpty()) 0f else paint.measureText(content)
        paint.textSize = previousSize
        val available = viewport - totalPaddingLeft - totalPaddingRight
        val target = if (largeWidth > available) compactPx else largePx
        if (kotlin.math.abs(textSize - target) > 0.5f) {
            setTextSize(TypedValue.COMPLEX_UNIT_PX, target)
        }
        val nextGravity = if (contentWidthPx() + caretPaddingPx() > viewport) {
            Gravity.START or Gravity.CENTER_VERTICAL
        } else {
            Gravity.END or Gravity.CENTER_VERTICAL
        }
        if (gravity != nextGravity) gravity = nextGravity
        requestLayout()
        post { scrollParentToCursor() }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0) post { scrollParentToCursor() }
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        if (selStart >= 0 && selEnd >= 0 && selStart != selEnd && !suppressSelectionCallback) {
            val caret = selEnd.coerceIn(0, length())
            suppressSelectionCallback = true
            setSelection(caret)
            suppressSelectionCallback = false
            onCursorChanged?.invoke(caret)
            return
        }
        super.onSelectionChanged(selStart, selEnd)
        if (suppressSelectionCallback || selStart < 0 || selStart != selEnd) return
        onCursorChanged?.invoke(selStart)
    }

    private fun scrollParentToCursor() {
        val scroller = parent as? HorizontalScrollView ?: return
        val maxScroll = (width - scroller.width).coerceAtLeast(0)
        if (maxScroll == 0) {
            scroller.scrollTo(0, 0)
            return
        }
        val content = text?.toString().orEmpty()
        val cursor = selectionStart.coerceIn(0, content.length)
        if (content.isEmpty() || cursor >= content.length) {
            scroller.scrollTo(maxScroll, 0)
            return
        }
        val textWidth = paint.measureText(content)
        val prefixWidth = if (cursor == 0) 0f else paint.measureText(content, 0, cursor)
        val startX = if (width > textWidth + totalPaddingLeft + totalPaddingRight) {
            width - totalPaddingRight - textWidth
        } else {
            totalPaddingLeft.toFloat()
        }
        val target = (startX + prefixWidth - scroller.width * 0.5f).toInt()
        scroller.scrollTo(target.coerceIn(0, maxScroll), 0)
    }

    private fun contentWidthPx(): Int = ceil(paint.measureText(text?.toString().orEmpty())).toInt()

    /** Just enough room for the caret. A larger pad left a blank gap after the last digit. */
    private fun caretPaddingPx(): Int = (4f * resources.displayMetrics.density).toInt()

    private fun viewportWidth(): Int {
        val scroller = parent as? HorizontalScrollView
        if (scroller != null && scroller.width > 0) return scroller.width
        val sidePadding = (48f * resources.displayMetrics.density).toInt()
        return (resources.displayMetrics.widthPixels - sidePadding).coerceAtLeast(0)
    }

    private fun sp(value: Float): Float {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)
    }

    private fun hideSoftInput() {
        val imm = context.getSystemService(InputMethodManager::class.java) ?: return
        imm.hideSoftInputFromWindow(windowToken, 0)
    }

    private object NoActionMode : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean = false
        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean = false
        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean = false
        override fun onDestroyActionMode(mode: ActionMode?) = Unit
    }

    /** Tap places the caret. Dragging does not select a range or show handles. */
    private object CursorOnlyMovement : ArrowKeyMovementMethod() {
        override fun canSelectArbitrarily(): Boolean = false

        override fun onTouchEvent(widget: TextView, buffer: Spannable, event: MotionEvent): Boolean {
            val layout = widget.layout ?: return false
            if (event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_DOWN) {
                return true
            }
            if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
            val x = event.x - widget.totalPaddingLeft + widget.scrollX
            val y = event.y - widget.totalPaddingTop + widget.scrollY
            val line = layout.getLineForVertical(y.toInt())
            val offset = layout.getOffsetForHorizontal(line, x).coerceIn(0, widget.length())
            Selection.setSelection(buffer, offset)
            return true
        }
    }

    private companion object {
        const val LARGE_TEXT_SP = 40f
        const val COMPACT_TEXT_SP = 30f
    }
}
