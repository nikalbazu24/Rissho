package cl.nikalbazu.rissho.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nikalbazu.rissho.audio.Musica
import cl.nikalbazu.rissho.data.Consolas
import cl.nikalbazu.rissho.data.Forma
import cl.nikalbazu.rissho.data.Pieza
import cl.nikalbazu.rissho.data.Rejilla
import cl.nikalbazu.rissho.data.TipoPieza
import cl.nikalbazu.rissho.estado.Esp
import cl.nikalbazu.rissho.estado.Item
import cl.nikalbazu.rissho.estado.Muestra
import cl.nikalbazu.rissho.estado.Pagina
import cl.nikalbazu.rissho.estado.Rissho
import coil.compose.AsyncImage
import java.io.File
import java.util.Calendar
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Ancho o alto en dp de una pieza de [n] casillas. */
fun casillas(n: Int): Float = (n * Esp.C + (n - 1) * Esp.G).toFloat()

fun tintaSobre(c: Long): Color {
    val r = (c shr 16 and 0xFF).toInt(); val g = (c shr 8 and 0xFF).toInt(); val b = (c and 0xFF).toInt()
    return if ((0.299 * r + 0.587 * g + 0.114 * b) / 255 > 0.62) Color(0xFF1F2A44) else Color.White
}

/** La forma de una pieza: redondeada, redonda (elipse), píldora, gota, hoja o recta. */
class FormaPieza(private val forma: Forma) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val md = min(w, h)
        val r = Rect(0f, 0f, w, h)
        return when (forma) {
            Forma.REDONDEADA -> Outline.Rounded(RoundRect(r, CornerRadius(md * 0.24f)))
            Forma.REDONDA -> Outline.Generic(Path().apply { addOval(r) })
            Forma.PILDORA -> Outline.Rounded(RoundRect(r, CornerRadius(md / 2f)))
            Forma.GOTA -> Outline.Rounded(RoundRect(r, CornerRadius(0.62f * w, 0.48f * h), CornerRadius(0.38f * w, 0.58f * h), CornerRadius(0.54f * w, 0.42f * h), CornerRadius(0.46f * w, 0.52f * h)))
            Forma.HOJA -> Outline.Rounded(RoundRect(r, CornerRadius(md * 0.5f), CornerRadius(md * 0.1f), CornerRadius(md * 0.5f), CornerRadius(md * 0.1f)))
            Forma.RECTA -> Outline.Rounded(RoundRect(r, CornerRadius(md * 0.07f)))
        }
    }
}

/** Anillo azul del cursor que sigue la forma de la pieza. */
fun Modifier.anilloForma(activo: Boolean, forma: Shape): Modifier = if (!activo) this else drawWithContent {
    drawContent()
    for ((g, ancho, alfa) in listOf(Triple(13.dp.toPx(), 6.dp.toPx(), 0.22f), Triple(6.dp.toPx(), 4.dp.toPx(), 1f))) {
        val o = forma.createOutline(Size(size.width + 2 * g, size.height + 2 * g), layoutDirection, this)
        translate(-g, -g) { drawOutline(o, Azul.copy(alpha = alfa), style = Stroke(ancho)) }
    }
}

// ---------- Las tres páginas: espacio, inicio, espacio ----------

@Composable
fun Paginas(ancho: Dp, alto: Dp) {
    Esp.columnas = max(1, floor((ancho.value - Esp.X0 - 24f + Esp.G) / Esp.PASO).toInt())
    Esp.anchoPantalla = ancho.value
    val objetivo = when (Esp.pagina) { Pagina.IZQ -> -1f; Pagina.INICIO -> 0f; Pagina.DER -> 1f }
    val pos by animateFloatAsState(objetivo, tween(480, easing = FastOutSlowInEasing), label = "pagina")
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            var dx = 0f
            detectHorizontalDragGestures(
                onDragStart = { dx = 0f },
                onDragEnd = { Esp.deslizar(dx.toDp().value) },
                onDragCancel = { dx = 0f },
            ) { cambio, d -> dx += d; cambio.consume() }
        },
    ) {
        if (pos > -0.999f && pos < 0.999f) {
            Box(Modifier.offset(x = ancho * -pos).fillMaxSize()) {
                Inicio(ancho, alto)
                Pestana(true, Modifier.align(Alignment.CenterStart).offset(y = (-20).dp))
                Pestana(false, Modifier.align(Alignment.CenterEnd).offset(y = (-20).dp))
            }
        }
        if (pos < -0.001f) Box(Modifier.offset(x = ancho * (-1f - pos)).fillMaxSize()) {
            EspacioCapa(Esp.clave(Pagina.IZQ), Esp.pagina == Pagina.IZQ, ancho, alto)
        }
        if (pos > 0.001f) Box(Modifier.offset(x = ancho * (1f - pos)).fillMaxSize()) {
            EspacioCapa(Esp.clave(Pagina.DER), Esp.pagina == Pagina.DER, ancho, alto)
        }
        // Puntitos de página, abajo a la derecha.
        Row(Modifier.align(Alignment.BottomEnd).padding(end = 32.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (pg in Pagina.entries) {
                val w by animateDpAsState(if (Esp.pagina == pg) 26.dp else 8.dp, label = "punto")
                Box(Modifier.width(w).height(8.dp).clip(CircleShape).background(if (Esp.pagina == pg) Azul else LocalPaleta.current.riel))
            }
        }
    }
}

