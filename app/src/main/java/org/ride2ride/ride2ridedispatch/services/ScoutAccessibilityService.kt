package org.ride2ride.ride2ridedispatch.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ScoutAccessibilityService : AccessibilityService() {

    private val TAG = "R2R_Scout"

    // Storage for the current "Scouted" offer
    private var currentFare = ""
    private var currentTime = ""
    private var currentDist = ""
    private var currentRating = ""

    // Regex patterns
    private val fareRegex = Regex("\\$(\\d+\\.\\d{2})")
    private val timeRegex = Regex("(\\d+)\\s*(min|mins)")
    private val distanceRegex = Regex("(\\d+\\.?\\d*)\\s*mi")

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val rootNode = rootInActiveWindow ?: return

        // Reset data before a new scan
        val foundSomething = captureOfferDetails(rootNode)

        if (foundSomething) {
            // Signal the Black Box Service to show the button with this data
            val intent = Intent(this, BlackBoxService::class.java).apply {
                putExtra("FARE", currentFare)
                putExtra("TIME", currentTime)
                putExtra("DIST", currentDist)
                putExtra("RATING", currentRating)
            }
            startService(intent)
        }

        rootNode.recycle()
    }

    private fun captureOfferDetails(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        var found = false

        val text = node.text?.toString()?.lowercase()
        if (text != null) {
            // Fare detection
            fareRegex.find(text)?.let {
                currentFare = it.value
                found = true
            }
            // Time detection
            timeRegex.find(text)?.let {
                currentTime = it.value
                found = true
            }
            // Distance detection
            distanceRegex.find(text)?.let {
                currentDist = it.value
                found = true
            }
            // Rating detection
            if (text.contains("★") || text.matches(Regex(".*\\d\\.\\d{1,2}.*"))) {
                currentRating = text
                found = true
            }
        }

        for (i in 0 until node.childCount) {
            if (captureOfferDetails(node.getChild(i))) found = true
        }
        return found
    }

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "Scout Eyes Linked to Black Box.")
    }
}