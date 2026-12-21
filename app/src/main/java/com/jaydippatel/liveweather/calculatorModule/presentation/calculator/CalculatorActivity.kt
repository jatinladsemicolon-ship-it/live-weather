package com.jaydippatel.liveweather.calculatorModule.presentation.calculator

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.transition.Fade
import android.transition.TransitionManager
import android.text.Editable
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.SoundEffectConstants
import android.view.View
import android.widget.CompoundButton
import android.widget.Switch
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.calculatorModule.presentation.history.HistoryActivity
import com.jaydippatel.liveweather.calculatorModule.presentation.viewmodel.CalculatorViewModel
import com.jaydippatel.liveweather.databinding.ActivityCalculatorBinding
import com.jaydippatel.liveweather.launcher.util.applySystemBarPadding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CalculatorActivity : BaseActivity<ActivityCalculatorBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCalculatorBinding
        get() = ActivityCalculatorBinding::inflate

    private val viewModel: CalculatorViewModel by viewModels()
    private val operatorColors = Regex("[+×÷\\-%^]")
    private var lastKeypadMode: KeypadMode? = null
    private val historyLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val expression = result.data?.getStringExtra(HistoryActivity.EXTRA_EXPRESSION) ?: return@registerForActivityResult
        val value = result.data?.getStringExtra(HistoryActivity.EXTRA_RESULT) ?: return@registerForActivityResult
        viewModel.openCalculation(expression, value)
    }

    private val vibrationCheckedListener =
        CompoundButton.OnCheckedChangeListener { _, isChecked ->
            viewModel.onVibrationToggled(isChecked)
        }

    private val soundCheckedListener =
        CompoundButton.OnCheckedChangeListener { _, isChecked ->
            viewModel.onSoundToggled(isChecked)
        }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupToolbar()
        setupClickListeners()
        setupScientificClickListeners()
        setupDrawerListeners()
        observeViewModel()
        setupSystemBarsPadding()
        binding.tvExpression.apply {
            onCursorChanged = { index -> viewModel.onCursorMoved(index) }
            post {
                requestFocus()
                isCursorVisible = true
            }
        }
    }

    private fun setupSystemBarsPadding() {
        // Clear root DrawerLayout padding (set automatically by BaseActivity) to avoid padding clashes
        binding.root.setPadding(0, 0, 0, 0)

        // Reuse the pre-existing project padding extension function for the main content & drawer layout
        binding.mainContentLayout.applySystemBarPadding(applyTop = true, applyBottom = true, applyLeft = false, applyRight = false)
        binding.navigationView.applySystemBarPadding(applyTop = true, applyBottom = true, applyLeft = false, applyRight = false)
    }

    override fun onBackPress(): Boolean {
        if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            return true
        }
        return false
    }

    private fun setupToolbar() {
        binding.appToolbar.apply {
            setTitle(getString(R.string.calculator_title))
            setLeftIcon(R.drawable.ic_drawer_menu)
            setOnBackClick {
                binding.drawerLayout.openDrawer(GravityCompat.START)
            }
        }
    }

    private fun setupClickListeners() {
        // Digits
        val digits = mapOf(
            binding.btn0 to "0", binding.btn1 to "1", binding.btn2 to "2",
            binding.btn3 to "3", binding.btn4 to "4", binding.btn5 to "5",
            binding.btn6 to "6", binding.btn7 to "7", binding.btn8 to "8",
            binding.btn9 to "9"
        )
        digits.forEach { (view, value) ->
            view.setOnClickListener {
                playEffects(it)
                viewModel.onDigitClicked(value, binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd)
            }
        }

        // Operators
        val operators = mapOf(
            binding.btnAddition to "+",
            binding.btnSubtract to "-",
            binding.btnMultiply to "×",
            binding.btnDivide to "÷"
        )
        operators.forEach { (view, value) ->
            view.setOnClickListener {
                playEffects(it)
                viewModel.onOperatorClicked(value, binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd)
            }
        }

        // Other utility keys
        binding.btnDecimal.setOnClickListener {
            playEffects(it)
            viewModel.onDecimalClicked(binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd)
        }
        binding.btnPercent.setOnClickListener {
            playEffects(it)
            viewModel.onPercentClicked(binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd)
        }
        binding.btnParentheses.setOnClickListener {
            playEffects(it)
            viewModel.onParenthesisClicked(binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd)
        }
        binding.btnC.setOnClickListener {
            playEffects(it)
            viewModel.onClearClicked()
        }
        binding.btnBackspace.setBackspaceListeners()
        binding.btnEquals.setOnClickListener {
            playEffects(it)
            viewModel.onEqualsClicked()
        }
    }

    private fun setupScientificClickListeners() {
        binding.btnSqrt.setKeyListener { viewModel.onFunctionClicked("√(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnPi.setKeyListener { viewModel.onConstantClicked("π", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnSquare.setKeyListener { viewModel.onPostfixClicked("²", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnFactorial.setKeyListener { viewModel.onPostfixClicked("!", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnKeypadToggle.setKeyListener { viewModel.onKeypadToggled() }

        binding.btnSin.setKeyListener { viewModel.onFunctionClicked("sin(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnCos.setKeyListener { viewModel.onFunctionClicked("cos(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnTan.setKeyListener { viewModel.onFunctionClicked("tan(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnAsin.setKeyListener { viewModel.onFunctionClicked("sin⁻¹(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnAcos.setKeyListener { viewModel.onFunctionClicked("cos⁻¹(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnAtan.setKeyListener { viewModel.onFunctionClicked("tan⁻¹(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnLn.setKeyListener { viewModel.onFunctionClicked("ln(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnLog.setKeyListener { viewModel.onFunctionClicked("log(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnAbs.setKeyListener { viewModel.onFunctionClicked("abs(", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnE.setKeyListener { viewModel.onConstantClicked("e", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnPower.setKeyListener { viewModel.onPowerClicked(binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnReciprocal.setKeyListener { viewModel.onPostfixClicked("⁻¹", binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnAngleMode.setKeyListener { viewModel.onAngleModeToggled() }
        binding.btnParenthesesSci.setKeyListener { viewModel.onParenthesisClicked(binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnPercentSci.setKeyListener { viewModel.onPercentClicked(binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd) }
        binding.btnBackspaceSci.setBackspaceListeners()
        binding.btnCSci.setKeyListener { viewModel.onClearClicked() }
        binding.btnEqualsSci.setKeyListener { viewModel.onEqualsClicked() }
    }

    private fun View.setBackspaceListeners() {
        setOnClickListener {
            playEffects(it)
            viewModel.onBackspaceClicked(binding.tvExpression.selectionStart, binding.tvExpression.selectionEnd)
        }
        setOnLongClickListener {
            playLongPressEffect(it)
            viewModel.onClearClicked()
            true
        }
    }

    private fun View.setKeyListener(action: () -> Unit) {
        setOnClickListener {
            playEffects(it)
            action()
        }
    }

    private fun setupDrawerListeners() {
        binding.switchVibration.setOnCheckedChangeListener(vibrationCheckedListener)
        binding.switchSound.setOnCheckedChangeListener(soundCheckedListener)

        // Action Rows inside Left Drawer
        binding.drawerRowBasic.setOnClickListener {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            viewModel.onCalculatorModeSelected(CalculatorMode.BASIC)
        }

        binding.drawerRowScientific.setOnClickListener {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            viewModel.onCalculatorModeSelected(CalculatorMode.SCIENTIFIC)
        }

        binding.drawerRowHistory.setOnClickListener {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            historyLauncher.launch(Intent(this, HistoryActivity::class.java))
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    render(state)
                }
            }
        }
    }

    private fun render(state: CalculatorUiState) {
        showExpression(state.expression, state.cursor)

        val resultText = if (state.isEvaluated) {
            if (state.liveResult == "Error") "Error" else "= ${state.liveResult}"
        } else {
            state.liveResult
        }
        val resultColor = ContextCompat.getColor(
            this,
            if (state.isEvaluated) com.jaydippatel.liveweather.R.color.text else com.jaydippatel.liveweather.R.color.sub_text
        )
        if (binding.tvExpression.alpha != if (state.isEvaluated) 0.5f else 1f) {
            binding.tvExpression.alpha = if (state.isEvaluated) 0.5f else 1f
        }
        if (binding.tvResult.text.toString() != resultText) {
            binding.tvResult.text = resultText
        }
        if (binding.tvResult.currentTextColor != resultColor) {
            binding.tvResult.setTextColor(resultColor)
        }

        renderKeypad(state.keypadMode, state.calculatorMode)
        binding.btnAngleMode.setText(
            if (state.angleMode == AngleMode.DEGREES) {
                R.string.calculator_deg
            } else {
                R.string.calculator_rad
            }
        )

        syncSwitchWithoutCallback(binding.switchVibration, state.isVibrationEnabled, vibrationCheckedListener)
        syncSwitchWithoutCallback(binding.switchSound, state.isSoundEnabled, soundCheckedListener)
    }

    private fun renderKeypad(keypadMode: KeypadMode, calculatorMode: CalculatorMode) {
        val scientificKeypad = keypadMode == KeypadMode.SCIENTIFIC
        if (lastKeypadMode != null && lastKeypadMode != keypadMode) {
            TransitionManager.beginDelayedTransition(binding.keypadContainer, Fade().setDuration(150))
        }
        lastKeypadMode = keypadMode

        binding.keypadStandard.isVisible = !scientificKeypad
        binding.keypadScientific.isVisible = scientificKeypad
        binding.llScientific.isVisible = calculatorMode == CalculatorMode.SCIENTIFIC
        binding.ivToggleFlask.isVisible = !scientificKeypad
        binding.tvToggle123.isVisible = scientificKeypad
        binding.btnKeypadToggle.contentDescription = getString(
            if (scientificKeypad) {
                R.string.calculator_switch_to_numbers
            } else {
                R.string.calculator_switch_to_scientific
            }
        )
    }

    /**
     * Updates a Switch programmatically without re-firing [OnCheckedChangeListener],
     * which previously caused a preference write → state emit → checked set → flicker loop.
     */
    private fun syncSwitchWithoutCallback(
        switchView: Switch,
        checked: Boolean,
        listener: CompoundButton.OnCheckedChangeListener
    ) {
        if (switchView.isChecked == checked) return
        switchView.setOnCheckedChangeListener(null)
        switchView.isChecked = checked
        switchView.setOnCheckedChangeListener(listener)
    }

    /**
     * Changes only the characters that differ, so the caret and existing text do not flash.
     */
    private fun showExpression(expression: String, cursor: Int) {
        val field = binding.tvExpression
        val editable = field.editableText ?: return
        field.suppressSelectionCallback = true
        if (editable.toString() != expression) {
            val inserted = applyExpressionDiff(editable, expression)
            if (inserted.any { it in "+×÷-%^" }) {
                colorOperator(editable, (cursor - 1).coerceAtLeast(0))
            }
        }
        val safeCursor = cursor.coerceIn(0, field.length())
        if (field.selectionStart != safeCursor || field.selectionEnd != safeCursor) {
            field.setSelection(safeCursor)
        }
        field.suppressSelectionCallback = false
        field.fitLongExpression()
    }

    private fun applyExpressionDiff(editable: Editable, next: String): String {
        val current = editable.toString()
        var prefix = 0
        val shared = minOf(current.length, next.length)
        while (prefix < shared && current[prefix] == next[prefix]) prefix++
        var suffix = 0
        while (
            suffix < current.length - prefix &&
            suffix < next.length - prefix &&
            current[current.length - 1 - suffix] == next[next.length - 1 - suffix]
        ) {
            suffix++
        }
        val deleteEnd = current.length - suffix
        if (deleteEnd > prefix) editable.delete(prefix, deleteEnd)
        val insert = next.substring(prefix, next.length - suffix)
        if (insert.isNotEmpty()) editable.insert(prefix, insert)
        if (insert.length != 1 || deleteEnd > prefix) {
            paintOperators(editable)
        }
        return insert
    }

    private fun colorOperator(text: Editable, index: Int) {
        if (index !in text.indices) return
        if (text[index] !in "+×÷-%^") return
        text.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(this, R.color.calculator_green)),
            index,
            index + 1,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

    private fun paintOperators(text: Editable) {
        text.getSpans(0, text.length, ForegroundColorSpan::class.java).forEach(text::removeSpan)
        val operatorColor = ContextCompat.getColor(this, R.color.calculator_green)
        operatorColors.findAll(text).forEach { match ->
            text.setSpan(
                ForegroundColorSpan(operatorColor),
                match.range.first,
                match.range.last + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun playEffects(view: View) {
        val state = viewModel.uiState.value
        if (state.isVibrationEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (state.isSoundEnabled) {
            view.playSoundEffect(SoundEffectConstants.CLICK)
        }
    }

    private fun playLongPressEffect(view: View) {
        val state = viewModel.uiState.value
        if (state.isVibrationEnabled) {
            val played = view.performHapticFeedback(
                HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
            if (!played) vibrateFallback()
        }
        if (state.isSoundEnabled) {
            view.playSoundEffect(SoundEffectConstants.CLICK)
        }
    }

    private fun vibrateFallback() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        } ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(40)
        }
    }
}
