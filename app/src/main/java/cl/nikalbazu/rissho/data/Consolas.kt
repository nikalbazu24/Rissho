package cl.nikalbazu.rissho.data

import android.content.Context
import org.json.JSONObject

/**
 * Una forma de abrir los juegos de una consola, tal como la escribe ES-DE para Android.
 * Ejemplo: "%EMULATOR_EDEN% %ACTION%=android.nfc.action.TECH_DISCOVERED %DATA%=%ROMPROVIDER%".
 */
data class Comando(val etiqueta: String, val linea: String) {
    /** Nombre de la regla del emulador (RETROARCH, EDEN, DOLPHIN...), o null si abre una app de Android. */
    val emulador: String? = Regex("%EMULATOR_([A-Z0-9_+!\\-]+)%").find(linea)?.groupValues?.get(1)

    /** El archivo del juego trae adentro el nombre de una app (ports y juegos de Android). */
    val abreApp: Boolean = linea.startsWith("%ANDROIDAPP%")

    /** Núcleo de RetroArch, si usa uno. */
    val nucleo: String? = Regex("/cores/([A-Za-z0-9_]+)_libretro_android\\.so").find(linea)?.groupValues?.get(1)

    /** Nombre para mostrar: "RetroArch: Snes9x - Current" o "Eden". */
    val nombre: String
        get() = when {
            emulador == "RETROARCH" -> "RetroArch: $etiqueta"
            else -> etiqueta.removeSuffix(" (Standalone)").ifEmpty { emulador ?: "App" }
        }
}

data class Consola(
    val id: String,
    /** Nombre corto para la tarjeta (SNES, PS2, Switch...). */
    val corto: String,
    /** Nombre completo para leer cómodo: "Nintendo Switch", "PlayStation 2"... */
    val bonito: String,
    val carpetas: List<String>,
    val extensiones: Set<String>,
    /** Color de la tarjeta (0xAARRGGBB) y del texto encima. */
    val color: Long,
    val tinta: Long,
    val comandos: List<Comando>,
    /** Las subcarpetas también son juegos (PS3, Wii U, fan games). */
    val carpetasSonJuegos: Boolean = false,
    /** Nombre del sistema en libretro, para descargar portadas. */
    val libretro: String? = null,
    /** Nombre del ícono de la consola en los paquetes de RetroArch. */
    val icono: String? = null,
) {
    /** El emulador que recomendamos instalar si no hay ninguno. */
    val sugerido: String get() = comandos.firstOrNull { !it.abreApp }?.nombre ?: "un emulador"
}

/** Lo que Rissho sabe dibujar de cada consola conocida. */
private data class V(
    val corto: String,
    val color: Long,
    val carpetasJuegos: Boolean = false,
    val alias: List<String> = emptyList(),
    val bonito: String? = null,
    val tinta: Long = 0L,
)

