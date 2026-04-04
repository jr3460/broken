package org.ride2ride.ride2ridedispatch.services

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Intent
import org.ride2ride.ride2ridedispatch.utils.FileLogger

class ScoutAccessibilityService : AccessibilityService() {

    private var lastProcessedTime: Long = 0
    private val DEBOUNCE_DELAY = 500L // Ignore events faster than 500ms

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastProcessedTime < DEBOUNCE_DELAY) return

        val rootNode = rootInActiveWindow ?: return

        val triggerKeywords = listOf("UberX", "Premier", "XL", "Uber Pet", "Comfort", "Accept", "Match", "Matched to trip")
        val foundTrigger = triggerKeywords.find { findNodeByText(rootNode, it) != null }

        if (foundTrigger == null) return

        val allText = mutableListOf<String>()
        getAllTextNodes(rootNode, allText)

        // Modified Logic: Still log map noise, but we will allow the overlay to trigger
        // if a high-confidence keyword like "UberX" is found to ensure the app stays "awake".
        val hasTripData = allText.any { it.contains("min", ignoreCase = true) || it.contains("mi", ignoreCase = true) }

        if (!hasTripData && foundTrigger != "UberX" && foundTrigger != "Match") {
            FileLogger.log(this, "SCOUT", "Ignored potential noise: $foundTrigger (No min/mi metrics).")
            return
        }

        lastProcessedTime = currentTime
        val isRadar = findNodeByText(rootNode, "Match") != null && findNodeByText(rootNode, "Matched to trip") == null

        FileLogger.log(this, "SCOUT", "SUCCESS: Detected $foundTrigger. Mode: ${if(isRadar) "RADAR" else "ASSIGNMENT"}")

        parseUberOffer(allText, isRadar)
    }

    private fun parseUberOffer(textList: List<String>, isRadar: Boolean) {
        try {
            // Filter 1: Regex to ensure the string looks like a fare and contains a $
            // Filter 2: Cap values at $500 to prevent IDs/Phone numbers from becoming $406,045 offers
            val dollarValues = textList.filter { it.contains("$") }
                .mapNotNull { it.replace(Regex("[^0-9.]"), "").toDoubleOrNull() }
                .filter { it in 1.0..500.0 }

            val fare = dollarValues.maxOrNull() ?: 0.0
            val surgeLine = textList.find { it.contains("Surge", ignoreCase = true) }
            val surge = surgeLine?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull() ?: 0.0

            if (fare == 0.0) {
                FileLogger.log(this, "SCOUT", "Offer Detected but Fare Parsed as $0.0 (Possible screen lag). Showing overlay anyway.")
            } else {
                FileLogger.log(this, "SCOUT", "Offer Parsed -> Total: $$fare, Surge: $$surge")
            }

            // Always trigger the broadcast if we made it this far, even if fare is 0.0
            showOverlay(fare, surge, isRadar)

        } catch (e: Exception) {
            FileLogger.log(this, "SCOUT", "Parse Error: ${e.message}")
        }
    }

    private fun findNodeByText(node: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? {
        if (node.text?.toString()?.contains(text, ignoreCase = true) == true) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val result = findNodeByText(child, text)
            if (result != null) return result
        }
        return null
    }

    private fun getAllTextNodes(node: AccessibilityNodeInfo, list: MutableList<String>) {
        if (node.text != null) list.add(node.text.toString())
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            getAllTextNodes(child, list)
        }
    }

    private fun showOverlay(fare: Double, surge: Double, isRadar: Boolean) {
        val intent = Intent("org.ride2ride.ride2ridedispatch.SHOW_OVERLAY").apply {
            putExtra("fare", fare)
            putExtra("surge", surge)
            putExtra("is_radar", isRadar)
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    override fun onInterrupt() {}
}