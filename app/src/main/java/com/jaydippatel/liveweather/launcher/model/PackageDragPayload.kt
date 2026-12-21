package com.jaydippatel.liveweather.launcher.model

import android.content.ClipData
import android.content.ClipDescription
import android.os.Build
import android.os.PersistableBundle
import android.view.DragEvent

/**
 * Payload for drag-and-drop operations between launcher screens.
 * Tracks the dragged app package, source location, and folder context.
 */
data class PackageDragPayload(
    val packageName: String,
    val sourceType: String,
    val sourceFolderId: Long? = null
) {
    companion object {
        const val SOURCE_ALL_APPS = "ALL_APPS"
        const val SOURCE_HOME_SCREEN = "HOME_SCREEN"
        const val SOURCE_HOME_FOLDER = "HOME_FOLDER"
        const val SOURCE_FOLDER = "FOLDER"

        const val CLIP_LABEL = "launcher_package"
        const val KEY_PACKAGE = "packageName"
        const val KEY_SOURCE_TYPE = "sourceType"
        const val KEY_FOLDER_ID = "sourceFolderId"

        fun fromDragEvent(event: DragEvent): PackageDragPayload? {
            (event.localState as? PackageDragPayload)
                ?.takeIf { it.packageName.isNotBlank() }
                ?.let { return it }

            extrasFrom(event)?.let { extras ->
                val pkg = extras.getString(KEY_PACKAGE).orEmpty()
                if (pkg.isNotBlank()) {
                    val folderId = if (extras.containsKey(KEY_FOLDER_ID)) extras.getLong(KEY_FOLDER_ID) else null
                    return PackageDragPayload(
                        packageName = pkg,
                        sourceType = extras.getString(KEY_SOURCE_TYPE) ?: SOURCE_ALL_APPS,
                        sourceFolderId = folderId?.takeIf { it > 0L }
                    )
                }
            }

            val clipText = try {
                event.clipData?.getItemAt(0)?.text?.toString().orEmpty()
            } catch (_: Exception) {
                ""
            }
            val fromClip = when {
                clipText.startsWith("package:") -> clipText.removePrefix("package:")
                clipText.startsWith("home_app_pkg") -> ""
                else -> clipText
            }.trim()
            val fromState = (event.localState as? String).orEmpty().trim()
            val pkg = fromClip.ifBlank { fromState }
            if (pkg.isBlank()) return null
            return PackageDragPayload(pkg, SOURCE_ALL_APPS)
        }

        fun toClipData(payload: PackageDragPayload): ClipData {
            val extras = PersistableBundle().apply {
                putString(KEY_PACKAGE, payload.packageName)
                putString(KEY_SOURCE_TYPE, payload.sourceType)
                payload.sourceFolderId?.let { putLong(KEY_FOLDER_ID, it) }
            }
            val description = ClipDescription(
                CLIP_LABEL,
                arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN)
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                description.extras = extras
            }
            return ClipData(description, ClipData.Item(payload.packageName))
        }

        private fun extrasFrom(event: DragEvent): PersistableBundle? {
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    event.clipDescription?.extras
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
