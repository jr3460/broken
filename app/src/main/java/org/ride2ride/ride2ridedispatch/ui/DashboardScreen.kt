package org.ride2ride.ride2ridedispatch.ui

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import org.ride2ride.ride2ridedispatch.database.RideLedgerHelper
import org.ride2ride.ride2ridedispatch.logic.TripData

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val ledger = RideLedgerHelper.getInstance(context)
    val prefs = context.getSharedPreferences("Ride2Ride_Prefs", Context.MODE_PRIVATE)

    // Reactive State - Fixed: Using specific double state and KTX imports
    var isMonitoring by remember { mutableStateOf(prefs.getBoolean("isMonitoring", false)) }
    var dailyTotal by remember { mutableDoubleStateOf(ledger.getDailyFareTotal()) }
    var tripList by remember { mutableStateOf(emptyList<TripData>()) }
    var activeShiftId by remember { mutableStateOf(prefs.getString("active_shift_id", "OFFLINE") ?: "OFFLINE") }

    // Anchor States
    var topAnchor1 by remember { mutableStateOf(prefs.getString("top_anchor_1", "UberX, Comfort") ?: "") }
    var topAnchor2 by remember { mutableStateOf(prefs.getString("top_anchor_2", "Electric") ?: "") }
    var botAnchor by remember { mutableStateOf(prefs.getString("bottom_anchor", "Pickup, Dropoff") ?: "") }

    // Collect updates from Ledger Flow
    LaunchedEffect(Unit) {
        ledger.tripUpdates.collect {
            dailyTotal = ledger.getDailyFareTotal()
            tripList = ledger.getAllTripsForDay()
        }
    }

    // Initial Load
    LaunchedEffect(Unit) {
        tripList = ledger.getAllTripsForDay()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212)) // Tactical Black
            .padding(16.dp)
    ) {
        // --- HEADER: ACTIVE SHIFT & EARNINGS ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically // FIXED Typo
        ) {
            Column(
                modifier = Modifier.combinedClickable(
                    onClick = { /* Standard Tap */ },
                    onLongClick = {
                        val newId = "SHIFT_${System.currentTimeMillis()}"
                        activeShiftId = newId
                        prefs.edit { putString("active_shift_id", newId) } // FIXED: KTX syntax
                    }
                )
            ) {
                Text("SHIFT STATUS", color = Color.Gray, fontSize = 12.sp)
                Text(
                    text = if (activeShiftId == "OFFLINE") "OFFLINE" else "ACTIVE: ${activeShiftId.takeLast(6)}",
                    color = if (activeShiftId == "OFFLINE") Color.Red else Color.Green,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text("TODAY'S PAYOUT", color = Color.Gray, fontSize = 12.sp)
                Text(
                    text = "$${"%.2f".format(dailyTotal)}",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 32.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- MONITORING TOGGLE ---
        Button(
            onClick = {
                isMonitoring = !isMonitoring
                prefs.edit { putBoolean("isMonitoring", isMonitoring) } // FIXED: KTX syntax
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isMonitoring) Color(0xFFD32F2F) else Color(0xFF388E3C)
            )
        ) {
            Text(
                text = if (isMonitoring) "STOP MONITORING" else "START MONITORING",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- TRIP LEDGER LIST ---
        Text("RECENT TRIPS (4AM RESET)", color = Color.Gray, fontWeight = FontWeight.Bold)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(tripList) { trip ->
                TripRow(trip = trip, onDelete = { ledger.deleteTrip(trip.uuid) })
            }
        }

        // --- SETTINGS DRAWER / ANCHORS ---
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("OCR ANCHOR CONFIGURATION", color = Color.Magenta, fontSize = 10.sp, fontWeight = FontWeight.Bold)

                AnchorField("Top Anchor 1", topAnchor1) {
                    topAnchor1 = it
                    prefs.edit { putString("top_anchor_1", it) }
                }

                AnchorField("Top Anchor 2 (Electric/Green)", topAnchor2) { // FIXED: Added missing field
                    topAnchor2 = it
                    prefs.edit { putString("top_anchor_2", it) }
                }

                AnchorField("Bottom Anchor (Status)", botAnchor) {
                    botAnchor = it
                    prefs.edit { putString("bottom_anchor", it) }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { /* Launcher logic for Simulator */ },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF673AB7))
                ) {
                    Text("RUN SIMULATOR (DRY RUN)")
                }
            }
        }
    }
}

@Composable
fun TripRow(trip: TripData, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .background(Color(0xFF1A1A1A))
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(trip.type, color = Color.White, fontWeight = FontWeight.Bold)
            Text(if (trip.isVerified) "VERIFIED" else "ESTIMATE", color = if (trip.isVerified) Color.Cyan else Color.Gray, fontSize = 10.sp)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$${"%.2f".format(trip.fare)}", color = Color.Green, fontWeight = FontWeight.Black, fontSize = 18.sp)
            Spacer(modifier = Modifier.width(16.dp))
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
            }
        }
    }
}

@Composable
fun AnchorField(label: String, value: String, onValueChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 10.sp) },
        modifier = Modifier.fillMaxWidth(),
        colors = TextFieldDefaults.colors(
            unfocusedContainerColor = Color.Transparent,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.LightGray
        )
    )
}