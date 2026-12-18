package cl.nikalbazu.rissho.emu

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import cl.nikalbazu.rissho.data.Comando
import cl.nikalbazu.rissho.data.Consola
import cl.nikalbazu.rissho.data.Consolas
import cl.nikalbazu.rissho.data.Juego
import java.util.concurrent.ConcurrentHashMap

/** Una app instalada que se puede abrir. */
data class App(val paquete: String, val nombre: String, val esJuego: Boolean = false)

/**
 * Abre juegos con su emulador. Entiende los mismos comandos que ES-DE para Android, así que sirve para todas sus
 * consolas. Viene de Origami (probado durante meses en la AYN Thor), sin lo que era solo de dos pantallas.
 */
object Lanzador {
    /** Un emulador instalado para una consola, con la orden que lo abre. */
    data class Opcion(val comando: Comando, val paquete: String?, val actividad: String?, val etiquetaApp: String? = null) {
        /** Lo que se guarda en los ajustes. */
        val id: String get() = comando.etiqueta
        val nombre: String get() = etiquetaApp ?: comando.nombre
    }

    private val instalados = ConcurrentHashMap<String, Boolean>()
    private val pantallas = ConcurrentHashMap<String, Boolean>()

    /** Olvida lo que se sabía de apps instaladas (al volver a Rissho, por si instalaste algo). */
    fun olvidar() {
        instalados.clear()
        pantallas.clear()
    }

