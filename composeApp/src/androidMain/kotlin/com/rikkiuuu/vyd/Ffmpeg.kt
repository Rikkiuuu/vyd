package com.rikkiuuu.vyd

import android.content.Context
import java.io.File
import java.io.IOException

/**
 * Runs the ffmpeg that comes with youtubedl-android. The library only guarantees it for
 * yt-dlp, so the file is searched for instead of assumed. If a library update moves it,
 * fix [find] and nothing else.
 */
object Ffmpeg {
    fun find(context: Context): File? {
        val native = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        if (native.isFile) return native
        val base = File(context.noBackupFilesDir, "youtubedl-android")
        return base.walkTopDown().firstOrNull { it.isFile && (it.name == "libffmpeg.so" || it.name == "ffmpeg") }
    }

    /** Blocks until ffmpeg ends. Throws with the end of ffmpeg's own output when it fails. */
    fun run(context: Context, args: List<String>) {
        val binary = find(context) ?: throw IOException("ffmpeg was not found inside the app")
        val builder = ProcessBuilder(listOf(binary.absolutePath) + args).redirectErrorStream(true)
        val libs = listOf(
            context.applicationInfo.nativeLibraryDir,
            File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib").path,
        ).filter { File(it).isDirectory }
        builder.environment()["LD_LIBRARY_PATH"] = (libs + listOfNotNull(System.getenv("LD_LIBRARY_PATH"))).joinToString(":")
        val process = try {
            builder.start()
        } catch (e: IOException) {
            throw IOException("could not start ffmpeg at ${binary.path}: ${e.message}", e)
        }
        val output = process.inputStream.bufferedReader().readText()
        val code = process.waitFor()
        if (code != 0) throw IOException("ffmpeg stopped with code $code: ${output.takeLast(300)}")
    }
}
