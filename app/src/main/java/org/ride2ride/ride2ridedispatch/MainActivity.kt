package org.ride2ride.ride2ridedispatch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import org.ride2ride.ride2ridedispatch.ui.DashboardScreen
import org.ride2ride.ride2ridedispatch.ui.theme.Ride2RideDispatchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Ride2RideDispatchTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    // This "uses" the UI, which uses the Manager,
                    // which clears all remaining warnings!
                    DashboardScreen()
                }
            }
        }
    }
}