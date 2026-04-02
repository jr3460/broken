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
import org.ride2ride.ride2ridedispatch.database.RideLedgerHelper

class BlackBoxService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private lateinit var dbHelper: RideLedgerHelper
    private val TAG = "R2R_BlackBox"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        dbHelper = RideLedgerHelper(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fare = intent?.getStringExtra("FARE") ?: ""
        val time = intent?.getStringExtra("TIME") ?: ""
        val dist = intent?.getStringExtra("DIST") ?: ""
        val rating = intent?.getStringExtra("RATING") ?: ""

        if (fare.isNotEmpty()) {
            showOverlay(fare, time, dist, rating)
        }
        return START_NOT_STICKY
    }

    private fun showOverlay(fare: String, time: String, dist: String, rating: String) {
        if (overlayView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        val acceptButton = Button(this).apply {
            text = "ACCEPT RIDE: $fare"
            setBackgroundColor(android.graphics.Color.RED)
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                // 1. SAVE TO TABLET LEDGER
                dbHelper.saveTrip(fare, time, dist, rating)
                Log.d(TAG, "Data Locked to Tablet Ledger.")

                // 2. TRIGGER THE "COMPLETED" OVERLAY
                val nextIntent = Intent(this@BlackBoxService, CompletedOverlayService::class.java)
                startService(nextIntent)

                // 3. REMOVE ACCEPT BUTTON
                stopSelf()
            }
        }

        overlayView = acceptButton
        windowManager.addView(overlayView, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let { windowManager.removeView(it) }
    }
}