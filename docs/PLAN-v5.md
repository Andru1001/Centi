# Plan v5 — Centi

Rama `claude/app-v5`. Fuente de verdad: `docs/REQ-v5.md` (si este plan lo contradice, gana el REQ). v4 está descrita en `docs/PLAN-v4.md`.
Base de código: `app/src/main/java/io/github/andru1001/centi/` (abreviado `centi/`). Tests JVM: `app/src/test/java/io/github/andru1001/centi/`.

Cómo trabajar (igual que en v4):
- Dos bloques: **I1** (arreglos rápidos, sin cambiar la base de datos) e **I2** (partes con nota + migración 3→4). Cada bloque en pasos; push cada 2 o 3 pasos; **CI en verde antes de empezar I2**.
- No hay Android SDK en local. Lo marcado `[puro]` se compila y prueba antes del push con kotlinc (Apéndice A). Un archivo `[puro]` no importa `android.*`, `androidx.*`, `R` ni entidades Room.
- **Sin comentarios en el código** (CLAUDE.md): ni `//`, ni `/* */`, ni KDoc, ni `<!-- -->`, ni `#` en YAML. Los bloques de código de este plan ya vienen sin comentarios; las explicaciones van fuera del código.
- Sin librerías nuevas, sin `fallbackToDestructiveMigration`. La app no usa las palabras "mazo", "carta(s)" ni "pata(s)" (`NoForbiddenWordsTest` revisa `strings.xml` y los literales Kotlin).
- No copiar al repo las capturas de los betatesters.

---

## 1. Decisiones clave

| Tema | Decisión | Por qué |
|---|---|---|
| Emparejar sílabo ↔ curso | Nueva función pura `CourseLookup.forSyllabus` (código → nombre exacto → difuso con `CourseMatcher` **en ambas direcciones** contra `name`, `scheduleName` y `shortName`), umbral **0,75**, empate → nada. La revisión del sílabo tiene un selector "Guardar en" (Nuevo curso / cualquier curso del ciclo) con el candidato preseleccionado. | `CourseMatcher.score(abreviatura, nombreCompleto)` ya da 1,0 para "Tec. de materiales" ↔ "Tecnología de los materiales"; solo faltaba usarlo en este sentido. 0,75 deja pasar "Fund. plan. urbano" (0,85) y "Dinámica" ↔ "Dinámica estructural" (0,85) y rechaza "Física" ↔ "Física II" (0,70). Validado con kotlinc (§4.1). |
| Curso existente al importar sílabo | Toma el **nombre del sílabo**, código del sílabo si viene, créditos del sílabo si vienen, conserva `scheduleName`, horario, color e id. | REQ §1. |
| Unir cursos | Pura `CourseMerge.merge(keep, other)`; repositorio mueve tareas, clases (sin duplicar) y adjuntos en una transacción y borra el sobrante; después recalcula fechas estimadas del curso que queda (y con ello los recordatorios). Se conserva el curso cuyo detalle está abierto. | Arregla los duplicados que ya tienen los betatesters. |
| Notas al instante | El ViewModel del detalle guarda **anulaciones en memoria** (peso/nota por evento) que se aplican antes de calcular; el guardado en Room va con debounce de 400 ms por campo y se vacía al salir (ON_STOP, `onCleared` con `applicationScope`, y antes de abrir Editar). El campo de texto ya no se reinicia con el valor de la base mientras tiene el foco. | Sin escribir en Room ni reprogramar alarmas en cada pulsación, y sin que "15," se convierta en "15" mientras se escribe. |
| Centi recortado | El dibujo se hace en una capa más grande que el hueco de layout: márgenes en unidades del lienzo `PAD_LEFT 32, PAD_TOP 64, PAD_RIGHT 16, PAD_BOTTOM 16`. El tamaño que ocupa en el layout y el tamaño visual en reposo no cambian. | La capa `Offscreen` recorta a sus límites; el símbolo de enojo llega a x = −15,8 y el salto de ¡hecha! a y = −41,6 (§2.3). |
| Modelo de partes | Tabla `grade_parts` (id, eventId con **FK CASCADE**, position, name, weight, score) + columna `events.partsMode` (`NONE`/`PERCENT`/`POINTS`). `weight` = % de la actividad o puntos máximos; `score` = nota 0–20 o puntos obtenidos. | Un solo esquema para los dos modos; el modo vive en el evento (REQ §5). |
| Nota de una actividad con partes | Se calcula con `PartsMath` (puro). `events.grade` guarda la nota **final** (2 decimales) solo cuando todas las partes tienen nota; si no, `null`. Para Notas, cada actividad con partes se convierte en 1–2 `Eval`: la fracción con nota (con la nota parcial) y la fracción pendiente (sin nota). `GradeMath` no cambia. | "necesitas X" y "% evaluado" salen bien con partes pendientes y todo lo que ya usa `grade` (tarjetas, "Hecha · nota X", deshacer) sigue funcionando. |
| Sumas que no dan 100 / 20 | Se avisa y se **normaliza** por el total real: fracción evaluada = Σpeso con nota / Σpeso; nota parcial por % = Σ(nota·%)/Σ% con nota; por puntos = Σobtenidos·20/Σmáx con nota. Con sumas correctas coincide exactamente con las fórmulas del REQ. | Si no, una actividad "completa" con partes que suman 90 % quedaría 10 % pendiente para siempre. |
| `ValueKind.POINTS` | Se **elimina** del enum. La migración convierte todas las filas `POINTS` a `NONE` antes de que Room lea nada; el test de migración lo comprueba. | REQ §4 quita "Puntos"; menos ramas muertas. |
| "De" | Desplegable con "de la nota total" (por defecto) y "Otro… (escribir)". Se guarda en `valueOf` normalizado con `ValueOf.normalize` (puro): vacío, "de la nota", "nota" → `"de la nota total"`; "nota de EVC" → "de la nota de EVC". | REQ §4–5. El "De" es informativo: el cálculo sigue tratando el peso como % de la nota total, igual que v4. |
| Rúbrica → partes | Las sugerencias "Póster 8 p." bajo un entregable pasan a ser **partes por puntos** (chip "Usar como partes"); dejan de sugerirse como pasos y de sugerirse como valor "8p". `SubtaskSuggestion` → `PartSuggestion`, `Suggestions.subtasks` → `Suggestions.parts`. | REQ §4. |
| Formato de la nota de una actividad con partes | `GradeMath.format1` (una decimal: "15,7", "17,5") en el resumen y en la fila de Notas, como la maqueta; el valor guardado y los tests usan `round2` (15,67). El "% evaluado" del curso pasa a `format1` (antes `ValueFormats.number`, que con fracciones imprimiría "8,333333"). | Maqueta aprobada + REQ. |
| Versión | `versionName = "5.0.$versionCode"`. | |

---

## 2. Causas raíz

### 2.1 El sílabo no se unió con el curso del horario
1. `ImportScheduleViewModel.save` crea el curso con `name = CourseNames.prettify("TEC. DE MATERIALES") = "Tec. de materiales"`, `code = ""`, `credits = 3`, `scheduleName = "TEC. DE MATERIALES"`.
2. `ImportSyllabusViewModel.build` llama a `CourseRepository.findMatch(cycleId, name, code)`, que solo acepta `code` igual (el del horario está vacío) o `CourseNames.key(name)` idéntico (`"tec. de materiales"` ≠ `"tecnologia de los materiales"`). Devuelve `null` → la revisión muestra "Nuevo curso" → `create()` inserta "Tecnología de los materiales" (4 cr). El emparejamiento difuso `CourseMatcher` existía pero solo se usaba en la dirección horario → curso.
3. Aunque hubiera emparejado, `create()` con curso existente no cambiaba el nombre (se quedaba el recortado) ni tomaba los créditos del sílabo.
4. El usuario no tenía forma de elegir a mano un curso existente en la revisión.
5. Mismo defecto en `EditEventViewModel.suggestCourse` (foto de rúbrica con "Curso: Tecnología de los materiales" → crea otro curso si el existente se llama "Tec. de materiales").

### 2.2 Las notas no se actualizan hasta cerrar el teclado
`InlineNumberField` (en `CourseDetailScreen.kt`) guarda el texto en estado local y solo llama a `onCommit` con "Listo" del teclado o al perder el foco; el resumen se calcula desde el `Flow` de Room, así que nada cambia hasta ese momento. Guardar en cada pulsación no basta: `remember(initial)` reinicia el texto cuando cambia el valor de la base ("15," → se guarda 15 → el campo vuelve a "15"; "14.50" → "14,5"), y cada escritura de peso pasa por `EventRepository.save`, que reprograma alarmas.

### 2.3 Centi enojado se corta
`AnimatedCenti` dibuja en un `Spacer` de `width × width·400/520` con `graphicsLayer(compositingStrategy = Offscreen)`. La capa offscreen tiene exactamente los límites del nodo y recorta todo lo que sale (hace falta `Offscreen` para el `BlendMode.Clear` del parpadeo y la ceja). Extensión real del dibujo en unidades del lienzo 520×400 (script que replica las transformaciones de `drawCenti`, muestreando t):

| Modo | x mín | x máx | y mín | y máx |
|---|---|---|---|---|
| IDLE | 6,9 | 493,1 | 10,9 | 390,9 |
| WALK | 3,6 | 494,1 | 7,7 | 392,7 |
| HAPPY | **−15,5** | 494,7 | **−41,6** | 390,0 |
| ANGRY | **−15,8** | 501,0 | 15,0 | 386,6 |

El símbolo de enojo está centrado en `(EYE_X − 70, EYE_Y − 175) = (26,4; 130,2)`: anillo de radio 18 + arcos de radio 16 + medio trazo 4,5 → llega a x = −6,8 en reposo y a −15,8 con la sacudida (`dx = ±9`): es el corte de la captura. En ¡hecha! el salto de −55 sube la cola a y = −41,6 y la estrella izquierda llega a x = −15,5: también se recortan (nadie lo reportó aún).

---

## 3. Build, CI y versión

- `app/build.gradle.kts`: `versionName = "5.0.$versionCode"` (paso I1.1). Sin dependencias nuevas.
- `.github/workflows/android.yml` (paso I2.1): en "Esquema Room (revisión)" cambiar `3.json` por `4.json`:
  `run: cat app/schemas/io.github.andru1001.centi.data.AppDatabase/4.json || true`.
- KSP genera `4.json` en CI antes de los tests, así que `Migration3To4Test.schemaMatchesExported4Json` lo encuentra ya en el primer push. Tras el primer CI verde con la migración, descargar el artefacto `room-schemas-<n>` (o copiar del log) y commitear `app/schemas/io.github.andru1001.centi.data.AppDatabase/4.json`, como en v4.
- `proguard-rules.pro`: sin cambios (`-keep enum io.github.andru1001.centi.data.**` cubre `PartsMode`).

---

## 4. I1 — Arreglos rápidos (sin migración)

