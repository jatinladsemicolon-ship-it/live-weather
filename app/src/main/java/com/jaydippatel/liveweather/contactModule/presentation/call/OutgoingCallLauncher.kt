package com.jaydippatel.liveweather.contactModule.presentation.call

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.jaydippatel.common.presentation.dialog.SingleChoiceDialog
import com.jaydippatel.common.presentation.dialog.SingleChoiceOption
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object OutgoingCallLauncher {

    fun place(
        activity: AppCompatActivity,
        viewModel: OutgoingCallViewModel,
        number: String,
        onFailed: () -> Unit
    ) {
        place(
            context = activity,
            scope = activity.lifecycleScope,
            viewModel = viewModel,
            number = number,
            onFailed = onFailed
        )
    }

    fun place(
        fragment: Fragment,
        viewModel: OutgoingCallViewModel,
        number: String,
        onFailed: () -> Unit
    ) {
        val activity = fragment.activity as? AppCompatActivity ?: run {
            onFailed()
            return
        }
        place(
            context = activity,
            scope = fragment.viewLifecycleOwner.lifecycleScope,
            viewModel = viewModel,
            number = number,
            onFailed = onFailed
        )
    }

    private fun place(
        context: Context,
        scope: CoroutineScope,
        viewModel: OutgoingCallViewModel,
        number: String,
        onFailed: () -> Unit
    ) {
        if (number.isBlank()) {
            onFailed()
            return
        }
        scope.launch {
            placeInternal(
                context = context,
                scope = scope,
                viewModel = viewModel,
                number = number,
                onFailed = onFailed
            )
        }
    }

    private suspend fun placeInternal(
        context: Context,
        scope: CoroutineScope,
        viewModel: OutgoingCallViewModel,
        number: String,
        onFailed: () -> Unit
    ) {
        if (!CallSimReader.hasCallPermission(context)) {
            onFailed()
            return
        }
        val sims = CallSimReader.readySims(context)
        when {
            sims.isEmpty() -> placeNow(viewModel, number, subscriptionId = null, onFailed)
            sims.size == 1 -> placeNow(viewModel, number, sims.first().subscriptionId, onFailed)
            else -> {
                val defaultSubId = viewModel.defaultSimSubId()
                val defaultSim = sims.firstOrNull { it.subscriptionId == defaultSubId }
                if (defaultSim != null) {
                    placeNow(viewModel, number, defaultSim.subscriptionId, onFailed)
                } else {
                    showSimPicker(context, sims) { selected ->
                        scope.launch {
                            placeNow(viewModel, number, selected.subscriptionId, onFailed)
                        }
                    }
                }
            }
        }
    }

    private fun showSimPicker(
        context: Context,
        sims: List<CallSimOption>,
        onSelected: (CallSimOption) -> Unit
    ) {
        val options = sims.mapIndexed { index, sim ->
            SingleChoiceOption(
                label = sim.label,
                iconRes = if (sim.slotNumber == 2 || index == 1) {
                    R.drawable.ic_sms_sim_2
                } else {
                    R.drawable.ic_sms_sim_1
                }
            )
        }
        SingleChoiceDialog.showOptions(
            context = context,
            title = context.getString(R.string.contact_select_sim),
            items = options,
            checkedIndex = 0,
            showButtons = false,
            radioOnEnd = true
        ) { index ->
            sims.getOrNull(index)?.let(onSelected)
        }
    }

    private suspend fun placeNow(
        viewModel: OutgoingCallViewModel,
        number: String,
        subscriptionId: Int?,
        onFailed: () -> Unit
    ) {
        when (viewModel.placeCall(number, subscriptionId)) {
            is ContactResult.Success -> Unit
            is ContactResult.Error -> onFailed()
        }
    }
}
