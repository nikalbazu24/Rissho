package cl.nikalbazu.rissho

import android.app.Application
import cl.nikalbazu.rissho.audio.Sonidos
import cl.nikalbazu.rissho.estado.Fallas
import cl.nikalbazu.rissho.estado.Rissho

class RisshoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Fallas.instalar(this)
        Rissho.iniciar(this)
        Thread { try { Sonidos.preparar(this) } catch (e: Exception) { Fallas.anotar(e) } }.start()
    }
}
