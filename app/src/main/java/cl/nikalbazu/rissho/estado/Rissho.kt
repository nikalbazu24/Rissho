package cl.nikalbazu.rissho.estado

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cl.nikalbazu.rissho.audio.Musica
import cl.nikalbazu.rissho.audio.Sonidos
import cl.nikalbazu.rissho.audio.Sonidos.S
import cl.nikalbazu.rissho.data.AjustesConsola
import cl.nikalbazu.rissho.data.Almacen
import cl.nikalbazu.rissho.data.Biblioteca
import cl.nikalbazu.rissho.data.CarpetaJuegos
import cl.nikalbazu.rissho.data.Consolas
import cl.nikalbazu.rissho.data.DatosJuego
import cl.nikalbazu.rissho.data.Juego
import cl.nikalbazu.rissho.data.Fuentes
import cl.nikalbazu.rissho.data.ImagenWeb
import cl.nikalbazu.rissho.data.Medios
import cl.nikalbazu.rissho.data.TipoImagen
import cl.nikalbazu.rissho.data.Orden
import cl.nikalbazu.rissho.data.Portadas
import cl.nikalbazu.rissho.data.Sesion
import cl.nikalbazu.rissho.emu.App
import cl.nikalbazu.rissho.emu.Lanzador
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

/**
 * Todo el estado de Rissho y lo que pasa con cada botón. La interfaz (ui/) solo dibuja lo que hay aquí.
 * Los valores son estado de Compose: cambiar uno redibuja lo que lo usa.
 */
object Rissho {
    lateinit var app: Context
        private set
    lateinit var almacen: Almacen
        private set
    val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Lo que la actividad sabe hacer y Rissho no (abrir el selector de carpetas, pedir permisos). */
    var pedirCarpeta: ((Uri?) -> Unit) -> Unit = {}
    var pedirPermisoImagenes: ((Boolean) -> Unit) -> Unit = { it(false) }

    // ---------- Datos ----------
    var juegos by mutableStateOf<List<Juego>>(emptyList())
    var datos by mutableStateOf<Map<String, DatosJuego>>(emptyMap())
    var medios by mutableStateOf<Map<String, Medios>>(emptyMap())
    var ajustesConsola by mutableStateOf<Map<String, AjustesConsola>>(emptyMap())
    var apps by mutableStateOf<List<App>>(emptyList())
    var carpetas by mutableStateOf<List<CarpetaJuegos>>(emptyList())
    var sesiones by mutableStateOf<List<Sesion>>(emptyList())

    // ---------- Ajustes ----------
    var vista by mutableStateOf(Vista.FILA)
    var tema by mutableStateOf(Tema.AUTO)
    var temaRapido by mutableStateOf<Boolean?>(null)
    var sonidos by mutableStateOf(true)
    var perfil by mutableStateOf("")
    var nintendo by mutableStateOf(false)
    var portadasAuto by mutableStateOf(true)
    var soloJuegosEnApps by mutableStateOf(false)
    var musicaCarpeta by mutableStateOf<Uri?>(null)
    var musicaOn by mutableStateOf(false)
    var recientesDesde by mutableStateOf(0L)

    // ---------- Interfaz ----------
    var pantalla by mutableStateOf(Pantalla.INICIO)
    var zona by mutableStateOf(Zona.JUEGOS)
    var ci by mutableStateOf(0)
    var posiciones by mutableStateOf<Map<String, Int>>(emptyMap())
    var di by mutableStateOf(0)
    /** Columnas de la cuadrícula (las pone la interfaz según el ancho de la pantalla). */
    var columnas = 3
    var menus by mutableStateOf<List<Menu>>(emptyList())
    var selector by mutableStateOf<Selector?>(null)
    private var selectorToken = 0
    /** Columnas del selector de imágenes (las pone la interfaz). */
    var columnasSelector = 5
    var pedirImagen: ((Uri?) -> Unit) -> Unit = {}
    var teclado by mutableStateOf<Teclado?>(null)
    var aviso by mutableStateOf<String?>(null)
    var lanzando by mutableStateOf<Item?>(null)
    var trabajo by mutableStateOf<String?>(null)
    var versionNueva by mutableStateOf<Actualizador.Version?>(null)
    var descarga by mutableStateOf<Float?>(null)
    var ajustesSel by mutableStateOf(0)
    var bienvenidaPaso by mutableStateOf(0)
    var busqueda by mutableStateOf("")
    var buscarTeclado by mutableStateOf(Teclado("", "", alListo = {}))
    var buscarEnResultados by mutableStateOf(false)
    var buscarSel by mutableStateOf(0)
    var capturas by mutableStateOf<List<Uri>>(emptyList())
    var capturaSel by mutableStateOf(0)
    var capturaAbierta by mutableStateOf(false)
    var musicaTick by mutableStateOf(0)
    /** Último juego abierto y cuándo se volvió (para «Seguir la partida»). */
    var ultimoJugado by mutableStateOf<String?>(null)
    var horaReloj by mutableStateOf(System.currentTimeMillis())

    private var avisoJob: Job? = null
    private var portadasJob: Job? = null
    private val sinPortada = HashSet<String>()

    // ---------- Arranque ----------

    fun iniciar(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        almacen = Almacen(app)
        val p = almacen.prefs
        vista = runCatching { Vista.valueOf(p.getString("vista", "FILA")!!) }.getOrDefault(Vista.FILA)
        tema = runCatching { Tema.valueOf(p.getString("tema", "AUTO")!!) }.getOrDefault(Tema.AUTO)
        sonidos = p.getBoolean("sonidos", true)
        Sonidos.activos = sonidos
        perfil = p.getString("perfil", "") ?: ""
        nintendo = p.getBoolean("nintendo", false)
        portadasAuto = p.getBoolean("portadasAuto", true)
        soloJuegosEnApps = p.getBoolean("soloJuegos", false)
        musicaCarpeta = p.getString("musica", null)?.let(Uri::parse)
        musicaOn = p.getBoolean("musicaOn", false)
        recientesDesde = p.getLong("recientesDesde", 0L)
        vista = runCatching { Vista.valueOf(p.getString("vista", "FILA")!!) }.getOrDefault(Vista.FILA)
        sinPortada += p.getStringSet("sinPortada", emptySet()) ?: emptySet()
        ultimoJugado = p.getString("ultimoJugado", null)
        pantalla = if (p.getBoolean("bienvenida", false)) Pantalla.INICIO else Pantalla.BIENVENIDA
        Musica.alCambiar = { musicaTick++ }

        alcance.launch {
            withContext(Dispatchers.IO) {
                Consolas.cargar(app)
                val j = almacen.juegos()
                val d = almacen.datos()
                val m = almacen.medios()
                val c = almacen.consolas()
                val s = almacen.sesiones()
                val cs = almacen.carpetas()
                val esp = Esp.leer()
                withContext(Dispatchers.Main) {
                    juegos = j; datos = d; medios = m; ajustesConsola = c; sesiones = s; carpetas = cs
                    Esp.poner(esp)
                    irAlUltimo()
                }
            }
            cargarApps()
            if (musicaOn && musicaCarpeta != null) {
                withContext(Dispatchers.IO) { Musica.cargar(app, musicaCarpeta) }
                Musica.tocar(app)
            }
            launch(Dispatchers.IO) { Fallas.enviarPendiente(app) }
            buscarActualizacion(silencio = true)
            if (portadasAuto) descargarPortadas(silencio = true)
        }
        // El reloj de arriba cambia cada minuto.
        alcance.launch {
            while (true) {
                horaReloj = System.currentTimeMillis()
                Esp.actualizarBateria(app)
                delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            }
        }
    }

    private fun guardar(f: android.content.SharedPreferences.Editor.() -> Unit) = almacen.prefs.edit().apply(f).apply()

    /** Al abrir: la consola y el juego que se jugaron la última vez. */
    private fun irAlUltimo() {
        val clave = ultimoJugado ?: return
        val cats = categorias
        val i = cats.indexOfFirst { c -> c.tipo == TipoCategoria.CONSOLA && c.items.any { it.clave == clave } }
        if (i >= 0) {
            ci = i
            posiciones = posiciones + (cats[i].id to cats[i].items.indexOfFirst { it.clave == clave }.coerceAtLeast(0))
        }
    }

    suspend fun cargarApps() {
        val lista = withContext(Dispatchers.IO) { try { Lanzador.apps(app) } catch (e: Exception) { Fallas.anotar(e); emptyList() } }
        apps = lista
    }

    // ---------- Tema ----------

    val esNoche: Boolean
        get() = temaRapido ?: when (tema) {
            Tema.DIA -> false
            Tema.NOCHE -> true
            Tema.AUTO -> Calendar.getInstance().apply { timeInMillis = horaReloj }.get(Calendar.HOUR_OF_DAY).let { it < 7 || it >= 20 }
        }

    // ---------- Categorías de la cinta ----------

    fun nombreDe(j: Juego): String = datos[j.clave]?.nombre ?: j.titulo

    private fun itemDe(j: Juego): Item = Item.DeJuego(if (datos[j.clave]?.nombre != null) j.copy(titulo = nombreDe(j)) else j)

    val categorias: List<Categoria> by derivedStateOf { calcularCategorias() }

