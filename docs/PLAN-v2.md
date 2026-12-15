# Plan v2 — Centi

Rama nueva `claude/app-v2` creada desde `claude/app-v1`. v1 está descrita en `docs/PLAN-v1.md` y funciona en el teléfono.

Centi = "tus 100 tareas, una por una". Cambios: renombrado + firma release + tema morado; mazo tipo Tinder + pestaña Todas + completar = borrar; crear desde foto con OCR y chips de sugerencia; logo (pendiente de aprobación); recorrido con la mascota (futuro).

## 0. Decisiones clave

| Tema | Decisión | Por qué |
|---|---|---|
| Paquete/id | `io.github.andru1001.centi` (namespace y applicationId). Mover `com/agendau` → `io/github/andru1001/centi`; renombrar `AgendaApp→CentiApp`, `AgendaTheme→CentiTheme`, `AgendaNavHost→CentiNavHost`, `Theme.AgendaU→Theme.Centi`, acciones de Intent `io.github.andru1001.centi.action.*` | Pedido del usuario |
| Debug y release juntos | Debug: `applicationIdSuffix=".debug"`, `versionNameSuffix="-debug"`, `src/debug/res/values/strings.xml` con `app_name="Centi Debug"` | Firmas distintas; pueden convivir instaladas |
| Base de datos | Nueva `centi.db`, versión 1 limpia, **sin columna `completed`**, sin migraciones | El cambio de applicationId obliga a reinstalar; el usuario lo acepta |
| Nombres internos | Se mantienen `Event`, `EventType`, tabla `events` | Invisibles en UI |
| Tema | Esquema fijo morado `#6D28D9` por defecto; `CentiTheme(dynamicColor: Boolean = false)` sin interruptor en UI | El color dinámico de Samsung borraría la marca |
| Completar | Completar = **borrar ya** + Snackbar "Deshacer" que reinserta con el mismo id y reprograma | Robusto ante muerte del proceso y acción de notificación |
| Interacción | Pulsación larga → háptica → `ModalBottomSheet` con resumen y botones "Marcar como completada" (principal), "Editar", "Cancelar" | Muestra qué tarea es; Deshacer evita un segundo diálogo |
| Pestañas | **Mazo · Todas · Calendario** (se mantiene Calendario) | Única vista por fecha |
| Lista "Próximos" v1 | Se borra; la sustituye "Todas" | |
| R8 | Activado (`isMinifyEnabled` + `isShrinkResources`) con `-keep` para `EventType` | ML Kit engorda el APK; Room y ML Kit traen reglas propias. Si da guerra, volver a `false` |
| ABIs | `ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }` | Reduce las libs nativas de ML Kit |
| GMS | Nada depende de Google Play Services en ejecución | ML Kit empaquetado funciona en Huawei; Photo Picker cae a `ACTION_OPEN_DOCUMENT` sin selector del sistema |
| Iconos UI | Vectores propios `ic_deck`, `ic_grid`, `ic_photo_camera`, `ic_image` (no `material-icons-extended`) | La versión extendida es enorme |

## 1. Dependencias

- Nueva: `com.google.mlkit:text-recognition:16.0.1` (versión empaquetada; **no** `play-services-mlkit-text-recognition`). Catálogo: `mlkit-text-recognition = "16.0.1"`.
- Resto de versiones como en v1 (ya compilan).
- Sin `kotlinx-coroutines-play-services`: `Task.await()` propio con `suspendCancellableCoroutine` + `addOnSuccessListener`/`addOnFailureListener`.
- Sin `exifinterface`: `android.media.ExifInterface(InputStream)` existe desde API 24.
- Confirmar en CI: `HapticFeedbackType.Confirm` (si no compila, `LongPress`); `ModalBottomSheet` y `SuggestionChip` de material3.
- `settings.gradle.kts`: `rootProject.name = "centi"`.

## 2. Archivos (base `app/src/main/java/io/github/andru1001/centi/`)

**Mover/renombrar** (`git mv` + sustituir `com.agendau` → `io.github.andru1001.centi` en todos los .kt, también el test): `AgendaApp.kt→CentiApp.kt`, `ui/navigation/AgendaNavHost.kt→CentiNavHost.kt`, el resto igual; `app/src/test/.../reminders/ReminderTimesTest.kt`.

