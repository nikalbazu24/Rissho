package cl.nikalbazu.rissho.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.IOException
import java.text.Normalizer
import java.util.Locale

/**
 * Busca juegos en las carpetas que eligió la persona. Entiende la misma organización que ES-DE y Origami:
 * una carpeta por consola («ROMs/gba», «ROMs/ps2»...), con portadas opcionales en «covers» o «media/covers».
 */
object Biblioteca {
    private val IMAGENES = setOf("png", "jpg", "jpeg", "webp")
    private val CARPETAS_PORTADAS = setOf("covers", "boxart", "box", "images", "imagenes", "portadas")
    private val CARPETAS_IGNORADAS = setOf(
        "media", "manuals", "manual", "manuales", "art", "artwork", "screenshots", "fanart", "videos",
        "wheels", "marquees", "logos", "miximages", "titlescreens", "3dboxes", "backcovers", "physicalmedia",
        "downloaded_media", "metadata", "saves", "save", "bios", "shaders", "cheats", "work", "temp", "tmp", "cache",
    )

    /** Consolas de disco (y Switch) donde mucha gente guarda cada juego en su propia carpeta. */
    private val JUEGO_EN_SUBCARPETA = setOf(
        "ps2", "psx", "psp", "gc", "wii", "dreamcast", "saturn", "segacd", "pcenginecd", "3do",
        "switch", "switch2", "n3ds", "nds", "neogeocd",
    )

    private val ARCHIVOS_RPGMAKER = setOf("game.ini", "game.exe", "mkxp.json")

    fun esCarpetaIgnorada(nombre: String): Boolean {
        val n = nombre.trim().lowercase()
        if (n.isEmpty() || n.startsWith(".")) return true
        return n in CARPETAS_PORTADAS || n in CARPETAS_IGNORADAS || n.startsWith("work-") || n.startsWith("work_")
    }

    private data class Doc(val id: String, val nombre: String, val esCarpeta: Boolean)

