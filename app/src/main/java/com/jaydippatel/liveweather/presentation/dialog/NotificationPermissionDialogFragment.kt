package com.jaydippatel.liveweather.presentation.dialog

import android.Manifest
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.databinding.DialogNotificationPermissionBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class NotificationPermissionDialogFragment : DialogFragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private var _binding: DialogNotificationPermissionBinding? = null
    private val binding: DialogNotificationPermissionBinding
        get() = _binding ?: throw IllegalStateException(
            "ViewBinding accessed before onCreateView or after onDestroyView"
        )

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        markPromptShownAndDismiss()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogNotificationPermissionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isCancelable = true

        binding.btnAllowNotifications.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openAppNotificationSettings()
                markPromptShownAndDismiss()
            }
        }
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName)
        }
        startActivity(intent)
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val width = (resources.displayMetrics.widthPixels * 0.90).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        viewLifecycleOwner.lifecycleScope.launch {
            appPreferences.putBoolean(KEY_NOTIFICATION_PROMPT_SHOWN, true)
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        parentFragmentManager.setFragmentResult(RESULT_DISMISSED, Bundle.EMPTY)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun markPromptShownAndDismiss() {
        viewLifecycleOwner.lifecycleScope.launch {
            appPreferences.putBoolean(KEY_NOTIFICATION_PROMPT_SHOWN, true)
            dismissAllowingStateLoss()
        }
    }

    companion object {
        const val TAG = "NotificationPermissionDialog"
        const val RESULT_DISMISSED = "notification_permission_dialog_dismissed"
        const val KEY_NOTIFICATION_PROMPT_SHOWN = "notification_prompt_shown"
    }
}
