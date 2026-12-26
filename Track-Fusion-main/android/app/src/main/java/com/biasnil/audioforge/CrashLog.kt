package com.biasnil.audioforge

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File

/**
 * Android 10 port debugging aid: saves the stack trace of a crash to
 * crash.txt (in the app's folder under Android/data/.../files) and shows it
 * with a Copy button the next time the app opens.
 */
object CrashLog {
    private const val FILE_NAME = "crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val report = buildString {
                    append("Track Fusion crash\n")
                    append("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}\n")
                    append("Thread: ${thread.name}\n\n")
                    append(Log.getStackTraceString(error))
                }
                file(app).writeText(report)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun file(context: Context) = File(context.getExternalFilesDir(null) ?: context.filesDir, FILE_NAME)

    /** If the app crashed last time, shows the saved report (Copy / Dismiss). */
    fun showPending(activity: Activity) {
        val file = file(activity)
        val report = runCatching { if (file.exists()) file.readText() else null }.getOrNull() ?: return
        AlertDialog.Builder(activity)
            .setTitle("Track Fusion crashed last time")
            .setMessage(report.take(3500))
            .setPositiveButton("Copy") { _, _ ->
                val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Crash report", report))
                file.delete()
            }
            .setNegativeButton("Dismiss") { _, _ -> file.delete() }
            .show()
    }
}
