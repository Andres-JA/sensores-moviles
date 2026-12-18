package com.example.tarjetas

import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlin.math.max

/**
 * Trivia de cultura general y sociedad.
 * Se responde con un toque, o con gestos: inclinar mueve la selección,
 * sacudir (o pasar la mano sobre el sensor de proximidad) confirma.
 */
class TriviaActivity : AppCompatActivity(), SensorEventListener {

    companion object {
        const val PREFS = "trivia"
        const val PREGUNTAS_POR_RONDA = 10
        private const val TIEMPO_MS = 20_000L
    }

    private enum class Fase { PREGUNTA, RESPUESTA, FIN }
    private enum class Estilo { NORMAL, SELECCIONADA, ACIERTO, ERROR }

    private val prefs: SharedPreferences by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }

    // Sensores
    private lateinit var sensores: SensorManager
    private var acelerometro: Sensor? = null
    private var proximidad: Sensor? = null
    private val detector = DetectorGestos { alGesto(it) }
    private var cerca = false

    // Vistas
    private lateinit var txtCategoria: TextView
    private lateinit var txtProgreso: TextView
    private lateinit var txtTiempo: TextView
    private lateinit var barraTiempo: LinearProgressIndicator
    private lateinit var panelPregunta: View
    private lateinit var panelFin: View
    private lateinit var txtPregunta: TextView
    private lateinit var opciones: List<MaterialCardView>
    private lateinit var tarjetaDato: View
    private lateinit var txtVeredicto: TextView
    private lateinit var txtDato: TextView
    private lateinit var barraInferior: View
    private lateinit var txtPista: TextView
    private lateinit var btnAccion: MaterialButton
    private lateinit var txtPuntaje: TextView
    private lateinit var txtMensajeFin: TextView
    private lateinit var txtEstadisticas: TextView

    // Estado de la ronda
    private var ronda: List<Pregunta> = emptyList()
    private var indice = 0
    private var fase = Fase.PREGUNTA
    private var seleccion = -1
    private var aciertos = 0
    private var racha = 0
    private var mejorRacha = 0
    private val vistas = HashSet<String>()

    // Temporizador
    private var temporizador: CountDownTimer? = null
    private var restanteMs = TIEMPO_MS
    private var barraEnAlerta = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_trivia)

        txtCategoria = findViewById(R.id.categoria)
        txtProgreso = findViewById(R.id.progreso)
        txtTiempo = findViewById(R.id.tiempo)
        barraTiempo = findViewById(R.id.barraTiempo)
        panelPregunta = findViewById(R.id.panelPregunta)
        panelFin = findViewById(R.id.panelFin)
        txtPregunta = findViewById(R.id.pregunta)
        tarjetaDato = findViewById(R.id.tarjetaDato)
        txtVeredicto = findViewById(R.id.veredicto)
        txtDato = findViewById(R.id.dato)
        barraInferior = findViewById(R.id.barraInferior)
        txtPista = findViewById(R.id.pista)
        btnAccion = findViewById(R.id.btnAccion)
        txtPuntaje = findViewById(R.id.puntaje)
        txtMensajeFin = findViewById(R.id.mensajeFin)
        txtEstadisticas = findViewById(R.id.estadisticas)

        opciones = listOf(R.id.opcion0, R.id.opcion1, R.id.opcion2, R.id.opcion3)
            .map { findViewById<MaterialCardView>(it) }
        opciones.forEachIndexed { i, tarjeta -> tarjeta.setOnClickListener { responder(i) } }

        barraTiempo.max = 200
        btnAccion.setOnClickListener { confirmar() }
        findViewById<MaterialButton>(R.id.btnOtra).setOnClickListener { nuevaRonda() }
        findViewById<MaterialButton>(R.id.btnInicio).setOnClickListener { finish() }

        sensores = getSystemService(SENSOR_SERVICE) as SensorManager
        acelerometro = sensores.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        proximidad = sensores.getDefaultSensor(Sensor.TYPE_PROXIMITY)

        nuevaRonda()
    }

    // ---------- Flujo de la ronda ----------

    private fun nuevaRonda() {
        vistas.clear()
        vistas.addAll(prefs.getStringSet("vistas", emptySet()) ?: emptySet())
        val (preguntas, reinicio) = BancoPreguntas.armarRonda(vistas, PREGUNTAS_POR_RONDA)
        if (reinicio) vistas.clear()
        ronda = preguntas
        indice = 0
        aciertos = 0
        racha = 0
        mejorRacha = 0

        panelFin.visibility = View.GONE
        panelPregunta.visibility = View.VISIBLE
        barraInferior.visibility = View.VISIBLE
        barraTiempo.visibility = View.VISIBLE
        mostrarPregunta()
    }

    private fun mostrarPregunta() {
        val p = ronda[indice]
        fase = Fase.PREGUNTA
        seleccion = -1

        txtCategoria.text = p.categoria
        txtProgreso.text = "${indice + 1} de ${ronda.size}"
        txtPregunta.text = p.texto

        for (i in opciones.indices) {
            val tarjeta = opciones[i]
            if (i < p.opciones.size) {
                tarjeta.visibility = View.VISIBLE
                tarjeta.isEnabled = true
                tarjeta.findViewById<TextView>(R.id.letra).text = ('A' + i).toString()
                tarjeta.findViewById<TextView>(R.id.texto).text = p.opciones[i]
                aplicarEstilo(i, Estilo.NORMAL)
            } else {
                tarjeta.visibility = View.GONE
            }
        }
        tarjetaDato.visibility = View.GONE
        btnAccion.text = "Confirmar"
        btnAccion.isEnabled = false
        txtPista.text = textoPista()

        restanteMs = TIEMPO_MS
        actualizarTiempo()
        iniciarTemporizador()

        panelPregunta.alpha = 0f
        panelPregunta.animate().alpha(1f).setDuration(180).start()
    }

    private fun responder(elegida: Int) {
        if (fase != Fase.PREGUNTA) return
        temporizador?.cancel()
        fase = Fase.RESPUESTA

        val p = ronda[indice]
        val acierto = elegida == p.correcta
        vistas.add(p.clave)
        prefs.edit().putStringSet("vistas", HashSet(vistas)).apply()

        if (acierto) {
            aciertos++
            racha++
            mejorRacha = max(mejorRacha, racha)
        } else {
            racha = 0
        }

        for (i in p.opciones.indices) {
            aplicarEstilo(
                i, when {
                    i == p.correcta -> Estilo.ACIERTO
                    i == elegida -> Estilo.ERROR
                    else -> Estilo.NORMAL
                }
            )
            opciones[i].isEnabled = false
        }

        txtVeredicto.text = when {
            acierto && racha >= 3 -> "Correcto · racha de $racha"
            acierto -> "Correcto"
            elegida == -1 -> "Se acabó el tiempo. Era: ${p.opciones[p.correcta]}"
            else -> "Casi. Era: ${p.opciones[p.correcta]}"
        }
        txtVeredicto.setTextColor(color(if (acierto) R.color.acierto else R.color.error))
        txtDato.text = p.dato
        tarjetaDato.visibility = View.VISIBLE

        btnAccion.isEnabled = true
        btnAccion.text = if (indice == ronda.size - 1) "Ver resultado" else "Siguiente"
        txtPista.text = textoPista()
        vibrar(acierto)
    }

    private fun siguiente() {
        indice++
        if (indice >= ronda.size) mostrarFin() else mostrarPregunta()
    }

    private fun mostrarFin() {
        fase = Fase.FIN
        temporizador?.cancel()

        val total = ronda.size
        val mejorAnterior = prefs.getInt("mejor", -1)
        prefs.edit()
            .putInt("mejor", max(mejorAnterior, aciertos))
            .putInt("partidas", prefs.getInt("partidas", 0) + 1)
            .putInt("mejor_racha", max(prefs.getInt("mejor_racha", 0), mejorRacha))
            .apply()

        txtCategoria.text = "Resultado"
        txtProgreso.text = ""
        txtTiempo.text = ""
        barraTiempo.visibility = View.INVISIBLE
        panelPregunta.visibility = View.GONE
        barraInferior.visibility = View.GONE
        panelFin.visibility = View.VISIBLE

        txtPuntaje.text = "$aciertos de $total"
        txtMensajeFin.text = when (aciertos * 10 / total) {
            10 -> "Ronda perfecta. No fallaste ni una."
            8, 9 -> "Muy buena ronda."
            5, 6, 7 -> "Nada mal, vas bien."
            3, 4 -> "Se puede mejorar. Otra ronda y verás."
            else -> "Esta no fue tu ronda. Hay revancha."
        }
        val textoRecord = when {
            mejorAnterior < 0 -> "Primera ronda registrada"
            aciertos > mejorAnterior -> "Nuevo récord personal"
            else -> "Tu récord: $mejorAnterior de $total"
        }
        txtEstadisticas.text = "Mejor racha: $mejorRacha\n$textoRecord"
    }

    private fun confirmar() {
        when (fase) {
            Fase.PREGUNTA -> if (seleccion >= 0) responder(seleccion) else resaltarPista()
            Fase.RESPUESTA -> siguiente()
            Fase.FIN -> Unit
        }
    }

    // ---------- Selección y estilos ----------

    private fun moverSeleccion(delta: Int) {
        if (fase != Fase.PREGUNTA) return
        val n = ronda[indice].opciones.size
        val nueva = if (seleccion == -1) {
            if (delta > 0) 0 else n - 1
        } else {
            (seleccion + delta).coerceIn(0, n - 1)
        }
        if (nueva == seleccion) return
        if (seleccion >= 0) aplicarEstilo(seleccion, Estilo.NORMAL)
        seleccion = nueva
        aplicarEstilo(seleccion, Estilo.SELECCIONADA)
        btnAccion.isEnabled = true
        window.decorView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun aplicarEstilo(i: Int, estilo: Estilo) {
        val tarjeta = opciones[i]
        val fondo: Int
        val borde: Int
        val grosor: Int
        when (estilo) {
            Estilo.NORMAL -> { fondo = color(R.color.superficie); borde = color(R.color.linea); grosor = 1 }
            Estilo.SELECCIONADA -> { fondo = color(R.color.superficie); borde = color(R.color.acento); grosor = 2 }
            Estilo.ACIERTO -> { fondo = color(R.color.acierto_fondo); borde = color(R.color.acierto); grosor = 2 }
            Estilo.ERROR -> { fondo = color(R.color.error_fondo); borde = color(R.color.error); grosor = 2 }
        }
        tarjeta.setCardBackgroundColor(fondo)
        tarjeta.strokeColor = borde
        tarjeta.strokeWidth = (grosor * resources.displayMetrics.density).toInt()
    }

    private fun color(id: Int) = ContextCompat.getColor(this, id)

    private fun textoPista(): String {
        val conGestos = acelerometro != null
        val conMano = proximidad != null
        return when {
            fase == Fase.RESPUESTA ->
                if (conGestos) "Sacude el teléfono " + (if (conMano) "o pasa la mano " else "") + "para continuar"
                else "Toca el botón para continuar"
            conGestos ->
                "Toca una opción, o inclina a los lados para moverte y sacude para confirmar"
            else -> "Toca la opción que creas correcta"
        }
    }

    private fun resaltarPista() {
        txtPista.animate().alpha(0.2f).setDuration(120).withEndAction {
            txtPista.animate().alpha(1f).setDuration(120).start()
        }.start()
    }

    private fun vibrar(acierto: Boolean) {
        val tipo = if (Build.VERSION.SDK_INT >= 30) {
            if (acierto) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        window.decorView.performHapticFeedback(tipo)
    }

    // ---------- Temporizador ----------

    private fun iniciarTemporizador() {
        temporizador?.cancel()
        temporizador = object : CountDownTimer(restanteMs, 100) {
            override fun onTick(ms: Long) {
                restanteMs = ms
                actualizarTiempo()
            }

            override fun onFinish() {
                restanteMs = 0
                actualizarTiempo()
                responder(-1)
            }
        }.start()
    }

    private fun actualizarTiempo() {
        barraTiempo.progress = (restanteMs * 200 / TIEMPO_MS).toInt()
        txtTiempo.text = "${(restanteMs + 999) / 1000} s"
        val alerta = restanteMs <= 5000
        if (alerta != barraEnAlerta) {
            barraEnAlerta = alerta
            barraTiempo.setIndicatorColor(color(if (alerta) R.color.error else R.color.acento))
        }
    }

    // ---------- Sensores ----------

    private fun alGesto(gesto: DetectorGestos.Gesto) {
        when (gesto) {
            DetectorGestos.Gesto.SIGUIENTE -> moverSeleccion(1)
            DetectorGestos.Gesto.ANTERIOR -> moverSeleccion(-1)
            DetectorGestos.Gesto.VOLTEAR -> confirmar()
        }
    }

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
        if (fase == Fase.PREGUNTA && ronda.isNotEmpty()) iniciarTemporizador()
        BgmManager.reproducir(this, R.raw.bgm_trivia)
    }

    override fun onPause() {
        super.onPause()
        sensores.unregisterListener(this)
        temporizador?.cancel()
        if (isFinishing) BgmManager.detener() else BgmManager.pausar()
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER ->
                detector.procesar(
                    event.values[0], event.values[1], event.values[2], SystemClock.elapsedRealtime()
                )
            Sensor.TYPE_PROXIMITY -> {
                val tapado = event.values[0] < event.sensor.maximumRange
                if (!tapado && cerca) confirmar()
                cerca = tapado
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
