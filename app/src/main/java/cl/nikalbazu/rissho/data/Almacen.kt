package cl.nikalbazu.rissho.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lo que Rissho guarda: ajustes en SharedPreferences y la biblioteca, los datos de cada juego y las portadas en
 * archivos JSON dentro de la app (se escriben primero a un archivo temporal, así un corte de luz no los rompe).
 */
class Almacen(ctx: Context) {
    private val app = ctx.applicationContext
    val prefs: SharedPreferences = app.getSharedPreferences("rissho", Context.MODE_PRIVATE)
    private val carpeta = File(app.filesDir, "almacen").apply { mkdirs() }

    /** Para otras partes de Rissho (el espacio personal) que guardan su propio JSON. */
    fun leerTexto(nombre: String): String? = leer(nombre)
    fun escribirTexto(nombre: String, texto: String) = escribir(nombre, texto)

    private fun leer(nombre: String): String? = try {
        File(carpeta, nombre).takeIf { it.exists() }?.readText()
    } catch (_: Exception) { null }

    @Synchronized
    private fun escribir(nombre: String, texto: String) {
        val tmp = File(carpeta, "$nombre.tmp")
        tmp.writeText(texto)
        val destino = File(carpeta, nombre)
        if (!tmp.renameTo(destino)) {
            destino.delete()
            tmp.renameTo(destino)
        }
    }

    // ---------- Biblioteca ----------

    fun guardarJuegos(juegos: List<Juego>) {
        val a = JSONArray()
        for (j in juegos) a.put(JSONObject().apply {
            put("c", j.clave); put("s", j.consolaId); put("t", j.titulo); put("a", j.archivo)
            put("u", j.uri.toString()); put("d", j.docId)
            j.raiz?.let { put("r", it.toString()) }
            j.portadaLocal?.let { put("p", it.toString()) }
            if (j.esCarpeta) put("k", true)
        })
        escribir("juegos.json", a.toString())
    }

    fun juegos(): List<Juego> {
        val texto = leer("juegos.json") ?: return emptyList()
        return try {
            val a = JSONArray(texto)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Juego(
                    clave = o.getString("c"), consolaId = o.getString("s"), titulo = o.getString("t"), archivo = o.getString("a"),
                    uri = Uri.parse(o.getString("u")), docId = o.getString("d"),
                    raiz = o.optString("r", "").takeIf { it.isNotEmpty() }?.let(Uri::parse),
                    portadaLocal = o.optString("p", "").takeIf { it.isNotEmpty() }?.let(Uri::parse),
                    esCarpeta = o.optBoolean("k", false),
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    // ---------- Datos de cada juego ----------

    fun guardarDatos(datos: Map<String, DatosJuego>) {
        val o = JSONObject()
        for ((k, d) in datos) o.put(k, JSONObject().apply {
            if (d.tiempo > 0) put("t", d.tiempo)
            if (d.ultimo > 0) put("u", d.ultimo)
            if (d.sesiones > 0) put("s", d.sesiones)
            if (d.favorito) put("f", true)
            d.emulador?.let { put("e", it) }
            if (d.oculto) put("o", true)
            d.nombre?.let { put("n", it) }
        })
        escribir("datos.json", o.toString())
    }

    fun datos(): Map<String, DatosJuego> {
        val texto = leer("datos.json") ?: return emptyMap()
        return try {
            val o = JSONObject(texto)
            o.keys().asSequence().associateWith { k ->
                val d = o.getJSONObject(k)
                DatosJuego(
                    tiempo = d.optLong("t"), ultimo = d.optLong("u"), sesiones = d.optInt("s"), favorito = d.optBoolean("f"),
                    emulador = d.optString("e", "").takeIf { it.isNotEmpty() }, oculto = d.optBoolean("o"),
                    nombre = d.optString("n", "").takeIf { it.isNotEmpty() },
                )
            }
        } catch (_: Exception) { emptyMap() }
    }

    // ---------- Portadas descargadas ----------

    fun guardarMedios(m: Map<String, Medios>) {
        val o = JSONObject()
        for ((k, v) in m) o.put(k, JSONObject().apply { v.portada?.let { put("p", it) }; v.arte?.let { put("a", it) } })
        escribir("medios.json", o.toString())
    }

    fun medios(): Map<String, Medios> {
        val texto = leer("medios.json") ?: return emptyMap()
        return try {
            val o = JSONObject(texto)
            o.keys().asSequence().associateWith { k ->
                val v = o.getJSONObject(k)
                Medios(v.optString("p", "").takeIf { it.isNotEmpty() }, v.optString("a", "").takeIf { it.isNotEmpty() })
            }
        } catch (_: Exception) { emptyMap() }
    }

    // ---------- Ajustes de cada consola ----------

    fun guardarConsolas(m: Map<String, AjustesConsola>) {
        val o = JSONObject()
        for ((k, v) in m) o.put(k, JSONObject().apply {
            v.emulador?.let { put("e", it) }
            put("o", v.orden.name)
            if (v.oculta) put("h", true)
            v.nombre?.let { put("n", it) }
            if (v.color != 0L) put("c", v.color)
            if (v.verOcultos) put("v", true)
            v.imagen?.let { put("i", it) }
            if (v.imagenLlena) put("l", true)
        })
        escribir("consolas.json", o.toString())
    }

    fun consolas(): Map<String, AjustesConsola> {
        val texto = leer("consolas.json") ?: return emptyMap()
        return try {
            val o = JSONObject(texto)
            o.keys().asSequence().associateWith { k ->
                val v = o.getJSONObject(k)
                AjustesConsola(
                    emulador = v.optString("e", "").takeIf { it.isNotEmpty() },
                    orden = runCatching { Orden.valueOf(v.optString("o", "NOMBRE")) }.getOrDefault(Orden.NOMBRE),
                    oculta = v.optBoolean("h"), nombre = v.optString("n", "").takeIf { it.isNotEmpty() },
                    color = v.optLong("c", 0L), verOcultos = v.optBoolean("v"),
                    imagen = v.optString("i", "").takeIf { it.isNotEmpty() }, imagenLlena = v.optBoolean("l"),
                )
            }
        } catch (_: Exception) { emptyMap() }
    }

    // ---------- Partidas (actividad) ----------

    fun guardarSesiones(s: List<Sesion>) {
        val a = JSONArray()
        for (x in s.takeLast(400)) a.put(JSONArray().put(x.clave).put(x.inicio).put(x.segundos))
        escribir("sesiones.json", a.toString())
    }

    fun sesiones(): List<Sesion> {
        val texto = leer("sesiones.json") ?: return emptyList()
        return try {
            val a = JSONArray(texto)
            (0 until a.length()).map { i -> a.getJSONArray(i).let { Sesion(it.getString(0), it.getLong(1), it.getLong(2)) } }
        } catch (_: Exception) { emptyList() }
    }

    // ---------- Carpetas de juegos ----------

    fun carpetas(): List<CarpetaJuegos> = try {
        val a = JSONArray(prefs.getString("carpetas", "[]"))
        (0 until a.length()).map { i -> Uri.parse(a.getString(i)).let { CarpetaJuegos(it, Biblioteca.nombreCarpeta(it)) } }
    } catch (_: Exception) { emptyList() }

    fun guardarCarpetas(c: List<CarpetaJuegos>) {
        val a = JSONArray()
        c.forEach { a.put(it.uri.toString()) }
        prefs.edit().putString("carpetas", a.toString()).apply()
    }
}
