package com.example.tarjetas

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class EditarActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editar)
        val bd = BaseDatos(this)
        val id = intent.getLongExtra("id", 0L)
        val nombre = findViewById<EditText>(R.id.nombre)
        val tarjetas = findViewById<EditText>(R.id.tarjetas)
        if (savedInstanceState == null) bd.buscar(id)?.let {
            nombre.setText(it.nombre)
            tarjetas.setText(it.tarjetas)
        }
        findViewById<Button>(R.id.guardar).setOnClickListener {
            val lineas = tarjetas.text.lines().filter { it.isNotBlank() }
            if (nombre.text.isBlank() || lineas.isEmpty() || lineas.any { !it.contains("=") }) {
                Toast.makeText(this, "Pon un nombre y usa: pregunta = respuesta", Toast.LENGTH_LONG).show()
            } else {
                bd.guardar(Mazo(id, nombre.text.toString(), lineas.joinToString("\n")))
                finish()
            }
        }
    }
}
