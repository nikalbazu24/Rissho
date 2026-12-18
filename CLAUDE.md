# Rissho (para Claude)

- Dueño: Nicolás (Nikalbazu24), psicólogo escolar en Chile, no programa. Hablarle en español de Chile, sin jerga. Horas en formato 24 h.
- Claude decide como programador; Nicolás aprueba diseños. Diseño nuevo = boceto interactivo ANTES de programar.
  Boceto aprobado: lienzo «Nuevo frontend» (página «Mezcla: Plaza + Cinta» y «Juegos dentro de la consola»).
- Al empezar cada encargo: decir en una línea qué modelo conviene y esperar si conviene cambiar.
- Cada versión se publica sola en Releases al subir a `main` (`.github/workflows/publicar.yml`, versión 1.0.<número de compilación>).
  Antes de subir, actualizar `docs/novedades.md` (son las notas de la versión).
- Sin Android SDK ni Maven en la sesión: se compila SOLO en GitHub Actions. Errores en la pestaña Actions (paso «Mostrar errores»).
- Firma fija en `firma/rissho.jks` (contraseña en app/build.gradle.kts): no cambiarla o las versiones no se instalan encima.
- Reportes de fallas: `estado/Fallas.kt` manda al receptor de Apps Script del Drive de Nicolás (el de Origami, con app "diptico"
  y el texto empezando con «RISSHO»).

## Cómo está armado (Kotlin + Compose, paquete cl.nikalbazu.rissho)
- `estado/Rissho.kt`: todo el estado (estado de Compose) y lo que hace cada botón. La interfaz solo dibuja.
- `ui/`: `Raiz` arma todo; `Lienzo` escala el boceto de 1280×720 (1 dp = 1 px del boceto); `Inicio` (cinta, vistas, detalle,
  barra de arriba); `Paneles` (menús de opciones, teclado en pantalla, aviso, animación al abrir); `Pantallas` (Ajustes, Buscar,
  Actividad, Capturas, Música, Bienvenida).
- `data/`: `Consolas` (catálogo de ES-DE en assets/sistemas.json, heredado de Origami), `Biblioteca` (buscar juegos),
  `Almacen` (ajustes y JSON en filesDir/almacen), `Portadas` (libretro-thumbnails), `Fuentes` (todas las plataformas de imágenes:
  libretro, Wikipedia, RetroArch, fotos incluidas y, con claves en Ajustes › Cuentas de imágenes, SteamGridDB, ScreenScraper, IGDB,
  TheGamesDB, RAWG). El selector de imágenes vive en `Rissho.abrirSelector` y `ui/Paneles.SelectorImagenes`.
- `emu/Lanzador.kt`: abre juegos con las reglas de ES-DE (heredado de Origami).
- Regla de Nicolás: TODA consola (tarjeta de la cinta) y TODO juego tienen sus opciones con el botón X.
