package com.example.weatherglass

import android.Manifest
import android.app.Activity
import android.os.Bundle
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ), 41)
        } else scheduleUpdates()
        setContentView(android.widget.TextView(this).apply {
            text = "Weather Glass\n\nاجازهٔ موقعیت مکانی را بدهید، سپس ویجت را از فهرست Widgets به صفحهٔ اصلی اضافه کنید."
            textSize = 18f
            setPadding(28, 48, 28, 28)
        })
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) scheduleUpdates()
    }

    private fun scheduleUpdates() {
        val work = PeriodicWorkRequestBuilder<WeatherWorker>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "weather_refresh", ExistingPeriodicWorkPolicy.UPDATE, work
        )
        WeatherWorker.updateNow(this)
    }
}