### 4.1 `CourseRef` y `CourseLookup` `[puro]`

`centi/data/CourseRef.kt`:
```kotlin
package io.github.andru1001.centi.data

data class CourseRef(
    val id: Long,
    val name: String,
    val shortName: String = "",
    val code: String = "",
    val credits: Int = 3,
    val scheduleName: String = "",
)
```
En `centi/data/Course.kt` (Android) añadir: `fun Course.ref(): CourseRef = CourseRef(id, name, shortName, code, credits, scheduleName)`.

`centi/schedule/CourseLookup.kt` (probado con kotlinc):
```kotlin
package io.github.andru1001.centi.schedule

import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.CourseRef

object CourseLookup {
    const val SYLLABUS_MIN = 0.75

    fun similarity(a: String, b: String): Double? =
        listOfNotNull(CourseMatcher.score(a, b), CourseMatcher.score(b, a)).maxOrNull()

    fun forSyllabus(name: String, code: String, courses: List<CourseRef>): Long? {
        val c = code.trim()
        if (c.isNotEmpty()) courses.firstOrNull { it.code.trim() == c }?.let { return it.id }
        if (name.isBlank()) return null
        val key = CourseNames.key(name)
        courses.firstOrNull { CourseNames.key(it.name) == key }?.let { return it.id }
        val scored = courses
            .filter { c.isEmpty() || it.code.isBlank() }
            .mapNotNull { course ->
                listOf(course.name, course.scheduleName, course.shortName)
                    .filter { it.isNotBlank() }
                    .mapNotNull { similarity(it, name) }
                    .maxOrNull()
                    ?.let { course.id to it }
            }
            .filter { it.second >= SYLLABUS_MIN }
            .sortedByDescending { it.second }
        if (scored.isEmpty()) return null
        if (scored.size > 1 && scored[0].second - scored[1].second < 0.01) return null
        return scored[0].first
    }

    fun forSchedule(rawName: String, courses: List<CourseRef>): Long? {
        val key = CourseMatcher.key(rawName)
        if (key.isEmpty()) return null
        courses.firstOrNull { it.scheduleName.isNotEmpty() && CourseMatcher.key(it.scheduleName) == key }
            ?.let { return it.id }
        return CourseMatcher.best(rawName, courses.map { it.id to it.name })
    }
}
```
Notas: un curso existente con código distinto del sílabo nunca entra en el difuso. `forSchedule` reproduce exactamente la lógica en línea de `ImportScheduleViewModel.prepare` (alias por `scheduleName`, luego `best` por nombre).

**`schedule/CourseLookupTest`** `[puro]` (cursos de prueba como en `CourseMatcherTest`; `ref(id, name, sched = "")`):
- `syllabusFindsScheduleCourse`: cursos `1 "Tec. de materiales" (sched "TEC. DE MATERIALES")`, `2 "Program. digital"`, `3 "Inst. en edificacion"` → `forSyllabus("Tecnología de los materiales", "", c) == 1`, `"Programación digital" → 2`, `"Instalaciones en edificaciones" → 3`.
- `syllabusByCode`: curso `CourseRef(9, "Otro nombre", code = "123456")` → `forSyllabus("Lo que sea", "123456", c) == 9`.
- `differentCodeExcluded`: `CourseRef(1, "Tec. de materiales", code = "999")` → `forSyllabus("Tecnología de los materiales", "123", c) == null`.
- `exactName`: `"Cálculo II"` ↔ `" cálculo ii "` → id.
- `romanNumerals`: curso `"Mec. de suelos II"` → `"Mecánica de suelos II"` empareja, `"Mecánica de suelos I"` → `null`.
- `threshold`: curso `"Física"` + sílabo `"Física II"` → `null` (0,70); curso `"Dinámica"` + `"Dinámica estructural"` → id (0,85); curso `"Fund. plan. urbano"` + `"Fundamentos del Planeamiento Urbano y Regional"` → id.
- `ambiguous`: cursos `"Tec. de materiales"` y `"Tec. materiales"` → `null`.
- `blankOrEmpty`: nombre en blanco y código vacío → `null`; lista vacía → `null`.
- `scheduleMatchesFullName` (REQ: simétrico): curso `1 "Tecnología de los materiales"` → `forSchedule("TEC. DE MATERIALES", c) == 1` y `forSchedule("TEC.DEMATERIALES", c) == 1`.
- `scheduleAlias`: `CourseRef(5, "Lo que sea", scheduleName = "TEC.DE MATERIALES")` → `forSchedule("TEC. DE MATERIALES", c) == 5`.
- `scheduleEmptyKey`: `forSchedule("··", c) == null`.

### 4.2 Importar sílabo

`ui/importer/ImportSyllabusViewModel.kt`:
- `ImportUi`: añadir `courses: List<Course> = emptyList()` y `suggestedCourseId: Long? = null`. `existingCourseId` pasa a significar "curso destino elegido" (null = nuevo).
- `build(p, cycles, cycle, usedOcr, choice: TargetChoice = TargetChoice.Auto)` con `private sealed interface TargetChoice { data object Auto : TargetChoice; data class Pick(val id: Long?) : TargetChoice }`:
  - `courses = courseRepository.getCourses(cycle.id)`, `suggested = CourseLookup.forSyllabus(name, code, courses.map { it.ref() })`, `targetId = if Auto suggested else choice.id`, `existing = courses.firstOrNull { it.id == targetId }`. El resto (sesiones para fechas, duplicados) igual que ahora a partir de `existing`.
  - Prefijado: `courseName = name.ifBlank { existing?.name.orEmpty() }` (nombre del sílabo aunque el destino sea existente); `shortName = existing?.let { CourseMerge.shortNameAfterRename(it.name, it.shortName, name.ifBlank { it.name }) } ?: CourseNames.shortName(name)`; `credits = p.credits ?: existing?.credits ?: 3`; `colorIndex = existing?.colorIndex ?: nextColor(...)`; `existingCourseId = existing?.id`; `courses`, `suggestedCourseId = suggested`.
- `fun selectTarget(id: Long?)`: relanza `build(parsed, st.cycles, st.cycle, st.usedOcr, TargetChoice.Pick(id))`. `selectCycle` sigue con `Auto`.
- `create()`, rama existente: `old.copy(name = st.courseName.trim().ifBlank { old.name }, shortName = st.shortName.ifBlank { old.shortName }, code = st.code.ifBlank { old.code }, credits = st.credits, colorIndex = st.colorIndex)`. `scheduleName`, horario e id se conservan por el `copy`.
- Borrar `CourseRepository.findMatch` (ya no lo usa nadie).

`ui/importer/ImportSyllabusScreen.kt`, `CourseCard`:
- El nombre es siempre un `OutlinedTextField` editable (también con curso existente).
- Debajo, en lugar del texto fijo "Nuevo curso · …" / "Curso existente": `ExposedDropdownMenuBox` (mismo patrón que el selector de curso de `EditEventScreen`, `MenuAnchorType.PrimaryNotEditable`) con etiqueta **"Guardar en"**; valor mostrado "Nuevo curso" o el nombre del curso destino. Opciones: "Nuevo curso" y cada curso de `ui.courses` (el sugerido primero y con el texto "%1$s (sugerido)"). Al elegir → `actions.onTarget(id)` → `viewModel.selectTarget(id)`.
- Texto de ayuda bajo el selector: nuevo → "Nuevo curso · color asignado automáticamente"; existente → "Toma el nombre, código y créditos del sílabo y conserva su horario."
- `ImportActions` gana `onTarget: (Long?) -> Unit`. Actualizar la preview.

### 4.3 Horario y foto
- `ui/schedule/ImportScheduleViewModel.prepare`: sustituir el cálculo en línea de `alias`/`matched` por `CourseLookup.forSchedule(g.rawName, courses.map { it.ref() })` (si `g.key` está vacío sigue siendo `Skip`).
- `ui/edit/EditEventViewModel.suggestCourse(name)`: `val pool = courses.value.filter { currentCycle.value == null || it.cycleId == currentCycle.value?.id }`; `CourseLookup.forSyllabus(name, "", pool.map { it.ref() })` → `setCourse(id)`; si `null`, como ahora (`newCourseName`).

### 4.4 Unir con otro curso

`centi/data/CourseMerge.kt` `[puro]`:
```kotlin
package io.github.andru1001.centi.data

data class MergedCourse(
    val name: String,
    val shortName: String,
    val code: String,
    val credits: Int,
    val scheduleName: String,
)

object CourseMerge {
    fun merge(keep: CourseRef, other: CourseRef): MergedCourse {
        val source = if (other.name.trim().length > keep.name.trim().length) other else keep
        val name = source.name.trim()
        return MergedCourse(
            name = name,
            shortName = source.shortName.ifBlank { CourseNames.shortName(name) },
            code = keep.code.ifBlank { other.code },
            credits = if (keep.code.isBlank() && other.code.isNotBlank()) other.credits else keep.credits,
            scheduleName = keep.scheduleName.ifBlank { other.scheduleName },
        )
    }

    fun shortNameAfterRename(oldName: String, oldShort: String, newName: String): String =
        if (oldShort.isBlank() || oldShort == CourseNames.shortName(oldName)) CourseNames.shortName(newName) else oldShort
}
```
(Los créditos vienen del curso que tiene código, que es el que salió del sílabo; los del horario son el 3 por defecto.)

**`data/CourseMergeTest`** `[puro]`:
- `scheduleIntoSyllabus`: keep `CourseRef(1, "Tec. de materiales", "Tec. de materiales", "", 3, "TEC. DE MATERIALES")`, other `CourseRef(2, "Tecnología de los materiales", "Tec. materiales", "123456", 4, "")` → `MergedCourse("Tecnología de los materiales", "Tec. materiales", "123456", 4, "TEC. DE MATERIALES")`.
- `symmetric`: con keep/other intercambiados → mismo resultado.
- `bothWithoutCode`: créditos de keep. `bothWithCode`: código y créditos de keep.
- `sameLengthKeepsKeepName`.
- `blankShortName`: shortName vacío en el curso fuente → `CourseNames.shortName(name)`.
- `shortNameAfterRename`: `("Tec. de materiales", "Tec. de materiales", "Tecnología de los materiales") == "Tec. materiales"`; con shortName personalizado `"Materiales"` → `"Materiales"`.

DAO (Android):
- `EventDao`: `@Query("UPDATE events SET courseId = :to WHERE courseId = :from") suspend fun moveCourse(from: Long, to: Long)`.
- `ClassSessionDao`:
  - `@Query("DELETE FROM class_sessions WHERE courseId = :from AND EXISTS (SELECT 1 FROM class_sessions AS k WHERE k.courseId = :to AND k.dayOfWeek = class_sessions.dayOfWeek AND k.startMinute = class_sessions.startMinute AND k.endMinute = class_sessions.endMinute)") suspend fun deleteDuplicates(from: Long, to: Long)`
  - `@Query("UPDATE class_sessions SET courseId = :to WHERE courseId = :from") suspend fun moveCourse(from: Long, to: Long)`
