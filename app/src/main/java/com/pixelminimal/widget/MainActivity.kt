package com.pixelminimal.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("pixel_minimal", MODE_PRIVATE)
        val city = EditText(this).apply {
            setText(prefs.getString("city", "Jerez de la Frontera") ?: "Jerez de la Frontera")
            hint = "Ciudad para el tiempo"
            setSingleLine(true)
        }
        val save = Button(this).apply {
            text = "Guardar ciudad y actualizar"
            setOnClickListener {
                val value = city.text.toString().trim().ifBlank { "Jerez de la Frontera" }
                prefs.edit().putString("city", value).apply()
                val manager = AppWidgetManager.getInstance(this@MainActivity)
                val ids = manager.getAppWidgetIds(ComponentName(this@MainActivity, PixelMinimalWidget::class.java))
                PixelMinimalWidget.updateAll(this@MainActivity, manager, ids)
                finish()
            }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
            addView(TextView(this@MainActivity).apply {
                text = "Pixel Minimal\n\nElige la ciudad de la que quieres consultar la meteorología. La hora y la fecha se obtienen del teléfono."
                textSize = 18f
            })
            addView(city)
            addView(save)
        }
        setContentView(root)
    }
}