    private fun calcularCategorias(): List<Categoria> {
        val salida = ArrayList<Categoria>()
        val visibles = juegos.filter { ajustesConsola[it.consolaId]?.oculta != true && datos[it.clave]?.oculto != true }
        val recientes = visibles.filter { (datos[it.clave]?.ultimo ?: 0L) > recientesDesde }
            .sortedByDescending { datos[it.clave]?.ultimo ?: 0L }.take(15)
        if (recientes.isNotEmpty()) salida += Categoria("recientes", "Recientes", "★", 0xFF1F2A44, 0xFFFFD166, TipoCategoria.RECIENTES, recientes.map(::itemDe))
        val favoritos = visibles.filter { datos[it.clave]?.favorito == true }.sortedBy { nombreDe(it).lowercase() }
        if (favoritos.isNotEmpty()) salida += Categoria("favoritos", "Favoritos", "♥", 0xFFD6336C, 0xFFFFFFFF, TipoCategoria.FAVORITOS, favoritos.map(::itemDe))
        val porConsola = juegos.groupBy { it.consolaId }
        for (id in porConsola.keys.sortedBy { Consolas.orden(it) }) {
            val consola = Consolas.porId(id) ?: continue
            val aj = ajustesConsola[id] ?: AjustesConsola()
            if (aj.oculta) continue
            val lista = porConsola[id].orEmpty().filter { aj.verOcultos || datos[it.clave]?.oculto != true }
            if (lista.isEmpty()) continue
            val ordenados = when (aj.orden) {
                Orden.NOMBRE -> lista.sortedBy { nombreDe(it).lowercase() }
                Orden.RECIENTES -> lista.sortedWith(compareByDescending<Juego> { datos[it.clave]?.ultimo ?: 0L }.thenBy { nombreDe(it).lowercase() })
                Orden.MAS_JUGADOS -> lista.sortedWith(compareByDescending<Juego> { datos[it.clave]?.tiempo ?: 0L }.thenBy { nombreDe(it).lowercase() })
                Orden.FAVORITOS -> lista.sortedWith(compareByDescending<Juego> { datos[it.clave]?.favorito == true }.thenBy { nombreDe(it).lowercase() })
            }
            val color = aj.color.takeIf { it != 0L } ?: consola.color
            salida += Categoria(
                id, aj.nombre ?: consola.bonito, aj.nombre?.take(7) ?: consola.corto, color,
                if (aj.color != 0L) Consolas.tintaPara(color) else consola.tinta, TipoCategoria.CONSOLA, ordenados.map(::itemDe),
            )
        }
        if (juegos.isEmpty()) salida.add(0, Categoria("vacia", "Tus juegos", "+", 0xFF2F6BFF, 0xFFFFFFFF, TipoCategoria.VACIA, emptyList()))
        val listaApps = if (soloJuegosEnApps) apps.filter { it.esJuego } else apps
        salida += Categoria("apps", "Apps", "Apps", 0xFF5B6880, 0xFFFFFFFF, TipoCategoria.APPS, listaApps.map { Item.DeApp(it) })
        return salida.map(::conAjustes)
    }

    /** Color e imagen propios de una tarjeta (sirve para consolas, Recientes, Favoritos y Apps). */
    private fun conAjustes(c: Categoria): Categoria {
        val aj = ajustesConsola[c.id] ?: return c
        val color = aj.color.takeIf { it != 0L }
        return c.copy(
            color = color ?: c.color, tinta = if (color != null) Consolas.tintaPara(color) else c.tinta,
            imagen = aj.imagen?.takeIf { File(it).exists() }, llena = aj.imagenLlena,
        )
    }

    val categoria: Categoria? get() = categorias.getOrNull(ci.coerceIn(0, (categorias.size - 1).coerceAtLeast(0)))
    fun posicion(c: Categoria?): Int = if (c == null) 0 else (posiciones[c.id] ?: 0).coerceIn(0, (c.items.size - 1).coerceAtLeast(0))
    val itemActual: Item? get() = categoria?.let { it.items.getOrNull(posicion(it)) }

    private fun ponerPos(v: Int) {
        val c = categoria ?: return
        posiciones = posiciones + (c.id to v.coerceIn(0, (c.items.size - 1).coerceAtLeast(0)))
    }

    // ---------- Avisos ----------

    fun avisar(texto: String, sonido: Boolean = true) {
        aviso = texto
        if (sonido) Sonidos.tocar(S.AVISO)
        avisoJob?.cancel()
        avisoJob = alcance.launch { delay(3200L + texto.length * 25L); aviso = null }
    }

    // ---------- Botones ----------

    fun boton(b: Boton) {
        teclado?.let { manejarTeclado(it, b); return }
        selector?.let { manejarSelector(it, b); return }
        if (menus.isNotEmpty()) { manejarMenu(b); return }
        if (lanzando != null) { if (b == Boton.B) lanzando = null; return }
        if (pantalla == Pantalla.INICIO && Esp.boton(b)) return
        when (pantalla) {
            Pantalla.INICIO -> inicio(b)
            Pantalla.AJUSTES -> ajustes(b)
            Pantalla.BUSCAR -> buscar(b)
            Pantalla.ACTIVIDAD -> if (b == Boton.B || b == Boton.A) volverAlInicio()
            Pantalla.CAPTURAS -> capturasBoton(b)
            Pantalla.MUSICA -> musica(b)
            Pantalla.BIENVENIDA -> bienvenida(b)
        }
    }

    /** Letras escritas con un teclado físico (en el buscador o el teclado en pantalla). */
    fun escribir(c: Char) {
        val t = teclado
        if (t != null) { teclado = t.copy(texto = (t.texto + c).take(t.max)); return }
        if (pantalla == Pantalla.BUSCAR) { busqueda = (busqueda + c).take(40); buscarSel = 0 }
    }

    fun borrarLetra() {
        val t = teclado
        if (t != null) { teclado = t.copy(texto = t.texto.dropLast(1)); return }
        if (pantalla == Pantalla.BUSCAR) busqueda = busqueda.dropLast(1)
    }

    fun volverAlInicio() {
        Sonidos.tocar(S.VOLVER)
        pantalla = Pantalla.INICIO
    }

    private fun inicio(b: Boton) {
        val cats = categorias
        val c = categoria
        val n = c?.items?.size ?: 0
        val pos = posicion(c)
        fun cambiarCategoria(d: Int) {
            val nuevo = (ci + d).coerceIn(0, (cats.size - 1).coerceAtLeast(0))
            if (nuevo != ci) { ci = nuevo; Sonidos.tocar(S.MOVER) }
        }
        when (b) {
            Boton.L -> return cambiarCategoria(-1)
            Boton.R -> return cambiarCategoria(1)
            Boton.Y -> {
                temaRapido = !esNoche
                Sonidos.tocar(S.CAMBIO)
                return
            }
            Boton.START -> return abrirAjustes()
            Boton.SELECT -> return abrirBuscar()
            else -> Unit
        }
        when (zona) {
            Zona.DOCK -> when (b) {
                Boton.IZQ -> if (di > 0) { di--; Sonidos.tocar(S.MOVER) }
                Boton.DER -> if (di < DOCK.size - 1) { di++; Sonidos.tocar(S.MOVER) }
                Boton.ABAJO, Boton.B -> { zona = Zona.CONSOLAS; Sonidos.tocar(S.VOLVER) }
                Boton.A -> abrirDock(di)
                else -> Unit
            }
            Zona.CONSOLAS -> when (b) {
                Boton.IZQ -> cambiarCategoria(-1)
                Boton.DER -> cambiarCategoria(1)
                Boton.ARRIBA -> { zona = Zona.DOCK; Sonidos.tocar(S.MOVER) }
                Boton.ABAJO, Boton.A -> if (n > 0) { zona = Zona.JUEGOS; Sonidos.tocar(S.MOVER) } else if (juegos.isEmpty()) elegirCarpeta()
                Boton.X -> c?.let { opcionesCategoria(it) }
                else -> Unit
            }
            Zona.JUEGOS -> {
                if (n == 0) {
                    when (b) {
                        Boton.A -> elegirCarpeta()
                        Boton.ARRIBA, Boton.B -> zona = Zona.CONSOLAS
                        Boton.IZQ -> cambiarCategoria(-1)
                        Boton.DER -> cambiarCategoria(1)
                        else -> Unit
                    }
                    return
                }
                fun ir(v: Int) { if (v != pos && v in 0 until n) { ponerPos(v); Sonidos.tocar(S.FILA) } }
                when (vista) {
                    Vista.FILA -> when (b) {
                        Boton.IZQ -> ir(pos - 1)
                        Boton.DER -> ir(pos + 1)
                        Boton.ARRIBA -> { zona = Zona.CONSOLAS; Sonidos.tocar(S.MOVER) }
                        else -> Unit
                    }
                    Vista.CUADRICULA -> {
                        val col = columnas.coerceAtLeast(1)
                        when (b) {
                            Boton.IZQ -> if (pos % col > 0) ir(pos - 1)
                            Boton.DER -> if (pos % col < col - 1 && pos + 1 < n) ir(pos + 1)
                            Boton.ARRIBA -> if (pos >= col) ir(pos - col) else { zona = Zona.CONSOLAS; Sonidos.tocar(S.MOVER) }
                            Boton.ABAJO -> if (pos + col < n) ir(pos + col) else if (pos / col < (n - 1) / col) ir(n - 1)
                            else -> Unit
                        }
                    }
                    Vista.LISTA -> when (b) {
                        Boton.ARRIBA -> if (pos > 0) ir(pos - 1) else { zona = Zona.CONSOLAS; Sonidos.tocar(S.MOVER) }
                        Boton.ABAJO -> ir(pos + 1)
                        Boton.IZQ -> cambiarCategoria(-1)
                        Boton.DER -> cambiarCategoria(1)
                        else -> Unit
                    }
                }
                when (b) {
                    Boton.A -> itemActual?.let { abrir(it) }
                    Boton.X -> itemActual?.let { opcionesItem(it) }
                    Boton.B -> { zona = Zona.CONSOLAS; Sonidos.tocar(S.VOLVER) }
                    else -> Unit
                }
            }
        }
    }

