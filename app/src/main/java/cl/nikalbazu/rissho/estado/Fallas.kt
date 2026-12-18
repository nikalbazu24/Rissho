package cl.nikalbazu.rissho.estado

import android.content.Context
import android.os.Build
import cl.nikalbazu.rissho.BuildConfig
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Reporte de fallas automático: si Rissho se cierra de golpe, guarda qué pasó y al abrirse de nuevo lo manda solo
 * a la carpeta de reportes del Drive de Nicolás (el mismo receptor de Origami). Antes de guardar se borran rutas,
 * enlaces y claves.
 */
object Fallas {
    private const val ARCHIVO = "ultima-caida.txt"
    private const val ERRORES = "errores-recientes.txt"

    private val urlPrivada = Regex("""(?i)(?:https?|content|file)://[^\s<>"']+""")
    private val rutasLocales = Regex("""(?:/storage/|/sdcard/|/data/user/|/data/data/)[^\s<>"']+""")
    private val valorPrivado = Regex("""(?i)\b(?:authorization|api[_ -]?key|password|token)\s*[:=]\s*(?:Bearer\s+)?[^\s,;&]+""")

    private fun depurar(texto: String): String =
        valorPrivado.replace(rutasLocales.replace(urlPrivada.replace(texto, "[enlace omitido]"), "[ruta omitida]"), "[credencial omitida]")

    private var contexto: Context? = null
    private val vistos = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun instalar(ctx: Context) {
        val app = ctx.applicationContext
        contexto = app
        val previo = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, error ->
            try { File(app.filesDir, ARCHIVO).writeText(depurar(informe(app, "Rissho se cerró de golpe (hilo ${hilo.name})", error))) } catch (_: Throwable) {}
            previo?.uncaughtException(hilo, error)
        }
        revisarSalidaAnterior(app)
    }

    /** Las caídas nativas y los bloqueos no pasan por el manejador de arriba: Android sí guarda por qué se cerró la app. */
    private fun revisarSalidaAnterior(app: Context) {
        if (Build.VERSION.SDK_INT < 30) return
        try {
            val am = app.getSystemService(android.app.ActivityManager::class.java) ?: return
            val p = app.getSharedPreferences("fallas", 0)
            val visto = p.getLong("salidaVista", 0L)
            val salida = am.getHistoricalProcessExitReasons(app.packageName, 0, 5).firstOrNull() ?: return
            if (salida.timestamp <= visto) return
            p.edit().putLong("salidaVista", salida.timestamp).apply()
            val tipo = when (salida.reason) {
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "una caída nativa"
                android.app.ApplicationExitInfo.REASON_ANR -> "un bloqueo (la app dejó de responder)"
                else -> return
            }
            if (File(app.filesDir, ARCHIVO).exists()) return
            val texto = informe(app, "Rissho se cerró por $tipo", null) + "\n\nDescripción de Android: ${salida.description ?: "-"}" +
                "\nMemoria usada: ${salida.pss / 1024} MB\n"
            File(app.filesDir, ARCHIVO).writeText(depurar(texto))
        } catch (_: Throwable) {}
    }

    /** Un error que no cerró Rissho: queda anotado para el próximo reporte (como mucho una vez por minuto cada uno). */
    fun anotar(error: Throwable) {
        if (error is kotlinx.coroutines.CancellationException || error is InterruptedException) return
        val ctx = contexto ?: return
        val clave = error.javaClass.name + (error.stackTrace.firstOrNull()?.toString() ?: "")
        val ahora = android.os.SystemClock.uptimeMillis()
        val antes = vistos.put(clave, ahora)
        if (antes != null && ahora - antes < 60_000L) return
        try {
            val f = File(ctx.filesDir, ERRORES)
            val linea = "${hora()} ${error.javaClass.simpleName}: ${error.message?.take(160) ?: ""} @ " +
                "${error.stackTrace.firstOrNull { it.className.startsWith("cl.nikalbazu") } ?: error.stackTrace.firstOrNull()}"
            val previas = if (f.exists()) f.readLines().takeLast(19) else emptyList()
            f.writeText(depurar((previas + linea).joinToString("\n")))
        } catch (_: Throwable) {}
    }

    private fun hora(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    private fun version(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    } catch (_: Exception) { "?" }

    fun informe(ctx: Context, titulo: String, error: Throwable?): String = buildString {
        appendLine("RISSHO: $titulo")
        appendLine()
        appendLine("Versión: ${version(ctx)}")
        appendLine("Equipo: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Hora: ${hora()}")
        if (error != null) {
            appendLine()
            val sw = StringWriter()
            error.printStackTrace(PrintWriter(sw))
            append(sw.toString().take(5500))
        }
        try {
            File(ctx.filesDir, ERRORES).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }?.let {
                appendLine()
                appendLine("Errores recientes que no cerraron Rissho:")
                append(it)
            }
        } catch (_: Exception) {}
    }

    /** Si quedó una caída sin mandar, la manda sola. Se llama en segundo plano al abrir Rissho. */
    fun enviarPendiente(ctx: Context) {
        val f = File(ctx.filesDir, ARCHIVO)
        val texto = try { f.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } } catch (_: Exception) { null } ?: return
        if (enviar(texto, caida = true)) {
            f.delete()
            File(ctx.filesDir, ERRORES).delete()
        }
    }

    /** Reporte pedido a mano desde Ajustes: el estado actual y los errores recientes. */
    fun enviarManual(ctx: Context): Boolean {
        val ok = enviar(depurar(informe(ctx, "Reporte enviado desde Ajustes", null)), caida = false)
        if (ok) File(ctx.filesDir, ERRORES).delete()
        return ok
    }

    /** El receptor de Apps Script contesta con un acuse desde un segundo host de Google. */
    private fun enviar(texto: String, caida: Boolean): Boolean {
        if (BuildConfig.REPORTES_URL.isBlank()) return false
        val id = UUID.randomUUID().toString()
        val cuerpo = JSONObject()
            // El receptor del Drive de Nicolás acepta el formato de Origami; el texto empieza con «RISSHO» para distinguirlo.
            .put("app", "diptico").put("id", id).put("tipo", if (caida) "caida" else "manual").put("texto", texto.take(7000))
        return try {
            val acuse = JSONObject(solicitud(URL(BuildConfig.REPORTES_URL), cuerpo.toString()))
            acuse.optBoolean("ok") && acuse.optString("id") == id
        } catch (_: Exception) { false }
    }

    private fun solicitud(url: URL, cuerpo: String? = null): String {
        val c = url.openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        return try {
            if (cuerpo != null) {
                val bytes = cuerpo.toByteArray(Charsets.UTF_8)
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                c.setFixedLengthStreamingMode(bytes.size)
                c.outputStream.use { it.write(bytes) }
            }
            when (c.responseCode) {
                HttpURLConnection.HTTP_OK -> c.inputStream.bufferedReader().use { it.readText() }
                HttpURLConnection.HTTP_MOVED_TEMP, HttpURLConnection.HTTP_SEE_OTHER -> {
                    val destino = URL(c.getHeaderField("Location") ?: error("Falta el acuse"))
                    check(destino.protocol == "https" && destino.host == "script.googleusercontent.com" && destino.path == "/macros/echo")
                    solicitud(destino)
                }
                else -> error("No se pudo confirmar el reporte")
            }
        } finally {
            c.disconnect()
        }
    }
}
