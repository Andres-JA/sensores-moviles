package com.example.tarjetas

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Mazo(val id: Long, val nombre: String, val tarjetas: String) {
    override fun toString() = nombre
}

class BaseDatos(context: Context) : SQLiteOpenHelper(context, "mazos.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE mazos(id INTEGER PRIMARY KEY AUTOINCREMENT, nombre TEXT, tarjetas TEXT)")
        db.insert("mazos", null, valores("Android básico",
            "¿Qué es una Activity? = Una pantalla de la app\n¿Qué base de datos local trae Android? = SQLite\n¿Qué mide el acelerómetro? = La aceleración en X, Y y Z"))
    }

    override fun onUpgrade(db: SQLiteDatabase, vieja: Int, nueva: Int) {}

    private fun valores(nombre: String, tarjetas: String) = ContentValues().apply {
        put("nombre", nombre)
        put("tarjetas", tarjetas)
    }

    fun listar(): List<Mazo> {
        val lista = mutableListOf<Mazo>()
        readableDatabase.rawQuery("SELECT id, nombre, tarjetas FROM mazos ORDER BY nombre", null).use {
            while (it.moveToNext()) lista.add(Mazo(it.getLong(0), it.getString(1), it.getString(2)))
        }
        return lista
    }

    fun buscar(id: Long) = listar().find { it.id == id }

    fun guardar(m: Mazo) {
        val v = valores(m.nombre, m.tarjetas)
        if (m.id == 0L) writableDatabase.insert("mazos", null, v)
        else writableDatabase.update("mazos", v, "id=?", arrayOf(m.id.toString()))
    }

    fun borrar(id: Long) {
        writableDatabase.delete("mazos", "id=?", arrayOf(id.toString()))
    }
}
