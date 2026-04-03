package org.ride2ride.ride2ridedispatch.services

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.*
import android.widget.Button
import org.ride2ride.ride2ridedispatch.utils.FileLogger
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class CompletedOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 100
        }

        val fare = intent?.getStringExtra("FARE") ?: ""
        val pTime = intent?.getStringExtra("P_TIME") ?: ""
        val pDist = intent?.getStringExtra("P_DIST") ?: ""
        val tTime = intent?.getStringExtra("T_TIME") ?: ""
        val tDist = intent?.getStringExtra("T_DIST") ?: ""
        val surge = intent?.getStringExtra("SURGE") ?: ""
        val rate = intent?.getStringExtra("RATE") ?: ""

        val syncButton = Button(this).apply {
            text = "FINISH & SYNC: $fare"
            setBackgroundColor(Color.DKGRAY)
            setTextColor(Color.CYAN)
            alpha = 0.8f

            // Handle Dragging
            setOnTouchListener(object : View.OnTouchListener {
                private var initialX = 0
                private var initialY = 0
                private var initialTouchX = 0f
                private var initialTouchY = 0f

                override fun onTouch(v: View, event: MotionEvent): Boolean {
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            initialX = params.x
                            initialY = params.y
                            initialTouchX = event.rawX
                            initialTouchY = event.rawY
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            params.x = initialX + (event.rawX - initialTouchX).toInt()
                            params.y = initialY + (event.rawY - initialTouchY).toInt()
                            windowManager.updateViewLayout(overlayView, params)
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            // If it's a quick tap without much movement, perform the sync
                            val diffX = Math.abs(event.rawX - initialTouchX)
                            val diffY = Math.abs(event.rawY - initialTouchY)
                            if (diffX < 10 && diffY < 10) {
                                syncData(fare, pDist, pTime, tDist, tTime, surge, rate)
                                overlayView?.let { windowManager.removeView(it) }
                                overlayView = null
                                stopSelf()
                            }
                            return true
                        }
                    }
                    return false
                }
            })
        }

        overlayView = syncButton
        windowManager.addView(overlayView, params)
        return START_STICKY
    }

    private fun syncData(f: String, pd: String, pt: String, td: String, tt: String, s: String, r: String) {
        thread {
            try {
                val conn = URL("https://ride2ride.org/api/dispatch/receive").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                val json = """{"fare":"$f","pDist":"$pd","pTime":"$pt","tDist":"$td","tTime":"$tt","surge":"$s","rate":"$r"}"""
                conn.outputStream.write(json.toByteArray())
                if (conn.responseCode != 200) FileLogger.logError(this, "SYNC", "Code: ${conn.responseCode}")
            } catch (e: Exception) {
                FileLogger.logError(this, "NET", e.message ?: "Sync Failed")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let { windowManager.removeView(it) }
    }
}