package org.ride2ride.ride2ridedispatch.services

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Base64
import org.json.JSONObject
import org.ride2ride.ride2ridedispatch.logic.TripData
import timber.log.Timber
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class CompletedOverlayService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    private fun syncData(trip: TripData) {
        if (trip.fare <= 0.0) {
            Timber.d("SYNC ABORTED: Fare is $0.0. Not syncing.")
            stopSelf()
            return
        }

        Thread {
            try {
                // 1. Setup Connection to Drupal (ride2ride.org)
                val url = URL("https://ride2ride.org/api/dispatch/receive")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 10000 // 10 second timeout for flaky cell signals
                conn.readTimeout = 10000

                // Set Headers
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                conn.setRequestProperty("User-Agent", "Ride2Ride-Dispatch-Tablet")

                // Auth: jr3460
                val authString = "jr3460:N4freedom98714#"
                val encodedAuth = Base64.encodeToString(authString.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                conn.setRequestProperty("Authorization", "Basic $encodedAuth")

                conn.doOutput = true

                // 2. Build the Full 12-Point Manifest JSON
                val jsonPayload = JSONObject().apply {
                    put("uuid", trip.uuid)
                    put("ride_type", trip.type)
                    put("ride_context", trip.context)
                    put("fare", trip.fare)
                    put("surge", trip.surge)
                    put("rating", trip.rating)
                    put("pickup_time", trip.pTime)
                    put("pickup_dist", trip.pDist)
                    put("pickup_loc", trip.pLoc)
                    put("dropoff_time", trip.dTime)
                    put("dropoff_dist", trip.dDist)
                    put("dropoff_loc", trip.dLoc)
                    put("tablet_id", "Oukitel_RT7_Joseph")
                }

                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use {
                    it.write(jsonPayload.toString())
                }

                val responseCode = conn.responseCode
                if (responseCode == 200 || responseCode == 201) {
                    Timber.i("SYNC SUCCESS: Ride ${trip.uuid} synced to VPS")
                } else {
                    Timber.e("SYNC FAILED: Server responded with $responseCode")
                }

                conn.disconnect()

            } catch (e: Exception) {
                Timber.e(e, "SYNC FATAL ERROR: ${e.message}")
            } finally {
                stopSelf()
            }
        }.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Construct the full TripData object from the intent extras passed by the BlackBox
        val trip = TripData(
            type = intent?.getStringExtra("type") ?: "",
            context = intent?.getStringExtra("context") ?: "",
            fare = intent?.getDoubleExtra("fare", 0.0) ?: 0.0,
            surge = intent?.getDoubleExtra("surge", 0.0) ?: 0.0,
            rating = intent?.getDoubleExtra("rating", 0.0) ?: 0.0,
            pTime = intent?.getIntExtra("pTime", 0) ?: 0,
            pDist = intent?.getDoubleExtra("pDist", 0.0) ?: 0.0,
            pLoc = intent?.getStringExtra("pLoc") ?: "",
            dTime = intent?.getIntExtra("dTime", 0) ?: 0,
            dDist = intent?.getDoubleExtra("dDist", 0.0) ?: 0.0,
            dLoc = intent?.getStringExtra("dLoc") ?: ""
        )

        syncData(trip)

        return START_NOT_STICKY
    }
}