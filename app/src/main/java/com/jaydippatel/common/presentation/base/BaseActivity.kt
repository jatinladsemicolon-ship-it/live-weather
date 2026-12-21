package com.jaydippatel.common.presentation.base

import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.viewbinding.ViewBinding
import com.google.android.material.snackbar.Snackbar
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.common.extension.hideSystemNavigationBar
import javax.inject.Inject

abstract class BaseActivity<VB : ViewBinding> : AppCompatActivity() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private var _binding: VB? = null
    protected val binding: VB
        get() = _binding ?: throw IllegalStateException(
            "ViewBinding accessed before onCreate or after onDestroy"
        )

    /**
     * Provide the ViewBinding inflate function.
     * Example: `ActivityMainBinding::inflate`
     */
    abstract val bindingInflater: (LayoutInflater) -> VB

    // region Lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        _binding = bindingInflater(layoutInflater)
        setContentView(binding.root)
        setupWindowInsets()
        setupSystemBarTheme()
        setupBackPressHandler()
        onCreated(savedInstanceState)
    }

    /**
     * Called after binding is inflated, edge-to-edge is configured, and
     * system bars are themed. Use this instead of overriding [onCreate].
     */
    abstract fun onCreated(savedInstanceState: Bundle?)

    override fun onResume() {
        super.onResume()
        if (shouldHideNavigationBar()) {
            hideSystemNavigationBar()
            window.decorView.post { hideSystemNavigationBar() }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && shouldHideNavigationBar()) {
            hideSystemNavigationBar()
        }
    }

    override fun onDestroy() {
        _binding = null
        super.onDestroy()
    }

    // endregion

    // region Edge-to-Edge & Window Insets

    private fun setupWindowInsets() {
        val initialLeft = binding.root.paddingLeft
        val initialTop = binding.root.paddingTop
        val initialRight = binding.root.paddingRight
        val initialBottom = binding.root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val bottomInset = if (shouldHideNavigationBar() &&
                !insets.isVisible(WindowInsetsCompat.Type.navigationBars())
            ) {
                0
            } else {
                systemBars.bottom
            }
            view.setPadding(
                initialLeft + systemBars.left,
                initialTop + systemBars.top,
                initialRight + systemBars.right,
                initialBottom + bottomInset
            )
            insets
        }
    }

    // endregion

    // region System Bar Theming

    /**
     * The app uses light screen surfaces, so status-bar icons stay dark in every system theme.
     */
    protected open fun isLightStatusBar(): Boolean = true

    /**
     * Override to control whether navigation bar icons are dark (light background).
     * Default: auto-detects based on current night mode.
     */
    protected open fun isLightNavigationBar(): Boolean = !isNightMode()

    protected open fun shouldHideNavigationBar(): Boolean = false

    private fun setupSystemBarTheme() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightStatusBar()
        controller.isAppearanceLightNavigationBars = isLightNavigationBar()
        if (shouldHideNavigationBar()) {
            hideSystemNavigationBar()
            window.decorView.post { hideSystemNavigationBar() }
        }
    }

    private fun isNightMode(): Boolean {
        val nightMask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightMask == Configuration.UI_MODE_NIGHT_YES
    }

    // endregion

    // region Back Press Handling

    private fun setupBackPressHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!onBackPress()) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
    }

    /**
     * Called when the system back button is pressed.
     * @return `true` if the event was consumed (custom handling),
     *         `false` to allow default back behavior (pop fragment or finish).
     */
    protected open fun onBackPress(): Boolean = false

    // endregion

    // region Toast & Snackbar Utilities

    protected fun showToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
        Toast.makeText(this, message, duration).show()
    }

    protected fun showSnackbar(
        message: String,
        duration: Int = Snackbar.LENGTH_SHORT,
        actionText: String? = null,
        action: (() -> Unit)? = null
    ) {
        Snackbar.make(binding.root, message, duration).apply {
            if (actionText != null && action != null) {
                setAction(actionText) { action() }
            }
        }.show()
    }

    // endregion
}
