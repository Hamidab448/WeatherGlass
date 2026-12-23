package com.example.weatherglass

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class WeatherWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.weather_widget)
            views.setTextViewText(R.id.city, "در حال دریافت موقعیت…")
            views.setTextViewText(R.id.condition, "برای به‌روزرسانی برنامه را باز کنید")
            manager.updateAppWidget(id, views)
        }
        WeatherWorker.updateNow(context)
    }
}
