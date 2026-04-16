package org.ride2ride.ride2ridedispatch.utils

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import timber.log.Timber
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@SuppressLint("LogNotTimber")
class FileLoggingTree(private val context: Context) : Timber.DebugTree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        // Only log Warnings and Errors to the local file to prevent storage bloat
        if (priority == Log.VERBOSE || priority == Log.DEBUG || priority == Log.INFO) {
            return
        }

        try {
            val fileName = "ScoutService_CrashLog.txt"
            val file = File(context.filesDir, fileName)
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val logPriority = when (priority) {
                Log.WARN -> "WARN"
                Log.ERROR -> "ERROR"
                else -> "LOG"
            }

            FileWriter(file, true).use { writer ->
                writer.append("[$timestamp] $logPriority/$tag: $message\n")
                t?.let { writer.append("${it.stackTraceToString()}\n") }
            }
        } catch (e: Exception) {
            Log.e("FileLoggingTree", "Error writing log to file", e)
        }
    }
}