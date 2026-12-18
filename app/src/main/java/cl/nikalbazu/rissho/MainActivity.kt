package cl.nikalbazu.rissho

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import cl.nikalbazu.rissho.estado.Boton
import cl.nikalbazu.rissho.estado.Pantalla
import cl.nikalbazu.rissho.estado.Rissho
import cl.nikalbazu.rissho.ui.Raiz
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private var alElegirCarpeta: ((Uri?) -> Unit)? = null
    private var alPermiso: ((Boolean) -> Unit)? = null

    private val elegirCarpeta = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        alElegirCarpeta?.invoke(uri)
        alElegirCarpeta = null
    }

    private var alElegirImagen: ((Uri?) -> Unit)? = null

    private val elegirImagen = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        alElegirImagen?.invoke(uri)
        alElegirImagen = null
    }

    private val pedirPermiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        alPermiso?.invoke(ok)
        alPermiso = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Rissho.iniciar(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        pantallaCompleta()
        Rissho.pedirCarpeta = { alListo ->
            alElegirCarpeta = alListo
            try { elegirCarpeta.launch(null) } catch (e: Exception) { alElegirCarpeta = null; Rissho.avisar("Android no dejó abrir el selector de carpetas.") }
        }
        Rissho.pedirImagen = { alListo ->
            alElegirImagen = alListo
            try { elegirImagen.launch(arrayOf("image/*")) } catch (e: Exception) { alElegirImagen = null; Rissho.avisar("Android no dejó abrir tus archivos.") }
        }
        Rissho.pedirPermisoImagenes = { alListo ->
            val permiso = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(this, permiso) == PackageManager.PERMISSION_GRANTED) alListo(true)
            else { alPermiso = alListo; pedirPermiso.launch(permiso) }
        }
        // El gesto o botón «atrás» de Android es el botón B. Rissho es un lanzador: nunca se cierra con atrás.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { Rissho.boton(Boton.B) }
        })
        setContent { Raiz() }
    }

    private fun pantallaCompleta() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) pantallaCompleta()
    }

    override fun onResume() {
        super.onResume()
        Rissho.alVolver()
    }

    override fun onPause() {
        super.onPause()
        Rissho.alIrse()
        soltarStick()
    }

    // ---------- Botones ----------

    private var ultimaRepeticion = 0L

    private fun traducir(code: Int, deMando: Boolean): Boton? {
        val n = Rissho.nintendo
        return when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> Boton.ARRIBA
            KeyEvent.KEYCODE_DPAD_DOWN -> Boton.ABAJO
            KeyEvent.KEYCODE_DPAD_LEFT -> Boton.IZQ
            KeyEvent.KEYCODE_DPAD_RIGHT -> Boton.DER
            KeyEvent.KEYCODE_BUTTON_A -> if (n) Boton.B else Boton.A
            KeyEvent.KEYCODE_BUTTON_B -> if (n) Boton.A else Boton.B
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Boton.A
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK -> Boton.B
            KeyEvent.KEYCODE_BUTTON_X -> Boton.X
            KeyEvent.KEYCODE_BUTTON_Y -> Boton.Y
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_PAGE_UP -> Boton.L
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_PAGE_DOWN -> Boton.R
            KeyEvent.KEYCODE_BUTTON_L2 -> Boton.ZL
            KeyEvent.KEYCODE_BUTTON_R2 -> Boton.ZR
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> Boton.START
            KeyEvent.KEYCODE_BUTTON_SELECT -> Boton.SELECT
            // Desde un teclado de verdad (para probar en un teléfono o un PC): Q y E cambian de consola, X e Y como el mando.
            KeyEvent.KEYCODE_Q -> if (!deMando && !escribiendo()) Boton.L else null
            KeyEvent.KEYCODE_E -> if (!deMando && !escribiendo()) Boton.R else null
            KeyEvent.KEYCODE_X -> if (!deMando && !escribiendo()) Boton.X else null
            KeyEvent.KEYCODE_Y -> if (!deMando && !escribiendo()) Boton.Y else null
            // Z y C hacen de ZL y ZR (ir al espacio personal).
            KeyEvent.KEYCODE_Z -> if (!deMando && !escribiendo()) Boton.ZL else null
            KeyEvent.KEYCODE_C -> if (!deMando && !escribiendo()) Boton.ZR else null
            else -> null
        }
    }

    private fun escribiendo(): Boolean = Rissho.teclado != null || Rissho.pantalla == Pantalla.BUSCAR

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val deMando = event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK)
        // Escribir con un teclado físico en el buscador o en el teclado en pantalla.
        if (!deMando && escribiendo() && event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_DEL) { Rissho.borrarLetra(); return true }
            val ch = event.unicodeChar
            if (ch != 0 && event.keyCode !in setOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_TAB)) {
                val c = ch.toChar()
                if (c.isLetterOrDigit() || c == ' ' || c in ",.-:'!?&") { Rissho.escribir(c); return true }
            }
        }
        val b = traducir(event.keyCode, deMando) ?: return super.dispatchKeyEvent(event)
        if (b == Boton.ZL || b == Boton.ZR) ultimoGatilloTecla = SystemClock.uptimeMillis()
        if (event.action == KeyEvent.ACTION_DOWN) {
            if ((b == Boton.ZL || b == Boton.ZR) && event.repeatCount > 0) return true
            if (event.repeatCount > 0) {
                // Mantener una flecha recorre la lista, pero sin pasar volando.
                if (b !in setOf(Boton.ARRIBA, Boton.ABAJO, Boton.IZQ, Boton.DER)) return true
                val ahora = SystemClock.uptimeMillis()
                if (ahora - ultimaRepeticion < 90L) return true
                ultimaRepeticion = ahora
            }
            Rissho.boton(b)
        }
        return true
    }

    // ---------- Palanca analógica y cruceta como «sombrero» ----------

    private val manejador = Handler(Looper.getMainLooper())
    private var direccion: Boton? = null
    private val repetir = object : Runnable {
        override fun run() {
            direccion?.let { Rissho.boton(it) }
            manejador.postDelayed(this, 110L)
        }
    }

    private fun soltarStick() {
        direccion = null
        manejador.removeCallbacks(repetir)
    }

    // Gatillos analógicos (ZL y ZR): algunos mandos los mandan como eje y no como tecla.
    private var ultimoGatilloTecla = 0L
    private var zlApretado = false
    private var zrApretado = false

    private fun gatillos(event: MotionEvent) {
        val l = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE))
        val r = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS))
        val porTecla = SystemClock.uptimeMillis() - ultimoGatilloTecla < 600L
        if (l > 0.6f && !zlApretado) { zlApretado = true; if (!porTecla) Rissho.boton(Boton.ZL) } else if (l < 0.3f) zlApretado = false
        if (r > 0.6f && !zrApretado) { zrApretado = true; if (!porTecla) Rissho.boton(Boton.ZR) } else if (r < 0.3f) zrApretado = false
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.isFromSource(InputDevice.SOURCE_GAMEPAD)) && event.action == MotionEvent.ACTION_MOVE) {
            gatillos(event)
            val hx = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val x = if (abs(hx) > 0.5f) hx else event.getAxisValue(MotionEvent.AXIS_X)
            val y = if (abs(hy) > 0.5f) hy else event.getAxisValue(MotionEvent.AXIS_Y)
            val nueva = when {
                abs(x) < 0.55f && abs(y) < 0.55f -> null
                abs(x) > abs(y) -> if (x > 0) Boton.DER else Boton.IZQ
                else -> if (y > 0) Boton.ABAJO else Boton.ARRIBA
            }
            if (nueva != direccion) {
                soltarStick()
                direccion = nueva
                if (nueva != null) {
                    Rissho.boton(nueva)
                    manejador.postDelayed(repetir, 380L)
                }
            }
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}
