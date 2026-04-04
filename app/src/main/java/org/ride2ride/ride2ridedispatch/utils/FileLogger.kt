package org.ride2ride.ride2ridedispatch.utils

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object FileLogger {
    private const val FILE_NAME = "dispatch_flight_log.txt"

    fun log(context: Context, tag: String, message: String) {
        try {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            val logEntry = "[$timestamp] [$tag] $message\n"

            val file = File(context.filesDir, FILE_NAME)
            FileOutputStream(file, true).use {
                it.write(logEntry.toByteArray())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}