**Modificar:**
- `app/build.gradle.kts`: namespace/id, `versionName = "2.0.$versionCode"`, firma, R8, sufijo debug, abiFilters, ML Kit, tarea `printVersionName`.
- `app/proguard-rules.pro` (nuevo), `gradle/libs.versions.toml`, `settings.gradle.kts`, `.gitignore`, `.github/workflows/android.yml`.
- `AndroidManifest.xml`: `.CentiApp`, `Theme.Centi`, FileProvider, `<queries>` IMAGE_CAPTURE.
- `res/values/strings.xml`, `themes.xml`, `colors.xml`; `src/debug/res/values/strings.xml` (nuevo).
- `data/Event.kt` (quitar `completed`), `data/EventDao.kt`, `data/EventRepository.kt`, `AppContainer.kt` (`"centi.db"`).
- `reminders/ReminderScheduler.kt`: quitar `if (event.completed) return`.
- `reminders/ReminderReceiver.kt`: MARK_DONE → `deleteById`; en REMIND basta `event != null`.
- `reminders/NotificationHelper.kt`: etiqueta de la acción "Completar".
- `ui/theme/Color.kt`, `Theme.kt`.
- `ui/navigation/CentiNavHost.kt`: 3 pestañas, SnackbarHost, CompositionLocal.
- `ui/edit/EditEventScreen.kt` / `EditEventViewModel.kt`: quitar casilla completado, cerrar si la tarea ya no existe, foto + sugerencias.
- `ui/calendar/CalendarScreen.kt` / `CalendarViewModel.kt`: TaskTile + pulsación larga; `setCompleted` → complete/restore.
- `util/DateFormats.kt`: `relativeDue`, `shortDate`.
- `README.md`, `CLAUDE.md` (nombre Centi).

**Nuevos:**
- `ui/tasks/TasksViewModel.kt` (compartido por Mazo y Todas): `tasks: StateFlow<List<Event>>` ordenado, `today`, `complete(event)`, `restore(event)`.
- `ui/deck/DeckScreen.kt`, `ui/deck/DeckCard.kt`, `ui/deck/DeckState.kt`, `ui/deck/DeckOrder.kt` (puro, con test).
- `ui/all/AllTasksScreen.kt`.
- `ui/components/TaskTile.kt`, `ui/components/TaskActionsSheet.kt`, `ui/components/TaskCompletion.kt` (`LocalTaskCompletion` + `rememberCompleteTask`).
- `ocr/OcrLine.kt`, `ocr/Suggestions.kt`, `ocr/SuggestionParser.kt` (Kotlin puro).
- `ocr/TextRecognizerHelper.kt` (ML Kit), `ocr/ImageLoader.kt` (decodificación reducida + EXIF).
- `ui/edit/PhotoSuggestionsSection.kt`, `ui/edit/SuggestionChipsRow.kt`.
- `res/xml/file_paths.xml`; `res/drawable/ic_deck.xml`, `ic_grid.xml`, `ic_photo_camera.xml`, `ic_image.xml`.
- Tests: `DeckOrderTest.kt`, `SuggestionParserTest.kt`, `DateFormatsRelativeTest.kt`.

**Borrar:** `ui/list/EventListScreen.kt`, `ui/list/EventListViewModel.kt`, `ui/components/EventCard.kt`.

## 3. Datos y completar = borrar

- DAO: `observeAll(): Flow<List<Event>>` (`ORDER BY dueDateEpochDay, dueMinuteOfDay`), `observeBetween`, `getById`, `getAll()`, `@Insert insert`, `@Insert(onConflict = REPLACE) upsert`, `@Update`, `@Delete`, `@Query("DELETE FROM events WHERE id=:id") deleteById`.
- Repository: `observeAll`, `observeBetween`, `getById`, `save`; `delete(event)`/`complete(event)` = `scheduler.cancel` (alarmas + notificación) y borrar; `deleteById(id)` para la notificación; `restore(event)` = `upsert` con el mismo id + `schedule` (los ids autoGenerate no se reutilizan); `rescheduleAll()` usa `getAll()`.
- Notificación: MARK_DONE → `repository.deleteById(id)`.
- Abrir tarea borrada desde notificación: EditVM con `getById == null` → `notFound = true` → `LaunchedEffect` → `onClose()`.
- Snackbar: el `Scaffold` de `CentiNavHost` crea `SnackbarHostState` y un scope y los expone vía `LocalTaskCompletion` (data class `host`, `scope`). `rememberCompleteTask(vm)` devuelve `(Event)->Unit`: háptica `Confirm`, `vm.complete(e)`, y en el scope del NavHost (sobrevive al cambio de pestaña) descarta el snackbar actual y `showSnackbar("“${e.title}” completada", "Deshacer", duration = Long)`; si `ActionPerformed` → `vm.restore(e)`.
- Hoja de acciones: pulsación larga → `performHapticFeedback(LongPress)` → `TaskActionsSheet(event)` con título, tipo y color, fecha y hora, cuenta relativa ("En 3 días" / "Vencida hace 2 días"). Botones `Button("Marcar como completada")`, `OutlinedButton("Editar")`, `TextButton("Cancelar")`. Confirmar: `sheetState.hide()` y luego `complete`. En edición, el icono de borrar mantiene su diálogo de confirmación.

