package org.ride2ride.ride2ridedispatch.services

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Base64
import org.json.JSONObject
import org.ride2ride.ride2ridedispatch.utils.FileLogger
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class CompletedOverlayService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    private fun syncDataToDrupal(fare: Double, surge: Double) {
        // Sanity Check: Don't pollute the Drupal ledger with $0.0 entries from map noise
        if (fare <= 0.0) {
            FileLogger.log(this, "SYNC", "ABORTED: Fare is $0.0. Not syncing to ledger.")
            stopSelf()
            return
        }

        Thread {
            try {
                val url = URL("https://ride2ride.org/api/dispatch/receive")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")

                // Credentials for ride2ride.org API
                val authString = "jr3460:N4freedom98714#"
                val encodedAuth = Base64.encodeToString(authString.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                conn.setRequestProperty("Authorization", "Basic $encodedAuth")

                conn.doOutput = true

                val jsonPayload = JSONObject().apply {
                    put("fare", fare)
                    put("surge", surge)
                    put("tablet_id", "Oukitel_RT7_Joseph")
                }

                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use {
                    it.write(jsonPayload.toString())
                }

                val responseCode = conn.responseCode
                if (responseCode == 200 || responseCode == 201) {
                    FileLogger.log(this, "SYNC", "SUCCESS: Ride $$fare logged to ride2ride.org")
                } else {
                    FileLogger.log(this, "SYNC", "FAILED: Server error $responseCode")
                }

                conn.disconnect()

            } catch (e: Exception) {
                FileLogger.log(this, "SYNC", "FATAL: ${e.message}")
            } finally {
                // Ensure the service stops itself once the background thread is done
                stopSelf()
            }
        }.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fare = intent?.getDoubleExtra("fare", 0.0) ?: 0.0
        val surge = intent?.getDoubleExtra("surge", 0.0) ?: 0.0

        syncDataToDrupal(fare, surge)

        // START_NOT_STICKY is correct here; we don't want the OS
        // to recreate the sync service if it's killed.
        return START_NOT_STICKY
    }
}