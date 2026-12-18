package cl.nikalbazu.rissho

import android.app.Application
import cl.nikalbazu.rissho.audio.Sonidos
import cl.nikalbazu.rissho.estado.Fallas
import cl.nikalbazu.rissho.estado.Rissho
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder

class RisshoApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        Fallas.instalar(this)
        Rissho.iniciar(this)
        Thread { try { Sonidos.preparar(this) } catch (e: Exception) { Fallas.anotar(e) } }.start()
    }

    /** Imágenes con GIF animados (para el espacio personal). */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(ImageDecoderDecoder.Factory()) }
        .crossfade(true)
        .build()
}
