package com.moviclub.app.core.hardware.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

class WorkoutTrackingService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
