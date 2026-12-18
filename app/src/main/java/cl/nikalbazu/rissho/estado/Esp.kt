package cl.nikalbazu.rissho.estado

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cl.nikalbazu.rissho.audio.Musica
import cl.nikalbazu.rissho.audio.Sonidos
import cl.nikalbazu.rissho.audio.Sonidos.S
import cl.nikalbazu.rissho.data.Consolas
import cl.nikalbazu.rissho.data.Espacio
import cl.nikalbazu.rissho.data.Forma
import cl.nikalbazu.rissho.data.Fuentes
import cl.nikalbazu.rissho.data.Grupo
import cl.nikalbazu.rissho.data.Juego
import cl.nikalbazu.rissho.data.Pieza
import cl.nikalbazu.rissho.data.Rejilla
import cl.nikalbazu.rissho.data.TipoPieza
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToInt

/** Qué página se ve: el espacio de la izquierda, el inicio o el espacio de la derecha. */
enum class Pagina { IZQ, INICIO, DER }

data class Arrastre(val id: String, val dx: Float, val dy: Float)
data class Catalogo(val tab: Int = 0, val sel: Int = 0)
data class Creador(val dato: Int = 1, val estilo: Int = 1, val color: Int = 0, val tam: Int = 2, val forma: Int = 0, val sel: Int = 0)
data class Abierto(val id: String, val sel: Int = 0)

/** Cómo se muestra algo del catálogo. */
sealed interface Muestra {
    data class DeItem(val item: Item) : Muestra
    data class DeConsola(val id: String) : Muestra
    data class DeIcono(val trazo: String, val color: Long) : Muestra
    data class DeImagen(val modelo: Any) : Muestra
}

data class Ofrecido(val nombre: String, val muestra: Muestra, val hacer: () -> Unit)

/** Lo que muestra un widget de datos. [barras]: horas por día de los últimos 7 días, con sus letras en [dias]. */
data class Valor(val nombre: String, val etiqueta: String, val texto: String, val pct: Float, val icono: String,
                 val barras: List<Float>? = null, val dias: List<String> = emptyList())

/**
 * El espacio personal: páginas a la izquierda y a la derecha del inicio, con piezas de todo tipo que se agrandan,
 * cambian de forma y se mueven. Toda la lógica está aquí; `ui/EspacioVista.kt` solo dibuja.
 */
object Esp {
    const val C = 128
    const val G = 16
    const val PASO = C + G
    const val X0 = 64
    const val Y0 = 112
    const val AGREGAR = "+agregar"
    const val ASSET = "file:///android_asset/espacio/"
    val TABS = listOf("Juegos", "Consolas", "Colecciones", "Carpetas", "Imágenes y GIF", "Widgets", "Apps", "Texto")
    val FONDOS = listOf("Puntos", "Foto", "GIF", "Color")
    val DATOS_CREADOR = listOf("hora" to "Hora", "bateria" to "Batería", "horas" to "Horas jugadas", "juegos" to "Tus juegos", "racha" to "Racha")
    val TAMANOS_CREADOR = listOf(1 to 1, 2 to 1, 2 to 2, 3 to 2)

    object Trazo {
        const val MAS = "M12 5v14M5 12h14"
        const val CARPETA = "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"
        const val NOTA = "M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"
        const val BATERIA = "M3 8h15v8H3zM21 11v2"
        const val RELOJ = "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2"
        const val MANDO = "M6 11h4M8 9v4M15 12h.01M18 10h.01M17.3 5H6.7a4 4 0 0 0-3.9 3.2L2 14a3 3 0 0 0 5.3 2.4L9 14h6l1.7 2.4A3 3 0 0 0 22 14l-.8-5.8A4 4 0 0 0 17.3 5z"
        const val LLAMA = "M12 22c4 0 7-3 7-7 0-4-3-6-4-9-1 3-3 4-4 4 0-2 0-4-2-6-1 4-4 6-4 11 0 4 3 7 7 7z"
        const val IMAGEN = "M4 5h16v14H4zM4 15l5-5 5 5 2-2 4 4M15 9h.01"
        const val ESTRELLA = "M12 3l2 6 6 2-6 2-2 6-2-6-6-2 6-2z"
        const val TEXTO = "M5 6h14M5 12h10M5 18h12"
        const val CALENDARIO = "M4 6h16v14H4zM4 10h16M8 3v4M16 3v4"
        const val JUGAR = "M8 5l11 7-11 7z"
        const val TAMANO = "M14 20h6v-6M20 20l-7-7M10 4H4v6M4 4l7 7"
    }

    var pagina by mutableStateOf(Pagina.INICIO)
    var dosLados by mutableStateOf(false)
    var espacios by mutableStateOf<Map<String, Espacio>>(emptyMap())
    var grupos by mutableStateOf<List<Grupo>>(emptyList())
    var foco by mutableStateOf<Map<String, String>>(emptyMap())
    var desde by mutableStateOf<Map<String, Int>>(emptyMap())
    /** Modo edición: todas las piezas tiemblan. [tomada]: la pieza que se mueve con las flechas. */
    var edicion by mutableStateOf(false)
    var tomada by mutableStateOf<String?>(null)
    var arrastre by mutableStateOf<Arrastre?>(null)
    var catalogo by mutableStateOf<Catalogo?>(null)
    var creador by mutableStateOf<Creador?>(null)
    var abierto by mutableStateOf<Abierto?>(null)
    var verImagen by mutableStateOf<String?>(null)
    var bateria by mutableStateOf<Int?>(null)
    /** Columnas que caben en la pantalla (las pone la interfaz según el ancho). */
    var columnas = 8
    var anchoPantalla = 1280f

    private var ignorarToque = false
    private var contador = 0

    private val app get() = Rissho.app

    // ---------- Guardar y leer ----------

    class Leido(val grupos: List<Grupo>, val espacios: Map<String, Espacio>, val dos: Boolean)

    /** Se llama en segundo plano al abrir Rissho. */
    fun leer(): Leido {
        val a = Rissho.almacen
        val g = a.leerTexto("grupos.json")?.let(Rejilla::gruposDeJson) ?: emptyList()
        val e = listOf("A", "B").mapNotNull { k -> a.leerTexto("espacio_$k.json")?.let(Rejilla::deJson)?.let { k to it } }.toMap()
        return Leido(g, e, a.prefs.getBoolean("dosLados", false))
    }

    fun poner(l: Leido) { grupos = l.grupos; espacios = l.espacios; dosLados = l.dos }

    private fun guardar(k: String) {
        val e = espacios[k] ?: return
        Rissho.alcance.launch(Dispatchers.IO) { Rissho.almacen.escribirTexto("espacio_$k.json", Rejilla.aJson(e)) }
    }

    private fun guardarGrupos() {
        val g = grupos
        Rissho.alcance.launch(Dispatchers.IO) { Rissho.almacen.escribirTexto("grupos.json", Rejilla.gruposAJson(g)) }
    }

    private fun nuevoId(p: String) = p + System.currentTimeMillis().toString(36) + (contador++).toString(36)

