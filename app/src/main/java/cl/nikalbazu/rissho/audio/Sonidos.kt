package cl.nikalbazu.rissho.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Los sonidos de Rissho, hechos con notas sintetizadas (como en el boceto): no hay archivos de audio que licenciar.
 * Se generan una vez como WAV en la app y se tocan con SoundPool (latencia baja).
 */
object Sonidos {
    enum class S { MOVER, FILA, ABRIR, JUGAR, VOLVER, MENU, CAMBIO, AVISO }

    @Volatile private var pool: SoundPool? = null
    private val ids = java.util.concurrent.ConcurrentHashMap<S, Int>()
    private val ultimo = HashMap<S, Long>()
    var activos = true

    private const val TASA = 44100

    /** Una nota: frecuencia, duración (s), forma triangular o seno, volumen. Varias notas se encadenan. */
    private data class Nota(val f: Double, val d: Double, val triangulo: Boolean = true, val v: Double = 0.55, val inicio: Double = 0.0)

    private val RECETAS = mapOf(
        S.MOVER to listOf(Nota(760.0, 0.06)),
        S.FILA to listOf(Nota(1100.0, 0.045, false, 0.45)),
        S.ABRIR to listOf(Nota(880.0, 0.07)),
        S.JUGAR to listOf(Nota(988.0, 0.12), Nota(1318.0, 0.2, inicio = 0.095)),
        S.VOLVER to listOf(Nota(523.0, 0.08)),
        S.MENU to listOf(Nota(660.0, 0.06), Nota(880.0, 0.08, inicio = 0.05)),
        S.CAMBIO to listOf(Nota(660.0, 0.1, false), Nota(990.0, 0.14, false, inicio = 0.08)),
        S.AVISO to listOf(Nota(784.0, 0.09, false), Nota(1046.0, 0.16, false, inicio = 0.09)),
    )

    @Synchronized
    fun preparar(ctx: Context) {
        if (pool != null) return
        val p = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        ).build()
        val dir = File(ctx.cacheDir, "sonidos").apply { mkdirs() }
        for ((s, notas) in RECETAS) {
            val f = File(dir, "${s.name.lowercase()}-v1.wav")
            if (!f.exists()) escribirWav(f, sintetizar(notas))
            ids[s] = p.load(f.path, 1)
        }
        pool = p
    }

    private fun sintetizar(notas: List<Nota>): ShortArray {
        val total = notas.maxOf { it.inicio + it.d } + 0.02
        val muestras = DoubleArray((total * TASA).toInt())
        for (n in notas) {
            val desde = (n.inicio * TASA).toInt()
            val largo = (n.d * TASA).toInt()
            for (i in 0 until largo) {
                val t = i.toDouble() / TASA
                val fase = (t * n.f) % 1.0
                val onda = if (n.triangulo) 4 * abs(fase - 0.5) - 1 else sin(2 * PI * fase)
                // Ataque de 8 ms y caída exponencial: un «tic» suave, sin chasquidos.
                val env = (t / 0.008).coerceAtMost(1.0) * exp(-t / (n.d * 0.38))
                val k = desde + i
                if (k < muestras.size) muestras[k] += onda * env * n.v
            }
        }
        return ShortArray(muestras.size) { (muestras[it].coerceIn(-1.0, 1.0) * 26000).toInt().toShort() }
    }

    private fun escribirWav(f: File, datos: ShortArray) {
        val bytes = datos.size * 2
        val b = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + bytes); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1); b.putInt(TASA); b.putInt(TASA * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(bytes)
        datos.forEach { b.putShort(it) }
        FileOutputStream(f).use { it.write(b.array()) }
    }

    fun tocar(s: S) {
        if (!activos) return
        val ahora = SystemClock.uptimeMillis()
        // El mismo sonido no se repite a menos de 45 ms (al mantener una flecha).
        if (s != S.JUGAR && ahora - (ultimo[s] ?: 0L) < 45L) return
        ultimo[s] = ahora
        val id = ids[s] ?: return
        pool?.play(id, 0.7f, 0.7f, 1, 0, 1f)
    }
}
