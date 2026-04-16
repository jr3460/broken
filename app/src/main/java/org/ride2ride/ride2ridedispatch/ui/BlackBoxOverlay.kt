package org.ride2ride.ride2ridedispatch.ui

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.ride2ride.ride2ridedispatch.database.RideLedgerHelper
import org.ride2ride.ride2ridedispatch.logic.TripData
import timber.log.Timber
import java.util.Locale

class BlackBoxOverlay(private val context: Context) : LifecycleOwner, SavedStateRegistryOwner {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val dbHelper = RideLedgerHelper.getInstance(context) // FIXED: Using Singleton
    private var composeView: ComposeView? = null

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle = lifecycleRegistry
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry

    private val overlayScope = CoroutineScope(Dispatchers.Main + Job())
    private var timeoutJob: Job? = null

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    @OptIn(ExperimentalFoundationApi::class)
    fun showOverlay(data: TripData) {
        if (data.context.contains("SILENT_COMMIT")) {
            dbHelper.insertFullTrip(data)
            Toast.makeText(context, "Trip Captured", Toast.LENGTH_SHORT).show()
            return
        }

        if (composeView != null) hide()

        val prefs = context.getSharedPreferences("Ride2Ride_Prefs", Context.MODE_PRIVATE)
        val greenThreshold = prefs.getString("green_threshold", "2.00")?.toDoubleOrNull() ?: 2.00
        val yellowThreshold = prefs.getString("yellow_threshold", "1.50")?.toDoubleOrNull() ?: 1.50

        val totalMiles = data.pDist + data.dDist
        val totalMinutes = data.pTime + data.dTime
        val pricePerMile = if (totalMiles > 0) data.fare / totalMiles else 0.0
        val pricePerMinute = if (totalMinutes > 0) data.fare / totalMinutes else 0.0

        val statusColor = when {
            pricePerMile >= greenThreshold -> Color.Green
            pricePerMile >= yellowThreshold -> Color.Yellow
            else -> Color.Red
        }

        composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@BlackBoxOverlay)
            setViewTreeSavedStateRegistryOwner(this@BlackBoxOverlay)

            setContent {
                Column(
                    modifier = Modifier
                        .background(Color.Black)
                        .padding(16.dp)
                        .combinedClickable(
                            onClick = { hide() },
                            onLongClick = {
                                if (!data.isVerified) {
                                    dbHelper.insertFullTrip(data)
                                    Toast.makeText(context, "Trip Saved to Ledger", Toast.LENGTH_SHORT).show()
                                }
                                hide()
                            }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (data.isVerified) {
                        // RECONCILIATION HUD: High-visibility confirmation
                        Text(
                            text = "PAYOUT VERIFIED",
                            color = Color.Green,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.W900
                        )
                        Text(
                            text = String.format(Locale.US, "$%.2f", data.fare),
                            color = Color.White,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.W900
                        )
                    } else {
                        // STANDARD OFFER HUD
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = String.format(Locale.US, "$%.2f", data.fare), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.W900)
                            Spacer(Modifier.width(16.dp))
                            Text(text = String.format(Locale.US, "★%.2f", data.rating), color = Color.Cyan, fontSize = 20.sp, fontWeight = FontWeight.W900)
                        }
                        Row {
                            Text(text = String.format(Locale.US, "$%.2f/mi", pricePerMile), color = statusColor, fontSize = 24.sp, fontWeight = FontWeight.W900)
                            Spacer(Modifier.width(12.dp))
                            Text(text = String.format(Locale.US, "$%.2f/min", pricePerMinute), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.W900)
                        }
                    }
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 150 }

        try {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            windowManager.addView(composeView, params)

            timeoutJob?.cancel()
            timeoutJob = overlayScope.launch {
                delay(if (data.isVerified) 3000L else 10000L) // Shorter timeout for verification
                hide()
            }
        } catch (e: Exception) { Timber.e(e) }
    }

    fun hide() {
        timeoutJob?.cancel()
        composeView?.let {
            it.disposeComposition()
            if (it.parent != null) windowManager.removeView(it)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            composeView = null
        }
    }
}