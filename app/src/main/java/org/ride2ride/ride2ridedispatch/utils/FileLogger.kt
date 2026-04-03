package org.ride2ride.ride2ridedispatch.utils

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/**
 * Simplicity Works: Error-Only Logger
 * This file stays silent unless a critical failure occurs in the
 * Sync, Database, or System services.
 */
object FileLogger {
    private const val ERROR_FILE = "dispatch_errors.txt"

    fun logError(context: Context, tag: String, errorMessage: String) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val logEntry = "[$timestamp] [$tag] ERROR: $errorMessage\n"

        try {
            // Saves to internal app storage: /data/user/0/org.ride2ride.ride2ridedispatch/files/
            val file = File(context.filesDir, ERROR_FILE)
            file.appendText(logEntry)
        } catch (e: Exception) {
            // Silent fail to ensure the main dispatch logic never crashes during a shift
        }
    }
}