- `AttachmentDao`: `@Query("UPDATE attachments SET courseId = :to WHERE courseId = :from") suspend fun moveCourse(from: Long, to: Long)`. (Si ambos tenían sílabo quedan los dos adjuntos; el detalle muestra el último, como hoy.)

`CourseRepository.mergeCourses(keepId: Long, otherId: Long): Course?` en `db.withTransaction { … }` (dentro de la lambda usar `return@withTransaction null`, no `return`): leer ambos; si alguno no existe, son el mismo o `cycleId` distinto → `null`. `m = CourseMerge.merge(keep.ref(), other.ref())`; `eventDao.moveCourse(otherId, keepId)`; `sessionDao.deleteDuplicates(otherId, keepId)`; `sessionDao.moveCourse(otherId, keepId)`; `attachmentDao.moveCourse(otherId, keepId)`; `courseDao.delete(other)`; `val updated = keep.copy(name = m.name, shortName = m.shortName, code = m.code, credits = m.credits, scheduleName = m.scheduleName)`; `courseDao.update(updated)`; devolver `updated`.

`CourseDetailViewModel.merge(otherId: Long, onDone: (Int) -> Unit)`: `courseRepository.mergeCourses(courseId, otherId)`; luego, con el ciclo del curso, `sessions = courseRepository.getSessions(courseId)` y `targets = eventRepository.getEstimatedPending(courseId).filter { it.week != null && it.week in 1..cycle.weeks }`, `changes = EstimatedDates.recompute(cycle.startEpochDay, sessions.map { SessionSlot(it.dayOfWeek, it.startMinute) }, targets.map { EstimateTarget(it.id, it.week!!, it.dateRule, it.dueDateEpochDay, it.dueMinuteOfDay) })`, `n = eventRepository.applyDateChanges(changes)` (reprograma recordatorios) y `onDone(n)`. `CourseDetailUi` gana `siblings: List<Pair<Course, Int>>` (cursos del mismo ciclo distintos del actual, con su número de tareas).

`CourseDetailScreen`: en la barra, `Editar` + icono `MoreVert` con menú: "Unir con otro curso" (deshabilitado si `siblings` está vacío) y "Borrar curso". "Unir…" abre un `AlertDialog` con la lista de `siblings` (radio + nombre + "N tareas"); al elegir y pulsar "Unir" se pide confirmación: título "¿Unir cursos?", texto "Las tareas, clases y archivos de «%1$s» pasan a este curso y «%1$s» se borra. Se queda el nombre más completo.", botones "Unir" / "Cancelar". Al terminar, snackbar "Cursos unidos" y, si `n > 0`, `"Cursos unidos · " + updatedMessage(n)`.

### 4.5 Notas al instante (detalle del curso)

`academic/GradeInput.kt` `[puro]`: mover aquí `parseWeight` (hoy función suelta en `CourseDetailScreen.kt`) como `GradeInput.parseWeight(text: String): Double?` (coma o punto; `0 < v ≤ 100`; finito). Tests en `GradeInputTest`: `"25" → 25.0`, `"12,5" → 12.5`, `"0"`, `"101"`, `""`, `"abc"` → `null`.

`ui/grades/CourseDetailViewModel.kt` — reorganizar en tres flujos:
```kotlin
private data class Snapshot(
    val courses: List<Course>,
    val cycles: List<Cycle>,
    val events: List<Event>,
    val attachments: List<Attachment>,
    val sessions: List<ClassSession>,
)

private data class Live(
    val weights: Map<Long, Double> = emptyMap(),
    val grades: Map<Long, Double?> = emptyMap(),
) {
    fun applyTo(e: Event): Event {
        val w = weights[e.id]
        val hasGrade = grades.containsKey(e.id)
        if (w == null && !hasGrade) return e
        return e.copy(value = w ?: e.value, grade = if (hasGrade) grades[e.id] else e.grade)
    }
}

private data class Sim(val on: Boolean = false, val texts: Map<Long, String> = emptyMap())
```
- `snapshot = combine(observeAllCourses(), observeCycles(), eventRepository.observeAll(), observeCourseAttachments(courseId), observeSessions(courseId)) { … Snapshot(…) }`.
- `ui = combine(snapshot, live, sim) { s, l, m -> buildUi(s, s.events.map(l::applyTo), m) }.stateIn(…)`. `buildUi` contiene lo que hoy hacen `base` y la parte de simulación (evaluaciones, `gradesOf`, línea, aviso de pesos, `otherFinals`, `siblings`, recompute, simulación) usando **los eventos ya con las anulaciones**, así que nota del curso, "necesitas X", aviso "Los pesos suman…" y promedio simulado cambian en cada pulsación.
- Constructor: añadir `private val appScope: CoroutineScope` (en el `factory`: `container.applicationScope`).
- Escritura diferida:
```kotlin
private val jobs = HashMap<String, Job>()
private val pending = LinkedHashMap<String, suspend () -> Unit>()

private fun schedule(key: String, delayMs: Long, action: suspend () -> Unit) {
    pending[key] = action
    jobs.remove(key)?.cancel()
    jobs[key] = viewModelScope.launch {
        delay(delayMs)
        pending.remove(key)?.invoke()
    }
}

private fun takePending(): List<suspend () -> Unit> {
    jobs.values.forEach { it.cancel() }
    jobs.clear()
    val list = pending.values.toList()
    pending.clear()
    return list
}

fun typeWeight(id: Long, text: String) {
    val v = GradeInput.parseWeight(text) ?: return
    live.update { it.copy(weights = it.weights + (id to v)) }
    schedule("w$id", LIVE_SAVE_MS) { eventRepository.getById(id)?.let { eventRepository.save(it.copy(value = v)) } }
}

fun typeGrade(id: Long, text: String) {
    if (text.isBlank()) return
    val g = GradeInput.parse(text) ?: return
    live.update { it.copy(grades = it.grades + (id to g)) }
    schedule("g$id", LIVE_SAVE_MS) { eventRepository.setGrade(id, g) }
}

fun clearGrade(id: Long) {
    live.update { it.copy(grades = it.grades + (id to null)) }
    schedule("g$id", 0L) { eventRepository.setGrade(id, null) }
}

fun flushPending(then: () -> Unit = {}) {
    val list = takePending()
    viewModelScope.launch {
        list.forEach { it() }
        then()
    }
}

fun dropLive() { if (pending.isEmpty()) live.value = Live() }

override fun onCleared() {
    val list = takePending()
    if (list.isNotEmpty()) appScope.launch { list.forEach { it() } }
}

companion object { const val LIVE_SAVE_MS = 400L }
```
- Borrar `setWeight(event, …)` y `setGrade(event, …)`.

`CourseDetailScreen.kt`:
- `LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.flushPending() }` y `LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.dropLive() }` (al volver de Editar manda la base).
- `onOpen` de cada fila: `viewModel.flushPending { onEditEvent(event.id) }` (Editar carga la base ya escrita).
- Sustituir `InlineNumberField` por `LiveNumberField`:
```kotlin
@Composable
private fun LiveNumberField(
    fieldKey: String,
    initial: String,
    suffix: String?,
    placeholder: String?,
    allowBlank: Boolean,
    isValid: (String) -> Boolean,
    onType: (String) -> Unit,
    onCommit: (String) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable(fieldKey) { mutableStateOf(initial) }
    var focused by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    LaunchedEffect(initial) { if (!focused) { text = initial; error = false } }
    fun commit() {
        when {
            text.isBlank() && allowBlank -> onCommit(text)
            text.isNotBlank() && isValid(text) -> onCommit(text)
            else -> text = initial
        }
        error = false
    }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            error = it.isNotBlank() && !isValid(it)
            onType(it)
        },
        isError = error,
        singleLine = true,
        suffix = suffix?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        textStyle = MaterialTheme.typography.bodyMedium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = modifier
            .width(84.dp)
            .semantics { contentDescription = description }
            .onFocusChanged {
                if (focused && !it.isFocused) commit()
                focused = it.isFocused
            },
    )
}
```
  - Peso: `fieldKey = "w${event.id}"`, `allowBlank = false` (un peso vacío o inválido al salir vuelve al valor anterior), `initial = ValueFormats.number(event.value ?: 0.0)`, `isValid = { GradeInput.parseWeight(it) != null }`, `onType = { viewModel.typeWeight(event.id, it) }`, `onCommit = { viewModel.typeWeight(event.id, it) }`.
  - Nota: `fieldKey = "g${event.id}"`, `allowBlank = true`, `initial = event.grade?.let { ValueFormats.number(it) } ?: ""`, `isValid = { GradeInput.parse(it) != null }`, `onType = { viewModel.typeGrade(event.id, it) }`, `onCommit = { t -> if (t.isBlank()) viewModel.clearGrade(event.id) else viewModel.typeGrade(event.id, t) }`.
  - `initial` llega del evento con anulaciones: mientras el campo tiene foco se ignora; sin foco se sincroniza (p. ej. al volver de Editar con otra nota).
  - "Listo" del teclado solo quita el foco; el `commit` lo hace `onFocusChanged`, así no se confirma dos veces.
- El simulador ya se actualiza en cada pulsación (`setSim`); conservarlo, ahora dentro de `Sim`.

### 4.6 Centi sin recorte

`centi/CentiMotion.kt` `[puro]`, añadir constantes (y usarlas en `drawCenti` en lugar de los literales actuales):
```kotlin
const val PAD_LEFT = 32f
const val PAD_TOP = 64f
const val PAD_RIGHT = 16f
const val PAD_BOTTOM = 16f
const val MARK_DX = -70f
const val MARK_DY = -175f
const val MARK_RING = 18f
const val MARK_ARC = 16f
const val MARK_STROKE = 9f
const val STAR1_DX = -90f
const val STAR1_DY = -120f
const val STAR1_R = 22f
const val STAR2_DX = 40f
const val STAR2_DY = -150f
const val STAR2_R = 16f
```
(`CentiRig.kt` es generado por `gen_centi_kotlin.py`; no tocarlo.)

