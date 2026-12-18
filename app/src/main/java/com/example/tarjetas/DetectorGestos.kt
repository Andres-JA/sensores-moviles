package com.example.tarjetas

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Convierte lecturas crudas del acelerómetro en gestos.
 * - Filtro paso bajo  -> gravedad (sirve para medir la inclinación)
 * - Lectura - gravedad -> aceleración lineal (sirve para detectar sacudidas)
 */
class DetectorGestos(private val alGesto: (Gesto) -> Unit) {

    enum class Gesto { SIGUIENTE, ANTERIOR, VOLTEAR }

    /** Aceleración lineal (m/s²) necesaria para contar una sacudida. */
    var umbralSacudida = 12f

    /** Componente de gravedad en X (m/s²) necesaria para contar una inclinación. */
    var umbralInclinacion = 5f

    private val alfa = 0.78f
    private val gravedad = FloatArray(3)
    private var inicializado = false
    private var listo = false            // el celular volvió a estar derecho
    private var inicioInclinado = 0L
    private var ultimaSacudida = 0L

    fun reiniciar() {
        inicializado = false
        listo = false
        inicioInclinado = 0L
    }

    fun procesar(x: Float, y: Float, z: Float, ahora: Long) {
        if (!inicializado) {                       // evita el "arranque en cero" del filtro
            gravedad[0] = x; gravedad[1] = y; gravedad[2] = z
            inicializado = true
            return
        }
        gravedad[0] = alfa * gravedad[0] + (1 - alfa) * x
        gravedad[1] = alfa * gravedad[1] + (1 - alfa) * y
        gravedad[2] = alfa * gravedad[2] + (1 - alfa) * z

        val lx = x - gravedad[0]
        val ly = y - gravedad[1]
        val lz = z - gravedad[2]
        val movimiento = sqrt(lx * lx + ly * ly + lz * lz)

        // Sacudida
        if (movimiento > umbralSacudida) {
            if (ahora - ultimaSacudida > 1000) alGesto(Gesto.VOLTEAR)
            ultimaSacudida = ahora
            listo = false
            inicioInclinado = 0L
            return
        }
        if (ahora - ultimaSacudida < 600) return

        // Inclinación (x < 0 = derecha, x > 0 = izquierda)
        val inclinacion = gravedad[0]
        when {
            abs(inclinacion) < umbralInclinacion / 2 -> {
                listo = true
                inicioInclinado = 0L
            }
            listo && abs(inclinacion) > umbralInclinacion && movimiento < 3.5f -> {
                if (inicioInclinado == 0L) {
                    inicioInclinado = ahora
                } else if (ahora - inicioInclinado > 140) {
                    alGesto(if (inclinacion < 0) Gesto.SIGUIENTE else Gesto.ANTERIOR)
                    listo = false
                    inicioInclinado = 0L
                }
            }
            else -> inicioInclinado = 0L
        }
    }
}