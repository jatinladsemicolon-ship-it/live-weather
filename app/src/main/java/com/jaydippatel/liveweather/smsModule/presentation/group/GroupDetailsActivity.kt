package com.jaydippatel.liveweather.smsModule.presentation.group

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityGroupDetailsBinding
import com.jaydippatel.liveweather.databinding.ItemSelectContactRowBinding
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class GroupDetailsActivity : BaseActivity<ActivityGroupDetailsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityGroupDetailsBinding
        get() = ActivityGroupDetailsBinding::inflate

    private val viewModel: GroupDetailsViewModel by viewModels()

    private lateinit var listAdapter: GroupMemberAdapter

    private val addMembersLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        viewModel.addMembers(
            names = data.getStringArrayListExtra(SelectContactActivity.EXTRA_RESULT_NAMES).orEmpty(),
            numbers = data.getStringArrayListExtra(SelectContactActivity.EXTRA_RESULT_NUMBERS).orEmpty()
        )
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        listAdapter = GroupMemberAdapter(::confirmRemove)
        binding.rvMembers.adapter = listAdapter
        setupToolbar(intent.getStringExtra(EXTRA_TITLE).orEmpty())
        supportFragmentManager.setFragmentResultListener(
            RenameGroupDialogFragment.REQUEST_KEY,
            this
        ) { _, bundle ->
            viewModel.rename(bundle.getString(RenameGroupDialogFragment.RESULT_NAME).orEmpty())
        }
        observeViewModel()
    }

    private fun setupToolbar(title: String) {
        with(binding.toolbar) {
            setTitle(title)
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            setRightAction1(
                iconRes = R.drawable.ic_sms_swipe_edit,
                contentDescription = getString(R.string.sms_group_rename)
            ) {
                showRenameDialog()
            }
            setRightAction2(
                iconRes = R.drawable.ic_sms_user_add,
                contentDescription = getString(R.string.sms_group_add_members)
            ) {
                openAddMembers()
            }
            setRightAction3(
                iconRes = R.drawable.ic_sms_delete_outline,
                bgRes = android.R.color.transparent,
                contentDescription = getString(R.string.sms_inbox_action_delete)
            ) { _ ->
                confirmDelete()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: GroupDetailsUiState) {
        binding.toolbar.setTitle(state.title)
        binding.tvMemberCount.text = getString(R.string.sms_group_members_count, state.members.size)
        listAdapter.submitList(state.members)
    }

    private fun handleEvent(event: GroupDetailsEvent) {
        when (event) {
            GroupDetailsEvent.Closed -> {
                showSnackbar(getString(R.string.sms_group_removed))
                finish()
            }
            GroupDetailsEvent.NameRequired ->
                showSnackbar(getString(R.string.sms_group_name_required))
            GroupDetailsEvent.DuplicateMember ->
                showSnackbar(getString(R.string.sms_group_member_exists))
            GroupDetailsEvent.UpdateFailed ->
                showSnackbar(getString(R.string.sms_group_update_failed))
        }
    }

    private fun showRenameDialog() {
        if (supportFragmentManager.findFragmentByTag(RenameGroupDialogFragment.TAG) != null) return
        RenameGroupDialogFragment
            .newInstance(viewModel.uiState.value.title)
            .show(supportFragmentManager, RenameGroupDialogFragment.TAG)
    }

    private fun openAddMembers() {
        val intent = Intent(this, SelectContactActivity::class.java)
            .putExtra(SelectContactActivity.EXTRA_RETURN_RESULT, true)
            .putExtra(SelectContactActivity.EXTRA_SELECTION_MODE, true)
            .putExtra(SelectContactActivity.EXTRA_TITLE, getString(R.string.sms_group_add_members))
            .putStringArrayListExtra(
                SelectContactActivity.EXTRA_EXISTING_NUMBERS,
                viewModel.existingNumbers()
            )
        addMembersLauncher.launch(intent)
    }

    private fun confirmRemove(member: GroupMemberUi) {
        if (supportFragmentManager.findFragmentByTag(GenericDialog.TAG) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_group_remove_title),
            message = getString(R.string.sms_group_remove_message, member.name),
            positiveLabel = getString(R.string.sms_group_remove),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.removeMember(member.id) })
        }.show(supportFragmentManager, GenericDialog.TAG)
    }

    private fun confirmDelete() {
        if (supportFragmentManager.findFragmentByTag(GenericDialog.TAG) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_group_delete_title),
            message = getString(R.string.sms_group_delete_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteGroup() })
        }.show(supportFragmentManager, GenericDialog.TAG)
    }

    companion object {
        const val EXTRA_GROUP_ID = "extra_group_id"
        const val EXTRA_TITLE = "extra_group_title"

        fun createIntent(context: Context, groupId: String, title: String): Intent =
            Intent(context, GroupDetailsActivity::class.java)
                .putExtra(EXTRA_GROUP_ID, groupId)
                .putExtra(EXTRA_TITLE, title)
    }
}

private class GroupMemberAdapter(
    private val onClick: (GroupMemberUi) -> Unit
) : ListAdapter<GroupMemberUi, GroupMemberAdapter.Holder>(Diff) {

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
        onClick: (GroupMemberUi) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        private var current: GroupMemberUi? = null

        init {
            binding.root.setOnClickListener { current?.let(onClick) }
        }

        fun bind(item: GroupMemberUi) {
            current = item
            with(binding) {
                tvName.text = item.name
                tvNumber.text = item.number
                tvInitial.text = item.initial
                tvInitial.backgroundTintList = android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(root.context, item.avatarColorRes)
                )
                ivPhoto.visibility = android.view.View.GONE
                ivSelected.visibility = android.view.View.VISIBLE
                ivSelected.setImageResource(R.drawable.ic_sms_delete_minus)
                ivSelected.contentDescription = root.context.getString(R.string.sms_group_remove)
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<GroupMemberUi>() {
        override fun areItemsTheSame(oldItem: GroupMemberUi, newItem: GroupMemberUi): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: GroupMemberUi, newItem: GroupMemberUi): Boolean =
            oldItem == newItem
    }
}
