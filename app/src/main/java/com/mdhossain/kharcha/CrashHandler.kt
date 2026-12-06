package com.mdhossain.kharcha

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.io.File

/**
 * Last-resort crash reporter. Writes the stack trace to app storage, logs it,
 * and opens a screen where the user can copy or share it instead of silently
 * killing the app.
 */
class CrashHandler(private val context: Context) : Thread.UncaughtExceptionHandler {
    private val previous = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, error: Throwable) {
        val report = buildString {
            append("Kharcha crash report\n")
            append("Time: ${java.time.Instant.now()}\n")
            append("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.PRODUCT})\n")
            append("Android: ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}\n")
            append("App: com.mdhossain.kharcha 2.1\n")
            append("Thread: ${thread.name}\n\n")
            val sw = java.io.StringWriter()
            error.printStackTrace(java.io.PrintWriter(sw))
            append(sw.toString())
        }
        try {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            File(dir, "crash-report.txt").writeText(report)
        } catch (_: Exception) {
        }
        try {
            val intent = Intent(context, CrashActivity::class.java).apply {
                putExtra(CrashActivity.EXTRA_REPORT, report)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
        previous?.uncaughtException(thread, error) ?: Runtime.getRuntime().exit(1)
    }
}
