package org.ride2ride.ride2ridedispatch.services

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.util.Log
import android.view.Display
import org.ride2ride.ride2ridedispatch.logic.ProcessorOCR
import org.ride2ride.ride2ridedispatch.ui.BlackBoxOverlay
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScoutAccessibilityService : AccessibilityService() {

    private val tag = "ScoutService"
    private lateinit var ocrProcessor: ProcessorOCR
    private lateinit var overlay: BlackBoxOverlay
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private var lastScanTime = 0L
    private val scanCooldown = 1500L

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(tag, "Ride2Ride Dispatch Service Connected")
        ocrProcessor = ProcessorOCR()
        overlay = BlackBoxOverlay(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        try {
            val prefs = getSharedPreferences("Ride2Ride_Prefs", MODE_PRIVATE)

            // 1. Check Master Safety Switch from Dashboard
            val isMonitoring = prefs.getBoolean("isMonitoring", false)
            if (!isMonitoring) {
                overlay.hide()
                return
            }

            val currentTime = System.currentTimeMillis()
            if (currentTime - lastScanTime < scanCooldown) return

            val rootNode = rootInActiveWindow ?: return
            val screenText = iterateNodes(rootNode)

            // 2. Pull Dynamic Anchors from UI
            val topAnchor1 = prefs.getString("top_anchor_1", "") ?: ""
            val topAnchor2 = prefs.getString("top_anchor_2", "") ?: ""
            val bottomAnchor = prefs.getString("bottom_anchor", "") ?: ""

            // 3. Trigger OCR ONLY if a configured Top Anchor is visible on screen
            val hasTop1 = topAnchor1.isNotBlank() && screenText.contains(topAnchor1, ignoreCase = true)
            val hasTop2 = topAnchor2.isNotBlank() && screenText.contains(topAnchor2, ignoreCase = true)

            if (hasTop1 || hasTop2) {
                lastScanTime = currentTime
                performVisualCapture(topAnchor1, topAnchor2, bottomAnchor)
            } else {
                // No offer on screen, keep the dashboard clean
                overlay.hide()
            }
        } catch (e: Exception) {
            Log.e(tag, "Fatal error in onAccessibilityEvent", e)
            writeErrorToFile(e, "onAccessibilityEvent")
            try { overlay.hide() } catch (_: Exception) {} // Ensure overlay doesn't get stuck
        }
    }

    private fun iterateNodes(node: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        if (node.text != null) sb.append(node.text).append(" ")
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                sb.append(iterateNodes(child))
            }
        }
        return sb.toString()
    }

    private fun performVisualCapture(topAnchor1: String, topAnchor2: String, bottomAnchor: String) {
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    try {
                        val bitmap = android.graphics.Bitmap.wrapHardwareBuffer(
                            screenshot.hardwareBuffer,
                            screenshot.colorSpace
                        ) ?: return

                        val image = InputImage.fromBitmap(bitmap, 0)
                        recognizer.process(image)
                            .addOnSuccessListener { visionText ->
                                // 4. Pass the anchors into the OCR engine to establish spatial boundaries
                                val tripData = ocrProcessor.processVisionText(visionText, topAnchor1, topAnchor2, bottomAnchor)

                                // If fare is found, the extraction was successful. Display the BlackBox.
                                if (tripData.fare > 0) {
                                    overlay.showOverlay(tripData)
                                }
                            }
                            .addOnFailureListener { e ->
                                Log.e(tag, "OCR Failure: ${e.message}")
                                writeErrorToFile(e, "OCR Failure")
                            }
                    } catch (e: Exception) {
                        Log.e(tag, "Fatal error in screenshot onSuccess", e)
                        writeErrorToFile(e, "performVisualCapture - onSuccess")
                    }
                }

                override fun onFailure(errorCode: Int) {
                    Log.e(tag, "Screenshot Failed: $errorCode")
                    writeErrorToFile(Exception("Screenshot Failed with code: $errorCode"), "performVisualCapture - onFailure")
                }
            })
        } catch (e: Exception) {
            Log.e(tag, "Fatal error initiating screenshot", e)
            writeErrorToFile(e, "performVisualCapture")
        }
    }

    private fun writeErrorToFile(e: Exception, location: String) {
        try {
            val file = File(filesDir, "ScoutService_CrashLog.txt")
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val timestamp = dateFormat.format(Date())
            val stackTrace = Log.getStackTraceString(e)
            val logMessage = "\n--- ERROR at $timestamp in $location ---\n$stackTrace\n"

            file.appendText(logMessage)
        } catch (ioException: Exception) {
            Log.e(tag, "Failed to write error to file: ${ioException.message}")
        }
    }

    override fun onInterrupt() {
        Log.d(tag, "Service Interrupted")
    }
}