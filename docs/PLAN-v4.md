# Plan v4 — Centi

Rama `claude/app-v4`. Fuente de verdad: `docs/REQ-v4.md` (si este plan lo contradice, gana el REQ). v3 está descrita en `docs/PLAN-v3.md`.
Base de código: `app/src/main/java/io/github/andru1001/centi/` (abreviado `centi/`). Tests JVM: `app/src/test/java/io/github/andru1001/centi/`.

Cómo trabajar (igual que en v3):
- Cuatro bloques (H1–H4) divididos en pasos. **CI en verde antes de empezar el bloque siguiente.** Push cada 2 o 3 pasos.
- No hay Android SDK en local. Lo marcado `[puro]` se compila y prueba antes del push con kotlinc 2.2.21 (Apéndice C). Un archivo `[puro]` no puede importar `android.*`, `androidx.*`, `R` ni entidades Room.
- **Privacidad:** la captura de horario del usuario (`/root/.claude/uploads/…/fa55e96d-image.jpg`) tiene su nombre y código de alumno. Nunca se copia al repo ni se usan sus textos en tests; los tests del horario usan los fixtures sintéticos del Apéndice B. Nunca registrar (`Log`) el texto del OCR.
- Nada de `fallbackToDestructiveMigration`. Nada de librerías nuevas (todo lo de v4 sale con lo que ya hay: Compose BOM 2025.09.00, Room 2.7.2, ML Kit, pdfbox-android, FileProvider de `core-ktx`).

---

## 1. Decisiones clave

| Tema | Decisión | Por qué |
|---|---|---|
| Datos de las piezas de Centi | **Objeto Kotlin generado** (`centi/CentiRig.kt`, `[puro]`) con un script (`design/centi-anim/gen_centi_kotlin.py`, Apéndice A) que lee `centi_manifest.json`, y una lista de `R.drawable` (`centi/CentiSprites.kt`) en el mismo orden. No se copia el JSON a assets. | Sin parseo JSON ni E/S en el arranque, tipado, probable en JVM y a salvo de R8/`shrinkResources` (cada sprite queda referenciado por `R.drawable.*`, no por nombre). El manifest sigue siendo la única fuente: si cambia, se regenera. |
| Sprites | 29 PNG copiados tal cual a `app/src/main/res/drawable-nodpi/` (128 KB). Se tiñen con `ColorFilter.tint(color, BlendMode.SrcIn)`. | `nodpi` evita reescalados por densidad: un px del sprite = una unidad del lienzo 520×400. |
| Dibujo de Centi | Un solo `Spacer` con `drawWithCache` + `graphicsLayer(compositingStrategy = Offscreen)`; el tiempo se lee **solo en la fase de dibujo** (estado `frameNanos` escrito en un bucle `withFrameNanos`). Transformaciones rígidas por pieza (traslación + rotación), nunca escalas. | Sin recomposición por frame. `Offscreen` hace falta para recortar (BlendMode.Clear) la rendija del parpadeo y la ceja. |
| Convención de ángulos | Las fórmulas de `render.py` usan grados de PIL (positivo = antihorario). En Compose: `rotate(-ang, pivote)`. **Verificado**: reimplementando con esta convención los fotogramas coinciden con los de `render.py` (IoU 0,95–0,99 en los 4 modos; con el signo invertido baja a 0,77–0,89). | Evita que la animación salga “al revés” respecto al GIF aprobado. |
| Parpadeo | Independiente del modo: patrón determinista (cierres de 140 ms a los 3,6 / 8,8 / 13,2 s de un ciclo de 13,2 s). La rendija se hace rellenando el hueco del ojo del sprite y recortando una elipse. | En `render.py` el ojo es un hueco del sprite y dibujar la rendija encima no lo cierra (en el GIF el parpadeo casi no se ve). El REQ pide “ojo → rendija”. |
| Esquina girada de la tarjeta | Se elimina. La cara pasa a ser una columna: cabecera (curso + valor) · insignia + título con **autoajuste** (`BasicText(autoSize = TextAutoSize.StepBased(18.sp, 28.sp))`, máx. 3 líneas) · bloque inferior fijo (chips, fecha, Confirmar fecha, cuenta atrás). | El bloque inferior se mide primero y nunca se recorta; lo que se encoge es el título. |
| Franjas traseras | Fondo neutro teñido del color del curso, escalonado por profundidad (14/20/26/32 %), borde de 1 dp, sombra de 3 dp, contenido arriba (punto + nombre corto + título + valor) y “+N”. `STRIPE = 34.dp`. | En v3 el texto no se veía: el `Row` de 28 dp era hijo directo de `Surface` (que propaga las restricciones mínimas), se estiraba a toda la tarjeta y el texto quedaba centrado detrás de la frontal. |
| Botón “Confirmar fecha” en la tarjeta | Se dibuja en la cara, pero el toque lo resuelve la capa de gestos estable del mazo con *hit-test* del rectángulo del botón (`localBoundingBoxOf`). | La capa de gestos de v3 tapa toda la pila; mover el gesto a cada carta rompería el arrastre/lanzamiento. |
| Palabras prohibidas | Test JVM `NoForbiddenWordsTest` que recorre `strings.xml` y los literales de cadena de `src/main` y falla si aparece `\b(mazo|cartas?|patas?)\b`. Los nombres de código (`DeckScreen`, paquete `ui.deck`) se quedan. | Garantiza el renombrado hoy y en el futuro sin renombrar paquetes. |
| “Patas” | Desaparece el concepto. Se sustituye por “hechas en el ciclo” (`doneInCycle`, misma ventana que las patas de v3). Fuera hitos, sombreros y lentes. | REQ §1 y §4. |
| Base de datos | **Una sola migración 2→3**, en H2, con todo lo de v4: tablas `class_sessions`, `subtasks`, `attachments` y columnas `events.dateRule`, `courses.scheduleName`. Sin claves foráneas: el borrado en cascada se hace en una transacción de la app y después se borran los archivos. | Igual que v3 (`Migration1To2`); los archivos no se pueden borrar con FK. Una sola migración = un solo test y un solo riesgo. |
| Edición de subtareas y adjuntos | En la pantalla de edición son **borradores** que se guardan con “Guardar” (como el resto de campos). En la hoja de acciones de Inicio las subtareas se marcan al instante. | Coherente con la pantalla de edición (Volver descarta). La hoja es un atajo rápido. |
| Horario por OCR | Tokens palabra a palabra de ML Kit (`TextRecognizerHelper.recognizeTokens`, ya existe, devuelve `PdfToken`) y algoritmo propio por posiciones (`ScheduleParser`, `[puro]`). No se usan las líneas de ML Kit. | ML Kit puede fundir en una “línea” textos de columnas vecinas a la misma altura; por palabras se asigna cada una a su columna por su centro. **Validado** con un OCR local sobre la captura (sin el pie con datos personales): 12/12 bloques con día, hora y aula correctos, incluso con espacios perdidos (“TEC.DEMATERIALES”), “O2”→“02”, “·”→“.”/“:”, sin tildes, con dos cabeceras de día quitadas y con el pie presente. |
| Emparejar nombres | Programación dinámica que segmenta la abreviatura (sin espacios ni puntos) en prefijos ordenados de las palabras del nombre del curso; los romanos deben coincidir enteros; saltar palabras significativas penaliza. **Validado** con los 6 casos del REQ y con las versiones sin espacios del OCR. | Las abreviaturas de la U son prefijos de palabra; el OCR pierde espacios y puntos, así que no se puede depender de ellos. |
| Regla de fecha estimada | Columna `events.dateRule` (`AUTO` = 1.ª clase si hay horario, si no viernes; `SECOND`; `FRIDAY`). | Al guardar un horario nuevo hay que saber qué eligió el usuario para recalcular sin pisarlo. |
| “Empieza hoy” | Se calcula, no se guarda. Notificación a las 9:00 con `requestCode = eventId*10 + 5` (los avisos usan 1, 2, 3 y 7). | Sin columna nueva; el dígito 5 no colisiona. |
| Versión | `versionName = "4.0.$versionCode"`. | |

---

## 2. Build, CI y versión

- `app/build.gradle.kts`: `versionName = "4.0.$versionCode"`. Sin dependencias nuevas.
- `.github/workflows/android.yml`: en el paso “Esquema Room (revisión)” imprimir `3.json` en vez de `2.json`:
  `run: cat app/schemas/io.github.andru1001.centi.data.AppDatabase/3.json || true`.
- KSP solo exporta el JSON de la versión actual y en CI la carpeta `app/schemas/` empieza vacía. Por eso, al pasar a la versión 3, `Migration1To2Test.schemaMatchesExported2Json` cambia `assertEquals(…, file.exists())` por `assumeTrue("sin 2.json", file.exists())`. Opcional: si `gh` tiene acceso al repo, descargar `2.json` del artefacto `room-schemas-*` del último run verde de `claude/app-v3` (`gh run download <id> -n room-schemas-<n>`) y commitearlo en `app/schemas/io.github.andru1001.centi.data.AppDatabase/2.json`. Tras el primer CI verde de H2, commitear también `3.json` (copiado del log o del artefacto).
- `app/proguard-rules.pro`: sin cambios (`-keep enum io.github.andru1001.centi.data.**` cubre `DateRule` y `AttachmentKind`).

---

## 3. Centi animado

### 3.1 Sprites y rig (H1)

1. Añadir `design/centi-anim/gen_centi_kotlin.py` (Apéndice A, probado en local) y ejecutarlo desde la raíz: `mkdir -p app/src/main/res/drawable-nodpi && python3 -I design/centi-anim/gen_centi_kotlin.py`. Copia los 29 PNG a `res/drawable-nodpi/` y escribe:
   - `centi/CentiRig.kt` `[puro]`: `enum class PartKind { SEG, LEG, ANTENNA }`, `class RigPart(name, kind, seg, index, left, top, width, height, pivotX, pivotY, attachX, attachY)` y `object CentiRig { WIDTH = 520f; HEIGHT = 400f; SEGMENTS = 12; EYE_X = 96.4f; EYE_Y = 305.2f; EYE_R = 8.9f; val parts: List<RigPart> }` en el orden del manifest. `kind` se deduce del **nombre** (el campo `kind` del manifest trae valores rotos: `leg1`, `leg11`, `leg11_1`). `index` = sufijo `_N` (0 en segmentos). En los segmentos `attach = pivot`.
   - `centi/CentiSprites.kt`: `internal val CENTI_DRAWABLES: IntArray = intArrayOf(R.drawable.centi_seg00, …)` en el mismo orden.
   - Ambos con la cabecera “Generado por … No editar a mano”.
2. `centi/CentiSpriteCache.kt` (Android): `object CentiSpriteCache { fun get(res: Resources): List<ImageBitmap> }` con `@Volatile` + `synchronized`; carga una sola vez con `ImageBitmap.imageResource(res, id)` (la función no composable de `androidx.compose.ui.res`). Se comparte entre todas las instancias de Centi.
3. **`CentiRigTest`** `[puro]`: 29 piezas; 12 segmentos con `seg` 0..11 sin repetir; 2 antenas en el segmento 0 (índices 0 y 1); 15 piernas; nombres únicos que casan con `^centi_[a-z0-9_]+$`; todas las piezas dentro de `[0, 520] × [0, 400]`; las patas y antenas tienen `attach` distinto de `pivot`; y cada `name` tiene su `.png` en `src/main/res/drawable-nodpi/` (probar `File("src/main/res/drawable-nodpi")` y, si no existe, `File("app/src/main/res/drawable-nodpi")`, para que funcione en Gradle y con kotlinc desde la raíz).

### 3.2 Movimiento `[puro]` (`centi/CentiMotion.kt`, H1)

```kotlin
enum class CentiMode(val durationMs: Long?) { IDLE(null), WALK(1200), HAPPY(2400), ANGRY(2400) }

/** Pose de un instante. Unidades del lienzo 520x400; ángulos en grados con la convención del logo (positivo = antihorario). */
class CentiPose {
    val dx = FloatArray(12); val dy = FloatArray(12); val ang = FloatArray(12); val leg = FloatArray(12)
    var ant = 0f; var eyeClosed = false; var angry = false; var stars = 0f   // stars = escala 0..1
    fun reset()            // todo a 0/false = Centi idéntico al logo
    fun copyFrom(o: CentiPose)
}

object CentiMotion {
    const val LOOP_MS = 2400L        // = 60 fotogramas × 40 ms del GIF aprobado
    const val BLEND_MS = 180L
    const val BLINK_MS = 140L
    val BLINK_AT_MS = longArrayOf(3600, 8800, 13200)   // ciclo de 13 200 ms
    fun pose(mode: CentiMode, t: Float, out: CentiPose)          // t = ms / LOOP_MS (IDLE y WALK en bucle: t mod 1)
    fun blend(a: CentiPose, b: CentiPose, w: Float, out: CentiPose)   // lineal; booleanos y stars de b si w ≥ 0.5
    fun blinkClosed(elapsedMs: Long): Boolean    // m = elapsed mod 13200; cerrado si m ∈ [s−140, s) para algún s de BLINK_AT_MS
    fun appendageAngle(part: RigPart, pose: CentiPose): Float     // a2 (ver abajo)
    fun eyeCenter(pose: CentiPose, out: FloatArray)               // ojo transformado por la cabeza (para estrellas)
}
```

Fórmulas exactas (de `render.py`, función `frame`), con `w = 2πt` y `r` = índice de segmento (0 cabeza … 11 cola). Todo en unidades del lienzo (= px de la imagen de 1024 del logo):

| Modo | dy[r] | ang[r] (°) | leg[r] (°) | ant (°) | dx[r] | Otros |
|---|---|---|---|---|---|---|
| IDLE | `4·sin(w − 0.55r)` | `1.5·cos(w − 0.55r)` | `5·sin(2w + r)` | `7·sin(2w)` | 0 | `eyeClosed = blinkClosed(…)` |
| WALK | `7·sin(2w − 0.7r)` | `3·cos(2w − 0.7r)` | `16·sin(4w + rπ)` | `10·sin(4w)` | 0 | parpadeo normal |
| HAPPY | `h2 = frac(2(t − 0.012r))`; si `h2 < 0.7`: `−55·sin(π·h2/0.7)`, si no 0 | si `h2 < 0.7`: `4·sin(2π·h2)`, si no 0 | `18·sin(6w + r)` | `14·sin(4w)` | 0 | `eyeClosed = frac(2t) > 0.75`; `stars = h∈(0.15,0.65) ? sin(π(h−0.15)/0.5) : 0` con `h = frac(2t)` |
| ANGRY | 0 | 0 | `4·sin(8w + r)` | `−10 + 6·sin(8w)` | `9·sin(16w)·(t < 0.6 ? 1 : 0.2)` (igual para todos) | `angry = true`, ojo abierto |

