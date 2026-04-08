package org.ride2ride.ride2ridedispatch.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.ride2ride.ride2ridedispatch.utils.FileLogger

data class Trip(
    val id: Int,
    val fare: Double,
    val time: Double,
    val distance: Double,
    val rating: Double,
    val timestamp: String
)

data class DailySummary(
    val totalFare: Double = 0.0,
    val totalDistance: Double = 0.0,
    val totalTime: Double = 0.0,
    val rideCount: Int = 0
)

class RideLedgerHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    private val appContext = context

    companion object {
        private const val DATABASE_NAME = "Ride2RideLedger.db"
        private const val DATABASE_VERSION = 2
        private const val TABLE_NAME = "trips"

        private const val COL_ID = "id"
        private const val COL_FARE = "fare"
        private const val COL_TIME = "time_mins"
        private const val COL_DISTANCE = "distance_mi"
        private const val COL_RATING = "rating"
        private const val COL_TIMESTAMP = "timestamp"
    }

    override fun onCreate(db: SQLiteDatabase?) {
        val createTable = ("CREATE TABLE $TABLE_NAME (" +
                "$COL_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "$COL_FARE REAL, " +
                "$COL_TIME REAL, " +
                "$COL_DISTANCE REAL, " +
                "$COL_RATING REAL, " +
                "$COL_TIMESTAMP DATETIME DEFAULT CURRENT_TIMESTAMP)")
        db?.execSQL(createTable)
        FileLogger.log(appContext, "DATABASE", "Ledger Table Created (v$DATABASE_VERSION).")
    }

    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        db?.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
        FileLogger.log(appContext, "DATABASE", "Ledger Upgraded from $oldVersion to $newVersion.")
    }

    fun saveTrip(fare: Double, time: Double, distance: Double, rating: Double): Long {
        val db = this.writableDatabase
        val success: Long
        try {
            val values = ContentValues().apply {
                put(COL_FARE, fare)
                put(COL_TIME, time)
                put(COL_DISTANCE, distance)
                put(COL_RATING, rating)
            }
            success = db.insert(TABLE_NAME, null, values)

            if (success != -1L) {
                FileLogger.log(appContext, "DATABASE", "SUCCESS: Trip saved locally. ID: $success, Fare: $$fare")
            } else {
                FileLogger.log(appContext, "DATABASE", "FAILED: Could not insert trip into SQLite.")
            }
        } catch (e: Exception) {
            FileLogger.log(appContext, "DATABASE", "FATAL: ${e.message}")
            return -1L
        } finally {
            db.close()
        }
        return success
    }

    fun getRecentTrips(): List<Trip> {
        val tripList = mutableListOf<Trip>()
        val db = this.readableDatabase
        val query = "SELECT * FROM $TABLE_NAME ORDER BY $COL_ID DESC LIMIT 50"

        try {
            val cursor = db.rawQuery(query, null)
            if (cursor.moveToFirst()) {
                do {
                    val trip = Trip(
                        id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ID)),
                        fare = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_FARE)),
                        time = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_TIME)),
                        distance = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_DISTANCE)),
                        rating = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_RATING)),
                        timestamp = cursor.getString(cursor.getColumnIndexOrThrow(COL_TIMESTAMP))
                    )
                    tripList.add(trip)
                } while (cursor.moveToNext())
            }
            cursor.close()
        } catch (e: Exception) {
            FileLogger.log(appContext, "DATABASE", "Read Error: ${e.message}")
        } finally {
            db.close()
        }
        return tripList
    }

    fun getTodaySummary(): DailySummary {
        var summary = DailySummary()
        val db = this.readableDatabase

        // SQLite trick: date('now', 'localtime') ensures it grabs today's rides based on the device timezone
        val query = """
            SELECT 
                SUM($COL_FARE) as total_fare, 
                SUM($COL_DISTANCE) as total_distance, 
                SUM($COL_TIME) as total_time,
                COUNT($COL_ID) as ride_count
            FROM $TABLE_NAME 
            WHERE date($COL_TIMESTAMP) = date('now', 'localtime')
        """.trimIndent()

        try {
            val cursor = db.rawQuery(query, null)
            if (cursor.moveToFirst()) {
                val totalFare = cursor.getDouble(cursor.getColumnIndexOrThrow("total_fare"))
                val totalDist = cursor.getDouble(cursor.getColumnIndexOrThrow("total_distance"))
                val totalTime = cursor.getDouble(cursor.getColumnIndexOrThrow("total_time"))
                val count = cursor.getInt(cursor.getColumnIndexOrThrow("ride_count"))
                summary = DailySummary(totalFare, totalDist, totalTime, count)
            }
            cursor.close()
        } catch (e: Exception) {
            FileLogger.log(appContext, "DATABASE", "Summary Error: ${e.message}")
        } finally {
            db.close()
        }
        return summary
    }
}