## 4. Pantalla Mazo

**Estado:** `TasksViewModel.tasks` (todas pendientes; vencidas primero con etiqueta roja "Vencida"). En UI `rememberSaveable { topId: Long? }` y `topIndex` derivado.

**`DeckOrder.kt` (puro):**
- `resolveTopIndex(ids: List<Long>, previousTopId: Long?, previousIndex: Int): Int` — vacía → 0; si `previousTopId` sigue en `ids` → su índice; si no → `previousIndex % ids.size`.
- `visibleIds(ids, topIndex, count): List<Long>` = `ids[(topIndex + k) % n]` para `k in 0 until min(count, n)`.
- `next(topIndex, n) = (topIndex + 1) % n`.

Tests: insertar una tarea anterior → misma carta arriba e índice +1; borrar la superior en medio → mismo índice; borrar la superior siendo la última → 0; vacía → 0; `visibleIds` n=4, top=3, count=3 → [3,0,1]; n=1 `next` = 0.

**Indicador** `"${topIndex+1} / $n"` (labelLarge, arriba centrado). TopAppBar: "Centi", icono de aviso si falta un permiso (→ Permisos). **Vacío:** "Nada pendiente" + "Toca + para añadir una tarea." Refrescar `today` en ON_RESUME.

**`DeckState`** (`@Stable`, `rememberDeckState()`): `offset = Animatable(Offset.Zero, Offset.VectorConverter)`, `velocityTracker`, `throwing`.
- `THROW_DISTANCE = 0.30f * anchoPx`, `THROW_VELOCITY = 800.dp/s` en px, `MAX_ROTATION = 20f`, `ROTATION_FACTOR = 18f`.
- 2 cartas detrás + una tercera que aparece con fundido durante el arrastre. Por profundidad d: escala `1 - 0.06*d`, `translationY = 16.dp * d`.
- Rotación `(offset.x / ancho * 18f).coerceIn(-20f, 20f)`, `transformOrigin = TransformOrigin(0.5f, 1f)`.
- `progress = min(1, |offset.x| / THROW_DISTANCE)`; carta d usa `lerp(valores(d), valores(d-1), progress)`; d=3 usa `alpha = progress`. Relevo continuo al lanzar.

**Gestos** (solo carta superior), orden `.pointerInput(arrastre)` y luego `.pointerInput(toques)`:
- `onDragStart`: si `throwing`, terminar el lanzamiento pendiente al instante (avanzar + `snapTo(0)`); `velocityTracker.resetTracking()`.
- `onDrag`: `change.consume()`, `scope.launch { offset.snapTo(offset.value + drag) }`, `velocityTracker.addPosition(change.uptimeMillis, change.position)`.
- `onDragEnd`: `v = calculateVelocity()`. Lanzar si `|x| > THROW_DISTANCE` **o** (`|v.x| > THROW_VELOCITY` y `sign(v.x) == sign(x)` y `|x| > 24.dp`): `throwing = true` → `animateTo(Offset(sign * ancho * 1.6f, y + v.y * 0.15f), tween(220, easing = LinearOutSlowInEasing))` → `onThrown()` (`topId = ids[next]`) → `offset.snapTo(Zero)` en la misma corrutina sin suspensión intermedia (sin parpadeo) → `throwing = false`. Si no: `animateTo(Zero, spring(dampingRatio = 0.6f, stiffness = 400f))`. `onDragCancel` igual.
- `detectTapGestures(onTap = editar, onLongPress = hoja)`; ignorar pulsación larga si `offset != Zero` o hay arrastre/lanzamiento.
- Derecha o izquierda da igual: la carta va al fondo; nada se completa ni descarta.

**Composición:** `Box` que dibuja `visibleIds` de atrás hacia delante con `key(event.id) { DeckCard(...) }`, `zIndex(-d)`, `graphicsLayer { translationX/Y, rotationZ, scaleX/Y, alpha }`. Carta superior con `semantics { customActions = ["Pasar a la siguiente", "Marcar como completada"] }`. n=1: vuelve al frente con entrada animada (escala 0.9→1 cuando cambia `topId`). Padding inferior ~88dp por el FAB.