    fun clave(p: Pagina) = if (p == Pagina.IZQ || !dosLados) "A" else "B"
    val actual: String? get() = if (pagina == Pagina.INICIO) null else clave(pagina)
    fun nombreEspacio(k: String) = if (k == "B") "Rincón tranquilo" else "Mi espacio"

    fun espacio(k: String): Espacio = espacios[k] ?: Espacio(emptyList())
    fun pieza(k: String, id: String): Pieza? = espacio(k).piezas.firstOrNull { it.id == id }
    private fun cambiarEspacio(k: String, e: Espacio) { espacios = espacios + (k to e); guardar(k) }

    /** Si todavía no existe el espacio, lo arma con piezas de demostración hechas con tus juegos y apps. */
    fun asegurar(k: String) { if (espacios[k] == null) cambiarEspacio(k, demo(k)) }

    val hayPanel get() = catalogo != null || creador != null || abierto != null || verImagen != null

    // ---------- Páginas ----------

    fun ir(p: Pagina) {
        if (pagina == p) return
        if (p != Pagina.INICIO) asegurar(clave(p))
        if (edicion) { edicion = false; tomada = null; arrastre = null }
        pagina = p
        Sonidos.tocar(if (p == Pagina.INICIO) S.VOLVER else S.ABRIR)
    }

    /** Un deslizamiento del dedo de [dx] (positivo = hacia la derecha). */
    fun deslizar(dx: Float) {
        if (kotlin.math.abs(dx) < 90f || arrastre != null || hayPanel || Rissho.menus.isNotEmpty()) return
        val k = actual
        if (k == null) { ir(if (dx > 0) Pagina.IZQ else Pagina.DER); return }
        val d = desdeDe(k)
        val mx = maxDesde(k)
        if (dx < 0) { if (d < mx) desplazar(k, 4) else if (pagina == Pagina.IZQ) ir(Pagina.INICIO) }
        else { if (d > 0) desplazar(k, -4) else if (pagina == Pagina.DER) ir(Pagina.INICIO) }
    }

    fun desdeDe(k: String) = desde[k] ?: 0
    fun hueco(k: String) = Rejilla.primerLibre(espacio(k).piezas, 1, 1)
    fun maxDesde(k: String): Int {
        val e = espacio(k)
        val m = max(e.piezas.maxOfOrNull { it.c + it.w } ?: 0, hueco(k).first + 1)
        return max(0, m - columnas)
    }

    private fun desplazar(k: String, d: Int) {
        val n = (desdeDe(k) + d).coerceIn(0, maxDesde(k))
        if (n != desdeDe(k)) { desde = desde + (k to n); Sonidos.tocar(S.MOVER) }
    }

    fun focoDe(k: String): String {
        val f = foco[k]
        if (f == AGREGAR) return f
        val e = espacio(k)
        return if (f != null && e.piezas.any { it.id == f }) f else e.piezas.firstOrNull()?.id ?: AGREGAR
    }

    private fun ponerFoco(k: String, id: String) {
        val (c, w) = if (id == AGREGAR) hueco(k).first to 1 else pieza(k, id)?.let { it.c to it.w } ?: (0 to 1)
        var d = desdeDe(k)
        if (c < d) d = c
        if (c + w > d + columnas) d = c + w - columnas
        foco = foco + (k to id)
        desde = desde + (k to max(0, d))
    }

    /** Mueve el cursor a la pieza más cercana en esa dirección. */
    private fun mover(k: String, b: Boton) {
        data class N(val id: String, val c: Int, val r: Int, val w: Int, val h: Int)
        val e = espacio(k)
        val (hc, hr) = hueco(k)
        val nodos = e.piezas.map { N(it.id, it.c, it.r, it.w, it.h) } + N(AGREGAR, hc, hr, 1, 1)
        val cur = nodos.firstOrNull { it.id == focoDe(k) } ?: nodos.first()
        var mejor: N? = null
        var puntos = Float.MAX_VALUE
        for (n in nodos) {
            if (n.id == cur.id) continue
            val lado = { a1: Int, a2: Int, b1: Int, b2: Int -> max(0, max(b1 - (a1 + a2 - 1), a1 - (b1 + b2 - 1))) }
            val (d, p) = when (b) {
                Boton.DER -> if (n.c < cur.c + cur.w) continue else (n.c - (cur.c + cur.w)) to lado(cur.r, cur.h, n.r, n.h)
                Boton.IZQ -> if (n.c + n.w > cur.c) continue else (cur.c - (n.c + n.w)) to lado(cur.r, cur.h, n.r, n.h)
                Boton.ABAJO -> if (n.r < cur.r + cur.h) continue else (n.r - (cur.r + cur.h)) to lado(cur.c, cur.w, n.c, n.w)
                Boton.ARRIBA -> if (n.r + n.h > cur.r) continue else (cur.r - (n.r + n.h)) to lado(cur.c, cur.w, n.c, n.w)
                else -> continue
            }
            val centro = if (b == Boton.ARRIBA || b == Boton.ABAJO) kotlin.math.abs((n.c + n.w / 2f) - (cur.c + cur.w / 2f))
            else kotlin.math.abs((n.r + n.h / 2f) - (cur.r + cur.h / 2f))
            val s = d + p * 3f + centro * 0.1f
            if (s < puntos) { puntos = s; mejor = n }
        }
        mejor?.let { ponerFoco(k, it.id); Sonidos.tocar(S.FILA) }
    }

    /** Cambia una pieza y corre las que queden encima de ella. */
    fun cambiar(k: String, id: String, f: (Pieza) -> Pieza) {
        val e = espacio(k)
        cambiarEspacio(k, e.copy(piezas = Rejilla.acomodar(e.piezas.map { if (it.id == id) f(it) else it }, id)))
        ponerFoco(k, id)
    }

    // ---------- Botones ----------

    /** Devuelve true si el espacio se encargó del botón. */
    fun boton(b: Boton): Boolean {
        if (verImagen != null) { if (b == Boton.A || b == Boton.B || b == Boton.X) { verImagen = null; Sonidos.tocar(S.VOLVER) }; return true }
        creador?.let { manejarCreador(it, b); return true }
        catalogo?.let { manejarCatalogo(it, b); return true }
        abierto?.let { manejarAbierto(it, b); return true }
        val k = actual
        if (k == null) {
            return when (b) {
                Boton.ZL -> { ir(Pagina.IZQ); true }
                Boton.ZR -> { ir(Pagina.DER); true }
                else -> false
            }
        }
        enEspacio(k, b)
        return true
    }

