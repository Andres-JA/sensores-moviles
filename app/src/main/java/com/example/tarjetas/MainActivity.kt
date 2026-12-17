package com.example.tarjetas

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private val bd by lazy { BaseDatos(this) }
    private lateinit var lista: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setSupportActionBar(findViewById(R.id.toolbar))
        lista = findViewById(R.id.lista)
        registerForContextMenu(lista)
        lista.setOnItemClickListener { _, _, pos, _ -> abrir(EstudioActivity::class.java, mazo(pos).id) }
    }

    override fun onResume() {
        super.onResume()
        cargar()
    }

    private fun cargar() {
        lista.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, bd.listar())
    }

    private fun mazo(pos: Int) = lista.getItemAtPosition(pos) as Mazo

    private fun abrir(destino: Class<*>, id: Long) = startActivity(Intent(this, destino).putExtra("id", id))

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_principal, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.ajustes -> startActivity(Intent(this, AjustesActivity::class.java))
            R.id.juego -> startActivity(Intent(this, LaberintoActivity::class.java))
            R.id.ayuda -> AlertDialog.Builder(this).setTitle("Gestos")
                .setMessage(
                    "Inclina a la derecha: siguiente\nInclina a la izquierda: anterior\n" +
                            "Sacude: ver la respuesta\nPasa la mano sobre el sensor: siguiente\n" +
                            "Mano 1,5 s sobre el sensor: pausa"
                )
                .setPositiveButton("Entendido", null).show()
        }
        return true
    }

    override fun onCreateContextMenu(menu: ContextMenu, v: View, info: ContextMenu.ContextMenuInfo?) {
        super.onCreateContextMenu(menu, v, info)
        menuInflater.inflate(R.menu.menu_contextual, menu)
    }

    override fun onContextItemSelected(item: MenuItem): Boolean {
        val info = item.menuInfo as AdapterView.AdapterContextMenuInfo
        val id = mazo(info.position).id
        when (item.itemId) {
            R.id.editar -> abrir(EditarActivity::class.java, id)
            R.id.borrar -> { bd.borrar(id); cargar() }
            else -> return super.onContextItemSelected(item)
        }
        return true
    }
}
