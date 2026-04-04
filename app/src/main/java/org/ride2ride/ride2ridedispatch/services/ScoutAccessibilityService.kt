package org.ride2ride.ride2ridedispatch.services

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Intent
import org.ride2ride.ride2ridedispatch.utils.FileLogger

class ScoutAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val rootNode = rootInActiveWindow ?: return

        val triggerKeywords = listOf("UberX", "Premier", "XL", "Uber Pet", "Comfort", "Accept", "Match", "Matched to trip")
        val foundTrigger = triggerKeywords.find { findNodeByText(rootNode, it) != null }

        if (foundTrigger == null) return

        val allText = mutableListOf<String>()
        getAllTextNodes(rootNode, allText)

        val hasTripData = allText.any { it.contains("min", ignoreCase = true) || it.contains("mi", ignoreCase = true) }

        if (!hasTripData) {
            FileLogger.log(this, "SCOUT", "Ignored: Found $foundTrigger but no trip metrics (Map noise).")
            return
        }

        val isRadar = findNodeByText(rootNode, "Match") != null && findNodeByText(rootNode, "Matched to trip") == null

        FileLogger.log(this, "SCOUT", "SUCCESS: Detected $foundTrigger. Mode: ${if(isRadar) "RADAR" else "ASSIGNMENT"}")

        parseUberOffer(allText, isRadar)
    }

    private fun parseUberOffer(textList: List<String>, isRadar: Boolean) {
        try {
            val dollarValues = textList.filter { it.contains("$") }
                .mapNotNull { it.replace(Regex("[^0-9.]"), "").toDoubleOrNull() }

            if (dollarValues.isNotEmpty()) {
                val fare = dollarValues.maxOrNull() ?: 0.0
                val surgeLine = textList.find { it.contains("Surge", ignoreCase = true) }
                val surge = surgeLine?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull() ?: 0.0

                FileLogger.log(this, "SCOUT", "Offer Parsed -> Total: $$fare, Surge: $$surge")
                showOverlay(fare, surge, isRadar)
            }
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