    private fun enEspacio(k: String, b: Boton) {
        val t = tomada
        if (t != null) {
            val p = pieza(k, t) ?: run { tomada = null; return }
            when (b) {
                Boton.IZQ, Boton.DER, Boton.ARRIBA, Boton.ABAJO -> {
                    val nc = (p.c + when (b) { Boton.IZQ -> -1; Boton.DER -> 1; else -> 0 }).coerceAtLeast(0)
                    val nr = (p.r + when (b) { Boton.ARRIBA -> -1; Boton.ABAJO -> 1; else -> 0 }).coerceIn(0, Rejilla.FILAS - p.h)
                    if (nc != p.c || nr != p.r) { cambiar(k, t) { it.copy(c = nc, r = nr) }; vibrar(10); Sonidos.tocar(S.FILA) }
                }
                Boton.A, Boton.B -> { tomada = null; vibrar(25); Sonidos.tocar(S.CAMBIO) }
                Boton.X -> Rissho.abrirMenu(menuPieza(k, t))
                else -> Unit
            }
            return
        }
        val f = focoDe(k)
        when (b) {
            Boton.IZQ, Boton.DER, Boton.ARRIBA, Boton.ABAJO -> mover(k, b)
            Boton.A -> if (edicion && f != AGREGAR) { tomada = f; vibrar(25); Sonidos.tocar(S.ABRIR) } else abrirPieza(k, f)
            Boton.X -> Rissho.abrirMenu(menuPieza(k, f))
            Boton.B -> if (edicion) terminarEdicion() else ir(Pagina.INICIO)
            Boton.Y -> { Rissho.temaRapido = !Rissho.esNoche; Sonidos.tocar(S.CAMBIO) }
            Boton.ZL -> if (pagina == Pagina.DER) ir(Pagina.INICIO)
            Boton.ZR -> if (pagina == Pagina.IZQ) ir(Pagina.INICIO)
            Boton.L -> desplazar(k, -4)
            Boton.R -> desplazar(k, 4)
            Boton.START -> Rissho.abrirAjustes()
            Boton.SELECT -> Rissho.abrirBuscar()
        }
    }

    // ---------- Modo edición ----------

    fun empezarEdicion(k: String, id: String?, tomar: Boolean) {
        if (!edicion) { edicion = true; vibrar(45); Sonidos.tocar(S.CAMBIO) }
        if (id != null && id != AGREGAR) { ponerFoco(k, id); if (tomar) tomada = id }
        if (tomar) Rissho.avisar("Modo edición: muévela con las flechas y suéltala con A. B para terminar.", sonido = false)
    }

    fun terminarEdicion() {
        edicion = false; tomada = null; arrastre = null
        vibrar(20); Sonidos.tocar(S.VOLVER)
    }

    /** Vibración corta del equipo (si tiene motor de vibración). */
    fun vibrar(ms: Long) {
        try {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) app.getSystemService(VibratorManager::class.java)?.defaultVibrator
            else @Suppress("DEPRECATION") app.getSystemService(Vibrator::class.java)
            if (v?.hasVibrator() == true) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {}
    }

    // ---------- Con el dedo ----------

    fun tocar(k: String, id: String) {
        if (ignorarToque) { ignorarToque = false; return }
        if (actual != k || hayPanel) return
        if (focoDe(k) == id && !edicion) abrirPieza(k, id)
        else if (edicion && id == AGREGAR) abrirCatalogo()
        else { ponerFoco(k, id); Sonidos.tocar(S.FILA) }
    }

    fun empezarArrastre(k: String, id: String) {
        if (actual != k || hayPanel || id == AGREGAR) return
        empezarEdicion(k, id, false)
        arrastre = Arrastre(id, 0f, 0f)
        ignorarToque = true
    }

    fun arrastrar(dx: Float, dy: Float) { arrastre = arrastre?.let { it.copy(dx = it.dx + dx, dy = it.dy + dy) } }

    fun soltar(k: String) {
        val a = arrastre ?: return
        arrastre = null
        val p = pieza(k, a.id) ?: return
        val c = (p.c + a.dx / PASO).roundToInt().coerceAtLeast(0)
        val r = (p.r + a.dy / PASO).roundToInt().coerceIn(0, Rejilla.FILAS - p.h)
        cambiar(k, a.id) { it.copy(c = c, r = r) }
        vibrar(25)
        Sonidos.tocar(S.CAMBIO)
    }

    private var base: Pair<Int, Int>? = null
    private var acumX = 0f
    private var acumY = 0f

    fun empezarTamano(k: String) {
        val p = pieza(k, focoDe(k)) ?: return
        base = p.w to p.h; acumX = 0f; acumY = 0f; ignorarToque = true
        empezarEdicion(k, p.id, false)
    }

    fun cambiarTamano(k: String, dx: Float, dy: Float) {
        val (bw, bh) = base ?: return
        val p = pieza(k, focoDe(k)) ?: return
        acumX += dx; acumY += dy
        val w = ((bw * PASO + acumX) / PASO).roundToInt().coerceIn(1, 4)
        val h = ((bh * PASO + acumY) / PASO).roundToInt().coerceIn(1, Rejilla.FILAS - p.r)
        if (w != p.w || h != p.h) {
            val e = espacio(k)
            espacios = espacios + (k to e.copy(piezas = e.piezas.map { if (it.id == p.id) it.copy(w = w, h = h) else it }))
            vibrar(8)
            Sonidos.tocar(S.FILA)
        }
    }

    fun terminarTamano(k: String) {
        base = null
        val id = focoDe(k)
        if (id != AGREGAR) cambiar(k, id) { it }
    }

    // ---------- Abrir cada pieza ----------

    fun juegoDe(clave: String): Juego? = Rissho.juegos.firstOrNull { it.clave == clave }

    fun itemJuego(j: Juego): Item = Item.DeJuego(if (Rissho.datos[j.clave]?.nombre != null) j.copy(titulo = Rissho.nombreDe(j)) else j)

    /** El juego de «Seguir jugando»: el último que abriste. */
    fun juegoSeguir(): Juego? = Rissho.ultimoJugado?.let(::juegoDe)
        ?: Rissho.juegos.maxByOrNull { Rissho.datos[it.clave]?.ultimo ?: 0L }

    fun itemDeCosa(c: String): Item? = if (c.startsWith("app/")) Rissho.apps.firstOrNull { it.paquete == c.removePrefix("app/") }?.let { Item.DeApp(it) }
    else juegoDe(c)?.let(::itemJuego)

    fun nombre(p: Pieza): String = when (p.tipo) {
        TipoPieza.JUEGO -> juegoDe(p.ref)?.let(Rissho::nombreDe) ?: "Juego que ya no está"
        TipoPieza.SEGUIR -> juegoSeguir()?.let(Rissho::nombreDe) ?: "Seguir jugando"
        TipoPieza.CONSOLA -> Rissho.categorias.firstOrNull { it.id == p.ref }?.nombre ?: Consolas.porId(p.ref)?.bonito ?: p.ref
        TipoPieza.COLECCION, TipoPieza.CARPETA -> grupos.firstOrNull { it.id == p.ref }?.nombre ?: p.tipo.texto
        TipoPieza.APP -> Rissho.apps.firstOrNull { it.paquete == p.ref }?.nombre ?: "App"
        TipoPieza.IMAGEN -> "Imagen"
        TipoPieza.GIF -> "GIF"
        TipoPieza.TEXTO -> "Nota"
        TipoPieza.RELOJ -> "Reloj"
        TipoPieza.FECHA -> "Fecha"
        TipoPieza.MUSICA -> "Música"
        TipoPieza.DATO -> valor(p.ref).nombre
    }