/** Pestañas en los bordes del inicio para llegar al espacio con el dedo. */
@Composable
private fun Pestana(izquierda: Boolean, modifier: Modifier) {
    val p = LocalPaleta.current
    val forma = if (izquierda) RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp) else RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
    Column(
        modifier.shadow(10.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).clip(forma).background(p.pastilla)
            .toque { Esp.ir(if (izquierda) Pagina.IZQ else Pagina.DER) }.padding(horizontal = 7.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icono(if (izquierda) "M15 6l-6 6 6 6" else "M9 6l6 6-6 6", Azul, 18.dp, 2.6f)
        Icono(Esp.Trazo.ESTRELLA, p.tinta, 18.dp, 2f)
        Text(if (izquierda) "ZL" else "ZR", color = Azul, fontFamily = Sora, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
    }
}

// ---------- Una página del espacio ----------

@Composable
private fun EspacioCapa(k: String, activa: Boolean, ancho: Dp, alto: Dp) {
    val p = LocalPaleta.current
    val e = Esp.espacio(k)
    // Fondo
    when (e.fondo) {
        "Color" -> Box(Modifier.fillMaxSize().background(if (p.noche) Color(0xFF1B1446) else Color(0xFFDCE6FF)))
        "Foto", "GIF", "Mía" -> {
            val modelo: Any = when (e.fondo) { "Foto" -> Esp.ASSET + "foto.webp"; "GIF" -> Esp.ASSET + "ola.gif"; else -> e.fondoImagen?.let(::File) ?: (Esp.ASSET + "foto.webp") }
            AsyncImage(modelo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(if (p.noche) Color(0x73000000) else Color(0x1FFFFFFF)))
        }
        else -> Unit
    }
    val sobreFoto = e.fondo != "Puntos" && e.fondo != "Color"
    val pill = if (sobreFoto) Color(0xD9FFFFFF) else p.pastilla
    val pillTinta = if (sobreFoto) Color(0xFF1F2A44) else p.tinta

    // Nombre del espacio
    Row(Modifier.offset(32.dp, 24.dp).clip(RoundedCornerShape(30.dp)).background(pill).padding(start = 10.dp, end = 18.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(Azul), contentAlignment = Alignment.Center) { Icono(Esp.Trazo.ESTRELLA, Color.White, 17.dp, 2f) }
        Spacer(Modifier.width(10.dp))
        Text(Esp.nombreEspacio(k), color = pillTinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    }

    // Temblor del modo edición (todas las piezas)
    val temblor: State<Float>? = if (activa && Esp.edicion) {
        rememberInfiniteTransition(label = "temblor").animateFloat(-1f, 1f, infiniteRepeatable(tween(150, easing = LinearEasing), RepeatMode.Reverse), label = "angulo")
    } else null

    val desde by animateDpAsState((Esp.desdeDe(k) * Esp.PASO).dp, tween(380, easing = FastOutSlowInEasing), label = "desde")
    val foco = Esp.focoDe(k)
    Box(Modifier.offset(y = 96.dp).width(ancho).height(600.dp).clipToBounds()) {
        Box(Modifier.offset(x = -desde, y = (-96).dp)) {
            // «Agregar»
            val (hc, hr) = Esp.hueco(k)
            val ax by animateDpAsState((Esp.X0 + hc * Esp.PASO).dp, label = "ax")
            val ay by animateDpAsState((Esp.Y0 + hr * Esp.PASO).dp, label = "ay")
            val formaAg = RoundedCornerShape(30.dp)
            Box(
                Modifier.offset(ax, ay).size(Esp.C.dp).anilloForma(activa && foco == Esp.AGREGAR, formaAg)
                    .clip(formaAg).background(if (sobreFoto) Color(0x8CFFFFFF) else Color.Transparent)
                    .drawBehind {
                        drawRoundRect(if (p.noche && !sobreFoto) Color(0x4DF2F6FF) else Color(0xFFB9C4D6), style = Stroke(2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))), cornerRadius = CornerRadius(30.dp.toPx()))
                    }
                    .toque { Esp.tocar(k, Esp.AGREGAR) },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icono(Esp.Trazo.MAS, if (sobreFoto) Color(0xFF1F2A44) else p.tinta, 34.dp, 2f)
                    Text("Agregar", color = if (sobreFoto) Color(0xFF1F2A44) else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
            for ((i, pz) in e.piezas.withIndex()) key(pz.id) {
                PiezaEnRejilla(k, pz, activa, foco == pz.id, if (i % 2 == 0) 1f else -1f, temblor)
            }
            // Manilla para cambiar el tamaño con el dedo
            val fp = e.piezas.firstOrNull { it.id == foco }
            if (activa && Esp.edicion && fp != null && Esp.arrastre == null) {
                val hx by animateDpAsState((Esp.X0 + fp.c * Esp.PASO + casillas(fp.w) - 22).dp, label = "hx")
                val hy by animateDpAsState((Esp.Y0 + fp.r * Esp.PASO + casillas(fp.h) - 22).dp, label = "hy")
                Box(
                    Modifier.offset(hx, hy).size(36.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(Color.White).padding(3.dp).clip(CircleShape).background(Azul)
                        .pointerInput(k) {
                            detectDragGestures(
                                onDragStart = { Esp.empezarTamano(k) },
                                onDragEnd = { Esp.terminarTamano(k) },
                                onDragCancel = { Esp.terminarTamano(k) },
                            ) { cambio, d -> cambio.consume(); Esp.cambiarTamano(k, d.x.toDp().value, d.y.toDp().value) }
                        },
                    contentAlignment = Alignment.Center,
                ) { Icono(Esp.Trazo.TAMANO, Color.White, 16.dp, 2.4f) }
            }
        }
    }
    // Flechas si hay más piezas hacia un lado
    if (Esp.desdeDe(k) > 0) Flechita(true, pill, pillTinta, Modifier.offset(10.dp, 372.dp))
    if (Esp.desdeDe(k) < Esp.maxDesde(k)) Flechita(false, pill, pillTinta, Modifier.offset(ancho - 46.dp, 372.dp))

    if (!activa) return
    // Nombre de la pieza elegida, arriba al centro
    val fp = e.piezas.firstOrNull { it.id == foco }
    val titulo = when {
        Esp.tomada != null -> "Modo edición: muévela con las flechas y suéltala con A"
        Esp.edicion -> "Modo edición: elige una pieza con A o arrástrala con el dedo"
        fp != null -> "${Esp.nombre(fp)}  ·  ${fp.tipo.texto}  ·  ${fp.w} × ${fp.h}  ·  ${fp.forma.texto}"
        else -> "Agregar: juegos, consolas, colecciones, carpetas, imágenes, GIF, widgets, apps o texto"
    }
    Box(Modifier.fillMaxWidth().padding(top = 28.dp), contentAlignment = Alignment.TopCenter) {
        Text(
            titulo, Modifier.widthIn(max = 760.dp).shadow(14.dp, RoundedCornerShape(22.dp), ambientColor = p.sombra, spotColor = p.sombra)
                .clip(RoundedCornerShape(22.dp)).background(if (Esp.edicion) Azul else p.tarjeta).padding(horizontal = 20.dp, vertical = 9.dp),
            color = if (Esp.edicion) Color.White else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
    if (Esp.edicion) {
        Text(
            "Listo", Modifier.offset(ancho - 132.dp, 24.dp).clip(RoundedCornerShape(24.dp)).background(Azul).toque { Esp.terminarEdicion() }.padding(horizontal = 26.dp, vertical = 10.dp),
            color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
        )
    }
    val pistas = when {
        Esp.tomada != null -> "✚ mover     A soltar     X opciones"
        Esp.edicion -> "✚ elegir     A tomar     X opciones     B terminar"
        else -> "✚ moverse     A abrir     X tamaño, forma y más     B inicio     L R recorrer     Y día o noche"
    }
    Text(pistas, Modifier.offset(32.dp, alto - 28.dp), color = if (sobreFoto) Color(0xE6FFFFFF) else p.suave, fontFamily = Sora, fontSize = 12.sp)
}


@Composable
private fun Flechita(izq: Boolean, fondo: Color, tinta: Color, modifier: Modifier) {
    Box(modifier.size(36.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(fondo), contentAlignment = Alignment.Center) {
        Icono(if (izq) "M15 6l-6 6 6 6" else "M9 6l6 6-6 6", tinta, 18.dp, 2.4f)
    }
}

/** Una pieza en su casilla, con su animación al moverse, el temblor del modo edición y el arrastre con el dedo. */
@Composable
private fun PiezaEnRejilla(k: String, pz: Pieza, activa: Boolean, enFoco: Boolean, signo: Float, temblor: State<Float>?) {
    val a = Esp.arrastre
    val arrastrada = activa && a != null && a.id == pz.id
    val baseX = (Esp.X0 + pz.c * Esp.PASO).toFloat()
    val baseY = (Esp.Y0 + pz.r * Esp.PASO).toFloat()
    val objX = baseX + if (arrastrada) a!!.dx else 0f
    val objY = baseY + if (arrastrada) a!!.dy else 0f
    val ax = remember { Animatable(objX) }
    val ay = remember { Animatable(objY) }
    LaunchedEffect(objX, arrastrada) { if (arrastrada) ax.snapTo(objX) else ax.animateTo(objX, spring(0.78f, 420f)) }
    LaunchedEffect(objY, arrastrada) { if (arrastrada) ay.snapTo(objY) else ay.animateTo(objY, spring(0.78f, 420f)) }
    val w by animateDpAsState(casillas(pz.w).dp, spring(0.8f, 420f), label = "w")
    val h by animateDpAsState(casillas(pz.h).dp, spring(0.8f, 420f), label = "h")
    val forma = remember(pz.forma) { FormaPieza(pz.forma) }
    val tomada = activa && Esp.tomada == pz.id
    Box(
        Modifier.offset { androidx.compose.ui.unit.IntOffset((ax.value * density).roundToInt(), (ay.value * density).roundToInt()) }
            .size(w, h)
            .graphicsLayer {
                val t = temblor?.value ?: 0f
                rotationZ = if (arrastrada) 0f else t * signo * (if (tomada) 2.4f else 1.5f)
                val s = if (arrastrada || tomada) 1.05f else 1f
                scaleX = s; scaleY = s
            }
            .anilloForma(activa && enFoco && !arrastrada, forma)
            .shadow(if (arrastrada || tomada) 22.dp else 6.dp, forma, ambientColor = LocalPaleta.current.sombra, spotColor = LocalPaleta.current.sombra)
            .then(
                if (activa) Modifier.pointerInput(pz.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { Esp.empezarArrastre(k, pz.id) },
                        onDragEnd = { Esp.soltar(k) },
                        onDragCancel = { Esp.soltar(k) },
                    ) { cambio, d -> cambio.consume(); Esp.arrastrar(d.x.toDp().value, d.y.toDp().value) }
                }.toque { Esp.tocar(k, pz.id) } else Modifier,
            ),
    ) {
        PiezaVista(pz, w.value, h.value, forma)
    }
}

// ---------- Lo de adentro de cada pieza: se acomoda al tamaño y a la forma ----------

private enum class Var { MINI, ANCHA, ALTA, GRANDE }

private class Caja(val pz: Pieza, val pw: Float, val ph: Float) {
    val v = when { pz.w == 1 && pz.h == 1 -> Var.MINI; pz.h == 1 -> Var.ANCHA; pz.w == 1 -> Var.ALTA; else -> Var.GRANDE }
    val md = min(pw, ph)
    val redonda = pz.forma == Forma.REDONDA || pz.forma == Forma.GOTA
    val px: Float
    val py: Float
    init {
        var x = max(10f, min(22f, md * 0.11f)); var y = x
        when {
            redonda -> { x = md * 0.16f + 6; y = x }
            pz.forma == Forma.PILDORA -> when {
                pw > ph * 1.2f -> x = ph * 0.3f + 8
                ph > pw * 1.2f -> y = pw * 0.3f + 8
                else -> { x = md * 0.16f + 6; y = x }
            }
            pz.forma == Forma.HOJA -> { x += md * 0.04f; y = x }
        }
        px = x; py = y
    }
    val iw = pw - 2 * px
    val ih = ph - 2 * py
    val centrada = redonda || (pz.forma == Forma.PILDORA && v == Var.MINI)
    fun fs(x: Float, a: Float, b: Float) = max(a, min(b, x))
    fun cabe(s: String, w: Float, h: Float, k: Float = 0.6f) = min(h, w / (max(1, s.length) * k))
    val tituloFs = fs(md * 0.13f, 12f, 26f)
    val subFs = fs(md * 0.085f, 10f, 15f)
    val relleno get() = Modifier.fillMaxSize().padding(horizontal = px.dp, vertical = py.dp)
}

@Composable
private fun T(t: String, tam: Float, color: Color, peso: FontWeight = FontWeight.SemiBold, familia: FontFamily = Fredoka, lineas: Int = 1, centro: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        t, modifier, color = color, fontSize = tam.sp, lineHeight = (tam * 1.18f).sp, fontFamily = familia, fontWeight = peso,
        maxLines = lineas, overflow = TextOverflow.Ellipsis, softWrap = lineas > 1, textAlign = if (centro) TextAlign.Center else TextAlign.Start,
    )
}

private fun colorPieza(pz: Pieza): Long = Rejilla.COLORES[if (pz.color >= 0) pz.color else Esp.colorPorDefecto(pz)]

@Composable
fun PiezaVista(pz: Pieza, pw: Float, ph: Float, forma: Shape = FormaPieza(pz.forma)) {
    val c = Caja(pz, pw, ph)
    Box(Modifier.fillMaxSize().clip(forma)) {
        when (pz.tipo) {
            TipoPieza.JUEGO, TipoPieza.SEGUIR -> PiezaJuego(c)
            TipoPieza.IMAGEN, TipoPieza.GIF -> {
                AsyncImage(modeloImagen(pz.ref), null, Modifier.fillMaxSize().background(Color(0xFF5B6880)), contentScale = ContentScale.Crop)
                if (pz.tipo == TipoPieza.GIF && c.v != Var.MINI) Insignia("GIF", c)
            }
            TipoPieza.COLECCION -> PiezaColeccion(c)
            TipoPieza.CONSOLA, TipoPieza.CARPETA -> PiezaContenedor(c)
            TipoPieza.APP -> PiezaApp(c)
            TipoPieza.TEXTO -> {
                val col = colorPieza(pz)
                val tinta = tintaSobre(col)
                Box(Modifier.fillMaxSize().background(Color(col)))
                val tam = c.fs(kotlin.math.sqrt(c.iw * c.ih) * 0.14f, 13f, 30f)
                Box(c.relleno, contentAlignment = when { c.centrada -> Alignment.Center; pz.forma == Forma.PILDORA -> Alignment.CenterStart; else -> Alignment.TopStart }) {
                    T(pz.texto, tam, tinta, FontWeight.Medium, lineas = max(1, floor(c.ih / (tam * 1.18f)).toInt()), centro = c.centrada)
                }
            }
            TipoPieza.RELOJ -> PiezaReloj(c)
            TipoPieza.FECHA -> PiezaFecha(c)
            TipoPieza.MUSICA -> PiezaMusica(c)
            TipoPieza.DATO -> PiezaDato(c)
        }
    }
}

fun modeloImagen(ref: String): Any = if (ref.startsWith("file:///android_asset")) ref else File(ref)

@Composable
private fun Insignia(t: String, c: Caja) {
    val m = when {
        c.redonda -> c.md * 0.2f
        c.pz.forma == Forma.RECTA -> 10f
        c.pz.forma == Forma.PILDORA -> c.md * 0.16f + 6
        else -> c.md * 0.09f + 6
    }
    Text(t, Modifier.offset(m.dp, m.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xB8101428)).padding(horizontal = 8.dp, vertical = 3.dp),
        color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
}

@Composable
private fun PiezaJuego(c: Caja) {
    val pz = c.pz
    val j = if (pz.tipo == TipoPieza.SEGUIR) Esp.juegoSeguir() else Esp.juegoDe(pz.ref)
    if (j == null) {
        Box(Modifier.fillMaxSize().background(Color(0xFF5B6880)), contentAlignment = Alignment.Center) {
            T(if (pz.tipo == TipoPieza.SEGUIR) "Todavía no juegas nada" else "Juego que ya no está", c.subFs + 2, Color.White, lineas = 3, centro = true, modifier = Modifier.padding(10.dp))
        }
        return
    }
    val item = Esp.itemJuego(j)
    val ancha = c.v == Var.ANCHA || c.v == Var.GRANDE
    Portada(item, Modifier.fillMaxSize(), 0.dp, ancha = ancha, conTitulo = c.v == Var.MINI)
    if (c.v == Var.MINI) return
    val oscuro = Color(0xCC0A0E1E)
    Box(Modifier.fillMaxSize().background(
        if (c.v == Var.ANCHA && !c.centrada) Brush.horizontalGradient(0f to Color(0xC70A0E1E), 0.78f to Color.Transparent)
        else Brush.verticalGradient(0.3f to Color.Transparent, 1f to oscuro),
    ))
    val titulo = when (c.v) { Var.GRANDE -> c.fs(c.md * 0.12f, 18f, 34f); Var.ANCHA -> c.fs(c.ph * 0.16f, 14f, 22f); else -> c.fs(c.pw * 0.13f, 12f, 17f) }
    val sub = when {
        pz.tipo == TipoPieza.SEGUIR -> "Jugado ${Rissho.ultimaVez(j.clave)}"
        c.v == Var.ALTA -> Rissho.horas(Rissho.datos[j.clave]?.tiempo ?: 0L)
        else -> (Consolas.porId(j.consolaId)?.bonito ?: "") + ", " + Rissho.horas(Rissho.datos[j.clave]?.tiempo ?: 0L)
    }
    val conBoton = (c.v == Var.GRANDE && c.ph >= 200) || (c.v == Var.ANCHA && c.pw >= 380 && !c.centrada)
    val alto = c.fs(c.md * 0.15f, 30f, 44f)
    val boton = @Composable {
        Row(Modifier.height(alto.dp).clip(CircleShape).background(Azul).padding(start = 6.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size((alto * 0.66f).dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Text("A", color = Azul, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
            }
            Spacer(Modifier.width(8.dp))
            T(if (pz.tipo == TipoPieza.SEGUIR) "Reanudar" else "Jugar", c.fs(c.md * 0.07f, 13f, 17f), Color.White)
        }
    }
    if (conBoton && c.v == Var.ANCHA) {
        Row(c.relleno, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                T(Rissho.nombreDe(j), titulo, Color.White)
                T(sub, c.subFs, Color(0xD9FFFFFF), FontWeight.Normal, Sora)
            }
            boton()
        }
    } else {
        Column(c.relleno, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Bottom), horizontalAlignment = if (c.centrada) Alignment.CenterHorizontally else Alignment.Start) {
            T(Rissho.nombreDe(j), titulo, Color.White, centro = c.centrada)
            T(sub, c.subFs, Color(0xD9FFFFFF), FontWeight.Normal, Sora, centro = c.centrada)
            if (conBoton) { Spacer(Modifier.height(6.dp)); boton() }
        }
    }
    if (pz.tipo == TipoPieza.SEGUIR) Insignia("Seguir jugando", c)
}

@Composable
private fun PiezaColeccion(c: Caja) {
    val g = Esp.grupos.firstOrNull { it.id == c.pz.ref }
    val items = g?.cosas?.mapNotNull(Esp::itemDeCosa) ?: emptyList()
    val p = LocalPaleta.current
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize().background(p.tarjeta))
        Column(c.relleno, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icono(Esp.Trazo.CARPETA, p.suave, c.fs(c.md * 0.28f, 22f, 48f).dp, 2f)
            if (c.v != Var.MINI) T(g?.nombre ?: "Colección", c.tituloFs, p.tinta, centro = true)
            T("Vacía", c.subFs, p.suave, FontWeight.Normal, Sora, centro = true)
        }
        return
    }
    val cols = max(2, (c.pw / (Esp.C * 0.8f)).roundToInt())
    val filas = max(2, (c.ph / (Esp.C * 0.8f)).roundToInt())
    Column(Modifier.fillMaxSize().background(p.tarjeta), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        for (f in 0 until filas) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (cc in 0 until cols) {
                val it = items[(f * cols + cc) % items.size]
                Portada(it, Modifier.weight(1f).fillMaxHeight(), 0.dp, conTitulo = false)
            }
        }
    }
    if (c.v == Var.MINI) return
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0xD10A0E1E))))
    Column(c.relleno, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom), horizontalAlignment = if (c.centrada) Alignment.CenterHorizontally else Alignment.Start) {
        T(g?.nombre ?: "", if (c.v == Var.GRANDE) c.fs(c.md * 0.11f, 16f, 28f) else c.fs(c.md * 0.15f, 13f, 19f), Color.White, centro = c.centrada)
        T("${items.size} ${if (items.size == 1) "juego" else "juegos"}", c.subFs, Color(0xD9FFFFFF), FontWeight.Normal, Sora, centro = c.centrada)
    }
}

