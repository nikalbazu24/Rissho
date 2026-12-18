package cl.nikalbazu.rissho.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Portadas y capturas gratis de libretro-thumbnails (las mismas que usa RetroArch), sin cuentas ni claves.
 * Por cada consola se baja una vez la lista de nombres y se busca el juego por su nombre normalizado.
 */
object Portadas {
    private const val LIBRETRO = "https://thumbnails.libretro.com"
    private val indices = HashMap<String, Map<String, Map<String, String>>>()

    private fun carpeta(ctx: Context, nombre: String) = File(ctx.filesDir, "portadas/$nombre").apply { mkdirs() }

    fun hash(s: String): String = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(20)

    private fun codificar(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun conexion(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", "Rissho (frontend para consolas Android)")
    }

    fun texto(url: String): String? = try {
        val c = conexion(url)
        try { if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null } finally { c.disconnect() }
    } catch (_: Exception) { null }

    fun bajar(url: String, destino: File): Boolean = try {
        val c = conexion(url)
        try {
            if (c.responseCode != 200) false else {
                val tmp = File(destino.path + ".tmp")
                c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                tmp.length() > 200 && tmp.renameTo(destino)
            }
        } finally { c.disconnect() }
    } catch (_: Exception) { false }

    /** Puntaje de región: preferimos USA, luego mundo, Europa y el resto. Menos es mejor. */
    private fun puntaje(nombre: String): Int {
        var p = when {
            nombre.contains("(USA", true) -> 0
            nombre.contains("(World", true) -> 1
            nombre.contains("(Europe", true) -> 2
            nombre.contains("(Japan", true) -> 4
            else -> 3
        }
        if (nombre.contains("(Beta", true) || nombre.contains("(Proto", true) || nombre.contains("(Demo", true)) p += 10
        return p * 1000 + nombre.length
    }

    /** Carpeta (Named_Boxarts, Named_Snaps, Named_Titles) -> nombre normalizado -> nombre real del archivo. Se guarda 30 días. */
    @Synchronized
    fun indice(ctx: Context, sistema: String): Map<String, Map<String, String>> {
        indices[sistema]?.let { return it }
        val cache = File(carpeta(ctx, "indices"), hash(sistema + "|v2") + ".json")
        val crudo: Map<String, List<String>> = if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < 30L * 24 * 3600 * 1000) {
            leerIndice(cache.readText())
        } else {
            val nuevo = HashMap<String, List<String>>()
            for (dir in listOf("Named_Boxarts", "Named_Snaps", "Named_Titles")) nuevo[dir] = listarLibretro(sistema, dir) ?: listarGithub(sistema, dir) ?: emptyList()
            if (nuevo.values.any { it.isNotEmpty() }) {
                val o = JSONObject()
                for ((k, v) in nuevo) o.put(k, JSONArray(v))
                cache.writeText(o.toString())
            }
            nuevo
        }
        val salida = crudo.mapValues { (_, nombres) ->
            val m = HashMap<String, String>()
            for (n in nombres.sortedBy { puntaje(it) }) {
                val k = Biblioteca.normalizar(n)
                if (k.isNotEmpty() && k !in m) m[k] = n
            }
            m as Map<String, String>
        }
        indices[sistema] = salida
        return salida
    }

    private fun leerIndice(s: String): Map<String, List<String>> = try {
        val o = JSONObject(s)
        o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getString(it) } } }
    } catch (_: Exception) { emptyMap() }

    /** Todos los nombres de una carpeta de libretro (para ver otras regiones y versiones del mismo juego). */
    @Synchronized
    fun nombres(ctx: Context, sistema: String, dir: String): List<String> {
        indice(ctx, sistema)
        val cache = File(carpeta(ctx, "indices"), hash(sistema + "|v2") + ".json")
        return if (cache.exists()) leerIndice(cache.readText())[dir].orEmpty() else emptyList()
    }

    fun urlLibretro(sistema: String, dir: String, nombre: String) = "$LIBRETRO/${codificar(sistema)}/$dir/${codificar(nombreArchivo(nombre))}.png"

    private fun listarLibretro(sistema: String, dir: String): List<String>? {
        val html = texto("$LIBRETRO/${codificar(sistema)}/$dir/") ?: return null
        return Regex("href=\"([^\"]+\\.png)\"", RegexOption.IGNORE_CASE).findAll(html)
            .map { URLDecoder.decode(it.groupValues[1].replace("+", "%2B"), "UTF-8").substringAfterLast('/').removeSuffix(".png") }
            .toList().ifEmpty { null }
    }

    private fun listarGithub(sistema: String, dir: String): List<String>? {
        val repo = sistema.replace(' ', '_')
        val json = texto("https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/master?recursive=1") ?: return null
        return try {
            val arbol = JSONObject(json).getJSONArray("tree")
            (0 until arbol.length()).mapNotNull {
                val ruta = arbol.getJSONObject(it).getString("path")
                if (ruta.startsWith("$dir/") && ruta.endsWith(".png")) ruta.removePrefix("$dir/").removeSuffix(".png") else null
            }.ifEmpty { null }
        } catch (_: Exception) { null }
    }

    /** libretro reemplaza estos caracteres por "_" en el nombre del archivo. */
    private fun nombreArchivo(n: String) = n.replace(Regex("[&*/:`<>?\\\\|\"]"), "_")

    private fun bajarLibretro(sistema: String, dir: String, nombre: String, destino: File): Boolean {
        val archivo = codificar(nombreArchivo(nombre)) + ".png"
        if (bajar("$LIBRETRO/${codificar(sistema)}/$dir/$archivo", destino)) return true
        return bajar("https://raw.githubusercontent.com/libretro-thumbnails/${sistema.replace(' ', '_')}/master/$dir/$archivo", destino)
    }

    /**
     * Busca y baja portada y captura de [juego]. Devuelve lo encontrado (o null si no hay nada para este juego).
     * Prueba con el nombre del archivo (No-Intro, el más exacto) y después con el título limpio.
     */
    fun buscar(ctx: Context, juego: Juego, consola: Consola): Medios? {
        val sistema = consola.libretro ?: return null
        val idx = indice(ctx, sistema)
        val claves = listOf(Biblioteca.normalizar(juego.archivo.substringBeforeLast('.')), Biblioteca.normalizar(juego.titulo)).distinct()
        fun encontrar(dir: String): String? = idx[dir]?.let { m -> claves.firstNotNullOfOrNull { m[it] } }
        val dir = carpeta(ctx, consola.id)
        val h = hash(juego.clave)
        var portada: String? = null
        var arte: String? = null
        encontrar("Named_Boxarts")?.let { n ->
            val f = File(dir, "$h-p.png")
            if (f.exists() || bajarLibretro(sistema, "Named_Boxarts", n, f)) portada = f.path
        }
        encontrar("Named_Snaps")?.let { n ->
            val f = File(dir, "$h-a.png")
            if (f.exists() || bajarLibretro(sistema, "Named_Snaps", n, f)) arte = f.path
        }
        return if (portada == null && arte == null) null else Medios(portada, arte)
    }

    /** Borra lo bajado de un juego (para «Volver a buscar su portada»). */
    fun olvidar(ctx: Context, juego: Juego) {
        val dir = carpeta(ctx, juego.consolaId)
        val h = hash(juego.clave)
        File(dir, "$h-p.png").delete()
        File(dir, "$h-a.png").delete()
    }
}
