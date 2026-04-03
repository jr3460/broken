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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    DispatchDashboard(
                        modifier = Modifier.padding(innerPadding),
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
        // Stop the active overlays
        stopService(Intent(this, BlackBoxService::class.java))
        stopService(Intent(this, CompletedOverlayService::class.java))

        Toast.makeText(this, "Overlays Stopped. Opening Settings...", Toast.LENGTH_SHORT).show()

        // Open settings so you can toggle the Scout OFF
        openAccessibilitySettings()
    }
}

@Composable
fun DispatchDashboard(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onStopAll: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Ride2Ride Dispatch: Scout Mode",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            Text("Enable Scout (Accessibility)")
        }

        Button(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            Text("Enable Black Box (Overlay)")
        }

        // The "Master Switch" we discussed
        Button(
            onClick = onStopAll,
            colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
            modifier = Modifier.fillMaxWidth().height(100.dp).padding(top = 32.dp)
        ) {
            Text("STOP ALL SERVICES", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}