**`DeckCard`:** `ElevatedCard` a tamaño completo; franja superior con color y etiqueta del tipo; título `headlineMedium` (máx 4 líneas), materia, fecha larga + hora, cuenta relativa grande, notas (3 líneas).

## 5. Pestaña "Todas"

- `LazyVerticalGrid(GridCells.Adaptive(160.dp))` con encabezados a lo ancho (`GridItemSpan(maxLineSpan)`): "Vencidas", "Esta semana", "Próxima semana", "Más adelante". Primer elemento `PermissionsCard` si falta algún permiso. Cabecera "12 tareas".
- `TaskTile`: barra de color del tipo, título 2 líneas, `shortDate` ("16 dic") + hora, cuenta relativa; `combinedClickable(onClick = editar, onLongClick = háptica + hoja)`.
- Calendario: `TaskTile` en formato fila con el mismo `combinedClickable`; icono de pestaña `Icons.Default.DateRange`.
- NavHost: Mazo (`ic_deck`), Todas (`ic_grid`), Calendario; rutas `mazo`, `todas` sustituyen a `lista`; FAB en las tres; inicio `mazo`.

## 6. Foto + OCR + sugerencias

**Manifest:**
```xml
<provider android:name="androidx.core.content.FileProvider" android:authorities="${applicationId}.fileprovider" android:exported="false" android:grantUriPermissions="true">
  <meta-data android:name="android.support.FILE_PROVIDER_PATHS" android:resource="@xml/file_paths"/></provider>
<queries><intent><action android:name="android.media.action.IMAGE_CAPTURE"/></intent></queries>
```
`file_paths.xml`: `<cache-path name="photos" path="photos/"/>`. **No** declarar CAMERA (si se declara, TakePicture exige concederlo).

**UI** (solo en creación), arriba del formulario:
- "Elegir foto" → `PickVisualMedia()` con `PickVisualMediaRequest(ImageOnly)`.
- "Tomar foto" → `TakePicture()`; uri de `FileProvider.getUriForFile(ctx, "${packageName}.fileprovider", File(cacheDir/photos, "captura_<ts>.jpg"))` **guardada en el SavedStateHandle** (MIUI mata la app con la cámara abierta). Éxito si el archivo existe y `length() > 0` aunque el booleano diga lo contrario. Capturar `ActivityNotFoundException` → Snackbar.
- Tras elegir: miniatura 72dp (bitmap ~256px en el estado del VM) + `CircularProgressIndicator` + "Leyendo…". Al terminar: "N sugerencias" / "No se encontró texto" / "No se pudo leer la imagen". Botón X para quitar la foto. `onCleared` borra `cacheDir/photos`.

**Chips:** bajo Título, Tipo, Materia y Fecha/Hora una `SuggestionChipsRow` (`Row(Modifier.horizontalScroll)`) con hasta 3 `SuggestionChip`; tocar → `setTitle`/`setType`/`setSubject`/`setDate`/`setMinuteOfDay`. Chip que coincide con el valor actual lleva icono `Check`. Formatos: fecha "mié 16 dic", hora "23:59", título truncado a 40. **Nada se rellena automáticamente.** Opcional: chip "Usar texto como notas".

**`ImageLoader.decode(ctx, uri, maxSide = 2048)`:** pasada `inJustDecodeBounds` → `inSampleSize` potencia de 2 → decodificar → rotación EXIF con `android.media.ExifInterface(stream)` + `Matrix`. En `Dispatchers.Default`.

**`TextRecognizerHelper`:** `TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)` perezoso en el VM, `close()` en `onCleared`. `suspend fun recognize(bitmap): List<OcrLine>` = `process(InputImage.fromBitmap(bmp, 0)).await()` → `textBlocks.flatMap { it.lines }.map { OcrLine(it.text, it.boundingBox?.height()?.toFloat() ?: 0f) }`. El VM llama `SuggestionParser.parse(lines, LocalDate.now())`.

**API del parser** (paquete `ocr`, sin imports de Android):
```kotlin
data class OcrLine(val text: String, val height: Float = 0f)
data class Suggestions(val titles: List<String>, val types: List<EventType>, val subjects: List<String>,
                       val dates: List<LocalDate>, val minutesOfDay: List<Int>) { companion object { val EMPTY = ... } }
object SuggestionParser {
    const val MAX = 3
    fun parse(lines: List<OcrLine>, today: LocalDate): Suggestions
    fun parse(text: String, today: LocalDate): Suggestions = parse(text.lines().map { OcrLine(it) }, today)
}
```
(`EventType` solo usa `R` como Int: válido en tests JVM.)

