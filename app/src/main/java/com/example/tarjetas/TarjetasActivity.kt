package com.example.tarjetas

import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

/**
 * Tarjetas de preguntas de cultura general.
 *  - Inclinar a la derecha: siguiente tarjeta. Inclinar a la izquierda: tarjeta anterior.
 *  - Sacudir: ver la respuesta (o volver a la pregunta).
 *  - Pasar la mano sobre el sensor de proximidad: siguiente. Mano 1,5 s: pausa.
 * También funciona con los botones y tocando la tarjeta.
 */
class TarjetasActivity : AppCompatActivity(), SensorEventListener {

    companion object {
        const val PREFS = "tarjetas"
        const val PREGUNTAS_POR_RONDA = 10
    }

    private val prefs: SharedPreferences by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }

    private lateinit var sensores: SensorManager
    private var acelerometro: Sensor? = null
    private var proximidad: Sensor? = null
    private val detector = DetectorGestos { aplicar(it) }

    private lateinit var txtCategoria: TextView
    private lateinit var txtProgreso: TextView
    private lateinit var tarjeta: MaterialCardView
    private lateinit var txtEtiqueta: TextView
    private lateinit var txtTexto: TextView
    private lateinit var txtDato: TextView
    private lateinit var txtEjes: TextView
    private lateinit var txtEstado: TextView
    private lateinit var btnVoltear: MaterialButton

    private var ronda: List<Pregunta> = emptyList()
    private var actual = 0
    private var respuesta = false
    private var pausado = false
    private val vistas = HashSet<String>()

    private var ultimoRefrescoEjes = 0L
    private var cerca = false
    private var tapadoDesde = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tarjetas)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        txtCategoria = findViewById(R.id.categoria)
        txtProgreso = findViewById(R.id.progreso)
        tarjeta = findViewById(R.id.tarjeta)
        txtEtiqueta = findViewById(R.id.etiqueta)
        txtTexto = findViewById(R.id.texto)
        txtDato = findViewById(R.id.dato)
        txtEjes = findViewById(R.id.ejes)
        txtEstado = findViewById(R.id.estado)
        btnVoltear = findViewById(R.id.voltear)

        sensores = getSystemService(SENSOR_SERVICE) as SensorManager
        acelerometro = sensores.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        proximidad = sensores.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        txtEstado.text = textoEstado()

        findViewById<MaterialButton>(R.id.anterior).setOnClickListener { mover(-1) }
        findViewById<MaterialButton>(R.id.siguiente).setOnClickListener { mover(1) }
        btnVoltear.setOnClickListener { voltear() }
        tarjeta.setOnClickListener { voltear() }
        findViewById<MaterialButton>(R.id.nuevaRonda).setOnClickListener { nuevaRonda() }

        vistas.addAll(prefs.getStringSet("vistas", emptySet()) ?: emptySet())

        val guardada = savedInstanceState?.getStringArray("ronda")
        if (guardada != null) {
            // La Activity se recreó (por ejemplo, al cambiar de tema): se retoma la misma ronda.
            val porClave = BancoPreguntas.todas.associateBy { it.clave }
            ronda = guardada.mapNotNull { porClave[it] }
            actual = savedInstanceState.getInt("actual").coerceIn(0, (ronda.size - 1).coerceAtLeast(0))
            respuesta = savedInstanceState.getBoolean("respuesta")
        }
        if (ronda.isEmpty()) nuevaRonda(animar = false) else mostrar()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArray("ronda", ronda.map { it.clave }.toTypedArray())
        outState.putInt("actual", actual)
        outState.putBoolean("respuesta", respuesta)
    }

    // ---------- Tarjetas ----------

    private fun nuevaRonda(animar: Boolean = true) {
        val (preguntas, reinicio) = BancoPreguntas.armarRonda(vistas, PREGUNTAS_POR_RONDA)
        if (reinicio) vistas.clear()
        ronda = preguntas
        actual = 0
        respuesta = false
        if (animar) transicion(girar = false) else mostrar()
    }

    /** Devuelve true si realmente cambió de tarjeta. */
    private fun mover(cambio: Int): Boolean {
        val nuevo = (actual + cambio).coerceIn(0, ronda.lastIndex)
        if (nuevo == actual) {
            avisar(if (cambio > 0) "Última tarjeta. Toca «Nueva ronda» para seguir" else "Primera tarjeta")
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
        val p = ronda[actual]
        vistas.add(p.clave)
        prefs.edit().putStringSet("vistas", HashSet(vistas)).apply()

        txtCategoria.text = p.categoria
        txtProgreso.text = "Tarjeta ${actual + 1} de ${ronda.size}"
        if (respuesta) {
            txtEtiqueta.text = "RESPUESTA"
            txtTexto.text = p.opciones[p.correcta]
            txtDato.text = p.dato
            txtDato.visibility = View.VISIBLE
            tarjeta.setCardBackgroundColor(ContextCompat.getColor(this, R.color.acento_suave))
            btnVoltear.text = "Ver pregunta"
        } else {
            txtEtiqueta.text = if (p.opciones.size == 2) "VERDADERO O FALSO" else "PREGUNTA"
            txtTexto.text = p.texto
            txtDato.visibility = View.GONE
            tarjeta.setCardBackgroundColor(ContextCompat.getColor(this, R.color.superficie))
            btnVoltear.text = "Ver respuesta"
        }
    }

    private fun transicion(girar: Boolean) {
        tarjeta.animate().cancel()
        tarjeta.alpha = 1f
        tarjeta.rotationX = 0f
        if (girar) {
            tarjeta.animate().rotationX(90f).setDuration(110).withEndAction {
                mostrar()
                tarjeta.rotationX = -90f
                tarjeta.animate().rotationX(0f).setDuration(110).start()
            }.start()
        } else {
            tarjeta.animate().alpha(0f).setDuration(90).withEndAction {
                mostrar()
                tarjeta.animate().alpha(1f).setDuration(90).start()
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
        if (pausado) BgmManager.pausar() else BgmManager.reanudar()
    }

    private fun vibrar() {
        val tipo = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.VIRTUAL_KEY
        window.decorView.performHapticFeedback(tipo)
    }

    private fun avisar(mensaje: String) {
        txtEstado.text = mensaje
        txtEstado.postDelayed({ txtEstado.text = textoEstado() }, 1600)
    }

    private fun textoEstado(): String = when {
        pausado -> "En pausa. Mantén la mano sobre el sensor 1,5 s para reanudar"
        acelerometro == null && proximidad == null -> "Sin sensores: usa los botones"
        else -> buildString {
            if (acelerometro != null) append("Inclina para cambiar de tarjeta, sacude para ver la respuesta")
            if (proximidad != null) {
                if (isNotEmpty()) append("\n")
                append("Pasa la mano: siguiente · Mano 1,5 s: pausa")
            }
        }
    }

    // ---------- Ciclo de vida y sensores ----------

    override fun onResume() {
        super.onResume()
        val ajustes = getSharedPreferences(AjustesActivity.PREFS, MODE_PRIVATE)
        detector.umbralSacudida =
            ajustes.getInt(AjustesActivity.SACUDIDA, AjustesActivity.DEF_SACUDIDA).toFloat()
        detector.umbralInclinacion =
            ajustes.getInt(AjustesActivity.INCLINACION, AjustesActivity.DEF_INCLINACION).toFloat()
        detector.reiniciar()
        cerca = false

        acelerometro?.let { sensores.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        proximidad?.let { sensores.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        if (pausado) BgmManager.pausar() else BgmManager.reproducir(this, R.raw.bgm_trivia)
    }

    override fun onPause() {
        super.onPause()
        sensores.unregisterListener(this)
        if (isFinishing) BgmManager.detener() else BgmManager.pausar()
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val (x, y, z) = event.values
                val ahora = SystemClock.elapsedRealtime()
                if (ahora - ultimoRefrescoEjes > 100) {          // ~10 actualizaciones por segundo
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