- `frac(x) = x − floor(x)` (positivo también para x < 0, como el `%` de Python).
- Ángulo propio de cada apéndice (`appendageAngle`): antena índice 0 → `ant`; antena índice 1 → `−0.8·ant`; pata → `leg[seg] · (índice par ? +1 : −1)`.
- Duración de los modos de una vez: WALK 1200 ms (t de 0 a 0,5: una onda completa), HAPPY 2400 ms (dos saltitos; empieza y termina en reposo), ANGRY 2400 ms.
- Ojo transformado: `a = −ang[0]·π/180; ex' = px + (EYE_X−px)cos a − (EYE_Y−py)sin a + dx[0]; ey' = py + (EYE_X−px)sin a + (EYE_Y−py)cos a + dy[0]`, con `(px, py)` = pivote de `centi_seg00`.

**`CentiMotionTest`** `[puro]`:
- `reset()` → todo 0 y booleanos false.
- IDLE, t de 0 a 1 en pasos de 0,01: `|dy| ≤ 4.0001`, `|ang| ≤ 1.5001`, `|leg| ≤ 5.0001`, `|ant| ≤ 7.0001`, `dx == 0`. Desfase: `dy[1]` en t = 0 ≈ `4·sin(−0.55)` (±1e-4).
- WALK: `leg[1] == −leg[0]` para cualquier t (±1e-4); el máximo muestreado de `|leg[0]|` ≥ 15,9.
- HAPPY: en t = 0,175, `dy[0] ≈ −55` (±0,01) y `dy[11] ≈ −55·sin(π·0.086/0.7)` (±0,05); en t = 0 y en t = 0,999 todos los `dy` ≈ 0 (±0,5); `stars(0.2) ≈ 1`, `stars(0.05) == 0`.
- ANGRY: `dx` igual en los 12 segmentos; `|dx| ≤ 9`; en t = 0,7 `|dx| ≤ 1.8001`; `ant(0) == −10`; `angry == true`.
- `blend`: w = 0 → a, w = 1 → b, w = 0,5 → media.
- `blinkClosed` en 60 s muestreando cada 10 ms: fracción cerrada entre 2 % y 6 %; ningún tramo abierto supera 6,5 s; mismo resultado dos veces.
- `appendageAngle`: antena 1 = −0,8 × antena 0; patas pares/impares con signos opuestos.

### 3.3 Dibujo (`centi/AnimatedCenti.kt`, H1)

```kotlin
@Composable
fun AnimatedCenti(
    width: Dp,
    modifier: Modifier = Modifier,
    controller: CentiController = rememberCentiController(),
    baseMode: CentiMode = CentiMode.IDLE,          // IDLE o WALK en bucle (p. ej. “Leyendo…”)
    color: Color = LocalCentiColors.current.centiBody,
    reduceMotion: Boolean = rememberReduceMotion(),
)
/** Dibuja la pose (lo usan AnimatedCenti y las previews). */
fun DrawScope.drawCenti(sprites: List<ImageBitmap>, tint: ColorFilter, color: Color, pose: CentiPose, scratch: CentiScratch)
```
- Tamaño: `modifier.size(width, width * 400f / 520f)`. Nada de `clip`/`clipToBounds` en el propio Centi ni en su padre inmediato: los saltos suben hasta 55 unidades (≈ 14 % del alto) y la primera estrella sale hasta 16 unidades por la izquierda. Dejar ≥ 0,15·alto libre por encima.
- `Spacer(modifier.size(...).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache { … onDrawBehind { … } })`. En `drawWithCache` se preparan `tint = ColorFilter.tint(color, BlendMode.SrcIn)`, un `Path` reutilizable para las estrellas y las poses (`from`, `to`, `out`). En `onDrawBehind`: leer `controller.frameNanos` (estado) → `controller.computePose(now, baseMode, reduceMotion, out)` → `withTransform({ scale(s, s, Offset.Zero) })` con `s = size.width / 520f` → `drawCenti(...)`.
- Orden de dibujo dentro de `drawCenti` (todo en unidades del lienzo):
  1. **Patas y antenas** (todas las piezas no SEG, en orden del rig): `withTransform({ translate(dx[seg], dy[seg]); rotate(−ang[seg], pivote del segmento); rotate(−a2, attach de la pieza) }) { drawImage(bmp, Offset(left, top), colorFilter = tint) }`. Así la unión sigue a su segmento y la pata gira sobre su unión.
  2. **Segmentos** 0..11 (cabeza primero, la cola encima, como `render.py`): `withTransform({ translate(dx, dy); rotate(−ang, pivote) }) { drawImage(...) }`.
  3. **Ojo, ceja y símbolo de enojo**, dentro de la transformación de la cabeza (segmento 0), con `E = (EYE_X, EYE_Y)` y `R = EYE_R`:
     - Parpadeo (`eyeClosed`): `drawCircle(color, 1.2R, E)` (cierra el hueco del sprite) y `drawOval(Color.Black, topLeft = E − (1.15R, 0.22R), size = (2.3R, 0.44R), blendMode = BlendMode.Clear)` (rendija).
     - Enojo (`angry`): ceja recortada `drawLine(Color.Black, E + (−2.2R, −2.6R), E + (1.6R, −1.2R), strokeWidth = 12f, cap = StrokeCap.Butt, blendMode = BlendMode.Clear)`; símbolo de enojo de color `color` con centro `M = E + (−70, −175)`: para k = 0..3, `drawArc(color, startAngle = 90k − 45, sweepAngle = 120, useCenter = false, topLeft = M + 18·(cos(45°+90°k), sin(45°+90°k)) − (16, 16), size = (32, 32), style = Stroke(9f))` (mismos ángulos que PIL: 0° a las 3 en punto, sentido horario).
  4. **Estrellas** (`stars > 0`, fuera de la transformación de la cabeza, alrededor del ojo transformado `E'`): estrella de 4 puntas de radio `r = tamaño·stars`, polígono `(x, y−r) (x+0.3r, y−0.3r) (x+r, y) (x+0.3r, y+0.3r) (x, y+r) (x−0.3r, y+0.3r) (x−r, y) (x−0.3r, y−0.3r)`, en `E' + (−90, −120)` tamaño 22 y `E' + (40, −150)` tamaño 16. (La tercera de `render.py`, en `(−150, −40)`, quedaba fuera del encuadre del GIF aprobado: no se dibuja.)
- `drawImage(image, topLeft, colorFilter = tint)` usa filtrado bilineal por defecto: suficiente de 0,4× a 1,1×. Tamaño máximo recomendado: 176 dp de ancho (≈ 1,18× en el S25 Ultra).
- Previews: claro y oscuro con `reduceMotion = true` (Centi quieto = logo exacto) y una con `angry` forzado.

### 3.4 Controlador, transiciones, reducir animaciones y rendimiento

```kotlin
@Stable class CentiController {
    internal val frameNanos: MutableLongState            // único estado que cambia por frame
    fun play(mode: CentiMode)                           // WALK/HAPPY/ANGRY de una vez; IDLE cancela. Repetir reinicia.
    internal fun computePose(nowNanos: Long, baseMode: CentiMode, reduceMotion: Boolean, out: CentiPose)
}
@Composable fun rememberCentiController(): CentiController
@Composable fun rememberReduceMotion(): Boolean
```
- `play()` escribe una petición en un `mutableIntStateOf(seq)` + modo; `computePose` (fase de dibujo) la copia a **campos normales** (`activeMode`, `startNanos`, `fromMode`, `fromStartNanos`, `switchNanos`). No se escribe estado de Compose durante el dibujo.
- Al cambiar de modo (petición nueva o fin de un modo de una vez → vuelta a `baseMode`), durante `BLEND_MS = 180` se calculan las dos poses (el modo anterior sigue su fórmula) y se mezclan con `w = (now − switch)/180`. IDLE y WALK de base usan el tiempo desde que se compuso Centi (no se reinician).
- Bucle de frames (en `AnimatedCenti`): `LaunchedEffect(reduceMotion) { while (true) withFrameNanos { if (it − last ≥ 15_000_000L) { last = it; controller.frameNanos.longValue = it } } }` (tope de ~60 fps en la pantalla de 120 Hz). Con `reduceMotion = true`: bucle que hace `delay` hasta el próximo parpadeo y solo anima esos 140 ms (y los 2,4 s de una petición ANGRY).
- **Reducir animaciones** (`rememberReduceMotion`): `Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f`, releído en `ON_RESUME` (`LifecycleEventEffect`). En One UI lo activa “Quitar animaciones”. Con él: pose de reposo siempre; solo parpadeo; en ANGRY se muestran ceja y símbolo quietos (sin sacudida) durante 2,4 s; WALK y HAPPY no mueven nada.
- Rendimiento: un solo `Spacer` por Centi; 29 `drawImage` por frame; `Path` y poses preasignados; `drawWithCache` solo se reconstruye si cambian tamaño o color. Al salir de la composición (pestaña o fila de una lista fuera de pantalla) el `LaunchedEffect` se cancela; con la app en segundo plano `withFrameNanos` se suspende.

### 3.5 Dónde se usa y qué se borra

| Lugar | Antes (v3) | v4 |
|---|---|---|
| Inicio, fila inferior | `CentiView` 72×64 dp, 6 segmentos | `AnimatedCenti(width = 84.dp)` en la fila de 96 dp; `play(WALK)` al pasar de tarea (dentro de `advance`), `play(HAPPY)` con `LaunchedEffect(celebration?.eventId)`, `play(ANGRY)` en el easter egg (§4) |
| Inicio, sin tareas | `CentiView` 160×110 dp | `AnimatedCenti(width = 176.dp)` con el mismo controlador |
| Notas, cabecera | `CentiView` 132×96 dp + “N / 100” | `AnimatedCenti(width = 112.dp, color = onHeader)` + frase (§6.1) |
| `GradeDialog` | `CentiView` mini | `AnimatedCenti(width = 64.dp)` con `play(HAPPY)` en `LaunchedEffect(event.id)`; se quita el parámetro `legs` |
| Importar sílabo: Leyendo/sin tabla/error | `CentiView` 160×90 | `AnimatedCenti(width = 160.dp)`; en “Leyendo…” `baseMode = WALK` |
| Importar sílabo: globo final | `CentiView` 72×44 | `AnimatedCenti(width = 64.dp)` |
| Importar horario (nuevo) | — | Igual que importar sílabo |

**Se borran**: `centi/CentiLayout.kt`, `centi/CentiView.kt`, `centi/Accessories.kt`, `ui/components/ComingSoon.kt` (ya no se usa) y sus strings `soon_title`/`soon_import`, `res/drawable/ic_deck.xml` (la pestaña pasa a `Icons.Default.Home`); tests `centi/CentiLayoutTest.kt` y `centi/AccessoriesTest.kt`. `CycleMath.legsWindow` → `doneWindow` (mismo cálculo; renombrar en `CycleMathTest`). `legsCount` → `doneInCycleCount` (en `ui/tasks/CompletionViewModel.kt`); `CompletionViewModel.legs` → `doneInCycle`; `Celebration(eventId, doneAfter)`; `TasksUi.legs`/`GradesUi.legs` → `doneInCycle`.

---

## 4. Easter egg (H1)

`centi/CentiTaps.kt` `[puro]`:
```kotlin
enum class TapReaction { NONE, TICKLE, ANGRY }
data class TapResult(val reaction: TapReaction, val count: Int)
class TapCounter(val windowMs: Long = 5_000, val angryAt: Int = 10, val tickleFrom: Int = 4, val cooldownMs: Long = 3_000) {
    fun register(nowMs: Long): TapResult
}
object CentiTapPhrases {
    val ANGRY = listOf("¡Cha, qué pasa, chochera!", "¡Oe, oe, chochera, ya pe!", "¡Habla, causa! Ya me mareaste.")
    val TICKLE = listOf("Jaja, cosquillas", "Oe…", "Jaja, ya, ya", "Oe, tranqui", "¡Jaja, para!", "Oe, oe…")
    fun angry(seq: Int): String = ANGRY[Math.floorMod(seq, ANGRY.size)]
    fun tickle(count: Int): String = TICKLE[Math.floorMod(count - 4, TICKLE.size)]
}
```
`register`: si `now < cooldownUntil` → `NONE` (no cuenta). Quitar los toques con `now − t > windowMs`; añadir `now`; `count = size`. Si `count ≥ angryAt` → `ANGRY`, vaciar y `cooldownUntil = now + cooldownMs`. Si `count ≥ tickleFrom` → `TICKLE`. Si no → `NONE`.

UI (Inicio, toque sobre Centi; el `onLongClick` sigue callando el globo):
- `NONE` → siguiente mensaje (`tapIndex++`, como v3).
- `TICKLE` → el globo muestra `tickle(count)` durante 1,5 s (`reaction: CentiMessage?` en `remember`, limpiado con `LaunchedEffect(reaction) { delay(…) }`).
- `ANGRY` → `centi.play(ANGRY)` y el globo muestra `angry(angrySeq++)` durante 3 s (`angrySeq` en `rememberSaveable`). La reacción se ve aunque el globo esté callado.
- Sin vibración. `TapCounter` en `remember` con `SystemClock.uptimeMillis()`.

**`CentiTapsTest`**: 10 toques cada 100 ms → los toques 1–3 `NONE`, 4–9 `TICKLE` (count 4..9), el 10.º `ANGRY`; el siguiente a +500 ms → `NONE` (enfriamiento); tras 3 s vuelve a contar desde 1. 10 toques cada 600 ms → nunca `ANGRY` (en el 10.º quedan 9 en la ventana). Un toque justo a 5000 ms del primero todavía cuenta. `angry(3) == angry(0)`.

---

## 5. Tarjetas de Inicio, renombrado y colores

### 5.1 Cara de la tarjeta (`ui/deck/DeckCard.kt`, H1)

```
Surface(shape 20 dp, color cardFace, border 2 dp acento, shadowElevation 8 dp)
└ Box(padding 10 dp)
  └ Column(fillMaxSize, border 1 dp acento@35 %, radio 14 dp, padding 16 dp)
    ├ Row(Alignment.Top)                                   ← cabecera
    │   ├ Row(weight 1, CenterVertically, 8 dp): cuadrado 12 dp radio 3 (acento) + nombre del curso
    │   │     titleSmall Bold acento, maxLines 2, Ellipsis   (“Sin curso” / “Evento”)
    │   └ CornerValue (alineado a la derecha, widthIn(min = 64 dp)): big 36 sp ExtraBold lineHeight 36 sp + small 11 sp Medium, ambos acento, 1 línea
    ├ Spacer 12 dp
    ├ Column(Modifier.weight(1f))                           ← grupo que se encoge
    │   ├ insignia type.badgeText (como v3)
    │   ├ Spacer 8 dp
    │   └ BasicText(título, headlineMedium ExtraBold onSurface, maxLines 3, Ellipsis,
    │               autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 28.sp, stepSize = 1.sp))
    ├ Spacer 8 dp
    └ Column(spacedBy 6 dp)                                 ← bloque inferior, nunca se recorta
        ├ FlowRow de chips de estado (6 dp), solo si hay alguno: “Empieza hoy” (H4), “✓ 2/3 pasos” (H2)
        ├ fecha: "Viernes 11 de septiembre · Semana 3" (+ " · 7:00" si dueMinuteOfDay ≠ 1439) — bodyLarge onSurfaceVariant, maxLines 2
        ├ si dateEstimated: botón “Confirmar fecha” (H3; en H1 se deja la etiqueta “Fecha estimada” en este sitio)
        └ BasicText(relativeDue, titleLarge Bold, acento o error si vencida, maxLines 1,
                    autoSize = TextAutoSize.StepBased(16.sp, 22.sp, 1.sp))
```
- Se elimina el `CornerValue` girado 180° y el `padding(vertical = 72.dp)` del centro.
- Cuándo se trunca: solo el título (tras reducirse hasta 18 sp, con elipsis en la 3.ª línea) y el nombre del curso (2 líneas). Fecha y cuenta atrás nunca: la cuenta atrás se reduce hasta 16 sp en una línea.
- `TextAutoSize` está en `androidx.compose.foundation.text` desde foundation 1.8 (incluido en el BOM 2025.09.00). Si CI no lo resolviera: `BoxWithConstraints` en el grupo superior y `maxLines = ((maxHeight − alto insignia − 8.dp) / (28.sp en dp × 1,2)).toInt().coerceIn(1, 3)`.
- Chip de estado (`StatusChip(text, icon?)`): `Surface(RoundedCornerShape(8.dp), color = acento@12 %, border = 1 dp acento@40 %)` con `labelMedium` SemiBold en `onSurface`, padding 8×3 dp.
- Accesibilidad: la capa de gestos ya pone `contentDescription = título`; ampliarla a `"$título, $curso, $valor, $fecha, $cuentaAtrás"`.

