package org.ride2ride.ride2ridedispatch.services

import android.annotation.SuppressLint
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat

@SuppressLint("AccessibilityService")
class ScoutAccessibilityService : AccessibilityService() {

    private var isOfferActive = false

    private var fare = "0.0"
    private var surge = "0.0"
    private var pTime = "0"
    private var pDist = "0.0"
    private var tTime = "0"
    private var tDist = "0.0"
    private var rating = ""
    private var rideType = "Uber"

    private val fareRegex = Regex("\\$(\\d+\\.\\d{2})")
    private val timeRegex = Regex("(\\d+)\\s*(min|mins)")
    private val distRegex = Regex("(\\d+\\.?\\d*)\\s*mi")
    private val typeRegex = Regex("UberX|UberXL|Comfort|Premier|Black|Green", RegexOption.IGNORE_CASE)

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val rootNode = rootInActiveWindow ?: return
        val fareFound = lookForFare(rootNode)

        if (fareFound && !isOfferActive) {
            isOfferActive = true
            resetBins()
            captureOfferDetails(rootNode)

            val startIntent = Intent(this, BlackBoxService::class.java).apply {
                putExtra("FARE", fare)
                putExtra("SURGE", surge)
                putExtra("P_TIME", pTime)
                putExtra("P_DIST", pDist)
                putExtra("T_TIME", tTime)
                putExtra("T_DIST", tDist)
                putExtra("RATE", rating)
                putExtra("TYPE", rideType)
            }
            startService(startIntent)

        } else if (!fareFound && isOfferActive) {
            isOfferActive = false
            val stopIntent = Intent(this, BlackBoxService::class.java).apply {
                action = "STOP_SERVICE"
            }
            startService(stopIntent)
        }
        rootNode.recycle()
    }

    private fun lookForFare(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        val text = node.text?.toString() ?: ""
        if (fareRegex.containsMatchIn(text)) return true
        for (i in 0 until node.childCount) {
            if (lookForFare(node.getChild(i))) return true
        }
        return false
    }

    private fun captureOfferDetails(node: AccessibilityNodeInfo?) {
        if (node == null) return
        val text = node.text?.toString() ?: ""

        if (text.isNotEmpty()) {
            val lowerText = text.lowercase()

            typeRegex.find(text)?.let { rideType = it.value }

            if (text.startsWith("+")) {
                surge = text.replace(Regex("[^0-9.]"), "")
            } else if (fare == "0.0") {
                fareRegex.find(text)?.let { fare = it.value.replace("$", "") }
            }

            timeRegex.find(lowerText)?.let {
                val clean = it.value.filter { c -> c.isDigit() }
                if (pTime == "0") pTime = clean else if (tTime == "0") tTime = clean
            }
            distRegex.find(lowerText)?.let {
                val clean = it.value.replace(" mi", "").trim()
                if (pDist == "0.0") pDist = clean else if (tDist == "0.0") tDist = clean
            }

            if (text.contains("★")) rating = text
        }

        for (i in 0 until node.childCount) {
            captureOfferDetails(node.getChild(i))
        }
    }

    private fun resetBins() {
        fare = "0.0"; surge = "0.0"; pTime = "0"; pDist = "0.0"; tTime = "0"; tDist = "0.0"; rating = ""; rideType = "Uber"
    }

    override fun onInterrupt() {}
}