/** Consola o carpeta: su color, su nombre y tantas portadas como quepan. */
@Composable
private fun PiezaContenedor(c: Caja) {
    val pz = c.pz
    val color: Long
    val tinta: Color
    val items: List<Item>
    val corto: String?
    val nombre: String
    if (pz.tipo == TipoPieza.CONSOLA) {
        val cat = Rissho.categorias.firstOrNull { it.id == pz.ref }
        val con = Consolas.porId(pz.ref)
        color = if (pz.color >= 0) Rejilla.COLORES[pz.color] else cat?.color ?: con?.color ?: 0xFF5B6880
        tinta = if (pz.color >= 0) tintaSobre(color) else Color(cat?.tinta ?: con?.tinta ?: 0xFFFFFFFF)
        items = cat?.items ?: emptyList()
        corto = cat?.corto ?: con?.corto ?: pz.ref.uppercase()
        nombre = cat?.nombre ?: con?.bonito ?: pz.ref
    } else {
        val g = Esp.grupos.firstOrNull { it.id == pz.ref }
        color = colorPieza(pz)
        tinta = tintaSobre(color)
        items = g?.cosas?.mapNotNull(Esp::itemDeCosa) ?: emptyList()
        corto = null
        nombre = g?.nombre ?: "Carpeta"
    }
    val n = items.size
    val cuenta = if (pz.tipo == TipoPieza.CONSOLA) "$n ${if (n == 1) "juego" else "juegos"}" else "$n ${if (n == 1) "cosa" else "cosas"}"
    Box(Modifier.fillMaxSize().background(Color(color)))
    val miniatura = @Composable { x: Item, tam: Float -> Portada(x, Modifier.size(tam.dp), (tam * 0.24f).dp, conTitulo = false) }
    when (c.v) {
        Var.MINI -> Column(c.relleno, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (corto != null) T(corto, c.cabe(corto, c.iw, c.ih * 0.42f, 0.62f), tinta, FontWeight.Bold, centro = true)
            else Icono(Esp.Trazo.CARPETA, tinta, (c.ih * 0.38f).dp, 2f)
            if (c.ih >= 70) T(cuenta, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = true)
        }
        Var.ANCHA -> Row(c.relleno, verticalAlignment = Alignment.CenterVertically) {
            val tz = min(c.ih, Esp.C * 0.55f)
            val izq = if (corto != null) min(c.iw * 0.4f, 140f) else min(c.iw * 0.45f, 170f)
            Column(Modifier.width(izq.dp)) {
                if (corto != null) T(corto, c.cabe(corto, izq, c.ih * 0.5f, 0.62f), tinta, FontWeight.Bold)
                else { Icono(Esp.Trazo.CARPETA, tinta, min(c.ih * 0.42f, 34f).dp, 2f); T(nombre, c.fs(c.ih * 0.17f, 13f, 18f), tinta) }
                T(cuenta, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora)
            }
            Spacer(Modifier.width(12.dp))
            val cuantas = max(0, floor((c.iw - izq - 12 + 6) / (tz + 6)).toInt())
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) { items.take(cuantas).forEach { miniatura(it, tz) } }
        }
        Var.ALTA -> Column(c.relleno, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (corto != null) T(corto, c.cabe(corto, c.iw, c.ih * 0.16f, 0.62f), tinta, FontWeight.Bold, centro = true)
            else Icono(Esp.Trazo.CARPETA, tinta, (c.iw * 0.34f).dp, 2f)
            val tz = c.iw * 0.62f
            val cuantas = max(0, floor((c.ih - c.iw * 0.4f - 8) / (tz + 8)).toInt())
            items.take(cuantas).forEach { miniatura(it, tz) }
        }
        Var.GRANDE -> Column(c.relleno, horizontalAlignment = if (c.centrada) Alignment.CenterHorizontally else Alignment.Start, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val big = c.fs(c.md * 0.16f, 20f, 46f)
            val icono = c.fs(c.md * 0.14f, 22f, 40f)
            if (corto != null) T(corto, big, tinta, FontWeight.Bold, centro = c.centrada) else Icono(Esp.Trazo.CARPETA, tinta, icono.dp, 2f)
            T(nombre, c.fs(c.md * 0.08f, 13f, 20f), tinta, centro = c.centrada)
            T(cuenta, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = c.centrada)
            val tz = Esp.C * 0.5f
            val cabeza = (if (corto != null) big else icono) + c.fs(c.md * 0.08f, 13f, 20f) * 1.2f + c.subFs * 1.3f + 18
            val cols = max(1, floor((c.iw + 8) / (tz + 8)).toInt())
            val filas = max(0, floor((c.ih - cabeza + 8) / (tz + 8)).toInt())
            for (f in 0 until filas) {
                val fila = items.drop(f * cols).take(cols)
                if (fila.isEmpty()) break
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { fila.forEach { miniatura(it, tz) } }
            }
        }
    }
}

