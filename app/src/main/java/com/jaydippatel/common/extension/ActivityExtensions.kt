package com.jaydippatel.common.extension

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle

inline fun <reified T : Activity> Context.launchActivity(
    finishCurrent: Boolean = false,
    extras: Bundle.() -> Unit = {}
) {
    val intent = Intent(this, T::class.java).apply {
        val bundle = Bundle().apply(extras)
        if (!bundle.isEmpty) {
            putExtras(bundle)
        }
        if (this@launchActivity !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    startActivity(intent)
    if (finishCurrent && this is Activity) {
        finish()
    }
}