**Reglas:**
- **Normalización:** carácter a carácter, primer carácter de `Normalizer.normalize(c, NFD)` en minúscula. Conserva la longitud (índices de regex válidos sobre el original). ñ → n.
- **Fechas** (orden de aparición, sin duplicados, máx 3; primero las de líneas con `fecha|entrega|vence|limite|hasta|deadline`):
  1. Numéricas `(?<!\d)(\d{1,2})[/-](\d{1,2})(?:[/-](\d{2,4}))?(?!\d)`; con `.` solo si lleva año `(\d{1,2})\.(\d{1,2})\.(\d{2,4})`. Día/mes. Año 2 dígitos → 2000+yy. Sin año: este año salvo que quede más de 14 días en el pasado (entonces el siguiente). Inválidas se descartan.
  2. Mes en texto: `(?:(lunes|martes|miercoles|jueves|viernes|sabado|domingo),?\s+)?(\d{1,2})\s*(?:de\s+)?(enero|ene|febrero|feb|marzo|mar|abril|abr|mayo|may|junio|jun|julio|jul|agosto|ago|septiembre|setiembre|sept|sep|set|octubre|oct|noviembre|nov|diciembre|dic)\b\.?(?:\s*(?:de|del)?\s*(\d{4}))?`. Año igual que en numéricas.
  3. Día de semana + número sin mes: `\b(lunes|…|domingo)\s+(\d{1,2})\b` → primera fecha ≥ hoy (hasta 12 meses) con ese día del mes y ese día de la semana; si no hay, la siguiente ≥ hoy con ese día del mes.
  4. Relativas: `\bhoy\b` → hoy; `pasado manana` → +2; `\bmanana\b` → +1 **salvo** precedida de `la ` o `de la `; `\b(el|este|proximo)\s+(lunes|…)\b` → siguiente aparición estrictamente posterior a hoy.
- **Horas** (minutos del día, sin duplicados, máx 3): `(\d{1,2}):(\d{2})\s*(a\.?\s?m\.?|p\.?\s?m\.?)?`; `(\d{1,2})\s*(a\.?\s?m\.?|p\.?\s?m\.?)\b`; `(\d{1,2})\s*h(?:rs?)?\b` y `(\d{1,2})h(\d{2})`; `(\d{1,2})(?::(\d{2}))?\s+de la (manana|tarde|noche)` (tarde/noche +12 si < 12). `12am` → 0, `12pm` → 12, pm +12. Validar 0–23 / 0–59. "horas" no es hora del día.
- **Tipo** (puntuación, límites de palabra, texto normalizado): EXAMEN: examen, parcial, "practica calificada", evaluacion, prueba, quiz, `pc\s?\d` (+1 c/u); `final` +0.5 (0 si precedido de trabajo/informe/proyecto). TAREA: tarea, entrega, trabajo, informe, proyecto, ensayo, monografia, y `\bTA\s?\d*\b` sobre el texto **original** (distingue mayúsculas). CONGRESO: congreso, conferencia, seminario, charla, webinar, simposio, jornada. Devolver tipos con puntuación > 0, de mayor a menor; empate por primera aparición.
- **Materia:** por línea `(curso|asignatura|materia|catedra)\s*[:\-–]\s*(.+)`; texto original recortado sin puntuación final; máx 3.
- **Título:** candidatas = líneas recortadas con espacios colapsados, 4–80 caracteres, ≥ 3 letras y > 50 % letras. Descartar: líneas que sin fechas/horas quedan con < 3 letras; que empiezan por curso|asignatura|materia|fecha|hora|docente|profesor|aula; URLs y correos. Puntos: +3 altura ≥ 1,3 × mediana (si altura > 0); +3 si > 70 % de letras en mayúscula y ≥ 2 palabras; +2 si contiene palabra clave de tipo; +1 si está entre las 3 primeras; +1 si mide 10–50. Ordenar por puntos, empate por posición; máx 3. Líneas en mayúsculas → tipo frase ("Examen parcial de cálculo II") conservando romanos `^[IVX]+$`.

**Tests** (`today = 2026-12-15`, martes):

