package com.ayushshankhdhar.messq

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.ayushshankhdhar.messq.core.constants.Constants
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MessQApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCheckInstaller.install()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(Constants.CHANNEL_ID, "Order & mess updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
}
