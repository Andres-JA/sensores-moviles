package com.example.tarjetas

import androidx.annotation.RawRes

/** Paleta de colores de un nivel. */
class Tema(
    val fondoArriba: Int,
    val fondoAbajo: Int,
    val sueloA: Int,
    val sueloB: Int,
    val paredArriba: Int,
    val paredAbajo: Int,
    val bolaLuz: Int,
    val bolaOscura: Int,
    val acento: Int
)

/**
 * mapa: '#' pared, '.' camino, 'S' salida, 'G' meta, 'H' hueco.
 * Todas las filas deben tener el mismo largo.
 * tiempoPar: segundos para obtener las 3 estrellas.
 */
class Nivel(
    val nombre: String,
    val mapa: List<String>,
    val tiempoPar: Int,
    val tema: Tema,
    @param:RawRes val musicaRes: Int
)

object Niveles {

    private fun c(valor: Long) = valor.toInt()

    private val aurora = Tema(
        fondoArriba = c(0xFF1B0F4BL), fondoAbajo = c(0xFF3A7BD5L),
        sueloA = c(0xFFF3EEFFL), sueloB = c(0xFFE6DEFBL),
        paredArriba = c(0xFF8E54E9L), paredAbajo = c(0xFF2F80EDL),
        bolaLuz = c(0xFFFFB347L), bolaOscura = c(0xFFE8590CL),
        acento = c(0xFFFFD166L)
    )

    private val atardecer = Tema(
        fondoArriba = c(0xFF3D1E6DL), fondoAbajo = c(0xFFFF6B6BL),
        sueloA = c(0xFFFFF4E6L), sueloB = c(0xFFFFE8CCL),
        paredArriba = c(0xFFFF9966L), paredAbajo = c(0xFFE63B7AL),
        bolaLuz = c(0xFF5EEAD4L), bolaOscura = c(0xFF0F766EL),
        acento = c(0xFFFFE066L)
    )

    private val neon = Tema(
        fondoArriba = c(0xFF0B1026L), fondoAbajo = c(0xFF0F3460L),
        sueloA = c(0xFF162447L), sueloB = c(0xFF1B2B55L),
        paredArriba = c(0xFF00F5A0L), paredAbajo = c(0xFF00B8F5L),
        bolaLuz = c(0xFFFF8AD8L), bolaOscura = c(0xFFC2189BL),
        acento = c(0xFFFFE66DL)
    )

    val lista = listOf(
        Nivel(
            "Primeros pasos", listOf(
                "#########",
                "#S...H..#",
                "#.......#",
                "#.......#",
                "#####.###",
                "#..H....#",
                "#.......#",
                "#.......#",
                "###.#####",
                "#.....H.#",
                "#.......#",
                "#......G#",
                "#########"
            ), 20, aurora, R.raw.bgm_laberinto_1
        ),
        Nivel(
            "Trampas ocultas", listOf(
                "#########",
                "#S......#",
                "#.#..##.#",
                "#.#..#..#",
                "#.#.##.##",
                "#.H.....#",
                "##.####.#",
                "#..H....#",
                "#.#...#.#",
                "#.#...#.#",
                "#.#H###.#",
                "#.......#",
                "#.###H###",
                "#......G#",
                "#########"
            ), 30, atardecer, R.raw.bgm_laberinto_2
        ),
        Nivel(
            "Zona neón", listOf(
                "#########",
                "#S......#",
                "#.##H##.#",
                "#.......#",
                "###.#H###",
                "#.......#",
                "#.#...#.#",
                "#.#..H#.#",
                "#.......#",
                "##.###H##",
                "#.......#",
                "#.##.##.#",
                "#.......#",
                "#.#...#.#",
                "#.......#",
                "#......G#",
                "#########"
            ), 40, neon, R.raw.bgm_laberinto_3
        )
    )
}