private val VISUALES: Map<String, V> = mapOf(
    "switch" to V("Switch", 0xFFD2381F, alias = listOf("nsw", "nintendoswitch", "nintendo switch")),
    "switch2" to V("Switch 2", 0xFF00C3E3, alias = listOf("ns2", "nswitch2", "nintendoswitch2", "nintendo switch 2"), bonito = "Nintendo Switch 2"),
    "ps2" to V("PS2", 0xFF3B4460, alias = listOf("playstation2", "playstation 2", "sony playstation 2")),
    "gc" to V("GC", 0xFF6A5ACD, alias = listOf("gamecube", "ngc", "nintendo gamecube")),
    "wii" to V("Wii", 0xFF9AA4B5, alias = listOf("nintendo wii", "nintendowii")),
    "wiiu" to V("Wii U", 0xFF1C9FD8, carpetasJuegos = true, alias = listOf("wii u", "nintendo wii u", "nintendowiiu")),
    "psp" to V("PSP", 0xFFB45309, alias = listOf("playstation portable", "playstationportable")),
    "nds" to V("NDS", 0xFF0F7F72, alias = listOf("ds", "nintendo ds", "nintendods")),
    "n3ds" to V("3DS", 0xFFD12C3A, alias = listOf("3ds", "nintendo 3ds", "nintendo3ds")),
    "gba" to V("GBA", 0xFF5B3FD9, alias = listOf("game boy advance", "gameboyadvance")),
    "gbc" to V("GBC", 0xFF2EC4A6, alias = listOf("game boy color", "gameboycolor")),
    "gb" to V("GB", 0xFF8BAC0F, alias = listOf("game boy", "gameboy")),
    "snes" to V("SNES", 0xFF2453D6, alias = listOf("supernintendo", "super nintendo")),
    "sfc" to V("SFC", 0xFFD94F4F, alias = listOf("superfamicom")),
    "snesna" to V("SNES NA", 0xFF7A5CE8),
    "nes" to V("NES", 0xFFC7323B, alias = listOf("nintendo", "nintendo entertainment system")),
    "famicom" to V("FC", 0xFFB22234),
    "fds" to V("FDS", 0xFFE8B31C),
    "n64" to V("N64", 0xFF2F80ED, alias = listOf("nintendo 64", "nintendo64")),
    "virtualboy" to V("VB", 0xFFC62828),
    "psx" to V("PS1", 0xFF9B9BA8, alias = listOf("ps1", "psone", "playstation", "playstation 1", "playstation1")),
    "ps3" to V("PS3", 0xFF1D1D24, carpetasJuegos = true, alias = listOf("playstation 3", "playstation3")),
    "ps4" to V("PS4", 0xFF003791, alias = listOf("playstation 4", "playstation4")),
    "psvita" to V("Vita", 0xFF2D5BD7, alias = listOf("vita", "playstation vita", "ps vita")),
    "xbox" to V("Xbox", 0xFF107C10),
    "xbox360" to V("X360", 0xFF5DC21E, carpetasJuegos = true),
    "xboxone" to V("XOne", 0xFF0E7A0D),
    "dreamcast" to V("DC", 0xFFF26D21),
    "saturn" to V("Saturn", 0xFF4A4A6A),
    "saturnjp" to V("Saturn JP", 0xFF4A4A6A),
    "genesis" to V("Genesis", 0xFF1E1E1E),
    "megadrive" to V("MD", 0xFF1E3A8A),
    "megadrivejp" to V("MD JP", 0xFF1E3A8A),
    "mastersystem" to V("SMS", 0xFF2B2B2B),
    "gamegear" to V("GG", 0xFF333333),
    "segacd" to V("Sega CD", 0xFF222244),
    "megacd" to V("Mega CD", 0xFF222244),
    "sega32x" to V("32X", 0xFFB71C1C),
    "pcengine" to V("PCE", 0xFFF5F5F5),
    "tg16" to V("TG16", 0xFFFF6F00),
    "pcenginecd" to V("PCE CD", 0xFFF57C00),
    "neogeo" to V("Neo Geo", 0xFFD4AF37),
    "ngp" to V("NGP", 0xFF455A64),
    "ngpc" to V("NGPC", 0xFF00897B),
    "wonderswan" to V("WS", 0xFF607D8B),
    "wonderswancolor" to V("WSC", 0xFF3F51B5),
    "atari2600" to V("2600", 0xFF8D6E63),
    "atari7800" to V("7800", 0xFF6D4C41),
    "atarilynx" to V("Lynx", 0xFFF9A825),
    "atarijaguar" to V("Jaguar", 0xFFC62828),
    "arcade" to V("Arcade", 0xFFFF5D8F),
    "mame" to V("MAME", 0xFF7B61FF),
    "fbneo" to V("FBNeo", 0xFFEF6C00),
    "cps1" to V("CPS1", 0xFF1565C0),
    "cps2" to V("CPS2", 0xFF0D47A1),
    "cps3" to V("CPS3", 0xFF283593),
    "naomi" to V("Naomi", 0xFF00ACC1),
    "atomiswave" to V("AW", 0xFF00897B),
    "dos" to V("DOS", 0xFF546E7A),
    "pc" to V("PC", 0xFF37474F),
    "windows" to V("Windows", 0xFF0078D4),
    "amiga" to V("Amiga", 0xFFD32F2F),
    "c64" to V("C64", 0xFF6D4C41),
    "msx" to V("MSX", 0xFF5E35B1),
    "zxspectrum" to V("ZX", 0xFF212121),
    "scummvm" to V("ScummVM", 0xFF43A047),
    "3do" to V("3DO", 0xFF9E9E9E),
    "steam" to V("Steam", 0xFF1B2838),
    "rpgmaker" to V(
        "Fan games", 0xFFF2B705, carpetasJuegos = true,
        alias = listOf("fangames", "fan games", "fangame", "pokemonfangames", "fangamespokemon", "rpgmakerxp", "rpgmakervx", "rpgmakervxace", "rmxp", "naviaxp", "navia"),
        bonito = "Fan games", tinta = 0xFF1F2A44,
    ),
    "ports" to V("Ports", 0xFF2EC4A6, bonito = "Ports"),
    "biomeria" to V("Minecraft", 0xFF5D9C3B, alias = listOf("minecraft", "biomeria", "prissma"), bonito = "Minecraft (Biomeria)"),
    "androidgames" to V("Android", 0xFF3DDC84, bonito = "Juegos de Android"),
)


