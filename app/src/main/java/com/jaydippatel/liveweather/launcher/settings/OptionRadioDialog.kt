package com.jaydippatel.liveweather.launcher.settings

import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import androidx.core.widget.CompoundButtonCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.DialogRadioSelectionBinding
import com.jaydippatel.liveweather.databinding.ItemDialogRadioOption2Binding

class OptionRadioDialog(
    activity: Activity,
    title: String,
    options: List<String>,
    private var selectedIndex: Int,
    private val onApply: (selectedIndex: Int) -> Unit
) {

    private val dialog = Dialog(activity)

    init {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val binding = DialogRadioSelectionBinding.inflate(activity.layoutInflater)
        dialog.setContentView(binding.root)

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.45f)
            setLayout(
                (activity.resources.displayMetrics.widthPixels * 0.88).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        binding.tvDialogTitle.text = title
        binding.rvOptions.layoutManager = LinearLayoutManager(activity)
        binding.rvOptions.adapter = RadioOptionsAdapter(options, selectedIndex) { newIndex ->
            selectedIndex = newIndex
        }

        binding.btnApply.setOnClickListener {
            onApply(selectedIndex)
            dialog.dismiss()
        }
    }

    fun show() {
        dialog.show()
    }

    private class RadioOptionsAdapter(
        private val options: List<String>,
        private var selectedPos: Int,
        private val onSelect: (Int) -> Unit
    ) : RecyclerView.Adapter<RadioOptionsAdapter.ViewHolder>() {

        private val blueColorStateList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_checked)
            ),
            intArrayOf(
                Color.parseColor("#2563EB"),
                Color.parseColor("#94A3B8")
            )
        )

        class ViewHolder(val binding: ItemDialogRadioOption2Binding) :
            RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemDialogRadioOption2Binding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return ViewHolder(binding)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.binding.tvOptionTitle.text = options[position]
            CompoundButtonCompat.setButtonTintList(holder.binding.rbOption, blueColorStateList)
            holder.binding.rbOption.isClickable = false
            holder.binding.rbOption.isFocusable = false
            holder.binding.rbOption.setOnCheckedChangeListener(null)
            holder.binding.rbOption.isChecked = position == selectedPos

            val selectItem = {
                val adapterPos = holder.bindingAdapterPosition
                if (adapterPos != RecyclerView.NO_POSITION && selectedPos != adapterPos) {
                    val prev = selectedPos
                    selectedPos = adapterPos
                    notifyItemChanged(prev)
                    notifyItemChanged(selectedPos)
                    onSelect(selectedPos)
                }
            }

            holder.itemView.setOnClickListener { selectItem() }
            holder.binding.rbOption.setOnClickListener { selectItem() }
        }

        override fun getItemCount(): Int = options.size
    }
}
