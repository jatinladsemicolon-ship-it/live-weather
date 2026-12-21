package com.jaydippatel.liveweather.launcher.settings

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.view.isVisible
import com.jaydippatel.common.presentation.dialog.ConfirmationDialogFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.launcher.config.launcherConfig
import com.jaydippatel.liveweather.databinding.ActivityNewSettingsBinding

class LauncherOptionsActivity :
    BaseSettingsActivity<ActivityNewSettingsBinding>(ActivityNewSettingsBinding::inflate) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.adContainer.isVisible = false

        supportFragmentManager.setFragmentResultListener(RESULT_KEY_RESET_SETTINGS, this) { _, bundle ->
            if (bundle.getBoolean(ConfirmationDialogFragment.RESULT_CONFIRMED, false)) {
                launcherConfig.resetToDefaults()
                Toast.makeText(this, R.string.settings_reset_success, Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnReset.setOnClickListener { confirmResetSettings() }
        binding.cardHomeScreen.setOnClickListener {
            startActivity(Intent(this, HomePrefsActivity::class.java))
        }
        binding.cardAppDrawer.setOnClickListener {
            startActivity(Intent(this, DrawerPrefsActivity::class.java))
        }
        binding.cardSearch.setOnClickListener {
            startActivity(Intent(this, SearchPrefsActivity::class.java))
        }
        binding.cardGesture.setOnClickListener {
            startActivity(Intent(this, GesturePrefsActivity::class.java))
        }
    }

    private fun confirmResetSettings() {
        if (supportFragmentManager.findFragmentByTag(ConfirmationDialogFragment.TAG) != null) return

        ConfirmationDialogFragment.newInstance(
            title = getString(R.string.reset),
            message = getString(R.string.reset_launcher_settings_message),
            iconRes = R.drawable.ic_restore,
            positiveLabel = getString(R.string.reset),
            negativeLabel = getString(R.string.cancel),
            resultKey = RESULT_KEY_RESET_SETTINGS
        ).show(supportFragmentManager, ConfirmationDialogFragment.TAG)
    }

    companion object {
        private const val RESULT_KEY_RESET_SETTINGS = "result_reset_launcher_settings"
    }
}
