package com.Bridge-Keeper24.biblia.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class Versiculo(val libro: String, val capitulo: Int, val versiculo: Int, val texto: String, val book_number: Int)
data class Favorito(val libro: String, val capitulo: Int, val versiculo: Int, val texto: String, val book_number: Int, val es_capitulo: Boolean)
data class Bookmark(val id: Int, val libro: String, val capitulo: Int, val versiculo: Int, val texto: String, val nota: String, val book_number: Int)
data class UltimoLeido(val libro: String, val capitulo: Int, val book_number: Int)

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

    fun initialize(context: Context) {
        if (!initialized) {
            val dbPath = context.getDatabasePath("biblia_rv1960.db").absolutePath
            if (!java.io.File(dbPath).exists()) {
                context.assets.open("biblia_rv1960.db").use { input ->
                    java.io.FileOutputStream(dbPath).use { output -> input.copyTo(output) }
                }
            }
            System.loadLibrary("biblia_rv1960")
            initDb(dbPath)
            initialized = true
        }
    }
    fun obtenerCapitulo(b: Int, c: Int): List<Versiculo> = Gson().fromJson(getCapitulo(b, c), object : TypeToken<List<Versiculo>>() {}.type)
    fun buscar(t: String): List<Versiculo> = Gson().fromJson(buscarTexto(t), object : TypeToken<List<Versiculo>>() {}.type)
    fun obtenerVersiculoDelDia(): Versiculo? = Gson().fromJson(getVersiculoDelDia(), Versiculo::class.java)
    fun agregarFav(b: Int, c: Int, v: Int, ec: Boolean) = agregarFavorito(b, c, v, if (ec) 1 else 0)
    fun eliminarFav(b: Int, c: Int, v: Int) = eliminarFavorito(b, c, v)
    fun obtenerFavs(): List<Favorito> = Gson().fromJson(obtenerFavoritos(), object : TypeToken<List<Favorito>>() {}.type)
    fun guardarUltimo(b: Int, c: Int) = guardarUltimoLeido(b, c)
    fun obtenerUltimo(): UltimoLeido? = Gson().fromJson(obtenerUltimoLeido(), UltimoLeido::class.java)
    fun agregarMark(b: Int, c: Int, v: Int, n: String) = agregarBookmark(b, c, v, n)
    fun eliminarMark(id: Int) = eliminarBookmark(id)
    fun obtenerMarks(): List<Bookmark> = Gson().fromJson(obtenerBookmarks(), object : TypeToken<List<Bookmark>>() {}.type)
    fun esFav(b: Int, c: Int, v: Int): Boolean = esFavorito(b, c, v) > 0
}
