package com.mdhossain.kharcha

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
            append("App: ${context.packageName} ${appVersion()}\n")
            append("Thread: ${thread.name}\n\n")
            val sw = java.io.StringWriter()
            error.printStackTrace(java.io.PrintWriter(sw))
            append(sw.toString())
        }
        Log.e(TAG, report, error)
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

    /**
     * Reads the version actually installed, so the report cannot drift from the
     * build it came from the way a hardcoded string did in 2.1/2.2.
     */
    private fun appVersion(): String = try {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName} (${info.versionCode})"
    } catch (_: Exception) {
        "unknown"
    }

    companion object {
        private const val TAG = "Kharcha"
    }
}
