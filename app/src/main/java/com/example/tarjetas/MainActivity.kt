package com.example.tarjetas

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import java.time.LocalTime

/** Pantalla de bienvenida: elige entre el laberinto y las tarjetas de preguntas. */
class MainActivity : AppCompatActivity() {

    private lateinit var saludo: TextView
    private lateinit var metaLaberinto: TextView
    private lateinit var metaPreguntas: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        saludo = findViewById(R.id.saludo)
        metaLaberinto = findViewById(R.id.metaLaberinto)
        metaPreguntas = findViewById(R.id.metaPreguntas)

        findViewById<MaterialCardView>(R.id.tarjetaLaberinto).setOnClickListener {
            startActivity(Intent(this, LaberintoActivity::class.java))
        }
        findViewById<MaterialCardView>(R.id.tarjetaPreguntas).setOnClickListener {
            startActivity(Intent(this, TarjetasActivity::class.java))
        }
        findViewById<Button>(R.id.btnAjustes).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        BgmManager.detener()
        refrescar()
    }

    private fun refrescar() {
        val hora = LocalTime.now().hour
        saludo.text = when (hora) {
            in 5..11 -> "Buenos días"
            in 12..18 -> "Buenas tardes"
            else -> "Buenas noches"
        }

        val laberinto = getSharedPreferences("laberinto", MODE_PRIVATE)
        val total = Niveles.lista.size
        val superados = (0 until total).count { laberinto.getLong("mejor_$it", 0L) > 0L }
        metaLaberinto.text =
            if (superados == 0) "Aún sin jugar" else "Niveles superados: $superados de $total"

        val tarjetas = getSharedPreferences(TarjetasActivity.PREFS, MODE_PRIVATE)
        val vistas = tarjetas.getStringSet("vistas", emptySet())?.size ?: 0
        metaPreguntas.text =
            if (vistas == 0) "Aún sin jugar"
            else "Preguntas vistas: $vistas de ${BancoPreguntas.todas.size}"
    }
}
