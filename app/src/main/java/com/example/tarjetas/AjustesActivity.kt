package com.example.tarjetas

import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.asin
import kotlin.math.roundToInt

class AjustesActivity : AppCompatActivity() {

    private val prefs: SharedPreferences by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }

    private var sacudidaPendiente = DEF_SACUDIDA
    private var inclinacionPendiente = DEF_INCLINACION
    private var laberintoPendiente = DEF_SENSIBILIDAD_LABERINTO

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes)

        sacudidaPendiente = prefs.getInt(SACUDIDA, DEF_SACUDIDA)
        inclinacionPendiente = prefs.getInt(INCLINACION, DEF_INCLINACION)
        laberintoPendiente = prefs.getInt(SENSIBILIDAD_LABERINTO, DEF_SENSIBILIDAD_LABERINTO)

        val barraSacudida = findViewById<SeekBar>(R.id.barraSacudida)
        val txtSacudida = findViewById<TextView>(R.id.valorSacudida)
        val barraInclinacion = findViewById<SeekBar>(R.id.barraInclinacion)
        val txtInclinacion = findViewById<TextView>(R.id.valorInclinacion)
        val barraLaberinto = findViewById<SeekBar>(R.id.barraLaberinto)
        val txtLaberinto = findViewById<TextView>(R.id.valorLaberinto)

        enlazar(
            barraSacudida, txtSacudida,
            sacudidaPendiente, MIN_SACUDIDA, 1,
            { sacudidaPendiente = it }
        ) { "Fuerza de sacudida (Tarjetas): $it m/s²" }

        enlazar(
            barraInclinacion, txtInclinacion,
            inclinacionPendiente, MIN_INCLINACION, 1,
            { inclinacionPendiente = it }
        ) {
            val grados = Math.toDegrees(asin(it / 9.81)).roundToInt()
            "Inclinación necesaria (Tarjetas): $it m/s² (~$grados°)"
        }

        enlazar(
            barraLaberinto, txtLaberinto,
            laberintoPendiente, MIN_LABERINTO, PASO_LABERINTO,
            { laberintoPendiente = it }
        ) { "Sensibilidad del laberinto: $it%" }

        findViewById<Button>(R.id.btnGuardar).setOnClickListener {
            prefs.edit()
                .putInt(SACUDIDA, sacudidaPendiente)
                .putInt(INCLINACION, inclinacionPendiente)
                .putInt(SENSIBILIDAD_LABERINTO, laberintoPendiente)
                .apply()
            Toast.makeText(this, "Ajustes guardados y aplicados", Toast.LENGTH_SHORT).show()
            finish()
        }

        findViewById<Button>(R.id.restablecer).setOnClickListener {
            sacudidaPendiente = DEF_SACUDIDA
            inclinacionPendiente = DEF_INCLINACION
            laberintoPendiente = DEF_SENSIBILIDAD_LABERINTO
            prefs.edit()
                .putInt(SACUDIDA, DEF_SACUDIDA)
                .putInt(INCLINACION, DEF_INCLINACION)
                .putInt(SENSIBILIDAD_LABERINTO, DEF_SENSIBILIDAD_LABERINTO)
                .apply()
            barraSacudida.progress = (DEF_SACUDIDA - MIN_SACUDIDA)
            barraInclinacion.progress = (DEF_INCLINACION - MIN_INCLINACION)
            barraLaberinto.progress = (DEF_SENSIBILIDAD_LABERINTO - MIN_LABERINTO) / PASO_LABERINTO
            Toast.makeText(this, "Valores restablecidos", Toast.LENGTH_SHORT).show()
        }
    }

    private fun enlazar(
        barra: SeekBar,
        etiqueta: TextView,
        valorInicial: Int,
        minimo: Int,
        paso: Int,
        alCambiar: (Int) -> Unit,
        formato: (Int) -> String
    ) {
        barra.progress = ((valorInicial - minimo) / paso).coerceIn(0, barra.max)
        etiqueta.text = formato(barra.progress * paso + minimo)
        barra.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, progreso: Int, delUsuario: Boolean) {
                val valor = progreso * paso + minimo
                etiqueta.text = formato(valor)
                alCambiar(valor)
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
    }

    companion object {
        const val PREFS = "ajustes"
        const val SACUDIDA = "sacudida"
        const val INCLINACION = "inclinacion"
        const val SENSIBILIDAD_LABERINTO = "sensibilidad_laberinto"
        const val DEF_SACUDIDA = 12
        const val DEF_INCLINACION = 5
        const val DEF_SENSIBILIDAD_LABERINTO = 100
        const val MIN_SACUDIDA = 8
        const val MIN_INCLINACION = 3
        const val MIN_LABERINTO = 60
        const val PASO_LABERINTO = 10
    }
}
