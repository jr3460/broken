package org.ride2ride.ride2ridedispatch.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ScoutAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val rootNode = rootInActiveWindow ?: return

        // Trigger scraping if we see the confirmation buttons
        if (findNodeByText(rootNode, "Accept") || findNodeByText(rootNode, "Match")) {
            scrapeUberOffer(rootNode)
        }
    }

    private fun scrapeUberOffer(rootNode: AccessibilityNodeInfo) {
        val allText = mutableListOf<String>()
        extractAllText(rootNode, allText)

        var fare = 0.0
        var surge = 0.0
        var totalDistance = 0.0
        var totalMinutes = 0.0
        var rideType = "Uber"
        var starRating = "N/A"

        // Regex patterns for Uber's specific formatting
        val fareRegex = "\\$(\\d+\\.\\d{2})".toRegex()
        val surgeRegex = "\\+\\$(\\d+\\.\\d{2})".toRegex()
        val distRegex = "\\(([\\d.]+)\\s*mi\\)".toRegex()
        val starRegex = "(\\d\\.\\d{2})".toRegex()

        allText.forEach { text ->
            fareRegex.find(text)?.let { fare = it.groupValues[1].toDouble() }

            if (text.contains("+$")) {
                surgeRegex.find(text)?.let { surge = it.groupValues[1].toDouble() }
            }

            distRegex.findAll(text).forEach { match ->
                totalDistance += match.groupValues[1].toDouble()
            }

            // Refined Time Parser (Handles "min", "mins", "hour")
            if (text.contains("min", ignoreCase = true) || text.contains("hour", ignoreCase = true)) {
                totalMinutes += parseTimeToMinutes(text)
            }

            if (text.length <= 5 && starRegex.matches(text)) {
                starRating = text
            }

            val types = listOf("Comfort", "Business Comfort", "UberX", "UberXL", "Premier")
            types.forEach { type ->
                if (text.contains(type, ignoreCase = true)) rideType = type
            }
        }

        val intent = Intent("org.ride2ride.ride2ridedispatch.SHOW_OVERLAY").apply {
            putExtra("fare", fare)
            putExtra("surge", surge)
            putExtra("distance", totalDistance)
            putExtra("time", totalMinutes)
            putExtra("ride_type", rideType)
            putExtra("star_rating", starRating)
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    private fun parseTimeToMinutes(input: String): Double {
        val hourRegex = "(\\d+)\\s*(?:h|hour)".toRegex(RegexOption.IGNORE_CASE)
        val minRegex = "(\\d+)\\s*(?:m|min)".toRegex(RegexOption.IGNORE_CASE)

        val hours = hourRegex.find(input)?.groupValues?.get(1)?.toDouble() ?: 0.0
        val mins = minRegex.find(input)?.groupValues?.get(1)?.toDouble() ?: 0.0

        return (hours * 60.0) + mins
    }

    private fun extractAllText(node: AccessibilityNodeInfo, textList: MutableList<String>) {
        node.text?.let { textList.add(it.toString()) }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { extractAllText(it, textList) }
        }
    }

    private fun findNodeByText(node: AccessibilityNodeInfo, text: String): Boolean {
        if (node.text?.toString()?.contains(text, ignoreCase = true) == true) return true
        for (i in 0 until node.childCount) {
            if (node.getChild(i)?.let { findNodeByText(it, text) } == true) return true
        }
        return false
    }

    override fun onInterrupt() {}
}