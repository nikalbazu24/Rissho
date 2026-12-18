package cl.nikalbazu.rissho.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nikalbazu.rissho.estado.Menu
import cl.nikalbazu.rissho.estado.Rissho
import cl.nikalbazu.rissho.estado.Teclado

/** Menús de opciones: panel de vidrio al centro, con el fondo atenuado. Los submenús se apilan encima. */
@Composable
fun Menus() {
    val menus = Rissho.menus
    if (menus.isEmpty()) return
    val p = LocalPaleta.current
    Box(Modifier.fillMaxSize().background(Color(0x55101430)).toque { Rissho.boton(cl.nikalbazu.rissho.estado.Boton.B) }, contentAlignment = Alignment.Center) {
        val nivel = menus.size - 1
        PanelMenu(menus[nivel], nivel)
    }
    if (p.noche) Unit
}

@Composable
private fun PanelMenu(m: Menu, nivel: Int) {
    val p = LocalPaleta.current
    val forma = RoundedCornerShape(30.dp)
    val scroll = rememberScrollState()
    val densidad = LocalDensity.current
    LaunchedEffect(m.sel, m.opciones.size) {
        // Que la opción elegida siempre se vea (cada fila mide unos 58 de alto).
        val y = with(densidad) { (m.sel * 58).dp.toPx() }.toInt()
        val alto = with(densidad) { 420.dp.toPx() }.toInt()
        if (y < scroll.value) scroll.animateScrollTo(y)
        else if (y + with(densidad) { 58.dp.toPx() }.toInt() > scroll.value + alto) scroll.animateScrollTo(y - alto + with(densidad) { 58.dp.toPx() }.toInt())
    }
    Column(
        Modifier.width(440.dp).shadow(30.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.vidrio, forma).toque { }.padding(22.dp),
    ) {
        Text(m.titulo, Modifier.padding(start = 10.dp, end = 10.dp), color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        m.subtitulo?.let { Text(it, Modifier.padding(start = 10.dp, top = 2.dp), color = p.suave, fontFamily = Sora, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(scroll)) {
            for ((i, o) in m.opciones.withIndex()) {
                val sel = i == m.sel
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (sel) Azul else Color.Transparent)
                        .toque { Rissho.elegirOpcion(nivel, i) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(o.texto, color = if (sel) Color.White else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        o.detalle?.let {
                            Text(it, color = if (sel) Color(0xD9FFFFFF) else p.suave, fontFamily = Sora, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    o.marca?.let {
                        Text(it, Modifier.padding(start = 10.dp), color = if (sel) Color.White else Azul, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
        }
        Text("A elegir    B volver", Modifier.padding(start = 10.dp, top = 12.dp), color = p.suave, fontFamily = Sora, fontSize = 12.sp)
    }
}

/** Teclado en pantalla (para escribir nombres con el mando). */
@Composable
fun TecladoFlotante() {
    val t = Rissho.teclado ?: return
    Box(Modifier.fillMaxSize().background(Color(0x66101430)), contentAlignment = Alignment.Center) {
        TecladoPanel(t, Modifier.width(640.dp), mostrarTitulo = true) { f, c ->
            Rissho.teclado = t.copy(fila = f, col = c)
            Rissho.boton(cl.nikalbazu.rissho.estado.Boton.A)
        }
    }
}

@Composable
fun TecladoPanel(t: Teclado, modifier: Modifier, mostrarTitulo: Boolean, alTocar: (Int, Int) -> Unit) {
    val p = LocalPaleta.current
    val forma = RoundedCornerShape(30.dp)
    Column(modifier.shadow(24.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.vidrio, forma).toque { }.padding(22.dp)) {
        if (mostrarTitulo) Text(t.titulo, color = p.suave, fontFamily = Sora, fontSize = 14.sp)
        Box(Modifier.padding(top = 8.dp, bottom = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.chip).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(t.texto + "│", color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 24.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        for (f in 0..4) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (f < 4) {
                    for (c in 0..9) Tecla(Rissho.tecla(f, c).uppercase(), Modifier.weight(1f), t.fila == f && t.col == c) { alTocar(f, c) }
                } else {
                    Tecla("Espacio", Modifier.weight(4f), t.fila == 4 && t.col in 0..3) { alTocar(4, 0) }
                    Tecla("Borrar", Modifier.weight(3f), t.fila == 4 && t.col in 4..6) { alTocar(4, 4) }
                    Tecla("Listo", Modifier.weight(3f), t.fila == 4 && t.col in 7..9, principal = true) { alTocar(4, 7) }
                }
            }
        }
        Text("A escribir    X borrar    Y espacio    Start listo    B cancelar", Modifier.padding(top = 6.dp), color = p.suave, fontFamily = Sora, fontSize = 12.sp)
    }
}

@Composable
private fun Tecla(texto: String, modifier: Modifier, sel: Boolean, principal: Boolean = false, alTocar: () -> Unit) {
    val p = LocalPaleta.current
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(if (sel) Azul else if (principal) p.riel else p.chip).toque(alTocar),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, color = if (sel) Color.White else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 18.sp)
    }
}

/** Aviso corto arriba al centro. */
@Composable
fun Aviso() {
    val p = LocalPaleta.current
    val texto = Rissho.aviso
    Box(Modifier.fillMaxWidth().offset(0.dp, 86.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(texto != null, enter = fadeIn() + slideInVertically { -it / 2 }, exit = fadeOut() + slideOutVertically { -it / 2 }) {
            Text(
                texto ?: "", Modifier.widthIn(max = 760.dp).shadow(12.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Azul)
                    .padding(horizontal = 22.dp, vertical = 11.dp),
                color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 16.sp, textAlign = TextAlign.Center,
            )
        }
    }
    if (p.noche) Unit
}

/** Al abrir un juego, su portada crece hasta llenar la pantalla (como en Cocoon), y recién ahí se abre el emulador. */
@Composable
fun Lanzando() {
    val item = Rissho.lanzando ?: return
    val crece = remember(item.clave) { Animatable(0.3f) }
    LaunchedEffect(item.clave) { crece.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize().graphicsLayer { scaleX = crece.value; scaleY = crece.value; alpha = 0.3f + 0.7f * ((crece.value - 0.3f) / 0.7f) }) {
        Portada(item, Modifier.fillMaxSize(), 0.dp, ancha = true, conTitulo = false)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 64.dp, bottom = 60.dp)) {
            Text("Abriendo", color = Color(0xE6FFFFFF), fontFamily = Sora, fontSize = 20.sp)
            Text(item.titulo, color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 64.sp, lineHeight = 66.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
