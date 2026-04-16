package org.ride2ride.ride2ridedispatch.services

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.Display
import org.ride2ride.ride2ridedispatch.logic.ProcessorOCR
import org.ride2ride.ride2ridedispatch.ui.BlackBoxOverlay
import org.ride2ride.ride2ridedispatch.database.RideLedgerHelper
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import timber.log.Timber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScoutAccessibilityService : AccessibilityService() {

    private val tag = "ScoutService"
    private lateinit var ocrProcessor: ProcessorOCR
    private lateinit var overlay: BlackBoxOverlay
    private lateinit var dbHelper: RideLedgerHelper
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private var lastScanTime = 0L
    private val scanCooldown = 1500L

    override fun onServiceConnected() {
        super.onServiceConnected()
        Timber.tag(tag).d("Ride2Ride Dispatch Service Connected")
        ocrProcessor = ProcessorOCR()
        overlay = BlackBoxOverlay(this)
        dbHelper = RideLedgerHelper.getInstance(this) // FIXED: Now uses Singleton
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        try {
            val prefs = getSharedPreferences("Ride2Ride_Prefs", MODE_PRIVATE)
            if (!prefs.getBoolean("isMonitoring", false)) {
                overlay.hide()
                return
            }

            val currentTime = System.currentTimeMillis()
            if (currentTime - lastScanTime < scanCooldown) return

            val rootNode = rootInActiveWindow ?: return
            val screenText = iterateNodes(rootNode)

            val topAnchor1Raw = prefs.getString("top_anchor_1", "") ?: ""
            val topAnchor2Raw = prefs.getString("top_anchor_2", "") ?: ""
            val bottomAnchorRaw = prefs.getString("bottom_anchor", "") ?: ""

            val topList1 = topAnchor1Raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
            val topList2 = topAnchor2Raw.split(",").map { it.trim() }.filter { it.isNotBlank() }

            val hasTop1 = topList1.any { screenText.contains(it, ignoreCase = true) }
            val hasTop2 = topList2.any { screenText.contains(it, ignoreCase = true) }
            val isCompletionCardVisible = screenText.contains("Last", ignoreCase = true) && screenText.contains("trip", ignoreCase = true)

            if (hasTop1 || hasTop2 || isCompletionCardVisible) {
                lastScanTime = currentTime
                performVisualCapture(topAnchor1Raw, topAnchor2Raw, bottomAnchorRaw)
            }

        } catch (e: Exception) {
            Timber.tag(tag).e(e, "Fatal error in onAccessibilityEvent")
            writeErrorToFile(e, "onAccessibilityEvent")
        }
    }

    private fun iterateNodes(node: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        if (node.text != null) sb.append(node.text).append(" ")
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) sb.append(iterateNodes(child))
        }
        return sb.toString()
    }

    private fun performVisualCapture(top1: String, top2: String, bot: String) {
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    try {
                        val bitmap = android.graphics.Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace) ?: return
                        val image = InputImage.fromBitmap(bitmap, 0)
                        recognizer.process(image)
                            .addOnSuccessListener { visionText ->
                                val rawTrip = ocrProcessor.processVisionText(visionText, top1, top2, bot)

                                if (rawTrip.fare > 0) {
                                    val prefs = getSharedPreferences("Ride2Ride_Prefs", MODE_PRIVATE)
                                    val activeShiftId = prefs.getString("active_shift_id", "UNTAGGED") ?: "UNTAGGED"
                                    val finalTrip = rawTrip.copy(shiftId = activeShiftId)

                                    when {
                                        finalTrip.isCompletionState -> {
                                            Timber.tag(tag).i("Completion Card detected. Updating Payout.")
                                            dbHelper.reconcileVerifiedTrip(finalTrip.type, finalTrip.fare)
                                            overlay.showOverlay(finalTrip) // Show "VERIFIED" HUD
                                        }
                                        finalTrip.context.contains("SILENT_COMMIT") -> {
                                            dbHelper.insertFullTrip(finalTrip)
                                        }
                                        else -> {
                                            overlay.showOverlay(finalTrip)
                                        }
                                    }
                                }
                            }
                            .addOnFailureListener { e -> writeErrorToFile(e, "OCR Failure") }
                    } catch (e: Exception) { writeErrorToFile(e, "performVisualCapture - onSuccess") }
                }
                override fun onFailure(errorCode: Int) { writeErrorToFile(Exception("Screenshot Failed"), "performVisualCapture - onFailure") }
            })
        } catch (e: Exception) { writeErrorToFile(e, "performVisualCapture") }
    }

    private fun writeErrorToFile(e: Exception, location: String) {
        try {
            val file = File(filesDir, "ScoutService_CrashLog.txt")
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            file.appendText("\n--- ERROR at $timestamp in $location ---\n${e.stackTraceToString()}\n")
        } catch (_: Exception) {}
    }

    override fun onInterrupt() { Timber.tag(tag).d("Service Interrupted") }
}