### 5.2 Franjas traseras (`DeckStripe`, H1)

Constantes (`DeckState.kt`/`DeckScreen.kt`): `STRIPE = 34.dp`, `MAX_BACK = 4`, `SCALE_STEP = 0.035f`, `BACK_TINT = floatArrayOf(0.14f, 0.20f, 0.26f, 0.32f)` (d = 1..4).
- Firma: `DeckStripe(event, course, depth: Int, hiddenCount: Int, modifier)`. `DeckScreen` pasa `depth = d` y `hiddenCount = if (d == MAX_BACK) max(0, n − 1 − MAX_BACK) else 0`.
- `Surface(shape = 20 dp, color = lerp(cardFace, acento, BACK_TINT[d−1]), border = BorderStroke(1.dp, acento.copy(alpha = if (dark) 0.5f else 0.6f)), shadowElevation = 3.dp)`, tamaño completo (como v3).
- **Dentro, `Box(Modifier.fillMaxSize())` y en él un `Row(Modifier.align(Alignment.TopStart).fillMaxWidth().height(STRIPE).padding(horizontal = 14.dp), CenterVertically)`** (no poner el `Row` como hijo directo del `Surface`: ese fue el fallo de v3):
  punto 8 dp del acento · 8 dp · `shortName` (`labelLarge` Bold, `onSurface`, 1 línea) · `" · $título"` (`bodyMedium`, `onSurface`, `weight(1f)`, Ellipsis) · 8 dp · valor (`labelLarge` Bold, `onSurface`: “5%” / “2p” / día corto en eventos / “” sin valor) · si `hiddenCount > 0`: 6 dp + píldora `Surface(CircleShape, color = onSurface@12 %)` con `"+$hiddenCount"` (`labelSmall` Bold, padding 6×2 dp).
- Todo el texto va en `onSurface` (contraste AA sobre el fondo teñido en claro y oscuro); el color del curso lo llevan el punto, el borde y el tinte. Eventos: acento = `eventAccent`, nombre corto “★ Evento”. Sin curso: acento `primary`, “Sin curso”.
- Solo se compone `DeckCardFace` para `d ≤ 1` o la carta que vuelve (`returning`); para `d ≥ 2` su alfa era 0 (ahorra 4 caras con autoajuste).
- Así cada franja se cuenta: banda de 34 dp con borde propio, tono distinto por profundidad y la sombra de la carta de delante.

### 5.3 “Confirmar fecha” en la tarjeta (H3)

- En `DeckCardFace` (solo la frontal), el botón: `Surface(RoundedCornerShape(10.dp), color = acento@12 %, border = 1 dp acento)` con `Icons.Default.DateRange` 16 dp + “Confirmar fecha” (`labelLarge` SemiBold acento), alto 36 dp, padding 12 dp; `Modifier.onGloballyPositioned { onConfirmCoords(it) }` (nuevo parámetro `onConfirmCoords: ((LayoutCoordinates) -> Unit)? = null`).
- `DeckScreen` guarda `confirmCoords` (del botón) y `layerCoords` (de la capa de gestos, con `onGloballyPositioned`). En `detectTapGestures.onTap(offset)`: si `deck.isIdle && top.dateEstimated` y `layerCoords.localBoundingBoxOf(confirmCoords).contains(offset)` (ambos `isAttached`) → `datePickerFor = top`; si no → editar (como v3).
- Acción de accesibilidad extra “Confirmar fecha” en la capa de gestos cuando la frontal es estimada.
- `DatePickerDialog` (UTC medianoche como en Editar) con la fecha actual; Aceptar → `TasksViewModel.confirmDate(event, date)` = `repository.save(event.copy(dueDateEpochDay = date.toEpochDay(), dateEstimated = false))`. Se conserva la hora.

### 5.4 Renombrado (H1)

Buscar antes y después: `grep -rniE "\bcartas?\b|\bmazo\b|\bpatas?\b" app/src/main app/src/test README.md`.

`res/values/strings.xml`:
| clave | v4 |
|---|---|
| `channel_description` | Avisos antes de cada tarea según su peso |
| `cycles_help` | El ciclo actual sirve para convertir \"Semana 7\" en una fecha. |
| `nav_deck` | Inicio |
| `fab_new` | Nueva tarea |
| `add_event` | Añadir tarea |
| `edit_new_title` / `edit_edit_title` | Nueva tarea / Editar tarea |
| `delete_confirm_title` | Borrar tarea |
| `soon_title`, `soon_import` | (se borran) |
| `date_estimated` | (se borra en H3; la sustituye `confirm_date` = “Confirmar fecha”) |
| nuevos | `fab_schedule` = “Importar horario (captura)” (H3), `start_nudges_title` = “Aviso para empezar”, `start_nudges_help` = “A las 9:00 del día sugerido para empezar: 14 días antes si vale 25 % o más, 7 si 15 %, 3 si 5 %.” (H4), `channel_start_name` = “Para empezar a tiempo” (H4) |

Literales en Kotlin:
- `DeckScreen`: `"carta ${topIndex + 1} de $n"` → `"${topIndex + 1} de $n"`; `DeckHeader` (preview): `"carta 1 de 9"` → `"1 de 9"`.
- `TaskCompletion`: `"“${event.title}” hecha · ¡+1 pata!"` → `"“${event.title}” hecha"`.
- `CentiNavHost`: `Routes.DECK = "inicio"`; `"1 carta creada"`/`"$count cartas creadas"` → `"1 tarea creada"`/`"$count tareas creadas"`; icono de la pestaña Inicio = `Icons.Default.Home`.
- `ImportSyllabusScreen`: “Crear 1 tarea”/“Crear N tareas”; “Crear tareas a mano”; “Sílabo X · revisa y crea las tareas de una vez”; “Revisa y crea las tareas de una vez”; aviso de duplicados “tarea/tareas”; globo final (ver §11.6).
- `CourseDetailScreen`: “Aún no hay evaluaciones con peso en %. Añade una o créalas desde Inicio con el botón +.”; “Sus tareas quedarán sin curso.”
- `GradeMessages.courseLine`: “1 tarea pendiente” / “N tareas pendientes” (y `GradeMessagesTest`).
- `GradesScreen`: se quitan “N / 100”, “¡N patas!” y “patas de Centi este ciclo…” (§6.1).
- `CentiSpeech`: §7 (sin MILESTONE ni patas; “Mazo vacío” → “Nada en la lista. Disfruta, jefe.”; “¿Repasamos el mazo?” → “¿Repasamos lo que viene?”; “¡Un día más, una pata más!” → “Un paso a la vez.”).
- Comentarios KDoc con “carta/mazo”: actualizar los que se toquen (no los mira el test).
- `README.md`: no tiene las palabras. **Propuesta para la conversación principal** (este plan no lo cambia): actualizar en `CLAUDE.md` “Cartas académicas…” → “Tareas académicas…”, “Completar una carta…” → “Completar una tarea…” y añadir “migración 2 a 3 (v4)”.

**`NoForbiddenWordsTest`** `[puro]` (en `app/src/test/java/io/github/andru1001/centi/NoForbiddenWordsTest.kt`): base = `File("src/main")` o, si no existe, `File("app/src/main")`. Lee `res/values/strings.xml` (contenido de cada `<string>`) y todos los `.kt` de `java/`, extrae los literales con `Regex("\"(?:[^\"\\\\]|\\\\.)*\"")` (ignorando líneas que empiezan por `//`, `*` o `import`) y falla con la lista de casos si alguno casa con `Regex("(?i)\\b(mazo|cartas?|patas?)\\b")`.

### 5.5 Colores (H1)

- `ui/theme/Color.kt`: `PrimaryDark = #A78BFA` (6,8:1 sobre `#141218`; 6,0:1 sobre `#221E2B`), `OnPrimaryDark = #2E1065` (5,6:1 sobre `#A78BFA`). El resto igual.
- `ui/theme/CentiColors.kt`: claro `centiBody = #5B21B6` (8,5:1), `headerEnd = #7C3AED` (blanco encima 5,7:1; con `#8B5CF6` era 4,2:1); oscuro `centiBody = #8B5CF6` (4,4:1 sobre el fondo), `highlight = #A78BFA` (5,4:1 sobre el globo `#2B2633`). En las cabeceras moradas Centi va en `onHeader` (blanco / `#F3EDFF`).

---

## 6. Notas

### 6.1 Cabecera (H1)

`academic/GradesHeadline.kt` `[puro]`: `fun text(done: Int, total: Int, courses: Int, today: LocalDate): String`. Cuenta = tareas **académicas** de los cursos del ciclo actual (hechas y pendientes). Variante con `CentiSpeech.pick`-style: `variants[floorMod(today.toEpochDay().toInt()*7 + key.hashCode(), size)]`.
- `total == 0` → “Aún no hay evaluaciones en este ciclo. Importa un sílabo para empezar.”
- `done == 0` → “Este ciclo tienes {total} evaluaciones en tus {c} cursos. Vamos paso a paso.”
- `0 < done < total` → “Este ciclo llevas {d} de {t} trabajos hechos en tus {c} cursos. Vamos paso a paso.” · “Van {d} de {t} evaluaciones listas en {c} cursos. Sigue a tu ritmo.” · “{d} de {t} hechas este ciclo. Cada una suma.” · “Llevas {d} de {t}. Lo que falta se hace por partes.”
- `done == total` → “Completaste las {t} evaluaciones del ciclo. Buen trabajo.”
- Singulares: “1 evaluación”, “1 trabajo”, “tu curso” (en vez de “tus 1 cursos”).
- **`GradesHeadlineTest`**: una prueba por rama; singulares; determinismo (mismo día → mismo texto); en 7 días seguidos salen ≥ 2 variantes en la rama intermedia.

`GradesViewModel` → `GradesUi(…, doneCount, totalCount, courseCount)` (sin `legs`). `GradesHeader`: `Row(AnimatedCenti(112.dp, color = onHeader), 12 dp, Text(headline, bodyLarge, onHeader, weight 1))`; separador al 20 %; fila “Promedio ponderado” igual que v3.

### 6.2 Simulador “¿y si saco…?” (H4)

`academic/GradeSimulation.kt` `[puro]`:
```kotlin
data class SimEval(val id: Long, val weight: Double, val grade: Double?, val simGrade: Double?)
object GradeSimulation {
    /** Nota real si existe; si no, la simulada; si no, pendiente. */
    fun course(evals: List<SimEval>): CourseGrades = GradeMath.course(evals.map { Eval(it.weight, it.grade ?: it.simGrade) })
    /** others = (redondeada, créditos) de los demás cursos con nota final; thisCourse = (redondeada simulada o null, créditos). */
    fun cycleAverage(others: List<Pair<Int, Int>>, thisRounded: Int?, thisCredits: Int): Double?
}
```
- **`GradeSimulationTest`**: (40, 12 real) + (60, sim 15) → `final 13.80`, `rounded 14`, `passed`; sin la simulada → `final null`, `needed 9.5`; una simulada sobre una que ya tiene nota real no cambia nada; `cycleAverage([(15,3)], 14, 3) == 14.50`; `cycleAverage([], null, 3) == null`; `cycleAverage([(15,3)], null, 3) == 15.00`.
- `CourseDetailViewModel`: `simulating = MutableStateFlow(false)`, `simGrades = MutableStateFlow<Map<Long, Double>>(emptyMap())`; se combinan en `ui.simulation: SimulationUi?` (`grades`, `average`, `passed`, `completeness` = pendientes sin valor). `fun toggleSimulation()`, `fun setSim(id, text)` (con `GradeInput.parse`; texto inválido → error en el campo), `fun clearSim()`. **No se guarda nada**; se pierde al salir de la pantalla. Para el promedio del ciclo el VM observa los cursos del ciclo y sus evaluaciones (`buildCards` de `GradesViewModel`).
- UI (`CourseDetailScreen`): `FilterChip` “¿Y si saco…?” bajo el resumen. Activado:
  - El resumen se sustituye por la tarjeta “Simulación”: borde **punteado** (`drawBehind { drawRoundRect(tertiary, cornerRadius 18 dp, style = Stroke(1.5.dp, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))) }`), etiqueta “Simulación” (chip `tertiaryContainer`), “Nota final simulada **13,80 → 14 · Aprobado**” (o “Desaprobado” en `error`; si faltan notas: “Escribe una nota en cada pendiente para ver la final”), “Promedio del ciclo simulado: 14,50” (o “—”), y `TextButton` “Limpiar” y “Salir”.
  - En las filas pendientes el campo de nota pasa a simulación: `OutlinedTextField` con colores `tertiary`, prefijo “≈” y `placeholder` “¿?”; fondo de la fila `tertiaryContainer@25 %`. Las notas reales y los pesos quedan de solo lectura mientras dure la simulación.

---

## 7. `CentiSpeech` v4 `[puro]`

```kotlin
data class SpeechTask(
    val id: Long, val title: String, val courseShort: String?, val type: EventType, val due: LocalDate,
    val weightPercent: Double?,                 // solo PERCENT
    val dateEstimated: Boolean = false,
    val createdOn: LocalDate? = null,           // fecha local de createdAt (para “Empieza hoy”)
    val stepsTotal: Int = 0, val stepsDone: Int = 0,
)
data class SpeechContext(
    val now: LocalDateTime, val pending: List<SpeechTask>,
    val justCompletedCount: Int?,               // hechas en el ciclo tras completar (antes justCompletedLegs)
    val risks: List<CourseRisk>,
    val cycleStartEpochDay: Long? = null, val cycleWeeks: Int? = null,
)
enum class BubbleAction { NEXT, OPEN_EVENT, OPEN_SHEET }
data class CentiMessage(val key: String, val text: String, val highlight: String? = null,
                        val eventId: Long? = null, val action: BubbleAction = BubbleAction.NEXT)
```
Se quitan `legs` y MILESTONE. Prioridad (la última siempre GREETING); `{t}` = «título» (highlight), `{c}` = “ de ” + curso corto, `{w}` = peso con `ValueFormats.number`:

| # | key | Condición | Variantes | Acción | Bloque |
|---|---|---|---|---|---|
| 1 | DONE | `justCompletedCount != null` | “¡Hecha! Van {n} este ciclo.” · “Bien ahí, jefe. Llevas {n} este ciclo.” · “Una menos. {n} hechas este ciclo.” | NEXT | H1 |
| 2 | STEPS_DONE | primera con `stepsTotal > 0 && stepsDone == stepsTotal` | “Ya hiciste todos los pasos de {t}. ¿La marco como hecha?” · “Todos los pasos de {t} listos. Tócame y la marcamos como hecha.” | OPEN_SHEET | H2 |
| 3 | OVERDUE | como v3 | como v3 | NEXT | — |
| 4 | TODAY | como v3 | como v3 | NEXT | — |
| 5 | TOMORROW | como v3 | como v3 | NEXT | — |
| 6 | START_TODAY | académica con peso, `StartPlan.effectiveStart(due, w, createdOn) == today` y `due > today` (la de mayor peso) | “Hoy es buen día para empezar {t}{c} ({w}%). Faltan {d} días.” · “Jefe, toca arrancar {t}{c}: vale {w}% y faltan {d} días.” | NEXT | H4 |
| 7 | DATE_TBC | `dateEstimated` y `due ∈ [today, today+14]` (la más próxima) | “{t}{c} es {rel} y solo sé la semana. Confirma la fecha exacta con el profe y cámbiala aquí.” · “Ojo: de {t}{c} solo sé la semana ({rel}). Pregúntale al profe el día y lo confirmas aquí.” | OPEN_EVENT | H4 |
| 8 | HEAVY_WEEK | `HeavyWeek.upcoming(…)` no nulo | “La semana {n} viene pesada: {desc} que suman {w}%. Ve adelantando.” · “Se viene la semana {n} cargada: {desc} ({w}% en total). Mejor adelantar.” (highlight = “semana {n}”) | NEXT | H4 |
| 9 | BIG_EXAM | como v3 | como v3 | NEXT | — |
| 10 | RISK | como v3 | como v3 | NEXT | — |
| 11 | WEEK | como v3 | como v3 | NEXT | — |
| 12 | FREE_WEEK | como v3 | como v3 | NEXT | — |
| 13 | EMPTY | sin pendientes | “Nada pendiente. ¿Un descanso, jefe?” · “Nada en la lista. Disfruta, jefe.” · “Todo al día. ¡Así me gusta!” | NEXT | H1 |
| 14 | GREETING | siempre | 5–11 h: “¡Buenos días, jefe! ¿Qué haremos hoy?” · “Buenos días, jefe. Un paso a la vez.” — 12–18 h: “¿Qué haremos hoy, jefe?” · “Buenas tardes, jefe. ¿Repasamos lo que viene?” — resto: como v3 | NEXT | H1 |

`{rel}` de DATE_TBC: d = 0 “hoy”, 1 “mañana”, 2 “pasado mañana”, 3–6 “en {d} días”, 7–10 “en una semana”, 11–14 “en 2 semanas”. `{desc}` y `{w}` de HEAVY_WEEK salen de `WeekLoad` (§12.2).

UI del globo (`DeckScreen`): `onClick` según `message.action`: NEXT → `tapIndex++`; OPEN_EVENT → `onEditEvent(eventId)`; OPEN_SHEET → `sheetEvent = byId[eventId]`. El toque sobre Centi siempre va al easter egg/siguiente (§4).

**`CentiSpeechTest`** (now = 2026-10-06 15:00): se adaptan los de v3 (sin `legs`; `done = 35` → DONE contiene “35”; se borra la parte de MILESTONE). Nuevos: STEPS_DONE va antes que OVERDUE y lleva `OPEN_SHEET` + `eventId`; START_TODAY (EE 30 % que vence el 10-20 → empieza el 10-06) aparece después de TODAY/TOMORROW y antes de DATE_TBC; DATE_TBC con `dateEstimated` a 14 días contiene “en 2 semanas” y `action == OPEN_EVENT`; a 15 días no aparece; HEAVY_WEEK (dos EE de 20 % en la semana que empieza el 2026-10-12) contiene “semana 8”, “2 exámenes” y “40%”; orden relativo `[OVERDUE, TODAY, START_TODAY, DATE_TBC, HEAVY_WEEK, RISK, …, GREETING]` en un contexto que los active todos; **ningún texto de ningún contexto de los tests casa con `(?i)\b(mazo|cartas?|patas?)\b`**.

`DeckScreen` construye el contexto con `id`, `dateEstimated`, `createdOn` (`Instant.ofEpochMilli(createdAt)` en la zona del sistema), los pasos de `ui.subtaskProgress` y el ciclo.

---

## 8. Datos v3 de la base (H2)

### 8.1 Enums `[puro]` (`centi/data/`)
```kotlin
enum class DateRule { AUTO, SECOND, FRIDAY }        // AUTO = 1.ª clase si hay horario; si no, viernes
enum class AttachmentKind { FILE, SYLLABUS }
```

### 8.2 Entidades
```kotlin
// Event: se añade al final (después de syllabusNumber)
@ColumnInfo(defaultValue = "'AUTO'") val dateRule: DateRule = DateRule.AUTO,

// Course: se añade al final (después de createdAt). Alias del horario (“TEC. DE MATERIALES”) para emparejar al reimportar.
@ColumnInfo(defaultValue = "''") val scheduleName: String = "",

@Entity(tableName = "class_sessions", indices = [Index("courseId")])
data class ClassSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val dayOfWeek: Int,        // 1 = lunes … 7 = domingo
    val startMinute: Int,      // minutos desde las 0:00
    val endMinute: Int,        // ≤ 1439
    val room: String,          // "O2-504", "Virtual 59" o ""
)

@Entity(tableName = "subtasks", indices = [Index("eventId")])
data class Subtask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val title: String,
    val done: Boolean,
    val position: Int,
    val points: Double?,       // "Póster 8 p." → 8.0; no cuenta para la nota
    val createdAt: Long,
)

@Entity(tableName = "attachments", indices = [Index("eventId"), Index("courseId")])
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long?,        // exactamente uno de eventId/courseId no es null
    val courseId: Long?,
    val kind: AttachmentKind,
    val displayName: String,
    val mimeType: String,
    val fileName: String,      // nombre interno en filesDir/attachments/ ("<uuid>.pdf")
    val sizeBytes: Long,
    val createdAt: Long,
)
data class SubtaskCount(val eventId: Long, val total: Int, val done: Int)   // resultado de consulta, no entidad
```
`@Database(entities = [Event::class, Course::class, Cycle::class, ClassSession::class, Subtask::class, Attachment::class], version = 3, exportSchema = true)` + `classSessionDao()`, `subtaskDao()`, `attachmentDao()`.

Los `Course(…)` posicionales de las previews siguen compilando (el campo nuevo tiene valor por defecto y va al final).

### 8.3 DAO
- `ClassSessionDao`: `observeAll(): Flow<List<ClassSession>>` (`ORDER BY dayOfWeek, startMinute`), `observeByCourse(courseId)`, `getByCourse(courseId): List<ClassSession>` (mismo orden), `@Insert insert(s): Long`, `@Insert insertAll(list)`, `@Update update(s)`, `@Delete delete(s)`, `@Query("DELETE FROM class_sessions WHERE courseId = :courseId") deleteByCourse(courseId)`.
- `SubtaskDao`: `observeByEvent(eventId)` (`ORDER BY position, id`), `getByEvent(eventId)`, `@Query("SELECT eventId, COUNT(*) AS total, SUM(done) AS done FROM subtasks GROUP BY eventId") observeCounts(): Flow<List<SubtaskCount>>`, `insert`, `update`, `@Delete delete(list)`, `@Query("UPDATE subtasks SET done = :done WHERE id = :id") setDone(id, done)`, `@Query("DELETE FROM subtasks WHERE eventId = :eventId") deleteByEvent(eventId)`.
- `AttachmentDao`: `observeByEvent(eventId)`, `observeByCourse(courseId)` (`ORDER BY createdAt`), `getByEvent`, `getByCourse`, `@Query("SELECT fileName FROM attachments") getAllFileNames(): List<String>`, `insert`, `delete`, `deleteByEvent(eventId)`, `deleteByCourse(courseId)`.
- `EventDao` (añadir): `@Query("SELECT * FROM events WHERE courseId = :courseId AND status = 'PENDING' AND dateEstimated = 1 AND week IS NOT NULL") getEstimatedPending(courseId): List<Event>`.

### 8.4 Migración 2→3 (SQL exacto)

`centi/data/Migration2To3.kt` `[puro]` (reutiliza `MigrationDb` de `Migration1To2.kt`):
```kotlin
object Migration2To3 {
    val SQL: List<String>     // en este orden
    fun run(db: MigrationDb) = SQL.forEach { db.execSQL(it) }
}
```
```sql
CREATE TABLE IF NOT EXISTS `class_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `courseId` INTEGER NOT NULL, `dayOfWeek` INTEGER NOT NULL, `startMinute` INTEGER NOT NULL, `endMinute` INTEGER NOT NULL, `room` TEXT NOT NULL)
CREATE INDEX IF NOT EXISTS `index_class_sessions_courseId` ON `class_sessions` (`courseId`)
CREATE TABLE IF NOT EXISTS `subtasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eventId` INTEGER NOT NULL, `title` TEXT NOT NULL, `done` INTEGER NOT NULL, `position` INTEGER NOT NULL, `points` REAL, `createdAt` INTEGER NOT NULL)
CREATE INDEX IF NOT EXISTS `index_subtasks_eventId` ON `subtasks` (`eventId`)
CREATE TABLE IF NOT EXISTS `attachments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eventId` INTEGER, `courseId` INTEGER, `kind` TEXT NOT NULL, `displayName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `fileName` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)
CREATE INDEX IF NOT EXISTS `index_attachments_eventId` ON `attachments` (`eventId`)
CREATE INDEX IF NOT EXISTS `index_attachments_courseId` ON `attachments` (`courseId`)
ALTER TABLE `events` ADD COLUMN `dateRule` TEXT NOT NULL DEFAULT 'AUTO'
ALTER TABLE `courses` ADD COLUMN `scheduleName` TEXT NOT NULL DEFAULT ''
```
(Comprobado en local con sqlite3: se aplica sobre una base v1→2 y deja los `PRAGMA table_info` esperados.) Las columnas sin `defaultValue` en la entidad no llevan `DEFAULT` en el SQL; las dos `NOT NULL` añadidas llevan el **mismo literal** en `@ColumnInfo` y en el `ALTER`.

`DbMigrations.kt`: `val MIGRATION_2_3 = object : Migration(2, 3) { override fun migrate(db: SupportSQLiteDatabase) = Migration2To3.run(SupportDb(db)) }`. `AppContainer`: `.addMigrations(MIGRATION_1_2, MIGRATION_2_3)`. `SeedCallback` sin cambios.

**`Migration2To3Test`** (JVM, sqlite-jdbc; mover `JdbcDb` a `app/src/test/java/io/github/andru1001/centi/data/JdbcDb.kt` para compartirlo con `Migration1To2Test`):
- `setUp`: esquema v1 + las 6 filas de `Migration1To2Test` → `Migration1To2.run(db, 1_000L)` → `UPDATE events SET status='DONE', completedAt=5, grade=14.5, dateEstimated=1, week=3 WHERE id=1` → `Migration2To3.run(db)`.
- `dataPreserved`: 6 eventos con los mismos ids, títulos, `status`, `grade`, `week`, `courseId`; 2 cursos con nombre y color.
- `defaults`: todos los eventos con `dateRule = 'AUTO'`; todos los cursos con `scheduleName = ''`.
- `newTablesUsable`: insertar una fila en cada tabla nueva (con `eventId` NULL y `courseId` 1 en `attachments`; `points` NULL en `subtasks`) y leerla.
- `indexesExist`: existen los índices `index_*` esperados de las 6 tablas.
- `schemaMatchesExported3Json`: como el de v3 pero con `3.json` y las tablas `events, courses, cycles, class_sessions, subtasks, attachments` (sin `room.schemaDir` → `Assume`; con él, el archivo debe existir).

### 8.5 Repositorios
- `files/AttachmentStore.kt` (Android, §10).
- `EventRepository(db, dao, subtaskDao, attachmentDao, store, scheduler)` (constructor nuevo; `AppContainer` lo crea):
  - `delete(event)`: `scheduler.cancel(id)`; `val names = db.withTransaction { val n = attachmentDao.getByEvent(id).map { it.fileName }; subtaskDao.deleteByEvent(id); attachmentDao.deleteByEvent(id); dao.delete(event); n }`; después `store.delete(names)`.
  - `saveWithExtras(event, subtasks: List<SubtaskDraft>, attachments: AttachmentChanges): Long` (§9, §10) en una transacción; tras ella `scheduler.schedule(...)` y `store.delete(nombres quitados)`.
  - `setSubtaskDone(id, done)`; `observeSubtaskCounts()`; `observeSubtasks(eventId)`; `observeAttachments(eventId)`.
- `CourseRepository(db, courseDao, cycleDao, eventDao, sessionDao, attachmentDao, store)`:
  - `deleteCourse(c)`: transacción `{ eventDao.detachCourse; sessionDao.deleteByCourse; nombres = attachmentDao.getByCourse(id); attachmentDao.deleteByCourse; courseDao.delete }` y después `store.delete(nombres)`.
  - `observeSessions(courseId)`, `getSessions(courseId)`, `observeAllSessions()`, `saveSession(s)`, `deleteSession(s)`, `replaceSessions(courseId, list)` (transacción: borrar + insertar).
  - `observeCourseAttachments(courseId)`, `setSyllabus(courseId, stored: StoredFile)` (borra el SYLLABUS anterior y su archivo).
- `CentiApp.onCreate`: además de `rescheduleAll`, `applicationScope.launch(Dispatchers.IO) { store.sweep(attachmentDao.getAllFileNames().toSet()) }`.

---

## 9. Subtareas (H2)

