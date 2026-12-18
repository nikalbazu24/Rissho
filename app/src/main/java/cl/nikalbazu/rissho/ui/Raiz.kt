package cl.nikalbazu.rissho.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import cl.nikalbazu.rissho.estado.Pantalla
import cl.nikalbazu.rissho.estado.Rissho

/** Arma la pantalla que toca, con el fondo, los menús, el teclado, los avisos y la animación de abrir un juego. */
@Composable
fun Raiz() {
    val paleta = if (Rissho.esNoche) NOCHE else DIA
    CompositionLocalProvider(LocalPaleta provides paleta) {
        Lienzo { ancho, alto ->
            Box(Modifier.fillMaxSize()) {
                Fondo(paleta)
                AnimatedContent(
                    Rissho.pantalla,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                    label = "pantalla",
                ) { pantalla ->
                    when (pantalla) {
                        Pantalla.INICIO -> Paginas(ancho, alto)
                        Pantalla.AJUSTES -> Ajustes(ancho)
                        Pantalla.BUSCAR -> Buscar(ancho)
                        Pantalla.ACTIVIDAD -> Actividad(ancho)
                        Pantalla.CAPTURAS -> Capturas(ancho)
                        Pantalla.MUSICA -> PanelMusica(ancho)
                        Pantalla.BIENVENIDA -> Bienvenida(ancho)
                    }
                }
                EspacioPaneles()
                Menus()
                SelectorImagenes()
                TecladoFlotante()
                Lanzando()
                Aviso()
            }
        }
    }
}