`centi/AnimatedCenti.kt`, el `Spacer` queda:
```kotlin
Spacer(
    modifier
        .size(width, height)
        .clearAndSetSemantics { }
        .layout { measurable, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val k = w / CentiRig.WIDTH
            val padL = (CentiMotion.PAD_LEFT * k).roundToInt()
            val padT = (CentiMotion.PAD_TOP * k).roundToInt()
            val padR = (CentiMotion.PAD_RIGHT * k).roundToInt()
            val padB = (CentiMotion.PAD_BOTTOM * k).roundToInt()
            val placeable = measurable.measure(Constraints.fixed(w + padL + padR, h + padT + padB))
            layout(w, h) { placeable.place(-padL, -padT) }
        }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val tint = ColorFilter.tint(color, BlendMode.SrcIn)
            val scratch = CentiScratch()
            val pose = CentiPose()
            onDrawBehind {
                controller.computePose(controller.frameNanos.longValue, baseMode, reduceMotion, pose)
                val s = size.width / (CentiRig.WIDTH + CentiMotion.PAD_LEFT + CentiMotion.PAD_RIGHT)
                withTransform({
                    translate(CentiMotion.PAD_LEFT * s, CentiMotion.PAD_TOP * s)
                    scale(s, s, Offset.Zero)
                }) {
                    drawCenti(sprites, tint, color, pose, scratch)
                }
            }
        },
)
```
- El `modifier` del llamador (p. ej. `combinedClickable` del easter egg) sigue aplicándose al hueco `width × height`: el área táctil no cambia. El layout reporta el mismo tamaño, así que nada se mueve en pantalla y Centi en reposo se ve igual (±0,5 px de redondeo).
- Revisado dónde se usa: cabecera de Notas (112 dp, dentro de `Card` con 20 dp de padding: desborde ≤ 14 dp arriba), Inicio vacío (176 dp, sin recorte de padres), fila inferior de Inicio (84 dp en `Row` de 96 dp), `GradeDialog` (64 dp, padding del diálogo 24 dp), `StepsSection` (48 dp en `Surface` con 12 dp de padding: desborde 5,9 dp), importadores (160 y 64 dp). En todos el desborde cabe en el padding del contenedor que recorta.

**`centi/CentiBoundsTest`** `[puro]`: helper de test que replica `drawCenti`: para cada pieza, las 4 esquinas `(left, top)…(left+width, top+height)` → si no es SEG, rotar `-appendageAngle` alrededor de `(attachX, attachY)` → rotar `-ang[seg]` alrededor del pivote de su segmento → sumar `(dx[seg], dy[seg])`; rotación con `x' = cx + (x−cx)cosθ − (y−cy)sinθ`, `y' = cy + (x−cx)sinθ + (y−cy)cosθ`, θ en radianes del ángulo pasado a `rotate`. Si `pose.angry`: los 4 centros `(EYE_X + MARK_DX + MARK_RING·cos a, EYE_Y + MARK_DY + MARK_RING·sin a)` con a = 45°, 135°, 225°, 315°, ± `(MARK_ARC + MARK_STROKE/2)`, transformados con la cabeza. Si `stars > 0`: `CentiMotion.eyeCenter` + `(STAR?_DX, STAR?_DY)` ± `STAR?_R·stars`.
- `allModesFitPaddedCanvas`: para los 4 modos y t = i/1000 (i = 0..1000): todo dentro de `[−PAD_LEFT + 4, WIDTH + PAD_RIGHT − 4] × [−PAD_TOP + 4, HEIGHT + PAD_BOTTOM − 4]`.
- `withoutPadsItWouldClip`: el mínimo x de ANGRY es < 0 y el mínimo y de HAPPY es < 0 (documenta por qué existen los márgenes).
- `restPoseInsideOriginalCanvas`: `CentiPose()` en reposo (todo 0) cabe en `[0, 520] × [0, 400]`.

### 4.7 Textos (I1)
`res/values/strings.xml`: `field_value_number` "Cantidad" → **"Peso"**; `field_notes` "Notas" → **"Descripción"** (solo se usa en Editar tarea; la pestaña "Notas" no cambia). Nuevos de I1 en §6.

---

## 5. I2 — Partes con nota

### 5.1 Enums y entidades
- `data/PartsMode.kt` `[puro]`: `enum class PartsMode { NONE, PERCENT, POINTS }`.
- `data/ValueKind.kt`: `enum class ValueKind { NONE, PERCENT }` (ver §5.12 para los sitios que usaban `POINTS`).
- `data/Event.kt`: añadir al final `@ColumnInfo(defaultValue = "'NONE'") val partsMode: PartsMode = PartsMode.NONE,`.
- `data/GradePart.kt`:
```kotlin
@Entity(
    tableName = "grade_parts",
    foreignKeys = [
        ForeignKey(entity = Event::class, parentColumns = ["id"], childColumns = ["eventId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("eventId")],
)
data class GradePart(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val position: Int,
    val name: String,
    val weight: Double,
    val score: Double?,
)
```
- `data/GradePartDao.kt`: `observeAll(): Flow<List<GradePart>>` (`ORDER BY eventId, position, id`), `observeByEvent(eventId)`, `getByEvent(eventId)` (`ORDER BY position, id`), `@Insert insertAll(list)`, `deleteByEvent(eventId)`, `@Query("UPDATE grade_parts SET score = :score WHERE id = :id") setScore(id, score)`.
- `data/AppDatabase.kt`: `entities` + `GradePart::class`, `version = 4`, `abstract fun gradePartDao(): GradePartDao`.
- Con una FK, Room activa `PRAGMA foreign_keys = ON` al abrir la base: el borrado de un evento borra sus partes. Ningún DAO de `events` usa `REPLACE` (que borraría las partes al reinsertar); no introducirlo.

### 5.2 `util/ValueOf.kt` `[puro]`
```kotlin
package io.github.andru1001.centi.util

import java.text.Normalizer

object ValueOf {
    const val TOTAL = "de la nota total"
    private val TOTALS = setOf(
        "", "de la nota", "la nota", "nota", "de la nota total", "la nota total", "nota total", "total",
        "de la calificacion", "la calificacion", "calificacion", "de la calificacion total", "calificacion total",
    )
    private val SPACES = Regex("\\s+")
    private val MARKS = Regex("\\p{Mn}+")

    private fun key(s: String) =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(MARKS, "")

    fun normalize(raw: String): String {
        val clean = raw.trim().replace(SPACES, " ").trimEnd('.', ' ')
        val k = key(clean)
        if (k in TOTALS) return TOTAL
        val lowered = clean.replaceFirstChar { it.lowercaseChar() }
        if (k.startsWith("nota ") || k.startsWith("calificacion ")) return "de la $lowered"
        if (k.startsWith("la ")) return "de $lowered"
        return clean
    }

    fun isTotal(raw: String): Boolean = normalize(raw) == TOTAL
}
```
**`util/ValueOfTest`** `[puro]`: `"" , "de la nota", "nota", "De la nota total", "de la nota.", "calificación"` → `"de la nota total"`; `"nota de EVC"` → `"de la nota de EVC"`; `"la nota EVC"` → `"de la nota EVC"`; `"de la nota EVC"` → igual; `"  del promedio de prácticas "` → `"del promedio de prácticas"`; `"Calificación de prácticas"` → `"de la calificación de prácticas"`; `isTotal("nota") == true`, `isTotal("de la nota EVC") == false`.

`util/ValueFormats.kt`:
- `short`: `PERCENT -> "${number(value)}%"`, `NONE -> ""` (se mantiene "25%" sin espacio, como en v4).
- `label(kind, value, of)`: `head` + `" · " + ValueOf.normalize(of)` cuando `kind == PERCENT` (siempre muestra "de la nota total" o el texto).
- `corner`: `small = ValueOf.normalize(valueOf)` cuando hay peso.

### 5.3 Migración 3→4 (`data/Migration3To4.kt` `[puro]`)
```kotlin
package io.github.andru1001.centi.data

import io.github.andru1001.centi.util.ValueFormats
import io.github.andru1001.centi.util.ValueOf

object Migration3To4 {
    val SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `grade_parts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eventId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `name` TEXT NOT NULL, `weight` REAL NOT NULL, `score` REAL, FOREIGN KEY(`eventId`) REFERENCES `events`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_grade_parts_eventId` ON `grade_parts` (`eventId`)",
        "ALTER TABLE `events` ADD COLUMN `partsMode` TEXT NOT NULL DEFAULT 'NONE'",
    )

    fun pointsNote(value: Double?, notes: String): String {
        if (value == null) return notes
        val head = "${ValueFormats.number(value)} pts"
        return if (notes.isBlank()) head else "$head\n$notes"
    }

    fun run(db: MigrationDb) {
        SQL.forEach { db.execSQL(it) }
        for (row in db.query("SELECT id, value, notes FROM events WHERE valueKind = 'POINTS'")) {
            val id = (row[0] as Number).toLong()
            val value = (row[1] as Number?)?.toDouble()
            val notes = row[2] as String? ?: ""
            db.execSQL(
                "UPDATE events SET valueKind = 'NONE', value = NULL, valueOf = '', notes = ? WHERE id = ?",
                arrayOf(pointsNote(value, notes), id),
            )
        }
        for (row in db.query("SELECT id, valueOf FROM events WHERE valueKind = 'PERCENT'")) {
            val id = (row[0] as Number).toLong()
            val old = row[1] as String? ?: ""
            val now = ValueOf.normalize(old)
            if (now != old) db.execSQL("UPDATE events SET valueOf = ? WHERE id = ?", arrayOf(now, id))
        }
    }
}
```
`data/DbMigrations.kt`: `val MIGRATION_3_4: Migration = object : Migration(3, 4) { override fun migrate(db: SupportSQLiteDatabase) { Migration3To4.run(SupportDb(db)) } }`. `AppContainer`: `.addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)`.

### 5.4 Test de migración (`data/Migration3To4Test`, JDBC, `[puro]` salvo el test de 4.json)
Preparación (como `Migration2To3Test`): esquema v1 + `Migration1To2.run(db, 1_000L)` + `Migration2To3.run(db)`, e insertar (INSERT v1 + UPDATE para lo demás):
1. "Examen" EE, `PERCENT`, 20.0, valueOf "de la nota", `status = 'DONE'`, `grade = 14.5`.
2. "TA 1" TA, `PERCENT`, 5.0, valueOf "".
3. "TI" TA, `PERCENT`, 15.0, valueOf "nota de EVC".
4. "Avance" TA, `PERCENT`, 5.0, valueOf "de la nota EVC".
5. "Bonus" PR, `POINTS`, 2.0, notes "".
6. "Lab" PR, `POINTS`, 2.5, notes "traer USB".
7. "Charla" CHARLA, `NONE`, null, notes "x".
Y un subtask del evento 1. Luego `Migration3To4.run(db)`.

