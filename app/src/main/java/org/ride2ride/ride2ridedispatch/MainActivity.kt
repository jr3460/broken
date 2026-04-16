package org.ride2ride.ride2ridedispatch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.edit
import org.ride2ride.ride2ridedispatch.database.RideLedgerHelper
import org.ride2ride.ride2ridedispatch.ui.DashboardScreen
import org.ride2ride.ride2ridedispatch.ui.theme.Ride2RideDispatchTheme
import timber.log.Timber

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize the Singleton data vault
        val ledgerHelper = RideLedgerHelper.getInstance(this)

        // Ensures the tactical UI fills the RT 7 screen properly
        enableEdgeToEdge()

        setContent {
            Ride2RideDispatchTheme {
                // FIXED: Removed "Context." to resolve the redundant qualifier warning
                val prefs = remember { getSharedPreferences("Ride2Ride_Prefs", MODE_PRIVATE) }

                var isMonitoring by remember {
                    mutableStateOf(prefs.getBoolean("isMonitoring", false))
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DashboardScreen(
                        ledgerHelper = ledgerHelper,
                        isMonitoring = isMonitoring,
                        onToggleMonitoring = { newValue ->
                            isMonitoring = newValue

                            // Using KTX extension for cleaner preference editing
                            prefs.edit { putBoolean("isMonitoring", newValue) }

                            Timber.i("Monitoring State Changed: $newValue")
                        }
                    )
                }
            }
        }
    }
}