    val DOCK = listOf("Ajustes", "Actividad", "Capturas", "Música", "Buscar")

    fun abrirDock(i: Int) {
        di = i
        zona = Zona.DOCK
        when (i) {
            0 -> abrirAjustes()
            1 -> { Sonidos.tocar(S.ABRIR); pantalla = Pantalla.ACTIVIDAD }
            2 -> abrirCapturas()
            3 -> { Sonidos.tocar(S.ABRIR); pantalla = Pantalla.MUSICA }
            4 -> abrirBuscar()
        }
    }

    fun abrirAjustes() { Sonidos.tocar(S.ABRIR); ajustesSel = 0; pantalla = Pantalla.AJUSTES }

    fun abrirBuscar() {
        Sonidos.tocar(S.ABRIR)
        busqueda = ""
        buscarSel = 0
        buscarEnResultados = false
        buscarTeclado = Teclado("Buscar", "", alListo = {})
        pantalla = Pantalla.BUSCAR
    }

    // ---------- Abrir juegos y apps ----------

    fun abrir(item: Item, seguir: Boolean = false) {
        Sonidos.tocar(S.JUGAR)
        lanzando = item
        if (musicaOn) Musica.pausar()
        alcance.launch {
            delay(420L)
            val error = when (item) {
                is Item.DeJuego -> {
                    val j = item.juego
                    val consola = Consolas.porId(j.consolaId)
                    if (consola == null) "No reconozco la consola de ${j.titulo}." else {
                        val pref = datos[j.clave]?.emulador ?: ajustesConsola[j.consolaId]?.emulador
                        val e = withContext(Dispatchers.IO) { Lanzador.lanzar(app, j, consola, pref, seguir) }
                        if (e == null) {
                            ultimoJugado = j.clave
                            cambiarDatos(j.clave) { it.copy(ultimo = System.currentTimeMillis()) }
                            guardar { putString("jugando", j.clave); putLong("desde", System.currentTimeMillis()); putString("ultimoJugado", j.clave) }
                        }
                        e
                    }
                }
                is Item.DeApp -> {
                    val e = Lanzador.lanzarApp(app, item.app.paquete, item.app.nombre)
                    if (e == null) guardar { putString("jugando", item.clave); putLong("desde", System.currentTimeMillis()) }
                    e
                }
            }
            if (error != null) {
                lanzando = null
                if (musicaOn) Musica.reanudar(app)
                avisar(error)
            }
        }
    }

    /** Rissho vuelve al frente (se cerró el juego o se apretó Inicio): se anota el tiempo jugado. */
    fun alVolver() {
        if (!::app.isInitialized) return
        Lanzador.olvidar()
        temaRapido = null
        horaReloj = System.currentTimeMillis()
        val p = almacen.prefs
        val clave = p.getString("jugando", null)
        if (clave != null) {
            val segundos = ((System.currentTimeMillis() - p.getLong("desde", 0L)) / 1000L).coerceIn(0L, 6 * 3600L)
            guardar { remove("jugando"); remove("desde") }
            if (segundos >= 15 && !clave.startsWith("app/")) {
                cambiarDatos(clave) { it.copy(tiempo = it.tiempo + segundos, sesiones = it.sesiones + 1, ultimo = System.currentTimeMillis()) }
                sesiones = (sesiones + Sesion(clave, System.currentTimeMillis() - segundos * 1000L, segundos)).takeLast(400)
                val s = sesiones
                alcance.launch(Dispatchers.IO) { almacen.guardarSesiones(s) }
            }
        }
        if (lanzando != null) alcance.launch { delay(250L); lanzando = null }
        if (musicaOn && !Musica.sonando && Musica.canciones.isNotEmpty()) Musica.reanudar(app)
        alcance.launch { cargarApps() }
    }

    fun alIrse() {
        if (::app.isInitialized && musicaOn) Musica.pausar()
    }

    private fun cambiarDatos(clave: String, f: (DatosJuego) -> DatosJuego) {
        datos = datos + (clave to f(datos[clave] ?: DatosJuego()))
        val d = datos
        alcance.launch(Dispatchers.IO) { almacen.guardarDatos(d) }
    }

    private fun cambiarConsola(id: String, f: (AjustesConsola) -> AjustesConsola) {
        ajustesConsola = ajustesConsola + (id to f(ajustesConsola[id] ?: AjustesConsola()))
        val a = ajustesConsola
        alcance.launch(Dispatchers.IO) { almacen.guardarConsolas(a) }
    }

    // ---------- Menús ----------

    fun abrirMenu(m: Menu) {
        Sonidos.tocar(S.MENU)
        menus = menus + m
    }

    private fun cerrarMenus() { menus = emptyList() }

    private fun manejarMenu(b: Boton) {
        val m = menus.last()
        when (b) {
            Boton.ARRIBA -> if (m.sel > 0) { menus = menus.dropLast(1) + m.copy(sel = m.sel - 1); Sonidos.tocar(S.FILA) }
            Boton.ABAJO -> if (m.sel < m.opciones.size - 1) { menus = menus.dropLast(1) + m.copy(sel = m.sel + 1); Sonidos.tocar(S.FILA) }
            Boton.B, Boton.X -> { menus = menus.dropLast(1); Sonidos.tocar(S.VOLVER) }
            Boton.A -> elegirOpcion(menus.size - 1, m.sel)
            Boton.IZQ, Boton.DER -> m.opciones.getOrNull(m.sel)?.cambiar?.let { it(if (b == Boton.IZQ) -1 else 1); Sonidos.tocar(S.FILA) }
            else -> Unit
        }
    }

    /** Elige la opción [i] del menú [nivel] (con el mando o tocándola). */
    fun elegirOpcion(nivel: Int, i: Int) {
        val m = menus.getOrNull(nivel) ?: return
        val o = m.opciones.getOrNull(i) ?: return
        menus = menus.take(nivel) + m.copy(sel = i)
        if (o.accion == null) {
            if (o.cierra) { Sonidos.tocar(S.VOLVER); cerrarMenus() }
            return
        }
        Sonidos.tocar(S.ABRIR)
        if (o.cierra) cerrarMenus()
        o.accion.invoke()
    }

    /** Vuelve a armar el menú de arriba (después de cambiar algo que muestra, como «Favorito: sí»). */
    fun rehacerMenu(nuevo: Menu) {
        val sel = menus.lastOrNull()?.sel ?: 0
        menus = menus.dropLast(1) + nuevo.copy(sel = sel.coerceAtMost(nuevo.opciones.size - 1))
    }

    private fun hace(ms: Long): String {
        val min = (System.currentTimeMillis() - ms) / 60_000L
        return when {
            ms <= 0L -> "nunca"
            min < 1 -> "recién"
            min < 60 -> "hace $min min"
            min < 24 * 60 -> "hace ${min / 60} h"
            min < 48 * 60 -> "ayer"
            else -> "hace ${min / (24 * 60)} días"
        }
    }

    fun horas(segundos: Long): String = when {
        segundos <= 0 -> "Sin jugar"
        segundos < 3600 -> "${(segundos / 60).coerceAtLeast(1)} min jugados"
        (segundos % 3600) / 60 == 0L -> "${segundos / 3600} h jugadas"
        else -> "${segundos / 3600} h ${(segundos % 3600) / 60} min jugadas"
    }

    fun ultimaVez(clave: String): String = hace(datos[clave]?.ultimo ?: 0L)

    /** Opciones de un juego o de una app (botón X). */
    fun opcionesItem(item: Item) { abrirMenu(menuItem(item)) }