    fun abrirPieza(k: String, id: String) {
        if (id == AGREGAR) { abrirCatalogo(); return }
        val p = pieza(k, id) ?: return
        when (p.tipo) {
            TipoPieza.JUEGO -> juegoDe(p.ref)?.let { Rissho.abrir(itemJuego(it)) } ?: Rissho.avisar("Ese juego ya no está en tus carpetas.")
            TipoPieza.SEGUIR -> juegoSeguir()?.let { Rissho.abrir(itemJuego(it), seguir = Rissho.ultimoJugado == it.clave) }
                ?: Rissho.avisar("Todavía no has jugado nada.")
            TipoPieza.CONSOLA -> {
                val i = Rissho.categorias.indexOfFirst { it.id == p.ref }
                if (i < 0) { Rissho.avisar("No hay juegos de esa consola."); return }
                ir(Pagina.INICIO)
                Rissho.ci = i
                Rissho.zona = Zona.JUEGOS
            }
            TipoPieza.COLECCION, TipoPieza.CARPETA -> if (grupos.any { it.id == p.ref }) { abierto = Abierto(p.ref); Sonidos.tocar(S.ABRIR) }
            TipoPieza.APP -> Rissho.apps.firstOrNull { it.paquete == p.ref }?.let { Rissho.abrir(Item.DeApp(it)) } ?: Rissho.avisar("Esa app ya no está instalada.")
            TipoPieza.IMAGEN, TipoPieza.GIF -> { verImagen = p.ref; Sonidos.tocar(S.ABRIR) }
            TipoPieza.TEXTO -> editarTexto(k, p)
            TipoPieza.RELOJ, TipoPieza.DATO -> {
                val e = Rejilla.estilos(p) ?: return
                val sig = e[(e.indexOf(p.estilo ?: e[0]) + 1) % e.size]
                cambiar(k, p.id) { it.copy(estilo = sig) }
                Sonidos.tocar(S.CAMBIO)
            }
            TipoPieza.FECHA -> { Sonidos.tocar(S.ABRIR); Rissho.pantalla = Pantalla.ACTIVIDAD }
            TipoPieza.MUSICA -> Rissho.alternarMusica()
        }
    }

    private fun editarTexto(k: String, p: Pieza) {
        Rissho.teclado = Teclado("Tu nota", p.texto, max = 160) { nuevo -> cambiar(k, p.id) { it.copy(texto = nuevo.trim()) } }
    }

    // ---------- Menús ----------

    private fun ladoDe(k: String, c: Int, w: Int): Int {
        val x = X0 + (c - desdeDe(k) + w / 2f) * PASO
        return if (x > anchoPantalla / 2) -1 else 1
    }

    private fun valorMenu(texto: String, marca: String, cambia: (Int) -> Unit, rehacer: () -> Menu) = OpcionMenu(
        texto, marca = marca, cierra = false,
        cambiar = { d -> cambia(d); Rissho.rehacerMenu(rehacer()) },
        accion = { cambia(1); Rissho.rehacerMenu(rehacer()) },
    )

    fun menuPieza(k: String, id: String): Menu {
        if (id == AGREGAR) return menuEspacio(k)
        val p = pieza(k, id) ?: return Menu("Pieza", null, listOf(OpcionMenu("Cerrar")))
        val re = { menuPieza(k, id) }
        val ops = ArrayList<OpcionMenu>()
        ops += OpcionMenu(when (p.tipo) {
            TipoPieza.JUEGO -> "Jugar"; TipoPieza.SEGUIR -> "Seguir jugando"; TipoPieza.TEXTO -> "Escribir la nota"
            TipoPieza.RELOJ, TipoPieza.DATO -> "Cambiar al siguiente estilo"; TipoPieza.MUSICA -> if (Musica.sonando) "Pausar la música" else "Tocar música"
            else -> "Abrir"
        }) { abrirPieza(k, id) }
        ops += valorMenu("Tamaño", "${p.w} × ${p.h}", { d ->
            cambiar(k, id) {
                val i = Rejilla.TAMANOS.indexOf(it.w to it.h).coerceAtLeast(0)
                val (w, h) = Rejilla.TAMANOS[Math.floorMod(i + d, Rejilla.TAMANOS.size)]
                it.copy(w = w, h = h, r = it.r.coerceAtMost(Rejilla.FILAS - h))
            }
        }, re)
        ops += valorMenu("Forma", p.forma.texto, { d -> cambiar(k, id) { it.copy(forma = Forma.entries[Math.floorMod(it.forma.ordinal + d, Forma.entries.size)]) } }, re)
        if (Rejilla.conColor(p)) {
            val propio = p.tipo == TipoPieza.CONSOLA
            ops += valorMenu("Color", if (p.color < 0) (if (propio) "El de la consola" else Rejilla.NOMBRES_COLOR[colorPorDefecto(p)]) else Rejilla.NOMBRES_COLOR[p.color], { d ->
                cambiar(k, id) {
                    val min = if (propio) -1 else 0
                    val n = Rejilla.COLORES.size - min
                    val actual = if (it.color < 0 && !propio) colorPorDefecto(it) else it.color
                    it.copy(color = Math.floorMod(actual - min + d, n) + min)
                }
            }, re)
        }
        Rejilla.estilos(p)?.let { est ->
            ops += valorMenu("Estilo", p.estilo ?: est[0], { d -> cambiar(k, id) { it.copy(estilo = est[Math.floorMod(est.indexOf(it.estilo ?: est[0]) + d, est.size)]) } }, re)
        }
        when (p.tipo) {
            TipoPieza.IMAGEN, TipoPieza.GIF -> ops += OpcionMenu("Elegir otra imagen o GIF", "Desde tus archivos") {
                elegirArchivo { ruta, gif -> cambiar(k, id) { it.copy(ref = ruta, tipo = if (gif) TipoPieza.GIF else TipoPieza.IMAGEN) } }
            }
            TipoPieza.COLECCION, TipoPieza.CARPETA -> grupos.firstOrNull { it.id == p.ref }?.let { g ->
                ops += OpcionMenu("Cambiar el nombre", g.nombre) { renombrarGrupo(g) }
            }
            else -> Unit
        }
        ops += OpcionMenu("Mover", "Entra al modo edición: todo tiembla y la mueves con las flechas") { empezarEdicion(k, id, true) }
        ops += OpcionMenu("Quitar del espacio") {
            val e = espacio(k)
            cambiarEspacio(k, e.copy(piezas = e.piezas.filter { it.id != id }))
            if (tomada == id) tomada = null
            ponerFoco(k, focoDe(k))
            Rissho.avisar("Quitado del espacio", sonido = false)
        }
        ops += OpcionMenu("Cerrar")
        return Menu(nombre(p), "${p.tipo.texto} · ${p.w} × ${p.h} · ${p.forma.texto}", ops, lado = ladoDe(k, p.c, p.w))
    }