Fechas: 1 "Entrega: 16/12" → [2026-12-16]. 2 "16/12/2026" y "16-12-26" → 2026-12-16. 3 "5/1" → 2027-01-05. 4 "10/12" → 2026-12-10. 5 "20/11" → 2027-11-20. 6 "32/13" → []. 7 "29/02" → []. 8 "16 de diciembre" y "16 dic" → 2026-12-16. 9 "16 de dic. de 2027" → 2027-12-16. 10 "3 de enero" → 2027-01-03. 11 "Lunes 21 de diciembre" → 2026-12-21. 12 "lunes 21" → 2026-12-21. 13 "miércoles 16" → 2026-12-16. 14 "hoy" → 12-15. 15 "mañana" → 12-16. 16 "pasado mañana" → 12-17. 17 "a las 9 de la mañana" → sin fecha, hora [540]. 18 "el viernes" → 12-18. 19 "el martes" → 12-22. 20 "este jueves" → 12-17. 21 "16/12, 16 de diciembre, 17/12, 18/12, 19/12" → [16, 17, 18].

Horas: 22 "23:59" → [1439]. 23 "11:59 pm" y "11:59 p.m." → 1439. 24 "12:00 am" → 0. 25 "12 pm" → 720. 26 "8 am" → 480. 27 "8h" → 480. 28 "18h30" → 1110. 29 "25:00" → []. 30 "9 de la noche" → 1260. 31 "16.12.2026" → fecha, sin hora. 32 "dura 2 horas" → [].

Tipo: 33 "EXAMEN PARCIAL" → [EXAMEN]. 34 "Práctica Calificada 2" → [EXAMEN]. 35 "Entrega del informe final" → [TAREA]. 36 "TA 3" → [TAREA]. 37 "Webinar: IA en salud" → [CONGRESO]. 38 "Seminario de tesis - entrega de avance" → contiene CONGRESO y TAREA. 39 "" → [].

Materia: 40 "Curso: Cálculo II" → ["Cálculo II"]. 41 "ASIGNATURA - Física General" → ["Física General"].

Título: 42 "UNIVERSIDAD NACIONAL\nEXAMEN PARCIAL DE CÁLCULO II\nFecha: 16/12/2026\nHora: 08:00" → `titles[0] == "Examen parcial de cálculo II"`, contiene "Universidad nacional", nunca "Fecha…". 43 "16/12/2026 23:59" no es título. 44 `[OcrLine("Facultad de ciencias", 20f), OcrLine("Trabajo final", 60f), OcrLine("Detalles", 20f)]` → `titles[0] == "Trabajo final"`. 45 vacío → `Suggestions.EMPTY`.

`DateFormatsRelativeTest`: hoy → "Hoy", +1 → "Mañana", +3 → "En 3 días", −1 → "Venció ayer", −2 → "Vencida hace 2 días".

## 7. Firma, R8 y workflow

`app/build.gradle.kts`:
```kotlin
val ksPath = providers.environmentVariable("CENTI_KEYSTORE_PATH").orNull
val ksPass = providers.environmentVariable("CENTI_KEYSTORE_PASSWORD").orNull
val hasReleaseKeystore = !ksPath.isNullOrBlank() && !ksPass.isNullOrBlank() && file(ksPath).exists()
signingConfigs { getByName("debug"){ /* igual que v1 */ }
  if (hasReleaseKeystore) create("release") { storeFile = file(ksPath!!); storePassword = ksPass; keyAlias = "centi"; keyPassword = ksPass; storeType = "pkcs12" } }
buildTypes {
  release { isMinifyEnabled = true; isShrinkResources = true
    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release") else null }
  debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-debug" } }
tasks.register("printVersionName") { val v = android.defaultConfig.versionName; doLast { println(v) } }
```
- `proguard-rules.pro`: `-keep enum io.github.andru1001.centi.data.EventType { *; }`. Si R8 se queja de clases faltantes, copiar `app/build/outputs/mapping/release/missing_rules.txt`.

