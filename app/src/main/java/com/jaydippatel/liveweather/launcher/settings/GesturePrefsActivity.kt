package com.jaydippatel.liveweather.launcher.settings

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import com.jaydippatel.liveweather.databinding.ActivityGestureSettingBinding
import com.jaydippatel.liveweather.Receivers.LockDeviceAdminReceiver
import com.jaydippatel.liveweather.R

class GesturePrefsActivity :
    BaseSettingsActivity<ActivityGestureSettingBinding>(ActivityGestureSettingBinding::inflate) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.btnBack.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        setupDoubleTapToLock()
    }

    private fun setupDoubleTapToLock() {
        val devicePolicyManager = getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(this, LockDeviceAdminReceiver::class.java)
        val isCurrentlyAdmin = devicePolicyManager.isAdminActive(adminComponent)

        binding.swDoubleTapToLock.setOnCheckedChangeListener(null)
        binding.swDoubleTapToLock.isChecked = isCurrentlyAdmin

        val handleToggle = {
            val isActive = devicePolicyManager.isAdminActive(adminComponent)
            if (isActive) {
                devicePolicyManager.removeActiveAdmin(adminComponent)
                binding.swDoubleTapToLock.setOnCheckedChangeListener(null)
                binding.swDoubleTapToLock.isChecked = false
            } else {
                binding.swDoubleTapToLock.setOnCheckedChangeListener(null)
                binding.swDoubleTapToLock.isChecked = false
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                    putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                    putExtra(
                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        getString(R.string.lock_device_admin_hint)
                    )
                }
                runCatching { startActivity(intent) }
            }
        }

        binding.cardDoubleTapToLock.setOnClickListener { handleToggle() }
        binding.swDoubleTapToLock.setOnClickListener { handleToggle() }
    }
}