@Composable
private fun PiezaApp(c: Caja) {
    val p = LocalPaleta.current
    val a = Rissho.apps.firstOrNull { it.paquete == c.pz.ref }
    Box(Modifier.fillMaxSize().background(p.tarjeta))
    val nombre = a?.nombre ?: "App no instalada"
    if (c.v == Var.ANCHA && !c.centrada) {
        Row(c.relleno, verticalAlignment = Alignment.CenterVertically) {
            IconoApp(c.pz.ref, Modifier.size((c.ih * 0.78f).dp))
            Spacer(Modifier.width(12.dp))
            Column { T(nombre, c.fs(c.ih * 0.17f, 14f, 20f), p.tinta); T("App", c.subFs, p.suave, FontWeight.Normal, Sora) }
        }
    } else {
        val tam = if (c.v == Var.GRANDE) c.md * 0.42f else min(c.iw, c.ih) * 0.56f
        Column(c.relleno, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            IconoApp(c.pz.ref, Modifier.size(tam.dp))
            if (c.ih - tam > 20) T(nombre, c.fs(c.md * (if (c.v == Var.GRANDE) 0.09f else 0.12f), 11f, 20f), p.tinta, centro = true, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private fun cal(): Calendar = Calendar.getInstance().apply { timeInMillis = Rissho.horaReloj }
private val DIAS_SEMANA = listOf("domingo", "lunes", "martes", "miércoles", "jueves", "viernes", "sábado")
private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")

@Composable
private fun PiezaReloj(c: Caja) {
    val col = colorPieza(c.pz)
    val tinta = tintaSobre(col)
    Box(Modifier.fillMaxSize().background(Color(col)))
    val k = cal()
    val hm = String.format(java.util.Locale.US, "%02d:%02d", k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE))
    val fecha = "${DIAS_SEMANA[k.get(Calendar.DAY_OF_WEEK) - 1]} ${k.get(Calendar.DAY_OF_MONTH)} de ${MESES[k.get(Calendar.MONTH)]}"
    if ((c.pz.estilo ?: "Digital") == "Esfera") {
        val esfera = @Composable { tam: Float -> Esfera(tam, tinta, k) }
        if (c.v == Var.ANCHA) {
            Row(c.relleno, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                esfera(c.ih)
                Column {
                    T(hm, c.cabe(hm, c.iw - c.ih - 12, c.ih * 0.36f), tinta)
                    if (c.iw - c.ih > 110) T("${DIAS_SEMANA[k.get(Calendar.DAY_OF_WEEK) - 1]} ${k.get(Calendar.DAY_OF_MONTH)}", c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora)
                }
            }
        } else {
            Column(c.relleno, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                esfera(min(c.iw, c.ih - if (c.v == Var.GRANDE) c.subFs * 1.5f + 6 else 0f))
                if (c.v == Var.GRANDE) T(fecha, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = true)
            }
        }
    } else {
        Column(c.relleno, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            T(hm, c.cabe(hm, c.iw, c.ih * (if (c.v == Var.MINI) 0.5f else 0.58f)), tinta, centro = true)
            if (c.v != Var.MINI && c.iw >= 150) T(if (c.v == Var.ALTA) DIAS_SEMANA[k.get(Calendar.DAY_OF_WEEK) - 1] else fecha, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = true)
        }
    }
}

@Composable
private fun Esfera(tam: Float, tinta: Color, k: Calendar) {
    val hRot = (k.get(Calendar.HOUR) % 12) * 30f + k.get(Calendar.MINUTE) * 0.5f
    val mRot = k.get(Calendar.MINUTE) * 6f
    Canvas(Modifier.size(tam.dp)) {
        val r = size.minDimension / 2
        val cc = Offset(size.width / 2, size.height / 2)
        drawCircle(tinta.copy(alpha = if (tinta == Color.White) 0.14f else 0.08f), r, cc)
        for (i in 0 until 4) {
            val a = Math.toRadians(i * 90.0)
            drawCircle(tinta, r * 0.055f, Offset(cc.x + (r * 0.82f * kotlin.math.sin(a)).toFloat(), cc.y - (r * 0.82f * kotlin.math.cos(a)).toFloat()))
        }
        rotate(hRot, cc) { drawLine(tinta, cc, Offset(cc.x, cc.y - r * 0.48f), r * 0.14f, StrokeCap.Round) }
        rotate(mRot, cc) { drawLine(tinta, cc, Offset(cc.x, cc.y - r * 0.72f), r * 0.09f, StrokeCap.Round) }
        drawCircle(Azul, r * 0.1f, cc)
    }
}

@Composable
private fun PiezaFecha(c: Caja) {
    val col = colorPieza(c.pz)
    val tinta = tintaSobre(col)
    Box(Modifier.fillMaxSize().background(Color(col)))
    val k = cal()
    val dia = "${k.get(Calendar.DAY_OF_MONTH)}"
    val sem = DIAS_SEMANA[k.get(Calendar.DAY_OF_WEEK) - 1]
    val mes = MESES[k.get(Calendar.MONTH)]
    when {
        c.v == Var.MINI -> Column(c.relleno, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            T(dia, c.cabe("18", c.iw, c.ih * 0.5f), tinta, centro = true)
            T("${sem.take(3)}, ${mes.take(3)}", c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = true)
        }
        c.v == Var.ANCHA && !c.centrada -> Row(c.relleno, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icono(Esp.Trazo.CALENDARIO, tinta, (c.ih * 0.42f).dp, 2f)
            Column { T("$dia de $mes", c.fs(c.md * 0.15f, 14f, 24f), tinta); T(sem, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora) }
        }
        else -> Column(c.relleno, verticalArrangement = Arrangement.spacedBy(2.dp, if (c.centrada) Alignment.CenterVertically else Alignment.Bottom), horizontalAlignment = if (c.centrada) Alignment.CenterHorizontally else Alignment.Start) {
            T(dia, c.fs(c.ih * 0.4f, 30f, 96f), tinta, centro = c.centrada)
            T(sem, c.fs(c.md * 0.13f, 14f, 24f), tinta, centro = c.centrada)
            T(mes, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = c.centrada)
        }
    }
}

@Composable
private fun PiezaMusica(c: Caja) {
    @Suppress("UNUSED_VARIABLE") val tick = Rissho.musicaTick
    val col = colorPieza(c.pz)
    val tinta = tintaSobre(col)
    Box(Modifier.fillMaxSize().background(Color(col)))
    val titulo = Musica.nombreActual?.substringBeforeLast('.') ?: "Tu música"
    val sub = when { Musica.canciones.isEmpty() -> "A: elegir carpeta"; Musica.sonando -> "Sonando · A pausa"; else -> "En pausa · A sigue" }
    when (c.v) {
        Var.MINI -> Box(c.relleno, contentAlignment = Alignment.Center) { Icono(Esp.Trazo.NOTA, tinta, (c.ih * 0.42f).dp, 2f) }
        Var.ANCHA -> Row(c.relleno, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size((c.ih * 0.9f).dp).clip(RoundedCornerShape((c.ih * 0.27f).dp)).background(tinta.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icono(Esp.Trazo.NOTA, tinta, (c.ih * 0.45f).dp, 2f)
            }
            Column(Modifier.weight(1f)) { T(titulo, c.fs(c.ih * 0.16f, 13f, 20f), tinta); T(sub, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora) }
        }
        else -> Column(c.relleno, verticalArrangement = Arrangement.spacedBy(4.dp, if (c.centrada) Alignment.CenterVertically else Alignment.Bottom), horizontalAlignment = if (c.centrada) Alignment.CenterHorizontally else Alignment.Start) {
            Icono(Esp.Trazo.NOTA, tinta, c.fs(c.md * 0.18f, 24f, 46f).dp, 2f)
            T(titulo, c.fs(c.md * 0.1f, 14f, 24f), tinta, centro = c.centrada)
            T(sub, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = c.centrada)
        }
    }
}

@Composable
private fun PiezaDato(c: Caja) {
    @Suppress("UNUSED_VARIABLE") val tick = Rissho.horaReloj
    val col = colorPieza(c.pz)
    val tinta = tintaSobre(col)
    val acento = if (col == 0xFFFFFFFF) Azul else tinta
    val riel = if (tinta == Color.White) Color(0x3DFFFFFF) else Color(0x241F2A44)
    Box(Modifier.fillMaxSize().background(Color(col)))
    val d = Esp.valor(c.pz.ref)
    val est = c.pz.estilo ?: "Número"
    when {
        est == "Anillo" -> {
            if (c.v == Var.ANCHA) Row(c.relleno, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Anillo(c.ih, d.pct, d.texto, acento, riel, tinta)
                T(d.etiqueta, c.fs(c.ih * 0.16f, 13f, 20f), tinta, lineas = 2, modifier = Modifier.weight(1f))
            } else {
                val etiqueta = c.ih >= 100 && c.iw >= 90
                Column(c.relleno, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                    Anillo(min(c.iw, c.ih - if (etiqueta) c.subFs * 1.4f + 6 else 0f), d.pct, d.texto, acento, riel, tinta)
                    if (etiqueta) T(if (c.v == Var.MINI) d.nombre else d.etiqueta, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = true)
                }
            }
        }
        est == "Barras" && d.barras != null -> {
            val mx = max(0.01f, d.barras.max())
            val barras = @Composable { mod: Modifier ->
                Row(mod, horizontalArrangement = Arrangement.spacedBy(max(3f, c.iw * 0.025f).dp), verticalAlignment = Alignment.Bottom) {
                    d.barras.forEachIndexed { i, x ->
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().fillMaxHeight(max(0.06f, x / mx) * (if (c.ih >= 90) 0.82f else 1f)).clip(RoundedCornerShape(5.dp)).background(if (i == 6) acento else riel))
                            if (c.ih >= 90) Text(d.dias.getOrElse(i) { "" }, color = tinta.copy(alpha = 0.75f), fontFamily = Sora, fontSize = 10.sp)
                        }
                    }
                }
            }
            if (c.v == Var.ANCHA && !c.centrada) Row(c.relleno, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    T(d.texto, c.fs(c.ih * 0.42f, 18f, 48f), tinta)
                    T("esta semana", c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora)
                }
                barras(Modifier.weight(1f).fillMaxHeight())
            } else Column(c.relleno, verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = if (c.centrada) Alignment.CenterHorizontally else Alignment.Start) {
                T(d.texto, c.fs(c.ih * (if (c.v == Var.MINI) 0.26f else 0.3f), 14f, 48f), tinta, centro = c.centrada)
                if (c.iw >= 150 && c.ih >= 80) T(d.etiqueta, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = c.centrada)
                barras(Modifier.weight(1f).fillMaxWidth())
            }
        }
        else -> {
            val barra = est == "Barra"
            if (c.v == Var.ANCHA && !c.centrada) Row(c.relleno, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val caja = c.ih * 0.62f
                Box(Modifier.size(caja.dp).clip(RoundedCornerShape((caja * 0.3f).dp)).background(riel), contentAlignment = Alignment.Center) { Icono(d.icono, tinta, (caja * 0.5f).dp, 2f) }
                Column(Modifier.weight(1f)) {
                    T(d.texto, c.cabe(d.texto, c.iw - caja - 14, c.ih * 0.42f, 0.58f), tinta)
                    T(d.etiqueta, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora)
                    if (barra) Barra(d.pct, acento, riel, c.fs(c.md * 0.06f, 5f, 12f))
                }
            } else {
                val centro = c.v == Var.MINI || c.centrada
                Column(c.relleno, verticalArrangement = Arrangement.spacedBy(3.dp, if (centro) Alignment.CenterVertically else Alignment.Bottom), horizontalAlignment = if (centro) Alignment.CenterHorizontally else Alignment.Start) {
                    T(d.texto, c.cabe(d.texto, c.iw, c.ih * (if (c.v == Var.MINI) 0.42f else 0.5f), 0.58f), tinta, centro = centro)
                    if (c.ih >= 70) T(if (c.v == Var.MINI) d.nombre else d.etiqueta, c.subFs, tinta.copy(alpha = 0.85f), FontWeight.Normal, Sora, centro = centro)
                    if (barra) Barra(d.pct, acento, riel, c.fs(c.md * 0.06f, 5f, 12f))
                }
            }
        }
    }
}

