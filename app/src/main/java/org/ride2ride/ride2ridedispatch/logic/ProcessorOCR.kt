package org.ride2ride.ride2ridedispatch.logic

import com.google.mlkit.vision.text.Text
import timber.log.Timber

class ProcessorOCR {

    // Fortified Regex: 'find' instead of 'matches' allows us to ignore ML Kit noise like '★ 4.98'
    private val ratingRegex = Regex("([3-5]\\.\\d{1,2})")

    // Tuned for the Uber pattern: min vs mins.
    // The .*? wildcard safely jumps over parentheses even if ML Kit misreads them as brackets [ ]
    private val logisticsRegex = Regex("(\\d+)\\s*mins?.*?(\\d+\\.?\\d*)\\s*mi")

    // Signature actively accepting dynamic anchors from the UI Dashboard
    fun processVisionText(
        result: Text,
        topAnchor1: String = "",
        topAnchor2: String = "",
        bottomAnchor: String = ""
    ): TripData {
        val blocks = result.textBlocks

        Timber.d("Starting OCR processing. Blocks detected: ${blocks.size}. Anchors: Top1='$topAnchor1', Top2='$topAnchor2', Bottom='$bottomAnchor'")

        var type = ""
        var contextTag = ""
        var fare = 0.0
        var rating = 0.0
        var surge = 0.0
        var pTime = 0
        var pDist = 0.0
        var pLoc = ""
        var dTime = 0
        var dDist = 0.0
        var dLoc = ""

        // --- Anchor Logic: Establish scanning boundaries ---
        var startIndex = 0
        var endIndex = blocks.size

        // 1. Find the top boundary
        if (topAnchor1.isNotBlank() || topAnchor2.isNotBlank()) {
            val topIndex = blocks.indexOfFirst {
                (topAnchor1.isNotBlank() && it.text.contains(topAnchor1, ignoreCase = true)) ||
                        (topAnchor2.isNotBlank() && it.text.contains(topAnchor2, ignoreCase = true))
            }
            if (topIndex != -1) startIndex = topIndex
        }

        // 2. Find the bottom boundary
        if (bottomAnchor.isNotBlank()) {
            val botIndex = blocks.indexOfLast {
                it.text.contains(bottomAnchor, ignoreCase = true)
            }
            // Ensure the bottom anchor is actually below the start index before limiting
            if (botIndex != -1 && botIndex >= startIndex) endIndex = botIndex + 1
        }

        Timber.d("Scan boundaries established: StartIndex=$startIndex, EndIndex=$endIndex")

        // --- Execute OCR Scan strictly within boundaries ---
        for (i in startIndex until endIndex) {
            val text = blocks[i].text.trim()

            // 1. Ride Type Pill
            if (text.contains("UberX", ignoreCase = true) || text.contains("Comfort", ignoreCase = true) || text.contains("XL", ignoreCase = true)) {
                type = text.replace("\n", " ") // Flatten if ML Kit stacked it
            }

            // 2. Context (Exclusive, Priority, etc.)
            if (text.contains("Exclusive", ignoreCase = true)) {
                contextTag = "Exclusive"
            }

            // 3. Financials (Fare and Surge)
            if (text.contains("$")) {
                // Extract just the numbers and decimals, ignoring text like "included" or random chars
                val numericValue = text.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0

                if (text.contains("+")) {
                    surge = numericValue
                } else if (fare == 0.0) { // Only set fare if it's not already set, preventing overwrites
                    fare = numericValue
                }
            }

            // 4. Rating - Using 'find' to extract the number even if ML Kit sees "* 4.98"
            val ratingMatch = ratingRegex.find(text)
            if (ratingMatch != null && rating == 0.0) {
                rating = ratingMatch.groupValues[1].toDoubleOrNull() ?: 0.0
            }

            // 5. Logistics (Sequence: Time/Dist line followed by Address block)
            val logMatch = logisticsRegex.find(text)
            if (logMatch != null) {
                if (pTime == 0) {
                    pTime = logMatch.groupValues[1].toIntOrNull() ?: 0
                    pDist = logMatch.groupValues[2].toDoubleOrNull() ?: 0.0

                    // Safer Snag: Check if next block is within our boundary and isn't another logistic/price line
                    if (i + 1 < endIndex) {
                        val nextText = blocks[i + 1].text
                        if (!nextText.contains("min") && !nextText.contains("$")) {
                            pLoc = nextText.replace("\n", ", ")
                        }
                    }
                } else if (dTime == 0) { // Ensure we don't overwrite if a 3rd match happens
                    dTime = logMatch.groupValues[1].toIntOrNull() ?: 0
                    dDist = logMatch.groupValues[2].toDoubleOrNull() ?: 0.0

                    // Safer Snag
                    if (i + 1 < endIndex) {
                        val nextText = blocks[i + 1].text
                        if (!nextText.contains("min") && !nextText.contains("$")) {
                            dLoc = nextText.replace("\n", ", ")
                        }
                    }
                }
            }
        }

        Timber.i("Extraction complete. Fare: $$fare, Type: $type, Rating: $rating")

        return TripData(
            type = type,
            context = contextTag,
            fare = fare,
            rating = rating,
            surge = surge,
            pTime = pTime,
            pDist = pDist,
            pLoc = pLoc,
            dTime = dTime,
            dDist = dDist,
            dLoc = dLoc
        )
    }
}