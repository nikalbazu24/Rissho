package cl.nikalbazu.rissho.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Una imagen encontrada en internet (o incluida en Rissho), con su miniatura y de dónde salió. */
data class ImagenWeb(val url: String, val miniatura: String, val fuente: String, val nombre: String = "")

/** Qué imagen se está cambiando. */
enum class TipoImagen { PORTADA, ARTE, TARJETA }

/** Cuentas y claves gratis de las plataformas de imágenes (opcionales: sin ellas igual hay libretro, Wikipedia y RetroArch). */
data class Claves(
    val sgdb: String = "",
    val igdbId: String = "", val igdbSecreto: String = "",
    val ssUsuario: String = "", val ssClave: String = "", val ssDevId: String = "", val ssDevClave: String = "",
    val rawg: String = "", val tgdb: String = "",
) {
    val conSgdb get() = sgdb.isNotBlank()
    val conIgdb get() = igdbId.isNotBlank() && igdbSecreto.isNotBlank()
    val conSs get() = ssDevId.isNotBlank() && ssDevClave.isNotBlank()
    val conRawg get() = rawg.isNotBlank()
    val conTgdb get() = tgdb.isNotBlank()
}

/**
 * Todas las plataformas de donde Rissho saca imágenes (heredado de Origami):
 * - Sin cuenta: libretro-thumbnails (cajas, capturas y pantallas de título, todas las regiones), Wikipedia,
 *   íconos de RetroArch y las fotos de consolas que trae Rissho.
 * - Con clave gratis: SteamGridDB, ScreenScraper, IGDB (app de Twitch), TheGamesDB y RAWG.
 */
object Fuentes {
    private const val AGENTE = "Rissho/1.0 (frontend para consolas Android; GitHub Nikalbazu24)"
    private const val SGDB = "https://www.steamgriddb.com/api/v2"

    /** Paquetes de íconos de RetroArch: id en retroarch-assets y nombre para mostrar. */
    private val PAQUETES = listOf(
        "systematic" to "Consolas a color", "dot-art" to "Pixel art", "daite" to "Daite", "flatux" to "Controles",
        "retrosystem" to "Controles retro", "automatic" to "Contornos", "monochrome" to "Siluetas",
    )

    fun claves(p: SharedPreferences) = Claves(
        sgdb = p.getString("c_sgdb", "") ?: "", igdbId = p.getString("c_igdbId", "") ?: "", igdbSecreto = p.getString("c_igdbSecreto", "") ?: "",
        ssUsuario = p.getString("c_ssUsuario", "") ?: "", ssClave = p.getString("c_ssClave", "") ?: "",
        ssDevId = p.getString("c_ssDevId", "") ?: "", ssDevClave = p.getString("c_ssDevClave", "") ?: "",
        rawg = p.getString("c_rawg", "") ?: "", tgdb = p.getString("c_tgdb", "") ?: "",
    )