- **Edición** (`EditEventViewModel`): `EditUiState.steps: List<SubtaskDraft>` con `data class SubtaskDraft(val key: Long /* id real o negativo local */, val id: Long?, val title: String, val done: Boolean, val points: Double?)`. Se cargan con el evento. Funciones: `addStep(title, points = null)`, `toggleStep(key)`, `renameStep(key, title)`, `moveStep(key, delta: Int)`, `removeStep(key)`, `addSuggestedSteps(list)`. Al guardar: `repository.saveWithExtras(...)` → en la transacción: insertar el evento si es nuevo (para tener el id), borrar las subtareas cuyo id ya no está, actualizar las existentes e insertar las nuevas con `position` = índice en la lista.
- **UI** (`ui/edit/StepsSection.kt`, debajo de Notas): título “Pasos” + progreso “2/3”; filas: `Checkbox` · título (`weight 1`, toque → diálogo para renombrar) · “8 p.” si tiene puntos · `IconButton(Icons.Default.MoreVert)` con menú Subir / Bajar / Borrar (`KeyboardArrowUp/Down`, `Delete` del set core). Al final, `OutlinedTextField` “Añadir paso” con `ImeAction.Done` y botón “+”. Las subtareas no cuentan para la nota (texto de ayuda pequeño: “Los pasos no cuentan para la nota”).
- Al marcar el último paso (todas hechas, la tarea pendiente): tarjeta con `AnimatedCenti(48.dp)` + “¡Todos los pasos listos! ¿La marcamos como hecha?” + botón “Guardar y marcar como hecha” → `save { saved -> completeTask(saved) }` (`save` pasa a `save(onDone: (Event) -> Unit)`).
- **Hoja de acciones** (`TaskActionsSheet`): lista de pasos con `Checkbox` que llama a `setSubtaskDone` al instante (recibe `steps: List<Subtask>` y `onToggleStep`). Si quedan todos hechos, encima del botón principal: “¡Todos los pasos listos! ¿La marcamos como hecha?”.
- **Progreso**: `TasksViewModel` combina `observeSubtaskCounts()` → `TasksUi.subtaskProgress: Map<Long, SubtaskCount>`. Tarjeta frontal: chip “✓ 2/3 pasos”. `TaskTile(…, steps: SubtaskCount? = null)`: añade “· 2/3” a la línea de curso y tipo (Todas lo pasa; Calendario no hace falta).
- **Sugerencias desde la rúbrica** (`SuggestionParser`, `[puro]`): `data class SubtaskSuggestion(val title: String, val points: Double?, val parent: String?)`; `Suggestions.subtasks: List<SubtaskSuggestion> = emptyList()` (entra en `isEmpty` y `count`). Algoritmo `findSubtasks(lines, norms)`:
  1. Recorrer las líneas; `body` = línea sin viñeta (`BULLET`). Es **línea de puntos** si `VALUE_POINTS` casa y tras el match solo quedan `[)\s.,;]*`; título = `stripMatches(body, normalize(body), listOf(VALUE_POINTS))`, con ≥ 3 letras, ≤ 40 caracteres y sin empezar por `total|nota|puntaje|puntos` (normalizado).
  2. Una línea que no es de puntos cierra la racha actual y, si es un entregable (viñeta + semana/porcentaje/fecha, la misma marca que usa `findTitles`) o un título aceptable, pasa a ser `parent` (título ya limpio).
  3. Una racha se acepta si tiene `parent` o ≥ 2 líneas. Máximo 8 sugerencias.
  - **Tests** nuevos en `SuggestionParserTest`: la rúbrica de v3 → `subtasks == [("Póster", 8.0, "Entrega final"), ("Exposición", 12.0, "Entrega final")]`; la misma sin “o ” al principio → igual; con “Total 20 p.” al final → no se incluye; “Informe 2,5 puntos” y “Video 3 p.” sin padre → 2 sugerencias con `parent = null`; una sola “Póster 8 p.” sin padre → ninguna. Los tests de v3 siguen pasando.
  - UI: en “Pasos”, chips “+ Póster · 8 p.” por sugerencia (que no esté ya, por `CourseNames.key(title)`) y “Añadir todos (2)”.

---

## 10. Adjuntos (H2)

- `files/AttachmentStore.kt` (Android):
  ```kotlin
  data class StoredFile(val fileName: String, val displayName: String, val mimeType: String, val sizeBytes: Long)
  class AttachmentStore(private val context: Context) {
      val dir: File                                   // filesDir/attachments (mkdirs)
      suspend fun copy(uri: Uri): Result<StoredFile>  // IO; DISPLAY_NAME y SIZE de OpenableColumns; mime de contentResolver.getType
      fun file(fileName: String): File
      fun delete(names: Collection<String>)
      fun sweep(keep: Set<String>, olderThanMs: Long = 24 * 3600_000L)   // borra huérfanos con lastModified antiguo
      fun openIntent(a: Attachment): Intent           // ACTION_VIEW + FileProvider + FLAG_GRANT_READ_URI_PERMISSION
      companion object { const val MAX_BYTES = 25L * 1024 * 1024 }
  }
  ```
  - Solo `application/pdf` y `image/*` (si no → `Result.failure` con “Solo PDF o imágenes”). Nombre interno `UUID.randomUUID() + ".pdf" | ".jpg" | ".png" | ".webp"` según el mime. Si supera `MAX_BYTES` (por SIZE o al copiar) → se corta, se borra el parcial y falla con “El archivo pesa más de 25 MB”.
  - Abrir: `context.startActivity(intent)` dentro de `try/catch (ActivityNotFoundException)` → Snackbar “No hay una app para abrir este archivo”. No hace falta `<queries>` (no se consulta el gestor de paquetes).
- `res/xml/file_paths.xml`: añadir `<files-path name="attachments" path="attachments/" />` (se mantiene `photos` de caché). El `provider` del manifest ya existe.
- **Edición** (`EditEventViewModel`): `EditUiState.files: List<AttachmentDraft>` (`AttachmentDraft(key, id: Long?, stored: StoredFile, isNew: Boolean)`) + `removedFileIds`. Elegir con `ActivityResultContracts.OpenDocument()` y `arrayOf("application/pdf", "image/*")` → `store.copy(uri)` al momento (el permiso del URI solo dura mientras vive la Activity) → borrador nuevo. Guardar → en la misma transacción de `saveWithExtras`: insertar filas de los nuevos (con `eventId`) y borrar las de los quitados; tras ella, borrar los archivos quitados. `onCleared()` sin haber guardado → borrar los archivos de los borradores nuevos.
- **UI** (`ui/components/AttachmentList.kt`, sección “Archivos” en Editar): fila = miniatura 40 dp (imágenes: decodificada en `LaunchedEffect` con `inSampleSize` hasta ~128 px; PDF: `ic_syllabus`) · nombre (1 línea) · tamaño (“1,2 MB”) · `IconButton(Close)` “Quitar”; toque → abrir. Botón “Adjuntar PDF o imagen” (`ic_attach_file.xml`, ver §13).
- **Sílabo del curso**: `ImportSyllabusViewModel.create()` → antes de la transacción, `store.copy(uri)`; si funciona, `courseRepository.setSyllabus(courseId, stored)` con `displayName` = nombre del PDF. Si falla, se importan las tareas igual y el Snackbar dice “N tareas creadas · no pude guardar el PDF”. `CourseDetailScreen`: sección “Sílabo” con la fila del PDF (abrir y quitar) y, si no hay, `TextButton` “Adjuntar el PDF del sílabo”.
- Borrar una tarea o un curso borra sus archivos (§8.5). El barrido al arrancar limpia restos de cierres inesperados.

---

## 11. Horario (H3)

### 11.1 Edición en el detalle del curso
- `CourseDetailViewModel`: `ui.sessions: List<ClassSession>`, `ui.recompute: List<DateChange>` (§11.6) y funciones `saveSession`, `deleteSession`, `applyRecompute()`.
- `CourseDetailScreen`, sección “Horario” (entre el resumen y las evaluaciones): filas “Mar 7:00–10:00 · O2-504” (`ScheduleFormats.session`) con editar y borrar; `TextButton` “Añadir clase”; `TextButton` “Importar desde captura” (→ ruta de importar horario). Si `recompute` no está vacío: tarjeta “Con este horario cambiarían {n} fechas estimadas.” + `Button` “Recalcular”. Esto cubre el “ofrecer recalcular” del REQ también para la edición a mano.
- `SessionDialog`: `FilterChip` L M X J V S D (`dayOfWeek` 1..7) · botones “Inicio 7:00” y “Fin 9:00” que abren `TimePicker` (24 h) · `OutlinedTextField` “Aula (opcional)”. Válido si `end > start`. No se notifica ni se muestra en Inicio.

### 11.2 Horas `[puro]` (`schedule/ScheduleTime.kt`)
```kotlin
data class TimeRange(val start: Int, val end: Int)            // minutos del día; end ≤ 1439
data class TimeMatch(val range: TimeRange, val matched: IntRange)  // posición en normalize(text)
object ScheduleTime {
    fun normalize(s: String): String   // NFD sin marcas, MAYÚSCULAS, guiones [‐-―−~] → "-", "A. M."/"a.m."/"am" → "AM" (Regex("([AP])\\s*\\.?\\s*M\\b\\.?") → "$1M")
    fun find(text: String): TimeMatch?
}
```
- Regex sobre `normalize(text)`: `(?<![A-Z0-9])(\d{1,2})(?:[:.](\d{2}))?\s*(AM|PM)?\s*-\s*(\d{1,2})(?:[:.](\d{2}))?(?!\d)\s*(AM|PM)?`. Se prueba cada match en orden y se devuelve el primero válido.
- Se exige al menos un AM/PM **o** minutos con dos puntos (si no, “1-2” o “2026-2” no son horas). Minutos ≤ 59.
- Con AM/PM: horas 1..12. Si falta en un extremo, se copia del otro, salvo que el inicio sea mayor que el fin en reloj de 12 h (12 cuenta como 0), y entonces el que falta es el contrario: “11–1 PM” → 11:00–13:00; “10–12 PM” → 10:00–12:00; “12–2 PM” → 12:00–14:00; “8–10 PM” → 20:00–22:00.
- Sin AM/PM (con dos puntos): 24 h, horas 0..23 (“07:00 - 09:00”).
- Fin 0:00 con inicio > 0 → 1439 (“10 PM – 12 AM”). Duración válida 30..360 min; si no, se sigue buscando.
- **`ScheduleTimeTest`** (los formatos del REQ y los vistos en el OCR): “7–9 AM · O2-504” → 7:00–9:00; “11 AM–1 PM · I2-104” → 11:00–13:00; “8–10 PM · VIRTUAL 61” → 20:00–22:00; “9–11 AM · O2-203” → 9:00–11:00; “7:00 – 10:00 AM” → 7:00–10:00; “11:00 AM – 2:00 PM” → 11:00–14:00; “12–2 PM”, “10–12 PM”, “11–1 PM” como arriba; “07:00 - 09:00” → 7:00–9:00; “7:00 a. m. - 9:00 a. m.” → 7:00–9:00; “10 PM - 12 AM” → 22:00–23:59; variantes OCR “7-9AM·02-504”, “9-11 AM.VIRTUAL 59”, “2-4 PM:VIRTUAL 54” → bien; **null** para “2026-2”, “O2-504”, “02-504”, “12-104”, “1-2”, “VIRTUAL 59”, “7 AM”. Y `matched` permite recortar la hora: en “7–9 AM · O2-504” lo que queda es “ · O2-504”.

### 11.3 Parser por posiciones `[puro]` (`schedule/ScheduleParser.kt`)
```kotlin
data class ParsedBlock(val dayOfWeek: Int, val rawName: String, val start: Int, val end: Int, val room: String, val timeEstimated: Boolean)
sealed interface ScheduleParseResult {
    data class Ok(val blocks: List<ParsedBlock>) : ScheduleParseResult
    data object NoHeader : ScheduleParseResult
    data object NoBlocks : ScheduleParseResult
}
object ScheduleParser { fun parse(tokens: List<PdfToken>): ScheduleParseResult }
```
Entrada: `PdfToken` (y = línea base aprox., h = alto de la caja) de ML Kit, todos en `page = 1`. `normU(s)` = NFD sin marcas y en mayúsculas. `u` = mediana de `h`. `lines(toks, tol)` = ordenar por (y, x) y agrupar mientras `|y − y_del_primero| ≤ tol`; cada línea: `text` = tokens por x unidos con " ", `top = min(y − 0.8h)`, `bottom = max(y + 0.2h)`.

1. **Cabecera de días**: candidatos = tokens con `normU(text).trimEnd('.', ',')` en {LUNES/LUN 1, MARTES/MAR 2, MIERCOLES/MIE/MIER 3, JUEVES/JUE 4, VIERNES/VIE 5, SABADO/SAB 6, DOMINGO/DOM 7}. Para cada candidato, fila = candidatos con `|Δy| ≤ 0.6u`, distintos por día. Gana la fila con más días; empate → la de menor y. Menos de 2 días → `NoHeader`.
2. **Rejilla**: ajuste por mínimos cuadrados `cx = a + b·día` con los tokens de la fila (`b > 0`, si no `NoHeader`). Columna del día d = `[a + b(d − 0.5), a + b(d + 0.5))`. Días a considerar: `minD..maxD` de la fila; si la fila tiene ≥ 3 días, uno más a cada lado dentro de 1..7 (así sale el sábado aunque el OCR no lea “Sábado”). `left = a + b(minD − 0.5)`.
3. **Cuerpo** = tokens que no son de la cabecera con `y > yCabecera + 0.5u`. **Eje** = tokens del cuerpo con `cx < left`; sus líneas que casan con `^(\d{1,2})\s*([AP])\s*\.?\s*M\.?$` dan puntos (centro y de la línea → hora 0..24; “12 AM” abajo = 24). **Corte inferior**: si hay ≥ 2 puntos, `bottomCut = yÚltimo + (yÚltimo − yPrimero)/(n − 1)`; se descartan los tokens con `y ≥ bottomCut` (quita el pie con el código, el nombre y el ciclo).
4. Para cada día: tokens del cuerpo con `cx` en su columna, `cx ≥ left` e `y < bottomCut` → `lines(…, 0.5u)`.
5. **Clasificar líneas**: `isName(text)` = `ScheduleTime.find(text) == null`, no casa con `ROOM = ^(VIRTUAL\s*\d{1,3}|[A-Z0-9]{1,4}\s*-\s*\d{2,4}[A-Z]?)$` (sobre `normalize`) y tiene ≥ 3 letras. El resto son líneas de detalle (hora y/o aula).
6. **Bloques**: recorrer las líneas en orden; empieza un bloque nuevo si el hueco con la anterior (`top − bottom_anterior`) es > 1.2u, o si la línea es de nombre y el bloque actual ya tiene detalle. Un bloque = líneas de nombre (concatenadas: nombres en dos líneas) + líneas de detalle.
7. **Bloque → `ParsedBlock`**: `name` = líneas de nombre unidas; `detail` = líneas de detalle unidas con " ". Hora = `ScheduleTime.find(detail)`. Aula = `normalize(detail)` sin el tramo `matched`, espacios colapsados y sin separadores al principio/fin (`^[\s·•.:,;|\-]+|[\s·•.:,;|\-]+$`). Si no hay hora pero hay ≥ 2 puntos del eje, **nombre y al menos una línea de detalle**: inicio = hora del eje en `top_del_bloque − 0.3u` (ajuste lineal), redondeada a 30 min; fin = inicio + 120; `timeEstimated = true`; solo si inicio ≤ 22:00. Sin hora (ni estimada) → se descarta. También se descarta si `name` y aula están vacíos.
8. Resultado ordenado por (día, inicio). Lista vacía → `NoBlocks`.

`schedule/ScheduleGroups.kt` `[puro]`: `data class ScheduleGroup(val key: String, val rawName: String, val blocks: List<ParsedBlock>)`; `fun group(blocks): List<ScheduleGroup>` por `CourseMatcher.key(rawName)` (solo letras y dígitos sin tildes, en mayúsculas: “MEC.DE SUELOS II” y “MEC.DESUELOSII” → `MECDESUELOSII`); `rawName` = la variante con más espacios; orden por primera aparición. Bloques sin nombre → grupo `key = ""` (“Sin nombre”).

