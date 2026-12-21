package com.jaydippatel.liveweather.presentation.permissions

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyEvent.*
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.databinding.ActivityObPermissionBinding
import com.jaydippatel.liveweather.launcher.LauncherHostActivity
import com.jaydippatel.liveweather.launcher.setup.SetupFlowLauncher
import com.jaydippatel.liveweather.launcher.setup.SetupHomeGuard
import com.jaydippatel.liveweather.launcher.setup.SetupPrefs
import com.jaydippatel.liveweather.presentation.home.MainActivity
import com.jaydippatel.liveweather.presentation.language.LanguageActivity
import com.jaydippatel.liveweather.presentation.permissions.LocationPermissionActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlin.getValue
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class ObPermissionActivity : BaseActivity<ActivityObPermissionBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityObPermissionBinding
        get() = ActivityObPermissionBinding::inflate

    private var isOpeningLegalPage = false
    private val homeGuard by lazy {
        SetupHomeGuard(this) { isOpeningLegalPage }
    }

    private val requestHomeRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (isDefaultHomeHeld()) {
            SetupPrefs.clearDefaultPickerLaunched(this)
            proceedToLanguage()
        } else {
            SetupPrefs.clearDefaultPickerLaunched(this)
            showSnackbar(getString(R.string.set_live_weather_as_default_home_prompt))
        }
    }

    override fun shouldHideNavigationBar(): Boolean = true

    override fun onBackPress(): Boolean = true

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
//        super.onBackPressed()
        // Back press is intentionally disabled on the onboarding permission screen.
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KEYCODE_BACK) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        if (savedInstanceState == null &&
            SetupPrefs.isDefaultPickerLaunched(this) &&
            !isDefaultHomeHeld()
        ) {
            SetupPrefs.clearDefaultPickerLaunched(this)
        }
        setupViews()
    }

    override fun onResume() {
        super.onResume()
        isOpeningLegalPage = false
        homeGuard.onResume()
    }

    override fun onPause() {
        homeGuard.onPause()
        super.onPause()
    }

    override fun onStop() {
        homeGuard.onStop()
        super.onStop()
    }

    override fun onUserLeaveHint() {
        homeGuard.onUserLeaveHint()
        super.onUserLeaveHint()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        homeGuard.onWindowFocusChanged(hasFocus)
    }

    override fun onDestroy() {
        homeGuard.onDestroy()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (homeGuard.dispatchKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    private fun setupViews() {
        binding.tvTermsOfUse.setOnClickListener {
            openLegalPage(R.string.terms_of_use_url)
        }
        binding.tvPrivacyPolicy.setOnClickListener {
            openLegalPage(R.string.privacy_policy_url)
        }
        binding.btnSetAsHomeApp.setOnClickListener {
            requestHomeRoleOrProceed()
        }
    }

    private fun requestHomeRoleOrProceed() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                SetupPrefs.markDefaultPickerLaunched(this)
                requestHomeRoleLauncher.launch(
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
                )
                return
            }
        }
        proceedToLanguage()
    }

    private fun isDefaultHomeHeld(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        return true
    }

    private fun proceedToLanguage() {
        SetupPrefs.clearDefaultPickerLaunched(this)
        when (SetupFlowLauncher.resolveNextStep(this)) {
            SetupFlowLauncher.SetupStep.LANGUAGE -> {
                launchActivity<LanguageActivity>(finishCurrent = true) {
                    putBoolean(LanguageActivity.EXTRA_SHOW_CONFIRM_HINT, true)
                }
            }
            SetupFlowLauncher.SetupStep.LOCATION -> {
                launchActivity<LocationPermissionActivity>(finishCurrent = true)
            }
            SetupFlowLauncher.SetupStep.MAIN_INTRO -> {
                launchActivity<MainActivity>(finishCurrent = true)
            }
            SetupFlowLauncher.SetupStep.COMPLETED -> {
                startActivity(
                    Intent(this, LauncherHostActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                )
                finish()
            }
            SetupFlowLauncher.SetupStep.LAUNCHER_PERMISSION -> Unit
        }
    }

    private fun openLegalPage(urlRes: Int) {
        isOpeningLegalPage = true
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(getString(urlRes)))
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            isOpeningLegalPage = false
            showSnackbar(getString(R.string.open_link_error))
        }
    }
}