private val BONITOS = mapOf(
    "snes" to "Super Nintendo", "sfc" to "Super Famicom", "snesna" to "Super Nintendo", "psx" to "PlayStation",
    "ps2" to "PlayStation 2", "ps3" to "PlayStation 3", "ps4" to "PlayStation 4", "psp" to "PlayStation Portable", "psvita" to "PS Vita",
    "gba" to "Game Boy Advance", "gbc" to "Game Boy Color", "gb" to "Game Boy", "nes" to "NES", "mame" to "MAME",
    "gc" to "GameCube", "n3ds" to "Nintendo 3DS", "nds" to "Nintendo DS", "switch" to "Nintendo Switch", "n64" to "Nintendo 64",
    "xbox" to "Xbox", "xbox360" to "Xbox 360", "xboxone" to "Xbox One", "wii" to "Wii", "wiiu" to "Wii U",
)

/** Otros nombres de carpeta comunes (de otros frontends y de cómo la gente las nombra). */
private val ALIAS = mapOf(
    "psx" to listOf("ps1", "playstation", "playstation1", "sonyplaystation"), "ps2" to listOf("playstation2", "sonyplaystation2", "ps2roms", "ps2iso", "ps2isos"), "ps3" to listOf("playstation3"),
    "ps4" to listOf("playstation4"), "psp" to listOf("playstationportable"), "psvita" to listOf("vita", "psv"),
    "n3ds" to listOf("3ds", "nintendo3ds"), "nds" to listOf("ds", "nintendods"), "gba" to listOf("gameboyadvance"),
    "gbc" to listOf("gameboycolor"), "gb" to listOf("gameboy"), "snes" to listOf("supernintendo"),
    "n64" to listOf("nintendo64"), "gc" to listOf("gamecube"), "wiiu" to listOf("wii u"), "dreamcast" to listOf("dc"),
    "genesis" to listOf("sega genesis"), "megadrive" to listOf("md", "sega megadrive"), "mastersystem" to listOf("sms"),
    "gamegear" to listOf("gg"), "pcengine" to listOf("pce"), "neogeo" to listOf("neo geo"), "xbox360" to listOf("x360"),
    "saturn" to listOf("segasaturn"), "atari2600" to listOf("2600"),
)

/** Orden de la cinta: primero las más usadas en una consola portátil. */
private val ORDEN = listOf(
    "switch2", "switch", "ps2", "gc", "wii", "wiiu", "psp", "psvita", "n3ds", "nds", "gba", "gbc", "gb", "snes", "sfc", "nes", "famicom",
    "n64", "psx", "ps3", "ps4", "xbox", "xbox360", "dreamcast", "saturn", "genesis", "megadrive", "mastersystem", "gamegear",
    "segacd", "sega32x", "pcengine", "tg16", "neogeo", "arcade", "mame", "fbneo", "cps1", "cps2", "cps3", "dos", "scummvm", "rpgmaker",
)

/** Todas las consolas que Rissho sabe abrir: las mismas que ES-DE para Android (heredado de Origami). */
object Consolas {
    const val PORTS = "ports"
    const val ANDROID = "androidgames"
    const val RPGMAKER = "rpgmaker"

    /** Reglas de ES-DE: nombre del emulador -> "paquete/actividad" en orden de preferencia. */
    var reglas: Map<String, List<String>> = emptyMap()
        private set

    var todas: List<Consola> = emptyList()
        private set

    @Volatile private var cargado = false

