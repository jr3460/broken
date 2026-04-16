package org.ride2ride.ride2ridedispatch

import android.app.Application
import timber.log.Timber
import org.ride2ride.ride2ridedispatch.utils.FileLoggingTree

class Ride2RideApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Plant the Timber debug tree so it intercepts all logs for Logcat
        Timber.plant(Timber.DebugTree())

        // Plant the custom FileLoggingTree to write to ScoutService_CrashLog.txt
        Timber.plant(FileLoggingTree(this))
    }
}