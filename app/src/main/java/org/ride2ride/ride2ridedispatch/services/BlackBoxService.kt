package org.ride2ride.ride2ridedispatch.services

import android.app.*
import android.content.*
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import org.ride2ride.ride2ridedispatch.utils.FileLogger

class BlackBoxService : Service() {

    private lateinit var windowManager: WindowManager
    private var composeView: ComposeView? = null
    private val fareState = mutableStateOf(0.0)
    private val surgeState = mutableStateOf(0.0)
    private val isRadarState = mutableStateOf(false)
    private val isMinimized = mutableStateOf(false)

    private val overlayReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            fareState.value = intent?.getDoubleExtra("fare", 0.0) ?: 0.0
            surgeState.value = intent?.getDoubleExtra("surge", 0.0) ?: 0.0
            isRadarState.value = intent?.getBooleanExtra("is_radar", false) ?: false
            isMinimized.value = false
            showOverlay()
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundService()
        registerReceiver(overlayReceiver, IntentFilter("org.ride2ride.ride2ridedispatch.SHOW_OVERLAY"), RECEIVER_EXPORTED)
        FileLogger.log(this, "BLACKBOX", "Service Active.")
    }

    private fun startForegroundService() {
        val channelId = "dispatch_service"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Dispatch Active", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Ride2Ride Dispatch Active")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
        startForeground(1, notification)
    }

    private fun showOverlay() {
        removeOverlay()
        composeView = ComposeView(this).apply {
            setContent {
                val fare by fareState
                val surge by surgeState
                val minimized by isMinimized

                if (!minimized) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 40.dp)
                            .clickable {
                                if (isRadarState.value) {
                                    FileLogger.log(context, "BLACKBOX", "Radar Dismissed.")
                                    removeOverlay()
                                } else {
                                    FileLogger.log(context, "BLACKBOX", "Minimized to Bar.")
                                    isMinimized.value = true
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isRadarState.value) "RADAR: $${String.format("%.2f", fare)}" else "OFFER: $${String.format("%.2f", fare)}",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.W900,
                                color = Color(0xFFFFBF00)
                            )
                            Text("Tap to minimize", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(55.dp)
                            .background(Color.Black.copy(alpha = 0.85f))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Active: $${String.format("%.2f", fare)}", color = Color(0xFFFFBF00), fontWeight = FontWeight.Bold)
                        Row {
                            Button(
                                onClick = {
                                    FileLogger.log(context, "BLACKBOX", "Syncing Completed Ride.")
                                    syncAndClose(fare, surge)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF008800)),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) { Text("DONE", color = Color.White) }

                            Spacer(modifier = Modifier.width(8.dp))

                            Button(
                                onClick = {
                                    FileLogger.log(context, "BLACKBOX", "Ride Cancelled.")
                                    removeOverlay()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF880000)),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) { Text("X", color = Color.White) }
                        }
                    }
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP
            y = 250
        }
        windowManager.addView(composeView, params)
    }

    private fun syncAndClose(fare: Double, surge: Double) {
        val intent = Intent(this, CompletedOverlayService::class.java).apply {
            putExtra("fare", fare)
            putExtra("surge", surge)
        }
        startService(intent)
        removeOverlay()
    }

    private fun removeOverlay() {
        composeView?.let {
            if (it.isAttachedToWindow) windowManager.removeView(it)
            composeView = null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(overlayReceiver)
        removeOverlay()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}