package org.ride2ride.dispatch

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.content.Context
import android.graphics.*
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class ScoutService : AccessibilityService() {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private var isProcessing = false
    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private val TAG = "R2R_SCOUT"
    private var lastScanTime = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val now = System.currentTimeMillis()
        // 1000ms "Breathe" delay to prevent race conditions with Uber
        if (!isProcessing && (now - lastScanTime > 1000)) {
            captureScreen()
        }
    }

    private fun captureScreen() {
        isProcessing = true
        lastScanTime = System.currentTimeMillis()

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    val bitmap = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                    if (bitmap != null) {
                        // Copy to a software bitmap so we can manipulate it (Grayscale/Scale)
                        processBitmap(bitmap.copy(Bitmap.Config.ARGB_8888, true))
                    }
                    result.hardwareBuffer.close()
                }
                override fun onFailure(errorCode: Int) {
                    isProcessing = false
                }
            })
        }
    }

    private fun processBitmap(raw: Bitmap) {
        serviceScope.launch {
            // Optimization: Scale down 50% and convert to Grayscale for 4x faster OCR
            val width = raw.width / 2
            val height = raw.height / 2
            val optimized = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(optimized)
            val paint = Paint().apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            }
            canvas.drawBitmap(Bitmap.createScaledBitmap(raw, width, height, true), 0f, 0f, paint)
            raw.recycle() // Clean up raw capture immediately

            val image = InputImage.fromBitmap(optimized, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    analyzeText(visionText.textBlocks)
                    optimized.recycle()
                    isProcessing = false
                }
                .addOnFailureListener {
                    optimized.recycle()
                    isProcessing = false
                }
        }
    }

    private fun analyzeText(blocks: List<com.google.mlkit.vision.text.TextBlock>) {
        val prefs = getSharedPreferences("Ride2RideConfig", Context.MODE_PRIVATE)
        val primaries = prefs.getString("primary_anchors", "UberX, Comfort")?.split(",")?.map { it.trim() } ?: listOf()
        val secondaries = prefs.getString("secondary_anchors", "Exclusive, Reservation")?.split(",")?.map { it.trim() } ?: listOf()
        val bottoms = prefs.getString("bottom_anchors", "Accept, Match, Start")?.split(",")?.map { it.trim() } ?: listOf()
        val cpm = prefs.getFloat("cost_per_mile", 0.65f)
        val target = prefs.getFloat("min_rate_goal", 1.50f)

        var tY = -1f; var bY = -1f; var pF = false; var sF = false; var type = ""

        // Double-Anchor identification
        for (block in blocks) {
            val text = block.text
            val y = block.boundingBox?.top?.toFloat() ?: 0f

            primaries.forEach { if (text.contains(it, true)) { pF = true; type = it; tY = y } }
            secondaries.forEach { if (text.contains(it, true)) sF = true }
            bottoms.forEach { if (text.contains(it, true)) bY = block.boundingBox?.bottom?.toFloat() ?: 0f }
        }

        // Logic Lock: Only scrape if we have an active offer card (Type + Descriptor + Button)
        if (pF && sF && bY != -1f && tY < bY) {
            var pay = 0.0; var miles = 0.0
            for (b in blocks) {
                val y = b.boundingBox?.top?.toFloat() ?: 0f
                if (y in tY..bY) {
                    if (b.text.contains("$")) pay = b.text.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0
                    if (b.text.contains("mi")) miles = b.text.substringBefore("mi").replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0
                }
            }

            if (pay > 0 && miles > 0) {
                val rate = pay / miles
                val net = pay - (miles * cpm)

                logTrip(type, pay, miles, rate, net)

                if (rate >= target) {
                    // Update BlackBox UI (Amber Overlay logic goes here)
                    Log.i(TAG, "OFFER MATCH: $$pay | Net Profit: $${String.format("%.2f", net)}")
                }
            }
        }
    }

    private fun logTrip(type: String, pay: Double, miles: Double, rate: Double, net: Double) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val entry = "[$timestamp] $type | $$pay | $miles mi | Rate: $${String.format("%.2f", rate)}/mi | Net: $${String.format("%.2f", net)}\n"

        try {
            val logFile = File(getExternalFilesDir(null), "ride2ride_dispatch.log")
            FileOutputStream(logFile, true).use { it.write(entry.toByteArray()) }
        } catch (e: Exception) {
            Log.e(TAG, "Log write failed: ${e.message}")
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}