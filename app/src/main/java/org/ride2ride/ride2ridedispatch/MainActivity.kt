package org.ride2ride.ride2ridedispatch

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import org.ride2ride.ride2ridedispatch.services.BlackBoxService
import org.ride2ride.ride2ridedispatch.services.CompletedOverlayService
import org.ride2ride.ride2ridedispatch.ui.theme.Ride2RideDispatchTheme

class MainActivity : ComponentActivity() {

    // Launcher for Notification Permission (Android 13+)
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            Toast.makeText(this, "Notifications required for background services.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkNotificationPermission()

        setContent {
            Ride2RideDispatchTheme {
                // State tracking for UI feedback
                var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(this@MainActivity)) }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    DispatchDashboard(
                        modifier = Modifier.padding(innerPadding),
                        hasOverlay = hasOverlayPermission,
                        onOpenSettings = { openAccessibilitySettings() },
                        onOpenOverlaySettings = {
                            openOverlaySettings()
                            // Refresh state when they return
                            hasOverlayPermission = Settings.canDrawOverlays(this@MainActivity)
                        },
                        onStopAll = { stopAllServices() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Ensure the UI refreshes if permissions were granted while in Settings
        setContent {
            Ride2RideDispatchTheme {
                val hasOverlayPermission = Settings.canDrawOverlays(this)
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    DispatchDashboard(
                        modifier = Modifier.padding(innerPadding),
                        hasOverlay = hasOverlayPermission,
                        onOpenSettings = { openAccessibilitySettings() },
                        onOpenOverlaySettings = { openOverlaySettings() },
                        onStopAll = { stopAllServices() }
                    )
                }
            }
        }
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        startActivity(intent)
    }

    private fun openOverlaySettings() {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        startActivity(intent)
    }

    private fun stopAllServices() {
        // 1. Stop the foreground services we control
        stopService(Intent(this, BlackBoxService::class.java))
        stopService(Intent(this, CompletedOverlayService::class.java))

        // 2. Send a "Kill Switch" broadcast to the Scout Service
        // This tells the Scout to stop parsing/logging even if Accessibility is still "ON"
        val stopScoutIntent = Intent("org.ride2ride.ride2ridedispatch.STOP_SCOUT")
        sendBroadcast(stopScoutIntent)

        Toast.makeText(this, "All Systems Idle. Opening Settings...", Toast.LENGTH_SHORT).show()

        // 3. Open settings so you can manually toggle the Accessibility Switch off
        openAccessibilitySettings()
    }
}

@Composable
fun DispatchDashboard(
    modifier: Modifier = Modifier,
    hasOverlay: Boolean,
    onOpenSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onStopAll: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Ride2Ride Dispatch",
            fontSize = 28.sp,
            fontWeight = FontWeight.W900,
            color = Color(0xFFFFBF00),
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "SYSTEM STATUS: ACTIVE",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Green,
            modifier = Modifier.padding(bottom = 40.dp)
        )

        Button(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(vertical = 4.dp)
        ) {
            Text("1. ENABLE SCOUT")
        }

        Button(
            onClick = onOpenOverlaySettings,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (hasOverlay) Color(0xFF006600) else Color(0xFF444444)
            ),
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(vertical = 4.dp)
        ) {
            Text(if (hasOverlay) "2. BLACK BOX READY" else "2. ENABLE BLACK BOX")
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Master Kill Switch
        Button(
            onClick = onStopAll,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF880000)),
            modifier = Modifier.fillMaxWidth().height(120.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
        ) {
            Text("STOP ALL SERVICES", color = Color.White, fontWeight = FontWeight.W900, fontSize = 20.sp)
        }
    }
}