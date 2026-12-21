package com.jaydippatel.liveweather.smsModule.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class AttachmentMetadata(
    val uri: String,
    val mimeType: String,
    val fileName: String?,
    val sizeBytes: Long,
    val exists: Boolean
)

interface AttachmentFileStore {
    fun resolveMetadata(uriString: String): AttachmentMetadata?
}

@Singleton
class AndroidAttachmentFileStore @Inject constructor(
    @ApplicationContext private val context: Context
) : AttachmentFileStore {

    override fun resolveMetadata(uriString: String): AttachmentMetadata? {
        if (uriString.isBlank()) return null
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        return when (uri.scheme) {
            "file" -> {
                val path = uri.path ?: return null
                val file = File(path)
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                AttachmentMetadata(
                    uri = uriString,
                    mimeType = mime,
                    fileName = file.name,
                    sizeBytes = if (file.exists()) file.length() else 0L,
                    exists = file.exists()
                )
            }
            "content" -> {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                var fileName: String? = null
                var size = 0L
                var exists = false
                runCatching {
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                exists = true
                                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (nameIdx >= 0) fileName = cursor.getString(nameIdx)
                                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                            }
                        }
                }
                AttachmentMetadata(
                    uri = uriString,
                    mimeType = mime,
                    fileName = fileName,
                    sizeBytes = size,
                    exists = exists
                )
            }
            else -> null
        }
    }
}