    private fun menuItem(item: Item): Menu = when (item) {
        is Item.DeApp -> Menu(
            item.app.nombre, if (item.app.esJuego) "Juego de Android" else "App",
            listOf(
                OpcionMenu("Abrir") { abrir(item) },
                OpcionMenu("Agregar a una carpeta del espacio", cierra = false) { abrirMenu(Esp.menuGrupos(item.clave, item.app.nombre)) },
                OpcionMenu("Información de la app", "Ajustes de Android de esta app") {
                    try {
                        app.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.app.paquete}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) { avisar("Android no dejó abrir la información de la app.") }
                },
                OpcionMenu("Desinstalar", "Android te pide confirmar") {
                    try {
                        app.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${item.app.paquete}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) { avisar("Android no dejó desinstalar la app desde aquí.") }
                },
                OpcionMenu("Cerrar"),
            ),
        )
        is Item.DeJuego -> {
            val j = item.juego
            val d = datos[j.clave] ?: DatosJuego()
            val consola = Consolas.porId(j.consolaId)
            val emu = consola?.let { Lanzador.elegida(app, it, d.emulador ?: ajustesConsola[j.consolaId]?.emulador, j.tipo)?.nombre }
            val opciones = mutableListOf(OpcionMenu("Jugar", emu?.let { "Se abre con $it" }) { abrir(item) })
            if (ultimoJugado == j.clave) opciones += OpcionMenu("Seguir la partida", "Si el emulador sigue abierto, vuelves justo donde quedaste") { abrir(item, seguir = true) }
            opciones += OpcionMenu(if (d.favorito) "Quitar de favoritos" else "Agregar a favoritos", cierra = false) {
                cambiarDatos(j.clave) { it.copy(favorito = !it.favorito) }
                avisar(if (!d.favorito) "${j.titulo} está en tus favoritos" else "${j.titulo} ya no está en favoritos", sonido = false)
                rehacerMenu(menuItem(item))
            }
            opciones += OpcionMenu("Agregar a una colección o carpeta", "Para tu espacio personal", cierra = false) { abrirMenu(Esp.menuGrupos(j.clave, nombreDe(j))) }
            opciones += OpcionMenu("Elegir emulador para este juego", emu ?: "No hay emulador instalado", cierra = false) { menuEmulador(j) }
            opciones += OpcionMenu("Cambiar el nombre") {
                teclado = Teclado("Nombre de este juego", nombreDe(j)) { nuevo ->
                    val limpio = nuevo.trim()
                    cambiarDatos(j.clave) { it.copy(nombre = limpio.takeIf { s -> s.isNotEmpty() && s != j.titulo }) }
                }
            }
            opciones += OpcionMenu("Cambiar la portada", "Elige entre libretro, Wikipedia y tus plataformas de imágenes") { abrirSelector(Destino.DeJuego(j.clave, TipoImagen.PORTADA)) }
            opciones += OpcionMenu("Cambiar la imagen grande", "La de la tarjeta de detalle") { abrirSelector(Destino.DeJuego(j.clave, TipoImagen.ARTE)) }
            opciones += OpcionMenu("Volver a las imágenes automáticas", "Borra las elegidas y las baja de nuevo") { reportada(j) }
            opciones += OpcionMenu(if (d.oculto) "Mostrar este juego" else "Ocultar este juego", if (d.oculto) null else "Lo recuperas en las opciones de su consola") {
                cambiarDatos(j.clave) { it.copy(oculto = !it.oculto) }
                avisar(if (!d.oculto) "${j.titulo} quedó oculto" else "${j.titulo} se ve de nuevo", sonido = false)
            }
            opciones += OpcionMenu("Información", "Archivo, horas y carpeta", cierra = false) { menuInfo(j) }
            opciones += OpcionMenu("Cerrar")
            Menu(nombreDe(j), consola?.bonito, opciones)
        }
    }

    private fun menuInfo(j: Juego) {
        val d = datos[j.clave] ?: DatosJuego()
        abrirMenu(Menu("Información", nombreDe(j), listOf(
            OpcionMenu("Archivo", j.archivo, cierra = false),
            OpcionMenu("Carpeta", j.raiz?.let { Biblioteca.nombreCarpeta(it) } ?: "-", cierra = false),
            OpcionMenu("Tiempo jugado", horas(d.tiempo), cierra = false),
            OpcionMenu("Partidas", "${d.sesiones}", cierra = false),
            OpcionMenu("Última vez", hace(d.ultimo), cierra = false),
            OpcionMenu("Volver", cierra = false) { menus = menus.dropLast(1) },
        )))
    }

    private fun reportada(j: Juego) {
        alcance.launch {
            Portadas.olvidar(app, j)
            medios[j.clave]?.let { m -> listOfNotNull(m.portada, m.arte).filter { it.contains("-p-") || it.contains("-a-") }.forEach { File(it).delete() } }
            medios = medios - j.clave
            sinPortada -= j.clave
            val consola = Consolas.porId(j.consolaId) ?: return@launch
            trabajo = "Buscando la portada de ${j.titulo}"
            val m = withContext(Dispatchers.IO) { Portadas.buscar(app, j, consola) }
            trabajo = null
            if (m != null) {
                medios = medios + (j.clave to m)
                val todo = medios
                launch(Dispatchers.IO) { almacen.guardarMedios(todo) }
                avisar("Listo: nueva portada para ${j.titulo}", sonido = false)
            } else avisar("No encontré portada para ${j.titulo} en internet.")
        }
    }

    private fun menuEmulador(j: Juego?, consolaId: String? = j?.consolaId) {
        val consola = consolaId?.let { Consolas.porId(it) } ?: return
        val ops = Lanzador.opciones(app, consola, j?.tipo)
        val actual = if (j != null) datos[j.clave]?.emulador else ajustesConsola[consola.id]?.emulador
        val porDefecto = if (j != null) {
            "Usar el de la consola" to Lanzador.elegida(app, consola, ajustesConsola[consola.id]?.emulador, j.tipo)?.nombre
        } else "Automático" to ops.firstOrNull()?.nombre
        val lista = mutableListOf(
            OpcionMenu(porDefecto.first, porDefecto.second ?: "Ninguno instalado", marca = if (actual == null) "Elegido" else null) {
                if (j != null) cambiarDatos(j.clave) { it.copy(emulador = null) } else cambiarConsola(consola.id) { it.copy(emulador = null) }
                avisar("Listo", sonido = false)
            },
        )
        for (o in ops) lista += OpcionMenu(o.nombre, o.paquete, marca = if (o.id == actual) "Elegido" else null) {
            if (j != null) cambiarDatos(j.clave) { it.copy(emulador = o.id) } else cambiarConsola(consola.id) { it.copy(emulador = o.id) }
            avisar("${o.nombre} abrirá ${j?.titulo ?: consola.bonito}", sonido = false)
        }
        if (ops.isEmpty()) lista += OpcionMenu("No hay emuladores instalados", "Instala ${consola.sugerido}")
        lista += OpcionMenu("Volver", cierra = false) { menus = menus.dropLast(1) }
        abrirMenu(Menu("Emulador", j?.titulo ?: consola.bonito, lista))
    }

    /** Opciones de una tarjeta de la cinta (botón X sobre la consola, Recientes, Favoritos o Apps). */
    fun opcionesCategoria(c: Categoria) { abrirMenu(menuCategoria(c)) }

    /** Opciones de imagen y color que tiene TODA tarjeta de la cinta. */
    private fun opcionesTarjeta(c: Categoria, conColor: Boolean): List<OpcionMenu> = listOfNotNull(
        OpcionMenu("Cambiar la imagen de la tarjeta", if (c.imagen != null) "Tiene una imagen propia" else "Íconos, fotos y logos de las plataformas de imágenes") {
            abrirSelector(Destino.DeTarjeta(c.id))
        },
        if (c.imagen != null) OpcionMenu("Ajuste de la imagen", if (c.llena) "Llena toda la tarjeta" else "Centrada sobre el color", cierra = false) {
            cambiarConsola(c.id) { it.copy(imagenLlena = !it.imagenLlena) }
            rehacerMenu(menuCategoria(categorias.firstOrNull { it.id == c.id } ?: c))
        } else null,
        if (conColor) OpcionMenu("Cambiar el color", cierra = false) { menuColor(c) } else null,
    )

    private fun menuCategoria(c: Categoria): Menu = when (c.tipo) {
        TipoCategoria.VACIA -> Menu("Tus juegos", "Todavía no hay juegos", listOf(
            OpcionMenu("Elegir carpeta de juegos", "Se abre el selector de Android") { elegirCarpeta() },
        ) + opcionesTarjeta(c, true) + OpcionMenu("Cerrar"))
        TipoCategoria.RECIENTES -> Menu("Recientes", "Los últimos juegos que abriste", listOf(
            OpcionMenu("Limpiar la lista", "Tus horas jugadas no se borran") {
                recientesDesde = System.currentTimeMillis()
                guardar { putLong("recientesDesde", recientesDesde) }
                avisar("La lista de recientes quedó vacía", sonido = false)
            },
        ) + opcionesTarjeta(c, true) + OpcionMenu("Cerrar"))
        TipoCategoria.FAVORITOS -> Menu("Favoritos", "${c.items.size} juegos", listOf(
            OpcionMenu("Quitar todos los favoritos") {
                datos = datos.mapValues { (_, d) -> d.copy(favorito = false) }
                val d = datos
                alcance.launch(Dispatchers.IO) { almacen.guardarDatos(d) }
                avisar("Ya no hay favoritos", sonido = false)
            },
        ) + opcionesTarjeta(c, true) + OpcionMenu("Cerrar"))
        TipoCategoria.APPS -> Menu("Apps", "${c.items.size} apps", listOf(
            OpcionMenu(if (soloJuegosEnApps) "Mostrar todas las apps" else "Mostrar solo juegos de Android", cierra = false) {
                soloJuegosEnApps = !soloJuegosEnApps
                guardar { putBoolean("soloJuegos", soloJuegosEnApps) }
                rehacerMenu(menuCategoria(c))
            },
            OpcionMenu("Actualizar la lista") { alcance.launch { cargarApps(); avisar("Lista de apps al día", sonido = false) } },
        ) + opcionesTarjeta(c, true) + OpcionMenu("Cerrar"))
        TipoCategoria.CONSOLA -> {
            val consola = Consolas.porId(c.id)
            val aj = ajustesConsola[c.id] ?: AjustesConsola()
            val emu = consola?.let { Lanzador.elegida(app, it, aj.emulador)?.nombre }
            val ocultos = juegos.count { it.consolaId == c.id && datos[it.clave]?.oculto == true }
            Menu(c.nombre, "${c.items.size} juegos", listOfNotNull(
                OpcionMenu("Elegir emulador de la consola", emu ?: "No hay emulador instalado", cierra = false) { menuEmulador(null, c.id) },
                OpcionMenu("Ordenar juegos", aj.orden.texto, cierra = false) { menuOrden(c) },
                OpcionMenu("Cambiar el nombre de la tarjeta", c.nombre) {
                    teclado = Teclado("Nombre de la consola", c.nombre) { nuevo ->
                        cambiarConsola(c.id) { it.copy(nombre = nuevo.trim().takeIf { s -> s.isNotEmpty() && s != consola?.bonito }) }
                    }
                },
            ) + opcionesTarjeta(c, true) + listOfNotNull(
                OpcionMenu("Buscar juegos de nuevo en esta consola") { escanear(soloConsola = c.id) },
                OpcionMenu("Descargar las portadas que faltan") { descargarPortadas(soloConsola = c.id) },
                if (ocultos > 0) OpcionMenu(if (aj.verOcultos) "Esconder los juegos ocultos" else "Ver los juegos ocultos ($ocultos)", cierra = false) {
                    cambiarConsola(c.id) { it.copy(verOcultos = !it.verOcultos) }
                    rehacerMenu(menuCategoria(categorias.firstOrNull { it.id == c.id } ?: c))
                } else null,
                OpcionMenu("Esconder esta consola", "La recuperas en Ajustes, en «Consolas escondidas»") {
                    cambiarConsola(c.id) { it.copy(oculta = true) }
                    ci = (ci - 1).coerceAtLeast(0)
                    avisar("${c.nombre} quedó escondida", sonido = false)
                },
                OpcionMenu("Cerrar"),
            ))
        }
    }

    private fun menuOrden(c: Categoria) {
        val actual = ajustesConsola[c.id]?.orden ?: Orden.NOMBRE
        abrirMenu(Menu("Ordenar juegos", c.nombre, Orden.entries.map { o ->
            OpcionMenu(o.texto, marca = if (o == actual) "Elegido" else null) {
                cambiarConsola(c.id) { it.copy(orden = o) }
                posiciones = posiciones + (c.id to 0)
            }
        } + OpcionMenu("Volver", cierra = false) { menus = menus.dropLast(1) }))
    }

    val COLORES = listOf(
        "Morado" to 0xFF5B3FD9, "Azul" to 0xFF2453D6, "Celeste" to 0xFF1C9FD8, "Verde azulado" to 0xFF0F7F72, "Verde" to 0xFF2E8B3D,
        "Amarillo" to 0xFFF2B705, "Naranja" to 0xFFB45309, "Rojo" to 0xFFD2381F, "Rosado" to 0xFFD6336C, "Grafito" to 0xFF3B4460,
    )

    private fun menuColor(c: Categoria) {
        val actual = ajustesConsola[c.id]?.color ?: 0L
        abrirMenu(Menu("Color de la tarjeta", c.nombre, listOf(
            OpcionMenu("El de siempre", marca = if (actual == 0L) "Elegido" else null) { cambiarConsola(c.id) { it.copy(color = 0L) } },
        ) + COLORES.map { (n, col) ->
            OpcionMenu(n, marca = if (actual == col) "Elegido" else null) { cambiarConsola(c.id) { it.copy(color = col) } }
        } + OpcionMenu("Volver", cierra = false) { menus = menus.dropLast(1) }))
    }

    // ---------- Selector de imágenes ----------

    const val ARCHIVO = "rissho:archivo"
    const val QUITAR = "rissho:quitar"

    /** Abre el selector y pide imágenes a todas las plataformas a la vez; van apareciendo a medida que responden. */
    fun abrirSelector(d: Destino) {
        val c = Fuentes.claves(almacen.prefs)
        val titulo: String
        val sub: String
        val busquedas: List<Fuentes.Busqueda>
        when (d) {
            is Destino.DeJuego -> {
                val j = juegos.firstOrNull { it.clave == d.clave } ?: return
                val consola = Consolas.porId(j.consolaId) ?: return
                titulo = if (d.tipo == TipoImagen.PORTADA) "Portada" else "Imagen grande"
                sub = nombreDe(j)
                busquedas = Fuentes.paraJuego(app, j, consola, d.tipo, nombreDe(j), c)
            }
            is Destino.DeTarjeta -> {
                val cat = categorias.firstOrNull { it.id == d.id }
                val consola = Consolas.porId(d.id)
                titulo = "Imagen de la tarjeta"
                sub = cat?.nombre ?: d.id
                busquedas = Fuentes.paraTarjeta(app, d.id, consola?.bonito ?: sub, consola, c)
            }
        }
        val fijas = listOf(
            ImagenWeb(ARCHIVO, "", "Tus archivos", "Desde mis archivos"),
            ImagenWeb(QUITAR, "", "Rissho", if (d is Destino.DeTarjeta) "Sin imagen (solo color)" else "La automática"),
        )
        val token = ++selectorToken
        selector = Selector(titulo, sub, d, fijas, busquedas.map { it.nombre })
        Sonidos.tocar(S.ABRIR)
        for (bq in busquedas) alcance.launch {
            val r = withContext(Dispatchers.IO) { try { bq.correr() } catch (e: Exception) { Fallas.anotar(e); emptyList() } }
            val sel = selector ?: return@launch
            if (token != selectorToken) return@launch
            selector = sel.copy(
                opciones = (sel.opciones + r).distinctBy { it.url },
                pendientes = sel.pendientes - bq.nombre,
                buscadas = if (r.isNotEmpty()) sel.buscadas + bq.nombre else sel.buscadas,
            )
        }
    }

    private fun manejarSelector(s: Selector, b: Boton) {
        val n = s.opciones.size
        val col = columnasSelector.coerceAtLeast(1)
        fun ir(v: Int) { if (v in 0 until n && v != s.sel) { selector = s.copy(sel = v); Sonidos.tocar(S.FILA) } }
        when (b) {
            Boton.IZQ -> if (s.sel % col > 0) ir(s.sel - 1)
            Boton.DER -> if (s.sel % col < col - 1) ir(s.sel + 1)
            Boton.ARRIBA -> ir(s.sel - col)
            Boton.ABAJO -> if (s.sel + col < n) ir(s.sel + col) else if (s.sel / col < (n - 1) / col) ir(n - 1)
            Boton.A -> s.opciones.getOrNull(s.sel)?.let { elegirImagen(s, it) }
            Boton.B, Boton.X -> { selector = null; Sonidos.tocar(S.VOLVER) }
            else -> Unit
        }
    }

    fun elegirImagen(s: Selector, img: ImagenWeb) {
        when (img.url) {
            ARCHIVO -> pedirImagen { uri -> if (uri != null) aplicarImagen(s.destino, uri.toString(), "Tus archivos", "") }
            QUITAR -> quitarImagen(s.destino)
            else -> aplicarImagen(s.destino, img.url, img.fuente, img.nombre)
        }
    }

    private fun aplicarImagen(d: Destino, url: String, fuente: String, nombre: String) {
        selector = null
        Sonidos.tocar(S.ABRIR)
        alcance.launch {
            trabajo = "Guardando la imagen…"
            val ahora = System.currentTimeMillis()
            when (d) {
                is Destino.DeJuego -> {
                    val j = juegos.firstOrNull { it.clave == d.clave }
                    if (j == null) { trabajo = null; return@launch }
                    val letra = if (d.tipo == TipoImagen.PORTADA) "p" else "a"
                    val destino = File(app.filesDir, "portadas/${j.consolaId}/${Portadas.hash(j.clave)}-$letra-$ahora.img")
                    val ok = withContext(Dispatchers.IO) { Fuentes.guardar(app, url, destino) }
                    trabajo = null
                    if (!ok) { avisar("No pude bajar esa imagen. Prueba con otra."); return@launch }
                    val previo = medios[j.clave] ?: Medios()
                    val viejo = if (d.tipo == TipoImagen.PORTADA) previo.portada else previo.arte
                    if (viejo != null && viejo.contains("-$letra-")) File(viejo).delete()
                    medios = medios + (j.clave to if (d.tipo == TipoImagen.PORTADA) previo.copy(portada = destino.path) else previo.copy(arte = destino.path))
                    val todo = medios
                    launch(Dispatchers.IO) { almacen.guardarMedios(todo) }
                    avisar(if (d.tipo == TipoImagen.PORTADA) "Listo: nueva portada para ${nombreDe(j)}" else "Listo: nueva imagen grande para ${nombreDe(j)}", sonido = false)
                }
                is Destino.DeTarjeta -> {
                    val destino = File(app.filesDir, "tarjetas/${d.id}-$ahora.img")
                    val ok = withContext(Dispatchers.IO) { Fuentes.guardar(app, url, destino) }
                    trabajo = null
                    if (!ok) { avisar("No pude bajar esa imagen. Prueba con otra."); return@launch }
                    ajustesConsola[d.id]?.imagen?.let { File(it).delete() }
                    val llena = fuente == "Tus archivos" || nombre == "Cuadrada"
                    cambiarConsola(d.id) { it.copy(imagen = destino.path, imagenLlena = llena) }
                    avisar("Listo: la tarjeta tiene imagen nueva", sonido = false)
                }
            }
        }
    }

    private fun quitarImagen(d: Destino) {
        selector = null
        Sonidos.tocar(S.VOLVER)
        when (d) {
            is Destino.DeTarjeta -> {
                ajustesConsola[d.id]?.imagen?.let { File(it).delete() }
                cambiarConsola(d.id) { it.copy(imagen = null, imagenLlena = false) }
                avisar("La tarjeta vuelve a su color", sonido = false)
            }
            is Destino.DeJuego -> {
                val j = juegos.firstOrNull { it.clave == d.clave } ?: return
                val consola = Consolas.porId(j.consolaId) ?: return
                val letra = if (d.tipo == TipoImagen.PORTADA) "p" else "a"
                val previo = medios[j.clave] ?: Medios()
                val viejo = if (d.tipo == TipoImagen.PORTADA) previo.portada else previo.arte
                if (viejo != null && viejo.contains("-$letra-")) File(viejo).delete()
                alcance.launch {
                    trabajo = "Buscando la imagen automática…"
                    val auto = withContext(Dispatchers.IO) { Portadas.buscar(app, j, consola) }
                    trabajo = null
                    val actual = medios[j.clave] ?: Medios()
                    val nuevo = if (d.tipo == TipoImagen.PORTADA) actual.copy(portada = auto?.portada) else actual.copy(arte = auto?.arte)
                    medios = if (nuevo.portada == null && nuevo.arte == null) medios - j.clave else medios + (j.clave to nuevo)
                    val todo = medios
                    launch(Dispatchers.IO) { almacen.guardarMedios(todo) }
                    avisar("Listo: vuelve la imagen automática", sonido = false)
                }
            }
        }
    }

    // ---------- Cuentas de las plataformas de imágenes ----------

    private val CUENTAS = listOf(
        Triple("c_sgdb", "SteamGridDB: clave", "Gratis: steamgriddb.com › Preferencias › API"),
        Triple("c_ssUsuario", "ScreenScraper: usuario", "Tu cuenta de screenscraper.fr"),
        Triple("c_ssClave", "ScreenScraper: contraseña", "La contraseña de esa cuenta"),
        Triple("c_ssDevId", "ScreenScraper: ID de desarrollador", "Se pide en el foro de ScreenScraper"),
        Triple("c_ssDevClave", "ScreenScraper: clave de desarrollador", "Va junto al ID de desarrollador"),
        Triple("c_igdbId", "IGDB: Client ID", "Gratis creando una app en dev.twitch.tv"),
        Triple("c_igdbSecreto", "IGDB: Client Secret", "De la misma app de Twitch"),
        Triple("c_tgdb", "TheGamesDB: clave", "Se pide en el foro de thegamesdb.net"),
        Triple("c_rawg", "RAWG: clave", "Gratis en rawg.io/apidocs"),
    )

    fun menuCuentasParaFoto() = menuCuentas()

    private fun menuCuentas(): Menu = Menu(
        "Cuentas de imágenes", "Copia la clave y usa «Pegar» en el teclado",
        CUENTAS.map { (k, nombre, ayuda) ->
            val v = almacen.prefs.getString(k, "") ?: ""
            OpcionMenu(nombre, if (v.isBlank()) "Sin conectar. $ayuda" else "Guardada (termina en ${v.takeLast(4)})", marca = if (v.isBlank()) null else "Lista", cierra = false) {
                teclado = Teclado(nombre, v, max = 160) { nuevo ->
                    guardar { putString(k, nuevo.trim()) }
                    rehacerMenu(menuCuentas())
                }
            }
        } + OpcionMenu("Probar SteamGridDB", "Revisa que la clave funcione", cierra = false) {
            alcance.launch {
                val clave = almacen.prefs.getString("c_sgdb", "") ?: ""
                if (clave.isBlank()) { avisar("Primero escribe o pega la clave de SteamGridDB."); return@launch }
                trabajo = "Probando SteamGridDB…"
                val ok = withContext(Dispatchers.IO) { Fuentes.probarSgdb(clave) }
                trabajo = null
                avisar(if (ok) "SteamGridDB funciona" else "SteamGridDB no aceptó la clave. Revísala.")
            }
        } + OpcionMenu("Volver", cierra = false) { menus = menus.dropLast(1) },
    )

    // ---------- Teclado en pantalla ----------

    val FILAS_TECLADO = listOf("1234567890", "qwertyuiop", "asdfghjklñ", "zxcvbnm,.-")

    /** Tecla en (fila, col): letras, o "␣" espacio, "⌫" borrar, "✓" listo en la última fila. */
    fun tecla(fila: Int, col: Int): String = if (fila < 4) FILAS_TECLADO[fila][col].toString() else when (col) {
        in 0..2 -> "␣"
        in 3..4 -> "⌫"
        in 5..6 -> "📋"
        else -> "✓"
    }

    /** Texto copiado (para pegar claves largas en vez de escribirlas con el mando). */
    private fun pegar(): String = try {
        app.getSystemService(android.content.ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.coerceToText(app)?.toString()?.trim() ?: ""
    } catch (_: Exception) { "" }

    /** Mueve o escribe en un teclado. Devuelve el teclado nuevo, o null si se apretó «Listo» o B. */
    fun moverTeclado(t: Teclado, b: Boton): Teclado? {
        var f = t.fila
        var c = t.col
        when (b) {
            Boton.ARRIBA -> f = (f - 1).coerceAtLeast(0)
            Boton.ABAJO -> f = (f + 1).coerceAtMost(4)
            Boton.IZQ -> c = (c - 1).coerceAtLeast(0)
            Boton.DER -> c = (c + 1).coerceAtMost(9)
            Boton.X -> return t.copy(texto = t.texto.dropLast(1))
            Boton.Y -> return t.copy(texto = (t.texto + " ").take(t.max))
            Boton.START -> return null
            Boton.A -> {
                return when (val k = tecla(f, c)) {
                    "␣" -> t.copy(texto = (t.texto + " ").take(t.max))
                    "⌫" -> t.copy(texto = t.texto.dropLast(1))
                    "📋" -> pegar().let { p -> if (p.isEmpty()) { avisar("No hay nada copiado para pegar.", sonido = false); t } else t.copy(texto = (t.texto + p).take(t.max)) }
                    "✓" -> null
                    else -> t.copy(texto = (t.texto + if (t.max <= 40 && (t.texto.isEmpty() || t.texto.endsWith(" "))) k.uppercase() else k).take(t.max))
                }
            }
            else -> return t
        }
        if (f != t.fila || c != t.col) Sonidos.tocar(S.FILA)
        return t.copy(fila = f, col = c)
    }

    private fun manejarTeclado(t: Teclado, b: Boton) {
        if (b == Boton.B) { teclado = null; Sonidos.tocar(S.VOLVER); return }
        val nuevo = moverTeclado(t, b)
        if (nuevo == null) {
            teclado = null
            Sonidos.tocar(S.ABRIR)
            t.alListo(t.texto)
        } else teclado = nuevo
    }

    // ---------- Carpetas y búsqueda de juegos ----------

    fun elegirCarpeta(despues: () -> Unit = {}) {
        pedirCarpeta { uri ->
            if (uri == null) return@pedirCarpeta
            try {
                app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (_: Exception) {
                try { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (e: Exception) { Fallas.anotar(e) }
            }
            if (carpetas.none { it.uri == uri }) {
                carpetas = carpetas + CarpetaJuegos(uri, Biblioteca.nombreCarpeta(uri))
                almacen.guardarCarpetas(carpetas)
            }
            escanear(despues = despues)
        }
    }

    fun quitarCarpeta(c: CarpetaJuegos) {
        carpetas = carpetas.filter { it.uri != c.uri }
        almacen.guardarCarpetas(carpetas)
        try { app.contentResolver.releasePersistableUriPermission(c.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        escanear()
    }

    fun escanear(soloConsola: String? = null, despues: () -> Unit = {}) {
        if (carpetas.isEmpty()) { avisar("Primero elige una carpeta de juegos en Ajustes."); return }
        alcance.launch {
            trabajo = "Buscando juegos…"
            val fallidas = mutableListOf<String>()
            val nuevos = withContext(Dispatchers.IO) {
                carpetas.map { c ->
                    async {
                        try { Biblioteca.escanear(app, c.uri, soloConsola) } catch (e: Exception) {
                            Fallas.anotar(e)
                            synchronized(fallidas) { fallidas += c.nombre }
                            null
                        }
                    }
                }.awaitAll()
            }
            // Si una carpeta no respondió (SD sacada), se conservan sus juegos de antes.
            val encontrados = nuevos.filterNotNull().flatten()
            val conservar = juegos.filter { j ->
                (soloConsola != null && j.consolaId != soloConsola) ||
                    (nuevos.withIndex().any { (i, r) -> r == null && j.raiz == carpetas.getOrNull(i)?.uri })
            }
            val lista = Biblioteca.sinDuplicados(conservar + encontrados).sortedWith(compareBy<Juego>({ Consolas.orden(it.consolaId) }, { it.titulo.lowercase() }))
            val antes = juegos.size
            juegos = lista
            withContext(Dispatchers.IO) { almacen.guardarJuegos(lista) }
            trabajo = null
            when {
                fallidas.isNotEmpty() -> avisar("No pude leer: ${fallidas.joinToString()}. Si es la tarjeta SD, revisa que esté puesta.")
                lista.isEmpty() -> avisar("No encontré juegos. Rissho busca carpetas con nombre de consola (gba, snes, ps2, switch…) dentro de la carpeta elegida.")
                soloConsola == null -> avisar("Listo: ${lista.size} juegos" + (if (lista.size > antes && antes > 0) " (${lista.size - antes} nuevos)" else ""), sonido = false)
                else -> avisar("Listo: juegos al día", sonido = false)
            }
            despues()
            if (portadasAuto) descargarPortadas(silencio = true)
        }
    }

    /** Baja las portadas que faltan (4 a la vez). Lo ya buscado sin éxito no se vuelve a pedir, salvo a mano. */
    fun descargarPortadas(silencio: Boolean = false, soloConsola: String? = null) {
        if (portadasJob?.isActive == true) { if (!silencio) avisar("Ya estoy bajando portadas.", sonido = false); return }
        if (!silencio || soloConsola != null) sinPortada.removeAll { soloConsola == null || it.startsWith("$soloConsola/") }
        val pendientes = juegos.filter { (soloConsola == null || it.consolaId == soloConsola) && it.clave !in medios && it.clave !in sinPortada }
        if (pendientes.isEmpty()) { if (!silencio) avisar("Todas las portadas que hay en internet ya están.", sonido = false); return }
        val claves = Fuentes.claves(almacen.prefs)
        portadasJob = alcance.launch {
            val permiso = Semaphore(4)
            var hechas = 0
            var halladas = 0
            val nuevas = HashMap<String, Medios>()
            withContext(Dispatchers.IO) {
                pendientes.map { j ->
                    async {
                        permiso.withPermit {
                            val consola = Consolas.porId(j.consolaId)
                            var m = try { consola?.let { Portadas.buscar(app, j, it) } } catch (e: Exception) { Fallas.anotar(e); null }
                            // Sin caja en libretro (Switch, PS3...): la primera de tus plataformas o la de Wikipedia.
                            if (m?.portada == null && consola != null) try {
                                Fuentes.portadaDeRespaldo(j, consola, claves)?.let { img ->
                                    val f = File(app.filesDir, "portadas/${consola.id}/${Portadas.hash(j.clave)}-p.png")
                                    val arte = m?.arte
                                    if (Fuentes.guardar(app, img.url, f)) m = Medios(f.path, arte)
                                }
                            } catch (e: Exception) { Fallas.anotar(e) }
                            val hallado = m
                            withContext(Dispatchers.Main) {
                                hechas++
                                if (hallado != null) { nuevas[j.clave] = hallado; halladas++ } else sinPortada += j.clave
                                trabajo = "Portadas: $hechas de ${pendientes.size}"
                                if (nuevas.size >= 8) { medios = medios + nuevas; nuevas.clear() }
                            }
                        }
                    }
                }.awaitAll()
            }
            medios = medios + nuevas
            trabajo = null
            val todo = medios
            val sin = sinPortada.toSet()
            launch(Dispatchers.IO) { almacen.guardarMedios(todo) }
            guardar { putStringSet("sinPortada", sin) }
            if (!silencio || halladas > 0) avisar("Portadas listas: $halladas nuevas", sonido = false)
        }
    }

    // ---------- Actualizaciones ----------

    fun buscarActualizacion(silencio: Boolean = false) {
        alcance.launch {
            val v = withContext(Dispatchers.IO) { Actualizador.buscar() }
            if (Actualizador.hayNueva(v)) {
                versionNueva = v
                avisar("Hay una versión nueva de Rissho (${v!!.nombre}). Instálala en Ajustes.", sonido = !silencio)
            } else if (!silencio) avisar(if (v == null) "No pude revisar: ¿hay internet?" else "Tienes la última versión.", sonido = false)
        }
    }

    fun instalarActualizacion() {
        val v = versionNueva ?: return buscarActualizacion()
        if (descarga != null) return
        alcance.launch {
            descarga = 0f
            val apk = withContext(Dispatchers.IO) { Actualizador.bajar(app, v) { a -> alcance.launch { descarga = a } } }
            descarga = null
            if (apk == null) avisar("No pude bajar la versión nueva. Prueba de nuevo con internet.")
            else Actualizador.instalar(app, apk)?.let { avisar(it) }
        }
    }

    // ---------- Ajustes ----------

    fun filasAjustes(): List<FilaAjuste> {
        val ocultas = ajustesConsola.filterValues { it.oculta }.keys
        return listOf(
            FilaAjuste("Carpetas de juegos", if (carpetas.isEmpty()) "Ninguna" else "${carpetas.size}",
                "Dónde están tus juegos. Rissho busca adentro carpetas con nombre de consola (gba, snes, ps2, switch…).") { menuCarpetas() },
            FilaAjuste("Buscar juegos de nuevo", "${juegos.size} juegos", "Vuelve a revisar tus carpetas por si agregaste o borraste juegos.") { escanear() },
            FilaAjuste("Emuladores por consola", "", "Elige con qué emulador se abre cada consola. Cada juego también puede tener el suyo (botón X sobre el juego).") { menuEmuladores() },
            FilaAjuste("Vista de los juegos", vista.texto, "Cómo se ven los juegos de cada consola: fila de portadas, cuadrícula o lista con foco fijo.") {
                vista = Vista.entries[(vista.ordinal + 1) % Vista.entries.size]
                guardar { putString("vista", vista.name) }
                Sonidos.tocar(S.CAMBIO)
            },
            FilaAjuste("Tema", tema.texto, "De día es claro y de noche oscuro. En «Automático» cambia solo a las 7:00 y a las 20:00. En el inicio, el botón Y lo cambia por un rato.") {
                tema = Tema.entries[(tema.ordinal + 1) % Tema.entries.size]
                temaRapido = null
                guardar { putString("tema", tema.name) }
                Sonidos.tocar(S.CAMBIO)
            },
            FilaAjuste("Espacio personal", if (Esp.dosLados) "Dos distintos" else "El mismo a ambos lados",
                "Tu espacio aparece deslizando a la izquierda o a la derecha del inicio (o con ZL y ZR). Puede ser el mismo a ambos lados o dos distintos.") {
                Esp.dosLados = !Esp.dosLados
                guardar { putBoolean("dosLados", Esp.dosLados) }
                Sonidos.tocar(S.CAMBIO)
            },
            FilaAjuste("Sonidos al moverte", if (sonidos) "Sí" else "No", "Los pequeños sonidos al moverte, abrir y volver.") {
                sonidos = !sonidos
                Sonidos.activos = sonidos
                guardar { putBoolean("sonidos", sonidos) }
                Sonidos.tocar(S.CAMBIO)
            },
            FilaAjuste("Música de fondo", if (musicaCarpeta == null) "Sin carpeta" else if (musicaOn) "Sí" else "No",
                "Música tuya mientras eliges juego. Elige una carpeta con canciones en el panel de Música (botón de la nota, arriba).") {
                Sonidos.tocar(S.ABRIR); pantalla = Pantalla.MUSICA
            },
            FilaAjuste("Portadas automáticas", if (portadasAuto) "Sí" else "No",
                "Baja solas las portadas y capturas de tus juegos desde libretro (gratis, sin cuentas).") {
                portadasAuto = !portadasAuto
                guardar { putBoolean("portadasAuto", portadasAuto) }
                if (portadasAuto) descargarPortadas()
            },
            FilaAjuste("Cuentas de imágenes", Fuentes.claves(almacen.prefs).let { c -> listOf(c.conSgdb, c.conSs, c.conIgdb, c.conTgdb, c.conRawg).count { it } }.let { if (it == 0) "Ninguna" else "$it conectadas" },
                "Claves gratis de SteamGridDB, ScreenScraper, IGDB, TheGamesDB y RAWG para tener más portadas, artes e íconos. Sin ellas igual se usan libretro, Wikipedia y RetroArch.") { abrirMenu(menuCuentas()) },
            FilaAjuste("Descargar portadas que faltan", "", "Vuelve a buscar en internet las portadas de los juegos que no tienen.") { descargarPortadas() },
            FilaAjuste("Tu nombre", perfil.ifEmpty { "Sin nombre" }, "El nombre que aparece arriba a la izquierda.") {
                teclado = Teclado("Tu nombre", perfil) { n -> perfil = n.trim(); guardar { putString("perfil", perfil) } }
            },
            FilaAjuste("Botón para confirmar", if (nintendo) "A a la derecha (Nintendo)" else "A abajo (Xbox)",
                "Si tu consola tiene los botones como Nintendo y Rissho confirma con el botón equivocado, cambia esto.") {
                nintendo = !nintendo
                guardar { putBoolean("nintendo", nintendo) }
                Sonidos.tocar(S.CAMBIO)
            },
            FilaAjuste("Consolas escondidas", if (ocultas.isEmpty()) "Ninguna" else "${ocultas.size}", "Vuelve a mostrar en la cinta las consolas que escondiste.") { menuOcultas() },
            FilaAjuste("Usar Rissho como pantalla de inicio", "", "Abre el ajuste de Android para que al apretar Inicio aparezca Rissho.") {
                try { app.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {
                    try { app.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                }
            },
            FilaAjuste("Buscar actualizaciones", when {
                descarga != null -> "Bajando ${((descarga ?: 0f) * 100).toInt()} %"
                versionNueva != null -> "Instalar ${versionNueva?.nombre}"
                else -> "Versión ${cl.nikalbazu.rissho.BuildConfig.VERSION_NAME}"
            }, "Revisa si hay una versión nueva en GitHub y la instala (Android te pide confirmar).") {
                if (versionNueva != null) instalarActualizacion() else buscarActualizacion()
            },
            FilaAjuste("Enviar un reporte de errores", "", "Manda a Nicolás lo que falló hace poco. Las caídas se mandan solas; esto es por si algo anda raro.") {
                alcance.launch {
                    trabajo = "Enviando reporte…"
                    val ok = withContext(Dispatchers.IO) { Fallas.enviarManual(app) }
                    trabajo = null
                    avisar(if (ok) "Reporte enviado. ¡Gracias!" else "No pude enviarlo: ¿hay internet?")
                }
            },
            FilaAjuste("Acerca de Rissho", "", "Rissho ${cl.nikalbazu.rissho.BuildConfig.VERSION_NAME}. Hecho por Nikalbazu24 con Claude, a partir de Origami. Portadas de libretro-thumbnails.") {},
        )
    }

    private fun ajustes(b: Boton) {
        val filas = filasAjustes()
        when (b) {
            Boton.ARRIBA -> if (ajustesSel > 0) { ajustesSel--; Sonidos.tocar(S.FILA) }
            Boton.ABAJO -> if (ajustesSel < filas.size - 1) { ajustesSel++; Sonidos.tocar(S.FILA) }
            Boton.A -> filas.getOrNull(ajustesSel)?.accion?.invoke()
            Boton.B, Boton.START -> volverAlInicio()
            else -> Unit
        }
    }

    private fun menuCarpetas() {
        abrirMenu(Menu("Carpetas de juegos", "Elige una para quitarla", carpetas.map { c ->
            OpcionMenu(c.nombre, "Quitar esta carpeta (los juegos no se borran del equipo)", cierra = false) {
                abrirMenu(Menu("¿Quitar esta carpeta?", c.nombre, listOf(
                    OpcionMenu("Sí, quitarla") { quitarCarpeta(c) },
                    OpcionMenu("No", cierra = false) { menus = menus.dropLast(1) },
                )))
            }
        } + OpcionMenu("Agregar una carpeta", "Se abre el selector de Android") { elegirCarpeta() } +
            OpcionMenu("Volver", cierra = false) { menus = menus.dropLast(1) }))
    }

    private fun menuEmuladores() {
        val ids = juegos.map { it.consolaId }.distinct().sortedBy { Consolas.orden(it) }
        if (ids.isEmpty()) { avisar("Todavía no hay juegos: agrega una carpeta primero."); return }
        abrirMenu(Menu("Emuladores por consola", null, ids.mapNotNull { id ->
            val c = Consolas.porId(id) ?: return@mapNotNull null
            val emu = Lanzador.elegida(app, c, ajustesConsola[id]?.emulador)?.nombre
            OpcionMenu(ajustesConsola[id]?.nombre ?: c.bonito, emu ?: "Sin emulador: instala ${c.sugerido}", cierra = false) { menuEmulador(null, id) }
        } + OpcionMenu("Volver", cierra = false) { menus = menus.dropLast(1) }))
    }

    private fun menuOcultas() {
        val ocultas = ajustesConsola.filterValues { it.oculta }.keys
        if (ocultas.isEmpty()) { avisar("No hay consolas escondidas.", sonido = false); return }
        abrirMenu(Menu("Consolas escondidas", "Elige una para mostrarla", ocultas.map { id ->
            OpcionMenu(ajustesConsola[id]?.nombre ?: Consolas.porId(id)?.bonito ?: id) {
                cambiarConsola(id) { it.copy(oculta = false) }
                avisar("Se ve de nuevo en la cinta", sonido = false)
            }
        } + OpcionMenu("Volver", cierra = false) { menus = menus.dropLast(1) }))
    }

    // ---------- Buscar ----------

    val resultados: List<Item>
        get() {
            val q = Biblioteca.normalizar(busqueda)
            if (q.isEmpty()) return emptyList()
            val js = juegos.filter { Biblioteca.normalizar(nombreDe(it)).contains(q) }.sortedBy { nombreDe(it).length }.map(::itemDe)
            val ap = apps.filter { Biblioteca.normalizar(it.nombre).contains(q) }.map { Item.DeApp(it) }
            return (js + ap).take(30)
        }

    private fun buscar(b: Boton) {
        val res = resultados
        if (buscarEnResultados) {
            when (b) {
                Boton.ARRIBA -> if (buscarSel > 0) { buscarSel--; Sonidos.tocar(S.FILA) }
                Boton.ABAJO -> if (buscarSel < res.size - 1) { buscarSel++; Sonidos.tocar(S.FILA) }
                Boton.IZQ, Boton.B -> { buscarEnResultados = false; Sonidos.tocar(S.VOLVER) }
                Boton.A -> res.getOrNull(buscarSel)?.let { abrir(it) }
                Boton.X -> res.getOrNull(buscarSel)?.let { opcionesItem(it) }
                else -> Unit
            }
            return
        }
        if (b == Boton.B) { volverAlInicio(); return }
        if (b == Boton.DER && buscarTeclado.col == 9 && res.isNotEmpty()) { buscarEnResultados = true; buscarSel = 0; Sonidos.tocar(S.MOVER); return }
        val t = buscarTeclado.copy(texto = busqueda)
        val nuevo = moverTeclado(t, b)
        if (nuevo == null) {
            if (res.isNotEmpty()) { buscarEnResultados = true; buscarSel = 0 }
        } else {
            buscarTeclado = nuevo
            if (nuevo.texto != busqueda) { busqueda = nuevo.texto; buscarSel = 0 }
        }
    }

    // ---------- Capturas ----------

    private fun abrirCapturas() {
        Sonidos.tocar(S.ABRIR)
        pedirPermisoImagenes { ok ->
            if (!ok) { avisar("Para ver tus capturas, Rissho necesita permiso para ver tus fotos."); return@pedirPermisoImagenes }
            alcance.launch {
                capturas = withContext(Dispatchers.IO) { Capturas.buscar(app) }
                capturaSel = 0
                capturaAbierta = false
                pantalla = Pantalla.CAPTURAS
            }
        }
    }

    private fun capturasBoton(b: Boton) {
        val n = capturas.size
        val col = 4
        if (capturaAbierta) {
            when (b) {
                Boton.IZQ -> if (capturaSel > 0) { capturaSel--; Sonidos.tocar(S.FILA) }
                Boton.DER -> if (capturaSel < n - 1) { capturaSel++; Sonidos.tocar(S.FILA) }
                Boton.B, Boton.A -> { capturaAbierta = false; Sonidos.tocar(S.VOLVER) }
                else -> Unit
            }
            return
        }
        when (b) {
            Boton.IZQ -> if (capturaSel % col > 0) { capturaSel--; Sonidos.tocar(S.FILA) }
            Boton.DER -> if (capturaSel % col < col - 1 && capturaSel < n - 1) { capturaSel++; Sonidos.tocar(S.FILA) }
            Boton.ARRIBA -> if (capturaSel >= col) { capturaSel -= col; Sonidos.tocar(S.FILA) }
            Boton.ABAJO -> if (capturaSel + col < n) { capturaSel += col; Sonidos.tocar(S.FILA) }
            Boton.A -> if (n > 0) { capturaAbierta = true; Sonidos.tocar(S.ABRIR) }
            Boton.B -> volverAlInicio()
            else -> Unit
        }
    }

    // ---------- Música ----------

    /** Pausa o sigue la música de fondo (la pieza «Música» del espacio). */
    fun alternarMusica() = musica(Boton.A)

    private fun musica(b: Boton) {
        when (b) {
            Boton.A -> {
                if (Musica.canciones.isEmpty()) { elegirCarpetaMusica(); return }
                if (Musica.sonando) { Musica.pausar(); musicaOn = false } else { Musica.reanudar(app); musicaOn = true }
                guardar { putBoolean("musicaOn", musicaOn) }
            }
            Boton.DER, Boton.R -> if (Musica.canciones.isNotEmpty()) { Musica.tocar(app, Musica.actual + 1); musicaOn = true; guardar { putBoolean("musicaOn", true) } }
            Boton.IZQ, Boton.L -> if (Musica.canciones.isNotEmpty()) { Musica.tocar(app, Musica.actual - 1); musicaOn = true; guardar { putBoolean("musicaOn", true) } }
            Boton.X -> elegirCarpetaMusica()
            Boton.ARRIBA -> { Musica.volumen = (Musica.volumen + 0.1f).coerceAtMost(1f); Musica.reanudarVolumen(); musicaTick++ }
            Boton.ABAJO -> { Musica.volumen = (Musica.volumen - 0.1f).coerceAtLeast(0.05f); Musica.reanudarVolumen(); musicaTick++ }
            Boton.B -> volverAlInicio()
            else -> Unit
        }
    }

    fun elegirCarpetaMusica() {
        pedirCarpeta { uri ->
            if (uri == null) return@pedirCarpeta
            try { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (e: Exception) { Fallas.anotar(e) }
            musicaCarpeta = uri
            guardar { putString("musica", uri.toString()) }
            alcance.launch {
                val n = withContext(Dispatchers.IO) { Musica.cargar(app, uri) }
                if (n == 0) avisar("No encontré canciones (mp3, ogg, m4a, flac, wav) en esa carpeta.")
                else {
                    Musica.tocar(app)
                    musicaOn = true
                    guardar { putBoolean("musicaOn", true) }
                    avisar("$n canciones listas", sonido = false)
                }
            }
        }
    }

    // ---------- Bienvenida ----------

    private fun bienvenida(b: Boton) {
        when (bienvenidaPaso) {
            0 -> if (b == Boton.A) {
                Sonidos.tocar(S.ABRIR)
                bienvenidaPaso = 1
                teclado = Teclado("¿Cómo te llamas?", perfil) { n ->
                    perfil = n.trim()
                    guardar { putString("perfil", perfil) }
                    bienvenidaPaso = 2
                }
            }
            1 -> if (b == Boton.A) {
                teclado = Teclado("¿Cómo te llamas?", perfil) { n -> perfil = n.trim(); guardar { putString("perfil", perfil) }; bienvenidaPaso = 2 }
            } else if (b == Boton.X) bienvenidaPaso = 2
            2 -> when (b) {
                Boton.A -> elegirCarpeta { terminarBienvenida() }
                Boton.X -> terminarBienvenida()
                Boton.B -> bienvenidaPaso = 1
                else -> Unit
            }
        }
    }

    fun terminarBienvenida() {
        guardar { putBoolean("bienvenida", true) }
        Sonidos.tocar(S.CAMBIO)
        pantalla = Pantalla.INICIO
        zona = if (juegos.isEmpty()) Zona.CONSOLAS else Zona.JUEGOS
        ci = 0
    }
}
