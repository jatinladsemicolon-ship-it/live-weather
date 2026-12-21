package com.jaydippatel.liveweather.contactModule.presentation.dialer

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.profile.NumberProfileActivity
import com.jaydippatel.liveweather.databinding.FragmentContactsBinding
import com.jaydippatel.liveweather.presentation.common.GenericPopupMenu
import com.jaydippatel.liveweather.presentation.common.PermissionRequiredDialog
import com.jaydippatel.liveweather.presentation.common.PopupMenuItem
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ContactsFragment : BaseFragment<FragmentContactsBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentContactsBinding
        get() = FragmentContactsBinding::inflate

    private val viewModel: DialerContactsViewModel by viewModels()
    private val listAdapter = DialerContactAdapter { person ->
        startActivity(NumberProfileActivity.createIntent(requireContext(), person.number, person.name))
    }
    private var permissionOpensSettings = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.READ_CONTACTS] == true) {
            viewModel.sync()
        } else {
            permissionOpensSettings = !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)
            showPermissionDialog()
        }
    }

    private val addContactLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.sync()
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
        if (hasContactsPermission()) {
            viewModel.sync()
        } else {
            requestContactsPermission()
        }
        childFragmentManager.setFragmentResultListener(
            PermissionRequiredDialog.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            if (!bundle.getBoolean(PermissionRequiredDialog.RESULT_CONTINUE)) return@setFragmentResultListener
            if (permissionOpensSettings) {
                openSettings()
            } else {
                requestContactsPermission()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isHidden && hasContactsPermission()) {
            viewModel.sync()
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && hasContactsPermission()) {
            viewModel.sync()
        }
    }

    private fun setupViews() {
        with(binding) {
            rvContacts.adapter = listAdapter
            layoutContactFilter.setOnClickListener { showAccounts() }
            btnFavorites.setOnClickListener { viewModel.onFavoritesToggled() }
            btnAddContact.setOnClickListener { addContact() }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun render(state: DialerContactsUiState) {
        with(binding) {
            tvAccount.text = state.accountLabel
            progressContacts.isVisible = state.isLoading
            tvContactsEmpty.isVisible = state.isEmpty
            rvContacts.isVisible = state.rows.isNotEmpty()
            listAdapter.submitList(state.rows)
            btnFavorites.setImageResource(
                if (state.favoritesOnly) R.drawable.ic_city_star_selected else R.drawable.ic_city_star_unselected
            )
        }
    }

    private fun showAccounts() {
        val state = viewModel.uiState.value
        GenericPopupMenu.show(
            anchor = binding.layoutContactFilter,
            animateAnchor = false,
            items = state.accounts.map { account ->
                PopupMenuItem(
                    iconRes = R.drawable.ic_contact_person,
                    title = account,
                    titleColorRes = if (account == state.accountLabel) R.color.sms_primary else null,
                    onClick = { viewModel.onAccountSelected(account) }
                )
            }
        )
    }

    private fun addContact() {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
        }
        try {
            addContactLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.contact_profile_unavailable))
        }
    }

    private fun requestContactsPermission() {
        val permissions = mutableListOf(Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            permissions += Manifest.permission.GET_ACCOUNTS
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun showPermissionDialog() {
        if (childFragmentManager.findFragmentByTag(PermissionRequiredDialog.TAG) != null) return
        PermissionRequiredDialog.newInstance(
            title = getString(R.string.contact_permission_title),
            message = getString(R.string.contact_permission_message),
            cancelLabel = getString(android.R.string.cancel),
            continueLabel = getString(
                if (permissionOpensSettings) {
                    R.string.contact_call_log_permission_settings
                } else {
                    R.string.contact_call_log_permission_allow
                }
            )
        ).show(childFragmentManager, PermissionRequiredDialog.TAG)
    }

    private fun openSettings() {
        startActivity(
            Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package", requireContext().packageName, null)
            )
        )
    }

    private fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
}
