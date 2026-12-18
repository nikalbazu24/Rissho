package cl.nikalbazu.rissho.ui

import android.graphics.Bitmap
import android.provider.Settings
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import cl.nikalbazu.rissho.data.Consolas
import cl.nikalbazu.rissho.estado.Item
import cl.nikalbazu.rissho.estado.Rissho
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Lienzo del boceto: 1 dp = 1 px del boceto de 1280 × 720. Así lo aprobado se ve igual en cualquier pantalla
 * (la Odin 2 Portal, la Thor o un teléfono). Si la pantalla es más ancha, sobra ancho a la derecha.
 */
@Composable
fun Lienzo(contenido: @Composable (ancho: Dp, alto: Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val escala = min(wPx / 1280f, hPx / 720f).coerceAtLeast(0.1f)
        CompositionLocalProvider(LocalDensity provides Density(escala, 1f)) {
            val ancho = (wPx / escala).dp
            val alto = (hPx / escala).dp
            Box(Modifier.size(ancho, alto)) { contenido(ancho, alto) }
        }
    }
}

/** ¿El equipo pidió quitar animaciones? Entonces el fondo queda quieto. */
@Composable
fun sinAnimaciones(): Boolean {
    val ctx = LocalContext.current
    return remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** Fondo: puntitos que se mueven despacio (Plaza) y una ola suave (Cinta). De noche, degradado azul profundo. */
@Composable
fun Fondo(p: Paleta) {
    val quieto = sinAnimaciones()
    // La ola avanza a 15 cuadros por segundo: se ve suave y casi no gasta batería.
    val fase by produceState(0f, quieto) {
        if (quieto) return@produceState
        val inicio = System.nanoTime()
        while (true) {
            value = (((System.nanoTime() - inicio) / 1_000_000L) % 36_000L) / 36_000f
            kotlinx.coroutines.delay(66L)
        }
    }
    Box(
        Modifier.fillMaxSize().background(
            if (p.noche) Brush.linearGradient(listOf(Color(0xFF0D3048), Color(0xFF161A44), Color(0xFF2A1441)), Offset.Zero, Offset(1400f, 1100f))
            else Brush.linearGradient(listOf(p.fondo, p.fondo)),
        ),
    )
    // Puntos en rejilla de 22 (no se redibujan: no dependen de la fase).
    Canvas(Modifier.fillMaxSize()) {
        val paso = 22.dp.toPx()
        val r = 1.5.dp.toPx()
        var y = paso / 2
        while (y < size.height) {
            var x = paso / 2
            while (x < size.width) {
                drawCircle(p.puntos, r, Offset(x, y))
                x += paso
            }
            y += paso
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val f = fase
        val w = size.width
        val h = size.height
        val periodo = 640.dp.toPx()
        fun ola(base: Float, amp: Float, corre: Float, relleno: Boolean) {
            val path = Path()
            var x = 0f
            path.moveTo(0f, base + amp * sin(2 * PI * corre).toFloat())
            while (x <= w + 12f) {
                path.lineTo(x, base + amp * sin(2 * PI * (x / periodo + corre)).toFloat())
                x += 12f
            }
            if (relleno) {
                path.lineTo(w, h); path.lineTo(0f, h); path.close()
                drawPath(path, p.ola)
            } else drawPath(path, p.olaLinea, style = Stroke(1.5.dp.toPx()))
        }
        ola(h * 0.74f, 20.dp.toPx(), f * 3f, true)
        ola(h * 0.77f, 18.dp.toPx(), -f * 2f + 0.3f, false)
    }
}

/** Anillo azul del cursor, por fuera del elemento, con un hueco del color del fondo. */
fun Modifier.anillo(activo: Boolean, radio: Dp, color: Color = Azul): Modifier = if (!activo) this else drawWithContent {
    drawContent()
    val g = 5.dp.toPx()
    val w = 4.dp.toPx()
    val rr = radio.toPx() + g
    drawRoundRect(color.copy(alpha = 0.22f), Offset(-g - 5.dp.toPx(), -g - 5.dp.toPx()),
        Size(size.width + 2 * (g + 5.dp.toPx()), size.height + 2 * (g + 5.dp.toPx())), CornerRadius(rr + 5.dp.toPx()), style = Stroke(6.dp.toPx()))
    drawRoundRect(color, Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(rr), style = Stroke(w))
}

/** Tocar sin el destello de Material (en una consola se usa sobre todo el mando). */
fun Modifier.toque(accion: () -> Unit): Modifier = this.clickable(interactionSource = MutableInteractionSource(), indication = null, onClick = accion)

private val rutas = HashMap<String, Path>()

/** Ícono de línea a partir de un trazo SVG de 24 × 24 (los mismos del boceto). */
@Composable
fun Icono(d: String, color: Color, tam: Dp = 22.dp, grosor: Float = 1.9f) {
    val path = remember(d) { rutas.getOrPut(d) { PathParser().parsePathString(d).toPath() } }
    Canvas(Modifier.size(tam)) {
        val k = size.width / 24f
        scale(k, k, Offset.Zero) {
            drawPath(path, color, style = Stroke(grosor, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

object Trazos {
    const val AJUSTES = "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM19 12a7 7 0 0 0-.1-1.2l2-1.5-2-3.4-2.3.9a7 7 0 0 0-2-1.2L14.2 3h-4l-.4 2.6a7 7 0 0 0-2 1.2l-2.3-.9-2 3.4 2 1.5A7 7 0 0 0 5 12c0 .4 0 .8.1 1.2l-2 1.5 2 3.4 2.3-.9a7 7 0 0 0 2 1.2l.4 2.6h4l.4-2.6a7 7 0 0 0 2-1.2l2.3.9 2-3.4-2-1.5c.1-.4.1-.8.1-1.2z"
    const val ACTIVIDAD = "M4 20V10M10 20V4M16 20v-8M22 20H2"
    const val CAPTURAS = "M4 7h3l2-2h6l2 2h3v12H4zM12 16a3 3 0 1 0 0-6 3 3 0 0 0 0 6z"
    const val MUSICA = "M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"
    const val BUSCAR = "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM21 21l-5-5"
    const val CARPETA = "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"
    val DOCK = listOf(AJUSTES, ACTIVIDAD, CAPTURAS, MUSICA, BUSCAR)
}

/** Íconos de apps, guardados en memoria. */
private val iconos = LruCache<String, ImageBitmap>(160)

@Composable
fun IconoApp(paquete: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val img by produceState<ImageBitmap?>(iconos.get(paquete), paquete) {
        if (value == null) value = withContext(Dispatchers.IO) {
            try {
                ctx.packageManager.getApplicationIcon(paquete).toBitmap(192, 192, Bitmap.Config.ARGB_8888).asImageBitmap().also { iconos.put(paquete, it) }
            } catch (_: Exception) { null }
        }
    }
    img?.let { Image(it, null, modifier, contentScale = ContentScale.Fit) }
}

/** Portada de un juego: la bajada de internet, la que venía con el juego, o una de colores con el nombre. */
fun modeloPortada(item: Item): Any? = when (item) {
    is Item.DeJuego -> Rissho.medios[item.juego.clave]?.portada?.let(::File) ?: item.juego.portadaLocal
    is Item.DeApp -> null
}

/** Imagen ancha para la tarjeta de detalle: la captura del juego o, si no hay, la portada. */
fun modeloArte(item: Item): Any? = when (item) {
    is Item.DeJuego -> Rissho.medios[item.juego.clave]?.arte?.let(::File) ?: modeloPortada(item)
    is Item.DeApp -> null
}

/** Color de la consola de un juego (para su portada de relleno). */
fun colorDe(item: Item): Color = when (item) {
    is Item.DeJuego -> Color(Rissho.ajustesConsola[item.juego.consolaId]?.color?.takeIf { it != 0L } ?: Consolas.porId(item.juego.consolaId)?.color ?: 0xFF5B6880)
    is Item.DeApp -> Color(0xFF5B6880)
}

@Composable
fun Portada(item: Item, modifier: Modifier, radio: Dp, ancha: Boolean = false, conTitulo: Boolean = true) {
    val forma = RoundedCornerShape(radio)
    Box(modifier.clip(forma)) {
        when (item) {
            is Item.DeApp -> {
                Box(Modifier.fillMaxSize().background(Color(0xFFF4F6FA)))
                IconoApp(item.app.paquete, Modifier.fillMaxSize().padding(if (ancha) 46.dp else 16.dp))
            }
            is Item.DeJuego -> {
                val modelo = if (ancha) modeloArte(item) else modeloPortada(item)
                Relleno(item, conTitulo && !ancha && modelo == null)
                if (modelo != null) AsyncImage(model = modelo, contentDescription = item.titulo, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

/** Portada de colores para juegos sin imagen: el color de su consola, un círculo y el nombre. */
@Composable
private fun Relleno(item: Item, conTitulo: Boolean) {
    val c = colorDe(item)
    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(c, Color(0xFF151A30)), Offset.Zero, Offset(400f, 600f))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.18f), size.minDimension * 0.22f, Offset(size.width * 0.74f, size.height * 0.28f))
            drawCircle(Color.White.copy(alpha = 0.08f), size.maxDimension * 0.55f, Offset(size.width * 0.1f, size.height * 1.15f))
        }
        if (conTitulo) Text(
            item.titulo, Modifier.align(Alignment.BottomStart).padding(10.dp), color = Color.White,
            fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 17.sp,
            maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start,
        )
    }
}
