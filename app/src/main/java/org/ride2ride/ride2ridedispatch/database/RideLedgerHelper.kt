package org.ride2ride.ride2ridedispatch.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

class RideLedgerHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "Ride2RideLedger.db"
        private const val DATABASE_VERSION = 1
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
        val createTable = ("CREATE TABLE $TABLE_NAME (" +
                "$COL_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "$COL_FARE TEXT, " +
                "$COL_TIME TEXT, " +
                "$COL_DISTANCE TEXT, " +
                "$COL_RATING TEXT, " +
                "$COL_TIMESTAMP DATETIME DEFAULT CURRENT_TIMESTAMP)")
        db?.execSQL(createTable)
        Log.d("R2R_Database", "Ledger Table Created.")
    }

    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        db?.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    // Function to save the "Scouted" data
    fun saveTrip(fare: String, time: String, distance: String, rating: String): Long {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COL_FARE, fare)
            put(COL_TIME, time)
            put(COL_DISTANCE, distance)
            put(COL_RATING, rating)
        }
        val success = db.insert(TABLE_NAME, null, values)
        db.close()
        return success
    }
}