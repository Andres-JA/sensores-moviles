package com.example.tarjetas

import android.hardware.*
import android.os.*
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs
import kotlin.math.sqrt

class EstudioActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var sensores: SensorManager
    private var acelerometro: Sensor? = null
    private var tarjetas = listOf<String>()
    private var actual = 0
    private var respuesta = false

    private var listo = false          // el celular volvió a estar derecho
    private var inicioInclinado = 0L
    private var ultimaSacudida = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_estudio)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val mazo = BaseDatos(this).buscar(intent.getLongExtra("id", 0L)) ?: return finish()
        title = mazo.nombre
        tarjetas = mazo.tarjetas.lines()

        sensores = getSystemService(SENSOR_SERVICE) as SensorManager
        acelerometro = sensores.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        findViewById<TextView>(R.id.estado).text =
            if (acelerometro == null) "Sin acelerómetro: usa los botones"
            else "Inclina para cambiar, sacude para voltear"

        findViewById<Button>(R.id.anterior).setOnClickListener { mover(-1) }
        findViewById<Button>(R.id.siguiente).setOnClickListener { mover(1) }
        findViewById<Button>(R.id.voltear).setOnClickListener { voltear() }
        mover(0)
    }

    private fun mover(cambio: Int) {
        actual = (actual + cambio).coerceIn(0, tarjetas.lastIndex)
        respuesta = false
        mostrar()
    }

    private fun voltear() {
        respuesta = !respuesta
        mostrar()
    }

    private fun mostrar() {
        val partes = tarjetas[actual].split("=", limit = 2)
        findViewById<TextView>(R.id.contador).text =
            "Tarjeta ${actual + 1} de ${tarjetas.size} · " + if (respuesta) "Respuesta" else "Pregunta"
        findViewById<TextView>(R.id.texto).text = partes[if (respuesta) 1 else 0].trim()
    }

    override fun onResume() {
        super.onResume()
        listo = false
        acelerometro?.let { sensores.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onPause() {
        super.onPause()
        if (acelerometro != null) sensores.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        findViewById<TextView>(R.id.ejes).text = "X: %.1f   Y: %.1f   Z: %.1f".format(x, y, z)

        val fuerza = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        val ahora = SystemClock.elapsedRealtime()

        // Sacudida: fuerza mucho mayor que la gravedad
        if (fuerza > 2.0f) {
            if (ahora - ultimaSacudida > 1000) voltear()
            ultimaSacudida = ahora
            listo = false
            return
        }
        if (ahora - ultimaSacudida < 600) return

        if (abs(x) < 2.5f) {
            listo = true
            inicioInclinado = 0L
        } else if (listo && abs(x) > 5f && fuerza < 1.3f) {
            // La inclinación debe mantenerse un instante
            if (inicioInclinado == 0L) inicioInclinado = ahora
            else if (ahora - inicioInclinado > 200) {
                mover(if (x < 0) 1 else -1)
                listo = false
            }
        } else {
            inicioInclinado = 0L
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
