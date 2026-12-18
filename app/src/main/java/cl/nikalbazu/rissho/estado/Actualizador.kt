package cl.nikalbazu.rissho.estado

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import cl.nikalbazu.rissho.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Busca versiones nuevas en las Releases de GitHub y las instala (Android pide confirmar). */
object Actualizador {
    data class Version(val numero: Int, val nombre: String, val apk: String, val notas: String)

    /** La última versión publicada, o null si no hay internet o no hay ninguna. */
    fun buscar(): Version? = try {
        val c = URL("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (c.responseCode != 200) null else {
                val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                val tag = o.optString("tag_name")
                val numero = tag.substringAfterLast('.').toIntOrNull()
                val assets = o.optJSONArray("assets")
                val apk = assets?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") } }
                    ?.optString("browser_download_url")
                if (numero == null || apk.isNullOrEmpty()) null
                else Version(numero, tag.removePrefix("v"), apk, o.optString("body").take(2000))
            }
        } finally { c.disconnect() }
    } catch (_: Exception) { null }

    fun hayNueva(v: Version?): Boolean = v != null && v.numero > BuildConfig.VERSION_CODE

    /** Baja el APK. [avance] recibe de 0 a 1. Devuelve el archivo o null si falló. */
    fun bajar(ctx: Context, v: Version, avance: (Float) -> Unit): File? {
        val dir = File(ctx.cacheDir, "actualizaciones").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val destino = File(dir, "Rissho-${v.nombre}.apk")
        return try {
            fun abrir(u: URL) = (u.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            var url = URL(v.apk)
            var c = abrir(url)
            var saltos = 0
            while (c.responseCode in 300..399 && saltos < 5) {
                val siguiente = URL(url, c.getHeaderField("Location"))
                c.disconnect()
                url = siguiente
                c = abrir(url)
                saltos++
            }
            try {
                if (c.responseCode != 200) return null
                val total = c.contentLengthLong.coerceAtLeast(1L)
                var leidos = 0L
                c.inputStream.use { i ->
                    destino.outputStream().use { o ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = i.read(buf)
                            if (n < 0) break
                            o.write(buf, 0, n)
                            leidos += n
                            avance((leidos.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                destino
            } finally { c.disconnect() }
        } catch (e: Exception) {
            Fallas.anotar(e)
            null
        }
    }

    /** Abre el instalador de Android. Si falta el permiso de «instalar apps desconocidas», abre ese ajuste. */
    fun instalar(ctx: Context, apk: File): String? {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            return try {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                "Activa «Permitir de esta fuente» para Rissho y vuelve a elegir «Instalar»."
            } catch (_: Exception) { "Android no deja abrir el ajuste para instalar apps." }
        }
        return try {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.archivos", apk)
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            null
        } catch (e: Exception) {
            "No pude abrir el instalador: ${e.message ?: "error desconocido"}"
        }
    }
}
