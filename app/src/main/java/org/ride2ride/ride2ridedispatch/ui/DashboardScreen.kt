package org.ride2ride.ride2ridedispatch.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.ride2ride.ride2ridedispatch.database.RideLedgerHelper
import timber.log.Timber
import java.util.Locale

@SuppressLint("BatteryLife")
@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { context.getSharedPreferences("Ride2Ride_Prefs", Context.MODE_PRIVATE) }
    val scrollState = rememberScrollState()
    val dbHelper = remember { RideLedgerHelper(context) }
    val mediaProjectionManager = remember { context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager }

    Timber.d("DashboardScreen Composable Initialized")

    // --- Permission States ---
    var overlayOk by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var accessibilityOk by remember { mutableStateOf(checkAccessibilityEnabled(context)) }
    var batteryOk by remember { mutableStateOf(checkBatteryOptimizations(context)) }
    var screenshotOk by rememberSaveable { mutableStateOf(false) }

    // --- Screen Capture Intent Launcher ---
    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Timber.i("Screen capture permission granted.")
            screenshotOk = true
        } else {
            Timber.w("Screen capture permission denied. Result Code: ${result.resultCode}")
        }
    }

    // --- Re-check settings when returning to app ---
    DisposableEffect(lifecycleOwner.lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayOk = Settings.canDrawOverlays(context)
                accessibilityOk = checkAccessibilityEnabled(context)
                batteryOk = checkBatteryOptimizations(context)
                Timber.i("Permissions Re-checked - Overlay: $overlayOk, Access: $accessibilityOk, Battery: $batteryOk")
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val allPermissionsOk = overlayOk && accessibilityOk && batteryOk && screenshotOk

    // --- Monitoring & Config States ---
    var isMonitoring by remember { mutableStateOf(prefs.getBoolean("isMonitoring", false)) }
    var topAnchor1 by remember { mutableStateOf(prefs.getString("top_anchor_1", "") ?: "") }
    var topAnchor2 by remember { mutableStateOf(prefs.getString("top_anchor_2", "") ?: "") }
    var bottomAnchor by remember { mutableStateOf(prefs.getString("bottom_anchor", "") ?: "") }

    // --- New Threshold States ---
    var greenThreshold by remember { mutableStateOf(prefs.getString("green_threshold", "2.00") ?: "2.00") }
    var yellowThreshold by remember { mutableStateOf(prefs.getString("yellow_threshold", "1.50") ?: "1.50") }

    var dailyTotal by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(Unit) {
        dailyTotal = dbHelper.getDailyFareTotal()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // --- Header ---
        Text(
            text = "Ride2Ride Dispatch",
            color = Color(0xFFFFD700), // Gold
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // --- Permission Status Bars ---
        if (!allPermissionsOk) {
            PermissionStatusBar("OVERLAY (UBER): ${if (overlayOk) "OK" else "REQUIRED"}", overlayOk) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri()))
            }
            PermissionStatusBar("ACCESSIBILITY (SCRAPER): ${if (accessibilityOk) "OK" else "REQUIRED"}", accessibilityOk) {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            PermissionStatusBar("BATTERY OPTIMIZATION: ${if (batteryOk) "OK" else "REQUIRED"}", batteryOk) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = "package:${context.packageName}".toUri()
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
            PermissionStatusBar("SCREENSHOT (MEDIA PROJECTION): ${if (screenshotOk) "OK" else "REQUIRED"}", screenshotOk) {
                screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        // --- Master Monitoring Button ---
        Button(
            onClick = {
                if (allPermissionsOk) {
                    isMonitoring = !isMonitoring
                    prefs.edit { putBoolean("isMonitoring", isMonitoring) }
                    Timber.i("Master Switch Toggled: isMonitoring=$isMonitoring")
                } else {
                    Timber.w("Master Switch blocked. Permissions incomplete.")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isMonitoring) Color.Green else Color.Red
            )
        ) {
            Text(
                text = if (isMonitoring) "STOP MONITORING" else "START MONITORING",
                color = if (isMonitoring) Color.Black else Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // --- Configuration Form ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1A1A), RoundedCornerShape(8.dp))
                .padding(16.dp)
        ) {
            // --- Anchors ---
            Text("OCR ANCHORS", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            AnchorField("Top Anchor word #1", topAnchor1) { topAnchor1 = it }
            AnchorField("Top Anchor word #2", topAnchor2) { topAnchor2 = it }
            AnchorField("Bottom Anchor word", bottomAnchor) { bottomAnchor = it }

            Spacer(modifier = Modifier.height(24.dp))

            // --- Thresholds ---
            Text("PRICING THRESHOLDS", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            NumberField("Green Target ($/mi)", greenThreshold) { greenThreshold = it }
            NumberField("Yellow Target ($/mi)", yellowThreshold) { yellowThreshold = it }

            Button(
                onClick = {
                    prefs.edit {
                        putString("top_anchor_1", topAnchor1)
                        putString("top_anchor_2", topAnchor2)
                        putString("bottom_anchor", bottomAnchor)
                        putString("green_threshold", greenThreshold)
                        putString("yellow_threshold", yellowThreshold)
                    }
                    Timber.i("Configuration Form Saved.")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333))
            ) {
                Text("SAVE CONFIGURATION", color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // --- Earnings Summary ---
        Text(
            text = String.format(Locale.US, "TOTAL EARNINGS: $%.2f", dailyTotal),
            color = Color(0xFFFFD700),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatItem("Rides", "---")
            StatItem("Distance", "--- mi")
            StatItem("Avg Rate", "$---/mi", Color.Green)
        }
    }
}

@Composable
fun PermissionStatusBar(label: String, isOk: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { if (!isOk) onClick() },
        color = if (isOk) Color.Green else Color.DarkGray,
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(12.dp),
            color = if (isOk) Color.Black else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun AnchorField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(label, color = Color.White, fontSize = 12.sp)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Green,
                unfocusedBorderColor = Color.DarkGray,
                cursorColor = Color.Green
            )
        )
    }
}

// Custom input field specifically invoking the decimal keyboard
@Composable
fun NumberField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(label, color = Color.White, fontSize = 12.sp)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Green,
                unfocusedBorderColor = Color.DarkGray,
                cursorColor = Color.Green
            )
        )
    }
}

@Composable
fun StatItem(label: String, value: String, color: Color = Color.White) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.Gray, fontSize = 12.sp)
        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

// --- Helper Functions ---
private fun checkAccessibilityEnabled(context: Context): Boolean {
    val expectedService = "${context.packageName}/${context.packageName}.services.ScoutAccessibilityService"
    val enabledServices = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return enabledServices?.contains(expectedService) == true
}

private fun checkBatteryOptimizations(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
}