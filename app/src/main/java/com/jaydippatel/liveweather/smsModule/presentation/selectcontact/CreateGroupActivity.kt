package com.jaydippatel.liveweather.smsModule.presentation.selectcontact

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityCreateGroupBinding
import com.jaydippatel.liveweather.databinding.ItemSelectContactRowBinding
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroupMember
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CreateGroupActivity : BaseActivity<ActivityCreateGroupBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCreateGroupBinding
        get() = ActivityCreateGroupBinding::inflate

    private val viewModel: CreateGroupViewModel by viewModels()
    private val members = mutableListOf<GroupMemberRow>()
    private val listAdapter = GroupMemberAdapter { index -> confirmRemove(index) }

    override fun onCreated(savedInstanceState: Bundle?) {
        members += readMembers()
        setupViews()
        renderMembers()
        observeViewModel()
    }

    private fun setupViews() {
        with(binding) {
            rvMembers.adapter = listAdapter
            btnClose.setOnClickListener { finish() }
            btnCreate.setOnClickListener {
                viewModel.create(
                    name = etGroupName.text?.toString().orEmpty(),
                    members = members.map { row ->
                        SmsGroupMember(
                            id = "",
                            groupId = "",
                            displayName = row.name,
                            phoneNumber = row.number,
                            avatarUri = row.photoUri
                        )
                    }
                )
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.saving.collect { saving -> renderSaving(saving) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderSaving(saving: Boolean) {
        with(binding) {
            progressCreate.isVisible = saving
            btnCreate.isEnabled = !saving && members.isNotEmpty()
        }
    }

    private fun handleEvent(event: CreateGroupEvent) {
        when (event) {
            CreateGroupEvent.NameRequired ->
                showSnackbar(getString(R.string.sms_group_name_required))
            is CreateGroupEvent.Created -> {
                startActivity(
                    GroupChatActivity.createIntent(
                        context = this,
                        groupId = event.group.id,
                        title = event.group.name
                    )
                )
                finish()
            }
            CreateGroupEvent.Failed ->
                showSnackbar(getString(R.string.sms_group_create_failed))
        }
    }

    private fun confirmRemove(index: Int) {
        val row = members.getOrNull(index) ?: return
        if (supportFragmentManager.findFragmentByTag(GenericDialog.TAG) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_group_remove_title),
            message = getString(R.string.sms_group_remove_message, row.name),
            positiveLabel = getString(R.string.sms_group_remove),
            negativeLabel = getString(android.R.string.cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(
                onConfirm = {
                    if (index in members.indices) {
                        members.removeAt(index)
                        renderMembers()
                    }
                }
            )
        }.show(supportFragmentManager, GenericDialog.TAG)
    }

    private fun renderMembers() {
        binding.tvMemberCount.text = getString(R.string.sms_group_members_count, members.size)
        binding.btnCreate.isEnabled = members.isNotEmpty() && !viewModel.saving.value
        listAdapter.submitList(members.toList())
    }

    private fun readMembers(): List<GroupMemberRow> {
        val names = intent.getStringArrayListExtra(EXTRA_NAMES).orEmpty()
        val numbers = intent.getStringArrayListExtra(EXTRA_NUMBERS).orEmpty()
        val photos = intent.getStringArrayListExtra(EXTRA_PHOTOS).orEmpty()
        return names.indices.mapNotNull { index ->
            val number = numbers.getOrNull(index)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = names[index].ifBlank { number }
            GroupMemberRow(
                name = name,
                number = number,
                photoUri = photos.getOrNull(index)?.takeIf { it.isNotBlank() },
                initial = SelectContactMapper.initial(name),
                avatarColorRes = SelectContactMapper.avatarColor(name, colored = true)
            )
        }
    }

    companion object {
        const val EXTRA_NAMES = "extra_group_names"
        const val EXTRA_NUMBERS = "extra_group_numbers"
        const val EXTRA_PHOTOS = "extra_group_photos"
    }
}

private data class GroupMemberRow(
    val name: String,
    val number: String,
    val photoUri: String?,
    val initial: String,
    val avatarColorRes: Int
)

private class GroupMemberAdapter(
    private val onClick: (Int) -> Unit
) : ListAdapter<GroupMemberRow, GroupMemberAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemSelectContactRowBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding, onClick)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    class Holder(
        private val binding: ItemSelectContactRowBinding,
        onClick: (Int) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        init {
            binding.ivSelected.isVisible = false
            binding.root.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) onClick(position)
            }
        }

        fun bind(item: GroupMemberRow) {
            with(binding) {
                tvName.text = item.name
                tvNumber.text = item.number
                tvInitial.text = item.initial
                tvInitial.backgroundTintList = android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(root.context, item.avatarColorRes)
                )
                ivPhoto.isVisible = false
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<GroupMemberRow>() {
        override fun areItemsTheSame(oldItem: GroupMemberRow, newItem: GroupMemberRow): Boolean =
            oldItem.number == newItem.number && oldItem.name == newItem.name

        override fun areContentsTheSame(oldItem: GroupMemberRow, newItem: GroupMemberRow): Boolean =
            oldItem == newItem
    }
}
