package org.ride2ride.ride2ridedispatch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ride2ride.ride2ridedispatch.utils.ConfigurationManager
import org.ride2ride.ride2ridedispatch.utils.DispatchConfig

@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val configManager = remember { ConfigurationManager(context) }
    val savedConfig = remember { configManager.loadConfig() }

    // Dashboard State
    var costPerMile by remember { mutableStateOf(savedConfig.costPerMile.toString()) }
    var minGoalPerMile by remember { mutableStateOf(savedConfig.minGoalPerMile.toString()) }
    var primaryTypes by remember { mutableStateOf(savedConfig.primaryTypes) }

    // Theme Colors
    val surfaceColor = Color(0xFF121212) // Darkest Gray
    val cardColor = Color(0xFF1E1E1E)    // Slightly lighter for cards
    val ride2RideYellow = Color(0xFFFFCC00)
    val successGreen = Color(0xFF00FF00)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceColor)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // --- LOGO / HEADER ---
        Text(
            text = "Ride2Ride Dispatch",
            fontSize = 32.sp,
            fontWeight = FontWeight.Black,
            color = ride2RideYellow,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 24.dp)
        )

        // --- SCOUT ACTIVATION (Placeholder for the button) ---
        Button(
            onClick = { /* Activate Service Logic */ },
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(bottom = 24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
            shape = RoundedCornerShape(30.dp)
        ) {
            Text("ACTIVATE SCOUT SERVICE", color = Color.White, fontWeight = FontWeight.Bold)
        }

        // --- CONFIGURATION CARD ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardColor, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Column {
                Text("CONFIGURATION", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))

                CustomDarkField(value = costPerMile, label = "Cost Per Mile ($)", onValueChange = { costPerMile = it })
                CustomDarkField(value = minGoalPerMile, label = "Min $/mi Goal", onValueChange = { minGoalPerMile = it })
                CustomDarkField(value = primaryTypes, label = "Primary (Ride Types)", onValueChange = { primaryTypes = it })

                Button(
                    onClick = {
                        val newConfig = DispatchConfig(
                            costPerMile = costPerMile.toDoubleOrNull() ?: 0.80,
                            minGoalPerMile = minGoalPerMile.toDoubleOrNull() ?: 1.50,
                            primaryTypes = primaryTypes
                        )
                        configManager.saveConfig(newConfig)
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333))
                ) {
                    Text("SAVE CONFIGURATION", color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- TODAY'S PERFORMANCE ---
        Text(
            text = "Today's Performance",
            color = ride2RideYellow,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardColor, RoundedCornerShape(12.dp))
                .padding(20.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("TOTAL EARNINGS: $0.00", color = ride2RideYellow, fontSize = 24.sp, fontWeight = FontWeight.Black)

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatBox(label = "Rides", value = "0")
                    StatBox(label = "Distance", value = "0.0 mi")
                    StatBox(label = "Avg Rate", value = "$0.00/mi", color = successGreen)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- HISTORY FOOTER ---
        Text(
            text = "No rides logged yet.",
            color = Color.DarkGray,
            fontSize = 14.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
fun CustomDarkField(value: String, label: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = Color.Gray) },
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color(0xFF333333),
            focusedBorderColor = Color(0xFFFFCC00),
            cursorColor = Color(0xFFFFCC00)
        )
    )
}

@Composable
fun StatBox(label: String, value: String, color: Color = Color.White) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.Gray, fontSize = 12.sp)
        Text(value, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}