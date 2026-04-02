package org.ride2ride.ride2ridedispatch.services

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class CompletedOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private val TAG = "R2R_Completed"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        showCompletedButton()
    }

    private fun showCompletedButton() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = 50
            y = 200
            alpha = 0.6f // Translucent (Z:50)
        }

        val syncButton = Button(this).apply {
            text = "FINISH & SYNC"
            setBackgroundColor(android.graphics.Color.DKGRAY)
            setTextColor(android.graphics.Color.CYAN)
            setOnClickListener {
                Log.d(TAG, "Syncing ride data to Drupal...")
                syncDataToDrupal()
                stopSelf() // Remove button once clicked
            }
        }

        overlayView = syncButton
        windowManager.addView(overlayView, params)
    }

    private fun syncDataToDrupal() {
        // Run network task off the main thread to prevent UI freezing
        thread {
            try {
                // Bridge to the Drupal VPS
                val url = URL("https://ride2ride.org/api/dispatch/receive")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")

                val jsonPayload = "{\"status\": \"completed\", \"tablet\": \"Oukitel-RT7\"}"
                conn.outputStream.write(jsonPayload.toByteArray())

                if (conn.responseCode == 200) {
                    Log.d(TAG, "Sync Successful: Drupal Vault Updated.")
                } else {
                    Log.e(TAG, "Sync Failed: ${conn.responseCode}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Network Error: ${e.message}")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let { windowManager.removeView(it) }
    }
}