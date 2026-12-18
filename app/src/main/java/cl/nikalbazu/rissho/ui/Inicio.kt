package cl.nikalbazu.rissho.ui

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nikalbazu.rissho.data.Consolas
import cl.nikalbazu.rissho.emu.Lanzador
import cl.nikalbazu.rissho.estado.Categoria
import cl.nikalbazu.rissho.estado.Item
import cl.nikalbazu.rissho.estado.Rissho
import cl.nikalbazu.rissho.estado.TipoCategoria
import cl.nikalbazu.rissho.estado.Vista
import cl.nikalbazu.rissho.estado.Zona
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** La pantalla principal: la mezcla de Plaza (tarjetas, dock, perfil) y Cinta (cinta de consolas y detalle). */
@Composable
fun Inicio(ancho: Dp, alto: Dp) {
    val p = LocalPaleta.current
    val cats = Rissho.categorias
    val ci = Rissho.ci.coerceIn(0, (cats.size - 1).coerceAtLeast(0))
    val cat = cats.getOrNull(ci)
    val zona = Rissho.zona
    val izqDetalle = ancho - 568.dp

    Box(Modifier.fillMaxSize()) {
        BarraSuperior(ancho)

        // ---------- Cinta de consolas ----------
        val ancla = 144.dp
        for ((i, c) in cats.withIndex()) {
            val d = i - ci
            if (d < -2 || ancla + (d * 156).dp > ancho + 160.dp) continue
            key(c.id) {
                val objetivo = ancla + (d * 156).dp + if (d > 0) 26.dp else if (d < 0) (-26).dp else 0.dp
                val x by animateDpAsState(objetivo, tween(400, delayMillis = abs(d) * 30, easing = FastOutSlowInEasing), label = "x")
                val esc by animateFloatAsState(if (d == 0) 1.15f else 1f, spring(dampingRatio = 0.62f, stiffness = 420f), label = "esc")
                val alfa = if (d < -1) 0f else if (d < 0) 0.4f else 1f
                TarjetaConsola(
                    c, Modifier.offset(x, 100.dp).size(132.dp).scale(esc).graphicsLayer { alpha = alfa },
                    activo = d == 0 && zona == Zona.CONSOLAS, elegida = d == 0,
                ) {
                    if (d == 0) { Rissho.zona = Zona.CONSOLAS; Rissho.opcionesCategoria(c) } else { Rissho.ci = i; Rissho.zona = Zona.CONSOLAS }
                }
            }
        }
        if (cat != null) Text(
            cat.nombre, Modifier.offset(30.dp, 252.dp).width(360.dp), color = p.tinta, fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold, fontSize = 20.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )

        // ---------- Juegos de la consola ----------
        val areaAncho = izqDetalle - 20.dp - 132.dp
        if (cat == null || cat.items.isEmpty()) SinJuegos(Modifier.offset(150.dp, 300.dp).width(areaAncho - 20.dp))
        else when (Rissho.vista) {
            Vista.FILA -> Fila(cat, areaAncho)
            Vista.CUADRICULA -> Cuadricula(cat, areaAncho)
            Vista.LISTA -> Lista(cat, areaAncho)
        }

        // ---------- Detalle ----------
        val item = Rissho.itemActual
        if (item != null) Detalle(item, Modifier.offset(izqDetalle, 276.dp).width(520.dp))
        else Ayuda(Modifier.offset(izqDetalle, 276.dp).width(520.dp))

        Pistas(Modifier.align(Alignment.BottomStart).padding(start = 32.dp, bottom = 14.dp))
    }
}

