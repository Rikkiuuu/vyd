package com.rikkiuuu.vyd

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import com.rikkiuuu.vyd.engine.SAVE_FAILED_MARKER
import com.rikkiuuu.vyd.model.MediaKind
import java.io.File

/** [location] is for people to read, [uri] is what the player opens. */
data class SavedFile(val location: String, val uri: String)

/** Copies a finished file into Movies/Vyd or Music/Vyd. No storage permission needed on Android 10+. */
object MediaSaver {
    fun save(context: Context, file: File, kind: MediaKind): SavedFile {
        try {
            val isAudio = kind == MediaKind.Audio
            val collection = if (isAudio) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val folder = (if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES) + "/Vyd"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeFor(file.extension, isAudio))
                put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(collection, values) ?: error("could not create the file")
            try {
                val out = resolver.openOutputStream(uri) ?: error("could not open the file")
                out.use { o -> file.inputStream().use { it.copyTo(o) } }
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            return SavedFile("$folder/${file.name}", uri.toString())
        } catch (e: Exception) {
            throw java.io.IOException("$SAVE_FAILED_MARKER: ${e.message}", e)
        }
    }

    private fun mimeFor(extension: String, isAudio: Boolean): String = when (extension.lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "opus", "ogg" -> "audio/ogg"
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> if (isAudio) "audio/webm" else "video/webm"
        else -> if (isAudio) "audio/mpeg" else "video/mp4"
    }
}
