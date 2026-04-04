package org.ride2ride.ride2ridedispatch.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.ride2ride.ride2ridedispatch.utils.FileLogger

class RideLedgerHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    private val appContext = context

    companion object {
        private const val DATABASE_NAME = "Ride2RideLedger.db"
        // Bumped version to 2 to trigger the schema update for numeric types
        private const val DATABASE_VERSION = 2
        private const val TABLE_NAME = "trips"

        // Column Names
        private const val COL_ID = "id"
        private const val COL_FARE = "fare"
        private const val COL_TIME = "time_mins"
        private const val COL_DISTANCE = "distance_mi"
        private const val COL_RATING = "rating"
        private const val COL_TIMESTAMP = "timestamp"
    }

    override fun onCreate(db: SQLiteDatabase?) {
        // Changed columns from TEXT to REAL for math operations later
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
        // If we upgrade, we drop and recreate for simplicity in this dev stage
        db?.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
        FileLogger.log(appContext, "DATABASE", "Ledger Upgraded from $oldVersion to $newVersion.")
    }

    /**
     * Updated to accept Doubles and Ints to match the data coming from Scout/BlackBox.
     * This prevents you from having to convert everything to Strings before saving.
     */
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
}