    fun colorPorDefecto(p: Pieza): Int = when (p.tipo) {
        TipoPieza.RELOJ, TipoPieza.MUSICA -> 1
        TipoPieza.FECHA -> 7
        TipoPieza.TEXTO -> 4
        TipoPieza.CARPETA -> 2
        else -> 0
    }

    private fun menuEspacio(k: String): Menu {
        val e = espacio(k)
        val re = { menuEspacio(k) }
        val i = FONDOS.indexOf(e.fondo)
        return Menu(nombreEspacio(k), "Opciones del espacio", listOf(
            OpcionMenu("Agregar algo", "Juegos, consolas, colecciones, carpetas, imágenes, GIF, widgets, apps o texto") { abrirCatalogo() },
            OpcionMenu(if (edicion) "Terminar de editar" else "Editar el espacio", "Todo tiembla: elige una pieza con A y muévela con las flechas") {
                if (edicion) terminarEdicion() else empezarEdicion(k, null, false)
            },
            valorMenu("Fondo", if (e.fondo == "Mía") "Tu imagen" else e.fondo, { d ->
                cambiarEspacio(k, espacio(k).copy(fondo = FONDOS[Math.floorMod((if (i < 0) 0 else i) + d, FONDOS.size)]))
            }, re),
            OpcionMenu("Usar una imagen o GIF tuyo de fondo") {
                elegirArchivo { ruta, _ -> cambiarEspacio(k, espacio(k).copy(fondo = "Mía", fondoImagen = ruta)) }
            },
            valorMenu("A cada lado del inicio", if (dosLados) "Dos espacios distintos" else "El mismo espacio", { _ ->
                dosLados = !dosLados
                Rissho.almacen.prefs.edit().putBoolean("dosLados", dosLados).apply()
                asegurar(clave(pagina))
            }, re),
            OpcionMenu("Acomodar todo sin huecos") {
                cambiarEspacio(k, espacio(k).copy(piezas = Rejilla.juntar(espacio(k).piezas)))
                desde = desde + (k to 0)
                Rissho.avisar("Listo: todo quedó junto", sonido = false)
            },
            OpcionMenu("Volver al espacio de demostración", "Borra lo que armaste en este espacio") {
                cambiarEspacio(k, demo(k))
                desde = desde + (k to 0)
                foco = foco - k
                Rissho.avisar("Volvió el espacio de demostración", sonido = false)
            },
            OpcionMenu("Cerrar"),
        ), lado = 1)
    }

    // ---------- Imágenes tuyas ----------

    /** Pide una imagen o GIF de tus archivos y la copia dentro de Rissho. */
    private fun elegirArchivo(alListo: (ruta: String, gif: Boolean) -> Unit) {
        Rissho.pedirImagen { uri ->
            if (uri == null) return@pedirImagen
            Rissho.alcance.launch {
                Rissho.trabajo = "Guardando la imagen…"
                val destino = File(app.filesDir, "espacio/${nuevoId("img")}.img")
                val ok = withContext(Dispatchers.IO) { destino.parentFile?.mkdirs(); Fuentes.guardar(app, uri.toString(), destino) }
                Rissho.trabajo = null
                if (!ok) { Rissho.avisar("No pude copiar esa imagen."); return@launch }
                val gif = withContext(Dispatchers.IO) { try { destino.inputStream().use { s -> String(ByteArray(4).also { s.read(it) }) == "GIF8" } } catch (_: Exception) { false } }
                alListo(destino.path, gif)
            }
        }
    }

    // ---------- Catálogo para agregar ----------

    fun abrirCatalogo() { catalogo = Catalogo(); Sonidos.tocar(S.ABRIR) }

    private fun nueva(tipo: TipoPieza, w: Int, h: Int, forma: Forma = Forma.REDONDEADA, color: Int = -1, estilo: String? = null, ref: String = "", texto: String = "") =
        Pieza("", tipo, 0, 0, w, h, forma, color, estilo, ref, texto)

    fun agregar(base: Pieza) {
        val k = actual ?: return
        val e = espacio(k)
        val (c, r) = Rejilla.primerLibre(e.piezas, base.w, base.h)
        val p = base.copy(id = nuevoId("p"), c = c, r = r)
        cambiarEspacio(k, e.copy(piezas = e.piezas + p))
        ponerFoco(k, p.id)
        catalogo = null; creador = null
        Sonidos.tocar(S.JUGAR)
        Rissho.avisar("Listo: «${nombre(p)}» está en tu espacio", sonido = false)
    }

