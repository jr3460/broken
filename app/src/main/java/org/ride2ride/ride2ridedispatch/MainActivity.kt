package org.ride2ride.ride2ridedispatch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import org.ride2ride.ride2ridedispatch.ui.DashboardScreen
import org.ride2ride.ride2ridedispatch.ui.theme.Ride2RideDispatchTheme
import timber.log.Timber

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Timber.d("MainActivity created - App launched")

        // This ensures the tactical UI fills the RT 7 screen properly
        enableEdgeToEdge()

        setContent {
            Ride2RideDispatchTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DashboardScreen()
                }
            }
        }
    }
}