`.github/workflows/android.yml`:
```yaml
name: Android CI
on: [push, pull_request, workflow_dispatch]
permissions: { contents: read }
jobs:
  build:
    runs-on: ubuntu-latest
    env:
      HAS_KEYSTORE: ${{ secrets.CENTI_KEYSTORE_BASE64 != '' && secrets.CENTI_KEYSTORE_PASSWORD != '' }}
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: 17 }
      - uses: gradle/actions/setup-gradle@v4
      - run: chmod +x gradlew
      - run: ./gradlew testDebugUnitTest assembleDebug --stacktrace
      - uses: actions/upload-artifact@v4
        with: { name: centi-debug-${{ github.run_number }}, path: app/build/outputs/apk/debug/*.apk, if-no-files-found: error }
      - name: Decodificar keystore
        if: env.HAS_KEYSTORE == 'true'
        env: { KS_B64: "${{ secrets.CENTI_KEYSTORE_BASE64 }}" }
        run: |
          echo "$KS_B64" | base64 -d > "$RUNNER_TEMP/centi-release.p12"
          echo "CENTI_KEYSTORE_PATH=$RUNNER_TEMP/centi-release.p12" >> "$GITHUB_ENV"
      - name: Release firmado
        if: env.HAS_KEYSTORE == 'true'
        env: { CENTI_KEYSTORE_PASSWORD: "${{ secrets.CENTI_KEYSTORE_PASSWORD }}" }
        run: |
          ./gradlew assembleRelease --stacktrace
          V=$(./gradlew -q :app:printVersionName | tail -n1)
          mkdir -p "$RUNNER_TEMP/out"
          cp app/build/outputs/apk/release/app-release.apk "$RUNNER_TEMP/out/centi-$V.apk"
          BT=$(ls "$ANDROID_HOME/build-tools" | sort -V | tail -1)
          "$ANDROID_HOME/build-tools/$BT/apksigner" verify --print-certs "$RUNNER_TEMP/out/centi-$V.apk"
          echo "VERSION_NAME=$V" >> "$GITHUB_ENV"
      - uses: actions/upload-artifact@v4
        if: env.HAS_KEYSTORE == 'true'
        with: { name: "centi-${{ env.VERSION_NAME }}.apk", path: "${{ runner.temp }}/out/centi-*.apk", if-no-files-found: error }
      - uses: actions/upload-artifact@v4
        if: env.HAS_KEYSTORE == 'true'
        with: { name: "centi-mapping-${{ env.VERSION_NAME }}", path: app/build/outputs/mapping/release/mapping.txt }
      - name: Borrar keystore
        if: always() && env.HAS_KEYSTORE == 'true'
        run: rm -f "$RUNNER_TEMP/centi-release.p12"
```
- Sin firma, `cp app-release.apk` falla de forma visible (Gradle generaría `app-release-unsigned.apk`).
- Nunca `pull_request_target`.

**Repo público:**
- Nunca subir `*.p12`, `*.jks`, `*.keystore` (salvo debug), `keystore.properties`, `local.properties`, `google-services.json`, `.env`, APK/AAB.
- `.gitignore`: añadir `*.jks`, `*.p12`, `*.pfx`, `/keystore/*` + `!/keystore/debug.keystore`, `keystore.properties`, `*.apk`, `*.aab`, `.env`.
- Comprobar `git log --all -- '*.p12' '*.jks'` vacío.
- `debug.keystore` se mantiene (contraseña pública "android"; firma debug estable).

## 8. Tema

- Claro: primary `#6D28D9`, onPrimary `#FFFFFF`, primaryContainer `#EADDFF`, onPrimaryContainer `#25005A`, secondary `#625B71`, secondaryContainer `#E8DEF8`, tertiary `#7D5260`, background/surface `#FEF7FF`, onSurface `#1D1B20`, surfaceVariant `#E7E0EC`, outline `#79747E`.
- Oscuro: primary `#D2BBFF`, onPrimary `#3F008D`, primaryContainer `#5A13C4`, onPrimaryContainer `#EADDFF`, secondary `#CCC2DC`, secondaryContainer `#4A4458`, background/surface `#141218`, onSurface `#E6E0E9`.
- `CentiTheme(dynamicColor = false)`; se mantienen colores por tipo; `themes.xml` → `Theme.Centi`.

## 9. Bloques (CI en verde antes de seguir)

**Bloque A — renombrado, firma, tema**
1. Rama `claude/app-v2`. Este plan en `docs/PLAN-v2.md`. SVGs a `design/logo/`.
2. `git mv` de paquetes (main y test), sustituir `com.agendau`, renombrar clases y acciones.
3. `build.gradle.kts` (id, versionName 2.0, sufijo debug), `src/debug/res/values/strings.xml`, `rootProject.name`, `app_name = "Centi"`.
4. Tema morado; icono provisional `#3F51B5` → `#6D28D9`.
5. Firma por entorno, R8 + `proguard-rules.pro`, `printVersionName`, workflow nuevo, `.gitignore`.

**Bloque B — completar = borrar, Mazo, Todas, Calendario**
6. Datos sin `completed`, `complete`/`restore`/`deleteById`/`observeAll`/`getAll`, `centi.db` v1, notificación "Completar" → borrar, EditVM `notFound`, CalendarVM complete/restore.
7. `DeckOrder` + test; `DateFormats.relativeDue`/`shortDate` + test.
8. `TasksViewModel`, `TaskCompletion`, `TaskActionsSheet`, `TaskTile`, `AllTasksScreen`; NavHost con 3 pestañas; borrar `ui/list/*` y `EventCard`; Calendario con TaskTile + pulsación larga.
9. `DeckState`, `DeckCard`, `DeckScreen`.