`schedule/ScheduleFormats.kt` `[puro]`: `dayShort(d)` = Lun/Mar/Mié/Jue/Vie/Sáb/Dom; `range(s, e)` = “7:00–10:00”; `session(day, s, e, room)` = “Mar 7:00–10:00 · O2-504” (sin “ · ” si no hay aula); `prettyRoom(raw)`: `^VIRTUAL\s*(\d+)$` → “Virtual 59”; el resto tal cual en mayúsculas (no se corrige O/0).

**`ScheduleParserTest`** con los fixtures del Apéndice B: S1 → 12 bloques exactos (día, nombre, inicio, fin, aula); S2 (variante OCR) → mismos días, horas y aulas OCR (“02-504”, “12-104”, “VIRTUAL 59”), y nombres con la misma `key`; S3 (sin “Miércoles” ni “Sábado” en la cabecera) → los 12; S4 (con pie sintético) → 12, ninguno con “APELLIDO”; S5 (sin la línea de hora del bloque del sábado) → ese bloque con `timeEstimated`, 11:00–13:00 y aula “O2-701”; S6 (escala ×0,5 y ruido ±10 % de h en x e y, `java.util.Random(seed)` con seeds 1..20) → igual que S1; S7 (sin cabecera) → `NoHeader`; S8 (formato vertical: nombre en dos líneas “COS. Y” / “PRESUPUESTOS” y detalle “8–10 PM ·” / “O2-504”) → nombre “COS. Y PRESUPUESTOS”, 20:00–22:00, “O2-504”. `group(S1)` → 6 grupos de 2 clases.

### 11.4 Emparejamiento `[puro]` (`schedule/CourseMatcher.kt`)
```kotlin
object CourseMatcher {
    fun key(raw: String): String
    fun score(abbr: String, courseName: String): Double?     // 0..1 o null si no casa
    fun best(abbr: String, courses: List<Pair<Long, String>>): Long?
}
```
- `words(s)` = minúsculas, NFD sin marcas, partido por `[^a-z0-9]+`. `A` = `words(abbr)` **concatenadas** (se ignoran espacios y puntos, que el OCR pierde); `C` = `words(courseName)`.
- `f(i, j)` = penalización mínima para cubrir `A[i:]` con `C[j:]` (memo): si `i == |A|` → suma de `pen(C[k])` para k ≥ j; si `j == |C|` → sin solución. Opciones: saltar `C[j]` (+`pen(C[j])`), o tomar un prefijo de longitud L ≥ 1 de `C[j]` igual a `A[i:i+L]` → `f(i+L, j+1)`; si `C[j]` es romano (`^[ivx]+$`) solo vale L = |C[j]|; un prefijo de 1 letra de una palabra significativa de más de 1 letra suma +0,5.
- `pen(w)`: 0 si `w` ∈ STOP (de, del, la, las, los, el, y, e, en, a, al, para, por, con); 2 si es romano; 1 en otro caso.
- `score = max(0, 1 − 0.15·f(0, 0))`. `best`: candidatos con `score ≥ 0.6`; el mejor si no empata (±0,01) con el segundo; si no, null.
- Primero se mira el alias: curso del ciclo con `key(scheduleName) == key(abbr)` → ese.
- **`CourseMatcherTest`** (lista: “Tecnología de los materiales”, “Fundamentos del Planeamiento Urbano y Regional”, “Mecánica de suelos II”, “Métodos numéricos”, “Costos y presupuestos”, “Dinámica”, “Tecnología del concreto”, “Mecánica de suelos I”, “Resistencia de materiales”, “Dibujo de ingeniería”): “TEC. DE MATERIALES” y “TEC.DEMATERIALES” → Tecnología de los materiales (score 1,0); “FUND. PLAN. URBANO” y “FUND.PLAN.URBANO” → Fundamentos… (0,85); “MEC.DE SUELOS II” y “MEC.DESUELOSII” → Mecánica de suelos II; “MEC.DE SUELOS I” → Mecánica de suelos I; “MÉTOD.NUMÉRICOS”/“METOD.NUMERICOS” → Métodos numéricos; “COS. Y PRESUPUESTOS”/“COS.YPRESUPUESTOS” → Costos y presupuestos; “DINÁMICA” → Dinámica; “QUÍMICA GENERAL” → null; “MEC. DE SUELOS” con I y II en la lista → null (empate 0,7) y solo con II → II; “DINAMICA” frente a solo “Dinámica estructural” → match (0,85).

### 11.5 Pantalla de importación
- Ruta `horario/importar` (`Routes.IMPORT_SCHEDULE`), desde el menú del FAB (“Importar horario (captura)”, icono `ic_schedule.xml`) y desde la sección Horario del curso.
- `ImportScheduleViewModel` (`AndroidViewModel` como el de sílabos): estados `PICKING, READING, REVIEW, NO_HEADER, NO_BLOCKS, ERROR`. Selector `OpenDocument(arrayOf("image/*", "application/pdf"))` una sola vez (como `shouldLaunchPicker`). Lectura: PDF → `PdfLoader.forEachPage(maxPages = 1, maxSide = 2400)`; imagen → `ImageLoader.decode(context, uri, maxSide = 3000)`; después `TextRecognizerHelper().recognizeTokens(bitmap, 1)`, `recycle()` y `close()`. `ScheduleParser.parse` en `Dispatchers.Default`.
- `ScheduleImportUi(status, groups: List<GroupUi>, recomputeCount: Int, recompute: Boolean = true)`; `GroupUi(key, rawName, sessions: List<SessionDraft>, target: Target, newName: String)`; `sealed interface Target { data class Existing(val courseId: Long); data object New; data object Skip }`. Propuesta inicial: alias → `CourseMatcher.best` entre los cursos del ciclo actual → `New` (nombre = `CourseNames.prettify(rawName)`, p. ej. “Tec. de materiales”); grupo “Sin nombre” → `Skip`.
- UI de revisión (`ui/schedule/ImportScheduleScreen.kt`): título “Encontré {n} clases de {g} cursos”; por grupo una tarjeta: nombre leído en `labelLarge` (“TEC. DE MATERIALES”) → `ExposedDropdownMenuBox` con los cursos del ciclo (punto de color), “Crear curso nuevo” y “No importar”; si es nuevo, campo de nombre; chips de sus clases (“Mié 9:00–11:00 · O2-203”; toque → `SessionDialog`), las de `timeEstimated` con la etiqueta “hora aproximada” en `error`; si el curso ya tenía horario: “Sustituye su horario actual ({k} clases)”. Abajo: casilla “Recalcular las fechas estimadas de estos cursos ({m} tareas)” si `m > 0` (marcada) y botón fijo “Guardar horario”.
- Guardar (una transacción): crear los cursos nuevos (`nextColor`, 3 créditos, ciclo actual); para cada curso destino `replaceSessions(courseId, sesiones)` (si varios grupos van al mismo curso, se juntan) y `scheduleName = rawName`; si la casilla está marcada, aplicar `EstimatedDates.recompute` a sus pendientes estimadas (`repository.save` de cada una para reprogramar avisos). Volver y Snackbar “Horario guardado · {m} fechas actualizadas” (o “Horario guardado”).
- Errores: `NO_HEADER` → “No encontré los días de la semana. Prueba con una captura completa del horario, con la fila Lunes… Sábado.”; `NO_BLOCKS` → “No encontré clases en la imagen.”; ambos con “Elegir otra” y “Añadir a mano” (→ cursos en Notas). Sin `Log` del texto reconocido.

### 11.6 Fechas estimadas `[puro]` (`academic/EstimatedDates.kt`)
```kotlin
data class SessionSlot(val dayOfWeek: Int, val startMinute: Int)
data class EstimatedDate(val date: LocalDate, val minuteOfDay: Int)
data class EstimateTarget(val id: Long, val week: Int, val rule: DateRule, val epochDay: Long, val minute: Int)
data class DateChange(val id: Long, val date: LocalDate, val minuteOfDay: Int)
object EstimatedDates {
    const val FRIDAY_MINUTE = 23 * 60 + 59
    fun forWeek(startEpochDay: Long, week: Int, sessions: List<SessionSlot>, rule: DateRule): EstimatedDate
    fun options(startEpochDay: Long, week: Int, sessions: List<SessionSlot>): List<Pair<DateRule, EstimatedDate>>
    fun recompute(startEpochDay: Long, sessions: List<SessionSlot>, targets: List<EstimateTarget>): List<DateChange>
}
```
- Sesiones ordenadas por (día, inicio). Lunes de la semana N = `CycleMath.monday(start) + (N−1)·7`. AUTO: 1.ª sesión (`lunes + (día−1)`, a su hora de inicio); SECOND: 2.ª sesión (si solo hay una, la 1.ª); FRIDAY: `fridayOfWeek` a las 23:59. Sin sesiones: las tres reglas → viernes 23:59.
- `options`: AUTO siempre (si no hay horario, se etiqueta “Viernes”), SECOND solo con ≥ 2 sesiones, FRIDAY solo si hay horario. Etiquetas en la UI: “1.ª clase · mar 8 sep 7:00”, “2.ª clase · mié 9 sep 7:00”, “Viernes · vie 11 sep”.
- `recompute`: devuelve solo las que cambian de día o de hora.
- **`EstimatedDatesTest`** (ciclo 20689 = lun 2026-08-24): sesiones mar 7:00 y mié 7:00, semana 3 → AUTO 2026-09-08 7:00, SECOND 2026-09-09 7:00, FRIDAY 2026-09-11 23:59; entrada desordenada da lo mismo; dos sesiones el mismo día (lun 18:00 y lun 8:00) → AUTO lun 8:00, SECOND lun 18:00; sin sesiones → viernes 23:59 para las tres; una sola sesión → SECOND = AUTO; `options` sin horario tiene 1 elemento y con 2 sesiones tiene 3; `recompute` con un objetivo ya correcto y otro en viernes → solo cambia el segundo; un objetivo con regla FRIDAY no cambia.

**Integración**:
- `ImportSyllabusViewModel.build`: si el curso existente tiene sesiones → `date`/`minute` = `forWeek(…, AUTO)`; si no → viernes 23:59. `ImportRow` gana `minute: Int`; `create` usa `dueMinuteOfDay = row.minute` y `dateRule = AUTO`; `editRow` con semana nueva recalcula igual. Globo final: con horario “Las fechas son la 1.ª clase de cada semana según tu horario. Si el profe confirma el día, lo cambias en la tarea.”; sin horario “Las fechas son el viernes de cada semana. Importa tu horario para afinarlas, o confirma el día en cada tarea.”
- `CourseDetailViewModel.addEvaluation`: `forWeek(…, AUTO)` con las sesiones del curso.
- `EditEventViewModel`: `EditUiState.week: Int?` y `dateRule`; los chips “Sem. N” de la foto guardan `week` y usan `forWeek(AUTO)` con el curso elegido. Si `dateEstimated && week != null`: botón “Confirmar fecha” (abre el `DatePicker`; Aceptar → `dateEstimated = false`) y fila de `FilterChip` con `options(...)` (elegir uno pone fecha, hora y `dateRule`, sigue estimada). Cambiar la fecha a mano → confirmada (como v3). Se borra el `AssistChip` “Fecha estimada (sílabo)”.
- Tarjeta de Inicio: botón “Confirmar fecha” (§5.3).

---

## 12. “Empieza hoy”, semana pesada y notificación (H4)

### 12.1 `academic/StartPlan.kt` `[puro]`
```kotlin
object StartPlan {
    fun leadDays(weightPercent: Double?): Int?     // ≥25 → 14; ≥15 → 7; ≥5 → 3; si no (o null) → null
    fun startDate(due: LocalDate, weightPercent: Double?): LocalDate?
    fun effectiveStart(due: LocalDate, weightPercent: Double?, createdOn: LocalDate?): LocalDate?   // max(startDate, createdOn)
    fun inWindow(due: LocalDate, weightPercent: Double?, today: LocalDate): Boolean   // startDate ≤ today < due
}
```
Solo para académicas pendientes con PERCENT y valor (lo filtra quien llama). El chip no se muestra el día del vencimiento (ese día manda “Hoy”).
**`StartPlanTest`**: 25 → 14; 24,9 → 7; 15 → 7; 14,9 → 3; 5 → 3; 4,9 → null; null → null; `startDate(2026-11-20, 20) == 2026-11-13`; `inWindow` en 11-13 true, 11-19 true, 11-20 false, 11-12 false; `effectiveStart` con `createdOn = 2026-11-16` → 11-16.

### 12.2 `academic/HeavyWeek.kt` `[puro]`
```kotlin
data class LoadTask(val type: EventType, val due: LocalDate, val weightPercent: Double)
data class WeekLoad(val week: Int, val monday: LocalDate, val count: Int, val totalWeight: Double, val description: String)
object HeavyWeek {
    fun weeks(tasks: List<LoadTask>, startEpochDay: Long, weeks: Int): List<WeekLoad>   // solo las pesadas, por semana
    fun upcoming(tasks: List<LoadTask>, startEpochDay: Long, weeks: Int, today: LocalDate): WeekLoad?  // lunes ∈ [today+1, today+7]
}
```
- Semana = `CycleMath.weekOf`; fuera del ciclo no cuenta. **Pesada** si hay ≥ 2 tareas con peso ≥ 20 o la suma ≥ 40.
- `description`: todas del mismo tipo → “{n} {sustantivo}” (EE examen/exámenes, PR práctica/prácticas, LB laboratorio/laboratorios, TI trabajo/trabajos, IF informe/informes, SU sustentación/sustentaciones, EC evaluación continua/evaluaciones continuas, PP participación/participaciones, TA tarea/tareas); dos tipos → “{n1} {s1} y {n2} {s2}” (el de más peso primero); más → “{n} evaluaciones”. `totalWeight` se formatea con `ValueFormats.number`.
- **`HeavyWeekTest`** (ciclo 20689): EE 20 el 2026-11-05 y EE 20 el 11-06 → semana 11, `count 2`, total 40, “2 exámenes”; `upcoming` el 2026-10-27 → esa semana; el 10-25 (8 días) → null; el 11-02 (ya empezó) → null; TI 15 + PR 15 + LB 10 → pesada por suma, “3 evaluaciones”; EE 25 + TI 10 → no; EE 20 + TI 20 → “1 examen y 1 trabajo”; 19,9 + 20 → no.

### 12.3 UI
- Tarjeta frontal: chip “Empieza hoy” si `StartPlan.inWindow(...)` (académica, pendiente, PERCENT). En `TasksUi` no hace falta nada nuevo: se calcula al pintar.
- Centi: START_TODAY, DATE_TBC y HEAVY_WEEK (§7). `DeckScreen` pasa `LoadTask` de las pendientes académicas PERCENT a través del ciclo (o `CentiSpeech` lo deriva de `pending` + `cycleStartEpochDay/cycleWeeks`; preferible lo segundo para que el test lo cubra).