@Composable
private fun TarjetaConsola(c: Categoria, modifier: Modifier, activo: Boolean, elegida: Boolean, alTocar: () -> Unit) {
    val p = LocalPaleta.current
    val forma = RoundedCornerShape(34.dp)
    Box(
        modifier.anillo(activo, 34.dp)
            .shadow(if (elegida) 14.dp else 3.dp, forma, ambientColor = p.sombra, spotColor = p.sombra)
            .background(p.ficha, forma).toque(alTocar).padding(9.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color(c.color)), contentAlignment = Alignment.Center) {
                val img = c.imagen
                val dibujo = remember(img) { img?.let { imagenLocal(it, 360) } }
                if (dibujo != null) {
                    androidx.compose.foundation.Image(
                        bitmap = dibujo, contentDescription = c.nombre,
                        modifier = if (c.llena) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(10.dp),
                        contentScale = if (c.llena) ContentScale.Crop else ContentScale.Fit,
                    )
                } else {
                    val t = c.corto
                    Text(
                        t, color = Color(c.tinta), fontFamily = Fredoka, fontWeight = FontWeight.Bold,
                        fontSize = when { t.length <= 4 -> 26.sp; t.length <= 6 -> 21.sp; else -> 16.sp }, maxLines = 1,
                    )
                }
            }
            val n = c.items.size
            val unidad = when (c.tipo) { TipoCategoria.APPS -> if (n == 1) "app" else "apps"; else -> if (n == 1) "juego" else "juegos" }
            Text("$n $unidad", Modifier.padding(start = 4.dp, top = 5.dp), color = p.suave, fontFamily = Fredoka, fontSize = 13.sp, maxLines = 1)
        }
    }
}

// ---------- Las tres vistas de juegos ----------