Tests:
- `noPointsLeft`: `SELECT COUNT(*) FROM events WHERE valueKind = 'POINTS'` = 0.
- `pointsMovedToDescription`: evento 5 → `valueKind 'NONE'`, `value NULL`, `valueOf ''`, `notes "2 pts"`; evento 6 → `notes "2,5 pts\ntraer USB"`.
- `valueOfNormalized`: 1 y 2 → "de la nota total"; 3 → "de la nota de EVC"; 4 → "de la nota EVC"; 7 sin cambios ("" y notes "x").
- `dataPreserved`: 7 filas, ids 1..7, títulos, `status`/`grade` del 1, `courseId` de la migración 1→2, subtask intacto.
- `partsModeDefault`: todas las filas `partsMode = 'NONE'`.
- `foreignKeyCascade`: `db.execSQL("PRAGMA foreign_keys = ON")`; insertar `grade_parts (eventId=1, position=0, name='Informe', weight=40, score=15)`; `DELETE FROM events WHERE id = 1` → `grade_parts` vacía.
- `foreignKeyDeclared`: `PRAGMA foreign_key_list(grade_parts)` → una fila con `table = "events"`, `from = "eventId"`, `to = "id"`, `on_delete = "CASCADE"`.
- `indexesExist`: los 8 índices de v3 + `index_grade_parts_eventId`.
- `schemaMatchesExported4Json`: igual que `schemaMatchesExported3Json` (con `assumeTrue` si `room.schemaDir` es null y `assertTrue` de que el archivo existe), tablas `events, courses, cycles, class_sessions, subtasks, attachments, grade_parts`, comparando columnas, índices y además las FK: `PRAGMA foreign_key_list` → `listOf(table, from, to, on_update, on_delete)` por fila.

### 5.5 `academic/PartsMath.kt` `[puro]` (probado con kotlinc)
```kotlin
package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.PartsMode
import java.math.BigDecimal
import java.math.RoundingMode

data class PartInput(val name: String, val weight: Double, val score: Double?)

data class PartsResult(
    val mode: PartsMode,
    val parts: List<PartInput>,
    val totalWeight: Double,
    val gradedWeight: Double,
    val fraction: Double,
    val partial: Double?,
    val final: Double?,
    val pending: List<PartInput>,
)

object PartsMath {
    fun expected(mode: PartsMode): Double = if (mode == PartsMode.POINTS) 20.0 else 100.0

    private fun bd(x: Double) = BigDecimal.valueOf(x)

    private fun round2(x: Double) = bd(x).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun parseAmount(mode: PartsMode, text: String): Double? {
        val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite() || v <= 0.0 || v > expected(mode)) return null
        return round2(v)
    }

    fun parseScore(mode: PartsMode, amount: Double?, text: String): Double? {
        if (mode != PartsMode.POINTS) return GradeInput.parse(text)
        val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite() || v < 0.0 || v > (amount ?: 20.0)) return null
        return round2(v)
    }

    fun result(mode: PartsMode, parts: List<PartInput>): PartsResult {
        val ok = parts.filter { it.weight > 0.0 && !it.weight.isInfinite() && !it.weight.isNaN() }
        val total = ok.fold(BigDecimal.ZERO) { a, p -> a.add(bd(p.weight)) }
        val graded = ok.filter { it.score != null }
        val gw = graded.fold(BigDecimal.ZERO) { a, p -> a.add(bd(p.weight)) }
        val partial = if (gw.signum() == 0) null else when (mode) {
            PartsMode.POINTS -> graded.fold(BigDecimal.ZERO) { a, p -> a.add(bd(p.score!!.coerceIn(0.0, p.weight))) }
                .multiply(BigDecimal(20)).divide(gw, 10, RoundingMode.HALF_UP).toDouble()
            else -> graded.fold(BigDecimal.ZERO) { a, p -> a.add(bd(p.score!!.coerceIn(0.0, 20.0)).multiply(bd(p.weight))) }
                .divide(gw, 10, RoundingMode.HALF_UP).toDouble()
        }?.coerceIn(0.0, 20.0)
        val fraction = if (total.signum() == 0) 0.0 else gw.divide(total, 10, RoundingMode.HALF_UP).toDouble()
        val complete = ok.isNotEmpty() && graded.size == ok.size
        return PartsResult(
            mode = mode,
            parts = ok,
            totalWeight = total.toDouble(),
            gradedWeight = gw.toDouble(),
            fraction = fraction,
            partial = partial,
            final = if (complete) partial?.let { round2(it) } else null,
            pending = ok.filter { it.score == null },
        )
    }

    fun evals(weight: Double, mode: PartsMode, parts: List<PartInput>, fallbackGrade: Double?): List<Eval> {
        if (mode == PartsMode.NONE) return listOf(Eval(weight, fallbackGrade))
        val r = result(mode, parts)
        if (r.totalWeight <= 0.0) return listOf(Eval(weight, fallbackGrade))
        val evaluated = bd(weight).multiply(bd(r.gradedWeight)).divide(bd(r.totalWeight), 6, RoundingMode.HALF_UP)
        val pendingW = bd(weight).subtract(evaluated)
        val out = ArrayList<Eval>(2)
        if (evaluated.signum() > 0 && r.partial != null) out += Eval(evaluated.toDouble(), r.partial)
        if (pendingW.signum() > 0) out += Eval(pendingW.toDouble(), null)
        return out
    }

    fun convert(from: PartsMode, to: PartsMode, amount: Double?, score: Double?): Pair<Double?, Double?> {
        if (from == to || from == PartsMode.NONE || to == PartsMode.NONE) return amount to score
        return if (to == PartsMode.POINTS) {
            val max = amount?.let { round2(it / 5.0) }
            max to if (score != null && amount != null) round2(score * amount / 100.0) else null
        } else {
            val pct = amount?.let { round2(it * 5.0) }
            pct to if (score != null && amount != null && amount > 0.0) round2(score * 20.0 / amount) else null
        }
    }
}
```
**`academic/PartsMathTest`** `[puro]` (valores comprobados en local):
- `percentExampleFromMockup`: `[Informe 40→15, Avance 20→17, Exposición 40→null]` PERCENT → `round2(partial) == 15.67`, `fraction == 0.6`, `final == null`, `pending.map { it.name } == ["Exposición"]`; `evals(25.0, …) == [Eval(15.0, 15.6666666667), Eval(10.0, null)]` (comparar pesos ±1e-9 y nota ±1e-6).
- `contributionMatchesReqFormula`: `GradeMath.course(evals(25.0, …) + Eval(75.0, null))` → `accumulated == 2.35` (= Σ(nota·%)/100 · 25/100), `evaluatedWeight == 15.0`, `pendingWeight == 85.0`.
- `courseWithPartsNeeded`: `GradeMath.course(listOf(Eval(40.0, 12.0)) + evals(60.0, PERCENT, ejemploMaqueta, null))` → `accumulated 10.44`, `evaluatedWeight 76.0`, `needed 0.3`.
- `pointsExampleFromMockup`: `[Póster 8→7, Exposición 12→10.5]` POINTS → `final == 17.5`, `fraction == 1.0`; `evals(15.0, …) == [Eval(15.0, 17.5)]`.
- `pointsPartial`: `[Póster 8→7, Exposición 12→null]` → `fraction 0.4`, `partial 17.5`, `final null`; `evals(15.0, …) == [Eval(6.0, 17.5), Eval(9.0, null)]`.
- `noScores`: todas `null` → `evals(25.0, …) == [Eval(25.0, null)]`.
- `noneModeOrNoParts`: `evals(25.0, NONE, partes, 14.0) == [Eval(25.0, 14.0)]`; `evals(25.0, PERCENT, emptyList(), 14.0) == [Eval(25.0, 14.0)]`; parte con peso 0 se ignora.
- `sumsNormalized`: PERCENT `[30→10, 30→20]` → `final == 15.0`, `fraction == 1.0`; POINTS `[8→8, 10→5]` (máx 18) → `final == round2(13·20/18) == 14.44`.
- `clamped`: PERCENT score 25 → cuenta como 20; POINTS score 10 con máx 8 → 8.
- `thirdsSumExactly`: tres partes de 1 % cada una, una con 12 → `evals(25.0, …)` pesos `8.333333` y `16.666667`, suma exacta `25.0` con `BigDecimal`.
- `parse`: `parseAmount(PERCENT, "40") == 40.0`, `"0"`, `"101"` → null; `parseAmount(POINTS, "12,5") == 12.5`, `"21"` → null; `parseScore(POINTS, 12.0, "10,5") == 10.5`, `parseScore(POINTS, 12.0, "13") == null`; `parseScore(PERCENT, 40.0, "21") == null`.
- `convert`: `convert(PERCENT, POINTS, 40.0, 15.0) == (8.0 to 6.0)`; `convert(POINTS, PERCENT, 8.0, 7.0) == (40.0 to 17.5)`; con score null conserva null.

### 5.6 `academic/PartsMessages.kt` `[puro]`
```kotlin
data class PartsSummary(val line: String, val bold: String?, val detail: String, val warning: String?)

object PartsMessages {
    fun warning(mode: PartsMode, total: Double, count: Int): String?
    fun summary(r: PartsResult): PartsSummary
}
```
Reglas (`f1 = GradeMath.format1`, `pct(x) = "${f1(x)} %"`, lista en español "A", "A y B", "A, B y C"):
- Sin partes válidas → `PartsSummary("Añade las partes del trabajo", null, "", null)`.
- `line`: si `partial == null` → `"Nota del trabajo: sin notas todavía"` (`bold = null`); si no, `(final != null ? "Nota del trabajo: " : "Nota del trabajo hasta ahora: ") + f1(partial) + (POINTS ? " / 20" : "")`, `bold = f1(partial)`.
- `detail` PERCENT: completo → `"Todas las partes tienen nota"`; con nota parcial → `"${pct(fraction·100)} de las partes con nota · " + (1 pendiente ? "falta " : "faltan ") + lista("Nombre (40 %)")`; sin ninguna nota → `"Falta "`/`"Faltan "` + lista.
- `detail` POINTS: `parts.joinToString(" · ") { "${it.name} ${score?.let(f1) ?: "–"}/${f1(it.weight)}" }`.
- `warning`: con ≥ 1 parte y `|total − esperado| > 0,01`: PERCENT `"Los porcentajes suman ${pct(total)} (deberían sumar 100 %)"`; POINTS `"Los puntos máximos suman ${f1(total)} (deberían sumar 20)"`.

**`academic/PartsMessagesTest`** `[puro]`:
- maqueta %: `line "Nota del trabajo hasta ahora: 15,7"`, `bold "15,7"`, `detail "60 % de las partes con nota · falta Exposición (40 %)"`, `warning null`.
- maqueta puntos: `"Nota del trabajo: 17,5 / 20"`, `bold "17,5"`, `detail "Póster 7/8 · Exposición 10,5/12"`.
- puntos parcial: `"Nota del trabajo hasta ahora: 17,5 / 20"`, `detail "Póster 7/8 · Exposición –/12"`.
- % completo `[50→14, 50→16]`: `"Nota del trabajo: 15"`, `"Todas las partes tienen nota"`.
- % sin notas `[Informe 60, Exposición 40]`: `"Nota del trabajo: sin notas todavía"`, `bold null`, `"Faltan Informe (60 %) y Exposición (40 %)"`.
- tres pendientes `[Resumen 10→15, Informe 30, Avance 20, Exposición 40]`: `detail "10 % de las partes con nota · faltan Informe (30 %), Avance (20 %) y Exposición (40 %)"`, `line "Nota del trabajo hasta ahora: 15"`.
- avisos: % `[40, 50]` → `"Los porcentajes suman 90 % (deberían sumar 100 %)"`; puntos `[8, 10]` → `"Los puntos máximos suman 18 (deberían sumar 20)"`; sumas correctas → null.
- vacío → `"Añade las partes del trabajo"`.