### 12.4 Notificación opcional
- `AppSettings.startNudges: StateFlow<Boolean>` (clave `startNudges`, por defecto `true`); `AppContainer.setStartNudges(v)` = guardar + `rescheduleAll()`. Ajustes, tarjeta Recordatorios: segundo interruptor “Aviso para empezar” con `start_nudges_help`.
- `ReminderScheduler(context, helper, weighted: () -> Boolean, startNudges: () -> Boolean)`:
  - `const val START_CODE = 5`; `requestCode(id, 5)`; acción nueva `ReminderReceiver.ACTION_START = "io.github.andru1001.centi.action.START"` (intent propio `startIntent()`).
  - `schedule(e)`: tras los avisos, si `startNudges()`, `e` académica pendiente con PERCENT, `lead = leadDays(value)` no nulo, **`lead ∉ offsets`** (con 10–14,9 % los avisos ya son a 3 y 1 días: no se duplica la notificación de las 9:00) y `startDate` a las 9:00 locales está en el futuro → alarma exacta como las demás.
  - `cancelAlarms(id)` y `cancel(id)` también cancelan la de `START_CODE` (con `startIntent()`, que debe coincidir en acción) y su notificación.
- `ReminderReceiver`: `ACTION_START` → si las notificaciones están permitidas, cargar evento y curso; si sigue pendiente → `notificationHelper.showStart(event, course)`.
- `NotificationHelper`: `createChannels()` (sustituye a `createChannel()`): canal `recordatorios` como v3 + canal `empezar` (`channel_start_name`, `IMPORTANCE_DEFAULT`, descripción “Sugerencia para empezar los trabajos con tiempo”). `showStart`: título “Hoy es buen día para empezar”; texto `"${event.title} de ${course?.name ?: "tu curso"} (${number(value)}%)"`; abre la tarea (`EXTRA_EVENT_ID`); id de notificación = `requestCode(id, 5)`; sin acción “Hecha”.
- Es un aviso de trabajos, no de clases. No se notifican clases.

---

## 13. Archivos

**Nuevos** (`centi/`):
- `centi/CentiRig.kt` `[puro, generado]`, `centi/CentiSprites.kt` (generado), `centi/CentiSpriteCache.kt`, `centi/CentiMotion.kt` `[puro]`, `centi/AnimatedCenti.kt`, `centi/CentiTaps.kt` `[puro]`
- `data/DateRule.kt`, `data/AttachmentKind.kt` (`[puro]`), `data/ClassSession.kt`, `data/ClassSessionDao.kt`, `data/Subtask.kt` (+ `SubtaskCount`), `data/SubtaskDao.kt`, `data/Attachment.kt`, `data/AttachmentDao.kt`, `data/Migration2To3.kt` `[puro]`
- `files/AttachmentStore.kt`
- `academic/GradesHeadline.kt`, `academic/GradeSimulation.kt`, `academic/EstimatedDates.kt`, `academic/StartPlan.kt`, `academic/HeavyWeek.kt` (todos `[puro]`)
- `schedule/ScheduleTime.kt`, `schedule/ScheduleParser.kt`, `schedule/CourseMatcher.kt`, `schedule/ScheduleGroups.kt`, `schedule/ScheduleFormats.kt` (todos `[puro]`)
- `ui/schedule/ImportScheduleScreen.kt`, `ui/schedule/ImportScheduleViewModel.kt`, `ui/schedule/SessionDialog.kt`
- `ui/edit/StepsSection.kt`, `ui/components/AttachmentList.kt`, `ui/components/StatusChip.kt`
- `res/drawable-nodpi/centi_*.png` (29), `res/drawable/ic_schedule.xml` (Material “schedule”: `M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z`), `res/drawable/ic_attach_file.xml` (Material “attach_file”: `M16.5,6v11.5c0,2.21 -1.79,4 -4,4s-4,-1.79 -4,-4V5c0,-1.38 1.12,-2.5 2.5,-2.5s2.5,1.12 2.5,2.5v10.5c0,0.55 -0.45,1 -1,1s-1,-0.45 -1,-1V6H10v9.5c0,1.38 1.12,2.5 2.5,2.5s2.5,-1.12 2.5,-2.5V5c0,-2.21 -1.79,-4 -4,-4S7,2.79 7,5v12.5c0,3.04 2.46,5.5 5.5,5.5s5.5,-2.46 5.5,-5.5V6h-1.5z`); ambos 24×24 con `fillColor #FF000000` como `ic_grades.xml`.
- `design/centi-anim/gen_centi_kotlin.py` (Apéndice A).
- Tests: `NoForbiddenWordsTest.kt`, `centi/CentiRigTest.kt`, `centi/CentiMotionTest.kt`, `centi/CentiTapsTest.kt`, `academic/GradesHeadlineTest.kt`, `academic/GradeSimulationTest.kt`, `academic/EstimatedDatesTest.kt`, `academic/StartPlanTest.kt`, `academic/HeavyWeekTest.kt`, `schedule/ScheduleTimeTest.kt`, `schedule/ScheduleParserTest.kt`, `schedule/ScheduleFixtures.kt` (Apéndice B), `schedule/CourseMatcherTest.kt`, `data/Migration2To3Test.kt`, `data/JdbcDb.kt` (sacado de `Migration1To2Test`).

**Modificados**: `app/build.gradle.kts` (versión), `.github/workflows/android.yml` (3.json), `AppContainer.kt`, `CentiApp.kt`, `data/AppDatabase.kt`, `data/Event.kt`, `data/Course.kt`, `data/EventDao.kt`, `data/EventRepository.kt`, `data/CourseRepository.kt`, `data/DbMigrations.kt`, `settings/AppSettings.kt`, `reminders/ReminderScheduler.kt`, `reminders/ReminderReceiver.kt`, `reminders/NotificationHelper.kt`, `academic/CycleMath.kt` (`doneWindow`), `academic/GradeMessages.kt`, `centi/CentiSpeech.kt`, `centi/CentiBubble.kt` (acción del toque), `ocr/SuggestionParser.kt`, `ocr/Suggestions.kt`, `ui/navigation/CentiNavHost.kt`, `ui/tasks/TasksViewModel.kt`, `ui/tasks/CompletionViewModel.kt`, `ui/components/TaskCompletion.kt`, `ui/components/TaskActionsSheet.kt`, `ui/components/TaskTile.kt`, `ui/components/GradeDialog.kt`, `ui/deck/DeckScreen.kt`, `ui/deck/DeckCard.kt`, `ui/deck/DeckHeader.kt`, `ui/deck/DeckState.kt` (constantes), `ui/all/AllTasksScreen.kt`, `ui/edit/EditEventScreen.kt`, `ui/edit/EditEventViewModel.kt`, `ui/grades/GradesScreen.kt`, `ui/grades/GradesViewModel.kt`, `ui/grades/CourseDetailScreen.kt`, `ui/grades/CourseDetailViewModel.kt`, `ui/importer/ImportSyllabusScreen.kt`, `ui/importer/ImportSyllabusViewModel.kt`, `ui/settings/SettingsScreen.kt`, `ui/settings/SettingsViewModel.kt`, `ui/theme/Color.kt`, `ui/theme/CentiColors.kt`, `res/values/strings.xml`, `res/xml/file_paths.xml`; tests `centi/CentiSpeechTest.kt`, `academic/GradeMessagesTest.kt`, `academic/CycleMathTest.kt`, `ocr/SuggestionParserTest.kt`, `data/Migration1To2Test.kt`.

**Borrados**: `centi/CentiLayout.kt`, `centi/CentiView.kt`, `centi/Accessories.kt`, `ui/components/ComingSoon.kt`, `res/drawable/ic_deck.xml`; tests `centi/CentiLayoutTest.kt`, `centi/AccessoriesTest.kt`.

---

## 14. Bloques

### H1 — Centi animado, easter egg, tarjetas, renombrado, acento oscuro, cabecera de Notas
1. Versión 4.0. Generador (Apéndice A) → sprites en `drawable-nodpi`, `CentiRig.kt`, `CentiSprites.kt`. `CentiMotion`, `CentiTaps`, `GradesHeadline` y sus tests + `CentiRigTest`. **En local con kotlinc.**
2. `CentiSpriteCache`, `AnimatedCenti` (+ controlador, reducir animaciones, previews). Sustituir todos los `CentiView` (§3.5) y borrar `CentiLayout`, `CentiView`, `Accessories`, `ComingSoon` y sus tests. Quitar patas: `doneInCycle`, `Celebration(doneAfter)`, `GradeDialog` sin `legs`.
3. `CentiSpeech` sin patas ni MILESTONE (nuevos campos con valores por defecto, `BubbleAction`), `CentiBubble` con acción; tests actualizados. Easter egg en `DeckScreen`.
4. Tarjeta frontal nueva (§5.1) y franjas (§5.2) con `STRIPE = 34.dp`.
5. Renombrado (§5.4) + `NoForbiddenWordsTest`; pestaña Inicio con `Icons.Default.Home`; colores (§5.5); cabecera de Notas (§6.1).
6. Push → CI verde.

Verificación H1:
- Tests: `CentiRigTest`, `CentiMotionTest`, `CentiTapsTest`, `GradesHeadlineTest`, `CentiSpeechTest`, `GradeMessagesTest`, `CycleMathTest`, `NoForbiddenWordsTest`, `DeckOrderTest`, `DeckFilterTest`.
- Teléfono (oscuro y claro): Centi en Inicio es el logo (comparar con el ícono de la app), ondula, mueve antenas y patas y parpadea con rendija cada pocos segundos; al pasar de tarea camina; al completar da dos saltitos con destellos; 10 toques rápidos → se sacude, ceja y símbolo de enojo, globo “¡Cha, qué pasa, chochera!” (y otra variante la siguiente vez); toques 4–9 → “Jaja, cosquillas”/“Oe…”; sin vibración. Con “Quitar animaciones” de One UI: quieto salvo el parpadeo. Tarjeta: sin esquina girada; con una tarea vencida hace 95 días se lee entera “Vencida hace 95 días”; títulos largos se encogen y como mucho 3 líneas. Detrás, con 6 tareas: 4 franjas contables con punto, nombre corto, título y valor, y “+1” en la última; en oscuro el texto se lee. “1 de 6”, pestaña “Inicio”, “Nueva tarea”, Snackbar “… hecha” sin patas. Morado del tema oscuro más intenso. Notas: Centi blanco y la frase con los números reales, sin “N / 100”.

### H2 — Datos v3 (migración), subtareas, adjuntos
1. Enums, entidades, DAO, `Migration2To3` + `MIGRATION_2_3`, `AppDatabase` v3, `JdbcDb` compartido, `Migration2To3Test`, ajuste de `Migration1To2Test` (Assume), CI con `3.json`. En local corren todos salvo los de esquema.
2. `AttachmentStore`, `file_paths.xml`, repositorios con cascada y `saveWithExtras`, barrido al arrancar.
3. Subtareas: `StepsSection`, borradores en `EditEventViewModel`, hoja de acciones, progreso en tarjeta y `TaskTile`, STEPS_DONE en `CentiSpeech` (+ test), sugerencias de `SuggestionParser` (+ tests).
4. Adjuntos: sección Archivos, sílabo adjunto al importar, sección Sílabo del curso.
5. Push → CI verde; revisar en el log el `3.json` (columnas, `defaultValue` `'AUTO'` y `''`, índices) y que `Migration2To3Test.schemaMatchesExported3Json` **se ejecutó** (no saltado). Commitear `3.json`.

Verificación H2:
- Tests: `Migration2To3Test` (5), `Migration1To2Test`, `SuggestionParserTest` (con subtareas), `CentiSpeechTest`.
- Teléfono, **primero debug sobre el debug de v3** (artefacto del último run de `claude/app-v3`) con datos: abre sin cerrarse, tareas, notas, cursos y ciclos intactos. Después el release firmado sobre el release v3. Añadir 3 pasos a una tarea, reordenar, guardar → “2/3” en Inicio y en Todas al marcar dos; marcar el último desde la hoja → aparece la sugerencia de marcar como hecha y Centi la menciona. Foto de la rúbrica (“o Póster 8 p.”…) → chips de pasos. Adjuntar un PDF y una foto, abrirlos (visor del sistema), quitar uno y Volver sin guardar → no se quita. Borrar la tarea → los archivos desaparecen (Ajustes › Aplicaciones › Centi › Almacenamiento baja). Importar un sílabo → sección “Sílabo” en el curso y se abre.

### H3 — Horario, fechas estimadas, confirmar fecha
1. `ScheduleTime`, `ScheduleParser`, `ScheduleGroups`, `ScheduleFormats`, `CourseMatcher`, `EstimatedDates`, fixtures (Apéndice B) y tests. **En local con kotlinc.**
2. Repositorio de sesiones; sección Horario del curso con `SessionDialog` y “Recalcular”.
3. `ImportScheduleViewModel` + `ImportScheduleScreen`, ruta y entrada en el FAB y en el curso.
4. Integración con el importador de sílabos, “Añadir evaluación” y Editar (chips de regla, Confirmar fecha, `week`).
5. Botón “Confirmar fecha” en la tarjeta con hit-test (§5.3).
6. Push → CI verde.

Verificación H3:
- Tests: `ScheduleTimeTest`, `ScheduleParserTest` (S1–S8), `CourseMatcherTest`, `EstimatedDatesTest`.
- Teléfono (release): importar la captura real del horario → “Encontré 12 clases de 6 cursos”, cada grupo emparejado con su curso (los que no existan, “Crear curso nuevo” con nombre editable), días, horas y aulas correctos; guardar con “Recalcular” → el TI de Tecnología de los materiales pasa del viernes al miércoles a las 9:00 de su semana. En Editar: chips “1.ª clase / 2.ª clase / Viernes” cambian la fecha; “Confirmar fecha” abre el selector y quita la estimación. En la tarjeta de Inicio el botón “Confirmar fecha” abre el selector; tocar fuera de él abre Editar; arrastrar y lanzar siguen igual. Editar a mano una clase del curso → aparece “Con este horario cambiarían N fechas” y “Recalcular” las cambia. Una foto que no es un horario → mensaje “No encontré los días de la semana…”.

### H4 — Empieza hoy, semana pesada, mensajes útiles, simulador
1. `StartPlan`, `HeavyWeek`, `GradeSimulation` y sus tests; `CentiSpeech` con START_TODAY, DATE_TBC (abre la tarea) y HEAVY_WEEK + tests. **En local con kotlinc.**
2. Chip “Empieza hoy” en la tarjeta.
3. Notificación: ajuste, canal, scheduler (requestCode +5), receiver, helper.
4. Simulador en el detalle del curso.
5. Push → CI verde (y `assembleRelease` con R8).

Verificación H4:
- Tests: `StartPlanTest`, `HeavyWeekTest`, `GradeSimulationTest`, `CentiSpeechTest`.
- Teléfono: un trabajo de 20 % que vence en 7 días muestra “Empieza hoy” y Centi lo dice; crear uno de 25 % para dentro de 15 días → al día siguiente a las 9:00 llega “Hoy es buen día para empezar…” (para probar sin esperar: tarea de 25 % que vence en 14 días + 1 día y adelantar el reloj del sistema, o ver la alarma con `adb shell dumpsys alarm | grep centi`); desactivar el ajuste → no llega. Una tarea estimada a ≤ 14 días → globo “… solo sé la semana…”; tocar el globo abre esa tarea. Dos exámenes de 20 % la semana siguiente → “La semana N viene pesada: 2 exámenes que suman 40%…”. Orden: con una vencida, Centi la menciona primero. Simulador: escribir notas en las pendientes → nota final simulada, aprobado/desaprobado, promedio del ciclo simulado; “Limpiar” borra; salir y volver → nada guardado; borde punteado y etiqueta “Simulación” en claro y oscuro.

