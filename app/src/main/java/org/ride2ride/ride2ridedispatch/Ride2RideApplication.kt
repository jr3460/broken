package org.ride2ride.ride2ridedispatch

import android.app.Application
import timber.log.Timber

class Ride2RideApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Plant the Timber debug tree so it intercepts all logs
        Timber.plant(Timber.DebugTree())
    }
}