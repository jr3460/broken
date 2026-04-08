package org.ride2ride.ride2ridedispatch.services

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Base64
import org.json.JSONObject
import org.ride2ride.ride2ridedispatch.database.RideLedgerHelper
import org.ride2ride.ride2ridedispatch.utils.FileLogger
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class CompletedOverlayService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    private fun syncData(fare: Double, surge: Double, distance: Double) {
        // Sanity Check: Don't pollute the local ledger or Drupal with $0.0 entries
        if (fare <= 0.0) {
            FileLogger.log(this, "SYNC", "ABORTED: Fare is $0.0. Not syncing.")
            stopSelf()
            return
        }

        Thread {
            try {
                // 1. Save Locally to SQLite
                val dbHelper = RideLedgerHelper(this)
                // Passing 0.0 for time and rating until we extract them from the screen
                dbHelper.saveTrip(fare, 0.0, distance, 0.0)

                // 2. Sync to Drupal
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
        val distance = intent?.getDoubleExtra("distance", 0.0) ?: 0.0

        syncData(fare, surge, distance)

        return START_NOT_STICKY
    }
}