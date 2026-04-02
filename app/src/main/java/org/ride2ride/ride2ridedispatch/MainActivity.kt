package org.ride2ride.ride2ridedispatch

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.ride2ride.ride2ridedispatch.ui.theme.Ride2RideDispatchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Ride2RideDispatchTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    DispatchDashboard(
                        modifier = Modifier.padding(innerPadding),
                        onOpenSettings = { openAccessibilitySettings() },
                        onOpenOverlaySettings = { openOverlaySettings() }
                    )
                }
            }
        }
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        startActivity(intent)
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }
}

@Composable
fun DispatchDashboard(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Ride2Ride Dispatch: Scout Mode",
            modifier = Modifier.padding(16.dp)
        )

        Button(
            onClick = onOpenSettings,
            modifier = Modifier.padding(8.dp)
        ) {
            Text("Enable Scout (Accessibility)")
        }

        Button(
            onClick = onOpenOverlaySettings,
            modifier = Modifier.padding(8.dp)
        ) {
            Text("Enable Black Box (Overlay)")
        }
    }
}