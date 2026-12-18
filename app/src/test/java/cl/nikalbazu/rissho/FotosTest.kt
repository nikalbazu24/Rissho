package cl.nikalbazu.rissho

import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.nikalbazu.rissho.data.Consolas
import cl.nikalbazu.rissho.data.DatosJuego
import cl.nikalbazu.rissho.data.Juego
import cl.nikalbazu.rissho.data.CarpetaJuegos
import cl.nikalbazu.rissho.data.Sesion
import cl.nikalbazu.rissho.estado.Boton
import cl.nikalbazu.rissho.estado.Esp
import cl.nikalbazu.rissho.estado.Pagina
import cl.nikalbazu.rissho.estado.Pantalla
import cl.nikalbazu.rissho.estado.Rissho
import cl.nikalbazu.rissho.estado.Tema
import cl.nikalbazu.rissho.estado.Vista
import cl.nikalbazu.rissho.estado.Zona
import cl.nikalbazu.rissho.ui.Raiz
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Fotos de cada pantalla de Rissho en una pantalla de 1920 × 1080 (como la Odin 2 Portal). Solo para revisar el diseño. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class FotosTest {
    @get:Rule
    val regla = createComposeRule()

    private fun juego(consola: String, titulo: String) = Juego(
        clave = "$consola/$titulo.zip", consolaId = consola, titulo = titulo, archivo = "$titulo.zip",
        uri = Uri.parse("content://prueba/$consola/$titulo"), docId = "primary:ROMs/$consola/$titulo.zip", raiz = null,
    )

    @Before
    fun preparar() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        Rissho.iniciar(ctx)
        Consolas.cargar(ctx)
        // Que termine la carga inicial antes de poner los juegos de prueba.
        Thread.sleep(1200)
        shadowOf(Looper.getMainLooper()).idle()
        val js = listOf(
            juego("gba", "Marea Lunar"), juego("gba", "Corsarios de Bruma"), juego("gba", "Pequeña Forja"), juego("gba", "Leyenda del Bosque"),
            juego("gba", "Turbo Andes"), juego("gba", "Cielo de Papel"),
            juego("snes", "Reino Cobalto"), juego("snes", "Isla Esmeralda"),
            juego("nds", "Pequeños Alquimistas"), juego("psp", "Sombra Austral"),
            juego("ps2", "Ciudad Neblina"), juego("ps2", "Eco del Volcán"),
            juego("switch", "Jardín Sideral"), juego("switch", "Kilómetro Cero"),
            juego("rpgmaker", "Leyenda de Ámbar"),
        )
        val ahora = System.currentTimeMillis()
        Rissho.juegos = js
        Rissho.datos = mapOf(
            "gba/Marea Lunar.zip" to DatosJuego(tiempo = 14 * 3600 + 1200, ultimo = ahora - 86_400_000L, sesiones = 9, favorito = true),
            "snes/Reino Cobalto.zip" to DatosJuego(tiempo = 31 * 3600, ultimo = ahora - 3_600_000L, sesiones = 22),
            "switch/Jardín Sideral.zip" to DatosJuego(tiempo = 40 * 3600, ultimo = ahora - 7_200_000L, sesiones = 30, favorito = true),
            "ps2/Ciudad Neblina.zip" to DatosJuego(tiempo = 27 * 3600, ultimo = ahora - 2 * 86_400_000L, sesiones = 12),
        )
        Rissho.sesiones = listOf(
            Sesion("gba/Marea Lunar.zip", ahora - 86_400_000L, 4200), Sesion("snes/Reino Cobalto.zip", ahora - 3_600_000L, 3000),
            Sesion("switch/Jardín Sideral.zip", ahora - 7_200_000L, 5400),
        )
        Rissho.carpetas = listOf(CarpetaJuegos(Uri.parse("content://prueba/arbol"), "Memoria interna: ROMs"))
        Rissho.perfil = "Nicolás"
        Rissho.pantalla = Pantalla.INICIO
        Rissho.tema = Tema.DIA
        Rissho.temaRapido = null
        Rissho.vista = Vista.FILA
        Rissho.menus = emptyList()
        Rissho.teclado = null
        Rissho.selector = null
        Esp.espacios = emptyMap(); Esp.grupos = emptyList(); Esp.pagina = Pagina.INICIO; Esp.dosLados = false
        Esp.edicion = false; Esp.tomada = null; Esp.catalogo = null; Esp.creador = null; Esp.abierto = null
        Esp.foco = emptyMap(); Esp.desde = emptyMap(); Esp.bateria = 82
        Rissho.trabajo = null
        Rissho.ci = 2
        Rissho.zona = Zona.JUEGOS
        Rissho.posiciones = mapOf("gba" to 1)
    }

    private fun foto(nombre: String) {
        Rissho.aviso = null
        regla.mainClock.autoAdvance = false
        regla.setContent { Raiz() }
        regla.mainClock.advanceTimeBy(1600)
        regla.onRoot().captureRoboImage("capturas/$nombre.png")
    }

    @Test fun inicio_fila() = foto("01_inicio_fila")

    @Test fun inicio_cuadricula() { Rissho.vista = Vista.CUADRICULA; foto("02_inicio_cuadricula") }

    @Test fun inicio_lista() { Rissho.vista = Vista.LISTA; Rissho.posiciones = mapOf("gba" to 2); foto("03_inicio_lista") }

    @Test fun inicio_noche() { Rissho.tema = Tema.NOCHE; foto("04_inicio_noche") }

    @Test fun consolas() { Rissho.zona = Zona.CONSOLAS; Rissho.ci = 4; foto("05_cinta_consolas") }

    @Test fun opciones_juego() { Rissho.boton(Boton.X); foto("06_opciones_juego") }

    @Test fun opciones_consola() { Rissho.zona = Zona.CONSOLAS; Rissho.boton(Boton.X); foto("07_opciones_consola") }

    @Test fun ajustes() { Rissho.pantalla = Pantalla.AJUSTES; Rissho.ajustesSel = 3; foto("08_ajustes") }

    @Test fun buscar() { Rissho.abrirBuscar(); Rissho.busqueda = "ma"; foto("09_buscar") }

    @Test fun actividad() { Rissho.pantalla = Pantalla.ACTIVIDAD; foto("10_actividad") }

    @Test fun bienvenida() { Rissho.pantalla = Pantalla.BIENVENIDA; Rissho.bienvenidaPaso = 0; foto("11_bienvenida") }

    @Test fun teclado() { Rissho.boton(Boton.X); Rissho.menus = emptyList(); Rissho.teclado = cl.nikalbazu.rissho.estado.Teclado("Nombre de este juego", "Corsarios", alListo = {}); foto("12_teclado") }

    @Test fun musica() { Rissho.pantalla = Pantalla.MUSICA; foto("13_musica") }

    @Test fun sin_juegos() { Rissho.juegos = emptyList(); Rissho.datos = emptyMap(); Rissho.carpetas = emptyList(); Rissho.ci = 0; foto("15_sin_juegos") }

    @Test fun menu_color() { Rissho.zona = Zona.CONSOLAS; Rissho.boton(Boton.X); repeat(4) { Rissho.boton(Boton.ABAJO) }; Rissho.boton(Boton.A); foto("16_menu_color") }

    @Test fun dock() { Rissho.zona = Zona.DOCK; Rissho.di = 1; Rissho.tema = Tema.NOCHE; foto("14_dock_noche") }

    @Test fun selector_imagenes() {
        fun web(u: String, m: String, f: String, n: String) = cl.nikalbazu.rissho.data.ImagenWeb(u, m, f, n)
        Rissho.selector = cl.nikalbazu.rissho.estado.Selector(
            "Portada", "Marea Lunar",
            cl.nikalbazu.rissho.estado.Destino.DeJuego("gba/Marea Lunar.zip", cl.nikalbazu.rissho.data.TipoImagen.PORTADA),
            listOf(
                web(Rissho.ARCHIVO, "", "Tus archivos", "Desde mis archivos"), web(Rissho.QUITAR, "", "Rissho", "La automática"),
                web("a", "", "libretro", "USA"), web("b", "", "libretro", "Europa"), web("c", "", "SteamGridDB", "Cuadrada"),
                web("d", "", "Wikipedia", "Portada"), web("e", "", "IGDB", ""),
            ),
            listOf("ScreenScraper", "TheGamesDB"), sel = 2, buscadas = listOf("libretro", "SteamGridDB", "Wikipedia", "IGDB"),
        )
        foto("17_selector_imagenes")
    }

    @Test fun tarjeta_con_imagen() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val f = java.io.File(ctx.filesDir, "tarjetas/gba-1.img").apply { parentFile?.mkdirs() }
        ctx.assets.open("consolas/gba.webp").use { i -> f.outputStream().use { i.copyTo(it) } }
        Rissho.ajustesConsola = Rissho.ajustesConsola + ("gba" to cl.nikalbazu.rissho.data.AjustesConsola(imagen = f.path))
        Rissho.zona = Zona.CONSOLAS
        Rissho.ci = Rissho.categorias.indexOfFirst { it.id == "gba" }
        Rissho.boton(Boton.X)
        foto("18_tarjeta_con_imagen")
    }

    @Test fun cuentas() { Rissho.pantalla = Pantalla.AJUSTES; Rissho.abrirMenu(Rissho.menuCuentasParaFoto()); foto("19_cuentas") }

    @Test fun espacio() { Esp.ir(Pagina.IZQ); foto("20_espacio") }

    @Test fun espacio_noche_derecha() { Rissho.tema = Tema.NOCHE; Esp.dosLados = true; Esp.ir(Pagina.DER); foto("21_espacio_derecha_noche") }

    @Test fun espacio_edicion() { Esp.ir(Pagina.IZQ); Esp.empezarEdicion("A", Esp.focoDe("A"), true); Rissho.aviso = null; foto("22_espacio_edicion") }

    @Test fun espacio_opciones() { Esp.ir(Pagina.IZQ); Rissho.boton(Boton.DER); Rissho.boton(Boton.X); Rissho.boton(Boton.ABAJO); foto("23_espacio_opciones_pieza") }

    @Test fun espacio_catalogo() { Esp.ir(Pagina.IZQ); Esp.catalogo = cl.nikalbazu.rissho.estado.Catalogo(5, 1); foto("24_espacio_agregar") }

    @Test fun espacio_crear_widget() { Esp.ir(Pagina.IZQ); Esp.creador = cl.nikalbazu.rissho.estado.Creador(sel = 1); foto("25_espacio_crear_widget") }

    @Test fun espacio_coleccion() { Esp.ir(Pagina.IZQ); Esp.abierto = cl.nikalbazu.rissho.estado.Abierto(Esp.grupos.first { !it.carpeta }.id, 1); foto("26_espacio_coleccion") }
}
