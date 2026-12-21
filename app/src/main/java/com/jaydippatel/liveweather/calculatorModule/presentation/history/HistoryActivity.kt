package com.jaydippatel.liveweather.calculatorModule.presentation.history

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.calculatorModule.data.model.CalculatorHistoryEntity
import com.jaydippatel.liveweather.calculatorModule.HistoryAdapter
import com.jaydippatel.liveweather.calculatorModule.HistoryUiState
import com.jaydippatel.liveweather.calculatorModule.presentation.viewmodel.HistoryViewModel
import com.jaydippatel.liveweather.databinding.ActivityHistoryBinding
import com.jaydippatel.liveweather.presentation.common.GenericPopupMenu
import com.jaydippatel.liveweather.presentation.common.PopupMenuItem
import com.jaydippatel.liveweather.presentation.common.PopupMenuPlacement
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HistoryActivity : BaseActivity<ActivityHistoryBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityHistoryBinding
        get() = ActivityHistoryBinding::inflate

    private val viewModel: HistoryViewModel by viewModels()
    private lateinit var adapter: HistoryAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        setupToolbar()
        setupRecyclerView()
        observeViewModel()
    }

    private fun setupToolbar() {
        binding.appToolbar.apply {
            setTitle(getString(R.string.calculator_history))
            setLeftIcon(R.drawable.ic_back)
            setOnBackClick {
                onBackPressedDispatcher.onBackPressed()
            }
            setRightAction1(R.drawable.ic_popup_delete) {
                showClearHistoryConfirmation()
            }
        }
    }

    private fun setupRecyclerView() {
        adapter = HistoryAdapter(
            onItemClicked = { item ->
                openCalculation(item)
            },
            onItemLongClicked = { item, anchor ->
                showHistoryOptionsMenu(item, anchor)
            },
            onOptionsClicked = { item, anchor ->
                showHistoryOptionsMenu(item, anchor)
            }
        )
        binding.rvHistory.layoutManager = LinearLayoutManager(this)
        binding.rvHistory.adapter = adapter
    }

    private fun openCalculation(item: CalculatorHistoryEntity) {
        setResult(
            RESULT_OK,
            Intent()
                .putExtra(EXTRA_EXPRESSION, item.expression)
                .putExtra(EXTRA_RESULT, item.result)
        )
        finish()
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

    private fun render(state: HistoryUiState) {
        val hasHistory = state.historyList.isNotEmpty()
        binding.rvHistory.isVisible = hasHistory && !state.isLoading
        binding.layoutEmpty.isVisible = !hasHistory && !state.isLoading

        if (hasHistory) {
            binding.appToolbar.setRightAction1(R.drawable.ic_popup_delete) {
                showClearHistoryConfirmation()
            }
        } else {
            binding.appToolbar.hideRightAction1()
        }

        adapter.submitList(state.historyList)
    }

    private fun showHistoryOptionsMenu(item: CalculatorHistoryEntity, anchor: View) {
        anchor.isPressed = false
        GenericPopupMenu.show(
            anchor = anchor,
            animateAnchor = false,
            placement = PopupMenuPlacement.BELOW_ANCHOR_END,
            items = listOf(
                PopupMenuItem(
                    iconRes = R.drawable.ic_popup_copy,
                    title = getString(R.string.calculator_copy),
                    onClick = { copyToClipboard(item) }
                ),
                PopupMenuItem(
                    iconRes = R.drawable.ic_popup_share,
                    title = getString(R.string.calculator_share),
                    onClick = { shareItem(item) }
                ),
                PopupMenuItem(
                    iconRes = R.drawable.ic_popup_delete,
                    title = getString(R.string.calculator_delete),
                    onClick = {
                        showSingleItemDeleteConfirmation(item)
                    }
                )
            )
        )
    }

    private fun copyToClipboard(item: CalculatorHistoryEntity) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(
            "Calculator Calculation",
            "${item.expression} = ${item.result}"
        )
        clipboard.setPrimaryClip(clip)
        showSnackbar(getString(R.string.calculator_copied_to_clipboard))
    }

    private fun shareItem(item: CalculatorHistoryEntity) {
        val shareText = "${item.expression} = ${item.result}"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.calculator_share)))
    }

    private fun showClearHistoryConfirmation() {
        if (supportFragmentManager.findFragmentByTag(GenericDialog.TAG) != null) return

        GenericDialog.newInstance(
            title = getString(R.string.calculator_clear_history),
            message = getString(R.string.calculator_clear_history_msg),
            positiveLabel = getString(R.string.calculator_delete),
            negativeLabel = getString(R.string.calculator_cancel)
        ).apply {
            setListeners(
                onConfirm = {
                    viewModel.clearAllHistory()
                    showSnackbar(getString(R.string.calculator_history_cleared))
                }
            )
        }.show(supportFragmentManager, GenericDialog.TAG)
    }

    private fun showSingleItemDeleteConfirmation(item: CalculatorHistoryEntity) {
        if (supportFragmentManager.findFragmentByTag(GenericDialog.TAG) != null) return

        GenericDialog.newInstance(
            title = getString(R.string.calculator_delete_calculation),
            message = getString(R.string.calculator_delete_calculation_msg),
            positiveLabel = getString(R.string.calculator_delete),
            negativeLabel = getString(R.string.calculator_cancel)
        ).apply {
            setListeners(
                onConfirm = {
                    viewModel.deleteItem(item)
                    showSnackbar(getString(R.string.calculator_item_deleted))
                }
            )
        }.show(supportFragmentManager, GenericDialog.TAG)
    }

    override fun onDestroy() {
        GenericPopupMenu.dismissCurrent()
        super.onDestroy()
    }

    companion object {
        internal const val EXTRA_EXPRESSION = "calculator_expression"
        internal const val EXTRA_RESULT = "calculator_result"
    }
}
