package com.primeraapp.vaistudio.app

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** Resultado de una exportación, listo para guardar o compartir. */
data class ResultFile(val file: File, val mime: String, val label: String) {
    val isVideo get() = mime.startsWith("video")
    val isAudio get() = mime.startsWith("audio")
    val sizeMb get() = file.length() / 1_048_576.0
}

object Files {
    /** Guarda en Movies/ o Music/ con MediaStore (no requiere permisos en Android 10+). */
    fun saveToGallery(context: Context, r: ResultFile): Uri {
        val (collection, dir) = when {
            r.isVideo -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_MOVIES
            r.isAudio -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_MUSIC
            else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_DOWNLOADS
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, r.file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, r.mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/VideoAIStudio")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(collection, values) ?: error("No pude crear el archivo en el almacenamiento.")
        try {
            resolver.openOutputStream(uri)!!.use { out -> r.file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    fun shareIntent(context: Context, r: ResultFile): Intent {
        val uri = saveToGallery(context, r)
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = r.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            "Compartir",
        )
    }

    fun shareManyIntent(context: Context, rs: List<ResultFile>): Intent {
        val uris = ArrayList(rs.map { saveToGallery(context, it) })
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            "Compartir reels",
        )
    }

    /** Copia un audio elegido por el usuario a almacenamiento propio (no depende de permisos). */
    fun copyToApp(context: Context, uri: Uri, name: String): File {
        val dir = File(context.filesDir, "audio").apply { mkdirs() }
        val out = File(dir, "${System.currentTimeMillis()}_$name")
        context.contentResolver.openInputStream(uri)!!.use { i -> out.outputStream().use { i.copyTo(it) } }
        return out
    }

    fun audioDir(context: Context) = File(context.filesDir, "audio").apply { mkdirs() }
}
