package com.example.tarjetas

import android.content.Context
import android.media.MediaPlayer
import androidx.annotation.RawRes

/**
 * Controlador centralizado de música de fondo (BGM).
 * Garantiza que solo exista un MediaPlayer activo a la vez para evitar superposiciones.
 */
object BgmManager {

    private var player: MediaPlayer? = null
    private var resIdActual: Int = 0
    private var volumenActual: Float = 0.55f

    /**
     * Inicia la pista indicada en bucle. Si ya es la pista activa, la reanuda sin reiniciarla.
     * Si había otra pista sonando, la detiene y libera primero para evitar superposiciones.
     */
    fun reproducir(context: Context, @RawRes resId: Int, volumen: Float = 0.55f) {
        if (resId == 0) {
            detener()
            return
        }
        volumenActual = volumen.coerceIn(0f, 1f)

        val actual = player
        if (resIdActual == resId && actual != null) {
            actual.setVolume(volumenActual, volumenActual)
            if (!actual.isPlaying) {
                runCatching { actual.start() }
            }
            return
        }

        detener()

        val nuevo = MediaPlayer.create(context.applicationContext, resId) ?: return
        nuevo.isLooping = true
        nuevo.setVolume(volumenActual, volumenActual)
        nuevo.start()
        player = nuevo
        resIdActual = resId
    }

    /** Pausa la reproducción actual sin liberar la pista (útil al ir a segundo plano o pausar). */
    fun pausar() {
        val actual = player ?: return
        if (actual.isPlaying) {
            runCatching { actual.pause() }
        }
    }

    /** Reanuda la pista pausada si sigue cargada. */
    fun reanudar() {
        val actual = player ?: return
        if (!actual.isPlaying) {
            runCatching { actual.start() }
        }
    }

    /** Detiene y libera por completo el reproductor actual. */
    fun detener() {
        val actual = player
        player = null
        resIdActual = 0
        if (actual != null) {
            runCatching {
                if (actual.isPlaying) actual.stop()
            }
            runCatching { actual.release() }
        }
    }
}