@Composable
private fun Fila(cat: Categoria, areaAncho: Dp) {
    val p = LocalPaleta.current
    val pos = Rissho.posicion(cat)
    val activa = Rissho.zona == Zona.JUEGOS
    val desplazo by animateFloatAsState(max(0, pos - 2).toFloat(), tween(320, easing = FastOutSlowInEasing), label = "fila")
    Box(Modifier.offset(132.dp, 290.dp).width(areaAncho).height(396.dp).clip(RoundedCornerShape(0.dp))) {
        val desde = max(0, floor(desplazo).toInt() - 1)
        val hasta = min(cat.items.size - 1, desde + (areaAncho.value / 184f).toInt() + 3)
        for (i in desde..hasta) {
            val it = cat.items[i]
            key(it.clave) {
                val sel = i == pos
                val alza by animateDpAsState(if (sel) 16.dp else 24.dp, tween(220), label = "alza")
                Column(Modifier.offset(12.dp + ((i - desplazo) * 184f).dp, alza).width(160.dp).toque { tocar(cat, i) }) {
                    Portada(it, Modifier.size(160.dp).anillo(sel && activa, 32.dp), 32.dp, conTitulo = false)
                    Text(
                        it.titulo, Modifier.padding(top = 8.dp, start = 4.dp), color = p.tinta, fontFamily = Fredoka,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, fontSize = 16.sp, lineHeight = 18.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun Cuadricula(cat: Categoria, areaAncho: Dp) {
    val pos = Rissho.posicion(cat)
    val activa = Rissho.zona == Zona.JUEGOS
    val col = max(1, ((areaAncho.value - 12f + 26f) / 186f).toInt())
    Rissho.columnas = col
    val filaSel = pos / col
    val desplazo by animateFloatAsState(max(0, filaSel - 1).toFloat(), tween(320, easing = FastOutSlowInEasing), label = "rejilla")
    Box(Modifier.offset(132.dp, 290.dp).width(areaAncho).height(396.dp)) {
        val desdeFila = max(0, floor(desplazo).toInt() - 1)
        for (fila in desdeFila..desdeFila + 3) {
            for (c in 0 until col) {
                val i = fila * col + c
                if (i >= cat.items.size) break
                val it = cat.items[i]
                key(it.clave) {
                    val sel = i == pos
                    Box(Modifier.offset((12 + c * 186).dp, (14f + (fila - desplazo) * 196f).dp).size(160.dp).toque { tocar(cat, i) }) {
                        Portada(it, Modifier.fillMaxSize().anillo(sel && activa, 32.dp), 32.dp, conTitulo = false)
                        Box(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xC70A0E1E)))).padding(start = 14.dp, end = 10.dp, top = 26.dp, bottom = 12.dp),
                        ) {
                            Text(it.titulo, color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Lista(cat: Categoria, areaAncho: Dp) {
    val p = LocalPaleta.current
    val pos = Rissho.posicion(cat)
    val activa = Rissho.zona == Zona.JUEGOS
    val pa by animateFloatAsState(pos.toFloat(), tween(300, easing = FastOutSlowInEasing), label = "lista")
    Box(Modifier.offset(150.dp, 280.dp).width(areaAncho).height(420.dp)) {
        val desde = max(0, floor(pa).toInt() - 2)
        val hasta = min(cat.items.size - 1, desde + 6)
        for (i in desde..hasta) {
            val it = cat.items[i]
            val d = i - pa
            if (d < -1.6f || d > 3.2f) continue
            key(it.clave) {
                val cerca = (1f - min(1f, abs(d)))
                val tam = 64f + 60f * cerca
                val y = 100f + d * 84f + (if (d > 0) 60f * min(d, 1f) else 0f)
                val sel = i == pos
                Row(
                    Modifier.offset(0.dp, y.dp).fillMaxWidth().graphicsLayer { alpha = if (d < 0) 0.5f + 0.5f * cerca else 1f }.toque { tocar(cat, i) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Portada(it, Modifier.size(tam.dp).anillo(sel && activa, (18f + 12f * cerca).dp), (18f + 12f * cerca).dp, conTitulo = false)
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            it.titulo, color = p.tinta, fontFamily = Fredoka, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = (18f + 8f * cerca).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(subtituloCorto(it), color = p.suave, fontFamily = Sora, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private fun tocar(cat: Categoria, i: Int) {
    val pos = Rissho.posicion(cat)
    if (i == pos && Rissho.zona == Zona.JUEGOS) cat.items.getOrNull(i)?.let { Rissho.abrir(it) }
    else {
        Rissho.posiciones = Rissho.posiciones + (cat.id to i)
        Rissho.zona = Zona.JUEGOS
    }
}

private fun subtituloCorto(it: Item): String = when (it) {
    is Item.DeJuego -> {
        val consola = Consolas.porId(it.juego.consolaId)?.bonito ?: ""
        val d = Rissho.datos[it.juego.clave]
        if (d != null && d.ultimo > 0) "$consola, jugado ${Rissho.ultimaVez(it.juego.clave)}" else consola
    }
    is Item.DeApp -> if (it.app.esJuego) "Juego de Android" else "App"
}

// ---------- Tarjeta de detalle ----------

@Composable
private fun Detalle(item: Item, modifier: Modifier) {
    val p = LocalPaleta.current
    val ctx = LocalContext.current
    val forma = RoundedCornerShape(34.dp)
    val juego = (item as? Item.DeJuego)?.juego
    val d = juego?.let { Rissho.datos[it.clave] }
    val sub = remember(item.clave, Rissho.ajustesConsola, d?.emulador) {
        when (item) {
            is Item.DeJuego -> {
                val c = Consolas.porId(item.juego.consolaId)
                val emu = c?.let { Lanzador.elegida(ctx, it, d?.emulador ?: Rissho.ajustesConsola[it.id]?.emulador, item.juego.tipo)?.nombre }
                (Rissho.ajustesConsola[item.juego.consolaId]?.nombre ?: c?.bonito ?: "") +
                    if (emu != null) ". Se abre con $emu." else ". Falta instalar ${c?.sugerido ?: "un emulador"}."
            }
            is Item.DeApp -> if (item.app.esJuego) "Juego de Android" else "App de Android"
        }
    }
    Column(modifier.shadow(18.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.tarjeta, forma).padding(18.dp)) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            Portada(item, Modifier.fillMaxSize(), 24.dp, ancha = true)
            if (juego != null && Rissho.ultimoJugado == juego.clave && (d?.ultimo ?: 0L) > 0L) Text(
                "Jugado ${Rissho.ultimaVez(juego.clave)}", Modifier.padding(14.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xB3101428)).padding(horizontal = 12.dp, vertical = 5.dp),
                color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            )
        }
        Text(item.titulo, Modifier.padding(top = 12.dp), color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 30.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, Modifier.padding(top = 6.dp), color = p.suave, fontFamily = Sora, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (juego != null) {
                Chip(Rissho.horas(d?.tiempo ?: 0L))
                if ((d?.sesiones ?: 0) > 0) Chip("${d?.sesiones} partidas")
                if (d?.favorito == true) Chip("♥ Favorito")
            } else Chip(if ((item as Item.DeApp).app.esJuego) "Juego" else "App")
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonGrande("A", if (juego == null) "Abrir" else "Jugar", principal = true) { Rissho.abrir(item) }
            BotonGrande("X", "Opciones", principal = false) { Rissho.opcionesItem(item) }
        }
    }
}

@Composable
fun Chip(texto: String) {
    val p = LocalPaleta.current
    Text(
        texto, Modifier.clip(RoundedCornerShape(12.dp)).background(p.chip).padding(horizontal = 12.dp, vertical = 7.dp),
        color = p.tinta, fontFamily = Sora, fontSize = 14.sp, maxLines = 1,
    )
}

@Composable
fun BotonGrande(letra: String, texto: String, principal: Boolean, alTocar: () -> Unit) {
    val p = LocalPaleta.current
    Row(
        Modifier.height(46.dp).clip(RoundedCornerShape(23.dp)).background(if (principal) Azul else p.chip).toque(alTocar).padding(start = 10.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(if (principal) Color.White else p.riel), contentAlignment = Alignment.Center) {
            Text(letra, color = if (principal) Azul else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(texto, color = if (principal) Color.White else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
    }
}

@Composable
private fun SinJuegos(modifier: Modifier) {
    val p = LocalPaleta.current
    val sinCarpetas = Rissho.carpetas.isEmpty()
    Column(modifier) {
        Text(if (sinCarpetas) "Aún no hay juegos" else "Esta lista está vacía", color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
        Text(
            if (sinCarpetas) "Elige la carpeta donde guardas tus juegos y Rissho los ordena por consola."
            else "Cuando haya algo aquí, lo verás en esta fila.",
            Modifier.padding(top = 8.dp), color = p.suave, fontFamily = Sora, fontSize = 15.sp, lineHeight = 22.sp,
        )
        if (sinCarpetas) Box(Modifier.padding(top = 18.dp)) { BotonGrande("A", "Elegir carpeta de juegos", true) { Rissho.elegirCarpeta() } }
    }
}

@Composable
private fun Ayuda(modifier: Modifier) {
    val p = LocalPaleta.current
    val forma = RoundedCornerShape(34.dp)
    Column(modifier.background(p.tarjeta, forma).padding(24.dp)) {
        Text("Cómo ordenar tus juegos", color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Text(
            "Dentro de tu carpeta de juegos, una carpeta por consola:\n\nROMs/gba\nROMs/snes\nROMs/ps2\nROMs/switch\n\n" +
                "Sirven los mismos nombres que en ES-DE. Las portadas se bajan solas.",
            Modifier.padding(top = 10.dp), color = p.suave, fontFamily = Sora, fontSize = 14.sp, lineHeight = 21.sp,
        )
    }
}

@Composable
private fun Pistas(modifier: Modifier) {
    val p = LocalPaleta.current
    val vacia = Rissho.categoria?.items?.isEmpty() == true
    val textos = if (vacia && Rissho.zona != Zona.DOCK) listOf("A elegir carpeta de juegos", "◀ ▶ consola", "X opciones", "Y día o noche") else when (Rissho.zona) {
        Zona.DOCK -> listOf("◀ ▶ moverse", "A abrir", "▼ volver")
        Zona.CONSOLAS -> listOf("◀ ▶ consola", "▼ juegos", "X opciones de la consola", "Y día o noche")
        Zona.JUEGOS -> when (Rissho.vista) {
            Vista.LISTA -> listOf("◀ ▶ consola", "▲ ▼ juego", "A jugar", "X opciones", "Y día o noche")
            else -> listOf("L R consola", "✚ moverse", "A jugar", "X opciones", "Y día o noche")
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        (textos + "ZL ZR tu espacio").forEach { Text(it, color = p.suave, fontFamily = Sora, fontSize = 12.sp) }
    }
}

// ---------- Barra de arriba: perfil, botones y estado ----------

@Composable
private fun BarraSuperior(ancho: Dp) {
    val p = LocalPaleta.current
    val ctx = LocalContext.current
    Row(Modifier.offset(32.dp, 22.dp).clip(RoundedCornerShape(30.dp)).background(p.pastilla).toque { Rissho.abrirAjustes() }.padding(start = 5.dp, end = 18.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Naranjo), contentAlignment = Alignment.Center) {
            Text(Rissho.perfil.firstOrNull()?.uppercase() ?: "R", color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(Rissho.perfil.ifEmpty { "Rissho" }, color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    }

    // Botones del centro (dock).
    val enDock = Rissho.zona == Zona.DOCK
    Row(Modifier.fillMaxWidth().offset(0.dp, 22.dp), horizontalArrangement = Arrangement.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((i, d) in Trazos.DOCK.withIndex()) {
                val activo = enDock && i == Rissho.di
                val baja by animateDpAsState(if (activo) 3.dp else 0.dp, label = "dock")
                Box(
                    Modifier.offset(0.dp, baja).size(46.dp).anillo(activo, 23.dp).clip(CircleShape).background(p.pastilla).toque { Rissho.abrirDock(i) },
                    contentAlignment = Alignment.Center,
                ) { Icono(d, p.tinta) }
            }
        }
    }
    if (enDock) Row(Modifier.fillMaxWidth().offset(0.dp, 78.dp), horizontalArrangement = Arrangement.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (i in Trazos.DOCK.indices) Box(Modifier.width(46.dp).height(20.dp), contentAlignment = Alignment.Center) {
                if (i == Rissho.di) Text(
                    Rissho.DOCK[i], Modifier.wrapContentWidth(unbounded = true), color = Azul, fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1,
                )
            }
        }
    }

    // Estado: fecha, batería y hora.
    val hora = Rissho.horaReloj
    val bateria = remember(hora) {
        try { ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) } catch (_: Exception) { null }?.let { i ->
            val nivel = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val escala = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (nivel >= 0) nivel * 100 / escala.coerceAtLeast(1) else null
        }
    }
    Row(Modifier.fillMaxWidth().padding(end = 32.dp).offset(0.dp, 22.dp), horizontalArrangement = Arrangement.End) {
        Row(Modifier.clip(RoundedCornerShape(30.dp)).background(p.pastilla).padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val loc = Locale("es", "CL")
            Text(SimpleDateFormat("EEE d MMM", loc).format(Date(hora)).replace(".", ""), color = p.suave, fontFamily = Sora, fontSize = 14.sp)
            if (bateria != null) {
                Spacer(Modifier.width(12.dp))
                Text("$bateria %", color = p.suave, fontFamily = Sora, fontSize = 14.sp)
            }
            Spacer(Modifier.width(12.dp))
            Text(SimpleDateFormat("HH:mm", loc).format(Date(hora)), color = p.tinta, fontFamily = Sora, fontWeight = FontWeight.Light, fontSize = 20.sp)
        }
    }
    Rissho.trabajo?.let { t ->
        Row(Modifier.fillMaxWidth().padding(end = 32.dp).offset(0.dp, 74.dp), horizontalArrangement = Arrangement.End) {
            Text(t, Modifier.clip(RoundedCornerShape(14.dp)).background(p.pastilla).border(1.dp, p.riel, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
                color = p.suave, fontFamily = Sora, fontSize = 13.sp)
        }
    }
}


/** Lee una imagen guardada en el teléfono, achicada a [lado] px, para que la tarjeta la muestre al tiro. */
internal fun imagenLocal(ruta: String, lado: Int): androidx.compose.ui.graphics.ImageBitmap? = try {
    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(ruta, o)
    var paso = 1
    while (o.outWidth / (paso * 2) >= lado && o.outHeight / (paso * 2) >= lado) paso *= 2
    android.graphics.BitmapFactory.decodeFile(ruta, android.graphics.BitmapFactory.Options().apply { inSampleSize = paso })
        ?.asImageBitmap()
} catch (_: Throwable) { null }
