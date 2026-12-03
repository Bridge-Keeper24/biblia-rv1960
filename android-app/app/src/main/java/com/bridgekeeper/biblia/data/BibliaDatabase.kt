package com.bridgekeeper.biblia.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class Versiculo(
    val libro: String,
    val capitulo: Int,
    val versiculo: Int,
    val texto: String,
    val book_number: Int
)

data class Favorito(
    val libro: String,
    val capitulo: Int,
    val versiculo: Int,
    val texto: String,
    val book_number: Int,
    val es_capitulo: Boolean
)

data class Bookmark(
    val id: Int,
    val libro: String,
    val capitulo: Int,
    val versiculo: Int,
    val texto: String,
    val nota: String,
    val book_number: Int
)

data class UltimoLeido(
    val libro: String,
    val capitulo: Int,
    val book_number: Int
)

data class Libro(
    val book_number: Int,
    val nombre: String,
    val color: String
)

object BibliaDatabase {
    private var initialized = false

    external fun initDb(path: String)
    external fun getCapitulo(book_number: Int, capitulo: Int): String
    external fun buscarTexto(texto: String): String
    external fun getVersiculoDelDia(): String
    external fun agregarFavorito(book_number: Int, capitulo: Int, versiculo: Int, es_capitulo: Int)
    external fun eliminarFavorito(book_number: Int, capitulo: Int, versiculo: Int)
    external fun obtenerFavoritos(): String
    external fun guardarUltimoLeido(book_number: Int, capitulo: Int)
    external fun obtenerUltimoLeido(): String
    external fun agregarBookmark(book_number: Int, capitulo: Int, versiculo: Int, nota: String)
    external fun eliminarBookmark(id: Int)
    external fun obtenerBookmarks(): String
    external fun esFavorito(book_number: Int, capitulo: Int, versiculo: Int): Int
    external fun getLibros(): String

    fun initialize(context: Context) {
        if (!initialized) {
            val dbPath = context.getDatabasePath("biblia_rv1960.db").absolutePath
            if (!java.io.File(dbPath).exists()) {
                context.assets.open("biblia_rv1960.db").use { input ->
                    java.io.FileOutputStream(dbPath).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            
            System.loadLibrary("biblia_rv1960")
            initDb(dbPath)
            initialized = true
        }
    }

    fun obtenerCapitulo(book_number: Int, capitulo: Int): List<Versiculo> {
        val json = getCapitulo(book_number, capitulo)
        val type = object : TypeToken<List<Versiculo>>() {}.type
        return Gson().fromJson(json, type)
    }

    fun buscar(texto: String): List<Versiculo> {
        val json = buscarTexto(texto)
        val type = object : TypeToken<List<Versiculo>>() {}.type
        return Gson().fromJson(json, type)
    }

    fun obtenerVersiculoDelDia(): Versiculo? {
        val json = getVersiculoDelDia()
        return Gson().fromJson(json, Versiculo::class.java)
    }

    fun agregarFav(book_number: Int, capitulo: Int, versiculo: Int, es_capitulo: Boolean) {
        agregarFavorito(book_number, capitulo, versiculo, if (es_capitulo) 1 else 0)
    }

    fun eliminarFav(book_number: Int, capitulo: Int, versiculo: Int) {
        eliminarFavorito(book_number, capitulo, versiculo)
    }

    fun obtenerFavs(): List<Favorito> {
        val json = obtenerFavoritos()
        val type = object : TypeToken<List<Favorito>>() {}.type
        return Gson().fromJson(json, type)
    }

    fun guardarUltimo(book_number: Int, capitulo: Int) {
        guardarUltimoLeido(book_number, capitulo)
    }

    fun obtenerUltimo(): UltimoLeido? {
        val json = obtenerUltimoLeido()
        return Gson().fromJson(json, UltimoLeido::class.java)
    }

    fun agregarMark(book_number: Int, capitulo: Int, versiculo: Int, nota: String) {
        agregarBookmark(book_number, capitulo, versiculo, nota)
    }

    fun eliminarMark(id: Int) {
        eliminarBookmark(id)
    }

    fun obtenerMarks(): List<Bookmark> {
        val json = obtenerBookmarks()
        val type = object : TypeToken<List<Bookmark>>() {}.type
        return Gson().fromJson(json, type)
    }

    fun esFav(book_number: Int, capitulo: Int, versiculo: Int): Boolean {
        return esFavorito(book_number, capitulo, versiculo) > 0
    }

    fun obtenerLibros(): List<Libro> {
        val json = getLibros()
        val type = object : TypeToken<List<Libro>>() {}.type
        return Gson().fromJson(json, type)
    }
}
