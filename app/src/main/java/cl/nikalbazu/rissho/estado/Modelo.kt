package cl.nikalbazu.rissho.estado

import cl.nikalbazu.rissho.data.Juego
import cl.nikalbazu.rissho.emu.App

/** Los botones del mando (o del teclado) ya traducidos. */
enum class Boton { ARRIBA, ABAJO, IZQ, DER, A, B, X, Y, L, R, ZL, ZR, START, SELECT }

enum class Pantalla { BIENVENIDA, INICIO, AJUSTES, BUSCAR, ACTIVIDAD, CAPTURAS, MUSICA }

/** Dónde está el cursor en el inicio: los botones de arriba, la cinta de consolas o los juegos. */
enum class Zona { DOCK, CONSOLAS, JUEGOS }

enum class Vista(val texto: String) { FILA("Fila de portadas"), CUADRICULA("Cuadrícula"), LISTA("Lista con foco fijo") }

enum class Tema(val texto: String) { AUTO("Automático según la hora"), DIA("Día"), NOCHE("Noche") }

enum class TipoCategoria { VACIA, RECIENTES, FAVORITOS, CONSOLA, APPS }

/** Algo que se puede abrir desde el inicio: un juego o una app. */
sealed interface Item {
    val clave: String
    val titulo: String

    data class DeJuego(val juego: Juego) : Item {
        override val clave get() = juego.clave
        override val titulo get() = juego.titulo
    }

    data class DeApp(val app: App) : Item {
        override val clave get() = "app/" + app.paquete
        override val titulo get() = app.nombre
    }
}

/** Una tarjeta de la cinta: Recientes, Favoritos, una consola o las apps. */
data class Categoria(
    val id: String,
    val nombre: String,
    val corto: String,
    val color: Long,
    val tinta: Long,
    val tipo: TipoCategoria,
    val items: List<Item>,
    /** Imagen elegida para la tarjeta (ruta) y si la llena entera. */
    val imagen: String? = null,
    val llena: Boolean = false,
)

/** Una opción de un menú (opciones de un juego, de una consola, elegir emulador...). */
data class OpcionMenu(
    val texto: String,
    val detalle: String? = null,
    /** Marca a la derecha («Elegido», «Sí»...). */
    val marca: String? = null,
    /** Si es false, elegirla deja el menú abierto (para submenús o ajustes que se cambian ahí mismo). */
    val cierra: Boolean = true,
    /** Para opciones con valor («Tamaño: 2 × 2»): ◀ ▶ lo cambian sin cerrar el menú. */
    val cambiar: ((Int) -> Unit)? = null,
    /** Va al final para poder escribirla como `OpcionMenu("Texto") { ... }`. */
    val accion: (() -> Unit)? = null,
)

/** [lado]: 0 al centro, -1 pegado a la izquierda, 1 a la derecha (para ver la pieza que se está cambiando). */
data class Menu(val titulo: String, val subtitulo: String? = null, val opciones: List<OpcionMenu>, val sel: Int = 0, val lado: Int = 0)

/** Teclado en pantalla para escribir con el mando. */
data class Teclado(val titulo: String, val texto: String, val fila: Int = 1, val col: Int = 0, val max: Int = 40, val alListo: (String) -> Unit)

/** Qué imagen se está eligiendo en el selector. */
sealed interface Destino {
    data class DeJuego(val clave: String, val tipo: cl.nikalbazu.rissho.data.TipoImagen) : Destino
    data class DeTarjeta(val id: String) : Destino
}

/**
 * Selector de imágenes: lo encontrado en todas las plataformas, más «Desde mis archivos» y «Volver a la de siempre».
 * [pendientes]: plataformas que todavía están buscando.
 */
data class Selector(
    val titulo: String,
    val subtitulo: String,
    val destino: Destino,
    val opciones: List<cl.nikalbazu.rissho.data.ImagenWeb>,
    val pendientes: List<String>,
    val sel: Int = 0,
    val buscadas: List<String> = emptyList(),
)

/** Una fila de Ajustes. */
data class FilaAjuste(val titulo: String, val valor: String = "", val ayuda: String, val accion: () -> Unit)
