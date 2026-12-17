package com.example.tarjetas

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class EstudioActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var sensores: SensorManager
    private var acelerometro: Sensor? = null
    private var proximidad: Sensor? = null

    private lateinit var txtContador: TextView
    private lateinit var txtTexto: TextView
    private lateinit var txtEjes: TextView
    private lateinit var txtEstado: TextView

    private var tarjetas = listOf<String>()
    private var actual = 0
    private var respuesta = false
    private var pausado = false

    private var ultimoRefrescoEjes = 0L
    private var cerca = false
    private var tapadoDesde = 0L

    private val detector = DetectorGestos { aplicar(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_estudio)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val mazo = BaseDatos(this).buscar(intent.getLongExtra("id", 0L)) ?: run {
            finish(); return
        }
        title = mazo.nombre
        tarjetas = mazo.tarjetas.lines()

        txtContador = findViewById(R.id.contador)
        txtTexto = findViewById(R.id.texto)
        txtEjes = findViewById(R.id.ejes)
        txtEstado = findViewById(R.id.estado)

        // Estado guardado (por si Android recrea la Activity)
        actual = (savedInstanceState?.getInt("actual") ?: 0).coerceIn(0, tarjetas.lastIndex)
        respuesta = savedInstanceState?.getBoolean("respuesta") ?: false

        sensores = getSystemService(SENSOR_SERVICE) as SensorManager
        acelerometro = sensores.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        proximidad = sensores.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        txtEstado.text = textoEstado()

        findViewById<Button>(R.id.anterior).setOnClickListener { mover(-1) }
        findViewById<Button>(R.id.siguiente).setOnClickListener { mover(1) }
        findViewById<Button>(R.id.voltear).setOnClickListener { voltear() }
        mostrar()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("actual", actual)
        outState.putBoolean("respuesta", respuesta)
    }

    // ---------- Lógica de tarjetas ----------

    /** Devuelve true si realmente cambió de tarjeta. */
    private fun mover(cambio: Int): Boolean {
        val nuevo = (actual + cambio).coerceIn(0, tarjetas.lastIndex)
        if (nuevo == actual) {
            avisar(if (cambio > 0) "Última tarjeta" else "Primera tarjeta")
            return false
        }
        actual = nuevo
        respuesta = false
        transicion(girar = false)
        return true
    }

    private fun voltear(): Boolean {
        respuesta = !respuesta
        transicion(girar = true)
        return true
    }

    private fun mostrar() {
        val partes = tarjetas[actual].split("=", limit = 2)
        txtContador.text =
            "Tarjeta ${actual + 1} de ${tarjetas.size} · " + if (respuesta) "Respuesta" else "Pregunta"
        txtTexto.text = partes[if (respuesta) 1 else 0].trim()
    }

    private fun transicion(girar: Boolean) {
        txtTexto.animate().cancel()
        txtTexto.alpha = 1f
        txtTexto.rotationX = 0f
        if (girar) {
            txtTexto.animate().rotationX(90f).setDuration(110).withEndAction {
                mostrar()
                txtTexto.rotationX = -90f
                txtTexto.animate().rotationX(0f).setDuration(110).start()
            }.start()
        } else {
            txtTexto.animate().alpha(0f).setDuration(90).withEndAction {
                mostrar()
                txtTexto.animate().alpha(1f).setDuration(90).start()
            }.start()
        }
    }

    // ---------- Gestos ----------

    private fun aplicar(gesto: DetectorGestos.Gesto) {
        if (pausado) return
        val cambio = when (gesto) {
            DetectorGestos.Gesto.SIGUIENTE -> mover(1)
            DetectorGestos.Gesto.ANTERIOR -> mover(-1)
            DetectorGestos.Gesto.VOLTEAR -> voltear()
        }
        if (cambio) vibrar()
    }

    private fun alternarPausa() {
        pausado = !pausado
        vibrar()
        txtEstado.text = textoEstado()
    }

    private fun vibrar() {
        val tipo = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.VIRTUAL_KEY
        window.decorView.performHapticFeedback(tipo)
    }

    private fun avisar(mensaje: String) {
        txtEstado.text = mensaje
        txtEstado.postDelayed({ txtEstado.text = textoEstado() }, 1200)
    }

    private fun textoEstado(): String = when {
        pausado -> "⏸ En pausa. Mantén la mano sobre el sensor 1,5 s para reanudar"
        acelerometro == null && proximidad == null -> "Sin sensores: usa los botones"
        else -> buildString {
            if (acelerometro != null) append("Inclina para cambiar, sacude para voltear")
            if (proximidad != null) {
                if (isNotEmpty()) append("\n")
                append("Pasa la mano: siguiente · Mano 1,5 s: pausa")
            }
        }
    }

    // ---------- Ciclo de vida y sensores ----------

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences(AjustesActivity.PREFS, MODE_PRIVATE)
        detector.umbralSacudida =
            prefs.getInt(AjustesActivity.SACUDIDA, AjustesActivity.DEF_SACUDIDA).toFloat()
        detector.umbralInclinacion =
            prefs.getInt(AjustesActivity.INCLINACION, AjustesActivity.DEF_INCLINACION).toFloat()
        detector.reiniciar()
        cerca = false

        acelerometro?.let { sensores.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        proximidad?.let { sensores.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    override fun onPause() {
        super.onPause()
        if (::sensores.isInitialized) sensores.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val (x, y, z) = event.values
                val ahora = SystemClock.elapsedRealtime()
                if (ahora - ultimoRefrescoEjes > 100) {          // ~10 actualizaciones/s
                    txtEjes.text = "X: %.1f   Y: %.1f   Z: %.1f".format(x, y, z)
                    ultimoRefrescoEjes = ahora
                }
                if (!pausado) detector.procesar(x, y, z, ahora)
            }
            Sensor.TYPE_PROXIMITY -> procesarProximidad(event)
        }
    }

    private fun procesarProximidad(event: SensorEvent) {
        val ahora = SystemClock.elapsedRealtime()
        val tapado = event.values[0] < event.sensor.maximumRange
        if (tapado && !cerca) {
            tapadoDesde = ahora
        } else if (!tapado && cerca) {
            val duracion = ahora - tapadoDesde
            when {
                duracion > 1500 -> alternarPausa()
                duracion < 800 -> aplicar(DetectorGestos.Gesto.SIGUIENTE)
            }
        }
        cerca = tapado
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}