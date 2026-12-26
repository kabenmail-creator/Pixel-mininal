package com.pixelminimal.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            MinuteTickReceiver.ACTION_TICK, Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, PixelMinimalWidget::class.java))
                updateAll(context, manager, ids)
                scheduleNextMinute(context)
            }
        }
    }

    companion object {
        fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val date = SimpleDateFormat("EEE d MMM", Locale("es", "ES")).format(Date())
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_pixel_minimal)
                views.setTextViewText(R.id.time_text, SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
                views.setTextViewText(R.id.weather_line, "--° · Consultando tiempo · $date")
                val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_root, open)
                manager.updateAppWidget(id, views)
            }
            thread(name = "pixel-weather") {
                val prefs = context.getSharedPreferences("pixel_minimal", Context.MODE_PRIVATE)
                val city = prefs.getString("city", "Jerez de la Frontera") ?: "Jerez de la Frontera"
                val weather = fetchWeather(city)
                if (weather != null) {
                    val updatedDate = SimpleDateFormat("EEE d MMM", Locale("es", "ES")).format(Date())
                    ids.forEach { id ->
                        val views = RemoteViews(context.packageName, R.layout.widget_pixel_minimal)
                        views.setTextViewText(R.id.time_text, SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
                        views.setTextViewText(R.id.weather_line, "${weather.first}° · ${weather.second} · $updatedDate")
                        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                        views.setOnClickPendingIntent(R.id.widget_root, open)
                        manager.updateAppWidget(id, views)
                    }
                }
            }
        }

        private fun fetchWeather(city: String): Pair<Int, String>? {
            return try {
                val q = URLEncoder.encode(city, "UTF-8")
                val geo = (URL("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=es&format=json").openConnection() as HttpURLConnection).run {
                    connectTimeout = 7000
                    readTimeout = 7000
                    inputStream.bufferedReader().use { it.readText() }.also { disconnect() }
                }
                val result = JSONObject(geo).optJSONArray("results") ?: return null
                if (result.length() == 0) return null
                val place = result.getJSONObject(0)
                val lat = place.getDouble("latitude")
                val lon = place.getDouble("longitude")
                val raw = (URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto").openConnection() as HttpURLConnection).run {
                    connectTimeout = 7000
                    readTimeout = 7000
                    inputStream.bufferedReader().use { it.readText() }.also { disconnect() }
                }
                val current = JSONObject(raw).getJSONObject("current")
                val temp = current.getDouble("temperature_2m").toInt()
                val code = current.getInt("weather_code")
                temp to description(code)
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