    fun ofrecidos(tab: Int): List<Ofrecido> = when (tab) {
        0 -> listOf(Ofrecido("Seguir jugando", Muestra.DeIcono(Trazo.JUGAR, 0xFF2F6BFF)) { agregar(nueva(TipoPieza.SEGUIR, 2, 2)) }) +
            Rissho.juegos.filter { Rissho.datos[it.clave]?.oculto != true }.sortedBy { Rissho.nombreDe(it).lowercase() }.map { j ->
                Ofrecido(Rissho.nombreDe(j), Muestra.DeItem(itemJuego(j))) { agregar(nueva(TipoPieza.JUEGO, 1, 2, ref = j.clave)) }
            }
        1 -> Rissho.categorias.filter { it.tipo == TipoCategoria.CONSOLA }.map { c ->
            Ofrecido(c.nombre, Muestra.DeConsola(c.id)) { agregar(nueva(TipoPieza.CONSOLA, 1, 1, ref = c.id)) }
        }
        2, 3 -> {
            val carpeta = tab == 3
            grupos.filter { it.carpeta == carpeta }.map { g ->
                val primera = g.cosas.firstNotNullOfOrNull(::itemDeCosa)
                Ofrecido(g.nombre, primera?.let { Muestra.DeItem(it) } ?: Muestra.DeIcono(Trazo.CARPETA, 0xFF0F7F72)) {
                    agregar(nueva(if (carpeta) TipoPieza.CARPETA else TipoPieza.COLECCION, 2, if (carpeta) 1 else 2, color = if (carpeta) 2 else -1, ref = g.id))
                }
            } + Ofrecido(if (carpeta) "Nueva carpeta" else "Nueva colección", Muestra.DeIcono(Trazo.MAS, 0xFF2F6BFF)) {
                Rissho.teclado = Teclado(if (carpeta) "Nombre de la carpeta" else "Nombre de la colección", "") { n ->
                    val nombre = n.trim().ifEmpty { if (carpeta) "Carpeta" else "Colección" }
                    val g = Grupo(nuevoId("g"), nombre, carpeta, emptyList())
                    grupos = grupos + g
                    guardarGrupos()
                    agregar(nueva(if (carpeta) TipoPieza.CARPETA else TipoPieza.COLECCION, 2, if (carpeta) 1 else 2, color = if (carpeta) 2 else -1, ref = g.id))
                    Rissho.avisar("Agrégale juegos con X sobre cada juego › «Agregar a una colección o carpeta»", sonido = false)
                }
            }
        }
        4 -> listOf(
            Ofrecido("Desde mis archivos", Muestra.DeIcono(Trazo.IMAGEN, 0xFF5B6880)) {
                elegirArchivo { ruta, gif -> agregar(nueva(if (gif) TipoPieza.GIF else TipoPieza.IMAGEN, 2, 2, ref = ruta)) }
            },
            Ofrecido("Atardecer", Muestra.DeImagen(ASSET + "foto.webp")) { agregar(nueva(TipoPieza.IMAGEN, 2, 2, ref = ASSET + "foto.webp")) },
            Ofrecido("GIF Ola", Muestra.DeImagen(ASSET + "ola.gif")) { agregar(nueva(TipoPieza.GIF, 1, 1, ref = ASSET + "ola.gif")) },
            Ofrecido("GIF Arcoíris", Muestra.DeImagen(ASSET + "arcoiris.gif")) { agregar(nueva(TipoPieza.GIF, 2, 1, ref = ASSET + "arcoiris.gif")) },
        )
        5 -> listOf(
            Ofrecido("Crear widget", Muestra.DeIcono(Trazo.ESTRELLA, 0xFF2F6BFF)) { creador = Creador(); Sonidos.tocar(S.ABRIR) },
            Ofrecido("Reloj", Muestra.DeIcono(Trazo.RELOJ, 0xFF1F2A44)) { agregar(nueva(TipoPieza.RELOJ, 2, 1, Forma.PILDORA, 1, "Digital")) },
            Ofrecido("Reloj con esfera", Muestra.DeIcono(Trazo.RELOJ, 0xFFFFFFFF)) { agregar(nueva(TipoPieza.RELOJ, 2, 2, Forma.REDONDA, 7, "Esfera")) },
            Ofrecido("Fecha", Muestra.DeIcono(Trazo.CALENDARIO, 0xFFFFFFFF)) { agregar(nueva(TipoPieza.FECHA, 1, 1, color = 7)) },
            Ofrecido("Batería", Muestra.DeIcono(Trazo.BATERIA, 0xFFFFFFFF)) { agregar(nueva(TipoPieza.DATO, 1, 1, Forma.REDONDA, 7, "Anillo", "bateria")) },
            Ofrecido("Horas jugadas", Muestra.DeIcono(Trazo.RELOJ, 0xFF2F6BFF)) { agregar(nueva(TipoPieza.DATO, 2, 1, color = 0, estilo = "Barras", ref = "horas")) },
            Ofrecido("Racha", Muestra.DeIcono(Trazo.LLAMA, 0xFFD2381F)) { agregar(nueva(TipoPieza.DATO, 1, 1, color = 3, estilo = "Número", ref = "racha")) },
            Ofrecido("Tus juegos", Muestra.DeIcono(Trazo.MANDO, 0xFF5B3FD9)) { agregar(nueva(TipoPieza.DATO, 1, 1, color = 5, estilo = "Número", ref = "juegos")) },
            Ofrecido("Música", Muestra.DeIcono(Trazo.NOTA, 0xFF1F2A44)) { agregar(nueva(TipoPieza.MUSICA, 2, 1, color = 1)) },
        )
        6 -> Rissho.apps.map { a -> Ofrecido(a.nombre, Muestra.DeItem(Item.DeApp(a))) { agregar(nueva(TipoPieza.APP, 1, 1, ref = a.paquete)) } }
        else -> listOf(
            Ofrecido("Nota", Muestra.DeIcono(Trazo.TEXTO, 0xFFF2B705)) {
                Rissho.teclado = Teclado("Tu nota", "", max = 160) { t -> agregar(nueva(TipoPieza.TEXTO, 2, 1, color = 4, texto = t.trim().ifEmpty { "Nota" })) }
            },
            Ofrecido("Saludo", Muestra.DeIcono(Trazo.TEXTO, 0xFFD6336C)) {
                agregar(nueva(TipoPieza.TEXTO, 2, 1, Forma.PILDORA, 6, texto = "Hola, ${Rissho.perfil.ifEmpty { "jugador" }}"))
            },
        )
    }

    private fun manejarCatalogo(c: Catalogo, b: Boton) {
        val n = ofrecidos(c.tab).size
        fun ir(v: Int) { if (v in 0 until n && v != c.sel) { catalogo = c.copy(sel = v); Sonidos.tocar(S.FILA) } }
        when (b) {
            Boton.L, Boton.ZL -> { catalogo = Catalogo(Math.floorMod(c.tab - 1, TABS.size)); Sonidos.tocar(S.MOVER) }
            Boton.R, Boton.ZR -> { catalogo = Catalogo(Math.floorMod(c.tab + 1, TABS.size)); Sonidos.tocar(S.MOVER) }
            Boton.IZQ -> if (c.sel % 6 > 0) ir(c.sel - 1) else if (c.tab > 0) { catalogo = Catalogo(c.tab - 1); Sonidos.tocar(S.MOVER) }
            Boton.DER -> if (c.sel % 6 < 5 && c.sel + 1 < n) ir(c.sel + 1) else if (c.tab < TABS.size - 1) { catalogo = Catalogo(c.tab + 1); Sonidos.tocar(S.MOVER) }
            Boton.ARRIBA -> ir(c.sel - 6)
            Boton.ABAJO -> if (c.sel + 6 < n) ir(c.sel + 6) else if (c.sel / 6 < (n - 1) / 6) ir(n - 1)
            Boton.A -> ofrecidos(c.tab).getOrNull(c.sel)?.hacer?.invoke()
            Boton.B, Boton.X -> { catalogo = null; Sonidos.tocar(S.VOLVER) }
            else -> Unit
        }
    }

    fun elegirOfrecido(tab: Int, i: Int) {
        catalogo = Catalogo(tab, i)
        ofrecidos(tab).getOrNull(i)?.hacer?.invoke()
    }

    // ---------- Crear widget ----------

    fun piezaCreador(cr: Creador): Pieza {
        val dato = DATOS_CREADOR[cr.dato].first
        val (w, h) = TAMANOS_CREADOR[cr.tam]
        val forma = Forma.entries[cr.forma]
        return if (dato == "hora") Pieza("vista", TipoPieza.RELOJ, 0, 0, w, h, forma, cr.color, listOf("Digital", "Esfera")[cr.estilo % 2])
        else {
            val p = Pieza("vista", TipoPieza.DATO, 0, 0, w, h, forma, cr.color, null, dato)
            val est = Rejilla.estilos(p)!!
            p.copy(estilo = est[cr.estilo % est.size])
        }
    }

    /** Filas del creador: (nombre, valor, color de muestra o null). La última es «Agregar al espacio». */
    fun filasCreador(cr: Creador): List<Triple<String, String?, Long?>> {
        val p = piezaCreador(cr)
        return listOf(
            Triple("Qué muestra", DATOS_CREADOR[cr.dato].second, null),
            Triple("Estilo", p.estilo, null),
            Triple("Color", Rejilla.NOMBRES_COLOR[cr.color], Rejilla.COLORES[cr.color]),
            Triple("Tamaño", "${p.w} × ${p.h}", null),
            Triple("Forma", p.forma.texto, null),
            Triple("Agregar al espacio", null, null),
        )
    }

