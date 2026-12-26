package com.pixelminimal.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class PixelMinimalWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAll(context, manager, ids)
        scheduleNextMinute(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        updateAll(context, manager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            MinuteTickReceiver.ACTION_TICK, Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, PixelMinimalWidget::class.java))
                updateAll(context, manager, ids)
                scheduleNextMinute(context)
            }
        }
    }

    companion object {
        fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray) {
            ids.forEach { id ->
                val views = buildViews(context, manager, id, "Consultando tiempo…")
                manager.updateAppWidget(id, views)
            }
            thread(name = "pixel-weather") {
                val prefs = context.getSharedPreferences("pixel_minimal", Context.MODE_PRIVATE)
                val city = prefs.getString("city", "Jerez de la Frontera") ?: "Jerez de la Frontera"
                val weather = fetchWeather(city, prefs)
                if (weather != null) {
                    ids.forEach { id ->
                        manager.updateAppWidget(id, buildViews(context, manager, id, "${weather.first}° · ${weather.second}"))
                    }
                }
            }
        }

        private fun buildViews(context: Context, manager: AppWidgetManager, id: Int, weather: String): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_pixel_minimal)
            views.setTextViewText(R.id.time_text, SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
            val nextAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                managerContextAlarm(context)
            } else null
            val alarmText = nextAlarm?.let { "  ·  ⏰ ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it))}" } ?: ""
            val date = SimpleDateFormat("EEE d MMM", Locale("es", "ES")).format(Date())
            views.setTextViewText(R.id.weather_line, "$weather$alarmText  ·  $date")

            val clockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
            if (clockIntent.resolveActivity(context.packageManager) == null) {
                clockIntent.action = AlarmClock.ACTION_SET_ALARM
            }
            val clockPending = PendingIntent.getActivity(context, 100, clockIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.time_text, clockPending)

            val weatherAppIntent = Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_WEATHER")
            val weatherIntent = if (weatherAppIntent.resolveActivity(context.packageManager) != null) {
                weatherAppIntent
            } else {
                Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, "el tiempo cerca de mí")
            }
            val weatherPending = PendingIntent.getActivity(context, 101, weatherIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.weather_icon, weatherPending)
            views.setOnClickPendingIntent(R.id.weather_line, weatherPending)

            val options = manager.getAppWidgetOptions(id)
            val width = maxOf(
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 180)
            ).coerceAtLeast(120)
            val height = maxOf(
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 190),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 190)
            ).coerceAtLeast(120)
            val basis = minOf(width, height)
            val clockSp = (basis * 0.43f).coerceIn(38f, 94f)
            views.setTextViewTextSize(R.id.time_text, android.util.TypedValue.COMPLEX_UNIT_SP, clockSp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val icon = (basis * 0.57f).toInt().coerceIn(58, 132)
                views.setViewLayoutWidth(R.id.weather_icon, icon.toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP)
                views.setViewLayoutHeight(R.id.weather_icon, (icon * 0.78f).toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP)
            }
            views.setTextViewTextSize(R.id.weather_line, android.util.TypedValue.COMPLEX_UNIT_SP, (basis * 0.055f).coerceIn(9f, 13f))
            return views
        }

        private fun managerContextAlarm(context: Context): Long? {
            return try {
                val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                manager.nextAlarmClock?.triggerTime
            } catch (_: Exception) { null }
        }

        private fun fetchWeather(city: String, prefs: android.content.SharedPreferences): Pair<Int, String>? {
            return try {
                var latitude = prefs.getString("latitude", null)?.toDoubleOrNull()
                var longitude = prefs.getString("longitude", null)?.toDoubleOrNull()
                if (latitude == null || longitude == null) {
                    val q = URLEncoder.encode(city, "UTF-8")
                    val geo = (URL("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=es&format=json").openConnection() as HttpURLConnection).run {
                        connectTimeout = 7000
                        readTimeout = 7000
                        inputStream.bufferedReader().use { it.readText() }.also { disconnect() }
                    }
                    val result = JSONObject(geo).optJSONArray("results") ?: return null
                    if (result.length() == 0) return null
                    val place = result.getJSONObject(0)
                    latitude = place.getDouble("latitude")
                    longitude = place.getDouble("longitude")
                }
                val raw = (URL("https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code&timezone=auto").openConnection() as HttpURLConnection).run {
                    connectTimeout = 7000
                    readTimeout = 7000
                    inputStream.bufferedReader().use { it.readText() }.also { disconnect() }
                }
                val current = JSONObject(raw).getJSONObject("current")
                current.getDouble("temperature_2m").toInt() to description(current.getInt("weather_code"))
            } catch (_: Exception) { null }
        }

        private fun description(code: Int): String = when (code) {
            0 -> "Despejado"
            1, 2 -> "Poco nuboso"
            3 -> "Nublado"
            45, 48 -> "Niebla"
            51, 53, 55, 56, 57 -> "Llovizna"
            61, 63, 65, 66, 67, 80, 81, 82 -> "Lluvia"
            71, 73, 75, 77, 85, 86 -> "Nieve"
            95, 96, 99 -> "Tormenta"
            else -> "Tiempo variable"
        }

        fun scheduleNextMinute(context: Context) {
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, MinuteTickReceiver::class.java).setAction(MinuteTickReceiver.ACTION_TICK)
            val pending = PendingIntent.getBroadcast(context, 42, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val next = (System.currentTimeMillis() / 60000L + 1L) * 60000L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) alarm.setAndAllowWhileIdle(AlarmManager.RTC, next, pending)
            else alarm.set(AlarmManager.RTC, next, pending)
        }
    }
}
