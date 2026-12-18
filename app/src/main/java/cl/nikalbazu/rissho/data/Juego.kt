package cl.nikalbazu.rissho.data

import android.net.Uri

/** Un juego encontrado en las carpetas de la persona. */
data class Juego(
    /** Identificador estable: "consola/archivo". */
    val clave: String,
    val consolaId: String,
    val titulo: String,
    val archivo: String,
    /** URI del archivo dentro de la carpeta elegida (con permiso persistente). */
    val uri: Uri,
    val docId: String,
    /** Carpeta elegida donde está (para rutas y archivos vecinos). */
    val raiz: Uri?,
    /** Portada que venía junto al juego (carpeta covers, media...). */
    val portadaLocal: Uri? = null,
    /** El juego es una carpeta (PS3, Wii U, fan games), no un archivo. */
    val esCarpeta: Boolean = false,
) {
    /** Tipo para elegir emulador: la extensión del archivo o "carpeta". */
    val tipo: String
        get() = if (esCarpeta) "carpeta" else archivo.substringAfterLast('.', "").lowercase()
}

/** Lo que Rissho recuerda de cada juego. */
data class DatosJuego(
    /** Segundos jugados en total. */
    val tiempo: Long = 0L,
    /** Última vez que se jugó (milisegundos). */
    val ultimo: Long = 0L,
    /** Veces que se jugó (sesiones de más de 15 segundos). */
    val sesiones: Int = 0,
    val favorito: Boolean = false,
    /** Emulador solo para este juego (null = el de la consola). */
    val emulador: String? = null,
    /** Oculto de su consola (se ve en «Ocultos» dentro de las opciones de la consola). */
    val oculto: Boolean = false,
    /** Nombre propio que la persona le puso (null = el del archivo). */
    val nombre: String? = null,
)

/** Imágenes descargadas para un juego (rutas dentro de la app). */
data class Medios(val portada: String? = null, val arte: String? = null)

/** Lo que la persona eligió para cada consola. */
data class AjustesConsola(
    /** Emulador elegido (id de la opción de Lanzador) o null = automático. */
    val emulador: String? = null,
    /** Cómo se ordenan sus juegos. */
    val orden: Orden = Orden.NOMBRE,
    /** Consola escondida de la cinta (se recupera en Ajustes › Consolas). */
    val oculta: Boolean = false,
    /** Nombre propio para la tarjeta (null = el de siempre). */
    val nombre: String? = null,
    /** Color propio 0xAARRGGBB (0 = el de siempre). */
    val color: Long = 0L,
    /** Ver también los juegos ocultos de esta consola. */
    val verOcultos: Boolean = false,
    /** Imagen propia de la tarjeta (ruta dentro de la app) o null = solo color y nombre. */
    val imagen: String? = null,
    /** La imagen llena toda la tarjeta (true) o va centrada sobre el color (false, para íconos y fotos recortadas). */
    val imagenLlena: Boolean = false,
)

enum class Orden(val texto: String) {
    NOMBRE("Por nombre"),
    RECIENTES("Jugados hace poco primero"),
    MAS_JUGADOS("Más jugados primero"),
    FAVORITOS("Favoritos primero"),
}

/** Una carpeta de juegos elegida por la persona. */
data class CarpetaJuegos(val uri: Uri, val nombre: String)

/** Una partida jugada (para la actividad de la semana). */
data class Sesion(val clave: String, val inicio: Long, val segundos: Long)