    private fun cod(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun pedir(url: String, metodo: String = "GET", cuerpo: String? = null, cabeceras: Map<String, String> = emptyMap()): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.requestMethod = metodo
        c.setRequestProperty("User-Agent", AGENTE)
        cabeceras.forEach { (k, v) -> c.setRequestProperty(k, v) }
        try {
            if (cuerpo != null) { c.doOutput = true; c.outputStream.use { it.write(cuerpo.toByteArray()) } }
            if (c.responseCode !in 200..299) null else c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    } catch (_: Exception) { null }

    // ---------- libretro (sin cuenta) ----------

    /** Cajas (todas las regiones y versiones del juego) o capturas y pantallas de título. */
    fun libretro(ctx: Context, juego: Juego, consola: Consola, tipo: TipoImagen): List<ImagenWeb> {
        val sistema = consola.libretro ?: return emptyList()
        val claves = listOf(Biblioteca.normalizar(juego.archivo.substringBeforeLast('.')), Biblioteca.normalizar(juego.titulo)).filter { it.length >= 3 }.distinct()
        if (claves.isEmpty()) return emptyList()
        val dirs = if (tipo == TipoImagen.PORTADA) listOf("Named_Boxarts" to "Caja") else listOf("Named_Snaps" to "Captura", "Named_Titles" to "Pantalla de título")
        val salida = ArrayList<ImagenWeb>()
        for ((dir, etiqueta) in dirs) {
            val nombres = Portadas.nombres(ctx, sistema, dir)
            val exactos = nombres.filter { n -> Biblioteca.normalizar(n) in claves }
            val parecidos = nombres.filter { n -> val k = Biblioteca.normalizar(n); n !in exactos && claves.any { k.startsWith(it) } }
            for (n in (exactos + parecidos).take(16)) {
                val u = Portadas.urlLibretro(sistema, dir, n)
                val region = Regex("\\(([^)]*)\\)").find(n)?.groupValues?.get(1)
                salida += ImagenWeb(u, u, "libretro", listOfNotNull(etiqueta, region).joinToString(", "))
            }
        }
        return salida
    }

    // ---------- Wikipedia (sin cuenta) ----------

    /** Busca el artículo y trae sus imágenes. [principal] va primero (en juegos suele ser la caja; en consolas, la foto). */
    fun wikipedia(busqueda: String, extra: Map<String, String>, exigeParecido: String? = null): List<ImagenWeb> {
        for ((idioma, palabra) in extra) {
            val base = "https://$idioma.wikipedia.org/w/api.php"
            val r = pedir("$base?action=query&list=search&format=json&srlimit=3&srsearch=${cod("$busqueda $palabra")}") ?: continue
            val resultados = try { JSONObject(r).getJSONObject("query").getJSONArray("search") } catch (_: Exception) { continue }
            if (resultados.length() == 0) continue
            val buscada = Biblioteca.normalizar(busqueda).take(12)
            var pagina: String? = null
            for (i in 0 until resultados.length()) {
                val t = resultados.getJSONObject(i).getString("title")
                if (Biblioteca.normalizar(t).startsWith(buscada)) { pagina = t; break }
            }
            if (pagina == null) {
                if (exigeParecido != null) continue
                pagina = resultados.getJSONObject(0).getString("title")
            }
            val lista = imagenesDe(idioma, pagina!!)
            if (lista.isNotEmpty()) return lista
        }
        return emptyList()
    }

    private fun imagenesDe(idioma: String, pagina: String): List<ImagenWeb> {
        val base = "https://$idioma.wikipedia.org/w/api.php"
        val salida = ArrayList<ImagenWeb>()
        pedir("$base?action=query&format=json&redirects=1&titles=${cod(pagina)}&prop=pageimages&piprop=original%7Cthumbnail&pithumbsize=600")?.let { pj ->
            try {
                val ps = JSONObject(pj).getJSONObject("query").getJSONObject("pages")
                val o = ps.getJSONObject(ps.keys().next())
                val orig = o.optJSONObject("original")?.optString("source")
                val mini = o.optJSONObject("thumbnail")?.optString("source")
                if (!orig.isNullOrEmpty() && !orig.endsWith(".svg", true)) salida += ImagenWeb(orig, mini ?: orig, "Wikipedia", "Imagen principal")
            } catch (_: Exception) {}
        }
        pedir(
            "$base?action=query&format=json&redirects=1&titles=${cod(pagina)}&generator=images&gimlimit=40" +
                "&prop=imageinfo&iiprop=url%7Cmime%7Csize&iiurlwidth=600",
        )?.let { json ->
            try {
                val paginas = JSONObject(json).optJSONObject("query")?.optJSONObject("pages") ?: return@let
                for (k in paginas.keys()) {
                    val o = paginas.getJSONObject(k)
                    val nombre = o.optString("title").substringAfter(':')
                    val info = o.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                    if (info.optString("mime") !in setOf("image/jpeg", "image/png", "image/webp")) continue
                    if (info.optInt("width") < 240 || info.optInt("height") < 160) continue
                    val n = nombre.lowercase()
                    if (listOf("flag", "bandera", "commons-logo", "symbol", "icon", "question", "wiki", "edit-", "padlock", "portal", "stub").any { it in n }) continue
                    val url = info.optString("url").takeIf { it.isNotEmpty() } ?: continue
                    if (salida.none { it.url == url }) salida += ImagenWeb(url, info.optString("thumburl").ifEmpty { url }, "Wikipedia", nombre.substringBeforeLast('.'))
                }
            } catch (_: Exception) {}
        }
        return salida.take(16)
    }

    fun wikiJuego(titulo: String, exigir: Boolean = false) =
        wikipedia(titulo, linkedMapOf("es" to "videojuego", "en" to "video game"), if (exigir) titulo else null)

    fun wikiConsola(nombre: String) = wikipedia(nombre, linkedMapOf("es" to "consola", "en" to "console"))

    // ---------- RetroArch e incluidas (sin cuenta) ----------

    fun iconosRetroArch(icono: String?): List<ImagenWeb> {
        if (icono == null) return emptyList()
        return PAQUETES.map { (id, nombre) ->
            val u = "https://raw.githubusercontent.com/libretro/retroarch-assets/master/xmb/$id/png/${cod(icono)}.png"
            ImagenWeb(u, u, "RetroArch", nombre)
        }
    }

    /** Fotos de consolas que vienen dentro de Rissho (las mismas de Origami). */
    fun fotoIncluida(ctx: Context, id: String): ImagenWeb? = try {
        ctx.assets.open("consolas/$id.webp").close()
        val u = "file:///android_asset/consolas/$id.webp"
        ImagenWeb(u, u, "Rissho", "Foto incluida")
    } catch (_: Exception) { null }

    // ---------- SteamGridDB (clave gratis en steamgriddb.com) ----------

    private fun sgdbTexto(ruta: String, clave: String) = pedir("$SGDB$ruta", cabeceras = mapOf("Authorization" to "Bearer ${clave.trim()}"))

    private fun idSgdb(nombre: String, clave: String): Int? = try {
        val d = JSONObject(sgdbTexto("/search/autocomplete/${cod(nombre)}", clave) ?: return null).optJSONArray("data") ?: return null
        if (d.length() == 0) null else d.getJSONObject(0).getInt("id")
    } catch (_: Exception) { null }

    private fun urlsSgdb(ruta: String, clave: String, etiqueta: String, max: Int = 24): List<ImagenWeb> = try {
        val d = JSONObject(sgdbTexto(ruta, clave) ?: return emptyList()).optJSONArray("data") ?: return emptyList()
        (0 until minOf(d.length(), max)).mapNotNull {
            val o = d.getJSONObject(it)
            val u = o.optString("url").takeIf { x -> x.isNotEmpty() } ?: return@mapNotNull null
            ImagenWeb(u, o.optString("thumb").ifEmpty { u }, "SteamGridDB", etiqueta)
        }
    } catch (_: Exception) { emptyList() }

    fun sgdb(clave: String, nombre: String, tipo: TipoImagen): List<ImagenWeb> {
        val id = idSgdb(nombre, clave) ?: return emptyList()
        return when (tipo) {
            TipoImagen.PORTADA -> urlsSgdb("/grids/game/$id?dimensions=600x900,342x482,660x930,512x512,1024x1024", clave, "Portada", 36)
            TipoImagen.ARTE -> urlsSgdb("/heroes/game/$id", clave, "Arte grande")
            TipoImagen.TARJETA -> urlsSgdb("/icons/game/$id", clave, "Ícono") + urlsSgdb("/grids/game/$id?dimensions=512x512,1024x1024", clave, "Cuadrada", 12) +
                urlsSgdb("/logos/game/$id", clave, "Logo", 12)
        }
    }

    fun probarSgdb(clave: String) = sgdbTexto("/search/autocomplete/mario", clave)?.contains("\"success\":true") == true

    // ---------- IGDB (app gratis de Twitch) ----------

    private val PLATAFORMA_IGDB = mapOf(
        "snes" to 19, "sfc" to 19, "nes" to 18, "famicom" to 18, "n64" to 4, "gc" to 21, "wii" to 5, "wiiu" to 41, "switch" to 130,
        "gb" to 33, "gbc" to 22, "gba" to 24, "nds" to 20, "n3ds" to 37, "psx" to 7, "ps2" to 8, "ps3" to 9, "ps4" to 48, "psp" to 38,
        "psvita" to 46, "genesis" to 29, "megadrive" to 29, "mastersystem" to 64, "gamegear" to 35, "saturn" to 32, "dreamcast" to 23,
        "segacd" to 78, "sega32x" to 30, "pcengine" to 86, "tg16" to 86, "neogeo" to 80, "arcade" to 52, "mame" to 52, "xbox" to 11,
        "xbox360" to 12, "atari2600" to 59, "virtualboy" to 87, "ngp" to 119, "ngpc" to 120, "wonderswan" to 57, "wonderswancolor" to 123,
    )
    private var tokenIgdb: String? = null
    private var venceIgdb = 0L

    @Synchronized
    private fun token(c: Claves): String? {
        if (tokenIgdb != null && System.currentTimeMillis() < venceIgdb) return tokenIgdb
        val r = pedir("https://id.twitch.tv/oauth2/token?client_id=${cod(c.igdbId.trim())}&client_secret=${cod(c.igdbSecreto.trim())}&grant_type=client_credentials", "POST", "") ?: return null
        return try {
            val o = JSONObject(r)
            tokenIgdb = o.getString("access_token")
            venceIgdb = System.currentTimeMillis() + (o.optLong("expires_in", 3600) - 120) * 1000
            tokenIgdb
        } catch (_: Exception) { null }
    }

    private fun imgIgdb(id: String, tam: String) = "https://images.igdb.com/igdb/image/upload/$tam/$id.jpg"

    fun igdb(c: Claves, titulo: String, consola: String, tipo: TipoImagen): List<ImagenWeb> {
        val t = token(c) ?: return emptyList()
        val cab = mapOf("Client-ID" to c.igdbId.trim(), "Authorization" to "Bearer $t", "Accept" to "application/json")
        val campos = "fields name,cover.image_id,artworks.image_id,screenshots.image_id;"
        val buscado = titulo.replace("\"", "")
        val r = (PLATAFORMA_IGDB[consola]?.let { pedir("https://api.igdb.com/v4/games", "POST", "search \"$buscado\"; $campos where platforms = ($it); limit 3;", cab) }
            ?.takeIf { it.trim() != "[]" } ?: pedir("https://api.igdb.com/v4/games", "POST", "search \"$buscado\"; $campos limit 3;", cab)) ?: return emptyList()
        return try {
            val a = JSONArray(r)
            val salida = ArrayList<ImagenWeb>()
            for (i in 0 until a.length()) {
                val g = a.getJSONObject(i)
                if (tipo == TipoImagen.ARTE) {
                    for (clave in listOf("artworks", "screenshots")) g.optJSONArray(clave)?.let { l ->
                        for (k in 0 until minOf(l.length(), 6)) l.getJSONObject(k).optString("image_id").takeIf { it.isNotBlank() }?.let {
                            salida += ImagenWeb(imgIgdb(it, "t_1080p"), imgIgdb(it, "t_screenshot_med"), "IGDB", if (clave == "artworks") "Arte" else "Captura")
                        }
                    }
                } else g.optJSONObject("cover")?.optString("image_id")?.takeIf { it.isNotBlank() }?.let {
                    salida += ImagenWeb(imgIgdb(it, "t_cover_big_2x"), imgIgdb(it, "t_cover_big"), "IGDB", g.optString("name"))
                }
            }
            salida
        } catch (_: Exception) { emptyList() }
    }

    // ---------- ScreenScraper (cuenta de screenscraper.fr + credenciales de desarrollador) ----------

    private val SISTEMA_SS = mapOf(
        "megadrive" to 1, "genesis" to 1, "mastersystem" to 2, "nes" to 3, "famicom" to 3, "snes" to 4, "sfc" to 4, "gb" to 9, "gbc" to 10,
        "gba" to 12, "gc" to 13, "n64" to 14, "nds" to 15, "wii" to 16, "n3ds" to 17, "wiiu" to 18, "sega32x" to 19, "segacd" to 20,
        "gamegear" to 21, "saturn" to 22, "dreamcast" to 23, "atari2600" to 26, "pcengine" to 31, "tg16" to 31, "xbox" to 32, "xbox360" to 33,
        "psx" to 57, "ps2" to 58, "ps3" to 59, "psp" to 61, "psvita" to 62, "mame" to 75, "arcade" to 75, "neogeo" to 142, "switch" to 225,
        "ngp" to 25, "ngpc" to 82, "wonderswan" to 45, "wonderswancolor" to 46, "virtualboy" to 11, "atari7800" to 41, "atarilynx" to 28,
    )

    fun screenscraper(c: Claves, titulo: String, archivo: String, consola: String, tipo: TipoImagen): List<ImagenWeb> {
        val base = "devid=${cod(c.ssDevId.trim())}&devpassword=${cod(c.ssDevClave.trim())}&softname=Rissho&output=json" +
            (if (c.ssUsuario.isNotBlank()) "&ssid=${cod(c.ssUsuario.trim())}&sspassword=${cod(c.ssClave.trim())}" else "")
        val sistema = SISTEMA_SS[consola]?.let { "&systemeid=$it" } ?: ""
        val jeu = pedir("https://api.screenscraper.fr/api2/jeuInfos.php?$base$sistema&romtype=rom&romnom=${cod(archivo)}")
            ?.let { try { JSONObject(it).getJSONObject("response").getJSONObject("jeu") } catch (_: Exception) { null } }
            ?: pedir("https://api.screenscraper.fr/api2/jeuRecherche.php?$base$sistema&recherche=${cod(titulo)}")
                ?.let { try { JSONObject(it).getJSONObject("response").getJSONArray("jeux").optJSONObject(0) } catch (_: Exception) { null } }
            ?: return emptyList()
        val medias = jeu.optJSONArray("medias") ?: return emptyList()
        val orden = listOf("wor", "us", "ss", "eu", "jp")
        val tipos = when (tipo) {
            TipoImagen.PORTADA -> setOf("box-2D", "box-3D", "mixrbv1", "mixrbv2")
            TipoImagen.ARTE -> setOf("fanart", "ss", "sstitle")
            TipoImagen.TARJETA -> setOf("wheel-hd", "wheel", "box-2D")
        }
        return (0 until medias.length()).map { medias.getJSONObject(it) }
            .filter { it.optString("type") in tipos && it.optString("url").isNotBlank() }
            .sortedBy { orden.indexOf(it.optString("region")).let { p -> if (p < 0) 9 else p } }
            .map { ImagenWeb(it.getString("url"), it.getString("url"), "ScreenScraper", "${it.optString("type")} ${it.optString("region").uppercase()}".trim()) }
            .take(12)
    }

    // ---------- RAWG (clave gratis en rawg.io/apidocs) ----------

    fun rawg(c: Claves, titulo: String): List<ImagenWeb> {
        val r = pedir("https://api.rawg.io/api/games?key=${cod(c.rawg.trim())}&search=${cod(titulo)}&page_size=3") ?: return emptyList()
        return try {
            val l = JSONObject(r).getJSONArray("results")
            val salida = ArrayList<ImagenWeb>()
            for (i in 0 until l.length()) {
                val g = l.getJSONObject(i)
                g.optString("background_image").takeIf { it.isNotBlank() && it != "null" }?.let { salida += ImagenWeb(it, it, "RAWG", g.optString("name")) }
                g.optJSONArray("short_screenshots")?.let { s ->
                    for (k in 0 until minOf(s.length(), 5)) s.getJSONObject(k).optString("image").takeIf { it.isNotBlank() }?.let { salida += ImagenWeb(it, it, "RAWG", "Captura") }
                }
            }
            salida.distinctBy { it.url }
        } catch (_: Exception) { emptyList() }
    }

    // ---------- TheGamesDB (clave pedida en su foro) ----------

    fun tgdb(c: Claves, titulo: String, tipo: TipoImagen): List<ImagenWeb> {
        val k = cod(c.tgdb.trim())
        val r = pedir("https://api.thegamesdb.net/v1.1/Games/ByGameName?apikey=$k&name=${cod(titulo)}&include=boxart") ?: return emptyList()
        return try {
            val o = JSONObject(r)
            val juegos = o.getJSONObject("data").getJSONArray("games")
            if (juegos.length() == 0) return emptyList()
            val id = juegos.getJSONObject(0).getInt("id")
            val salida = ArrayList<ImagenWeb>()
            if (tipo != TipoImagen.ARTE) o.optJSONObject("include")?.optJSONObject("boxart")?.let { b ->
                val base = b.getJSONObject("base_url").getString("original")
                b.optJSONObject("data")?.optJSONArray("$id")?.let { l ->
                    for (i in 0 until l.length()) l.getJSONObject(i).takeIf { it.optString("side") == "front" }?.let {
                        salida += ImagenWeb(base + it.getString("filename"), base + it.getString("filename"), "TheGamesDB", "Caja")
                    }
                }
            }
            pedir("https://api.thegamesdb.net/v1/Games/Images?apikey=$k&games_id=$id&filter%5Btype%5D=fanart,clearlogo,screenshot")?.let { s ->
                val d = JSONObject(s).getJSONObject("data")
                val base = d.getJSONObject("base_url").getString("original")
                d.getJSONObject("images").optJSONArray("$id")?.let { l ->
                    for (i in 0 until l.length()) {
                        val im = l.getJSONObject(i)
                        val u = base + im.getString("filename")
                        val t = im.optString("type")
                        val sirve = when (tipo) { TipoImagen.ARTE -> t != "clearlogo"; TipoImagen.TARJETA -> t == "clearlogo"; TipoImagen.PORTADA -> false }
                        if (sirve) salida += ImagenWeb(u, u, "TheGamesDB", if (t == "fanart") "Arte" else if (t == "clearlogo") "Logo" else "Captura")
                    }
                }
            }
            salida
        } catch (_: Exception) { emptyList() }
    }

    // ---------- Todo junto ----------

    /** Una búsqueda en una plataforma (corren todas a la vez y las imágenes van apareciendo). */
    data class Busqueda(val nombre: String, val correr: () -> List<ImagenWeb>)

    fun paraJuego(ctx: Context, juego: Juego, consola: Consola, tipo: TipoImagen, titulo: String, c: Claves): List<Busqueda> = listOfNotNull(
        Busqueda("libretro") { libretro(ctx, juego, consola, tipo) },
        if (c.conSgdb) Busqueda("SteamGridDB") { sgdb(c.sgdb, titulo, tipo) } else null,
        if (c.conSs) Busqueda("ScreenScraper") { screenscraper(c, titulo, juego.archivo, consola.id, tipo) } else null,
        if (c.conIgdb) Busqueda("IGDB") { igdb(c, titulo, consola.id, tipo) } else null,
        if (c.conTgdb) Busqueda("TheGamesDB") { tgdb(c, titulo, tipo) } else null,
        if (c.conRawg && tipo == TipoImagen.ARTE) Busqueda("RAWG") { rawg(c, titulo) } else null,
        Busqueda("Wikipedia") {
            val w = wikiJuego(titulo)
            if (tipo == TipoImagen.PORTADA) w else w.filter { it.nombre != "Imagen principal" }
        },
    )

    /** Para la tarjeta de una consola (o de Recientes, Favoritos, Apps): íconos, fotos y logos. */
    fun paraTarjeta(ctx: Context, id: String, nombre: String, consola: Consola?, c: Claves): List<Busqueda> {
        val generico = mapOf("recientes" to "history", "favoritos" to "favorites", "vacia" to "add", "apps" to "settings")[id]
        return listOfNotNull(
            Busqueda("Rissho") { listOfNotNull(fotoIncluida(ctx, id)) },
            Busqueda("RetroArch") { iconosRetroArch(consola?.icono ?: generico) },
            if (c.conSgdb && consola != null) Busqueda("SteamGridDB") { sgdb(c.sgdb, nombre, TipoImagen.TARJETA) } else null,
            if (consola != null) Busqueda("Wikipedia") { wikiConsola(nombre) } else null,
        )
    }

    /**
     * Para la descarga automática cuando libretro no tiene la caja: la primera portada de las plataformas con cuenta
     * y, si no, la imagen principal de Wikipedia (solo si el artículo se llama como el juego).
     */
    fun portadaDeRespaldo(juego: Juego, consola: Consola, c: Claves): ImagenWeb? {
        val t = juego.titulo
        if (c.conSgdb) sgdb(c.sgdb, t, TipoImagen.PORTADA).firstOrNull()?.let { return it }
        if (c.conSs) screenscraper(c, t, juego.archivo, consola.id, TipoImagen.PORTADA).firstOrNull()?.let { return it }
        if (c.conIgdb) igdb(c, t, consola.id, TipoImagen.PORTADA).firstOrNull()?.let { return it }
        if (c.conTgdb) tgdb(c, t, TipoImagen.PORTADA).firstOrNull()?.let { return it }
        return wikiJuego(t, exigir = true).firstOrNull { it.nombre == "Imagen principal" }
    }

    /** Guarda una imagen (de internet, de Rissho o de tus archivos) en [destino]. */
    fun guardar(ctx: Context, url: String, destino: File): Boolean {
        destino.parentFile?.mkdirs()
        val tmp = File(destino.path + ".tmp")
        return try {
            when {
                url.startsWith("file:///android_asset/") -> ctx.assets.open(url.removePrefix("file:///android_asset/")).use { i -> tmp.outputStream().use { i.copyTo(it) } }
                url.startsWith("content:") -> ctx.contentResolver.openInputStream(Uri.parse(url))?.use { i -> tmp.outputStream().use { i.copyTo(it) } } ?: return false
                else -> if (!Portadas.bajar(url, tmp)) return false
            }
            tmp.length() > 200 && tmp.renameTo(destino)
        } catch (_: Exception) {
            tmp.delete()
            false
        }
    }
}