---

## 15. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| La migración 2→3 no valida en Room (columna, default o índice distinto) → la app se cierra | Test JVM contra el `3.json` real en CI; mismos literales en `@ColumnInfo` y `ALTER`; probar primero debug sobre debug v3; si falla, la transacción de `onUpgrade` se revierte y la base queda en v2 sin perder datos. Nunca `fallbackToDestructiveMigration`. |
| `Migration1To2Test` falla en CI porque ya no se exporta `2.json` | `assumeTrue(file.exists())` (§2) y, si se puede, commitear el `2.json` de v3. |
| Animación al revés o desplazada respecto al GIF | Convención `rotate(−ang)` verificada (IoU 0,98 frente a 0,8 con el signo invertido); `CentiMotionTest` fija amplitudes, fases y signos; revisar la preview de reposo frente al ícono. |
| Batería por el Centi animado siempre activo | Tope de 60 fps, un solo `Spacer`, sin recomposición; el bucle se cancela fuera de pantalla y se suspende en segundo plano; con reducir animaciones solo se anima el parpadeo. |
| Sprites borrosos en tamaños grandes | Tamaño máximo 176 dp (≈ 1,18×); filtrado bilineal. |
| `TextAutoSize` no disponible en la versión de foundation del BOM | Alternativa con `BoxWithConstraints` y `maxLines` calculado (§5.1). |
| El botón “Confirmar fecha” no recibe toques por la capa de gestos | Hit-test con `localBoundingBoxOf` + acción de accesibilidad; solo cuando el mazo está quieto. |
| El OCR de ML Kit da tokens distintos a los del prototipo (espacios, O/0, separadores, días sin tilde) | El algoritmo no depende de espacios ni puntos (DP sobre texto concatenado, horas por regex tolerante, aulas tal cual), los días se buscan normalizados y la rejilla se ajusta con ≥ 2 cabeceras; pantalla de revisión para corregir todo; S2/S3/S6 lo prueban. |
| El pie de la captura (código, nombre) acaba como “curso” | Corte inferior por el eje de horas, bloques sin hora descartados y estimación por eje solo con nombre + detalle; S4 lo prueba. Nunca se registra el texto del OCR. |
| Emparejamiento erróneo (Mecánica de suelos I/II, nombres parecidos) | Romanos exactos, umbral 0,6 y empate → sin propuesta; alias guardado en `scheduleName` para la siguiente vez; el usuario confirma en la revisión. |
| Recalcular pisa una fecha que el usuario eligió | Solo se tocan pendientes con `dateEstimated = 1` y `week`; respeta `dateRule` (FRIDAY/SECOND); al confirmar una fecha deja de ser estimada. |
| Archivos huérfanos o borrados de más | Borrado de filas en transacción y de archivos después; barrido al arrancar solo de huérfanos con más de 24 h; borradores nuevos se borran en `onCleared`. |
| Permiso del URI caducado al copiar (proceso muerto entre elegir y guardar) | Se copia al momento de elegir (adjuntos) o al crear dentro de la misma sesión (sílabo); si falla, se avisa y se sigue sin el archivo. |
| Archivos grandes o tipos raros | Límite de 25 MB y solo PDF/imágenes. |
| Notificación duplicada a las 9:00 (empezar + aviso de 3 días) | No se programa “empezar” si `lead` está en los desplazamientos de aviso. |
| One UI retrasa las alarmas de “empezar” | Mismas alarmas exactas y aviso de batería que v3; se reprograman en BOOT/TIME_SET/MY_PACKAGE_REPLACED y al arrancar. |
| Se cuela “carta/mazo/patas” en un texto nuevo | `NoForbiddenWordsTest` en cada CI. |
| Easter egg molesto | Enfriamiento de 3 s, sin vibración, solo con 10 toques en 5 s. |

---

## Apéndice A — Generador del rig (`design/centi-anim/gen_centi_kotlin.py`)

Copiar tal cual. Ejecutar desde la raíz del repo con `mkdir -p app/src/main/res/drawable-nodpi && python3 -I design/centi-anim/gen_centi_kotlin.py` (probado en local: 29 piezas y `CentiRig.kt` compila con kotlinc 2.2.21).

```python
"""Genera CentiRig.kt (puro) y CentiSprites.kt (Android) desde parts/centi_manifest.json
y copia los sprites a app/src/main/res/drawable-nodpi/. Ejecutar desde la raíz del repo."""
import json, os, re, shutil, sys
ROOT = sys.argv[1] if len(sys.argv) > 1 else '.'
MAN = os.path.join(ROOT, 'design/centi-anim/parts/centi_manifest.json')
PARTS = os.path.join(ROOT, 'design/centi-anim/parts')
PKG_DIR = os.path.join(ROOT, 'app/src/main/java/io/github/andru1001/centi/centi')
RES = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
m = json.load(open(MAN, encoding='utf-8'))
assert m['size'] == [520, 400], m['size']
os.makedirs(RES, exist_ok=True)
rows, ids = [], []
for p in m['parts']:
    name = p['name']
    assert re.fullmatch(r'centi_[a-z0-9_]+', name), name
    if name.startswith('centi_seg'): kind, index = 'SEG', 0
    elif name.startswith('centi_antenna'): kind, index = 'ANTENNA', int(name.rsplit('_', 1)[1])
    elif name.startswith('centi_leg'): kind, index = 'LEG', int(name.rsplit('_', 1)[1])
    else: raise SystemExit('tipo desconocido: ' + name)
    ax, ay = p.get('attach', p['pivot'])
    f = lambda v: '%.1ff' % float(v)
    rows.append('        RigPart("%s", PartKind.%s, %d, %d, %d, %d, %d, %d, %s, %s, %s, %s),' % (
        name, kind, p['segmentIndex'], index, p['left'], p['top'], p['width'], p['height'],
        f(p['pivot'][0]), f(p['pivot'][1]), f(ax), f(ay)))
    ids.append('    R.drawable.%s,' % name)
    shutil.copyfile(os.path.join(PARTS, name + '.png'), os.path.join(RES, name + '.png'))
e = m['eye']
HDR = '// Generado por design/centi-anim/gen_centi_kotlin.py a partir de centi_manifest.json. No editar a mano.\n'
rig = HDR + '''package io.github.andru1001.centi.centi

enum class PartKind { SEG, LEG, ANTENNA }

/** Pieza del logo en el lienzo de 520x400: posición del sprite, pivote (centro de masa) y unión con su segmento. */
class RigPart(
    val name: String,
    val kind: PartKind,
    val seg: Int,
    val index: Int,
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val pivotX: Float,
    val pivotY: Float,
    val attachX: Float,
    val attachY: Float,
)

object CentiRig {
    const val WIDTH = 520f
    const val HEIGHT = 400f
    const val SEGMENTS = 12
    const val EYE_X = %sf
    const val EYE_Y = %sf
    const val EYE_R = %sf

    /** En el orden del manifest (= orden de CENTI_DRAWABLES). */
    val parts: List<RigPart> = listOf(
%s
    )
}
''' % (e['center'][0], e['center'][1], e['radius'], '\n'.join(rows))
spr = HDR + '''package io.github.andru1001.centi.centi

import io.github.andru1001.centi.R

/** Drawables de las piezas, en el mismo orden que [CentiRig.parts]. */
internal val CENTI_DRAWABLES: IntArray = intArrayOf(
%s
)
''' % '\n'.join(ids)
os.makedirs(PKG_DIR, exist_ok=True)
open(os.path.join(PKG_DIR, 'CentiRig.kt'), 'w', encoding='utf-8').write(rig)
open(os.path.join(PKG_DIR, 'CentiSprites.kt'), 'w', encoding='utf-8').write(spr)
print(len(rows), 'piezas')
```

---

## Apéndice B — Fixtures sintéticos del horario (`schedule/ScheduleFixtures.kt`, solo tests)

Rejilla inventada con el **formato** de la app de la U (no son datos de la captura del usuario): imagen de 2340×1080 px.
- Cabecera: `Lunes Martes Miércoles Jueves Viernes Sábado`, un token por día, `y = 55`, `h = 33`, centro `cx(d) = 416 + 349·(d − 1)`, ancho `20·len`.
- Eje: para H = 7..24, dos tokens (`"7"`, `"AM"` … `"11"`, `"PM"`, `"12"`, `"AM"` para 24) en `x = 134` y `x = 166`, `y = 105 + 52.6·(H − 7)`, `h = 28`.
- Bloque (día d, hora de inicio H0, líneas): `x0 = cx(d) − 156`; línea i en `y = 115 + 52.6·(H0 − 7) + 27·i`, `h = 28` la 1.ª (nombre) y 24 las demás; cada línea se parte por espacios en tokens de ancho `13.5·len` separados 10 px.
- Pie (S4): `"00000000"` en (135, 1075), `"APELLIDO"` (946, 1075), `"NOMBRE"` (1100, 1075), `"2026-2"` (2204, 1075), `h = 30` (≈ 1,45 pasos del eje bajo “12 AM”, como en el formato real, así que queda por debajo del corte inferior). Son marcadores inventados.
- Con estas medidas `u = 28` (mediana de h) y en S5 la estimación por eje da 11:00 (comprobado a mano: centro del rótulo “11” = 307, `top − 0.3u` del bloque = 294,6 → 10,76 h → 11:00).

S1 (salida esperada = día, nombre, inicio–fin, aula):
| d | H0 | líneas | esperado |
|---|---|---|---|
| 2 | 7 | “MEC.DE SUELOS II”, “O2-504”, “7:00 – 10:00 AM” | Mar 7:00–10:00 O2-504 |
| 3 | 7 | “MEC.DE SUELOS II”, “7–9 AM · O2-504” | Mié 7:00–9:00 O2-504 |
| 3 | 9 | “TEC. DE MATERIALES”, “9–11 AM · O2-203” | Mié 9:00–11:00 O2-203 |
| 4 | 9 | “TEC. DE MATERIALES”, “9–11 AM · VIRTUAL 59” | Jue 9:00–11:00 VIRTUAL 59 |
| 1 | 11 | “MÉTOD.NUMÉRICOS”, “11 AM–1 PM · O2-603” | Lun 11:00–13:00 O2-603 |
| 2 | 11 | “MÉTOD.NUMÉRICOS”, “11 AM–1 PM · I2-104” | Mar 11:00–13:00 I2-104 |
| 6 | 11 | “DINÁMICA”, “O2-701”, “11:00 AM – 2:00 PM” | Sáb 11:00–14:00 O2-701 |
| 4 | 14 | “FUND. PLAN. URBANO”, “2–4 PM · VIRTUAL 54” | Jue 14:00–16:00 VIRTUAL 54 |
| 3 | 17 | “FUND. PLAN. URBANO”, “5–7 PM · O2-802” | Mié 17:00–19:00 O2-802 |
| 1 | 20 | “COS. Y PRESUPUESTOS”, “8–10 PM · O2-504” | Lun 20:00–22:00 O2-504 |
| 3 | 20 | “COS. Y PRESUPUESTOS”, “8–10 PM · O2-504” | Mié 20:00–22:00 O2-504 |
| 4 | 20 | “DINÁMICA”, “8–10 PM · VIRTUAL 61” | Jue 20:00–22:00 VIRTUAL 61 |

Variantes: **S2** (como lee un OCR): nombres sin espacios ni tildes (“MEC.DESUELOSII”, “TEC.DEMATERIALES”, “METOD.NUMERICOS”, “COS.YPRESUPUESTOS”, “FUND.PLAN.URBANO”, “DINAMICA”), guiones “-”, “·” → “·”, “.” o “:” alternando, “O2” → “02”, “I2” → “12”, cabecera “Miercoles”/“Sabado”; aula esperada tal cual (“02-504”). **S3**: S1 sin los tokens “Miércoles” y “Sábado”. **S4**: S1 + pie. **S5**: S1 sin la línea “11:00 AM – 2:00 PM” del sábado. **S6**: S1 con `x, y, w, h × 0.5` y ruido `(r − 0.5)·0.2·h` en x e y (`Random(seed)`, primero x y luego y por token). **S7**: S1 sin cabecera. **S8**: S1 con el bloque del lunes 20:00 en 4 líneas “COS. Y”, “PRESUPUESTOS”, “8–10 PM ·”, “O2-504”.

(El algoritmo de §11.3 se validó con un OCR local sobre la captura real, quitando antes el pie con datos personales: 12/12 bloques; también quitando dos cabeceras, añadiendo un pie inventado y borrando una línea de hora. Ni la captura ni esos tokens se guardan en el repo.)

---

## Apéndice C — Tests `[puro]` en local con kotlinc 2.2.21

Igual que el Apéndice C de v3 (kotlinc, junit, hamcrest, sqlite-jdbc y gson en `$S/kc`), con la lista de v4:
```bash
S=<scratchpad>; K=$S/kc; cd /home/user/agenda-u
M=app/src/main/java/io/github/andru1001/centi; T=app/src/test/java/io/github/andru1001/centi
$K/kotlinc/bin/kotlinc \
  $M/data/{EventType,EventCategory,EventStatus,ValueKind,DateRule,AttachmentKind,CourseNames,Migration1To2,Migration2To3}.kt \
  $M/academic/*.kt $M/reminders/ReminderTimes.kt \
  $M/centi/{CentiRig,CentiMotion,CentiTaps,CentiSpeech}.kt \
  $M/schedule/*.kt \
  $M/syllabus/{PdfToken,SyllabusParser,SyllabusTypeMapper,Modality}.kt $M/ui/deck/{DeckOrder,DeckFilter}.kt \
  $M/ocr/{OcrLine,Suggestions,SuggestionParser}.kt $M/util/{DateFormats,ValueFormats}.kt \
  $T/NoForbiddenWordsTest.kt $T/data/{JdbcDb,CourseNamesTest,Migration1To2Test,Migration2To3Test}.kt \
  $T/academic/*.kt $T/reminders/*.kt $T/centi/*.kt $T/schedule/*.kt $T/syllabus/*.kt $T/ui/deck/*.kt $T/ocr/*.kt \
  -cp $K/junit.jar:$K/sqlite.jar:$K/gson.jar -d $S/puro.jar
java -cp $S/puro.jar:app/src/test/resources:$K/junit.jar:$K/hamcrest.jar:$K/sqlite.jar:$K/gson.jar:$K/kotlinc/lib/kotlin-stdlib.jar \
  org.junit.runner.JUnitCore io.github.andru1001.centi.centi.CentiMotionTest io.github.andru1001.centi.schedule.ScheduleParserTest # …
```
Si un archivo de la lista importa algo de Android o Room, no es `[puro]`: mover esa parte a otro archivo (como se hizo con `ValueFormats`/`EventFormats` en v3). `CentiRigTest` y `NoForbiddenWordsTest` buscan sus rutas desde `app/` (Gradle) o desde la raíz (kotlinc).