@Composable
private fun Barra(pct: Float, acento: Color, riel: Color, alto: Float) {
    Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(alto.dp).clip(CircleShape).background(riel)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(pct.coerceIn(0f, 1f)).clip(CircleShape).background(acento))
    }
}

@Composable
private fun Anillo(tam: Float, pct: Float, texto: String, acento: Color, riel: Color, tinta: Color) {
    Box(Modifier.size(tam.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val g = size.minDimension * 0.13f
            val st = Stroke(g, cap = StrokeCap.Round)
            drawArc(riel, 0f, 360f, false, Offset(g / 2, g / 2), Size(size.width - g, size.height - g), style = Stroke(g))
            drawArc(acento, -90f, 360f * pct.coerceIn(0f, 1f), false, Offset(g / 2, g / 2), Size(size.width - g, size.height - g), style = st)
        }
        val interior = tam * 0.74f
        Text(texto, color = tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = max(10f, min(44f, interior * 0.3f / max(1f, texto.length / 3f))).sp, maxLines = 1)
    }
}

// ---------- Paneles: agregar, crear widget, colección abierta, imagen a pantalla completa ----------

@Composable
fun EspacioPaneles() {
    if (Esp.catalogo != null && Esp.creador == null) CatalogoPanel()
    if (Esp.creador != null) CreadorPanel()
    if (Esp.abierto != null) GrupoPanel()
    Esp.verImagen?.let { ref ->
        Box(Modifier.fillMaxSize().background(Color(0xF2000000)).toque { Esp.verImagen = null }, contentAlignment = Alignment.Center) {
            AsyncImage(modeloImagen(ref), null, Modifier.fillMaxSize().padding(24.dp), contentScale = ContentScale.Fit)
        }
    }
}

