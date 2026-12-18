package cl.nikalbazu.rissho.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nikalbazu.rissho.audio.Musica
import cl.nikalbazu.rissho.data.Consolas
import cl.nikalbazu.rissho.estado.Boton
import cl.nikalbazu.rissho.estado.Item
import cl.nikalbazu.rissho.estado.Rissho
import coil.compose.AsyncImage
import java.util.Calendar

/** Encabezado común de las pantallas secundarias. */
@Composable
private fun Encabezado(titulo: String, icono: String, pista: String) {
    val p = LocalPaleta.current
    Row(Modifier.offset(48.dp, 34.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(p.pastilla).toque { Rissho.boton(Boton.B) }, contentAlignment = Alignment.Center) {
            Icono(icono, p.tinta)
        }
        Spacer(Modifier.width(16.dp))
        Text(titulo, color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 32.sp)
        Spacer(Modifier.width(20.dp))
        Text(pista, color = p.suave, fontFamily = Sora, fontSize = 13.sp)
    }
}

// ---------- Ajustes ----------

@Composable
fun Ajustes(ancho: Dp) {
    val p = LocalPaleta.current
    val filas = Rissho.filasAjustes()
    val sel = Rissho.ajustesSel.coerceIn(0, filas.size - 1)
    val scroll = rememberScrollState()
    val densidad = LocalDensity.current
    LaunchedEffect(sel) {
        val y = with(densidad) { (sel * 66).dp.toPx() }.toInt()
        val alto = with(densidad) { 520.dp.toPx() }.toInt()
        val fila = with(densidad) { 66.dp.toPx() }.toInt()
        if (y < scroll.value) scroll.animateScrollTo(y) else if (y + fila > scroll.value + alto) scroll.animateScrollTo(y + fila - alto)
    }
    Box(Modifier.fillMaxSize()) {
        Encabezado("Ajustes", Trazos.AJUSTES, "▲ ▼ elegir    A cambiar    B volver")
        val forma = RoundedCornerShape(34.dp)
        Row(Modifier.offset(48.dp, 112.dp).width(ancho - 96.dp).height(560.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1.35f).fillMaxHeight().shadow(16.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.tarjeta, forma).padding(20.dp)) {
                Column(Modifier.verticalScroll(scroll)) {
                    for ((i, f) in filas.withIndex()) {
                        val activo = i == sel
                        Row(
                            Modifier.fillMaxWidth().height(58.dp).padding(bottom = 0.dp).clip(RoundedCornerShape(16.dp))
                                .background(if (activo) Azul else Color.Transparent).toque { Rissho.ajustesSel = i; f.accion() }.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(f.titulo, Modifier.weight(1f), color = if (activo) Color.White else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 19.sp, maxLines = 1)
                            Text(f.valor, color = if (activo) Color(0xE6FFFFFF) else p.suave, fontFamily = Sora, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            Column(Modifier.weight(1f).shadow(16.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.tarjeta, forma).padding(28.dp)) {
                val f = filas[sel]
                Text(f.titulo, color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
                if (f.valor.isNotEmpty()) Box(Modifier.padding(top = 12.dp)) { Chip(f.valor) }
                Text(f.ayuda, Modifier.padding(top = 16.dp), color = p.suave, fontFamily = Sora, fontSize = 16.sp, lineHeight = 25.sp)
            }
        }
    }
}

// ---------- Buscar ----------

@Composable
fun Buscar(ancho: Dp) {
    val p = LocalPaleta.current
    val res = Rissho.resultados
    Box(Modifier.fillMaxSize()) {
        Encabezado("Buscar", Trazos.BUSCAR, "Escribe con el mando o el teclado    ▶ ir a los resultados    B volver")
        val t = Rissho.buscarTeclado.copy(texto = Rissho.busqueda)
        TecladoPanel(t, Modifier.offset(48.dp, 112.dp).width(600.dp), mostrarTitulo = false) { f, c ->
            Rissho.buscarTeclado = t.copy(fila = f, col = c)
            Rissho.buscarEnResultados = false
            Rissho.boton(Boton.A)
        }
        val forma = RoundedCornerShape(34.dp)
        Column(Modifier.offset(672.dp, 112.dp).width(ancho - 720.dp).height(560.dp).shadow(16.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.tarjeta, forma).padding(18.dp)) {
            if (res.isEmpty()) {
                Text(if (Rissho.busqueda.isBlank()) "Escribe parte del nombre de un juego o una app." else "No encontré nada con «${Rissho.busqueda}».",
                    Modifier.padding(10.dp), color = p.suave, fontFamily = Sora, fontSize = 16.sp, lineHeight = 24.sp)
            }
            val inicio = (Rissho.buscarSel - 4).coerceAtLeast(0)
            for ((k, it) in res.drop(inicio).take(7).withIndex()) {
                val i = inicio + k
                val activo = Rissho.buscarEnResultados && i == Rissho.buscarSel
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(18.dp)).background(if (activo) Azul else Color.Transparent)
                        .toque { Rissho.buscarEnResultados = true; Rissho.buscarSel = i; Rissho.abrir(it) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Portada(it, Modifier.size(56.dp), 14.dp, conTitulo = false)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(it.titulo, color = if (activo) Color.White else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when (it) { is Item.DeJuego -> Consolas.porId(it.juego.consolaId)?.bonito ?: ""; is Item.DeApp -> "App" },
                            color = if (activo) Color(0xD9FFFFFF) else p.suave, fontFamily = Sora, fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}

// ---------- Actividad ----------

@Composable
fun Actividad(ancho: Dp) {
    val p = LocalPaleta.current
    val forma = RoundedCornerShape(34.dp)
    val ahora = Calendar.getInstance()
    // Lunes de esta semana a las 00:00.
    val lunes = (ahora.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        val dia = get(Calendar.DAY_OF_WEEK)
        add(Calendar.DAY_OF_MONTH, -((dia + 5) % 7))
    }.timeInMillis
    val porDia = LongArray(7)
    for (s in Rissho.sesiones) {
        val i = ((s.inicio - lunes) / 86_400_000L).toInt()
        if (i in 0..6) porDia[i] += s.segundos
    }
    val semana = porDia.sum()
    val hoy = ((System.currentTimeMillis() - lunes) / 86_400_000L).toInt().coerceIn(0, 6)
    val dias = Rissho.sesiones.map { s -> Calendar.getInstance().apply { timeInMillis = s.inicio }.let { it.get(Calendar.YEAR) * 400 + it.get(Calendar.DAY_OF_YEAR) } }.toSet()
    var racha = 0
    val c = Calendar.getInstance()
    while (c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR) in dias) { racha++; c.add(Calendar.DAY_OF_MONTH, -1) }
    val total = Rissho.datos.values.sumOf { it.tiempo }
    val top = Rissho.juegos.filter { (Rissho.datos[it.clave]?.tiempo ?: 0L) > 0 }.sortedByDescending { Rissho.datos[it.clave]?.tiempo ?: 0L }.take(5)

    Box(Modifier.fillMaxSize()) {
        Encabezado("Actividad", Trazos.ACTIVIDAD, "B volver")
        Row(Modifier.offset(48.dp, 112.dp).width(ancho - 96.dp).height(560.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().background(p.tarjeta, forma).padding(28.dp)) {
                Text("Esta semana", color = p.suave, fontFamily = Sora, fontSize = 15.sp)
                Text(Rissho.horas(semana).replace(" jugadas", "").replace(" jugados", ""), color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 38.sp)
                if (racha > 1) Box(Modifier.padding(top = 6.dp)) { Chip("$racha días seguidos jugando") }
                val maximo = (porDia.maxOrNull() ?: 0L).coerceAtLeast(1L)
                Row(Modifier.fillMaxWidth().weight(1f).padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Bottom) {
                    for (i in 0..6) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                            val f = (porDia[i].toFloat() / maximo).coerceIn(0.02f, 1f)
                            Box(Modifier.fillMaxWidth().fillMaxHeight(f * 0.85f).clip(RoundedCornerShape(10.dp)).background(if (i == hoy) Azul else p.riel))
                            Text("LMMJVSD"[i].toString(), Modifier.padding(top = 8.dp), color = if (i == hoy) Azul else p.suave, fontFamily = Sora, fontSize = 13.sp)
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().background(p.tarjeta, forma).padding(28.dp)) {
                Text("En total", color = p.suave, fontFamily = Sora, fontSize = 15.sp)
                Text(Rissho.horas(total).replace(" jugadas", "").replace(" jugados", ""), color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 38.sp)
                Text("Lo que más juegas", Modifier.padding(top = 18.dp, bottom = 10.dp), color = p.suave, fontFamily = Sora, fontSize = 15.sp)
                if (top.isEmpty()) Text("Cuando juegues, aquí aparecen tus juegos con más horas.", color = p.suave, fontFamily = Sora, fontSize = 15.sp, lineHeight = 22.sp)
                for (j in top) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Portada(Item.DeJuego(j), Modifier.size(52.dp), 14.dp, conTitulo = false)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Rissho.nombreDe(j), color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Consolas.porId(j.consolaId)?.bonito ?: "", color = p.suave, fontFamily = Sora, fontSize = 12.sp)
                        }
                        Text(Rissho.horas(Rissho.datos[j.clave]?.tiempo ?: 0L).replace(" jugadas", "").replace(" jugados", ""), color = p.tinta, fontFamily = Sora, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

// ---------- Capturas ----------

@Composable
fun Capturas(ancho: Dp) {
    val p = LocalPaleta.current
    val lista = Rissho.capturas
    val estado = rememberLazyGridState()
    LaunchedEffect(Rissho.capturaSel) { if (lista.isNotEmpty()) estado.animateScrollToItem((Rissho.capturaSel - 4).coerceAtLeast(0)) }
    Box(Modifier.fillMaxSize()) {
        Encabezado("Capturas", Trazos.CAPTURAS, "✚ elegir    A ver en grande    B volver")
        if (lista.isEmpty()) Text(
            "No encontré capturas de pantalla. Las que saques jugando aparecen aquí.",
            Modifier.offset(48.dp, 130.dp), color = p.suave, fontFamily = Sora, fontSize = 17.sp,
        )
        LazyVerticalGrid(
            GridCells.Fixed(4), Modifier.offset(48.dp, 112.dp).width(ancho - 96.dp).height(580.dp), state = estado,
            horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        ) {
            itemsIndexed(lista) { i, uri ->
                AsyncImage(
                    uri, null,
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f).anillo(i == Rissho.capturaSel, 18.dp).clip(RoundedCornerShape(18.dp))
                        .toque { Rissho.capturaSel = i; Rissho.capturaAbierta = true },
                    contentScale = ContentScale.Crop,
                )
            }
        }
        if (Rissho.capturaAbierta) lista.getOrNull(Rissho.capturaSel)?.let { uri ->
            Box(Modifier.fillMaxSize().background(Color(0xF0000000)).toque { Rissho.capturaAbierta = false }) {
                AsyncImage(uri, null, Modifier.fillMaxSize().padding(24.dp), contentScale = ContentScale.Fit)
                Text("◀ ▶ otra    B cerrar", Modifier.align(Alignment.BottomCenter).padding(16.dp), color = Color.White, fontFamily = Sora, fontSize = 13.sp)
            }
        }
    }
}

// ---------- Música ----------

@Composable
fun PanelMusica(ancho: Dp) {
    val p = LocalPaleta.current
    @Suppress("UNUSED_VARIABLE") val tick = Rissho.musicaTick
    val forma = RoundedCornerShape(34.dp)
    Box(Modifier.fillMaxSize()) {
        Encabezado("Música de fondo", Trazos.MUSICA, "A tocar o pausar    ◀ ▶ canción    ▲ ▼ volumen    X elegir carpeta    B volver")
        Column(Modifier.offset((ancho - 640.dp) / 2, 150.dp).width(640.dp).shadow(16.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.tarjeta, forma).padding(32.dp)) {
            if (Musica.canciones.isEmpty()) {
                Text("Elige una carpeta con tus canciones", color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
                Text("Sirven mp3, ogg, m4a, flac y wav. Suenan bajito mientras eliges juego y se pausan solas al jugar.",
                    Modifier.padding(top = 10.dp), color = p.suave, fontFamily = Sora, fontSize = 15.sp, lineHeight = 23.sp)
                Box(Modifier.padding(top = 20.dp)) { BotonGrande("A", "Elegir carpeta", true) { Rissho.elegirCarpetaMusica() } }
            } else {
                Text(if (Musica.sonando) "Sonando" else "En pausa", color = p.suave, fontFamily = Sora, fontSize = 15.sp)
                Text(Musica.nombreActual ?: "", Modifier.padding(top = 4.dp), color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Canción ${Musica.actual + 1} de ${Musica.canciones.size}", Modifier.padding(top = 6.dp), color = p.suave, fontFamily = Sora, fontSize = 14.sp)
                Row(Modifier.padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Volumen", color = p.suave, fontFamily = Sora, fontSize = 14.sp)
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.width(300.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(p.riel)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(Musica.volumen).clip(RoundedCornerShape(4.dp)).background(Azul))
                    }
                }
                Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonGrande("A", if (Musica.sonando) "Pausar" else "Tocar", true) { Rissho.boton(Boton.A) }
                    BotonGrande("▶", "Siguiente", false) { Rissho.boton(Boton.DER) }
                    BotonGrande("X", "Otra carpeta", false) { Rissho.elegirCarpetaMusica() }
                }
            }
        }
    }
}

// ---------- Bienvenida ----------

@Composable
fun Bienvenida(ancho: Dp) {
    val p = LocalPaleta.current
    val forma = RoundedCornerShape(40.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.width(720.dp).shadow(24.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.tarjeta, forma).padding(44.dp)) {
            when (Rissho.bienvenidaPaso) {
                0 -> {
                    Text("Hola, esto es Rissho", color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 40.sp)
                    Text(
                        "Tus juegos ordenados por consola, con sus portadas, listos para abrir con tu emulador favorito. " +
                            "Todo se maneja con el mando: A para elegir, B para volver y X para ver las opciones de lo que tengas marcado.",
                        Modifier.padding(top = 14.dp), color = p.suave, fontFamily = Sora, fontSize = 17.sp, lineHeight = 27.sp,
                    )
                    Box(Modifier.padding(top = 28.dp)) { BotonGrande("A", "Empezar", true) { Rissho.boton(Boton.A) } }
                }
                1 -> {
                    Text("¿Cómo te llamas?", color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 36.sp)
                    Text("Tu nombre va arriba a la izquierda. Lo puedes cambiar después en Ajustes.", Modifier.padding(top = 12.dp), color = p.suave, fontFamily = Sora, fontSize = 16.sp, lineHeight = 25.sp)
                    Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BotonGrande("A", "Escribir mi nombre", true) { Rissho.boton(Boton.A) }
                        BotonGrande("X", "Saltar", false) { Rissho.boton(Boton.X) }
                    }
                }
                else -> {
                    Text("¿Dónde están tus juegos?", color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 36.sp)
                    Text(
                        "Elige la carpeta que tiene adentro una carpeta por consola (gba, snes, ps2, switch…), como en ES-DE u Origami. " +
                            "Rissho encuentra los juegos y baja sus portadas solo.",
                        Modifier.padding(top = 12.dp), color = p.suave, fontFamily = Sora, fontSize = 16.sp, lineHeight = 25.sp,
                    )
                    Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BotonGrande("A", "Elegir carpeta", true) { Rissho.boton(Boton.A) }
                        BotonGrande("X", "Más tarde", false) { Rissho.boton(Boton.X) }
                    }
                    Rissho.trabajo?.let { Text(it, Modifier.padding(top = 18.dp), color = Azul, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 17.sp) }
                }
            }
        }
    }
    if (ancho < 0.dp) Unit
}