    /** Lee el catálogo (assets/sistemas.json, generado desde ES-DE). */
    @Synchronized
    fun cargar(ctx: Context) {
        if (cargado) return
        val texto = ctx.assets.open("sistemas.json").bufferedReader().use { it.readText() }
        val o = JSONObject(texto)
        val r = o.getJSONObject("reglas")
        reglas = r.keys().asSequence().associateWith { k ->
            val a = r.getJSONArray(k)
            (0 until a.length()).map { a.getString(it) }
        }
        val s = o.getJSONArray("sistemas")
        val lista = ArrayList<Consola>(s.length())
        for (i in 0 until s.length()) {
            val j = s.getJSONObject(i)
            val id = j.getString("id")
            if (id == "android" || id == "androidapps" || id == "biomeria") continue
            val ext = j.getJSONArray("ext").let { a -> (0 until a.length()).map { a.getString(it).lowercase() }.filter { it.isNotEmpty() }.toSet() }
            val cmds = j.getJSONArray("cmds").let { a ->
                (0 until a.length()).map { a.getJSONArray(it).let { c -> Comando(c.getString(0), c.getString(1)) } }
            }
            lista += crear(
                id, j.getString("nombre"), ext, cmds, j.optString("libretro", "").takeIf { it.isNotEmpty() && it != "null" },
                j.optString("icono", "").takeIf { it.isNotEmpty() && it != "null" },
            )
        }
        todas = lista.sortedWith(compareBy<Consola>({ ORDEN.indexOf(it.id).let { p -> if (p < 0) 999 else p } }, { it.bonito }))
        indice = null
        cargado = true
    }

    private fun crear(id: String, completo: String, ext: Set<String>, cmds: List<Comando>, libretro: String?, icono: String?): Consola {
        val v = VISUALES[id]
        val bonito = v?.bonito ?: BONITOS[id] ?: completo
        val color = v?.color ?: colorDe(id)
        return Consola(
            id = id, corto = v?.corto ?: cortoDe(completo), bonito = bonito,
            carpetas = (listOf(id) + (v?.alias ?: emptyList()) + (ALIAS[id] ?: emptyList())).distinct(),
            extensiones = ext, color = color, tinta = v?.tinta?.takeIf { it != 0L } ?: tintaPara(color),
            comandos = cmds, carpetasSonJuegos = v?.carpetasJuegos ?: false, libretro = libretro, icono = icono ?: libretro,
        )
    }

    /** Texto blanco sobre colores oscuros, tinta oscura sobre colores claros. */
    fun tintaPara(color: Long): Long {
        val r = ((color shr 16) and 0xFF) / 255.0
        val g = ((color shr 8) and 0xFF) / 255.0
        val b = (color and 0xFF) / 255.0
        fun lin(c: Double) = if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        val l = 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
        return if (l > 0.42) 0xFF1F2A44 else 0xFFFFFFFF
    }

    private fun cortoDe(completo: String): String {
        val sinMarca = completo.split(' ').let { p -> if (p.size > 1) p.drop(1).joinToString(" ") else completo }
        return if (sinMarca.length <= 8) sinMarca else sinMarca.split(' ').joinToString("") { it.take(1) }.take(5).uppercase()
    }

    private fun colorDe(id: String): Long {
        val paleta = listOf(0xFF6B4EFF, 0xFFE8603C, 0xFF2F80ED, 0xFFD6336C, 0xFF0F8F7E, 0xFFB7791F, 0xFF7E57C2, 0xFF00838F, 0xFFC0392B)
        return paleta[Math.floorMod(id.hashCode(), paleta.size)]
    }

    private var indice: Map<String, Consola>? = null

    private fun porNombreCarpeta(): Map<String, Consola> =
        indice ?: (todas.flatMap { c -> c.carpetas.drop(1).map { it.lowercase().replace(" ", "") to c } } +
            todas.map { c -> c.id.lowercase() to c }).toMap().also { indice = it }

    /** La consola de una carpeta por su nombre («ps2», «PlayStation 2», «Sony - PlayStation 2»...). */
    fun porCarpeta(nombre: String): Consola? {
        val mapa = porNombreCarpeta()
        val n = nombre.lowercase().replace(" ", "").trim()
        mapa[n]?.let { return it }
        val sinSignos = n.replace(Regex("[-_.]"), "")
        if (sinSignos.isEmpty()) return null
        return mapa[sinSignos] ?: mapa.entries.firstOrNull { it.key.replace(Regex("[-_.]"), "") == sinSignos }?.value
    }

    fun porId(id: String): Consola? = todas.firstOrNull { it.id == id }

    fun orden(id: String): Int = todas.indexOfFirst { it.id == id }.let { if (it < 0) 9999 else it }
}
