package com.primeraapp.vaistudio.media

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.primeraapp.vaistudio.core.MediaAsset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Lee metadatos de videos elegidos por el usuario (Storage Access Framework).
 * No copia ni carga el archivo: solo conserva el permiso persistente sobre el Uri.
 */
class MediaImporter(private val context: Context) {

    suspend fun import(uri: Uri): Result<MediaAsset> = withContext(Dispatchers.IO) {
        runCatching {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } // algunos proveedores no lo permiten; el Uri sigue valiendo en esta sesión

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                fun meta(key: Int) = retriever.extractMetadata(key)
                val duration = meta(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    ?: error("No pude leer la duración. ¿Es un video válido?")
                var w = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                var h = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (rotation == 90 || rotation == 270) { val t = w; w = h; h = t }
                if (w == 0 || h == 0) error("El archivo no tiene pista de video.")

                val (name, size) = queryNameAndSize(uri)
                MediaAsset(
                    id = UUID.randomUUID().toString(),
                    uri = uri.toString(),
                    displayName = name,
                    durationMs = duration,
                    width = w,
                    height = h,
                    sizeBytes = size,
                )
            } finally {
                retriever.release()
            }
        }
    }

    private fun queryNameAndSize(uri: Uri): Pair<String, Long> {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val s = c.getColumnIndex(OpenableColumns.SIZE)
                return (if (n >= 0) c.getString(n) else null ?: "video") to
                    (if (s >= 0) c.getLong(s) else 0L)
            }
        }
        return "video" to 0L
    }
}
