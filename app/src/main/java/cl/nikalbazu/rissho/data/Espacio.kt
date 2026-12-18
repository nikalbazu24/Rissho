package cl.nikalbazu.rissho.data

import org.json.JSONArray
import org.json.JSONObject

/** Qué es cada pieza del espacio personal. */
enum class TipoPieza(val texto: String) {
    JUEGO("Juego"), SEGUIR("Seguir jugando"), CONSOLA("Consola"), COLECCION("Colección"), CARPETA("Carpeta"),
    IMAGEN("Imagen"), GIF("GIF"), APP("App"), TEXTO("Texto"), RELOJ("Reloj"), FECHA("Fecha"), MUSICA("Música"), DATO("Widget"),
}

/** Las formas que puede tener una pieza (las mismas del boceto). */
enum class Forma(val texto: String) { REDONDEADA("Redondeada"), REDONDA("Redonda"), PILDORA("Píldora"), GOTA("Gota"), HOJA("Hoja"), RECTA("Recta") }

/**
 * Una pieza del espacio: ocupa [w] × [h] casillas desde la columna [c] y la fila [r].
 * [ref] dice a qué apunta: la clave de un juego, el id de una consola o grupo, el paquete de una app, la ruta de una
 * imagen o el dato de un widget («bateria», «horas», «juegos», «racha»).
 */
data class Pieza(
    val id: String,
    val tipo: TipoPieza,
    val c: Int,
    val r: Int,
    val w: Int,
    val h: Int,
    val forma: Forma = Forma.REDONDEADA,
    /** Índice en [Rejilla.COLORES]; -1 = el color propio (el de la consola, por ejemplo). */
    val color: Int = -1,
    val estilo: String? = null,
    val ref: String = "",
    val texto: String = "",
)

/** Una colección (solo juegos) o una carpeta (juegos y apps) del espacio. [cosas]: claves de juegos o «app/paquete». */
data class Grupo(val id: String, val nombre: String, val carpeta: Boolean, val cosas: List<String>)

/** Un espacio personal: sus piezas y su fondo («Puntos», «Foto», «GIF», «Color» o «Mía» con [fondoImagen]). */
data class Espacio(val piezas: List<Pieza>, val fondo: String = "Puntos", val fondoImagen: String? = null)

/** La cuadrícula del espacio: 4 filas y tantas columnas como haga falta (se recorre hacia el lado). */
object Rejilla {
    const val FILAS = 4

    val COLORES = listOf(0xFF2F6BFF, 0xFF1F2A44, 0xFF0F7F72, 0xFFD2381F, 0xFFF2B705, 0xFF5B3FD9, 0xFFD6336C, 0xFFFFFFFF)
    val NOMBRES_COLOR = listOf("Azul", "Noche", "Verde", "Rojo", "Amarillo", "Morado", "Rosado", "Blanco")
    val TAMANOS = listOf(1 to 1, 2 to 1, 3 to 1, 1 to 2, 2 to 2, 3 to 2, 4 to 2, 2 to 3, 3 to 3, 4 to 3, 4 to 4)

    fun cruza(a: Pieza, c: Int, r: Int, w: Int, h: Int) = a.c < c + w && c < a.c + a.w && a.r < r + h && r < a.r + a.h

    fun libre(piezas: List<Pieza>, c: Int, r: Int, w: Int, h: Int): Boolean =
        r >= 0 && c >= 0 && r + h <= FILAS && piezas.none { cruza(it, c, r, w, h) }

    /** El primer hueco donde cabe algo de [w] × [h], buscando columna por columna. */
    fun primerLibre(piezas: List<Pieza>, w: Int, h: Int): Pair<Int, Int> {
        for (c in 0 until 400) for (r in 0..(FILAS - h)) if (libre(piezas, c, r, w, h)) return c to r
        return 0 to 0
    }