    private fun listar(ctx: Context, arbol: Uri, docId: String): List<Doc> {
        val hijos = DocumentsContract.buildChildDocumentsUriUsingTree(arbol, docId)
        val salida = mutableListOf<Doc>()
        ctx.contentResolver.query(
            hijos,
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val nombre = c.getString(1) ?: continue
                salida += Doc(id, nombre, (c.getString(2) ?: "") == Document.MIME_TYPE_DIR)
            }
        } ?: throw IOException("La carpeta no respondió")
        return salida
    }

    private fun listarSeguro(ctx: Context, arbol: Uri, docId: String): List<Doc> =
        try { listar(ctx, arbol, docId) } catch (_: Exception) { emptyList() }

    private fun nombreDe(ctx: Context, arbol: Uri, docId: String): String? = try {
        ctx.contentResolver.query(DocumentsContract.buildDocumentUriUsingTree(arbol, docId), arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (_: Exception) { null }

    private fun juntarImagenes(arbol: Uri, docs: List<Doc>, destino: MutableMap<String, Uri>) {
        for (d in docs) {
            if (d.esCarpeta) continue
            if (d.nombre.substringAfterLast('.', "").lowercase() in IMAGENES) {
                destino.putIfAbsent(d.nombre.substringBeforeLast('.').lowercase(), DocumentsContract.buildDocumentUriUsingTree(arbol, d.id))
            }
        }
    }

    /** Nombre corto de una carpeta para mostrar: "ROMs" o "SD: Juegos". */
    fun nombreCarpeta(uri: Uri): String = try {
        val id = DocumentsContract.getTreeDocumentId(uri)
        val vol = id.substringBefore(':')
        val ruta = id.substringAfter(':', "").ifEmpty { "(raíz)" }
        if (vol.equals("primary", true)) "Memoria interna: $ruta" else "Tarjeta SD: $ruta"
    } catch (_: Exception) {
        uri.lastPathSegment ?: "Carpeta"
    }

    /** Busca juegos en una carpeta elegida. [soloConsola]: buscar solo esa consola (opción «Buscar juegos de nuevo» de una consola). */
    fun escanear(ctx: Context, arbol: Uri, soloConsola: String? = null): List<Juego> {
        val raizId = DocumentsContract.getTreeDocumentId(arbol)
        val raiz = listar(ctx, arbol, raizId)
        val carpetas = raiz.filter { it.esCarpeta }.mapNotNull { d -> Consolas.porCarpeta(d.nombre)?.let { d to it } }.toMutableList()
        // ...o la carpeta elegida ya es de una consola (eligieron «psx» directamente).
        if (carpetas.isEmpty()) {
            val nombreRaiz = nombreDe(ctx, arbol, raizId)
            nombreRaiz?.let { Consolas.porCarpeta(it) }?.let { carpetas += Doc(raizId, nombreRaiz, true) to it }
        }
        val juegos = mutableListOf<Juego>()
        for ((dir, consola) in carpetas) {
            if (soloConsola != null && consola.id != soloConsola) continue
            val hijos = listarSeguro(ctx, arbol, dir.id)
            val portadas = HashMap<String, Uri>()
            juntarImagenes(arbol, hijos, portadas)
            for (sub in hijos) {
                if (!sub.esCarpeta) continue
                val n = sub.nombre.lowercase()
                if (n in CARPETAS_PORTADAS) juntarImagenes(arbol, listarSeguro(ctx, arbol, sub.id), portadas)
                if (n == "media") listarSeguro(ctx, arbol, sub.id).firstOrNull { it.esCarpeta && it.nombre.equals("covers", true) }
                    ?.let { juntarImagenes(arbol, listarSeguro(ctx, arbol, it.id), portadas) }
            }
            juegos += juegosDe(ctx, arbol, hijos, consola, portadas, consola.id in JUEGO_EN_SUBCARPETA, "")
        }
        return sinDuplicados(juegos)
    }

    private fun juegosDe(
        ctx: Context, arbol: Uri, hijos: List<Doc>, consola: Consola, portadas: Map<String, Uri>, profundo: Boolean, prefijo: String,
    ): List<Juego> {
        val juegos = ArrayList<Juego>()
        val referenciadas = pistasReferenciadas(ctx, arbol, hijos, consola)
        for (f in hijos) {
            if (f.esCarpeta) {
                val n = f.nombre.lowercase()
                if (esCarpetaIgnorada(f.nombre)) continue
                if (consola.id == Consolas.RPGMAKER) {
                    rpgMaker(ctx, arbol, f, consola, portadas)?.let { juegos += it }
                    continue
                }
                val conExtension = n.substringAfterLast('.', "").let { it.isNotEmpty() && it in consola.extensiones }
                if (consola.carpetasSonJuegos || conExtension) {
                    juegos += Juego(
                        clave = consola.id + "/" + prefijo + f.nombre, consolaId = consola.id, titulo = limpiarTitulo(f.nombre),
                        archivo = f.nombre, uri = DocumentsContract.buildDocumentUriUsingTree(arbol, f.id), docId = f.id,
                        raiz = arbol, portadaLocal = portadas[n], esCarpeta = true,
                    )
                } else if (profundo) {
                    val dentro = listarSeguro(ctx, arbol, f.id)
                    val propias = HashMap(portadas).apply { juntarImagenes(arbol, dentro, this) }
                    portadas[n]?.let { p -> dentro.filterNot { it.esCarpeta }.forEach { propias.putIfAbsent(it.nombre.substringBeforeLast('.').lowercase(), p) } }
                    juegos += juegosDe(ctx, arbol, dentro, consola, propias, false, prefijo + f.nombre + "/")
                }
                continue
            }
            val ext = f.nombre.substringAfterLast('.', "").lowercase()
            if (f.nombre.startsWith(".") || ext !in consola.extensiones) continue
            // Pistas (.bin/.img) que ya nombra un .cue o .m3u de esta carpeta: el juego es el índice, no cada pista.
            if (f.nombre.lowercase(Locale.ROOT) in referenciadas) continue
            val base = f.nombre.substringBeforeLast('.')
            juegos += Juego(
                clave = consola.id + "/" + prefijo + f.nombre, consolaId = consola.id, titulo = limpiarTitulo(base),
                archivo = f.nombre, uri = DocumentsContract.buildDocumentUriUsingTree(arbol, f.id), docId = f.id,
                raiz = arbol, portadaLocal = portadas[base.lowercase()],
            )
        }
        return juegos
    }

    /** Nombres de archivo que nombra un .cue o .m3u (que sea formato de la consola) dentro de [hijos]. */
    private fun pistasReferenciadas(ctx: Context, arbol: Uri, hijos: List<Doc>, consola: Consola): Set<String> {
        val salida = HashSet<String>()
        for (d in hijos) {
            if (d.esCarpeta) continue
            val ext = d.nombre.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in setOf("cue", "m3u", "gdi") || ext !in consola.extensiones) continue
            val texto = try {
                ctx.contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(arbol, d.id))?.use { s ->
                    val b = s.readBytes()
                    String(if (b.size > 65_536) b.copyOf(65_536) else b, Charsets.UTF_8)
                }
            } catch (_: Exception) { null } ?: continue
            for (linea in texto.lineSequence()) {
                val l = linea.trim()
                val nombre = when {
                    ext == "cue" && l.startsWith("FILE", true) -> Regex("\"([^\"]+)\"").find(l)?.groupValues?.get(1) ?: l.split(Regex("\\s+")).getOrNull(1)
                    ext == "m3u" && l.isNotEmpty() && !l.startsWith("#") -> l
                    ext == "gdi" -> Regex("\"([^\"]+)\"").find(l)?.groupValues?.get(1) ?: l.split(Regex("\\s+")).getOrNull(4)
                    else -> null
                } ?: continue
                salida += nombre.substringAfterLast('/').substringAfterLast('\\').lowercase(Locale.ROOT)
            }
        }
        // Un .cue que nombra un .m3u no se esconde a sí mismo: si un .m3u nombra los .cue, el juego es el .m3u.
        return salida
    }

    /** Fan games de RPG Maker: la carpeta es un juego solo si trae Game.ini (o Game.exe / mkxp.json). */
    private fun rpgMaker(ctx: Context, arbol: Uri, dir: Doc, consola: Consola, portadas: Map<String, Uri>): Juego? {
        val dentro = listarSeguro(ctx, arbol, dir.id)
        if (dentro.none { !it.esCarpeta && it.nombre.lowercase() in ARCHIVOS_RPGMAKER }) return null
        val ini = dentro.firstOrNull { !it.esCarpeta && it.nombre.equals("Game.ini", true) }
        val titulo = ini?.let { tituloIni(ctx, DocumentsContract.buildDocumentUriUsingTree(arbol, it.id)) }
        return Juego(
            clave = consola.id + "/" + dir.nombre, consolaId = consola.id, titulo = titulo ?: limpiarTitulo(dir.nombre),
            archivo = dir.nombre, uri = DocumentsContract.buildDocumentUriUsingTree(arbol, dir.id), docId = dir.id,
            raiz = arbol, portadaLocal = portadas[dir.nombre.lowercase()], esCarpeta = true,
        )
    }

    private fun tituloIni(ctx: Context, uri: Uri): String? = try {
        ctx.contentResolver.openInputStream(uri)?.use { s ->
            val bytes = s.readBytes().let { if (it.size > 16_384) it.copyOf(16_384) else it }
            val texto = String(bytes, Charsets.UTF_8).let { if ('\uFFFD' in it) String(bytes, Charsets.ISO_8859_1) else it }
            texto.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("Title=", true) }
                ?.substringAfter('=')?.trim()?.removePrefix("\uFEFF")?.takeIf { it.isNotEmpty() && it.length <= 80 }
        }
    } catch (_: Exception) { null }

    /** "Leyenda del Bosque (USA) [!]" -> "Leyenda del Bosque". */
    fun limpiarTitulo(base: String): String {
        var t = base
            .replace(Regex("\\s*[\\(\\[\\{][^\\)\\]\\}]*[\\)\\]\\}]"), " ")
            .replace('_', ' ')
            .replace(Regex("(?<=[a-z])(?=[A-Z][a-z])"), " ")
            .replace(Regex("\\b[0-9A-F]{16}\\b"), " ")
            .replace(Regex("\\b[A-Z]{4}[0-9]{5}\\b"), " ")
            .replace(Regex("(?i)\\bv?\\d+(\\.\\d+){1,3}\\b"), " ")
            .replace(Regex("(?i)\\b(nsp|xci|nsz|usa|eur|jpn|pal|ntsc|multi\\d*|update|dlc|rev ?\\d)\\b"), " ")
        if (!t.contains(' ') && t.count { it == '.' } >= 2) t = t.replace('.', ' ')
        t = t.replace(Regex("\\s*-\\s*$"), "").replace(Regex("\\s{2,}"), " ").trim()
        // "Legend of Zelda, The - A Link..." -> "The Legend of Zelda: A Link..."
        val partes = t.split(" - ").toMutableList()
        partes[0] = partes[0].replace(Regex("^(.*), (The|A|An)$")) { "${it.groupValues[2]} ${it.groupValues[1]}" }
        t = partes.joinToString(": ")
        return t.ifEmpty { base }
    }

    /** Para comparar nombres: sin tildes, signos ni mayúsculas ("Pokémon: Edición Rojo" -> "pokemonedicionrojo"). */
    fun normalizar(nombre: String): String {
        var s = nombre.replace(Regex("[\\(\\[][^\\)\\]]*[\\)\\]]"), " ")
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        s = s.lowercase().replace("&", " and ").replace(Regex("\\bthe\\b"), " ")
        s = s.replace(Regex("\\b(ii|iii|iv|vi|vii|viii|ix)\\b")) {
            when (it.value) { "ii" -> "2"; "iii" -> "3"; "iv" -> "4"; "vi" -> "6"; "vii" -> "7"; "viii" -> "8"; else -> "9" }
        }
        return s.replace(Regex("[^a-z0-9]"), "")
    }

    private val NUMERO_DISCO = Regex("""[\(\[ ](Disc|Disk|CD|Disco) ?(\d+)""", RegexOption.IGNORE_CASE)
    private val PREFERENCIA = listOf("m3u", "chd", "rvz", "cue", "iso", "xci", "nsp", "nsz", "cso", "pbp", "zip", "7z")

    /** Si el mismo juego está dos veces (.cue y .chd, USA y Europa), deja uno: el de mejor formato y región. */
    fun sinDuplicados(juegos: List<Juego>): List<Juego> {
        fun region(a: String): Int = when {
            a.contains("(USA", true) || a.contains("(World", true) -> 0
            a.contains("(Europe", true) || a.contains("(Spain", true) -> 1
            a.contains("(Japan", true) -> 3
            else -> 2
        }
        fun formato(j: Juego): Int = if (j.esCarpeta) 0 else PREFERENCIA.indexOf(j.tipo).let { if (it < 0) PREFERENCIA.size else it }
        fun disco(a: String) = NUMERO_DISCO.find(a)?.groupValues?.get(2).orEmpty()
        return juegos.groupBy { j -> j.consolaId + "|" + normalizar(j.titulo).ifEmpty { j.archivo } + "|" + disco(j.archivo) }
            .values.map { g -> g.minWith(compareBy<Juego>({ formato(it) }, { region(it.archivo) }, { it.archivo.length })) }
    }
}
