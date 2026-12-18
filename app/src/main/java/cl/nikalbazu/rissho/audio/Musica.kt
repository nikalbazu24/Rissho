package cl.nikalbazu.rissho.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.DocumentsContract
import cl.nikalbazu.rissho.estado.Fallas

/** Una canción de la carpeta de música que eligió la persona. */
data class Cancion(val uri: Uri, val nombre: String)

/**
 * Música de fondo mientras eliges juego: canciones de una carpeta tuya (mp3, ogg, m4a, flac, wav).
 * Se pausa sola al abrir un juego y vuelve al regresar a Rissho.
 */
object Musica {
    private val FORMATOS = setOf("mp3", "ogg", "m4a", "aac", "flac", "wav", "opus")
    private var reproductor: MediaPlayer? = null
    var canciones: List<Cancion> = emptyList()
        private set
    var actual: Int = -1
        private set
    var sonando: Boolean = false
        private set
    /** Lo llama Rissho para redibujar el panel de música. */
    var alCambiar: () -> Unit = {}
    var volumen = 0.35f

    fun cargar(ctx: Context, carpeta: Uri?): Int {
        detener()
        canciones = emptyList()
        if (carpeta == null) return 0
        canciones = try {
            val raiz = DocumentsContract.getTreeDocumentId(carpeta)
            val hijos = DocumentsContract.buildChildDocumentsUriUsingTree(carpeta, raiz)
            val lista = mutableListOf<Cancion>()
            ctx.contentResolver.query(hijos, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val nombre = c.getString(1) ?: continue
                    if (nombre.substringAfterLast('.', "").lowercase() in FORMATOS) {
                        lista += Cancion(DocumentsContract.buildDocumentUriUsingTree(carpeta, id), nombre.substringBeforeLast('.'))
                    }
                }
            }
            lista.shuffled()
        } catch (e: Exception) {
            Fallas.anotar(e)
            emptyList()
        }
        actual = if (canciones.isEmpty()) -1 else 0
        alCambiar()
        return canciones.size
    }

    fun tocar(ctx: Context, indice: Int = actual) {
        if (canciones.isEmpty()) return
        val i = Math.floorMod(indice, canciones.size)
        detener()
        actual = i
        try {
            reproductor = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(ctx.applicationContext, canciones[i].uri)
                setVolume(volumen, volumen)
                setOnCompletionListener { tocar(ctx, actual + 1) }
                setOnErrorListener { _, _, _ -> tocar(ctx, actual + 1); true }
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
            sonando = true
        } catch (e: Exception) {
            Fallas.anotar(e)
            sonando = false
        }
        alCambiar()
    }

    fun pausar() {
        try { reproductor?.takeIf { it.isPlaying }?.pause() } catch (_: Exception) {}
        sonando = false
        alCambiar()
    }

    fun reanudar(ctx: Context) {
        val r = reproductor
        if (r == null) { tocar(ctx); return }
        try { r.start(); sonando = true } catch (_: Exception) { tocar(ctx) }
        alCambiar()
    }

    fun reanudarVolumen() {
        try { reproductor?.setVolume(volumen, volumen) } catch (_: Exception) {}
    }

    fun detener() {
        try { reproductor?.release() } catch (_: Exception) {}
        reproductor = null
        sonando = false
    }

    val nombreActual: String? get() = canciones.getOrNull(actual)?.nombre
}