    /** Deja [id] donde está y corre a un hueco libre las piezas que quedaron encima de ella. */
    fun acomodar(piezas: List<Pieza>, id: String): List<Pieza> {
        val m0 = piezas.firstOrNull { it.id == id } ?: return piezas
        val m = m0.copy(r = m0.r.coerceIn(0, FILAS - m0.h), c = m0.c.coerceAtLeast(0))
        val fijas = ArrayList<Pieza>()
        val fuera = ArrayList<Pieza>()
        for (p in piezas) when {
            p.id == id -> fijas += m
            cruza(p, m.c, m.r, m.w, m.h) -> fuera += p
            else -> fijas += p
        }
        for (o in fuera) {
            val (c, r) = primerLibre(fijas, o.w, o.h)
            fijas += o.copy(c = c, r = r)
        }
        return fijas
    }

    /** Junta todo hacia la izquierda, sin huecos, respetando el orden. */
    fun juntar(piezas: List<Pieza>): List<Pieza> {
        val salida = ArrayList<Pieza>()
        for (p in piezas.sortedWith(compareBy({ it.c }, { it.r }))) {
            val (c, r) = primerLibre(salida, p.w, p.h)
            salida += p.copy(c = c, r = r)
        }
        return salida
    }

    fun estilos(p: Pieza): List<String>? = when (p.tipo) {
        TipoPieza.RELOJ -> listOf("Digital", "Esfera")
        TipoPieza.DATO -> if (p.ref == "horas") listOf("Número", "Anillo", "Barra", "Barras") else listOf("Número", "Anillo", "Barra")
        else -> null
    }

    fun conColor(p: Pieza) = p.tipo in setOf(TipoPieza.RELOJ, TipoPieza.DATO, TipoPieza.FECHA, TipoPieza.MUSICA, TipoPieza.TEXTO, TipoPieza.CARPETA, TipoPieza.CONSOLA)

    // ---------- Guardar y leer ----------

    fun aJson(e: Espacio): String = JSONObject().apply {
        put("fondo", e.fondo)
        e.fondoImagen?.let { put("fi", it) }
        put("piezas", JSONArray().apply {
            for (p in e.piezas) put(JSONObject().apply {
                put("i", p.id); put("t", p.tipo.name); put("c", p.c); put("r", p.r); put("w", p.w); put("h", p.h)
                put("f", p.forma.name)
                if (p.color >= 0) put("k", p.color)
                p.estilo?.let { put("e", it) }
                if (p.ref.isNotEmpty()) put("ref", p.ref)
                if (p.texto.isNotEmpty()) put("x", p.texto)
            })
        })
    }.toString()

    fun deJson(texto: String): Espacio? = try {
        val o = JSONObject(texto)
        val a = o.getJSONArray("piezas")
        val piezas = (0 until a.length()).mapNotNull { i ->
            val p = a.getJSONObject(i)
            val tipo = runCatching { TipoPieza.valueOf(p.getString("t")) }.getOrNull() ?: return@mapNotNull null
            Pieza(
                id = p.getString("i"), tipo = tipo, c = p.optInt("c"), r = p.optInt("r"), w = p.optInt("w", 1).coerceIn(1, 4),
                h = p.optInt("h", 1).coerceIn(1, FILAS),
                forma = runCatching { Forma.valueOf(p.optString("f", "REDONDEADA")) }.getOrDefault(Forma.REDONDEADA),
                color = p.optInt("k", -1), estilo = p.optString("e", "").takeIf { it.isNotEmpty() },
                ref = p.optString("ref", ""), texto = p.optString("x", ""),
            )
        }
        Espacio(piezas, o.optString("fondo", "Puntos"), o.optString("fi", "").takeIf { it.isNotEmpty() })
    } catch (_: Exception) { null }

    fun gruposAJson(g: List<Grupo>): String = JSONArray().apply {
        for (x in g) put(JSONObject().apply {
            put("i", x.id); put("n", x.nombre); put("k", x.carpeta); put("c", JSONArray(x.cosas))
        })
    }.toString()

    fun gruposDeJson(texto: String): List<Grupo> = try {
        val a = JSONArray(texto)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val c = o.getJSONArray("c")
            Grupo(o.getString("i"), o.getString("n"), o.optBoolean("k"), (0 until c.length()).map { c.getString(it) })
        }
    } catch (_: Exception) { emptyList() }
}