### 5.7 Integración en Notas y simulador
- `academic/GradeMessages.courseLine`: `"${GradeMath.format1(g.evaluatedWeight)}% evaluado · "` (antes `ValueFormats.number`). Test nuevo en `GradeMessagesTest`: `g(8.333333 to 12.0, 91.666667 to null)` → `"8,3% evaluado · necesitas 10,4 en lo que falta para aprobar"`. Los tests existentes no cambian.
- `academic/GradeSimulation.kt`:
```kotlin
data class SimPart(val id: Long, val name: String, val weight: Double, val score: Double?, val simScore: Double?)

data class SimEval(
    val id: Long,
    val weight: Double,
    val grade: Double?,
    val simGrade: Double?,
    val mode: PartsMode = PartsMode.NONE,
    val parts: List<SimPart> = emptyList(),
)

object GradeSimulation {
    fun evalsOf(e: SimEval): List<Eval> =
        if (e.mode == PartsMode.NONE || e.parts.isEmpty()) listOf(Eval(e.weight, e.grade ?: e.simGrade))
        else PartsMath.evals(e.weight, e.mode, e.parts.map { PartInput(it.name, it.weight, it.score ?: it.simScore) }, e.grade ?: e.simGrade)

    fun course(evals: List<SimEval>): CourseGrades = GradeMath.course(evals.flatMap { evalsOf(it) })

    fun missing(evals: List<SimEval>): Int = evals.sumOf { e ->
        if (e.mode == PartsMode.NONE || e.parts.isEmpty()) (if (e.grade == null && e.simGrade == null) 1 else 0)
        else e.parts.count { it.weight > 0.0 && it.score == null && it.simScore == null }
    }

    fun cycleAverage(others: List<Pair<Int, Int>>, thisRounded: Int?, thisCredits: Int): Double?
}
```
  Tests nuevos en `GradeSimulationTest`: `SimEval(1, 100.0, null, null, PERCENT, [Informe 40→15, Avance 20→17, Exposición 40 (sim 14)])` → `final == 15.0`, `missing == 0`; sin la simulación → `missing == 1`, `needed == 2.8`. Los tests existentes pasan sin cambios (parámetros por defecto).
- `ui/grades/GradesViewModel.kt` (Android):
```kotlin
fun partInputs(list: List<GradePart>): List<PartInput> = list.map { PartInput(it.name, it.weight, it.score) }

fun evalsOf(e: Event, parts: Map<Long, List<GradePart>>): List<Eval> =
    PartsMath.evals(e.value ?: 0.0, e.partsMode, partInputs(parts[e.id].orEmpty()), e.grade)

fun gradesOf(evaluations: List<Event>, parts: Map<Long, List<GradePart>>): CourseGrades =
    GradeMath.course(evaluations.flatMap { evalsOf(it, parts) })
```
  `buildCards(courses, events, parts)`. `GradesViewModel.ui` usa `eventRepository.observeAllWithParts()`.
- `ui/tasks/TasksViewModel.computeRisks(courses, events, cycle, parts)`: en el `combine` sustituir `repository.observeAll()` por `repository.observeAllWithParts()` (sigue habiendo 5 flujos).
- `CourseDetailViewModel`: `Snapshot` gana `parts: Map<Long, List<GradePart>>` (de `observeAllWithParts()`), `Sim` gana `partTexts: Map<Long, String>`; `CourseDetailUi` gana `parts: Map<Long, List<GradePart>>` y `partResults: Map<Long, PartsResult>` (solo eventos con `partsMode != NONE`). Simulación: `SimEval(e.id, e.value ?: 0.0, e.grade, parsed[e.id], e.partsMode, parts[e.id].orEmpty().map { p -> SimPart(p.id, p.name, p.weight, p.score, PartsMath.parseScore(e.partsMode, p.weight, partTexts[p.id].orEmpty())) })`; `missing = GradeSimulation.missing(...)`; errores de partes: texto no vacío que no parsea. `fun setSimPart(partId: Long, text: String)`; `clearSim()` limpia ambos mapas.

### 5.8 Repositorio
`EventRepository` (constructor + `partDao: GradePartDao`; actualizar `AppContainer`):
- `fun observeAllWithParts(): Flow<Pair<List<Event>, Map<Long, List<GradePart>>>> = combine(dao.observeAll(), partDao.observeAll()) { e, p -> e to p.groupBy { it.eventId } }`.
- `fun observeParts(eventId: Long): Flow<List<GradePart>>`, `suspend fun getParts(eventId: Long): List<GradePart>`.
- `saveWithExtras(event, steps, files, parts: List<PartValue> = emptyList())`, dentro de la transacción tras guardar el evento: `partDao.deleteByEvent(id)`; si `event.partsMode != PartsMode.NONE`, `partDao.insertAll(parts.mapIndexed { i, p -> GradePart(eventId = id, position = i, name = p.name, weight = p.weight, score = p.score) })`. `data class PartValue(val name: String, val weight: Double, val score: Double?)` en `data/EventExtras.kt`.
- `suspend fun setPartScores(eventId: Long, scores: Map<Long, Double?>)`: transacción: `setScore` de cada parte; releer evento y partes; `dao.setGrade(eventId, PartsMath.result(e.partsMode, partes).final)`.
- `delete(event)`: añadir `partDao.deleteByEvent(event.id)` dentro de la transacción (además de la cascada).

### 5.9 Editar tarea
Orden de la sección "Valor" (solo académicas), según la maqueta:
1. `SingleChoiceSegmentedButtonRow` con **Ninguno / Con peso** (`listOf(ValueKind.NONE, ValueKind.PERCENT)`, no `ValueKind.entries`).
2. Con peso: `Row` con **Peso** (`OutlinedTextField`, `suffix = { Text("%") }`, `weight(1f)`, `isError = state.valueError`) y **De** (`ExposedDropdownMenuBox`, `weight(1.6f)`, solo lectura; valor "la nota total" u "otro"; opciones "de la nota total" y "Otro… (escribir)"). Con "Otro" aparece debajo un `OutlinedTextField` "Escribe de qué (p. ej. de la nota de EVC)".
3. Chips de sugerencias de valor (solo `%`), con `ValueFormats.label(v.kind, v.value, v.of)`.
4. **Nota (0 a 20)** solo si `!state.partsOn`.
5. `PartsSection` (nuevo, `ui/edit/PartsSection.kt`): chip(s) "Usar como partes: …" si hay sugerencias; fila "Dividir en partes" + `Switch`; con el interruptor: `FilterChip` "Por porcentaje" / "Por puntos (sobre 20)"; filas de partes (`Surface` redondeado: nombre `BasicTextField` de una línea con placeholder "Parte N" a la izquierda; campo cantidad 72 dp con sufijo "%" o "p"; campo nota 72 dp con placeholder "nota" o "pts"; menú `MoreVert` con Subir / Bajar / Borrar, como en `StepsSection`); "+ Añadir parte"; tarjeta resumen (`primaryContainer`, `PartsMessages.summary`: `line` con `bold` en negrita, `detail` debajo, `warning` en color de error); texto "La nota del trabajo se calcula sola con sus partes.".
6. "Descripción", luego Pasos (sin sugerencias) y Archivos.

`EditUiState`: quitar `valueOf`; añadir `ofCustom: Boolean = false`, `ofText: String = ""`, `partsOn: Boolean = false`, `partsMode: PartsMode = PartsMode.PERCENT`, `parts: List<PartDraft> = emptyList()`, `valueError: Boolean = false`, `partsError: Boolean = false`. `data class PartDraft(val key: Long, val name: String, val amountText: String, val scoreText: String)` en `data/EventExtras.kt`.

`EditEventViewModel`:
- Carga: `ofCustom = e.valueKind == PERCENT && !ValueOf.isTotal(e.valueOf)`, `ofText = if (ofCustom) e.valueOf else ""`, `partsOn = e.partsMode != NONE`, `partsMode = if (e.partsMode == NONE) PERCENT else e.partsMode`, `parts = repository.getParts(e.id).map { PartDraft(it.id, it.name, ValueFormats.number(it.weight), it.score?.let(ValueFormats::number).orEmpty()) }`.
- `setOfCustom(Boolean)`, `setOfText(String)`; `applyValue(v)` → `valueKind = PERCENT`, `valueText`, `ofCustom = !ValueOf.isTotal(v.of)`, `ofText = if (ofCustom) ValueOf.normalize(v.of) else ""`.
- `setPartsOn(on)`: si `on` y `parts` vacío → dos borradores vacíos; si `valueKind == NONE` → `PERCENT`.
- `setPartsMode(mode)`: convierte cada borrador con `PartsMath.convert` (solo valores que parsean; formatear con `ValueFormats.number`).
- `addPart()`, `setPartName/Amount/Score(key, text)`, `movePart(key, delta)`, `removePart(key)`, `usePartSuggestion(group: PartGroup)`: si `parts` no tiene datos (todo vacío) → `partsMode = POINTS`, `parts = group.parts.map { PartDraft(nextKey--, it.title, number(it.points), "") }`; si ya hay partes → añade las que no estén (por `CourseNames.key`) sin cambiar el modo. En ambos casos `partsOn = true` y, si hacía falta, `valueKind = PERCENT`.
- `fun partInputs(st): List<PartInput>`: por índice, nombre en blanco → "Parte N"; `amount = PartsMath.parseAmount(mode, amountText) ?: 0.0`; `score = PartsMath.parseScore(mode, amount, scoreText)`. La pantalla calcula el resumen con `PartsMath.result(st.partsMode, partInputs(st))`.
- `save`: ignora filas totalmente vacías; si `partsOn` y peso inválido → `valueError = true` y no guarda; si alguna parte tiene cantidad inválida o nota no vacía inválida → `partsError = true` (filas en rojo, mensaje "Revisa las partes marcadas en rojo") y no guarda.
- `toEvent`: `valueOf = if (kind == NONE) "" else if (ofCustom) ValueOf.normalize(ofText) else ValueOf.TOTAL`; `partsMode = if (kind == PERCENT && partsOn && partes válidas no vacías) st.partsMode else NONE`; `grade = if (partsMode != NONE) PartsMath.result(partsMode, inputs).final else (como ahora)`. Se pasan las partes a `saveWithExtras` como `PartValue`.

