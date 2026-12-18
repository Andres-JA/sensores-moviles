package com.example.tarjetas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private fun conAlfa(color: Int, alfa: Int): Int =
    (color and 0x00FFFFFF) or (alfa.coerceIn(0, 255) shl 24)

private fun mezclar(a: Int, b: Int, t: Float): Int {
    fun canal(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
    return Color.argb(
        canal(Color.alpha(a), Color.alpha(b)),
        canal(Color.red(a), Color.red(b)),
        canal(Color.green(a), Color.green(b)),
        canal(Color.blue(a), Color.blue(b))
    )
}

/**
 * Juego del laberinto: la bolita rueda según la inclinación del teléfono.
 * Todo se dibuja con Canvas (degradados, sombras, partículas): no usa imágenes.
 */
class LaberintoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Escucha {
        fun alChocar(fuerte: Boolean)
        fun alCaer()
        /** Guarda el tiempo si es récord y devuelve el mejor tiempo (ms) de ese nivel. */
        fun alGanar(nivel: Int, milisegundos: Long): Long
        /** Mejor tiempo guardado (ms) o 0 si no hay. */
        fun mejorTiempo(nivel: Int): Long
        /** Se invoca al cargar o cambiar de nivel para actualizar la música de fondo. */
        fun alCambiarNivel(nivel: Nivel)
        /** Se invoca cuando el juego entra o sale de pausa. */
        fun alCambiarPausa(pausado: Boolean)
    }

    private enum class Estado { LISTO, JUGANDO, CAYENDO, CAIDO, GANADO, PAUSA }

    private class Particula(
        var x: Float, var y: Float, var vx: Float, var vy: Float,
        var vida: Float, val vidaMax: Float, val color: Int, val tam: Float,
        val cuadrada: Boolean, val gravedad: Float, var angulo: Float, val giro: Float
    )

    private class Burbuja(
        val x: Float, val y: Float, val r: Float,
        val vel: Float, val fase: Float, val prof: Float
    )

    // ---------- API pública ----------

    var escucha: Escucha? = null
        set(valor) {
            field = valor
            mejorMs = valor?.mejorTiempo(indiceNivel) ?: 0L
            valor?.alCambiarNivel(nivel)
        }

    /** Lecturas del acelerómetro ya suavizadas (m/s²), ejes X, Y y Z del teléfono. */
    var gravedadX = 0f
    var gravedadY = 0f
    var gravedadZ = 9.81f

    /** Multiplicador de sensibilidad configurado en Ajustes (1.0f por defecto). */
    var sensibilidadLaberinto = 1.0f

    var insetSuperior = 0
        set(valor) { field = valor; reconstruir() }
    var insetInferior = 0
        set(valor) { field = valor; reconstruir() }

    fun reanudar() {
        corriendo = true
        ultimoNanos = 0L
        postInvalidateOnAnimation()
    }

    fun detener() {
        corriendo = false
        if (estado == Estado.JUGANDO) {
            estadoAntes = Estado.JUGANDO
            estado = Estado.PAUSA
            escucha?.alCambiarPausa(true)
        }
    }

    fun alternarPausa() {
        if (estado == Estado.JUGANDO) {
            estadoAntes = Estado.JUGANDO
            estado = Estado.PAUSA
            escucha?.alCambiarPausa(true)
        } else if (estado == Estado.PAUSA) {
            estado = estadoAntes
            escucha?.alCambiarPausa(false)
        }
    }

    // ---------- Constantes de juego ----------

    private companion object {
        const val RADIO_BOLA = 0.30f        // en celdas
        const val RADIO_HUECO = 0.38f
        const val RADIO_CAIDA = 0.28f
        const val RADIO_ATRACCION = 0.62f
        const val FUERZA_ATRACCION = 9f
        const val SENSIBILIDAD = 1.55f      // celdas/s² por cada m/s² de inclinación
        const val FRICCION = 1.85f
        const val VEL_MAX = 6.5f
        const val REBOTE = 0.35f
        const val ZONA_MUERTA = 0.18f       // m/s²
        const val RASTRO = 14
        val NEGRITA: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val NORMAL: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    // ---------- Estado del nivel ----------

    private val dens: Float = context.resources.displayMetrics.density

    private var indiceNivel = 0
    private var nivel: Nivel = Niveles.lista[0]
    private var tema: Tema = nivel.tema
    private var filas = 0
    private var columnas = 0
    private var paredes: Array<BooleanArray> = emptyArray<BooleanArray>()
    private val huecos = ArrayList<PointF>()
    private val salida = PointF()
    private val meta = PointF()

    // geometría (px)
    private var celda = 0f
    private var ox = 0f
    private var oy = 0f
    private var tableroW = 0f
    private var tableroH = 0f

    // bolita (en celdas)
    private var bx = 0f
    private var by = 0f
    private var vx = 0f
    private var vy = 0f
    private var offRoll = 0f
    private var offPitch = 0f
    private var escalaBola = 1f
    private var anguloRodar = 0f

    private var estado = Estado.LISTO
    private var estadoAntes = Estado.JUGANDO
    private var tiempoNivel = 0f
    private var tiempoAnim = 0f
    private var tiempoGanado = 0f
    private var caidaT = 0f
    private var huecoCaida: PointF? = null
    private var ultimoChoque = -1f
    private var estrellas = 0
    private var nuevoRecord = false
    private var mejorMs = 0L

    private var corriendo = false
    private var ultimoNanos = 0L

    // rastro de la bolita
    private val rastroX = FloatArray(RASTRO)
    private val rastroY = FloatArray(RASTRO)
    private var cabeza = 0
    private var nRastro = 0

    private val particulas = ArrayList<Particula>()
    private val burbujas = ArrayList<Burbuja>()

    // ---------- Recursos de dibujo ----------

    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val trazo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sombraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pTexto = Paint(Paint.ANTI_ALIAS_FLAG)

    private val rectTmp = RectF()
    private val rutaTmp = Path()
    private val estrella = Path()

    private var capaEstatica: Bitmap? = null
    private var fondoShader: Shader? = null
    private var bolaShader: Shader? = null
    private var sombraShader: Shader? = null
    private var huecoShader: Shader? = null
    private var metaShader: Shader? = null
    private var paredShader: Shader? = null

    init {
        for (i in 0 until 10) {
            val ang = -PI / 2 + i * PI / 5
            val rad = if (i % 2 == 0) 1f else 0.45f
            val px = (cos(ang) * rad).toFloat()
            val py = (sin(ang) * rad).toFloat()
            if (i == 0) estrella.moveTo(px, py) else estrella.lineTo(px, py)
        }
        estrella.close()

        val azar = Random(7)
        for (i in 0 until 16) {
            burbujas.add(
                Burbuja(
                    x = azar.nextFloat(), y = azar.nextFloat(),
                    r = 0.02f + azar.nextFloat() * 0.06f,
                    vel = 0.3f + azar.nextFloat() * 0.8f,
                    fase = azar.nextFloat() * 6.28f,
                    prof = 0.4f + azar.nextFloat() * 1.4f
                )
            )
        }
        cargarNivel(0)
    }

    // ---------- Carga de niveles ----------

    private fun cargarNivel(i: Int) {
        indiceNivel = i
        nivel = Niveles.lista[i]
        tema = nivel.tema
        val mapa = nivel.mapa
        filas = mapa.size
        columnas = mapa[0].length
        paredes = Array(filas) { BooleanArray(columnas) }
        huecos.clear()
        for (y in 0 until filas) {
            for (x in 0 until columnas) {
                when (mapa[y][x]) {
                    '#' -> paredes[y][x] = true
                    'H' -> huecos.add(PointF(x + 0.5f, y + 0.5f))
                    'S' -> salida.set(x + 0.5f, y + 0.5f)
                    'G' -> meta.set(x + 0.5f, y + 0.5f)
                }
            }
        }
        reiniciarNivel(Estado.LISTO)
        reconstruir()
        escucha?.alCambiarNivel(nivel)
    }

    private fun reiniciarNivel(nuevoEstado: Estado) {
        bx = salida.x
        by = salida.y
        vx = 0f
        vy = 0f
        tiempoNivel = 0f
        caidaT = 0f
        escalaBola = 1f
        anguloRodar = 0f
        huecoCaida = null
        nRastro = 0
        cabeza = 0
        particulas.clear()
        estado = nuevoEstado
        mejorMs = escucha?.mejorTiempo(indiceNivel) ?: 0L
    }

    // ---------- Geometría y capa estática ----------

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        reconstruir()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        reconstruir()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        capaEstatica?.recycle()
        capaEstatica = null
    }

    private fun reconstruir() {
        if (width == 0 || height == 0 || filas == 0) return
        val d = dens
        val margen = 14f * d
        val arriba = insetSuperior + 72f * d
        val abajo = insetInferior + 18f * d
        val dispW = width - 2 * margen
        val dispH = height - arriba - abajo
        celda = min(dispW / columnas, dispH / filas)
        tableroW = celda * columnas
        tableroH = celda * filas
        ox = (width - tableroW) / 2f
        oy = arriba + (dispH - tableroH) / 2f

        val r = celda * RADIO_BOLA
        fondoShader = LinearGradient(
            0f, 0f, 0f, height.toFloat(), tema.fondoArriba, tema.fondoAbajo, Shader.TileMode.CLAMP
        )
        bolaShader = RadialGradient(
            -r * 0.35f, -r * 0.4f, r * 1.6f,
            intArrayOf(Color.WHITE, tema.bolaLuz, tema.bolaOscura),
            floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP
        )
        sombraShader = RadialGradient(
            0f, 0f, r * 1.35f, 0x88000000.toInt(), 0x00000000, Shader.TileMode.CLAMP
        )
        huecoShader = RadialGradient(
            0f, 0f, celda * RADIO_HUECO,
            intArrayOf(0xFF000000.toInt(), 0xFF120A2E.toInt(), 0xFF3B2A78.toInt()),
            floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP
        )
        metaShader = RadialGradient(
            0f, 0f, celda * 0.95f,
            intArrayOf(0xDDFFE066.toInt(), 0x66FFD166, 0x00FFD166),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        paredShader = LinearGradient(
            ox, oy, ox + tableroW, oy + tableroH,
            tema.paredArriba, tema.paredAbajo, Shader.TileMode.CLAMP
        )
        dibujarCapaEstatica()
    }

    private fun dibujarCapaEstatica() {
        capaEstatica?.recycle()
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val tablero = RectF(ox, oy, ox + tableroW, oy + tableroH)
        val radioTablero = celda * 0.4f

        // 1) Sombra del tablero
        sombraPaint.shader = null
        sombraPaint.maskFilter = BlurMaskFilter(celda * 0.3f, BlurMaskFilter.Blur.NORMAL)
        sombraPaint.color = 0x77000000
        c.drawRoundRect(
            tablero.left, tablero.top + celda * 0.18f,
            tablero.right, tablero.bottom + celda * 0.18f,
            radioTablero, radioTablero, sombraPaint
        )

        // 2) Suelo con tablero de ajedrez suave y viñeta
        c.save()
        rutaTmp.reset()
        rutaTmp.addRoundRect(tablero, radioTablero, radioTablero, Path.Direction.CW)
        c.clipPath(rutaTmp)
        relleno.shader = null
        for (y in 0 until filas) {
            for (x in 0 until columnas) {
                relleno.color = if ((x + y) % 2 == 0) tema.sueloA else tema.sueloB
                c.drawRect(
                    ox + x * celda, oy + y * celda,
                    ox + (x + 1) * celda, oy + (y + 1) * celda, relleno
                )
            }
        }
        relleno.shader = RadialGradient(
            ox + tableroW / 2f, oy + tableroH / 2f, max(tableroW, tableroH) * 0.75f,
            0x00000000, 0x44000000, Shader.TileMode.CLAMP
        )
        c.drawRect(tablero, relleno)
        relleno.shader = null

        // 3) Sombras de las paredes sobre el suelo
        val inset = celda * 0.04f
        val radioBloque = celda * 0.22f
        rutaTmp.reset()
        for (y in 0 until filas) {
            for (x in 0 until columnas) {
                if (!paredes[y][x]) continue
                val x0 = ox + x * celda
                val y0 = oy + y * celda
                rectTmp.set(
                    x0 + inset + celda * 0.06f, y0 + inset + celda * 0.14f,
                    x0 + celda - inset + celda * 0.06f, y0 + celda - inset + celda * 0.14f
                )
                rutaTmp.addRoundRect(rectTmp, radioBloque, radioBloque, Path.Direction.CW)
            }
        }
        sombraPaint.maskFilter = BlurMaskFilter(celda * 0.12f, BlurMaskFilter.Blur.NORMAL)
        sombraPaint.color = 0x55000000
        c.drawPath(rutaTmp, sombraPaint)
        sombraPaint.maskFilter = null

        // 4) Paredes tipo "bloques de caramelo": grosor, cara con degradado y brillo
        relleno.shader = null
        relleno.color = mezclar(tema.paredAbajo, Color.BLACK, 0.4f)
        for (y in 0 until filas) {
            for (x in 0 until columnas) {
                if (!paredes[y][x]) continue
                val x0 = ox + x * celda
                val y0 = oy + y * celda
                rectTmp.set(
                    x0 + inset, y0 + inset + celda * 0.1f,
                    x0 + celda - inset, y0 + celda - inset + celda * 0.1f
                )
                c.drawRoundRect(rectTmp, radioBloque, radioBloque, relleno)
            }
        }
        relleno.shader = paredShader
        for (y in 0 until filas) {
            for (x in 0 until columnas) {
                if (!paredes[y][x]) continue
                val x0 = ox + x * celda
                val y0 = oy + y * celda
                rectTmp.set(x0 + inset, y0 + inset, x0 + celda - inset, y0 + celda - inset)
                c.drawRoundRect(rectTmp, radioBloque, radioBloque, relleno)
            }
        }
        relleno.shader = null
        relleno.color = 0x40FFFFFF
        for (y in 0 until filas) {
            for (x in 0 until columnas) {
                if (!paredes[y][x]) continue
                val x0 = ox + x * celda
                val y0 = oy + y * celda
                rectTmp.set(
                    x0 + inset * 3f, y0 + inset * 2f,
                    x0 + celda - inset * 3f, y0 + celda * 0.38f
                )
                c.drawRoundRect(rectTmp, radioBloque * 0.8f, radioBloque * 0.8f, relleno)
            }
        }

        // 5) Plataforma de salida
        val sx = ox + salida.x * celda
        val sy = oy + salida.y * celda
        relleno.color = conAlfa(tema.acento, 60)
        c.drawCircle(sx, sy, celda * 0.42f, relleno)
        trazo.color = conAlfa(tema.acento, 200)
        trazo.strokeWidth = celda * 0.05f
        c.drawCircle(sx, sy, celda * 0.42f, trazo)
        c.restore()

        capaEstatica = bmp
    }

    // ---------- Bucle principal ----------

    override fun onDraw(canvas: Canvas) {
        val ahora = System.nanoTime()
        val dt = if (ultimoNanos == 0L) 0f else ((ahora - ultimoNanos) / 1e9f).coerceAtMost(0.033f)
        ultimoNanos = ahora
        actualizar(dt)

        dibujarFondo(canvas)
        capaEstatica?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        for (h in huecos) dibujarHueco(canvas, h)
        dibujarMeta(canvas)
        dibujarRastro(canvas)
        dibujarBola(canvas)
        dibujarParticulas(canvas)
        dibujarHud(canvas)
        dibujarOverlay(canvas)

        if (corriendo) postInvalidateOnAnimation()
    }

    private fun actualizar(dt: Float) {
        tiempoAnim += dt
        actualizarParticulas(dt)
        when (estado) {
            Estado.JUGANDO -> {
                tiempoNivel += dt
                fisica(dt)
                if (estado == Estado.JUGANDO) registrarRastro()
            }
            Estado.CAYENDO -> animarCaida(dt)
            Estado.GANADO -> {
                val k = min(1f, dt * 8f)
                bx += (meta.x - bx) * k
                by += (meta.y - by) * k
            }
            else -> Unit
        }
    }

    // ---------- Física ----------

    private fun rollActual(): Float =
        atan2(-gravedadX, hypot(gravedadY, gravedadZ).coerceAtLeast(0.01f))

    private fun pitchActual(): Float =
        atan2(gravedadY, gravedadZ)

    private fun envolverAngulo(a: Float): Float {
        var ang = a
        val dosPi = (2.0 * PI).toFloat()
        while (ang > PI) ang -= dosPi
        while (ang < -PI) ang += dosPi
        return ang
    }

    /**
     * Convierte la orientación 3D (X, Y, Z) respecto a la postura calibrada en aceleración (m/s²),
     * evitando que el eje Y se sature o invierta cuando el teléfono se sostiene inclinado/vertical.
     */
    private fun inclinacionCalibrada(): Pair<Float, Float> {
        val dRoll = envolverAngulo(rollActual() - offRoll)
        val dPitch = envolverAngulo(pitchActual() - offPitch)
        val maxAng = (PI / 2.0).toFloat()
        val ax = 9.81f * sin(dRoll.coerceIn(-maxAng, maxAng))
        val ay = 9.81f * sin(dPitch.coerceIn(-maxAng, maxAng))
        return ax to ay
    }

    private fun fisica(dt: Float) {
        val pasos = max(1, ceil(dt / (1f / 120f)).toInt())
        val paso = dt / pasos
        val (axRaw, ayRaw) = inclinacionCalibrada()
        val tx = zonaMuerta(axRaw)
        val ty = zonaMuerta(ayRaw)
        val sens = SENSIBILIDAD * sensibilidadLaberinto

        for (n in 0 until pasos) {
            vx += tx * sens * paso
            vy += ty * sens * paso

            for (h in huecos) {
                val dx = h.x - bx
                val dy = h.y - by
                val dist = hypot(dx, dy)
                if (dist < RADIO_ATRACCION && dist > 0.001f) {
                    val fuerza = FUERZA_ATRACCION * (1f - dist / RADIO_ATRACCION)
                    vx += dx / dist * fuerza * paso
                    vy += dy / dist * fuerza * paso
                }
            }

            val amort = (1f - FRICCION * paso).coerceAtLeast(0f)
            vx *= amort
            vy *= amort
            val v = hypot(vx, vy)
            if (v > VEL_MAX) {
                vx *= VEL_MAX / v
                vy *= VEL_MAX / v
            }
            bx += vx * paso
            by += vy * paso
            anguloRodar += (vx * paso / RADIO_BOLA) * 57.2958f

            resolverColisiones()

            for (h in huecos) {
                if (hypot(h.x - bx, h.y - by) < RADIO_CAIDA) {
                    empezarCaida(h)
                    return
                }
            }
            if (hypot(meta.x - bx, meta.y - by) < 0.34f) {
                ganar()
                return
            }
        }
    }

    private fun zonaMuerta(v: Float): Float {
        val a = abs(v) - ZONA_MUERTA
        return if (a <= 0f) 0f else if (v < 0) -a else a
    }

    private fun resolverColisiones() {
        val cx0 = floor(bx).toInt()
        val cy0 = floor(by).toInt()
        for (cy in cy0 - 1..cy0 + 1) {
            for (cx in cx0 - 1..cx0 + 1) {
                if (cy < 0 || cy >= filas || cx < 0 || cx >= columnas || !paredes[cy][cx]) continue
                val px = bx.coerceIn(cx.toFloat(), cx + 1f)
                val py = by.coerceIn(cy.toFloat(), cy + 1f)
                var dx = bx - px
                var dy = by - py
                val d2 = dx * dx + dy * dy
                if (d2 >= RADIO_BOLA * RADIO_BOLA) continue
                var d = sqrt(d2)
                if (d < 1e-4f) {
                    // El centro quedó dentro del bloque: sácalo por el lado más cercano.
                    val ex = bx - (cx + 0.5f)
                    val ey = by - (cy + 0.5f)
                    if (abs(ex) > abs(ey)) {
                        bx = if (ex > 0) cx + 1f + RADIO_BOLA else cx - RADIO_BOLA
                        vx = 0f
                    } else {
                        by = if (ey > 0) cy + 1f + RADIO_BOLA else cy - RADIO_BOLA
                        vy = 0f
                    }
                    continue
                }
                dx /= d
                dy /= d
                bx += dx * (RADIO_BOLA - d)
                by += dy * (RADIO_BOLA - d)
                val vn = vx * dx + vy * dy
                if (vn < 0f) {
                    vx -= (1f + REBOTE) * vn * dx
                    vy -= (1f + REBOTE) * vn * dy
                    val impacto = -vn
                    if (impacto > 1.5f && tiempoAnim - ultimoChoque > 0.12f) {
                        ultimoChoque = tiempoAnim
                        chispas(ox + px * celda, oy + py * celda, dx, dy)
                        escucha?.alChocar(impacto > 4f)
                    }
                }
            }
        }
    }

    private fun empezarCaida(h: PointF) {
        estado = Estado.CAYENDO
        huecoCaida = h
        caidaT = 0f
        escucha?.alCaer()
    }

    private fun animarCaida(dt: Float) {
        caidaT += dt
        val k = (caidaT / 0.55f).coerceAtMost(1f)
        huecoCaida?.let {
            val f = min(1f, dt * 10f)
            bx += (it.x - bx) * f
            by += (it.y - by) * f
        }
        escalaBola = 1f - k
        anguloRodar += 700f * dt
        if (k >= 1f) {
            estado = Estado.CAIDO
            huecoCaida?.let { explosion(ox + it.x * celda, oy + it.y * celda, 26) }
        }
    }

    private fun ganar() {
        estado = Estado.GANADO
        vx = 0f
        vy = 0f
        tiempoGanado = tiempoAnim
        val ms = (tiempoNivel * 1000f).toLong()
        val mejor = escucha?.alGanar(indiceNivel, ms) ?: ms
        nuevoRecord = ms <= mejor
        mejorMs = mejor
        estrellas = when {
            tiempoNivel <= nivel.tiempoPar -> 3
            tiempoNivel <= nivel.tiempoPar * 1.7f -> 2
            else -> 1
        }
        confeti()
    }

    // ---------- Partículas ----------

    private fun azar(a: Float, b: Float) = a + Random.nextFloat() * (b - a)

    private fun agregar(p: Particula) {
        if (particulas.size < 320) particulas.add(p)
    }

    private fun chispas(px: Float, py: Float, nx: Float, ny: Float) {
        val base = atan2(ny, nx)
        val colores = intArrayOf(Color.WHITE, 0xFFFFE066.toInt(), tema.acento)
        for (i in 0 until 7) {
            val a = base + azar(-0.9f, 0.9f)
            val v = azar(80f, 220f) * dens
            agregar(
                Particula(
                    px, py, cos(a) * v, sin(a) * v, 0f, azar(0.25f, 0.45f),
                    colores[i % colores.size], azar(1.5f, 3.2f) * dens, false, 0f, 0f, 0f
                ).also { it.vida = it.vidaMax }
            )
        }
    }

    private fun explosion(px: Float, py: Float, n: Int) {
        val colores = intArrayOf(0xFFB388FF.toInt(), 0xFF7C4DFF.toInt(), tema.acento, Color.WHITE)
        for (i in 0 until n) {
            val a = azar(0f, 6.2832f)
            val v = azar(90f, 280f) * dens
            agregar(
                Particula(
                    px, py, cos(a) * v, sin(a) * v, 0f, azar(0.4f, 0.8f),
                    colores[i % colores.size], azar(2f, 4.5f) * dens, false, 150f * dens, 0f, 0f
                ).also { it.vida = it.vidaMax }
            )
        }
    }

    private fun confeti() {
        val colores = intArrayOf(
            tema.acento, Color.WHITE, 0xFFFF6B9D.toInt(), 0xFF4CC9F0.toInt(),
            0xFFFFD166.toInt(), 0xFF06D6A0.toInt()
        )
        for (i in 0 until 90) {
            val vida = azar(1.6f, 3.2f)
            agregar(
                Particula(
                    azar(0f, width.toFloat()), azar(-60f, oy), azar(-40f, 40f) * dens,
                    azar(80f, 280f) * dens, vida, vida, colores[i % colores.size],
                    azar(4f, 8f) * dens, true, 300f * dens, azar(0f, 360f), azar(-400f, 400f)
                )
            )
        }
        explosion(ox + meta.x * celda, oy + meta.y * celda, 40)
    }

    private fun actualizarParticulas(dt: Float) {
        var i = particulas.size - 1
        while (i >= 0) {
            val p = particulas[i]
            p.vida -= dt
            if (p.vida <= 0f) {
                particulas.removeAt(i)
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy += p.gravedad * dt
                p.angulo += p.giro * dt
            }
            i--
        }
    }

    private fun dibujarParticulas(c: Canvas) {
        relleno.shader = null
        for (p in particulas) {
            relleno.color = conAlfa(p.color, (255f * (p.vida / p.vidaMax)).toInt())
            if (p.cuadrada) {
                c.save()
                c.translate(p.x, p.y)
                c.rotate(p.angulo)
                c.drawRect(-p.tam, -p.tam * 0.5f, p.tam, p.tam * 0.5f, relleno)
                c.restore()
            } else {
                c.drawCircle(p.x, p.y, p.tam, relleno)
            }
        }
    }

    // ---------- Dibujo ----------

    private fun dibujarFondo(c: Canvas) {
        relleno.shader = fondoShader
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), relleno)
        relleno.shader = null

        val d = dens
        val (axRaw, ayRaw) = inclinacionCalibrada()
        val tiltX = (-axRaw).coerceIn(-6f, 6f)
        val tiltY = ayRaw.coerceIn(-6f, 6f)
        for (b in burbujas) {
            val px = b.x * width + sin(tiempoAnim * b.vel + b.fase) * 10f * d + tiltX * b.prof * 3f * d
            val py = b.y * height + cos(tiempoAnim * b.vel * 0.8f + b.fase) * 10f * d - tiltY * b.prof * 3f * d
            val r = b.r * width
            relleno.color = conAlfa(tema.acento, 34)
            c.drawCircle(px, py, r, relleno)
            trazo.color = 0x30FFFFFF
            trazo.strokeWidth = 1.5f * d
            c.drawCircle(px, py, r, trazo)
        }
    }

    private fun dibujarHueco(c: Canvas, h: PointF) {
        val cx = ox + h.x * celda
        val cy = oy + h.y * celda
        val hr = celda * RADIO_HUECO
        c.save()
        c.translate(cx, cy)
        val latido = 1f + 0.04f * sin(tiempoAnim * 3f + cx)
        relleno.shader = null
        relleno.color = conAlfa(tema.acento, 70)
        c.drawCircle(0f, 0f, hr * 1.2f * latido, relleno)
        relleno.shader = huecoShader
        c.drawCircle(0f, 0f, hr, relleno)
        relleno.shader = null
        trazo.color = 0x66FFFFFF
        trazo.strokeWidth = celda * 0.03f
        for (i in 0..2) {
            val rr = hr * (0.88f - i * 0.24f)
            rectTmp.set(-rr, -rr, rr, rr)
            c.drawArc(rectTmp, tiempoAnim * (110f + i * 70f) + i * 80f, 110f, false, trazo)
        }
        trazo.color = conAlfa(tema.acento, 200)
        trazo.strokeWidth = celda * 0.045f
        c.drawCircle(0f, 0f, hr, trazo)
        c.restore()
    }

    private fun dibujarMeta(c: Canvas) {
        val cx = ox + meta.x * celda
        val cy = oy + meta.y * celda
        val pulso = 1f + 0.12f * sin(tiempoAnim * 3.2f)
        c.save()
        c.translate(cx, cy)
        c.save()
        c.scale(pulso, pulso)
        relleno.shader = metaShader
        c.drawCircle(0f, 0f, celda * 0.95f, relleno)
        c.restore()
        relleno.shader = null
        relleno.color = 0xFFFFD166.toInt()
        c.drawCircle(0f, 0f, celda * 0.4f, relleno)
        relleno.color = 0xFF06D6A0.toInt()
        c.drawCircle(0f, 0f, celda * 0.32f, relleno)
        c.save()
        c.rotate(tiempoAnim * 45f)
        c.scale(celda * 0.24f, celda * 0.24f)
        relleno.color = Color.WHITE
        c.drawPath(estrella, relleno)
        c.restore()
        relleno.color = Color.WHITE
        for (i in 0..3) {
            val a = tiempoAnim * 1.6f + i * (PI / 2).toFloat()
            val rr = celda * 0.58f
            val s = celda * (0.035f + 0.02f * sin(tiempoAnim * 5f + i))
            c.drawCircle(cos(a) * rr, sin(a) * rr, s, relleno)
        }
        c.restore()
    }

    private fun registrarRastro() {
        rastroX[cabeza] = ox + bx * celda
        rastroY[cabeza] = oy + by * celda
        cabeza = (cabeza + 1) % RASTRO
        if (nRastro < RASTRO) nRastro++
    }

    private fun dibujarRastro(c: Canvas) {
        if (nRastro == 0 || estado == Estado.CAYENDO) return
        val r = celda * RADIO_BOLA
        val rapidez = (hypot(vx, vy) / 3f).coerceIn(0f, 1f)
        relleno.shader = null
        for (i in 0 until nRastro) {
            val idx = (cabeza - nRastro + i + RASTRO * 2) % RASTRO
            val f = (i + 1f) / nRastro
            relleno.color = conAlfa(tema.bolaLuz, (110f * f * rapidez).toInt())
            c.drawCircle(rastroX[idx], rastroY[idx], r * f * 0.8f, relleno)
        }
    }

    private fun dibujarBola(c: Canvas) {
        val e = escalaBola
        if (e <= 0.02f) return
        val px = ox + bx * celda
        val py = oy + by * celda
        val r = celda * RADIO_BOLA

        // Sombra
        c.save()
        c.translate(px + r * 0.18f * e, py + r * 0.42f * e)
        c.scale(e, e * 0.8f)
        relleno.shader = sombraShader
        c.drawCircle(0f, 0f, r * 1.35f, relleno)
        c.restore()

        // Cuerpo
        c.save()
        c.translate(px, py)
        c.scale(e, e)
        relleno.shader = bolaShader
        c.drawCircle(0f, 0f, r, relleno)
        relleno.shader = null

        // Franjas que giran (para que se note que rueda)
        rutaTmp.reset()
        rutaTmp.addCircle(0f, 0f, r * 0.97f, Path.Direction.CW)
        c.save()
        c.clipPath(rutaTmp)
        c.rotate(anguloRodar)
        relleno.color = 0x38FFFFFF
        c.drawRect(-r * 1.2f, -r * 0.13f, r * 1.2f, r * 0.13f, relleno)
        relleno.color = 0x24000000
        c.drawRect(-r * 0.13f, -r * 1.2f, r * 0.13f, r * 1.2f, relleno)
        c.restore()

        // Brillo y borde
        relleno.color = 0xB0FFFFFF.toInt()
        rectTmp.set(-r * 0.62f, -r * 0.72f, -r * 0.08f, -r * 0.38f)
        c.save()
        c.rotate(-30f, -r * 0.35f, -r * 0.55f)
        c.drawOval(rectTmp, relleno)
        c.restore()
        trazo.color = 0x33000000
        trazo.strokeWidth = r * 0.06f
        c.drawCircle(0f, 0f, r, trazo)
        c.restore()
    }

    // ---------- HUD y paneles ----------

    private fun formatear(ms: Long): String {
        val minutos = (ms / 60000).toInt()
        val segundos = (ms % 60000) / 1000f
        return String.format(Locale.US, "%d:%04.1f", minutos, segundos)
    }

    private fun pastilla(c: Canvas, izquierda: Boolean, l1: String, l2: String, t1: Float, t2: Float) {
        val d = dens
        pTexto.textAlign = Paint.Align.LEFT
        pTexto.typeface = NEGRITA
        pTexto.textSize = t1
        val w1 = pTexto.measureText(l1)
        pTexto.typeface = NORMAL
        pTexto.textSize = t2
        val w2 = pTexto.measureText(l2)
        val pad = 12f * d
        val w = max(w1, w2) + 2 * pad
        val h = 46f * d
        val x = if (izquierda) 12f * d else width - 12f * d - w
        val y = insetSuperior + 10f * d
        rectTmp.set(x, y, x + w, y + h)
        relleno.shader = null
        relleno.color = 0x44000000
        c.drawRoundRect(rectTmp, 16f * d, 16f * d, relleno)
        trazo.color = 0x55FFFFFF
        trazo.strokeWidth = 1.5f * d
        c.drawRoundRect(rectTmp, 16f * d, 16f * d, trazo)

        pTexto.color = Color.WHITE
        pTexto.typeface = NEGRITA
        pTexto.textSize = t1
        c.drawText(l1, x + pad, y + 20f * d, pTexto)
        pTexto.typeface = NORMAL
        pTexto.textSize = t2
        pTexto.color = 0xCCFFFFFF.toInt()
        c.drawText(l2, x + pad, y + 37f * d, pTexto)
    }

    private fun dibujarHud(c: Canvas) {
        val d = dens
        pastilla(
            c, true, "Nivel ${indiceNivel + 1}/${Niveles.lista.size}", nivel.nombre, 16f * d, 12f * d
        )
        val mejor = if (mejorMs > 0L) "Mejor ${formatear(mejorMs)}" else "Sin récord"
        pastilla(c, false, formatear((tiempoNivel * 1000f).toLong()), mejor, 18f * d, 12f * d)
    }

    private fun dibujarEstrella(c: Canvas, cx: Float, cy: Float, radio: Float, color: Int) {
        c.save()
        c.translate(cx, cy)
        c.scale(radio, radio)
        relleno.shader = null
        relleno.color = color
        c.drawPath(estrella, relleno)
        c.restore()
    }

    private fun panel(
        c: Canvas, titulo: String, colorTitulo: Int, lineas: List<String>,
        conEstrellas: Boolean, pie: String
    ) {
        val d = dens
        c.drawColor(0x66000000)
        val pw = width * 0.84f
        val alturaLineas = lineas.size * 26f * d
        val alturaEstrellas = if (conEstrellas) 64f * d else 0f
        val ph = 26f * d + 44f * d + alturaLineas + alturaEstrellas + 52f * d
        val px = (width - pw) / 2f
        val py = (height - ph) / 2f
        rectTmp.set(px, py, px + pw, py + ph)
        relleno.shader = null
        relleno.color = 0xEE1C1236.toInt()
        c.drawRoundRect(rectTmp, 26f * d, 26f * d, relleno)
        trazo.color = conAlfa(tema.acento, 220)
        trazo.strokeWidth = 2.5f * d
        c.drawRoundRect(rectTmp, 26f * d, 26f * d, trazo)

        pTexto.textAlign = Paint.Align.CENTER
        val cx = width / 2f
        var y = py + 26f * d + 30f * d
        pTexto.typeface = NEGRITA
        pTexto.textSize = 30f * d
        pTexto.color = colorTitulo
        c.drawText(titulo, cx, y, pTexto)
        y += 14f * d

        pTexto.typeface = NORMAL
        pTexto.textSize = 16f * d
        pTexto.color = 0xEEFFFFFF.toInt()
        for (l in lineas) {
            y += 26f * d
            c.drawText(l, cx, y - 6f * d, pTexto)
        }

        if (conEstrellas) {
            y += 14f * d
            for (i in 0 until 3) {
                val k = ((tiempoAnim - tiempoGanado - i * 0.25f) * 4f).coerceIn(0f, 1f)
                val color = if (i < estrellas) 0xFFFFD166.toInt() else 0x55FFFFFF
                dibujarEstrella(c, cx + (i - 1) * 58f * d, y + 22f * d, 24f * d * (0.4f + 0.6f * k), color)
            }
            y += 50f * d
        }

        pTexto.typeface = NEGRITA
        pTexto.textSize = 15f * d
        pTexto.color = conAlfa(tema.acento, (170 + 85 * sin(tiempoAnim * 4f)).toInt())
        c.drawText(pie, cx, py + ph - 20f * d, pTexto)
    }

    private fun dibujarOverlay(c: Canvas) {
        val ultimo = indiceNivel == Niveles.lista.size - 1
        when (estado) {
            Estado.LISTO -> panel(
                c, "Nivel ${indiceNivel + 1}", Color.WHITE,
                listOf(
                    nivel.nombre,
                    "Llega a la meta dorada sin caer.",
                    "Sostén el teléfono cómodo:",
                    "esa será tu posición neutra."
                ), false, "Toca para empezar"
            )
            Estado.CAIDO -> panel(
                c, "¡Te caíste!", 0xFFFF6B9D.toInt(),
                listOf("Tiempo: ${formatear((tiempoNivel * 1000f).toLong())}", "Inténtalo otra vez"),
                false, "Toca para reintentar"
            )
            Estado.GANADO -> {
                val lineas = ArrayList<String>()
                lineas.add("Tiempo: ${formatear((tiempoNivel * 1000f).toLong())}")
                lineas.add(if (nuevoRecord) "¡Nuevo récord!" else "Mejor: ${formatear(mejorMs)}")
                if (ultimo) lineas.add("¡Completaste todos los niveles!")
                panel(
                    c, "¡Nivel completo!", 0xFFFFD166.toInt(), lineas, true,
                    if (ultimo) "Toca para jugar de nuevo" else "Toca para el siguiente nivel"
                )
            }
            Estado.PAUSA -> panel(
                c, "Pausa", Color.WHITE,
                listOf("Toca la pantalla para continuar", "o tapa el sensor 1,5 s"),
                false, "Toca para continuar"
            )
            else -> Unit
        }
    }

    // ---------- Toques ----------

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            manejarToque()
            performClick()
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun manejarToque() {
        when (estado) {
            Estado.LISTO -> {
                offRoll = rollActual()
                offPitch = pitchActual()
                estado = Estado.JUGANDO
            }
            Estado.CAIDO -> reiniciarNivel(Estado.JUGANDO)
            Estado.GANADO ->
                if (indiceNivel + 1 < Niveles.lista.size) cargarNivel(indiceNivel + 1) else cargarNivel(0)
            Estado.PAUSA -> {
                estado = estadoAntes
                escucha?.alCambiarPausa(false)
            }
            else -> Unit
        }
    }
}