package com.pixelminimal.widget

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val locationRequestCode = 77

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("pixel_minimal", MODE_PRIVATE)
        val city = EditText(this).apply {
            setText(prefs.getString("city", "Jerez de la Frontera") ?: "Jerez de la Frontera")
            hint = "Ciudad alternativa (si no das ubicación)"
            setSingleLine(true)
        }
        val save = Button(this).apply {
            text = "Guardar y actualizar widget"
            setOnClickListener {
                prefs.edit().putString("city", city.text.toString().trim().ifBlank { "Jerez de la Frontera" }).apply()
                refreshWidget()
                finish()
            }
        }
        val location = Button(this).apply {
            text = "Usar ubicación del teléfono"
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    saveLastKnownLocation()
                } else {
                    requestPermissions(arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ), locationRequestCode)
                }
            }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
            addView(TextView(this@MainActivity).apply {
                text = "Pixel Minimal\n\nLa hora abre Google Reloj. El widget muestra la próxima alarma del sistema. Para ajustar el tiempo a tu posición, permite el acceso a la ubicación del teléfono. No lee los datos privados de Google Weather."
                textSize = 17f
            })
            addView(location)
            addView(city)
            addView(save)
        }
        setContentView(root)
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            saveLastKnownLocation()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == locationRequestCode && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
            saveLastKnownLocation()
        }
    }

    private fun saveLastKnownLocation() {
        try {
            val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = locationManager.getProviders(true)
            val best = providers.mapNotNull { provider ->
                try { locationManager.getLastKnownLocation(provider) } catch (_: SecurityException) { null }
            }.maxByOrNull { it.time }
            if (best != null) {
                getSharedPreferences("pixel_minimal", MODE_PRIVATE).edit()
                    .putString("latitude", best.latitude.toString())
                    .putString("longitude", best.longitude.toString())
                    .apply()
                refreshWidget()
            }
        } catch (_: Exception) { }
    }

    private fun refreshWidget() {
        val manager = AppWidgetManager.getInstance(this)
        val ids = manager.getAppWidgetIds(ComponentName(this, PixelMinimalWidget::class.java))
        PixelMinimalWidget.updateAll(this, manager, ids)
    }
}
