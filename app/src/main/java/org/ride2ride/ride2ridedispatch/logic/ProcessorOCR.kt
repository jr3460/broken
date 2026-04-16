package org.ride2ride.ride2ridedispatch.logic

import com.google.mlkit.vision.text.Text
import java.util.UUID
import java.util.regex.Pattern

class ProcessorOCR {

    // --- High-Precision Extraction Tools ---
    private val ratingRegex = Regex("""(?<![\d$])([3-5]\.\d{1,2})(?!\s*(mi|min|h|ms|hr))""")
    private val logisticsRegex = Regex("""(?:(\d+)\s*h[rs]*\s*)?(\d+)\s*mins?.*?(\d{1,2}\.?\d*)\s*mi""", RegexOption.IGNORE_CASE)
    private val surgeRegex = Regex("""\+\$\s*(\d+\.?\d*)\s*included""")
    private val farePattern = Pattern.compile("\\$(\\d+\\.\\d{2})")
    private val lastTripAnchor = Pattern.compile("Last (.*) trip", Pattern.CASE_INSENSITIVE)

    fun processVisionText(
        result: Text,
        topAnchor1: String = "",
        topAnchor2: String = "",
        bottomAnchor: String = ""
    ): TripData {
        val rawText = result.text
        val blocks = result.textBlocks

        // --- 1. THE COMPLETION CHECK (Priority) ---
        val lastTripMatcher = lastTripAnchor.matcher(rawText)
        if (lastTripMatcher.find()) {
            val rideType = lastTripMatcher.group(1) ?: "Ride"
            val fareMatcher = farePattern.matcher(rawText)
            if (fareMatcher.find()) {
                val finalFare = fareMatcher.group(1)?.toDouble() ?: 0.0
                return TripData(
                    type = rideType,
                    fare = finalFare,
                    isVerified = true,
                    isCompletionState = true
                )
            }
        }

        // --- 2. ANCHOR-BASED DATA EXTRACTION ---
        // RESTORING CRITICAL ANCHOR LISTS
        val topList1 = topAnchor1.split(",").map { it.trim() }.filter { it.isNotBlank() }
        val topList2 = topAnchor2.split(",").map { it.trim() }.filter { it.isNotBlank() }
        val botList = bottomAnchor.split(",").map { it.trim() }.filter { it.isNotBlank() }

        var type = "Unknown"
        var fare = 0.0
        var rating = 0.0
        var surge = 0.0
        var pTime = 0
        var pDist = 0.0
        var dTime = 0
        var dDist = 0.0

        // Find the Starting Point based on your top anchors
        var startIndex = 0
        for (i in blocks.indices) {
            val blockText = blocks[i].text
            if (topList1.any { blockText.contains(it, ignoreCase = true) } ||
                topList2.any { blockText.contains(it, ignoreCase = true) }) {
                startIndex = i
                break
            }
        }

        // Find the Ending Point based on your bottom anchors
        var endIndex = blocks.size
        for (i in startIndex until blocks.size) {
            val blockText = blocks[i].text
            if (botList.any { blockText.contains(it, ignoreCase = true) } ||
                blockText.contains("Accept", ignoreCase = true)) {
                endIndex = i + 1 // Include the bottom anchor block itself
                break
            }
        }

        // Only process blocks BETWEEN your anchors
        for (i in startIndex until endIndex) {
            val text = blocks[i].text.trim()

            // Fare
            if (text.contains("$") && !text.contains("+") && fare == 0.0) {
                fare = text.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0
            }

            // Surge & Rating
            surgeRegex.find(text)?.let { surge = it.groupValues[1].toDoubleOrNull() ?: 0.0 }
            ratingRegex.find(text)?.let { rating = it.groupValues[1].toDoubleOrNull() ?: 0.0 }

            // Ride Type (Lock it to the first one found)
            val rideTypes = listOf("UberX", "Comfort", "XL", "Black", "UberXL")
            rideTypes.forEach { rType ->
                if (text.contains(rType, ignoreCase = true) && type == "Unknown") {
                    type = rType
                }
            }

            // Logistics
            logisticsRegex.find(text)?.let {
                val totalMins = (it.groupValues[1].toIntOrNull() ?: 0) * 60 + (it.groupValues[2].toIntOrNull() ?: 0)
                val dist = it.groupValues[3].toDoubleOrNull() ?: 0.0
                if (pTime == 0) { pTime = totalMins; pDist = dist } else if (dTime == 0) { dTime = totalMins; dDist = dist }
            }
        }

        val isNavigating = rawText.contains("Navigate", ignoreCase = true) ||
                rawText.contains("Start navigation", ignoreCase = true)

        return TripData(
            uuid = UUID.randomUUID().toString(),
            type = type,
            context = if (isNavigating) "SILENT_COMMIT" else "",
            fare = fare,
            rating = rating,
            surge = surge,
            pTime = pTime, pDist = pDist,
            dTime = dTime, dDist = dDist,
            isVerified = false,
            isCompletionState = false
        )
    }
}