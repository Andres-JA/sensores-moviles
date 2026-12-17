package com.example.tarjetas

import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.asin
import kotlin.math.roundToInt

class AjustesActivity : AppCompatActivity() {

    private val prefs: SharedPreferences by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes)

        enlazar(
            findViewById(R.id.barraSacudida), findViewById(R.id.valorSacudida),
            SACUDIDA, MIN_SACUDIDA, DEF_SACUDIDA
        ) { "Fuerza de sacudida: $it m/s²" }

        enlazar(
            findViewById(R.id.barraInclinacion), findViewById(R.id.valorInclinacion),
            INCLINACION, MIN_INCLINACION, DEF_INCLINACION
        ) {
            val grados = Math.toDegrees(asin(it / 9.81)).roundToInt()
            "Inclinación necesaria: $it m/s² (~$grados°)"
        }

        findViewById<Button>(R.id.restablecer).setOnClickListener {
            prefs.edit().clear().apply()
            recreate()
        }
    }

    private fun enlazar(
        barra: SeekBar, etiqueta: TextView, clave: String,
        minimo: Int, defecto: Int, formato: (Int) -> String
    ) {
        barra.progress = prefs.getInt(clave, defecto) - minimo
        etiqueta.text = formato(barra.progress + minimo)
        barra.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, progreso: Int, delUsuario: Boolean) {
                val valor = progreso + minimo
                etiqueta.text = formato(valor)
                if (delUsuario) prefs.edit().putInt(clave, valor).apply()
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
    }

    companion object {
        const val PREFS = "ajustes"
        const val SACUDIDA = "sacudida"
        const val INCLINACION = "inclinacion"
        const val DEF_SACUDIDA = 12
        const val DEF_INCLINACION = 5
        const val MIN_SACUDIDA = 8
        const val MIN_INCLINACION = 3
    }
}