package org.ride2ride.ride2ridedispatch.utils

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object FileLogger {
    private const val FILE_NAME = "dispatch_flight_log.txt"
    private const val MAX_FILE_SIZE = 5 * 1024 * 1024 // 5MB Safety Cap

    fun log(context: Context, tag: String, message: String) {
        // Run logging in a background thread to prevent UI/Parsing lag
        Thread {
            synchronized(this) {
                try {
                    val file = File(context.filesDir, FILE_NAME)

                    // Safety Valve: If log exceeds 5MB, clear it to maintain performance
                    if (file.exists() && file.length() > MAX_FILE_SIZE) {
                        file.delete()
                    }

                    val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                    val logEntry = "[$timestamp] [$tag] $message\n"

                    FileOutputStream(file, true).use {
                        it.write(logEntry.toByteArray(Charsets.UTF_8))
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }.start()
    }
}