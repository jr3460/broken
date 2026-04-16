package org.ride2ride.ride2ridedispatch.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.ride2ride.ride2ridedispatch.logic.TripData
import timber.log.Timber

class RideLedgerHelper private constructor(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    private val _tripUpdates = MutableSharedFlow<Unit>(replay = 1)
    val tripUpdates: Flow<Unit> = _tripUpdates.asSharedFlow()

    companion object {
        private const val DATABASE_NAME = "Ride2RideDispatch.db"
        private const val DATABASE_VERSION = 5
        const val TABLE_TRIPS = "trips"

        const val COL_UUID = "uuid"
        const val COL_SHIFT_ID = "shift_id"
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
        const val COL_IS_VERIFIED = "is_verified"
        const val COL_TIMESTAMP = "timestamp"

        @Volatile
        private var INSTANCE: RideLedgerHelper? = null

        fun getInstance(context: Context): RideLedgerHelper {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: RideLedgerHelper(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_TRIPS (
                $COL_UUID TEXT PRIMARY KEY,
                $COL_SHIFT_ID TEXT,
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
                $COL_IS_VERIFIED INTEGER DEFAULT 0,
                $COL_TIMESTAMP DATETIME DEFAULT CURRENT_TIMESTAMP
            )
        """.trimIndent()
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE $TABLE_TRIPS ADD COLUMN $COL_IS_VERIFIED INTEGER DEFAULT 0")
        }
    }

    fun insertFullTrip(trip: TripData) {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COL_UUID, trip.uuid)
            put(COL_SHIFT_ID, trip.shiftId)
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
            put(COL_IS_VERIFIED, if (trip.isVerified) 1 else 0)
        }
        db.insert(TABLE_TRIPS, null, values)
        _tripUpdates.tryEmit(Unit)
    }

    fun reconcileVerifiedTrip(rideType: String, finalFare: Double) {
        val db = this.writableDatabase
        val findQuery = "SELECT $COL_UUID FROM $TABLE_TRIPS WHERE $COL_TYPE LIKE ? AND $COL_IS_VERIFIED = 0 ORDER BY $COL_TIMESTAMP DESC LIMIT 1"
        val cursor = db.rawQuery(findQuery, arrayOf("%$rideType%"))

        if (cursor.moveToFirst()) {
            val uuid = cursor.getString(0)
            val values = ContentValues().apply {
                put(COL_FARE, finalFare)
                put(COL_IS_VERIFIED, 1)
            }
            db.update(TABLE_TRIPS, values, "$COL_UUID = ?", arrayOf(uuid))
            Timber.i("Ledger: Reconciled $uuid with final fare $$finalFare")
        }
        cursor.close()
        _tripUpdates.tryEmit(Unit)
    }

    fun getAllTripsForDay(): List<TripData> {
        val trips = mutableListOf<TripData>()
        val db = this.readableDatabase
        val query = "SELECT * FROM $TABLE_TRIPS WHERE date($COL_TIMESTAMP, 'localtime', '-4 hours') = date('now', 'localtime', '-4 hours') ORDER BY $COL_TIMESTAMP DESC"
        val cursor = db.rawQuery(query, null)
        if (cursor.moveToFirst()) {
            do {
                trips.add(TripData(
                    uuid = cursor.getString(cursor.getColumnIndexOrThrow(COL_UUID)),
                    fare = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_FARE)),
                    type = cursor.getString(cursor.getColumnIndexOrThrow(COL_TYPE)),
                    isVerified = cursor.getInt(cursor.getColumnIndexOrThrow(COL_IS_VERIFIED)) == 1
                ))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return trips
    }

    fun getDailyFareTotal(): Double {
        val db = this.readableDatabase
        var total = 0.0
        val query = "SELECT SUM($COL_FARE) FROM $TABLE_TRIPS WHERE date($COL_TIMESTAMP, 'localtime', '-4 hours') = date('now', 'localtime', '-4 hours')"
        val cursor = db.rawQuery(query, null)
        if (cursor.moveToFirst()) total = cursor.getDouble(0)
        cursor.close()
        return total
    }

    fun deleteTrip(uuid: String) {
        val db = this.writableDatabase
        db.delete(TABLE_TRIPS, "$COL_UUID = ?", arrayOf(uuid))
        _tripUpdates.tryEmit(Unit)
    }
}