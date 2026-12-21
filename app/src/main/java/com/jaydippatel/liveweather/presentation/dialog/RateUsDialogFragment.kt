package com.jaydippatel.liveweather.presentation.dialog

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RatingBar
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.databinding.DialogRateUsBinding
import com.jaydippatel.liveweather.presentation.splash.SplashViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class RateUsDialogFragment : DialogFragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private var _binding: DialogRateUsBinding? = null
    private val binding: DialogRateUsBinding
        get() = _binding ?: throw IllegalStateException(
            "ViewBinding accessed before onCreateView or after onDestroyView"
        )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogRateUsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isCancelable = true

        binding.btnCloseRateUs.setOnClickListener { dismiss() }
        binding.ratingBarRateUs.onRatingBarChangeListener =
            RatingBar.OnRatingBarChangeListener { _, rating, fromUser ->
                if (!fromUser) return@OnRatingBarChangeListener

                val selectedRating = rating.toInt().coerceIn(1, 5)
                if (selectedRating == 5) {
                    openPlayStoreAndComplete()
                } else {
                    openFeedbackEmailAndComplete(selectedRating)
                }
            }
    }

    private fun openPlayStoreAndComplete() {
        val packageName = requireContext().packageName
        val marketUri = Uri.parse("market://details?id=$packageName")
        val webUri = Uri.parse("https://play.google.com/store/apps/details?id=$packageName")

        try {
            startActivity(Intent(Intent.ACTION_VIEW, marketUri))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (_: ActivityNotFoundException) {
                completeAndDismiss()
                return
            }
        }

        completeAndDismiss()
    }

    private fun openFeedbackEmailAndComplete(rating: Int) {
        val recipient = getString(R.string.rate_us_feedback_email)
        val subject = getString(R.string.rate_us_feedback_subject)
        val body = getString(R.string.rate_us_feedback_body, rating)

        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }

        val gmailIntent = Intent(emailIntent).setPackage(GMAIL_PACKAGE)
        try {
            startActivity(gmailIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(
                    Intent.createChooser(
                        emailIntent,
                        getString(R.string.rate_us_email_chooser)
                    )
                )
            } catch (_: ActivityNotFoundException) {
                completeAndDismiss()
                return
            }
        }

        completeAndDismiss()
    }

    private fun completeAndDismiss() {
        viewLifecycleOwner.lifecycleScope.launch {
            appPreferences.putBoolean(SplashViewModel.KEY_RATE_US_COMPLETED, true)
            dismissAllowingStateLoss()
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            val width = (resources.displayMetrics.widthPixels * 0.90f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val TAG = "RateUsDialog"
        private const val GMAIL_PACKAGE = "com.google.android.gm"
    }
}
