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
import androidx.compose.foundation.layout.aspectRatio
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
    val nivel = menus.size - 1
    val m = menus[nivel]
    // Los menús de una pieza del espacio van a un lado, para ver cómo cambia la pieza mientras eliges.
    Box(
        Modifier.fillMaxSize().background(Color(if (m.lado == 0) 0x55101430 else 0x22101430)).toque { Rissho.boton(cl.nikalbazu.rissho.estado.Boton.B) }
            .padding(horizontal = if (m.lado == 0) 0.dp else 48.dp),
        contentAlignment = when (m.lado) { -1 -> Alignment.CenterStart; 1 -> Alignment.CenterEnd; else -> Alignment.Center },
    ) {
        PanelMenu(m, nivel)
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
        Modifier.width(if (m.opciones.any { it.cambiar != null }) 520.dp else 440.dp).shadow(30.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.vidrio, forma).toque { }.padding(22.dp),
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
                    val cambiar = o.cambiar
                    if (cambiar != null) {
                        ValorConFlechas(o.marca ?: "", null, sel, { cambiar(-1) }, { cambiar(1) })
                    } else o.marca?.let {
                        Text(it, Modifier.padding(start = 10.dp), color = if (sel) Color.White else Azul, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
        }
        Text(if (m.opciones.any { it.cambiar != null }) "▲ ▼ elegir    ◀ ▶ cambiar    B volver" else "A elegir    B volver", Modifier.padding(start = 10.dp, top = 12.dp), color = p.suave, fontFamily = Sora, fontSize = 12.sp)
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
                    Tecla("Espacio", Modifier.weight(3f), t.fila == 4 && t.col in 0..2) { alTocar(4, 0) }
                    Tecla("Borrar", Modifier.weight(2f), t.fila == 4 && t.col in 3..4) { alTocar(4, 3) }
                    Tecla("Pegar", Modifier.weight(2f), t.fila == 4 && t.col in 5..6) { alTocar(4, 5) }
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

/** Selector de imágenes: todo lo que encontraron las plataformas, para elegir con el mando o con el dedo. */
@Composable
fun SelectorImagenes() {
    val s = Rissho.selector ?: return
    val p = LocalPaleta.current
    val forma = RoundedCornerShape(32.dp)
    val estado = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val cols = 5
    Rissho.columnasSelector = cols
    LaunchedEffect(s.sel) { estado.animateScrollToItem((s.sel - cols).coerceAtLeast(0)) }
    val proporcion = when (val d = s.destino) {
        is cl.nikalbazu.rissho.estado.Destino.DeJuego -> if (d.tipo == cl.nikalbazu.rissho.data.TipoImagen.PORTADA) 0.75f else 16f / 9f
        is cl.nikalbazu.rissho.estado.Destino.DeTarjeta -> 1f
    }
    Box(Modifier.fillMaxSize().background(Color(0x66101430)).toque { Rissho.boton(cl.nikalbazu.rissho.estado.Boton.B) }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(1120.dp).height(640.dp).shadow(30.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.fondo, forma).toque { }.padding(26.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(s.titulo, color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
                Spacer(Modifier.width(14.dp))
                Text(s.subtitulo, color = p.suave, fontFamily = Fredoka, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("✚ elegir    A usar esta    B cerrar", color = p.suave, fontFamily = Sora, fontSize = 13.sp)
            }
            val estadoTexto = when {
                s.pendientes.isNotEmpty() -> "Buscando en ${s.pendientes.joinToString(", ")}…"
                s.opciones.size <= 2 -> "No encontré imágenes en internet. Puedes usar una de tus archivos o conectar más plataformas en Ajustes › Cuentas de imágenes."
                else -> "${s.opciones.size - 2} imágenes de ${s.buscadas.joinToString(", ")}"
            }
            Text(estadoTexto, Modifier.padding(top = 4.dp, bottom = 14.dp), color = if (s.pendientes.isNotEmpty()) Azul else p.suave, fontFamily = Sora, fontSize = 14.sp)
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Fixed(cols), Modifier.fillMaxWidth().weight(1f), state = estado,
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            ) {
                items(s.opciones.size) { i ->
                    val img = s.opciones[i]
                    val sel = i == s.sel
                    Column(Modifier.toque { Rissho.selector = s.copy(sel = i); Rissho.elegirImagen(s, img) }) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(proporcion).anillo(sel, 18.dp).clip(RoundedCornerShape(18.dp)).background(p.chip),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (img.url) {
                                Rissho.ARCHIVO -> Icono(Trazos.CARPETA, p.tinta, 40.dp)
                                Rissho.QUITAR -> Icono("M4 12a8 8 0 1 0 16 0 8 8 0 1 0-16 0M6 6l12 12", p.tinta, 40.dp)
                                else -> coil.compose.AsyncImage(
                                    model = img.miniatura.ifEmpty { img.url }, contentDescription = img.nombre,
                                    modifier = Modifier.fillMaxSize().padding(if (img.fuente == "RetroArch" || img.fuente == "Rissho") 12.dp else 0.dp),
                                    contentScale = if (img.fuente == "RetroArch" || img.fuente == "Rissho") androidx.compose.ui.layout.ContentScale.Fit else androidx.compose.ui.layout.ContentScale.Crop,
                                )
                            }
                        }
                        Text(img.fuente, Modifier.padding(top = 6.dp), color = if (sel) Azul else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                        if (img.nombre.isNotEmpty()) Text(img.nombre, color = p.suave, fontFamily = Sora, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
