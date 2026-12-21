package com.jaydippatel.liveweather.smsModule.presentation.settings

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsOverlayInstructionBinding

class OverlayInstructionActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySmsOverlayInstructionBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        binding = ActivitySmsOverlayInstructionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        with(binding) {
            rootOverlayGuide.setOnClickListener { finish() }
            layoutGuideCard.setOnClickListener { finish() }
            try {
                ivAppLogo.setImageDrawable(packageManager.getApplicationIcon(packageName))
            } catch (_: Exception) {
                ivAppLogo.setImageResource(R.mipmap.ic_launcher)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (Settings.canDrawOverlays(this)) {
            finish()
        }
    }

    companion object {
        fun createIntent(context: Context): Intent =
            Intent(context, OverlayInstructionActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
    }
}