    fun instalado(ctx: Context, paquete: String): Boolean = instalados.getOrPut(paquete) {
        try {
            ctx.packageManager.getPackageInfo(paquete, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** «paquete/actividad» de una regla → (paquete, actividad completa). */
    private fun separar(entrada: String): Pair<String, String> {
        val pkg = entrada.substringBefore('/')
        val act = entrada.substringAfter('/', "")
        return pkg to when {
            act.isEmpty() -> ""
            act.startsWith(".") -> pkg + act
            else -> act
        }
    }

    private fun actividadExiste(ctx: Context, paquete: String?, actividad: String?): Boolean {
        if (paquete == null || actividad.isNullOrEmpty()) return true
        return pantallas.getOrPut("$paquete/$actividad") {
            try { ctx.packageManager.getActivityInfo(ComponentName(paquete, actividad), 0).exported } catch (_: Exception) { false }
        }
    }

    /** Primer «paquete/actividad» de una regla que está instalado y tiene esa pantalla abierta a otras apps. */
    private fun resolver(ctx: Context, emulador: String): Pair<String, String>? {
        for (e in Consolas.reglas[emulador] ?: return null) {
            val (pkg, act) = separar(e)
            if (!instalado(ctx, pkg)) continue
            if (!actividadExiste(ctx, pkg, act)) continue
            return pkg to act
        }
        return null
    }

    /** Cualquier app instalada usada como emulador: se abre con el juego como «ver archivo». Se guarda como "app:paquete". */
    fun appComoEmulador(ctx: Context, paquete: String): Opcion? {
        if (!instalado(ctx, paquete)) return null
        val etiqueta = nombreApp(ctx, paquete) ?: paquete
        return Opcion(Comando("app:$paquete", "%EMULATOR_APP% %ACTION%=android.intent.action.VIEW %DATA%=%ROMSAF%"), paquete, null, etiqueta)
    }

    private fun extensionInyectada(c: Comando): String? = Regex("%INJECT%=%BASENAME%\\.([a-z0-9]+)").find(c.linea)?.groupValues?.get(1)

    private fun sirve(c: Comando, tipo: String?): Boolean {
        val ext = extensionInyectada(c) ?: return true
        return tipo == null || tipo == ext
    }

    /** Emuladores instalados para la consola. Si se indica [tipo], primero los que sirven para ese archivo. */
    fun opciones(ctx: Context, consola: Consola, tipo: String? = null): List<Opcion> {
        val cache = HashMap<String, Pair<String, String>?>()
        val lemon = if (consola.id == "switch" && instalado(ctx, "dev.lemon.lemon_emulator")) listOf(
            Opcion(
                Comando("Project Lemon", "%EMULATOR_LEMON% %ACTION%=android.intent.action.VIEW %DATA%=%ROMSAF% %MIMETYPE%=application/octet-stream %ACTIVITY_CLEAR_TASK% %ACTIVITY_CLEAR_TOP%"),
                "dev.lemon.lemon_emulator", "dev.lemon.lemon_emu.activities.EmulationActivity", "Project Lemon",
            ),
        ) else emptyList()
        val todas = lemon + consola.comandos.mapNotNull { c ->
            when {
                c.abreApp -> Opcion(c, null, null)
                c.emulador != null -> cache.getOrPut(c.emulador) { resolver(ctx, c.emulador) }?.let { (p, a) -> Opcion(c, p, a) }
                else -> null
            }
        }.distinctBy { it.id }
        if (tipo == null) return todas
        return todas.filter { sirve(it.comando, tipo) } + todas.filter { !sirve(it.comando, tipo) }
    }

    /** El emulador elegido. Si el preferido ya no está instalado, el primero que sirva. */
    fun elegida(ctx: Context, consola: Consola, preferido: String?, tipo: String? = null): Opcion? {
        if (preferido != null && preferido.startsWith("app:")) appComoEmulador(ctx, preferido.removePrefix("app:"))?.let { return it }
        val ops = opciones(ctx, consola, tipo)
        if (ops.isEmpty()) return null
        if (preferido != null) {
            val p = ops.firstOrNull { it.id == preferido }
            if (p != null && (tipo == null || sirve(p.comando, tipo))) return p
        }
        return ops.firstOrNull { sirve(it.comando, tipo) } ?: ops.first()
    }

    /** Convierte un documento de la memoria interna o SD en ruta real: primary:ROMs/x -> /storage/emulated/0/ROMs/x. */
    fun rutaReal(docId: String): String? {
        if (docId.startsWith("raw:")) return docId.removePrefix("raw:")
        val dos = docId.indexOf(':')
        if (dos <= 0) return null
        val volumen = docId.substring(0, dos)
        val resto = docId.substring(dos + 1)
        return when {
            volumen.equals("primary", true) -> "/storage/emulated/0/$resto"
            volumen.equals("home", true) -> "/storage/emulated/0/Documents/$resto"
            else -> "/storage/$volumen/$resto"
        }
    }

    /** ¿El juego tiene una ruta real que otra app pueda abrir? Sí en la memoria interna, la SD y las rutas directas. */
    private fun rutaConfiable(uri: Uri, docId: String): Boolean {
        if (uri.scheme == "file" || docId.startsWith("raw:/")) return true
        if (uri.authority != "com.android.externalstorage.documents") return false
        val volumen = docId.substringBefore(':', "")
        return volumen.equals("primary", true) || volumen.equals("home", true) || Regex("[0-9A-Fa-f]+(-[0-9A-Fa-f]+)+").matches(volumen)
    }

    private fun leerTexto(ctx: Context, uri: Uri): String? = try {
        ctx.contentResolver.openInputStream(uri)?.use { stream ->
            val buffer = CharArray(4096)
            val leidos = stream.bufferedReader().read(buffer)
            if (leidos <= 0) null else String(buffer, 0, leidos).lineSequence().map(String::trim).firstOrNull(String::isNotEmpty)
        }
    } catch (_: Exception) { null }

    /** Separa la orden en partes, respetando lo que va entre comillas. */
    private fun partes(linea: String): List<String> {
        val salida = mutableListOf<String>()
        val sb = StringBuilder()
        var comillas = false
        for (ch in linea) {
            when {
                ch == '"' -> { comillas = !comillas; sb.append(ch) }
                ch == ' ' && !comillas -> if (sb.isNotEmpty()) { salida += sb.toString(); sb.clear() }
                else -> sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) salida += sb.toString()
        return salida
    }

    private class Falla(val mensaje: String) : Exception(mensaje)

    /** Arma el Intent de ES-DE para un juego. */
    private fun construir(ctx: Context, op: Opcion, juego: Juego, rom: Uri, raiz: Uri?): Intent {
        val linea = op.comando.linea
        val ruta = if (juego.uri.scheme == "file") juego.uri.path else rutaReal(juego.docId)?.takeIf { rutaConfiable(juego.uri, juego.docId) }
        val raizRuta = raiz?.let { r ->
            try {
                val id = DocumentsContract.getTreeDocumentId(r)
                rutaReal(id)?.takeIf { r.authority == "com.android.externalstorage.documents" || id.startsWith("raw:/") }
            } catch (_: Exception) { null }
        }
        val base = if (juego.esCarpeta) juego.archivo else juego.archivo.substringBeforeLast('.')

        fun necesitaRuta(): String = ruta ?: throw Falla("No encontré la ruta de ${juego.titulo}. Usa una carpeta de la memoria interna o de la tarjeta SD.")

        fun basico(v: String): String {
            var x = v
            if ("%ROMPATHRAW%" in x || "%ROMPATH%" in x) {
                val rp = raizRuta ?: necesitaRuta().substringBeforeLast('/').substringBeforeLast('/')
                x = x.replace("%ROMPATHRAW%", rp).replace("%ROMPATH%", rp)
            }
            if ("%GAMEDIRRAW%" in x) x = x.replace("%GAMEDIRRAW%", necesitaRuta().substringBeforeLast('/'))
            if ("%ROMRAW%" in x) x = x.replace("%ROMRAW%", necesitaRuta())
            if ("%ROM%" in x) x = x.replace("%ROM%", ruta ?: rom.toString())
            return x.replace("%ROMSAF%", rom.toString()).replace("%ROMPROVIDER%", rom.toString())
                .replace("%BASENAME%", base)
                .replace("%ANDROIDPACKAGE%", op.paquete ?: "")
                .replace("%EXTERNALDATA%", "/storage/emulated/0")
                .replace("%INTERNALDATA%", "/data/data")
        }

        fun inyectar(nombre: String): String {
            val n = nombre.substringAfterLast('/')
            val uri = if (n.equals(juego.archivo, true) || raiz == null) juego.uri
            else DocumentsContract.buildDocumentUriUsingTree(raiz, juego.docId.substringBeforeLast('/') + "/" + n)
            return leerTexto(ctx, uri) ?: throw Falla("El archivo $n debe tener adentro el código del juego (por ejemplo CUSA00900).")
        }

        fun valor(v0: String): String {
            val v = v0.removeSurrounding("\"")
            if (v == "%FILEINJECT%") return inyectar(juego.archivo)
            val i = v.indexOf("%INJECT%=")
            if (i >= 0) return basico(v.substring(0, i)) + inyectar(basico(v.substring(i + "%INJECT%=".length)))
            return basico(v)
        }

        val intent = Intent()
        var data: Uri? = null
        var mime: String? = null
        for (p in partes(linea)) {
            if (p.startsWith("%EMULATOR_")) {
                if (op.paquete != null) {
                    if (op.comando.emulador == "APP") { intent.setPackage(op.paquete); continue }
                    if (op.actividad.isNullOrEmpty()) {
                        ctx.packageManager.getLaunchIntentForPackage(op.paquete)?.component?.let { intent.component = it } ?: intent.setPackage(op.paquete)
                    } else {
                        intent.component = ComponentName(op.paquete, op.actividad)
                    }
                }
                continue
            }
            when (p) {
                "%ACTIVITY_CLEAR_TASK%" -> { intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK); continue }
                "%ACTIVITY_CLEAR_TOP%" -> { intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP); continue }
                "%ACTIVITY_NO_HISTORY%" -> { intent.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY); continue }
            }
            val corte = p.indexOf("%=", 1)
            if (!p.startsWith("%") || corte < 0) continue
            val clave = p.substring(0, corte + 1)
            val v = valor(p.substring(corte + 2))
            when {
                clave == "%ACTION%" -> intent.action = v
                clave == "%CATEGORY%" -> intent.addCategory(v)
                clave == "%MIMETYPE%" -> mime = v
                clave == "%DATA%" -> data = Uri.parse(v)
                clave.startsWith("%EXTRABOOL_") -> intent.putExtra(clave.removePrefix("%EXTRABOOL_").removeSuffix("%"), v.equals("true", true))
                clave.startsWith("%EXTRAINTEGER_") -> intent.putExtra(
                    clave.removePrefix("%EXTRAINTEGER_").removeSuffix("%"),
                    v.toIntOrNull() ?: throw Falla("El archivo de ${juego.titulo} debe tener adentro un número."),
                )
                clave.startsWith("%EXTRAARRAY_") -> intent.putExtra(clave.removePrefix("%EXTRAARRAY_").removeSuffix("%"), v.split(',').toTypedArray())
                clave.startsWith("%EXTRA_") -> intent.putExtra(clave.removePrefix("%EXTRA_").removeSuffix("%"), v)
            }
        }
        when {
            data != null && mime != null -> intent.setDataAndType(data, mime)
            data != null -> intent.data = data
            mime != null -> intent.type = mime
        }
        return intent
    }

    /**
     * Abre el juego. Devuelve null si salió bien, o un mensaje para mostrar si falló.
     * Con [seguir], si el emulador sigue abierto, Android trae la partida al frente en vez de reiniciarla.
     */
    fun lanzar(ctx: Context, juego: Juego, consola: Consola, preferido: String?, seguir: Boolean = false): String? {
        val rom = juego.uri
        val raiz = juego.raiz
        val op = elegida(ctx, consola, preferido, juego.tipo)
        val base: Intent = try {
            when {
                op != null && op.comando.abreApp -> {
                    val pkg = leerTexto(ctx, juego.uri)?.removePrefix("\uFEFF")?.substringBefore('/')?.trim()?.takeIf { it.isNotEmpty() }
                        ?: return "El archivo ${juego.archivo} debe tener adentro el nombre de la app."
                    return lanzarApp(ctx, pkg, juego.titulo)
                }
                op != null -> construir(ctx, op, juego, rom, raiz)
                consola.id == Consolas.RPGMAKER ->
                    return "Para abrir ${juego.titulo} necesitas Navia XP. Descárgala desde github.com/ziksanchez/NaviaXP-Updates."
                consola.comandos.isEmpty() || juego.esCarpeta ->
                    return "Para abrir ${juego.titulo} necesitas instalar ${consola.sugerido}."
                else -> {
                    val ver = Intent(Intent.ACTION_VIEW).setDataAndType(rom, "*/*")
                    ver.clipData = ClipData.newRawUri("rom", rom)
                    ver.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    Intent.createChooser(ver, "Abrir ${juego.titulo} con… (te sugiero ${consola.sugerido})")
                }
            }
        } catch (f: Falla) {
            return f.mensaje
        } catch (e: Exception) {
            return "No pude preparar ${juego.titulo}: ${e.message ?: "error desconocido"}"
        }
        base.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (seguir) base.flags = base.flags and (Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).inv()

        fun compartido(permisos: Int): Intent = if (juego.uri.scheme == "file") base else Intent(base).apply {
            clipData = ClipData.newRawUri("rom", rom).apply { raiz?.let { addItem(ClipData.Item(it)) } }
            addFlags(permisos)
        }

        // Primero lectura y escritura (partidas junto al juego); si la carpeta es de solo lectura, solo lectura; al final sin permisos.
        val intentos = listOf(
            compartido(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION),
            compartido(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            base,
        )
        for ((n, intento) in intentos.withIndex()) {
            try {
                ctx.startActivity(intento)
                return null
            } catch (se: SecurityException) {
                if (n == intentos.lastIndex) return "No pude abrir ${juego.titulo}: ${se.message ?: "Android no dio permiso"}"
            } catch (_: ActivityNotFoundException) {
                val pkg = op?.paquete
                return if (pkg != null && instalado(ctx, pkg)) {
                    "${nombreApp(ctx, pkg) ?: op?.nombre ?: pkg} está instalado, pero su versión no tiene la pantalla que Rissho usa para abrir juegos. Actualízalo o elige otro emulador."
                } else "No encontré con qué abrir ${consola.bonito}. Instala ${consola.sugerido}."
            } catch (e: Exception) {
                return "No pude abrir ${juego.titulo}: ${e.message ?: "error desconocido"}"
            }
        }
        return "No pude abrir ${juego.titulo}"
    }

    // ---------- Apps ----------

    /** Todas las apps que se pueden abrir, ordenadas por nombre (sin Rissho). */
    fun apps(ctx: Context): List<App> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .map { r -> App(r.activityInfo.packageName, r.loadLabel(pm).toString(), esJuego(r.activityInfo.applicationInfo)) }
            .filter { it.paquete != ctx.packageName }
            .distinctBy { it.paquete }
            .sortedBy { it.nombre.lowercase() }
    }

    @Suppress("DEPRECATION")
    private fun esJuego(ai: ApplicationInfo): Boolean = ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0

    fun nombreApp(ctx: Context, paquete: String): String? = try {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(paquete, 0)).toString()
    } catch (_: Exception) { null }

    fun lanzarApp(ctx: Context, paquete: String, nombre: String): String? {
        val i = ctx.packageManager.getLaunchIntentForPackage(paquete) ?: return try {
            ctx.packageManager.getPackageInfo(paquete, 0)
            "$nombre está instalado, pero no tiene ícono para abrirlo desde un lanzador."
        } catch (_: PackageManager.NameNotFoundException) {
            "$nombre ya no está instalado."
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            ctx.startActivity(i)
            null
        } catch (e: Exception) {
            "No pude abrir $nombre: ${e.message ?: "error desconocido"}"
        }
    }
}
