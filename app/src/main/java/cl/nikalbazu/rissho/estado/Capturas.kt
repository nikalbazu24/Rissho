package cl.nikalbazu.rissho.estado

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

/** Las capturas de pantalla del equipo (las que sacas jugando), de la más nueva a la más vieja. */
object Capturas {
    fun buscar(ctx: Context): List<Uri> = try {
        val salida = ArrayList<Uri>()
        val col = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        ctx.contentResolver.query(
            col,
            arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.RELATIVE_PATH, MediaStore.Images.Media.BUCKET_DISPLAY_NAME),
            null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )?.use { c ->
            while (c.moveToNext() && salida.size < 300) {
                val ruta = (c.getString(1) ?: "") + "/" + (c.getString(2) ?: "")
                if (ruta.contains("screenshot", true) || ruta.contains("captura", true) || ruta.contains("retroarch", true)) {
                    salida += ContentUris.withAppendedId(col, c.getLong(0))
                }
            }
        }
        salida
    } catch (e: Exception) {
        Fallas.anotar(e)
        emptyList()
    }
}