    fun cambiarCreador(cr: Creador, fila: Int, d: Int) {
        val p = piezaCreador(cr)
        val nEst = if (p.tipo == TipoPieza.RELOJ) 2 else Rejilla.estilos(p)!!.size
        creador = when (fila) {
            0 -> cr.copy(dato = Math.floorMod(cr.dato + d, DATOS_CREADOR.size))
            1 -> cr.copy(estilo = Math.floorMod(cr.estilo + d, nEst))
            2 -> cr.copy(color = Math.floorMod(cr.color + d, Rejilla.COLORES.size))
            3 -> cr.copy(tam = Math.floorMod(cr.tam + d, TAMANOS_CREADOR.size))
            4 -> cr.copy(forma = Math.floorMod(cr.forma + d, Forma.entries.size))
            else -> cr
        }?.copy(sel = fila)
        Sonidos.tocar(S.FILA)
    }

    fun elegirFilaCreador(cr: Creador, fila: Int) {
        if (fila == 5) agregar(piezaCreador(cr)) else cambiarCreador(cr, fila, 1)
    }

    private fun manejarCreador(cr: Creador, b: Boton) {
        when (b) {
            Boton.ARRIBA -> if (cr.sel > 0) { creador = cr.copy(sel = cr.sel - 1); Sonidos.tocar(S.FILA) }
            Boton.ABAJO -> if (cr.sel < 5) { creador = cr.copy(sel = cr.sel + 1); Sonidos.tocar(S.FILA) }
            Boton.IZQ -> if (cr.sel < 5) cambiarCreador(cr, cr.sel, -1)
            Boton.DER -> if (cr.sel < 5) cambiarCreador(cr, cr.sel, 1)
            Boton.A -> elegirFilaCreador(cr, cr.sel)
            Boton.B -> { creador = null; Sonidos.tocar(S.VOLVER) }
            else -> Unit
        }
    }

    // ---------- Colecciones y carpetas ----------

    fun cosasAbiertas(): List<Item> {
        val a = abierto ?: return emptyList()
        return grupos.firstOrNull { it.id == a.id }?.cosas?.mapNotNull(::itemDeCosa) ?: emptyList()
    }

    private fun manejarAbierto(a: Abierto, b: Boton) {
        val items = cosasAbiertas()
        val n = items.size
        fun ir(v: Int) { if (v in 0 until n && v != a.sel) { abierto = a.copy(sel = v); Sonidos.tocar(S.FILA) } }
        when (b) {
            Boton.IZQ -> if (a.sel % 6 > 0) ir(a.sel - 1)
            Boton.DER -> if (a.sel % 6 < 5) ir(a.sel + 1)
            Boton.ARRIBA -> ir(a.sel - 6)
            Boton.ABAJO -> if (a.sel + 6 < n) ir(a.sel + 6) else if (a.sel / 6 < (n - 1) / 6) ir(n - 1)
            Boton.A -> items.getOrNull(a.sel)?.let { Rissho.abrir(it) }
            Boton.X -> items.getOrNull(a.sel)?.let { menuCosaAbierta(a, it) }
            Boton.B -> { abierto = null; Sonidos.tocar(S.VOLVER) }
            else -> Unit
        }
    }

    fun menuCosaAbierta(a: Abierto, item: Item) {
        val g = grupos.firstOrNull { it.id == a.id } ?: return
        Rissho.abrirMenu(Menu(item.titulo, g.nombre, listOf(
            OpcionMenu("Abrir") { Rissho.abrir(item) },
            OpcionMenu("Quitar de «${g.nombre}»") { alternar(g.id, item.clave) },
            OpcionMenu("Cerrar"),
        )))
    }

    private fun alternar(gid: String, cosa: String) {
        grupos = grupos.map { g -> if (g.id != gid) g else g.copy(cosas = if (cosa in g.cosas) g.cosas - cosa else g.cosas + cosa) }
        guardarGrupos()
    }

    private fun renombrarGrupo(g: Grupo) {
        Rissho.teclado = Teclado("Nombre", g.nombre) { n ->
            val nombre = n.trim()
            if (nombre.isNotEmpty()) { grupos = grupos.map { if (it.id == g.id) it.copy(nombre = nombre) else it }; guardarGrupos() }
        }
    }

    /** Submenú «Agregar a una colección o carpeta» de un juego o una app ([cosa]: clave del juego o «app/paquete»). */
    fun menuGrupos(cosa: String, titulo: String): Menu {
        val esApp = cosa.startsWith("app/")
        val validos = grupos.filter { it.carpeta || !esApp }
        val ops = validos.map { g ->
            OpcionMenu(g.nombre, if (g.carpeta) "Carpeta" else "Colección", marca = if (cosa in g.cosas) "Está" else null, cierra = false) {
                alternar(g.id, cosa)
                Rissho.rehacerMenu(menuGrupos(cosa, titulo))
            }
        }.toMutableList()
        fun nuevo(carpeta: Boolean) = OpcionMenu(if (carpeta) "Nueva carpeta" else "Nueva colección", "Con «$titulo» adentro") {
            Rissho.teclado = Teclado(if (carpeta) "Nombre de la carpeta" else "Nombre de la colección", "") { n ->
                val g = Grupo(nuevoId("g"), n.trim().ifEmpty { if (carpeta) "Carpeta" else "Colección" }, carpeta, listOf(cosa))
                grupos = grupos + g
                guardarGrupos()
                Rissho.avisar("Creada «${g.nombre}». Agrégala a tu espacio desde «Agregar».", sonido = false)
            }
        }
        if (!esApp) ops += nuevo(false)
        ops += nuevo(true)
        ops += OpcionMenu("Volver", cierra = false) { Rissho.menus = Rissho.menus.dropLast(1) }
        return Menu("Colecciones y carpetas", titulo, ops)
    }

    // ---------- Datos de los widgets ----------

    fun actualizarBateria(ctx: Context) {
        bateria = try {
            ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { i ->
                val n = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (n >= 0 && s > 0) n * 100 / s else null
            }
        } catch (_: Exception) { null }
    }