### 5.10 Rúbrica → partes
- `ocr/Suggestions.kt`: `data class PartSuggestion(val title: String, val points: Double?, val parent: String?)`; campo `subtasks` → `parts`.
- `ocr/SuggestionParser.kt`: `findSubtasks` → `findParts` (misma lógica); en `findValues` borrar el bucle de `VALUE_POINTS` (el regex se sigue usando para las partes y como ruido de títulos).
- `ocr/PartSuggestions.kt` `[puro]`:
```kotlin
data class PartGroup(val parent: String?, val parts: List<PartSuggestion>)

object PartSuggestions {
    fun groups(list: List<PartSuggestion>, title: String = ""): List<PartGroup>
    fun label(g: PartGroup): String
}
```
  `groups`: descarta `points == null`; agrupa por `parent` en orden de aparición; si el `parent` de un grupo coincide (`CourseNames.key`) con `title`, ese grupo va primero; máximo 3. `label`: `(parent?.let { "$it: " } ?: "") + parts.joinToString(" · ") { "${it.title} ${ValueFormats.number(it.points!!)} p" }`.
- `StepsSection`: quitar el parámetro `suggestions` y el bloque de chips; borrar `steps_suggest_all`, `steps_suggest_chip`, `steps_suggest_chip_points`.
- Tests: `SuggestionParserTest`: `value_pointsAbbrev` y `value_pointsDecimalComma` → `values` vacío; `rubric_integral` → solo los dos `PERCENT`; `subtasks_*` → `parts_*` con `PartSuggestion` y `.parts`. **`ocr/PartSuggestionsTest`**: la rúbrica da un grupo `"Entrega final"` con Póster 8 y Exposición 12; `label == "Entrega final: Póster 8 p · Exposición 12 p"`; sin padre `"Informe 2,5 p · Video 3 p"`; dos padres → dos grupos en orden y con `title = "Avance"` el de Avance primero; `points == null` se descarta.

### 5.11 Detalle del curso con partes
- Quitar `points` de `CourseDetailUi` y la sección "Puntos (no cuentan para el promedio)".
- `EvaluationRow`, si el evento tiene `partResults[id]`: el campo de peso sigue editable en vivo; en la columna de nota, en lugar del campo, un `Column(width 84.dp)` con `GradeMath.format1(partial)` (o "—") en negrita y, si no está completo, `"${GradeMath.format1(fraction·100)} %"` en `labelSmall`; tocar la fila abre Editar (con `flushPending`).
- Sublínea de la fila: `Sem. N · [De personalizado si !ValueOf.isTotal(valueOf)] · pendiente` (el "de la nota total" por defecto no se repite en cada fila; las tarjetas de Inicio sí lo muestran siempre).
- Simulador: para una evaluación con partes y partes pendientes, debajo de la fila, una subfila por parte pendiente: `"Exposición (40 %)"` o `"Exposición (/12)"` + campo `≈` (mismo estilo terciario que hoy) → `setSimPart(part.id, text)`; error si no parsea (`PartsMath.parseScore`).
- Actualizar las previews (`previewEvent`, `EvaluationRow`, `SimulationCard`).

### 5.12 Diálogo "¿Qué nota sacaste?" con partes
- `ui/components/PartsGradeDialog.kt`: `PartsGradeDialog(event: Event, parts: List<GradePart>, onSave: (Map<Long, Double?>) -> Unit, onLater: () -> Unit)`. Icono Centi feliz (como `GradeDialog`), título "¿Qué nota sacaste en cada parte?", subtítulo `title · valueLabel`; una fila por parte: nombre + campo (PERCENT: nota 0–20; POINTS: obtenido con sufijo `/ máx`), prellenado con `score`; resumen en vivo con `PartsMessages.summary`; "Guardar" (deshabilitado si algún campo no vacío no parsea) envía `id → score` (vacío = null); "Luego".
- `CompletionViewModel`: `fun parts(eventId: Long): Flow<List<GradePart>> = repository.observeParts(eventId)`; `fun setPartScores(eventId: Long, scores: Map<Long, Double?>) { appScope.launch { repository.setPartScores(eventId, scores) } }`.
- `CentiNavHost`: con `gradePrompt` → `val parts by remember(event.id) { completionVm.parts(event.id) }.collectAsStateWithLifecycle(initialValue = null)`; `null` → nada aún; vacía → `GradeDialog` (como hoy); con partes → `PartsGradeDialog` (al guardar, `setPartScores` y cerrar).

### 5.13 Sitios que usaban `ValueKind.POINTS`
`util/ValueFormats.kt` (ramas `POINTS`), `ui/edit/EditEventScreen.kt` (`ValueKind.entries` y `R.string.value_points`), `ui/grades/CourseDetailViewModel.kt` (`points`), `ocr/SuggestionParser.kt` (`findValues`), tests `util/DateFormatsRelativeTest.valueCorner` (quitar el caso `POINTS`; `corner(k, 20.0, "", …) == "20%" to "de la nota total"`; `label(k, 15.0, "nota de EVC") == "15% · de la nota de EVC"`), `reminders/ReminderTimesTest.points_1` (pasa a `ValueKind.NONE` con valor 50 → `[1]`), `ocr/SuggestionParserTest`. Además, poner `ValueOf.TOTAL` donde hoy se escribe `"de la nota"`: `ImportSyllabusViewModel.create` y `CourseDetailViewModel.addEvaluation`.

---

## 6. Textos (`res/values/strings.xml`)

| Clave | Bloque | Texto |
|---|---|---|
| `field_value_number` | I1 | Peso (antes "Cantidad") |
| `field_notes` | I1 | Descripción (antes "Notas") |
| `course_more` | I1 | Más opciones |
| `course_merge` | I1 | Unir con otro curso |
| `course_merge_pick` | I1 | ¿Con qué curso lo unes? |
| `course_merge_confirm_title` | I1 | ¿Unir cursos? |
| `course_merge_confirm_text` | I1 | Las tareas, clases y archivos de «%1$s» pasan a este curso y «%1$s» se borra. Se queda el nombre más completo. |
| `course_merge_action` | I1 | Unir |
| `course_merge_done` | I1 | Cursos unidos |
| `course_delete` | I1 | Borrar curso |
| `course_n_tasks` (plurals) | I1 | %d tarea / %d tareas |
| `import_target` | I1 | Guardar en |
| `import_target_new` | I1 | Nuevo curso |
| `import_target_suggested` | I1 | %1$s (sugerido) |
| `import_target_new_hint` | I1 | Nuevo curso · color asignado automáticamente |
| `import_target_existing_hint` | I1 | Toma el nombre, código y créditos del sílabo y conserva su horario. |
| `value_percent` | I2 | Con peso (antes "% de la nota") |
| `field_value_of` | I2 | De (antes "De (p. ej. nota de EVC)") |
| `value_of_total` | I2 | de la nota total |
| `value_of_total_field` | I2 | la nota total |
| `value_of_other` | I2 | Otro… (escribir) |
| `value_of_other_field` | I2 | otro |
| `value_of_custom` | I2 | Escribe de qué (p. ej. de la nota de EVC) |
| `value_weight_required` | I2 | Escribe el peso del trabajo |
| `parts_switch` | I2 | Dividir en partes |
| `parts_mode_percent` | I2 | Por porcentaje |
| `parts_mode_points` | I2 | Por puntos (sobre 20) |
| `parts_add` | I2 | Añadir parte |
| `parts_name_hint` | I2 | Parte %1$d |
| `parts_score_hint` | I2 | nota |
| `parts_points_hint` | I2 | pts |
| `parts_hint` | I2 | La nota del trabajo se calcula sola con sus partes. |
| `parts_use` | I2 | Usar como partes: %1$s |
| `parts_more` | I2 | Más opciones de la parte |
| `parts_error` | I2 | Revisa las partes marcadas en rojo |
| `parts_dialog_title` | I2 | ¿Qué nota sacaste en cada parte? |
| `parts_sim_desc` | I2 | Nota simulada de la parte |
| borrar | I2 | `value_points`, `steps_suggest_all`, `steps_suggest_chip`, `steps_suggest_chip_points` |

Ninguno contiene "mazo", "carta(s)" ni "pata(s)"; `NoForbiddenWordsTest` debe seguir en verde (correrlo en local con kotlinc).

---

## 7. Archivos

**I1**
- Nuevos `[puro]`: `data/CourseRef.kt`, `data/CourseMerge.kt`, `schedule/CourseLookup.kt`.
- Modificados: `data/Course.kt` (`ref()`), `data/EventDao.kt`, `data/ClassSessionDao.kt`, `data/AttachmentDao.kt`, `data/CourseRepository.kt` (`mergeCourses`, fuera `findMatch`), `academic/GradeInput.kt` (`parseWeight`), `centi/CentiMotion.kt`, `centi/AnimatedCenti.kt`, `ui/importer/ImportSyllabusViewModel.kt`, `ui/importer/ImportSyllabusScreen.kt`, `ui/schedule/ImportScheduleViewModel.kt`, `ui/edit/EditEventViewModel.kt` (`suggestCourse`), `ui/grades/CourseDetailViewModel.kt`, `ui/grades/CourseDetailScreen.kt`, `res/values/strings.xml`, `app/build.gradle.kts`.
- Tests: `schedule/CourseLookupTest.kt`, `data/CourseMergeTest.kt`, `centi/CentiBoundsTest.kt`, `academic/GradeInputTest.kt` (+ `parseWeight`).

**I2**
- Nuevos `[puro]`: `data/PartsMode.kt`, `data/Migration3To4.kt`, `util/ValueOf.kt`, `academic/PartsMath.kt`, `academic/PartsMessages.kt`, `ocr/PartSuggestions.kt`.
- Nuevos Android: `data/GradePart.kt`, `data/GradePartDao.kt`, `ui/edit/PartsSection.kt`, `ui/components/PartsGradeDialog.kt`.
- Modificados: `data/ValueKind.kt`, `data/Event.kt`, `data/AppDatabase.kt`, `data/DbMigrations.kt`, `data/EventExtras.kt`, `data/EventRepository.kt`, `AppContainer.kt`, `util/ValueFormats.kt`, `academic/GradeSimulation.kt`, `academic/GradeMessages.kt`, `ocr/Suggestions.kt`, `ocr/SuggestionParser.kt`, `ui/edit/EditEventViewModel.kt`, `ui/edit/EditEventScreen.kt`, `ui/edit/StepsSection.kt`, `ui/grades/GradesViewModel.kt`, `ui/grades/CourseDetailViewModel.kt`, `ui/grades/CourseDetailScreen.kt`, `ui/tasks/TasksViewModel.kt`, `ui/tasks/CompletionViewModel.kt`, `ui/navigation/CentiNavHost.kt`, `ui/importer/ImportSyllabusViewModel.kt`, `res/values/strings.xml`, `.github/workflows/android.yml`; después del CI, `app/schemas/io.github.andru1001.centi.data.AppDatabase/4.json`.
- Tests: `data/Migration3To4Test.kt`, `util/ValueOfTest.kt`, `academic/PartsMathTest.kt`, `academic/PartsMessagesTest.kt`, `ocr/PartSuggestionsTest.kt`; actualizados `academic/GradeSimulationTest.kt`, `academic/GradeMessagesTest.kt`, `ocr/SuggestionParserTest.kt`, `util/DateFormatsRelativeTest.kt`, `reminders/ReminderTimesTest.kt`.

