package org.ride2ride.ride2ridedispatch.utils

import android.content.Context
import com.google.gson.Gson
import java.io.File
import org.ride2ride.ride2ridedispatch.utils.FileLogger

// Data model representing your Dashboard fields
data class DispatchConfig(
    var costPerMile: Double = 0.80,
    var minGoalPerMile: Double = 1.50,
    var primaryTypes: String = "UberX, Comfort, UberXL, Business Comfort",
    var secondaryDescriptors: String = "Exclusive, Reservation",
    var buttonLabels: String = "Accept, Match, Start navigation",
    var overlayAlpha: Float = 0.4f
)

class ConfigurationManager(val context: Context) {
    private val file = File(context.filesDir, "dispatch_config.json")
    private val gson = Gson()

    fun saveConfig(config: DispatchConfig) {
        try {
            val jsonString = gson.toJson(config)
            file.writeText(jsonString)
            FileLogger.log(context, "CONFIG", "Configuration Saved Successfully.")
        } catch (e: Exception) {
            FileLogger.log(context, "CONFIG", "Save Error: ${e.message}")
        }
    }

    fun loadConfig(): DispatchConfig {
        return if (file.exists()) {
            try {
                val jsonString = file.readText()
                gson.fromJson(jsonString, DispatchConfig::class.java)
            } catch (e: Exception) {
                FileLogger.log(context, "CONFIG", "Load Error: ${e.message}")
                DispatchConfig()
            }
        } else {
            DispatchConfig()
        }
    }
}