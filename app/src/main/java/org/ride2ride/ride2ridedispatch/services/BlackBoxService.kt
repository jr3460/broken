package org.ride2ride.ride2ridedispatch.services

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.toColorInt
import java.util.Locale

class BlackBoxService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private val timeoutHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_SERVICE") {
            removeOverlayAndStop()
            return START_NOT_STICKY
        }
        showBlackBox(intent)
        return START_STICKY
    }

    @SuppressLint("SetTextI18n", "DefaultLocale")
    private fun showBlackBox(data: Intent?) {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (overlayView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        // 1. Data Extraction
        val totalOffer = data?.getStringExtra("FARE")?.toDoubleOrNull() ?: 0.0
        val surgeVal = data?.getStringExtra("SURGE")?.toDoubleOrNull() ?: 0.0
        val pDist = data?.getStringExtra("P_DIST")?.toDoubleOrNull() ?: 0.0
        val tDist = data?.getStringExtra("T_DIST")?.toDoubleOrNull() ?: 0.0
        val pTime = data?.getStringExtra("P_TIME")?.toDoubleOrNull() ?: 0.0
        val tTime = data?.getStringExtra("T_TIME")?.toDoubleOrNull() ?: 0.0
        val rideType = data?.getStringExtra("TYPE") ?: "Uber"

        // 2. The "True Fare" Math
        val trueFare = totalOffer - surgeVal
        val totalMiles = pDist + tDist
        val totalMinutes = pTime + tTime

        val ppm = if (totalMiles > 0.1) trueFare / totalMiles else 0.0
        val ppMin = if (totalMinutes > 0.1) trueFare / totalMinutes else 0.0

        // 3. Threshold Color Logic (Using the .toColorInt() shortcut it wanted)
        val boxColor = when {
            ppm >= 1.00 -> "#1B5E20".toColorInt() // Green
            ppm >= 0.75 -> "#F9A825".toColorInt() // Yellow
            else -> "#B71C1C".toColorInt()        // Red
        }

        // 4. UI Assembly
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(40, 40, 40, 40)
        }

        val headerText = TextView(this).apply {
            // Using String.format(Locale.US, ...) clears the "Default Locale" warnings
            val line1 = "$rideType | Surge: $${String.format(Locale.US, "%.2f", surgeVal)}"
            val line2 = "True Fare: $${String.format(Locale.US, "%.2f", trueFare)}"
            text = "$line1\n$line2"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
        }

        val actionButton = Button(this).apply {
            val mainText = "ACCEPT: $${String.format(Locale.US, "%.2f", totalOffer)}"
            val statsText = "$${String.format(Locale.US, "%.2f", ppm)}/mi | $${String.format(Locale.US, "%.2f", ppMin)}/min"
            text = "$mainText\n$statsText"
            setBackgroundColor(boxColor)
            setTextColor(Color.WHITE)
            textSize = 22f
            setPadding(30, 30, 30, 30)

            setOnClickListener {
                val syncIntent = Intent(this@BlackBoxService, CompletedOverlayService::class.java).apply {
                    data?.let { putExtras(it) }
                    putExtra("TRUE_FARE", String.format(Locale.US, "%.2f", trueFare))
                    putExtra("PPM", String.format(Locale.US, "%.2f", ppm))
                }
                startService(syncIntent)
                removeOverlayAndStop()
            }
        }

        layout.addView(headerText)
        layout.addView(actionButton)
        overlayView = layout
        windowManager?.addView(overlayView, params)

        timeoutHandler.postDelayed({ removeOverlayAndStop() }, 30000)
    }

    private fun removeOverlayAndStop() {
        overlayView?.let { if (it.isAttachedToWindow) windowManager?.removeView(it) }
        overlayView = null
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        timeoutHandler.removeCallbacksAndMessages(null)
    }
}