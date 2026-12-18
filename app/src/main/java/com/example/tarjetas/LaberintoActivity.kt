package com.example.tarjetas

import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class LaberintoActivity : AppCompatActivity(), SensorEventListener, LaberintoView.Escucha {

    private lateinit var vista: LaberintoView
    private lateinit var sensores: SensorManager
    private var acelerometro: Sensor? = null
    private var proximidad: Sensor? = null

    // Acelerómetro suavizado (filtro paso bajo dependiente del tiempo)
    private var gx = 0f
    private var gy = 0f
    private var gz = 9.81f
    private var primeraLectura = true
    private var ultimoTimestamp = 0L

    private var cerca = false
    private var tapadoDesde = 0L
    private var nivelActual: Nivel = Niveles.lista[0]

    private val prefs: SharedPreferences by lazy { getSharedPreferences("laberinto", MODE_PRIVATE) }

    @Suppress("DEPRECATION")
    private val vibrador: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= 31) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sensores = getSystemService(SENSOR_SERVICE) as SensorManager
        acelerometro = sensores.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        proximidad = sensores.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        if (acelerometro == null) {
            Toast.makeText(this, "Este dispositivo no tiene acelerómetro", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        vista = LaberintoView(this)
        setContentView(vista)
        ViewCompat.setOnApplyWindowInsetsListener(vista) { _, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            vista.insetSuperior = barras.top
            vista.insetInferior = barras.bottom
            insets
        }
        vista.escucha = this
    }

    override fun onResume() {
        super.onResume()
        if (!::vista.isInitialized) return
        val ajustes = getSharedPreferences(AjustesActivity.PREFS, MODE_PRIVATE)
        val porc = ajustes.getInt(
            AjustesActivity.SENSIBILIDAD_LABERINTO,
            AjustesActivity.DEF_SENSIBILIDAD_LABERINTO
        )
        vista.sensibilidadLaberinto = porc / 100f

        primeraLectura = true
        ultimoTimestamp = 0L
        cerca = false
        acelerometro?.let { sensores.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        proximidad?.let { sensores.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        vista.reanudar()
        BgmManager.reproducir(this, nivelActual.musicaRes)
    }

    override fun onPause() {
        super.onPause()
        if (::sensores.isInitialized) sensores.unregisterListener(this)
        if (::vista.isInitialized) vista.detener()
        if (isFinishing) BgmManager.detener() else BgmManager.pausar()
    }

    // ---------- Sensores ----------

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                if (primeraLectura) {
                    gx = x; gy = y; gz = z
                    primeraLectura = false
                } else {
                    val dt = ((event.timestamp - ultimoTimestamp) / 1e9f).coerceIn(0.001f, 0.1f)
                    val tau = 0.045f
                    val alfa = dt / (tau + dt)
                    gx += alfa * (x - gx)
                    gy += alfa * (y - gy)
                    gz += alfa * (z - gz)
                }
                ultimoTimestamp = event.timestamp
                vista.gravedadX = gx
                vista.gravedadY = gy
                vista.gravedadZ = gz
            }
            Sensor.TYPE_PROXIMITY -> {
                val ahora = SystemClock.elapsedRealtime()
                val tapado = event.values[0] < event.sensor.maximumRange
                if (tapado && !cerca) {
                    tapadoDesde = ahora
                } else if (!tapado && cerca && ahora - tapadoDesde > 1500) {
                    vista.alternarPausa()
                }
                cerca = tapado
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // ---------- Eventos del juego ----------

    private fun vibrar(ms: Long, amplitud: Int) {
        if (vibrador.hasVibrator()) vibrador.vibrate(VibrationEffect.createOneShot(ms, amplitud))
    }

    override fun alChocar(fuerte: Boolean) {
        if (fuerte) vibrar(28L, 200) else vibrar(12L, 90)
    }

    override fun alCaer() {
        vibrar(260L, 255)
    }

    override fun alGanar(nivel: Int, milisegundos: Long): Long {
        if (vibrador.hasVibrator()) {
            vibrador.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 60, 60, 60, 160), -1))
        }
        val clave = "mejor_$nivel"
        val actual = prefs.getLong(clave, 0L)
        return if (actual == 0L || milisegundos < actual) {
            prefs.edit().putLong(clave, milisegundos).apply()
            milisegundos
        } else {
            actual
        }
    }

    override fun mejorTiempo(nivel: Int): Long = prefs.getLong("mejor_$nivel", 0L)

    override fun alCambiarNivel(nivel: Nivel) {
        nivelActual = nivel
        BgmManager.reproducir(this, nivel.musicaRes)
    }

    override fun alCambiarPausa(pausado: Boolean) {
        if (pausado) BgmManager.pausar() else BgmManager.reanudar()
    }
}