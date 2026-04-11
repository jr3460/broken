package org.ride2ride.ride2ridedispatch.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.ride2ride.ride2ridedispatch.logic.TripData
import timber.log.Timber

class RideLedgerHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "Ride2RideDispatch.db"
        private const val DATABASE_VERSION = 3
        const val TABLE_TRIPS = "trips"

        const val COL_UUID = "uuid"
        const val COL_FARE = "fare"
        const val COL_SURGE = "surge"
        const val COL_RATING = "rating"
        const val COL_P_LOC = "pickup_location"
        const val COL_P_DIST = "pickup_dist_mi"
        const val COL_P_TIME = "pickup_time_min"
        const val COL_D_LOC = "dropoff_location"
        const val COL_D_DIST = "dropoff_dist_mi"
        const val COL_D_TIME = "dropoff_time_min"
        const val COL_TYPE = "ride_type"
        const val COL_CONTEXT = "ride_context"
        const val COL_TIMESTAMP = "timestamp"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_TRIPS (
                $COL_UUID TEXT PRIMARY KEY,
                $COL_FARE REAL,
                $COL_SURGE REAL,
                $COL_RATING REAL,
                $COL_P_LOC TEXT,
                $COL_P_DIST REAL,
                $COL_P_TIME INTEGER,
                $COL_D_LOC TEXT,
                $COL_D_DIST REAL,
                $COL_D_TIME INTEGER,
                $COL_TYPE TEXT,
                $COL_CONTEXT TEXT,
                $COL_TIMESTAMP DATETIME DEFAULT CURRENT_TIMESTAMP
            )
        """.trimIndent()
        db.execSQL(createTable)
        Timber.i("Database created: $TABLE_TRIPS table initialized.")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        Timber.w("Database upgrading from version $oldVersion to $newVersion.")
        if (oldVersion < 3) {
            db.execSQL("DROP TABLE IF EXISTS $TABLE_TRIPS")
            onCreate(db)
            Timber.i("Database upgrade complete: tables recreated.")
        }
    }

    fun insertFullTrip(trip: TripData) {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COL_UUID, trip.uuid)
            put(COL_FARE, trip.fare)
            put(COL_SURGE, trip.surge)
            put(COL_RATING, trip.rating)
            put(COL_P_LOC, trip.pLoc)
            put(COL_P_DIST, trip.pDist)
            put(COL_P_TIME, trip.pTime)
            put(COL_D_LOC, trip.dLoc)
            put(COL_D_DIST, trip.dDist)
            put(COL_D_TIME, trip.dTime)
            put(COL_TYPE, trip.type)
            put(COL_CONTEXT, trip.context)
        }
        val result = db.insert(TABLE_TRIPS, null, values)
        db.close()

        if (result != -1L) {
            Timber.i("Inserted trip data into ledger. UUID: ${trip.uuid}, Fare: $${trip.fare}")
        } else {
            Timber.e("Failed to insert trip data into ledger. UUID: ${trip.uuid}")
        }
    }

    fun getDailyFareTotal(): Double {
        val db = this.readableDatabase
        var total = 0.0

        // FIXED: Applied '-4 hours' offset to align with Uber's 4 AM reset cycle.
        // This ensures earnings between Midnight and 4:00 AM stay on the "Business Day" that started the previous morning.
        val query = """
            SELECT SUM($COL_FARE) FROM $TABLE_TRIPS 
            WHERE date($COL_TIMESTAMP, 'localtime', '-4 hours') = date('now', 'localtime', '-4 hours')
        """.trimIndent()

        val cursor = db.rawQuery(query, null)
        if (cursor.moveToFirst()) {
            total = cursor.getDouble(0)
        }
        cursor.close()

        Timber.d("Queried daily fare total: $$total")
        return total
    }
}