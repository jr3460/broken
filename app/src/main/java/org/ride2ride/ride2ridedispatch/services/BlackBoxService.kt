package org.ride2ride.ride2ridedispatch.services

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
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
import org.ride2ride.ride2ridedispatch.utils.ConfigurationManager
import timber.log.Timber
import java.util.Locale

class BlackBoxService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var configManager: ConfigurationManager
    private var composeView: ComposeView? = null

    private val fareState = mutableDoubleStateOf(0.0)
    private val surgeState = mutableDoubleStateOf(0.0)
    private val distanceState = mutableDoubleStateOf(0.0)
    private val timeState = mutableDoubleStateOf(0.0)
    private val rideTypeState = mutableStateOf("Uber")
    private val starRatingState = mutableStateOf("N/A")
    private val isRadarState = mutableStateOf(false)
    private val isMinimized = mutableStateOf(false)

    private val overlayReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            fareState.doubleValue = intent?.getDoubleExtra("fare", 0.0) ?: 0.0
            surgeState.doubleValue = intent?.getDoubleExtra("surge", 0.0) ?: 0.0
            distanceState.doubleValue = intent?.getDoubleExtra("distance", 0.0) ?: 0.0
            timeState.doubleValue = intent?.getDoubleExtra("time", 0.0) ?: 0.0
            rideTypeState.value = intent?.getStringExtra("ride_type") ?: "Uber"
            starRatingState.value = intent?.getStringExtra("star_rating") ?: "N/A"
            isRadarState.value = intent?.getBooleanExtra("is_radar", false) ?: false
            isMinimized.value = false

            Timber.d("Overlay broadcast received. Fare: $${fareState.doubleValue}, Distance: ${distanceState.doubleValue}mi, Radar: ${isRadarState.value}")
            showOverlay()
        }
    }

    override fun onCreate() {
        super.onCreate()
        Timber.d("BlackBoxService onCreate initialized.")
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        configManager = ConfigurationManager(this)
        startForegroundService()
        registerReceiver(overlayReceiver, IntentFilter("org.ride2ride.ride2ridedispatch.SHOW_OVERLAY"), RECEIVER_EXPORTED)
    }

    private fun startForegroundService() {
        val channelId = "dispatch_service"
        val channel = NotificationChannel(channelId, "Dispatch Active", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Ride2Ride Active")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
        Timber.i("BlackBox foreground service started.")
    }

    private fun showOverlay() {
        if (composeView != null && composeView!!.isAttachedToWindow) {
            Timber.d("Overlay already attached, skipping inflate.")
            return
        }

        val currentConfig = configManager.loadConfig()

        composeView = ComposeView(this).apply {
            setContent {
                val fare by fareState
                val surge by surgeState
                val distance by distanceState
                val time by timeState
                val rideType by rideTypeState
                val starRating by starRatingState
                val minimized by isMinimized

                val trueFare = fare - surge
                val perMilePay = if (distance > 0) trueFare / distance else 0.0
                val perHourPay = if (time > 0) (trueFare / time) * 60.0 else 0.0

                val displayColor = when {
                    perMilePay >= currentConfig.minGoalPerMile -> Color(0xFF00FF00)
                    perMilePay >= currentConfig.costPerMile -> Color(0xFFFFBF00)
                    else -> Color(0xFFFF0000)
                }

                val boxBackground = Color.Black.copy(alpha = 0.4f)

                if (!minimized) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 40.dp)
                            .clickable {
                                if (isRadarState.value) {
                                    Timber.d("Radar overlay clicked. Removing overlay.")
                                    removeOverlay()
                                } else {
                                    Timber.d("Overlay clicked. Minimizing.")
                                    isMinimized.value = true
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .background(boxBackground, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(rideType.uppercase(), fontSize = 11.sp, color = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("★ $starRating", fontSize = 11.sp, color = Color.Yellow)
                            }

                            Text(
                                text = "$${String.format(Locale.US, "%.2f", perMilePay)}/mi",
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Black,
                                color = displayColor
                            )

                            Text(
                                text = "$${String.format(Locale.US, "%.2f", perHourPay)}/hr",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = displayColor
                            )

                            // Fixed Warning: Removed redundant curly braces
                            Text(
                                text = "$distance mi | ${time.toInt()} min",
                                fontSize = 13.sp,
                                color = Color.LightGray
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .background(boxBackground)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("$rideType: $${String.format(Locale.US, "%.2f", perMilePay)}/mi", color = displayColor, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = {
                                Timber.d("Minimized overlay close button clicked.")
                                removeOverlay()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF880000))
                        ) { Text("X") }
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

        try {
            windowManager.addView(composeView, params)
            Timber.i("BlackBox overlay successfully added to WindowManager.")
        } catch (e: Exception) {
            Timber.e(e, "Failed to add BlackBox overlay view to WindowManager.")
        }
    }

    private fun removeOverlay() {
        composeView?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
                Timber.d("Overlay view removed from WindowManager.")
            }
            composeView = null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Timber.d("BlackBoxService destroyed.")
        unregisterReceiver(overlayReceiver)
        removeOverlay()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}