---

## 8. Bloques

### I1 — Curso duplicado, notas en vivo, Centi sin recorte, textos
1. `versionName 5.0`; `CourseRef`, `CourseLookup`, `CourseMerge` + tests `[puro]`; `GradeInput.parseWeight` + test. Correr el Apéndice A. Push.
2. Importar sílabo (selector "Guardar en", reglas de actualización), horario con `CourseLookup.forSchedule`, `suggestCourse` difuso. Push → CI.
3. Unir cursos (DAO, repositorio, VM con recálculo de fechas, menú y diálogos). Push → CI.
4. Notas al instante (`Snapshot`/`Live`/`Sim`, debounce, `LiveNumberField`, flush). Push → CI.
5. Centi sin recorte (constantes, `layout`, `CentiBoundsTest`) y textos Peso/Descripción. Push → **CI verde**.

Qué probar en el teléfono (APK del CI):
- Con datos limpios: importar el horario (captura) → aparece "Tec. de materiales"; importar el sílabo de Tecnología de los materiales → la revisión muestra "Guardar en: Tec. de materiales (sugerido)" y el nombre "Tecnología de los materiales"; crear → en Notas hay **un solo** curso "Tecnología de los materiales" con 4 cr, en su detalle siguen las clases del horario y las fechas estimadas caen en día de clase.
- En la revisión cambiar a "Nuevo curso" → se crea aparte (para comprobar que se puede elegir).
- Foto de una rúbrica con "Curso: Tecnología de los materiales" en Editar → elige el curso existente.
- Con el duplicado que ya tienen los betatesters: detalle de "Tecnología de los materiales" → ⋮ → Unir con otro curso → "Tec. de materiales" → confirmar → queda un curso con nombre completo, tareas, clases y fechas recalculadas; snackbar "Cursos unidos…".
- Detalle del curso: escribir "1" en una nota → la nota del curso, "necesitas X" y el aviso de pesos cambian sin cerrar el teclado; borrar y escribir "15,5" → cambia en cada pulsación; "15," a medio escribir no salta; pulsar atrás sin cerrar el teclado → al volver sigue 15,5 y la pestaña Notas lo refleja; tocar una fila justo tras escribir → Editar muestra el valor nuevo.
- Easter egg (10 toques en Centi) en Inicio vacío y en la fila inferior con tarjetas: la sacudida y el símbolo de enojo se ven enteros; completar una tarea (¡hecha!): estrellas y salto sin recorte; cabecera de Notas y diálogo de nota igual; Centi en reposo del mismo tamaño y en el mismo sitio que antes.
- Editar tarea: "Peso" y "Descripción".

### I2 — Partes con nota, migración 3→4, "De", sin Puntos, rúbrica → partes
1. `PartsMode`, `GradePart`(+DAO), `Event.partsMode`, `ValueOf`, `Migration3To4`, `AppDatabase` v4, `MIGRATION_3_4`, workflow `4.json`, quitar `ValueKind.POINTS` y arreglar sus usos/tests (§5.13). Tests `ValueOfTest`, `Migration3To4Test`. Apéndice A. Push → CI; descargar `4.json` y commitearlo.
2. `PartsMath`, `PartsMessages`, `GradeSimulation` con partes, `GradeMessages` con `format1` + tests. Apéndice A. Push.
3. Repositorio (`observeAllWithParts`, `saveWithExtras` con partes, `setPartScores`), VMs de Notas/Inicio/detalle con partes. Push → CI.
4. Editar tarea: Ninguno/Con peso, Peso + De, `PartsSection`, guardado; `PartSuggestions` + parser (`parts`) + quitar sugerencias de pasos. Push → CI.
5. Detalle con partes (fila calculada, sin sección Puntos, simulador por partes) y `PartsGradeDialog` en el flujo de completar. Push → **CI verde**.

Qué probar en el teléfono (instalar **encima** del APK de I1, con datos):
- Abre sin error; una tarea antigua con "Puntos" queda sin valor y su Descripción empieza por "N pts"; las tareas con peso muestran "de la nota total" debajo del % en Inicio.
- Editar un trabajo de 25 %: Dividir en partes → Por porcentaje → Informe 40 / 15, Avance 20 / 17, Exposición 40 sin nota → resumen "Nota del trabajo hasta ahora: 15,7 · 60 % de las partes con nota · falta Exposición (40 %)"; Guardar → en el detalle del curso la fila muestra 15,7 y "60 %", no editable; tocarla abre Editar; la cabecera del curso dice "% evaluado" y "necesitas X" coherentes (el 25 % cuenta como 15 % evaluado + 10 % pendiente).
- Cambiar a Por puntos: los valores se convierten (40 % → 8 p). Póster 8 / 7, Exposición 12 / 10,5 → "Nota del trabajo: 17,5 / 20"; con máximos 8 + 10 aparece "Los puntos máximos suman 18 (deberían sumar 20)".
- Foto o PDF de la rúbrica (Póster 8 p., Exposición 12 p. bajo "Entrega final") → chip "Usar como partes: Entrega final: Póster 8 p · Exposición 12 p" → crea las partes por puntos; ya no salen como pasos.
- "De" → Otro… (escribir) → "de la nota EVC" → la tarjeta de Inicio muestra "15%" y debajo "de la nota EVC"; la fila del detalle lo muestra en la sublínea.
- Completar una tarea con partes → diálogo "¿Qué nota sacaste en cada parte?" con resumen en vivo; al guardar con todas las notas, la tarjeta dice "Hecha · nota 17,5".
- Simulador "¿Y si saco…?": la parte pendiente tiene su campo ≈ y la nota final simulada cambia.
- Ya no existe la sección "Puntos (no cuentan para el promedio)"; los pasos siguen igual.

---

## 9. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| La FK o un `DEFAULT` no coincide con lo que genera Room → crash al abrir tras actualizar. | `Migration3To4Test.schemaMatchesExported4Json` compara columnas, índices y FK contra el `4.json` generado en CI; `defaultValue = "'NONE'"` igual al `DEFAULT 'NONE'` del SQL. |
| Quedan filas `POINTS` y Room no puede leer el enum. | La migración convierte todas antes de abrir; `noPointsLeft` lo comprueba; todo ocurre en la transacción de la migración. |
| Falso positivo del emparejamiento difuso (p. ej. "Dinámica" ↔ "Dinámica estructural"). | Solo preselecciona: el usuario ve "Guardar en" y puede elegir "Nuevo curso" u otro; umbral 0,75; código distinto excluye; empate → nada; y existe "Unir con otro curso". |
| La base devuelve el valor guardado y pisa lo que se está escribiendo. | El campo ignora `initial` mientras tiene foco; las anulaciones viven en el VM hasta salir (`dropLive` en ON_START). |
| Se pierde una nota escrita justo antes de salir. | `flushPending` en ON_STOP y antes de abrir Editar; `onCleared` escribe con `applicationScope`. Solo se perdería si el sistema mata el proceso en esos 400 ms. |
| El desborde de Centi lo recorta un padre con `clip`. | Revisados todos los usos (§4.6): el desborde cabe en el padding de cada contenedor. El test fija los márgenes necesarios. |
| Redondeos al repartir el peso de una actividad con partes. | `BigDecimal` con escala 6 y pendiente = peso − evaluado (suma exacta); test `thirdsSumExactly`; la nota del curso se redondea a 2 decimales como siempre. |
| Partes que no suman 100 / 20. | Aviso visible y normalización por el total real (test `sumsNormalized`). |
| Room con FK y `REPLACE` borraría partes al reinsertar eventos. | Ningún DAO de `events` usa `REPLACE`; no introducirlo. |
| Palabras prohibidas en textos nuevos. | Tabla §6 revisada; `NoForbiddenWordsTest` en local y en CI. |
| Comentarios en el código por costumbre. | Regla de CLAUDE.md; revisar el diff con `git diff | grep -nE '^\+.*(//|/\*|\*/|<!--)'` antes de cada push (ojo con URLs en strings). |

---

## Apéndice A — Tests `[puro]` en local con kotlinc

Igual que en v4 (kotlinc, junit, hamcrest, sqlite-jdbc y gson ya están en `$S/kc` del scratchpad; si no, ver Apéndice C de v3). Lista de v5:
```bash
S=<scratchpad>; K=$S/kc; cd /home/user/agenda-u
M=app/src/main/java/io/github/andru1001/centi; T=app/src/test/java/io/github/andru1001/centi
$K/kotlinc/bin/kotlinc \
  $M/data/{EventType,EventCategory,EventStatus,ValueKind,DateRule,AttachmentKind,PartsMode,CourseNames,CourseRef,CourseMerge,Migration1To2,Migration2To3,Migration3To4}.kt \
  $M/academic/*.kt $M/schedule/*.kt $M/reminders/ReminderTimes.kt \
  $M/centi/{CentiRig,CentiMotion,CentiTaps,CentiSpeech}.kt \
  $M/ui/deck/{DeckOrder,DeckFilter}.kt $M/syllabus/{PdfToken,SyllabusParser,SyllabusTypeMapper,Modality}.kt \
  $M/ocr/{OcrLine,Suggestions,SuggestionParser,PartSuggestions}.kt $M/util/{DateFormats,ValueFormats,ValueOf}.kt \
  $T/NoForbiddenWordsTest.kt $T/data/{JdbcDb,CourseNamesTest,CourseMergeTest,Migration1To2Test,Migration2To3Test,Migration3To4Test}.kt \
  $T/academic/*.kt $T/schedule/*.kt $T/reminders/*.kt $T/ui/deck/*.kt $T/centi/*.kt $T/ocr/*.kt $T/util/*.kt $T/syllabus/*.kt \
  -cp $K/junit.jar:$K/sqlite.jar:$K/gson.jar -d $S/puro.jar
CLASSES=$(cd $T && ls NoForbiddenWordsTest.kt data/*Test.kt academic/*Test.kt schedule/*Test.kt reminders/*Test.kt ui/deck/*Test.kt centi/*Test.kt ocr/*Test.kt util/*Test.kt syllabus/*Test.kt | sed 's/\.kt$//; s/^/io.github.andru1001.centi./' | tr '/' '.')
java -cp $S/puro.jar:app/src/test/resources:$K/junit.jar:$K/hamcrest.jar:$K/sqlite.jar:$K/gson.jar:$K/kotlinc/lib/kotlin-stdlib.jar \
  org.junit.runner.JUnitCore $CLASSES
```
Los tests de esquema (`schemaMatchesExported*Json`) se saltan en local (no hay `room.schemaDir`) y corren en CI. Si un archivo de la lista importa algo de Android o Room, no es `[puro]`: separar esa parte (como `Course.ref()`, que vive en `Course.kt` y no en `CourseRef.kt`).