    private fun inicioDia(diasAtras: Int): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -diasAtras)
    }.timeInMillis

    private fun horasCorto(seg: Long): String = when {
        seg < 3600 -> "${seg / 60} min"
        else -> "${(seg / 3600f).let { if (it >= 10) it.roundToInt().toString() else String.format(java.util.Locale.US, "%.1f", it).removeSuffix(".0") }} h"
    }

    fun valor(dato: String): Valor = when (dato) {
        "bateria" -> {
            val b = bateria
            Valor("Batería", "Batería", if (b == null) "—" else "$b %", (b ?: 0) / 100f, Trazo.BATERIA)
        }
        "horas" -> {
            val ses = Rissho.sesiones
            val segs = (6 downTo 0).map { d ->
                val a = inicioDia(d)
                val z = a + 86_400_000L
                ses.filter { it.inicio in a until z }.sumOf { it.segundos }
            }
            val letras = "DLMMJVS"
            val dias = (6 downTo 0).map { d -> letras[Calendar.getInstance().apply { timeInMillis = inicioDia(d) }.get(Calendar.DAY_OF_WEEK) - 1].toString() }
            val total = segs.sum()
            Valor("Horas jugadas", "Jugadas esta semana", horasCorto(total), (total / (20f * 3600)).coerceIn(0f, 1f), Trazo.RELOJ, segs.map { it / 3600f }, dias)
        }
        "juegos" -> {
            val n = Rissho.juegos.count { Rissho.datos[it.clave]?.oculto != true }
            Valor("Tus juegos", "Juegos en tu biblioteca", "$n", (n / 100f).coerceIn(0.05f, 1f), Trazo.MANDO)
        }
        else -> {
            val dias = Rissho.sesiones.map { s -> (inicioDia(0) - s.inicio).let { if (it <= 0) 0 else (it / 86_400_000L + 1).toInt() } }.toSet()
            var d = if (0 in dias) 0 else 1
            var racha = 0
            while (d in dias) { racha++; d++ }
            Valor("Racha", "Días seguidos jugando", "$racha", (racha / 7f).coerceIn(0f, 1f), Trazo.LLAMA)
        }
    }

    // ---------- Espacio de demostración ----------

    private fun demo(k: String): Espacio {
        val vis = Rissho.juegos.filter { Rissho.datos[it.clave]?.oculto != true }
        val porUso = vis.sortedByDescending { Rissho.datos[it.clave]?.ultimo ?: 0L }
        val favs = vis.filter { Rissho.datos[it.clave]?.favorito == true }
        val consolas = vis.map { it.consolaId }.distinct().sortedBy { Consolas.orden(it) }
        val apps = Rissho.apps
        var col = grupos.firstOrNull { !it.carpeta }
        if (col == null && vis.isNotEmpty()) {
            col = Grupo(nuevoId("g"), "Para el finde", false, (favs + porUso).distinct().take(6).map { it.clave })
            grupos = grupos + col
            guardarGrupos()
        }
        var carp = grupos.firstOrNull { it.carpeta }
        if (carp == null && (vis.size > 1 || apps.isNotEmpty())) {
            carp = Grupo(nuevoId("g"), "Para la micro", true, porUso.drop(1).take(3).map { it.clave } + apps.take(2).map { "app/" + it.paquete })
            grupos = grupos + carp
            guardarGrupos()
        }
        val ps = ArrayList<Pieza>()
        fun add(t: TipoPieza, c: Int, r: Int, w: Int, h: Int, f: Forma = Forma.REDONDEADA, color: Int = -1, estilo: String? = null, ref: String = "", texto: String = "") {
            ps += Pieza(nuevoId("p"), t, c, r, w, h, f, color, estilo, ref, texto)
        }
        if (k == "A") {
            if (vis.isNotEmpty()) add(TipoPieza.SEGUIR, 0, 0, 3, 2) else add(TipoPieza.IMAGEN, 0, 0, 3, 2, ref = ASSET + "foto.webp")
            add(TipoPieza.RELOJ, 3, 0, 2, 1, Forma.PILDORA, 1, "Digital")
            add(TipoPieza.DATO, 5, 0, 1, 1, Forma.REDONDA, 7, "Anillo", "bateria")
            if (col != null) add(TipoPieza.COLECCION, 6, 0, 2, 2, ref = col.id) else add(TipoPieza.GIF, 6, 0, 2, 2, ref = ASSET + "arcoiris.gif")
            add(TipoPieza.DATO, 3, 1, 2, 1, color = 0, estilo = "Barras", ref = "horas")
            add(TipoPieza.GIF, 5, 1, 1, 1, Forma.GOTA, ref = ASSET + "ola.gif")
            val c0 = consolas.getOrNull(0)
            if (c0 != null) add(TipoPieza.CONSOLA, 0, 2, 1, 1, ref = c0) else apps.getOrNull(0)?.let { add(TipoPieza.APP, 0, 2, 1, 1, ref = it.paquete) }
            val c1 = consolas.getOrNull(1)
            if (c1 != null) add(TipoPieza.CONSOLA, 1, 2, 1, 1, Forma.REDONDA, ref = c1) else apps.getOrNull(1)?.let { add(TipoPieza.APP, 1, 2, 1, 1, Forma.REDONDA, ref = it.paquete) }
            if (carp != null) add(TipoPieza.CARPETA, 2, 2, 2, 1, color = 2, ref = carp.id) else add(TipoPieza.FECHA, 2, 2, 2, 1, color = 2)
            add(TipoPieza.IMAGEN, 4, 2, 2, 2, Forma.HOJA, ref = ASSET + "foto.webp")
            val j1 = porUso.getOrNull(1)
            if (j1 != null) add(TipoPieza.JUEGO, 6, 2, 1, 2, ref = j1.clave) else add(TipoPieza.DATO, 6, 2, 1, 2, color = 5, estilo = "Número", ref = "juegos")
            add(TipoPieza.TEXTO, 7, 2, 1, 1, Forma.RECTA, 4, texto = "Aprieta A para escribir tu nota")
            val j2 = porUso.getOrNull(2)
            if (j2 != null) add(TipoPieza.JUEGO, 0, 3, 2, 1, Forma.PILDORA, ref = j2.clave) else add(TipoPieza.MUSICA, 0, 3, 2, 1, Forma.PILDORA, 1)
            add(TipoPieza.DATO, 2, 3, 1, 1, color = 3, estilo = "Número", ref = "racha")
            add(TipoPieza.FECHA, 3, 3, 1, 1, color = 7)
            return Espacio(ps, "Puntos")
        }
        add(TipoPieza.MUSICA, 0, 0, 2, 2, color = 1)
        add(TipoPieza.RELOJ, 2, 0, 2, 2, Forma.REDONDA, 7, "Esfera")
        add(TipoPieza.GIF, 4, 0, 4, 2, ref = ASSET + "arcoiris.gif")
        if (col != null) add(TipoPieza.COLECCION, 0, 2, 3, 2, ref = col.id) else add(TipoPieza.IMAGEN, 0, 2, 3, 2, ref = ASSET + "foto.webp")
        val j = porUso.getOrNull(3) ?: porUso.firstOrNull()
        if (j != null) add(TipoPieza.JUEGO, 3, 2, 2, 2, Forma.GOTA, ref = j.clave) else add(TipoPieza.DATO, 3, 2, 2, 2, Forma.GOTA, 0, "Anillo", "bateria")
        add(TipoPieza.DATO, 5, 2, 1, 1, color = 5, estilo = "Número", ref = "juegos")
        apps.firstOrNull()?.let { add(TipoPieza.APP, 6, 2, 1, 1, Forma.REDONDA, ref = it.paquete) }
        add(TipoPieza.TEXTO, 5, 3, 2, 1, Forma.PILDORA, 6, texto = "Hola, ${Rissho.perfil.ifEmpty { "jugador" }}")
        return Espacio(ps, "Foto")
    }
}