@Composable
private fun Velo(alCerrar: () -> Unit, contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x55101430)).toque(alCerrar), contentAlignment = Alignment.Center) { contenido() }
}

@Composable
private fun Panel(modifier: Modifier, contenido: @Composable () -> Unit) {
    val p = LocalPaleta.current
    val forma = RoundedCornerShape(34.dp)
    Column(modifier.shadow(30.dp, forma, ambientColor = p.sombra, spotColor = p.sombra).background(p.vidrio, forma).toque { }.padding(horizontal = 30.dp, vertical = 26.dp)) { contenido() }
}

@Composable
private fun Encabezado(titulo: String, pista: String) {
    val p = LocalPaleta.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(titulo, Modifier.weight(1f), color = p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(pista, color = p.suave, fontFamily = Sora, fontSize = 13.sp)
    }
}

@Composable
private fun CatalogoPanel() {
    val c = Esp.catalogo ?: return
    val p = LocalPaleta.current
    val ofrecidos = Esp.ofrecidos(c.tab)
    Velo({ Esp.catalogo = null }) {
        Panel(Modifier.width(1100.dp).height(600.dp)) {
            Encabezado("Agregar a tu espacio", "L R pestañas     ✚ elegir     A agregar     B cerrar")
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Esp.TABS.forEachIndexed { i, t ->
                    Text(t, Modifier.clip(RoundedCornerShape(18.dp)).background(if (i == c.tab) Azul else p.chip).toque { Esp.catalogo = cl.nikalbazu.rissho.estado.Catalogo(i) }.padding(horizontal = 15.dp, vertical = 8.dp),
                        color = if (i == c.tab) Color.White else p.tinta, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
            val estado = rememberLazyGridState()
            LaunchedEffect(c.tab, c.sel) { estado.animateScrollToItem((c.sel - 6).coerceAtLeast(0)) }
            if (ofrecidos.isEmpty()) {
                Text(
                    when (c.tab) { 0 -> "Todavía no hay juegos. Elige tu carpeta de juegos en Ajustes."; 1 -> "Todavía no hay consolas con juegos."; 6 -> "No encontré apps."; else -> "Nada por aquí todavía." },
                    Modifier.padding(top = 40.dp), color = p.suave, fontFamily = Sora, fontSize = 16.sp,
                )
            }
            LazyVerticalGrid(
                GridCells.Fixed(6), Modifier.padding(top = 18.dp).fillMaxSize(), state = estado,
                horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
            ) {
                items(ofrecidos.size) { i ->
                    val o = ofrecidos[i]
                    val sel = i == c.sel
                    Column(Modifier.toque { Esp.elegirOfrecido(c.tab, i) }) {
                        Box(Modifier.fillMaxWidth().height(104.dp).anillo(sel, 24.dp).clip(RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
                            MuestraVista(o.muestra)
                        }
                        Text(o.nombre, Modifier.padding(top = 8.dp, start = 4.dp), color = if (sel) Azul else p.tinta, fontFamily = Fredoka,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun MuestraVista(m: Muestra) {
    when (m) {
        is Muestra.DeItem -> Portada(m.item, Modifier.fillMaxSize(), 0.dp, ancha = m.item is Item.DeJuego)
        is Muestra.DeConsola -> {
            val cat = Rissho.categorias.firstOrNull { it.id == m.id }
            Box(Modifier.fillMaxSize().background(Color(cat?.color ?: 0xFF5B6880)), contentAlignment = Alignment.Center) {
                Text(cat?.corto ?: m.id, color = Color(cat?.tinta ?: 0xFFFFFFFF), fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 26.sp)
            }
        }
        is Muestra.DeIcono -> Box(Modifier.fillMaxSize().background(Color(m.color)), contentAlignment = Alignment.Center) { Icono(m.trazo, tintaSobre(m.color), 36.dp, 2f) }
        is Muestra.DeImagen -> AsyncImage(m.modelo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun CreadorPanel() {
    val cr = Esp.creador ?: return
    val p = LocalPaleta.current
    Velo({ Esp.creador = null }) {
        Panel(Modifier.width(1100.dp).height(560.dp)) {
            Encabezado("Crear widget", "▲ ▼ elegir     ◀ ▶ cambiar     A agregar     B volver")
            Row(Modifier.padding(top = 24.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(440.dp, 320.dp).clip(RoundedCornerShape(28.dp)).background(p.chip), contentAlignment = Alignment.Center) {
                        val pz = Esp.piezaCreador(cr)
                        val forma = remember(pz.forma) { FormaPieza(pz.forma) }
                        Box(Modifier.size(casillas(pz.w).dp, casillas(pz.h).dp).shadow(14.dp, forma, ambientColor = p.sombra, spotColor = p.sombra)) {
                            PiezaVista(pz, casillas(pz.w), casillas(pz.h), forma)
                        }
                    }
                    Text("Así se verá en tu espacio", Modifier.padding(top = 12.dp), color = p.suave, fontFamily = Sora, fontSize = 14.sp)
                }
                Spacer(Modifier.width(40.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Esp.filasCreador(cr).forEachIndexed { i, (nombre, valor, muestra) ->
                        val sel = i == cr.sel
                        val tinta = if (sel) Color.White else p.tinta
                        Row(
                            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).background(if (sel) Azul else Color.Transparent)
                                .toque { Esp.creador = cr.copy(sel = i); Esp.elegirFilaCreador(cr.copy(sel = i), i) }.padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(nombre, Modifier.weight(1f), color = tinta, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 18.sp)
                            if (valor != null) ValorConFlechas(valor, muestra, sel, { Esp.cambiarCreador(cr, i, -1) }, { Esp.cambiarCreador(cr, i, 1) })
                        }
                    }
                }
            }
        }
    }
}

/** «‹ valor ›» con flechas que se pueden tocar. */
@Composable
fun ValorConFlechas(valor: String, muestra: Long?, sel: Boolean, menos: () -> Unit, mas: () -> Unit) {
    val p = LocalPaleta.current
    val tinta = if (sel) Color.White else p.tinta
    val fondo = if (sel) Color(0x33FFFFFF) else p.chip
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(fondo).toque(menos), contentAlignment = Alignment.Center) { Icono("M15 6l-6 6 6 6", tinta, 15.dp, 2.6f) }
        Row(Modifier.width(150.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (muestra != null) { Box(Modifier.size(14.dp).clip(CircleShape).background(Color(muestra))); Spacer(Modifier.width(7.dp)) }
            Text(valor, color = tinta, fontFamily = Sora, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(30.dp).clip(CircleShape).background(fondo).toque(mas), contentAlignment = Alignment.Center) { Icono("M9 6l6 6-6 6", tinta, 15.dp, 2.6f) }
    }
}

@Composable
private fun GrupoPanel() {
    val a = Esp.abierto ?: return
    val g = Esp.grupos.firstOrNull { it.id == a.id } ?: return
    val p = LocalPaleta.current
    val cosas = Esp.cosasAbiertas()
    Velo({ Esp.abierto = null }) {
        Panel(Modifier.width(1100.dp).height(600.dp)) {
            Encabezado(g.nombre, "✚ elegir     A abrir     X opciones     B cerrar")
            Text(if (g.carpeta) "Carpeta · ${cosas.size} cosas" else "Colección · ${cosas.size} juegos", Modifier.padding(top = 4.dp), color = p.suave, fontFamily = Sora, fontSize = 14.sp)
            if (cosas.isEmpty()) {
                Text("Está vacía. Para llenarla: X sobre un juego (o una app) › «Agregar a una colección o carpeta».", Modifier.padding(top = 40.dp), color = p.suave, fontFamily = Sora, fontSize = 16.sp)
                return@Panel
            }
            val estado = rememberLazyGridState()
            LaunchedEffect(a.sel) { estado.animateScrollToItem((a.sel - 6).coerceAtLeast(0)) }
            LazyVerticalGrid(
                GridCells.Fixed(6), Modifier.padding(top = 18.dp).fillMaxSize(), state = estado,
                horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
            ) {
                items(cosas.size) { i ->
                    val it = cosas[i]
                    val sel = i == a.sel
                    Column(Modifier.toque { if (sel) Rissho.abrir(it) else Esp.abierto = a.copy(sel = i) }) {
                        Portada(it, Modifier.fillMaxWidth().height(150.dp).anillo(sel, 26.dp), 26.dp)
                        Text(it.titulo, Modifier.padding(top = 8.dp, start = 4.dp), color = if (sel) Azul else p.tinta, fontFamily = Fredoka,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