**Bloque C — foto, OCR, sugerencias**
10. `ocr/OcrLine`, `Suggestions`, `SuggestionParser` + `SuggestionParserTest` (45 casos).
11. ML Kit, `abiFilters`, FileProvider, `file_paths.xml`, `<queries>`, `ImageLoader`, `TextRecognizerHelper` con `await` propio.
12. EditVM: estado `photo` (None/Reading/Done/Error), uri de cámara en SavedStateHandle, `suggestions`, limpieza de caché. UI `PhotoSuggestionsSection` + `SuggestionChipsRow`, iconos.

**Bloque D — logo (solo tras aprobación)**
13. Script `tools/logo/svg2vd.py` (stdlib `xml.etree`): elipse rotada → dos arcos `A rx,ry θ`; círculo → dos arcos; polilínea → `M…L…` con stroke round; `<path>` con Q se copia; `translate` → `<group>`; descartar `<rect>` de fondo. Escalar a la zona segura (radio ≤ 33·0,95 en viewport 108, centrado en 54,54). Salidas: `ic_launcher_foreground.xml` (desde b_dark), `ic_launcher_background = #6D28D9`, `mipmap-anydpi-v26/ic_launcher(_round).xml` con `<monochrome>`.
14. Monocromo e `ic_notification`: booleanas con shapely (venv en scratchpad): tinta → unión (trazos con `buffer(w/2, round)`), papel → diferencia; pathData `M…L…Z` con `fillType="evenOdd"`. Notificación simplificada: sin patas, separadores ~16 u, antenas ≥ 24 u, ojo como hueco. Vista previa con cairosvg antes del commit.
15. Verificar máscaras, iconos temáticos de Android 13+ y barra de estado.

**Bloque E (futuro) — recorrido con Centi:** flag `onboardingDone` en SharedPreferences; overlay `CoachMarks` en el NavHost con la mascota asomando por un lado y bocadillo; pasos anclados con `onGloballyPositioned` (FAB, carta superior, pestaña Todas, "Tomar foto"); relanzable desde Ajustes.

**Riesgos:** conflicto arrastre/pulsación larga (orden de `pointerInput` + flag); R8 (`missing_rules.txt` o desactivar); cámara en MIUI (SavedStateHandle + longitud del archivo); `HapticFeedbackType.Confirm` (alternativa `LongPress`).

## 10. Añadidos (petición del usuario)

**Campo "Valor" (bloque B).** `Event` gana `valueKind: ValueKind` (NONE, PERCENT, POINTS), `value: Double?` y `valueOf: String` (sobre qué; puede ir vacío), sin migración (esquema v1 limpio). La edición tiene una sección "Valor" con selector (Ninguno / % de la nota / Puntos), campo numérico (coma o punto) y campo "De". Se muestra como "15 % · nota de EVC" o "8 pts · Examen parcial" en DeckCard, TaskTile y la hoja de acciones.

**PDF además de fotos (bloque C).** Tercer botón "Elegir PDF" (`OpenDocument` con `application/pdf`). `PdfRenderer` renderiza las 3 primeras páginas a ~2000 px sobre fondo blanco; ML Kit lee cada una y se concatenan las líneas en orden. La miniatura es la página 1.

**Parser ampliado (bloque C).**
- Materia en mayúsculas se convierte a tipo frase ("Tecnología de los materiales").
- Semanas: `\bsemana\s+(\d{1,2})\b` → `Suggestions.weeks` (máx. 3). Ajuste "Inicio del ciclo (lunes de la semana 1)" en SharedPreferences (pantalla Permisos renombrada a "Ajustes"). Con él, `weekToDate(cycleStart, week)` (viernes de esa semana) genera un chip "Sem. 7 · vie 2 oct"; sin él, un chip "Sem. 7 — configura el inicio del ciclo" abre Ajustes.
- Valores: `Suggestions.values: List<ValueSuggestion(kind, value, of)>` (máx. 3): porcentajes ("5% de la nota de EVC" → PERCENT 5, of "nota de EVC") y puntos ("8 p.", "2,5 puntos").
- Títulos: "periodo" y encabezados numerados de una palabra ("3. Evaluación") nunca son título. Las viñetas con semana/fecha/% se proponen como entregables sin la parte de fecha ("Avance (exposición corta)", "Entrega final"). Orden: título principal, entregables, resto.
- Tipo: "entrega" antes de "final" evita que "Entrega final" puntúe como examen.
