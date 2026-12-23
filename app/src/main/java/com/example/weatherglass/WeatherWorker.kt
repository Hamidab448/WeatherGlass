package com.example.weatherglass

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.net.URL
import java.util.Locale

class WeatherWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result = try {
        refresh(applicationContext)
        Result.success()
    } catch (_: Exception) { Result.retry() }

    companion object {
        fun updateNow(context: Context) {
            val request = androidx.work.OneTimeWorkRequestBuilder<WeatherWorker>().build()
            androidx.work.WorkManager.getInstance(context).enqueue(request)
        }

        private fun refresh(context: Context) {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!fine && !coarse) return

            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc: Location = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .mapNotNull { provider ->
                    try { if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null }
                    catch (_: SecurityException) { null }
                }.maxByOrNull { it.time } ?: return

            val endpoint = "https://api.open-meteo.com/v1/forecast?latitude=${loc.latitude}&longitude=${loc.longitude}" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m,surface_pressure,uv_index" +
                "&hourly=temperature_2m,weather_code&forecast_days=1&timezone=auto"
            val json = JSONObject(URL(endpoint).readText())
            val current = json.getJSONObject("current")
            val code = current.getInt("weather_code")
            val temp = current.getDouble("temperature_2m").toInt()
            val feels = current.getDouble("apparent_temperature").toInt()
            val humidity = current.getInt("relative_humidity_2m")
            val wind = current.getDouble("wind_speed_10m").toInt()
            val pressure = current.optDouble("surface_pressure", Double.NaN).let { if (it.isNaN()) "--" else it.toInt().toString() }
            val uv = current.optDouble("uv_index", Double.NaN).let { if (it.isNaN()) "--" else it.toInt().toString() }
            val isDay = current.getInt("is_day") == 1
            val city = try {
                @Suppress("DEPRECATION")
                Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)
                    ?.firstOrNull()?.locality ?: "موقعیت فعلی"
            } catch (_: Exception) { "موقعیت فعلی" }

            val condition = conditionFa(code)
            val art = when {
                code in 71..77 || code in 85..86 -> R.drawable.weather_snow
                code in 51..67 || code in 80..82 -> R.drawable.weather_rain
                code >= 95 -> R.drawable.weather_rain
                !isDay -> R.drawable.weather_night
                code == 0 -> R.drawable.weather_sun
                code in 1..3 -> R.drawable.weather_partly
                else -> R.drawable.weather_cloud
            }

            val hourly = json.getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val temps = hourly.getJSONArray("temperature_2m")
            val codes = hourly.getJSONArray("weather_code")
            val now = current.getString("time")
            var start = 0
            for (i in 0 until times.length()) {
                if (times.getString(i) >= now) { start = i; break }
            }
            val forecast = (0 until 4).joinToString("   •   ") { offset ->
                val i = (start + offset * 2).coerceAtMost(temps.length() - 1)
                "${temps.getDouble(i).toInt()}° ${miniIcon(codes.getInt(i))}"
            }

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WeatherWidget::class.java))
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.weather_widget)
                views.setTextViewText(R.id.city, city)
                views.setTextViewText(R.id.temp, "${temp}°")
                views.setTextViewText(R.id.condition, condition)
                views.setTextViewText(R.id.feels, "احساس‌شده ${feels}°")
                views.setImageViewResource(R.id.weather_art, art)
                views.setTextViewText(R.id.details, "رطوبت ${humidity}%   •   باد ${wind} km/h   •   فشار ${pressure} hPa   •   UV ${uv}")
                views.setTextViewText(R.id.forecast, "ساعات آینده: $forecast")
                views.setTextViewText(R.id.updated, "LIVE")
                manager.updateAppWidget(id, views)
            }
        }

        private fun miniIcon(code: Int) = when {
            code in 71..77 || code in 85..86 -> "❄"
            code in 51..67 || code in 80..82 -> "🌧"
            code >= 95 -> "⛈"
            code == 0 -> "☀"
            code in 1..3 -> "☁"
            else -> "🌙"
        }

        private fun conditionFa(code: Int) = when {
            code == 0 -> "آسمان صاف"
            code in 1..3 -> "کمی تا قسمتی ابری"
            code in 45..48 -> "مه‌آلود"
            code in 51..67 || code in 80..82 -> "بارانی"
            code in 71..77 || code in 85..86 -> "برفی"
            code >= 95 -> "طوفان تندری"
            else -> "وضعیت متغیر"
        }
    }
}
