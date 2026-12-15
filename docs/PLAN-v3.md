# Plan v3 — Centi

Rama `claude/app-v3`. Fuente de verdad: `docs/REQ-v3.md` (si este plan contradice al REQ, gana el REQ). Maqueta: `design/mockups/centi-diseno-v3.png`. v2 descrita en `docs/PLAN-v2.md`.

Base de código: `app/src/main/java/io/github/andru1001/centi/` (abreviado `centi/`). Tests JVM: `app/src/test/java/io/github/andru1001/centi/`.

Cómo trabajar:
- Cuatro bloques (G1–G4), divididos en pasos. **CI en verde antes de empezar el siguiente bloque.** Conviene hacer push cada 2 o 3 pasos.
- No hay Android SDK en local: la única compilación real es GitHub Actions. Lo que es **Kotlin puro** (marcado `[puro]`) se compila y prueba en local con kotlinc (Apéndice C) antes de hacer push.
- Los archivos `[puro]` **no** pueden importar `android.*`, `androidx.*`, `R` ni las entidades Room (`Event`, `Course`, `Cycle`). Por eso `EventType` deja de usar `R.string` y las funciones puras reciben tipos simples.
- Nunca añadir al repo los PDF de los sílabos ni nombres de docentes. Los fixtures del Apéndice A ya están filtrados.

---

## 1. Decisiones clave

| Tema | Decisión | Por qué |
|---|---|---|
| Lectura de PDF con posiciones | `com.tom-roush:pdfbox-android:2.0.27.0` (última en Maven Central, ene-2023; Apache 2.0; minSdk 14 en su manifest; AAR de 3,2 MB con dependencias BouncyCastle 1.72). Se subclasifica `PDFTextStripper` y se sobrescribe `writeString(text, positions)`. | API idéntica a PDFBox 2.0.27 de escritorio: los fixtures se generaron con esa versión, así que el algoritmo se prueba con los mismos tokens que verá el teléfono. Funciona sin conexión y sin GMS. |
| Reglas R8 de pdfbox-android | `-keep class com.tom_roush.** { *; }`, `-dontwarn com.gemalto.jp2.**`, `-dontwarn javax.naming.**`, `-dontwarn org.bouncycastle.**`. | El AAR referencia `com.gemalto.jp2.JP2Decoder/JP2Encoder` (opcionales y ausentes), así que R8 de AGP 8 falla sin `-dontwarn`. Solo trae reglas para `SecurityHandler` y `documentinterchange`, y no hay tests instrumentados que detecten fallos de reflexión o recursos, así que conservamos todo `com.tom_roush` (~1,5 MB de dex). |
| Alternativa si pdfbox-android falla | El OCR de ML Kit que ya está (`PdfRenderer` → bitmap → `Text.Element` con caja) produce los **mismos tokens** (`PdfToken`) y pasa por el mismo algoritmo. Si R8 o la ejecución con pdfbox dan guerra, se quita la dependencia y se usa solo OCR. | El algoritmo se validó con ruido tipo OCR (escala ×3,27, altura 1,15 em, jitter ±10 % de la altura: 100 % de aciertos en 1000 casos por sílabo). |
| Categoría académica/evento | **Se deriva** del tipo (`EventType.category`) y no se guarda en una columna. | Una sola fuente de verdad y migración más simple. |
| `EventType` | Enum nuevo: EE, PR, LB, TI, IF, SU, EC, PP, TA (académicas) y CONGRESO, CHARLA, TALLER, SESION_LAB, VISITA, OTRO (eventos). Etiquetas en español **dentro del enum**, sin `R`. | Se puede probar en JVM y con kotlinc. La app solo está en español. |
| Columna `subject` | Se queda en la tabla y en la entidad (`val subject: String = ""`, legado, no se muestra). | SQLite de API 26 no tiene `DROP COLUMN`. Recrear la tabla añade riesgo y Room falla si la tabla tiene una columna que la entidad no declara. |
| Columnas nuevas de `events` | `ALTER TABLE ADD COLUMN`. Las NOT NULL llevan `@ColumnInfo(defaultValue = …)` con el **mismo literal** que el `ALTER`. Las nullable no llevan default. | Room valida el `defaultValue` solo si la entidad lo declara. Así, una instalación nueva y una migrada tienen el mismo esquema (comprobado con sqlite-jdbc). |
| Claves foráneas | Ninguna. Al borrar un curso se hace `courseId = NULL` en una transacción de la app. | Añadir una FK a `events` obliga a recrear la tabla. |
| Migración 1→2 | `Migration(1,2)` que delega en `Migration1To2.run(db: MigrationDb, now)` `[puro]`. Sin `fallbackToDestructiveMigration`. | Se prueba en JVM con sqlite-jdbc contra el `2.json` que exporta KSP en CI. Si la validación de Room falla, la transacción de `onUpgrade` se revierte y la base sigue en v1 (no se pierden datos). |
| Verificación de la migración | Test JVM `Migration1To2Test` con `org.xerial:sqlite-jdbc:3.53.4.0` + `com.google.code.gson:gson:2.13.2` (solo `testImplementation`). Compara `PRAGMA table_info/index_list/index_info` de la base migrada con una base creada con los `createSql` de `app/schemas/…/2.json`. CI además imprime el `2.json` en el log y lo sube como artefacto. | Sin tests instrumentados ni Robolectric. Es la misma comprobación que hace Room al abrir la base. |
| Ciclos | Tabla `cycles`; se precarga **2026-2, lunes 24-ago-2026 (epochDay 20689), 16 semanas, actual** tanto en la migración como en `onCreate` (instalación nueva), con el mismo SQL. Se borra `CycleSettings`. | REQ §2. |
| "Hecha" | `status` (PENDING/DONE) + `completedAt`. Completar ya no borra. | REQ §4. |
| Patas | Hechas con `completedAt` dentro de [inicio del ciclo actual − 14 días, fin + 28 días]. | "Hecha en el ciclo actual" con margen para lo que se adelanta o llega tarde. Se calcula en memoria (pocos datos). |
| Notas | Cálculo puro en `GradeMath` con `BigDecimal` y HALF_UP. **Promedio ponderado con 2 decimales** ("14,05"). | REQ §6 deja elegir; 2 decimales caben mejor en el móvil. |
| Tema | `AppSettings.themeMode` (SYSTEM/LIGHT/DARK) en SharedPreferences `centi_settings`. Compose decide `darkTheme`; `enableEdgeToEdge` se vuelve a llamar con `SystemBarStyle.auto(...){ dark }`; `values-night/themes.xml` evita el fogonazo blanco al arrancar. | REQ §1. |
| Recordatorios | Desplazamientos según el peso; `requestCode = eventId*10 + offset` (offsets {1,2,3,7} < 10, siguen siendo únicos). | REQ §9. |
| Centi | Canvas procedural en serpentina (S de filas con giros semicirculares, como el logo); huecos entre segmentos con `BlendMode.Clear` en una capa offscreen. | REQ §7. Los huecos son transparentes sobre cualquier fondo (globo, cabecera morada, oscuro). |
| Iconos nuevos | Vectores propios `ic_grades.xml` (icono "school" de Material) e `ic_syllabus.xml` ("description" de Material). | Sin `material-icons-extended`. |
| Versión | `versionName = "3.0.$versionCode"`. | |

---

## 2. Dependencias, build y CI

`gradle/libs.versions.toml`:
```toml
[versions]
pdfbox-android = "2.0.27.0"
sqlite-jdbc = "3.53.4.0"
gson = "2.13.2"
[libraries]
pdfbox-android = { module = "com.tom-roush:pdfbox-android", version.ref = "pdfbox-android" }
sqlite-jdbc = { module = "org.xerial:sqlite-jdbc", version.ref = "sqlite-jdbc" }
gson = { module = "com.google.code.gson:gson", version.ref = "gson" }
```

`app/build.gradle.kts`:
- `versionName = "3.0.$versionCode"`.
- `implementation(libs.pdfbox.android)` (G4). `testImplementation(libs.sqlite.jdbc)`, `testImplementation(libs.gson)` (G1).
- Dentro de `android { }`:
```kotlin
testOptions {
    unitTests.all {
        it.systemProperty("room.schemaDir", "$projectDir/schemas")
        it.testLogging {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}
```

`app/proguard-rules.pro` (queda así):
```
-keep enum io.github.andru1001.centi.data.** { *; }
# PdfBox-Android (G4)
-keep class com.tom_roush.** { *; }
-dontwarn com.gemalto.jp2.**
-dontwarn javax.naming.**
-dontwarn org.bouncycastle.**
```
Si R8 pide más reglas, copiar las de `app/build/outputs/mapping/release/missing_rules.txt`.

`.github/workflows/android.yml`, añadir tras `./gradlew testDebugUnitTest assembleDebug`:
```yaml
      - name: Esquema Room (revisión)
        if: always()
        run: cat app/schemas/io.github.andru1001.centi.data.AppDatabase/2.json || true
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: room-schemas-${{ github.run_number }}
          path: app/schemas/
          if-no-files-found: ignore
      - name: R8 sin firma (comprueba reglas aunque no haya keystore)
        if: env.HAS_KEYSTORE != 'true'
        run: ./gradlew assembleRelease --stacktrace
```
Opcional (G1): copiar el `2.json` del log de CI a `app/schemas/io.github.andru1001.centi.data.AppDatabase/2.json` y commitearlo para versiones futuras.

---

## 3. Modelo de datos, DAO, repositorios y migración

### 3.1 Enums `[puro]` (`centi/data/`)

```kotlin
enum class EventCategory { ACADEMIC, EVENT }
enum class EventStatus { PENDING, DONE }
enum class ValueKind { NONE, PERCENT, POINTS }          // sin cambios

enum class EventType(val category: EventCategory, val abbr: String, val label: String, val badge: String) {
    EE(ACADEMIC, "EE", "Examen", "EXAMEN"),
    PR(ACADEMIC, "PR", "Práctica", "PRÁCTICA"),
    LB(ACADEMIC, "LB", "Laboratorio calificado", "LABORATORIO"),
    TI(ACADEMIC, "TI", "Trabajo de investigación / proyecto", "TRABAJO"),
    IF(ACADEMIC, "IF", "Informe", "INFORME"),
    SU(ACADEMIC, "SU", "Sustentación / exposición", "SUSTENTACIÓN"),
    EC(ACADEMIC, "EC", "Ejercicio o evaluación continua", "EV. CONTINUA"),
    PP(ACADEMIC, "PP", "Participación", "PARTICIPACIÓN"),
    TA(ACADEMIC, "TA", "Tarea", "TAREA"),
    CONGRESO(EVENT, "", "Congreso", "CONGRESO"),
    CHARLA(EVENT, "", "Charla", "CHARLA"),
    TALLER(EVENT, "", "Taller", "TALLER"),
    SESION_LAB(EVENT, "", "Sesión de laboratorio", "SESIÓN DE LAB"),
    VISITA(EVENT, "", "Visita técnica", "VISITA TÉCNICA"),
    OTRO(EVENT, "", "Otro", "EVENTO");
    val isAcademic: Boolean get() = category == EventCategory.ACADEMIC
    /** "EXAMEN · EE" o "CHARLA" */
    val badgeText: String get() = if (abbr.isEmpty()) badge else "$badge · $abbr"
    companion object {
        val academic = entries.filter { it.isAcademic }
        val events = entries.filter { !it.isAcademic }
    }
}
```
Se borran los `type_*` de `strings.xml`. Todos los usos de `type.labelRes` pasan a `type.label`.

### 3.2 Entidades

`Event` (tabla `events`; se mantienen todos los campos v1 en su orden y se añaden al final):
```kotlin
@Entity(tableName = "events",
        indices = [Index("dueDateEpochDay"), Index("courseId"), Index("status")])
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: EventType,
    /** Legado v1 ("materia"): ya no se muestra ni se edita. */
    val subject: String = "",
    val dueDateEpochDay: Long,
    val dueMinuteOfDay: Int,
    val notes: String,
    val valueKind: ValueKind = ValueKind.NONE,
    val value: Double? = null,
    val valueOf: String = "",
    val createdAt: Long,
    // --- v2 de la base
    val courseId: Long? = null,
    @ColumnInfo(defaultValue = "'PENDING'") val status: EventStatus = EventStatus.PENDING,
    val completedAt: Long? = null,
    val grade: Double? = null,
    @ColumnInfo(defaultValue = "0") val dateEstimated: Boolean = false,
    /** Semana del sílabo (si se importó). */
    val week: Int? = null,
    /** "grupal", "individual", "60% grupal, 40% individual" o "". */
    @ColumnInfo(defaultValue = "''") val modality: String = "",
    /** N.º de la fila del sílabo, para detectar duplicados. */
    val syllabusNumber: Int? = null,
) {
    val dueDate: LocalDate get() = LocalDate.ofEpochDay(dueDateEpochDay)
    val isDone: Boolean get() = status == EventStatus.DONE
}
```

`Course` y `Cycle`:
```kotlin
@Entity(tableName = "courses", indices = [Index("cycleId")])
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cycleId: Long,
    val name: String,
    val shortName: String,
    val code: String,          // "" si no hay
    val credits: Int,
    val colorIndex: Int,       // 0..7
    val createdAt: Long,
)

@Entity(tableName = "cycles")
data class Cycle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startEpochDay: Long,   // lunes de la semana 1
    val weeks: Int,
    val isCurrent: Boolean,
)
```
`@Database(entities = [Event::class, Course::class, Cycle::class], version = 2, exportSchema = true)`. Se añaden `abstract fun courseDao(): CourseDao` y `abstract fun cycleDao(): CycleDao`.

### 3.3 DAO

`EventDao` (se conserva lo de v2 y se añade):
```kotlin
@Query("SELECT * FROM events ORDER BY dueDateEpochDay, dueMinuteOfDay") fun observeAll(): Flow<List<Event>>
@Query("SELECT * FROM events WHERE status = 'PENDING' AND dueDateEpochDay BETWEEN :start AND :end ORDER BY dueDateEpochDay, dueMinuteOfDay")
fun observePendingBetween(start: Long, end: Long): Flow<List<Event>>
@Query("SELECT * FROM events WHERE status = 'PENDING'") suspend fun getAllPending(): List<Event>
@Query("SELECT * FROM events WHERE courseId = :courseId") suspend fun getByCourse(courseId: Long): List<Event>
@Query("UPDATE events SET status = 'DONE', completedAt = :now WHERE id = :id") suspend fun markDone(id: Long, now: Long)
@Query("UPDATE events SET status = 'PENDING', completedAt = NULL, grade = :grade WHERE id = :id") suspend fun markPending(id: Long, grade: Double?)
@Query("UPDATE events SET grade = :grade WHERE id = :id") suspend fun setGrade(id: Long, grade: Double?)
@Query("UPDATE events SET courseId = NULL WHERE courseId = :courseId") suspend fun detachCourse(courseId: Long)
@Insert suspend fun insertAll(events: List<Event>): List<Long>
```
Se quita `observeBetween` (lo sustituye `observePendingBetween`).

`CycleDao`: `observeAll(): Flow<List<Cycle>>` (`ORDER BY startEpochDay DESC`), `observeCurrent(): Flow<Cycle?>` (`WHERE isCurrent = 1 LIMIT 1`), `getCurrent(): Cycle?`, `@Insert insert(c): Long`, `@Update update(c)`, `@Query("UPDATE cycles SET isCurrent = CASE WHEN id = :id THEN 1 ELSE 0 END") setCurrent(id: Long)`.

`CourseDao`: `observeByCycle(cycleId): Flow<List<Course>>` (`ORDER BY createdAt`), `observeAll(): Flow<List<Course>>`, `getById(id): Course?`, `getByCycle(cycleId): List<Course>`, `insert(c): Long`, `update(c)`, `delete(c)`.

### 3.4 Repositorios

`EventRepository(dao, scheduler)`, con el mismo mutex que v2:
- `observeAll()`, `observePendingBetween(start: LocalDate, end: LocalDate)`, `getById(id)`.
- `save(event): Long` → insertar o actualizar; después `scheduler.schedule(saved)` (el scheduler cancela si está DONE).
- `delete(event)` → `scheduler.cancel(id)` + delete (borrado real; solo desde Editar).
- `markDone(event)` (mutex) → `scheduler.cancel(id)`; `dao.markDone(id, now)`.
- `markDoneById(id)` (notificación) → lo mismo.
- `undoDone(original: Event)` (mutex) → `dao.markPending(id, original.grade)`; `scheduler.schedule(original.copy(status = PENDING, completedAt = null))`.
- `setGrade(id, grade: Double?)`.
- `insertAll(events): List<Long>` → inserta y programa cada uno.
- `rescheduleAll()` → `scheduler.rescheduleAll(dao.getAllPending())`.

`CourseRepository(db: AppDatabase, courseDao, cycleDao, eventDao)`:
- `observeCycles()`, `observeCurrentCycle()`, `getCurrentCycle()`, `saveCycle(c): Long`, `setCurrentCycle(id)`.
- `observeCourses(cycleId)`, `observeAllCourses()`, `getCourse(id)`, `saveCourse(c): Long`.
- `deleteCourse(c)` = `db.withTransaction { eventDao.detachCourse(c.id); courseDao.delete(c) }`.
- `findMatch(cycleId, name, code): Course?` → mismo `code` no vacío, o `CourseNames.key(name)` igual.

`AppContainer`: `Room.databaseBuilder(...).addMigrations(MIGRATION_1_2).addCallback(SeedCallback).build()`; `settings = AppSettings(appContext)`; `courseRepository`; quitar `cycleSettings`.

### 3.5 `CourseNames` `[puro]` (`centi/data/CourseNames.kt`)

- `key(s)`: trim, minúsculas, NFD sin marcas diacríticas, espacios colapsados.
- `prettify(s)`: trim, espacios colapsados, primera letra en mayúscula; si más del 70 % de las letras están en mayúscula → tipo frase (primera mayúscula, resto minúsculas, se conservan los romanos `^[IVX]+$`).
- `shortName(name)`:
  1. Si `name.length ≤ 18` → `name`.
  2. `roman` = última palabra si casa con `^[IVX]+$` (se quita de la lista).
  3. `sig` = palabras cuya `key` no está en STOP = {de, del, la, las, los, el, y, e, en, a, al, para, por, con} ni en GENERIC = {fundamentos, introduccion, principios, taller, seminario, topicos, teoria}.
  4. `sig.size == 1` → `sig[0]`; `== 2` → `"${sig[0].take(3)}. ${sig[1]}"`; `≥ 3` → `sig[0]`; si `sig` queda vacío → `name.take(18)`. Se añade `" $roman"` si había. Se capitaliza la primera letra.
  5. Tests: "Tecnología de los materiales" → "Tec. materiales"; "Fundamentos del Planeamiento Urbano y Regional" → "Planeamiento"; "Mecánica de suelos" → "Mecánica de suelos" (18); "Resistencia de materiales" → "Res. materiales"; "Hidráulica" → "Hidráulica"; "Concreto armado I" → "Concreto armado I"; "Análisis estructural II" → "Aná. estructural II".
- `nextColor(used: Set<Int>): Int` = primer índice 0..7 que no está en `used`; si están los 8 → `used.size % 8`.

### 3.6 Migración 1→2 (SQL exacto)

Esquema v1 (Room v2.7, tal como lo creó la app v2; se usa en el test):
```sql
CREATE TABLE IF NOT EXISTS `events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `type` TEXT NOT NULL, `subject` TEXT NOT NULL, `dueDateEpochDay` INTEGER NOT NULL, `dueMinuteOfDay` INTEGER NOT NULL, `notes` TEXT NOT NULL, `valueKind` TEXT NOT NULL, `value` REAL, `valueOf` TEXT NOT NULL, `createdAt` INTEGER NOT NULL);
CREATE INDEX IF NOT EXISTS `index_events_dueDateEpochDay` ON `events` (`dueDateEpochDay`);
```

`centi/data/Migration1To2.kt` `[puro]`:
```kotlin
interface MigrationDb {
    fun execSQL(sql: String, args: Array<Any?> = emptyArray())
    fun query(sql: String, args: Array<Any?> = emptyArray()): List<List<Any?>>
}
object Migration1To2 {
    val SCHEMA_SQL: List<String>        // lista de abajo, en ese orden
    const val SEED_CYCLE_SQL = "INSERT INTO `cycles` (`id`, `name`, `startEpochDay`, `weeks`, `isCurrent`) VALUES (1, '2026-2', 20689, 16, 1)"
    val TYPE_SQL: List<String>
    fun run(db: MigrationDb, now: Long)  // SCHEMA_SQL → SEED_CYCLE_SQL → TYPE_SQL → coursesFromSubjects
}
```
`SCHEMA_SQL`:
```sql
CREATE TABLE IF NOT EXISTS `cycles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `startEpochDay` INTEGER NOT NULL, `weeks` INTEGER NOT NULL, `isCurrent` INTEGER NOT NULL)
CREATE TABLE IF NOT EXISTS `courses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `cycleId` INTEGER NOT NULL, `name` TEXT NOT NULL, `shortName` TEXT NOT NULL, `code` TEXT NOT NULL, `credits` INTEGER NOT NULL, `colorIndex` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)
CREATE INDEX IF NOT EXISTS `index_courses_cycleId` ON `courses` (`cycleId`)
ALTER TABLE `events` ADD COLUMN `courseId` INTEGER
ALTER TABLE `events` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'PENDING'
ALTER TABLE `events` ADD COLUMN `completedAt` INTEGER
ALTER TABLE `events` ADD COLUMN `grade` REAL
ALTER TABLE `events` ADD COLUMN `dateEstimated` INTEGER NOT NULL DEFAULT 0
ALTER TABLE `events` ADD COLUMN `week` INTEGER
ALTER TABLE `events` ADD COLUMN `modality` TEXT NOT NULL DEFAULT ''
ALTER TABLE `events` ADD COLUMN `syllabusNumber` INTEGER
CREATE INDEX IF NOT EXISTS `index_events_courseId` ON `events` (`courseId`)
CREATE INDEX IF NOT EXISTS `index_events_status` ON `events` (`status`)
```
`TYPE_SQL` (CONGRESO y OTRO conservan el nombre):
```sql
UPDATE `events` SET `type` = 'TA' WHERE `type` = 'TAREA'
UPDATE `events` SET `type` = 'EE' WHERE `type` = 'EXAMEN'
```
`coursesFromSubjects(db, now)`:
1. `SELECT TRIM(subject), COUNT(*), MIN(createdAt), MAX(createdAt) FROM events WHERE TRIM(subject) <> '' GROUP BY TRIM(subject)`.
2. Agrupar variantes por `CourseNames.key`. Nombre visible = variante con más apariciones; si empatan, la de mayor `MAX(createdAt)`; luego `CourseNames.prettify`. `firstSeen` = mínimo de `MIN(createdAt)`.
3. Grupos ordenados por `firstSeen`; `colorIndex = posición % 8`.
4. Por grupo: `INSERT INTO courses (cycleId, name, shortName, code, credits, colorIndex, createdAt) VALUES (1, ?, ?, '', 3, ?, ?)` con `(name, CourseNames.shortName(name), color, now)`; `id = query("SELECT last_insert_rowid()")[0][0]`; para cada variante `UPDATE events SET courseId = ? WHERE TRIM(subject) = ?`.

Comprobado en local con sqlite-jdbc: el esquema migrado coincide con el creado con estos `CREATE` (mismo `PRAGMA`).

`centi/data/DbMigrations.kt` (Android):
- `val MIGRATION_1_2 = object : Migration(1, 2) { override fun migrate(db: SupportSQLiteDatabase) = Migration1To2.run(SupportDb(db), System.currentTimeMillis()) }`.
- `class SupportDb(db) : MigrationDb`: `execSQL(sql, args)`; `query` recorre el cursor y lee cada columna según `getType` (NULL/INTEGER→Long/FLOAT→Double/STRING).
- `object SeedCallback : RoomDatabase.Callback() { override fun onCreate(db) = db.execSQL(Migration1To2.SEED_CYCLE_SQL) }`.

**`Migration1To2Test`** (JVM, sqlite-jdbc, `DriverManager.getConnection("jdbc:sqlite::memory:")`, adaptador `JdbcDb : MigrationDb` con `prepareStatement` + `setObject`):
- Datos v1: (`"PC 2"`, EXAMEN, `"Cálculo II"`, createdAt 3, PERCENT 15), (`"TA 1"`, TAREA, `" cálculo ii "`, 1), (`"Lab"`, TAREA, `"Cálculo II"`, 5), (`"Informe"`, TAREA, `"Física"`, 2, POINTS 2), (`"Congreso"`, CONGRESO, `""`, 4), (`"Otro"`, OTRO, `"   "`, 6).
- `schemaMatchesExported2Json`: sin la propiedad `room.schemaDir` → `Assume` (se salta en local); con ella, el archivo debe existir. Leer con Gson `database.entities[].createSql` y `indices[].createSql` (sustituir `${TABLE_NAME}` y `${INDEX_NAME}`), crear una base nueva y comparar como **mapas por nombre** `PRAGMA table_info` (nombre → tipo, notnull, dflt_value, pk) y los índices `index_*` (nombre → unique, columnas) de las tres tablas.
- `dataPreserved`: mismos ids, títulos, fechas, valores y `valueOf`.
- `subjectsBecomeCourses`: 2 cursos; "Cálculo II" (2 apariciones frente a 1) con `colorIndex` 0 y los eventos 1, 2 y 3 apuntando a él; "Física" con `colorIndex` 1; los eventos con subject en blanco tienen `courseId` NULL; `credits` 3; `cycleId` 1.
- `typesMapped`: por id (orden de inserción) EE, TA, TA, TA, CONGRESO, OTRO; `SELECT COUNT(*) FROM events WHERE type NOT IN (<nombres de EventType.entries>)` = 0.
- `cycleSeeded`: `(1, '2026-2', 20689, 16, 1)`.
- `defaults`: `status = 'PENDING'`, `dateEstimated = 0`, `modality = ''`, `completedAt/grade/week/syllabusNumber` NULL.

### 3.7 Ajustes `centi/settings/AppSettings.kt` (sustituye a `CycleSettings.kt`)

SharedPreferences `centi_settings` con un `StateFlow` por clave:
- `themeMode: StateFlow<ThemeMode>` (`enum ThemeMode { SYSTEM, LIGHT, DARK }`, clave `themeMode`, por defecto SYSTEM).
- `weightedReminders: StateFlow<Boolean>` (clave `weightedReminders`, por defecto `true`). Al cambiarlo → `repository.rescheduleAll()` en `applicationScope`.
- `centiHiddenUntil: StateFlow<Long?>` (clave `centiHiddenUntilEpochDay`).
- Se borra la clave antigua `cycleStartEpochDay` (`remove` en el `init`).

### 3.8 `CycleMath` `[puro]` (`centi/academic/CycleMath.kt`)

```kotlin
object CycleMath {
    fun monday(startEpochDay: Long): LocalDate                 // previousOrSame(MONDAY)
    fun rawWeek(startEpochDay: Long, date: LocalDate): Int      // floorDiv(días, 7) + 1 (puede ser ≤ 0)
    fun weekOf(startEpochDay: Long, weeks: Int, date: LocalDate): Int?   // 1..weeks o null
    fun fridayOfWeek(startEpochDay: Long, week: Int): LocalDate // lunes + (week-1)*7 + 4
    fun endDate(startEpochDay: Long, weeks: Int): LocalDate     // lunes + weeks*7 - 1 (domingo)
    fun status(startEpochDay: Long, weeks: Int, today: LocalDate): CycleStatus
    fun legsWindow(startEpochDay: Long, weeks: Int): ClosedRange<LocalDate>   // [lunes-14, fin+28]
}
sealed interface CycleStatus {
    data class Before(val daysUntil: Int) : CycleStatus
    data class During(val week: Int, val progress: Float) : CycleStatus  // progress = (días+1)/(weeks*7)
    data object After : CycleStatus
}
```
Tests: `fridayOfWeek(20689, 3) == 2026-09-11`, `(…, 6) == 2026-10-02`, `(…, 16) == 2026-12-11`; `weekOf(2026-10-09) == 7`; `status(2026-12-15) == After`; `status(2026-08-20) == Before(4)`; `status(2026-08-24) == During(1, 1/112f)`. Se borra `ocr/WeekDates.kt`; sus usos pasan a `fridayOfWeek`.

---

## 4. Tema y colores

### 4.1 Esquemas Material (`ui/theme/Color.kt`, `Theme.kt`)

Claro (v2 + nuevos): primary `#6D28D9`, onPrimary `#FFFFFF`, primaryContainer `#EADDFF`, onPrimaryContainer `#25005A`, secondary `#625B71`, secondaryContainer `#E8DEF8`, tertiary `#7D5260`, background/surface `#FEF7FF`, onBackground/onSurface `#1D1B20`, surfaceVariant `#E7E0EC`, onSurfaceVariant `#49454F`, surfaceContainerLow `#F7F2FA`, surfaceContainer `#F3EDF7`, surfaceContainerHigh `#ECE6F0`, outline `#79747E`, outlineVariant `#CAC4D0`, error `#B3261E`.

Oscuro: primary `#D2BBFF`, onPrimary `#3F008D`, primaryContainer `#5A13C4`, onPrimaryContainer `#EADDFF`, secondary `#CCC2DC`, secondaryContainer `#4A4458`, tertiary `#EFB8C8`, background/surface `#141218`, onBackground/onSurface `#E6E0E9`, surfaceVariant `#49454F`, onSurfaceVariant `#CAC4D0`, surfaceContainerLow `#1D1B20`, surfaceContainer `#211F26`, surfaceContainerHigh `#2B2930`, outline `#938F99`, outlineVariant `#49454F`, error `#FFB4AB`.

### 4.2 Colores propios (`ui/theme/CentiColors.kt`)

```kotlin
@Immutable data class CentiColors(
    val cardFace: Color, val bubbleBg: Color, val bubbleBorder: Color, val bubbleText: Color,
    val highlight: Color, val centiBody: Color, val headerStart: Color, val headerEnd: Color,
    val onHeader: Color, val eventAccent: Color, val eventStripe: Color, val onEventStripe: Color,
    val dark: Boolean,
)
val LocalCentiColors = staticCompositionLocalOf<CentiColors> { error("sin tema") }
```
| Campo | Claro | Oscuro |
|---|---|---|
| cardFace | `#FFFDF9` | `#221E2B` |
| bubbleBg / bubbleBorder / bubbleText | `#FFFFFF` / `#E7E0EC` / `#1D1B20` | `#2B2633` / `#4A4458` / `#E6E0E9` |
| highlight | `#6D28D9` | `#D2BBFF` |
| centiBody | `#6D28D9` | `#D2BBFF` |
| headerStart → headerEnd (cabecera de Notas) | `#6D28D9` → `#8B5CF6` | `#4C1D95` → `#5B21B6` |
| onHeader (texto y Centi sobre la cabecera) | `#FFFFFF` | `#F3EDFF` |
| eventAccent | `#6E6496` | `#C8BEEB` |
| eventStripe / onEventStripe | `#6E6496` / `#FFFFFF` | `#463E66` / `#E6DEFF` |

`CentiTheme(darkTheme, content)` hace `CompositionLocalProvider(LocalCentiColors provides …)` dentro de `MaterialTheme`. Se quita `dynamicColor`.

**8 colores de curso** (`CourseColors.palette[colorIndex]`, en el orden de asignación automática). Contraste comprobado: blanco sobre `light` ≥ 4,7:1; `light` sobre crema ≥ 4,6:1; `dark` sobre `#221E2B` ≥ 7,2:1; `onDarkStripe` sobre `darkStripe` ≥ 7,4:1.

| # | Nombre | light (franja, borde y texto en claro) | dark (borde y texto en oscuro) | darkStripe | onDarkStripe |
|---|---|---|---|---|---|
| 0 | Rojo | `#D7263D` | `#FF8A96` | `#7D1426` | `#FFD9DE` |
| 1 | Azul | `#1E6FD9` | `#8DB8FF` | `#0B3F86` | `#D8E6FF` |
| 2 | Verde | `#0B8457` | `#5FD8A3` | `#00522F` | `#B6F2D3` |
| 3 | Naranja | `#BD4E00` | `#FFB27A` | `#6F2E00` | `#FFDBC8` |
| 4 | Rosa | `#C2337A` | `#FF8DC4` | `#741546` | `#FFD8E9` |
| 5 | Turquesa | `#0B7A8C` | `#5CD2E6` | `#004E5A` | `#BDEFF7` |
| 6 | Ámbar | `#8F6500` | `#E8C25A` | `#4F3800` | `#FFE7A8` |
| 7 | Oliva | `#5B7A0E` | `#B6D96B` | `#344A00` | `#DDF2B0` |

```kotlin
data class CourseColor(val name: String, val light: Color, val dark: Color, val darkStripe: Color, val onDarkStripe: Color) {
    fun accent(dark: Boolean) = if (dark) this.dark else light
    fun stripe(dark: Boolean) = if (dark) darkStripe else light
    fun onStripe(dark: Boolean) = if (dark) onDarkStripe else Color.White
}
```
Helper de UI `accentFor(event, course): Color`: curso → `palette[colorIndex].accent(dark)`; sin curso y académica → `colorScheme.primary`; evento → `eventAccent`.

**Colores de tipo** (`TypeColors.of(type, dark)`, para chips de abreviatura): EE `#C62828`/`#FF8A80`, PR `#B45309`/`#FFC07A`, LB `#A16207`/`#F2CC60`, TI `#1D4ED8`/`#93B4FF`, IF `#0E7490`/`#67D4EA`, SU `#7E22CE`/`#D8B4FE`, EC `#15803D`/`#7EDC9C`, PP `#BE185D`/`#F9A8D4`, TA `#475569`/`#B6C2D3`, eventos `#6E6496`/`#C8BEEB`. Chip: en claro fondo = color y texto blanco; en oscuro fondo = color oscuro y texto `#1D1B20`.

### 4.3 Selector de tema

- `MainActivity`: `val mode by container.settings.themeMode.collectAsStateWithLifecycle()`; `val dark = when (mode) { SYSTEM -> isSystemInDarkTheme(); LIGHT -> false; DARK -> true }`; `LaunchedEffect(dark) { enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { dark }, navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x801B1B1B.toInt()) { dark }) }`; `CentiTheme(darkTheme = dark)`.
- `res/values/themes.xml`: `Theme.Centi` con padre `android:Theme.Material.Light.NoActionBar` y `<item name="android:windowBackground">#FFFEF7FF</item>`. Nuevo `res/values-night/themes.xml`: padre `android:Theme.Material.NoActionBar` y `windowBackground #FF141218`.
- Ajustes: tarjeta "Tema" con `SingleChoiceSegmentedButtonRow` Sistema / Claro / Oscuro.

---

## 5. Completar = hecha, nota, Deshacer, notificación, edición

### 5.1 Flujo
- Nuevo `ui/tasks/CompletionViewModel.kt`, con ámbito de la Activity: se crea con `viewModel(factory = …)` en `CentiNavHost`, **fuera** del `NavHost`.
  - `complete(event)` → `appScope.launch { repository.markDone(event) }`; `_celebration.value = Celebration(event.id, legsAfter)` (`legsAfter` = patas actuales + 1, a partir de un `StateFlow<Int>` de patas que el VM calcula con `observeAll` y el ciclo actual); se limpia a los 8 s.
  - `undo(event)` → `repository.undoDone(event)`; limpia la celebración y `gradePrompt` si es de ese evento.
  - `setGrade(id, grade)`.
  - `gradePrompt: MutableStateFlow<Event?>`.
- `TaskCompletion.kt`: `TaskCompletionHost(host: SnackbarHostState, scope, vm: CompletionViewModel)`. `rememberCompleteTask(): (Event) -> Unit` (sin parámetros):
  1. Háptica `Confirm`. 2. `vm.complete(e)`. 3. Si `e.type.isAcademic && e.valueKind == PERCENT && e.value != null` → `vm.gradePrompt.value = e`. 4. Snackbar `"“${e.title}” hecha · ¡+1 pata!"`, acción "Deshacer", `Long`; si `ActionPerformed` → `vm.undo(e)`.
- `ui/components/GradeDialog.kt`: `AlertDialog` con `CentiView` mini de 48 dp (se añade en G2; en G1 va sin Centi), título "¿Qué nota sacaste?", subtítulo `"${title} · ${ValueFormats.short(event)}"`, `OutlinedTextField` con teclado decimal y etiqueta "Nota (0 a 20)", error "Escribe un número de 0 a 20". Botones "Guardar" y "Luego". Se pinta en `CentiNavHost` cuando `gradePrompt != null`, así sobrevive al cambio de pestaña.
- `GradeInput.parse(text): Double?` `[puro]` (`academic/GradeInput.kt`): trim, coma → punto, `toDoubleOrNull`, dentro de 0..20, redondeo a 2 decimales; "" → null. Tests: "14,5" → 14.5, "20" → 20.0, "0" → 0.0, "21" → null, "-1" → null, "abc" → null, "13.456" → 13.46.
- Notificación: `ReminderReceiver.ACTION_MARK_DONE` → `repository.markDoneById(id)`. `REMIND` no hace nada si el evento es null o está DONE. Etiqueta de la acción: "Hecha".
- `TaskActionsSheet`: botón principal "Marcar como hecha"; en el resumen, curso (punto de color + nombre corto) y `type.badgeText` en vez de `subject`.

### 5.2 Edición (`EditEventScreen` / `EditEventViewModel`)
- **Importante:** al guardar, partir del evento cargado (`loaded.copy(...)`) para no perder `status`, `completedAt`, `grade`, `week`, `modality`, `syllabusNumber`, `courseId` ni `subject`. El `toEvent()` de v2 construye un `Event` nuevo y los borraría.
- Estado nuevo: `category: EventCategory` (por defecto ACADEMIC), `type` (por defecto TA o CONGRESO según la categoría), `courseId: Long?`, `newCourseName: String?`, `gradeText`, `dateEstimated`, `status`, `completedAt`.
- UI, de arriba abajo: sección de foto (como v2, solo al crear) · Título · `SingleChoiceSegmentedButtonRow` Académica / Evento (al cambiar se elige el primer tipo de esa categoría) · `FlowRow` de `FilterChip` con los tipos de la categoría (académicas `"EE · Examen"`, eventos `"Charla"`) · selector de curso (`ExposedDropdownMenuBox`: "Sin curso", cursos del ciclo actual con su punto de color, "Nuevo curso…" que abre `CourseEditDialog`) · fecha y hora; si `dateEstimated`, un `AssistChip` "Fecha estimada (sílabo)". Cambiar la fecha pone `dateEstimated = false` · sección Valor (solo académicas) · campo "Nota" (solo académicas con PERCENT) · Notas · si está DONE, una fila "Hecha el 12 oct" con `TextButton` "Marcar como pendiente" (→ `undoDone`).
- Chips de sugerencias de materia (OCR): tocar uno selecciona el curso con la misma `CourseNames.key`, o propone crearlo con ese nombre (`newCourseName`); se crea al guardar, con `nextColor`, en el ciclo actual.
- Ruta de edición: `editar?eventId={eventId}&pick={pick}` (`pick` = `""` | `"photo"`). Con `pick=photo` y foto en NONE se lanza `PickVisualMedia` una sola vez (`rememberSaveable` con el flag `launched`).
- Papelera con confirmación: igual que en v2 (borrado real).

### 5.3 `SuggestionParser` (adaptarlo a los tipos nuevos)
Los grupos pasan a ser: EE (examen, parcial, final, evaluacion, prueba, quiz), PR (practica calificada, practica, `pc\s?\d`), TA (tarea, entrega, trabajo, informe, proyecto, ensayo, monografia, `\bTA\s?\d*\b` sobre el original), CONGRESO (congreso, conferencia, seminario, simposio, jornada, webinar), CHARLA (charla, ponencia), TALLER (taller, workshop). Mismas reglas de puntuación que en v2. Tests que cambian: 33 "EXAMEN PARCIAL" → [EE]; 34 "Práctica Calificada 2" → [PR]; 35 → [TA]; 36 → [TA]; 37 → [CONGRESO]; 38 contiene CONGRESO y TA; nuevo 39b "Charla: concreto 3D" → [CHARLA].

---

## 6. Recordatorios según el peso

`reminders/ReminderTimes.kt` `[puro]`:
```kotlin
val ALL_REMINDER_OFFSETS = listOf(7, 3, 2, 1)
val REMINDER_TIME: LocalTime = LocalTime.of(9, 0)
fun reminderOffsets(type: EventType, valueKind: ValueKind, value: Double?, weighted: Boolean): List<Int> = when {
    !weighted -> listOf(2, 1)
    !type.isAcademic -> listOf(1)
    valueKind != ValueKind.PERCENT || value == null -> listOf(1)
    value >= 25.0 -> listOf(7, 3, 1)
    value >= 10.0 -> listOf(3, 1)
    else -> listOf(1)
}
fun computeTriggers(dueDate: LocalDate, offsets: List<Int>, now: Instant, zone: ZoneId): List<Pair<Int, Instant>>
```
- `ReminderScheduler(context, notificationHelper, weighted: () -> Boolean)`: `schedule(e)` → `cancelAlarms(e.id)`; si `e.isDone` → `return`; programa `computeTriggers(e.dueDate, reminderOffsets(...), now, zone)`. `cancel` recorre `ALL_REMINDER_OFFSETS` (alarmas y notificaciones). `requestCode(id, offset) = (id*10 + offset).toInt()`, igual que antes.
- `NotificationHelper.show(event, course, offset)`: título offset 7 → `"En una semana: %s"`, 2/3 → `"En %d días: %s"`, 1 → `"Mañana: %s"`. Texto: `listOf(type.badgeText, course?.shortName, ValueFormats.short(event), longDate)` sin vacíos, unidos con " · ". `ReminderReceiver` carga el evento y su curso. Nueva descripción del canal: "Avisos antes de cada carta según su peso".
- Ajustes: interruptor "Avisos según el peso" con subtítulo "Exámenes de 25 % o más: 7, 3 y 1 día antes. Desactivado: 2 y 1 día antes para todo".
- `ReminderTimesTest` (nuevo; zona `America/Lima`, ahora = 2026-10-01 10:00):
  - offsets: EE PERCENT 30 → [7,3,1]; 25 → [7,3,1]; 24.9 → [3,1]; 10 → [3,1]; 9.99 → [1]; null → [1]; POINTS 50 → [1]; CHARLA → [1]; `weighted = false` con EE 30 → [2,1]; con CHARLA → [2,1].
  - triggers: vence 2026-10-20 con [7,3,1] → 10-13, 10-17 y 10-19 a las 09:00 locales; vence 2026-10-04 con [7,3,1] → solo offset 1 (10-03 09:00), porque el de 7 (09-27) y el de 3 (10-01 09:00) ya pasaron; vence 2026-10-02 con [1] → [] (las 09:00 del 10-01 ya pasaron).
  - se mantienen los casos de v2 de cambio de horario (Europe/Madrid) con [2,1].

---

## 7. Mazo, Todas y Calendario

### 7.1 Pestañas y FAB (`CentiNavHost`)
- Rutas: `mazo`, `todas`, `calendario`, `notas`, `curso/{courseId}`, `editar?eventId={eventId}&pick={pick}`, `importar`, `ajustes` (antes `permisos`).
- `NavigationBar`: Mazo (`ic_deck`), Todas (`ic_grid`), Calendario (`Icons.Default.DateRange`), Notas (`ic_grades`).
- FAB en las cuatro pestañas: `FloatingActionButton(shape = RoundedCornerShape(20.dp), containerColor = primary)`, de 64 dp, con un `DropdownMenu` anclado (`Box` alrededor del FAB): "Nueva carta" (`Icons.Default.Add` → `editar`), "Importar sílabo (PDF)" (`ic_syllabus` → `importar`), "Desde foto o PDF" (`ic_image` → `editar?pick=photo`).
- `ic_grades.xml` (24×24, `fillColor #FF000000`): `M5,13.18v4L12,21l7,-3.82v-4L12,17l-7,-3.82zM12,3L1,9l11,6 9,-4.91V17h2V9L12,3z`. `ic_syllabus.xml`: `M14,2H6C4.9,2 4,2.9 4,4v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V8l-6,-6zM16,18H8v-2h8v2zM16,14H8v-2h8v2zM13,9V3.5L18.5,9H13z`.

### 7.2 `TasksViewModel` (Mazo y Todas)
Combina `eventRepository.observeAll()`, `courseRepository.observeAllCourses()`, `observeCurrentCycle()`, `today` y `CompletionViewModel.celebration` (que se pasa desde la UI). Expone:
```kotlin
data class TasksUi(
    val pending: List<Event>, val done: List<Event>,            // done ordenadas por completedAt desc
    val courses: Map<Long, Course>, val cycle: Cycle?, val legs: Int, val today: LocalDate,
    val risks: List<CourseRisk>,                                // de GradeMath (§10)
)
```
Patas = `done.count { completedAt ∈ legsWindow(cycle) }` (la fecha local de `completedAt` en la zona del sistema). Sin ciclo → 0.

### 7.3 Pantalla Mazo (`ui/deck/DeckScreen.kt`)
Columna de arriba abajo (sin `TopAppBar`):
1. **Cabecera** (`DeckHeader.kt`), fila con padding horizontal de 24 dp: `Text("centi", fontSize = 34.sp, fontWeight = Black, letterSpacing = (-1).sp, color = primary)` + `IconButton` de Ajustes (engranaje, o aviso rojo si falta un permiso, como v2).
2. **Línea del ciclo**: a la izquierda un `AnnotatedString` con "**Semana 7** de 16 · ciclo 2026-2" (`Before` → "El ciclo 2026-2 empieza en 5 días"; `After` → "Ciclo 2026-2 terminado"; sin ciclo → "Configura tu ciclo en Ajustes"); a la derecha "carta 1 de 9". Debajo, `LinearProgressIndicator(progress = { p })` de 6 dp, con esquinas redondeadas y color primary (`Before` → 0; `After` → 1).
3. **Chips de filtro** (`LazyRow`, 8 dp entre chips): "Todos" (punto primary), un chip por cada curso del ciclo actual que tenga al menos una pendiente (punto del color del curso + `shortName`) y "★ Eventos" si hay eventos pendientes. Seleccionado: fondo = acento al 14 % y borde de 1,5 dp del acento; si no, borde `outlineVariant`. Selección única y `rememberSaveable` con la clave (`"all"`, `"events"`, `"course:<id>"`). Si el filtro se queda vacío → vuelve a "all".
   `DeckFilter.kt` `[puro]`: `sealed interface DeckFilter { All; Events; Course(id) }`, `fun matches(courseId: Long?, isAcademic: Boolean): Boolean`, `toKey()` y `fromKey()`. Test: Events solo coincide con `!isAcademic`; Course(3) solo con `courseId == 3`.
4. **Zona del mazo** (`weight(1f)`, padding horizontal de 24 dp y superior de 8 dp): ver §7.4.
5. **Fila de Centi** (alto 96 dp, padding de 12 dp a la izquierda y **88 dp a la derecha**, por el FAB): `CentiView` mini de 72×64 dp (6 segmentos, todas las patas dibujadas, accesorio según las patas reales, `celebrateKey` = id de la celebración) + `CentiBubble` (`weight(1f)`).
- Vacío (n = 0): en lugar del mazo, Centi grande de 160×110 dp centrado y debajo el globo con el mensaje EMPTY de `CentiSpeech`. La fila de Centi no se muestra.
- `today` se refresca en ON_RESUME, igual que en v2.

### 7.4 Pila vertical y animación (`DeckState`, `DeckCard`)
Constantes:
```kotlin
STRIPE = 28.dp; MAX_BACK = 4; SCALE_STEP = 0.035f
THROW_DISTANCE_FRACTION = 0.30f; THROW_VELOCITY = 800.dp /*por s*/; MIN_FLING = 24.dp
OUT_MS = 150; RETURN_MS = 260; ROTATION_FACTOR = 18f; MAX_ROTATION = 20f
```
- `ids` = pendientes filtradas, ordenadas por fecha; `DeckOrder` (`resolveTopIndex`, `visibleIds`, `nextIndex`) sin cambios. `visible = visibleIds(ids, topIndex, MAX_BACK + 2)`.
- `back = min(n - 1, MAX_BACK)`; reserva superior `animateDpAsState(back * STRIPE)`. La carta frontal ocupa desde esa reserva hasta el final de la zona.
- Cada carta se pinta con el **mismo tamaño** que la frontal, con `key(id)`, `zIndex(-d)` y `graphicsLayer { transformOrigin = TransformOrigin(0.5f, 0f) … }`:
  - `p` = progreso del relevo = `if (phase == RETURN) 1f else min(1f, |offset.x| / throwDistance)`.
  - Profundidad visual `dv = d - p` para d ≥ 1: `translationY = -dv * STRIPE`, `scale = 1 - SCALE_STEP * dv`; la carta con `d == MAX_BACK + 1` usa `alpha = p`.
  - d = 0 (frontal): `translationX/Y = offset`, `rotationZ = (x / ancho * 18).coerceIn(-20, 20)`; durante el arrastre su `transformOrigin` es `(0.5f, 1f)`, como en v2.
- **Cara frente a franja**: cada carta es un `Box` con dos capas, `DeckCardFace` y `DeckStripe`, y `faceAlpha` se lee en `graphicsLayer` (sin recomponer): d = 0 → 1; d = 1 → `p`; d ≥ 2 → 0. La franja usa `alpha = 1 - faceAlpha`.
- **Lanzar "hacia atrás"** (`DeckState` gana `phase: IDLE | DRAGGING | OUT | RETURN`, `returnProgress = Animatable(0f)` y `throwSign`):
  1. OUT: `offset.animateTo(Offset(sign * 0.62f * ancho, y + v.y * 0.1f), tween(OUT_MS, easing = FastOutLinearInEasing))`.
  2. RETURN: la carta lanzada pasa a `zIndex(-100f)` (detrás de todas) y `returnProgress.animateTo(1f, tween(RETURN_MS, easing = FastOutSlowInEasing))`; con `q = returnProgress`: `translationX = lerp(sign*0.62*ancho, 0, q)`, `translationY = lerp(offset.y, -target*STRIPE, q)` con `target = min(n - 1, MAX_BACK)`, `scale = lerp(1, 1 - SCALE_STEP*target, q)`, `rotationZ = lerp(rot, 0, q)`, `faceAlpha = if (target == 0) 1f else 1 - q`, `alpha = if (n - 1 > MAX_BACK) 1 - q else 1f`, `transformOrigin = (0.5f, 0f)`.
  3. Al terminar, en la misma corrutina y sin suspender: `onThrown()` (avanza `topId`) → `offset.snapTo(Zero)`, `returnProgress.snapTo(0f)`, `phase = IDLE`. La carta lanzada queda ya en la profundidad `n - 1`, justo donde terminó la animación.
  - `onDragStart` durante OUT/RETURN: termina al instante (cancelar el job, `onThrown()` y `snapTo`), como v2. `isIdle = phase == IDLE && offset == Zero`. `throwNow()` (accesibilidad) usa la misma secuencia. Con n = 1, `target = 0`: la carta vuelve al centro con su cara (sustituye la animación de entrada de v2).
  - Gestos, `detectTapGestures`, `semantics` y acciones de accesibilidad: igual que v2 ("Pasar a la siguiente", "Marcar como hecha").
- **`DeckStripe(event, course)`**: `Surface(shape = RoundedCornerShape(20.dp), color = stripe(dark))`, tamaño completo, con una `Row` arriba de 28 dp y padding horizontal de 16 dp: `Text("$corto · $titulo", 14.sp, Bold, onStripe, maxLines 1, Ellipsis, weight 1f)` + `Text(derecha, 14.sp, Bold)`. `corto` = `course.shortName`, "★ Evento" en eventos o "Sin curso". `derecha` = "15%" / "2p" / día abreviado ("jue") en eventos / "" en académicas sin valor. Elevación de sombra 2 dp.
- **`DeckCardFace(event, course, today, cycle)`** (carta de casino):
  - `Surface(shape = RoundedCornerShape(20.dp), color = cardFace, border = BorderStroke(2.dp, acento), shadowElevation = 8.dp)`; dentro, un marco interior con padding de 10 dp: `Box(Modifier.fillMaxSize().border(1.dp, acento.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).padding(18.dp))`.
  - Arriba a la izquierda (`Alignment.TopStart`): cuadrado de 12 dp (radio 3 dp) del acento + nombre completo del curso (`titleSmall`, Bold, acento, una línea, `widthIn(max = 65 %)`); sin curso → "Sin curso"; evento → "Evento".
  - Esquina superior derecha (`TopEnd`), columna alineada a la derecha: `ValueFormats.corner(event)` → `big` (40 sp, ExtraBold, acento, `lineHeight` 40 sp) y debajo `small` (11 sp, Medium, acento).
  - Esquina inferior izquierda (`BottomStart`): el mismo bloque con `Modifier.rotate(180f)`.
  - Centro (`Column` con `Alignment.CenterStart` y padding vertical de 72 dp para no pisar las esquinas): insignia `type.badgeText` (fondo acento, texto blanco, o `#1D1B20` en oscuro; `labelLarge` Bold, `letterSpacing` 1,5 sp, radio 6 dp, padding 10×4 dp) · título (`headlineMedium`, ExtraBold, máx. 4 líneas) · `"${DateFormats.cardDate(date)} · Semana ${w}"` (`bodyLarge`, `onSurfaceVariant`; sin " · Semana" fuera del ciclo) · si `dateEstimated`, la etiqueta "Fecha estimada" (`labelMedium`, borde `outline`) · `DateFormats.relativeDue` (`titleLarge`, Bold; color = acento, o `error` si está vencida).
- `ValueFormats` pasa a su propio archivo `util/ValueFormats.kt` `[puro]` (solo parámetros simples). Las sobrecargas que reciben `Event` van en `ui/components/EventFormats.kt`. `util/DateFormats.kt` queda `[puro]` (ya no contiene `ValueFormats`).
  - `corner(kind, value, valueOf, isAcademic, abbr): Pair<String, String>`: PERCENT → (`"${n}%"`, `valueOf.ifBlank { "de la nota" }`); POINTS → (`"${n}p"`, `valueOf.ifBlank { "puntos" }`); académica sin valor → (`abbr`, "sin peso"); evento → ("★", "Evento").
  - `short(...)`: "15%" / "2p" / "". `label(...)` de v2 pasa a "15% · nota de EVC" (sin espacio antes de %, como en la maqueta).
- `DateFormats`: añadir `cardDate(d)` = "Viernes 9 de octubre" (día de la semana con mayúscula inicial y sin coma) y `weekdayShort(d)` = "jue".

### 7.5 Todas y Calendario
- `TaskTile`: la barra izquierda usa `accentFor(event, course)`; segunda línea `"${course.shortName} · ${type.abbr}"` (o `type.label` en eventos); el resto como v2. Para DONE: icono `Check`, título con `alpha` 0,6 y "Hecha · nota 15" si tiene nota. Se borra `EventType.color()`.
- `AllTasksScreen`: `FilterChip` "Mostrar hechas" en la `TopAppBar`. Las secciones de v2 son solo de pendientes; si el chip está activo, se añade la sección "Hechas" al final. Contador: "12 pendientes".
- `CalendarViewModel`: `observePendingBetween` + mapa de cursos. `MonthGrid` dibuja hasta 3 puntos con los colores distintos (`accentFor`) de las cartas de ese día. Las filas usan `TaskTile` con el color del curso.

---

## 8. Centi procedural

### 8.1 Geometría `[puro]` (`centi/CentiLayout.kt`)
```kotlin
data class SpinePoint(val x: Float, val y: Float, val angle: Float)   // angle = tangente (rad) en sentido cabeza→cola
data class CentiGeometry(val s: Float, val head: SpinePoint, val segments: List<SpinePoint>, val rows: Int)
object CentiLayout {
    const val MIN_SEGMENTS = 3; const val MAX_SEGMENTS = 50; const val MINI_SEGMENTS = 6
    fun segmentsFor(legs: Int): Int = ((legs + 1) / 2).coerceIn(MIN_SEGMENTS, MAX_SEGMENTS)
    fun layout(segments: Int, width: Float, height: Float): CentiGeometry
    fun pointAt(t: Float, …): SpinePoint      // usada por layout; también la usa la animación
}
```
Proporciones en función de `s` (distancia entre centros de segmentos): semiejes del segmento `a = 0.62s` (a lo largo de la columna) y `b = 0.80s` (perpendicular); radio de la cabeza `R = 0.95s`; pierna de 0.75s; antena de 1.1s; `rowPitch = 2.3s`; radio de giro `r = 1.15s`.

Serpentina (como el logo: cabeza abajo a la izquierda mirando a la izquierda, fila 0 hacia la derecha, giro, fila 1 hacia la izquierda…):
1. `s` parte de `min(height / 2.6, width / 6)` y baja en pasos de 0,25 px hasta que cabe: `x0 = r + s`, `x1 = width - r - s`, `Lrow = x1 - x0` (debe ser > 2s), longitud necesaria `L = (segments + 1.5) * s`, filas `R` = mínimo con `R*Lrow + (R-1)*π*r ≥ L`, alto `(R-1)*rowPitch + 2.6s ≤ height`.
2. Fila k: `y_k = y0 - k*rowPitch` con `y0 = height - 1.7s - margen`, donde `margen = (height - altoNecesario) / 2`. Las filas pares van de `x0` a `x1` y las impares de `x1` a `x0`. Giro tras una fila par: semicírculo de centro `(x1, y_k - r)` por la derecha; tras una impar: centro `(x0, y_k - r)` por la izquierda. Con `R == 1` se centra en horizontal: desplazar `x0` para que la longitud usada quede centrada.
3. Cabeza en `t = 0`; segmento i (1..N) en `t = (0.9 + i) * s`.
Valores de referencia comprobados: 200×110 con N = 50 → s ≈ 11,6, 4 filas; 72×64 con N = 6 → s ≈ 11,4, 2 filas; 200×110 con N = 3 → s ≈ 22,6, 1 fila.
**`CentiLayoutTest`**: para N en 3..50 y tamaños (72,64), (132,96), (200,110), (320,160): todos los centros quedan dentro de `[0.8s, W-0.8s] × [0.8s, H-0.8s]`, `s > 0`, distancia entre centros consecutivos = s ± 1 %, mismo resultado si se llama dos veces. Además, `segmentsFor(0) == 3`, `segmentsFor(35) == 18` y `segmentsFor(250) == 50`.

### 8.2 Accesorios `[puro]` (`centi/Accessories.kt`)
`enum class Hat { NONE, CAP, HARD_HAT, MORTARBOARD }`; `data class Accessories(val hat: Hat, val glasses: Boolean)`; `accessoriesFor(legs)`: hat = MORTARBOARD si ≥ 100, HARD_HAT si ≥ 50, CAP si ≥ 25, NONE si no; `glasses = legs ≥ 75`. Test con 0, 24, 25, 49, 50, 74, 75, 99, 100 y 140.

### 8.3 Dibujo (`centi/CentiView.kt`)
```kotlin
@Composable fun CentiView(
    legs: Int, modifier: Modifier,
    segments: Int? = null,           // null → segmentsFor(legs); mini → MINI_SEGMENTS
    drawnLegs: Int? = null,          // null → min(legs, 2*segments); mini → 2*segments
    bodyColor: Color = LocalCentiColors.current.centiBody,
    celebrateKey: Long = 0L, animate: Boolean = true,
)
```
- `Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; translationY = jump; scaleX = pop; scaleY = pop })`. La geometría se calcula con `remember(segments, size)`.
- Orden de dibujo, con `n̂` = normal de cada punto que apunta hacia abajo (componente y > 0; en los giros, la normal radial hacia fuera) y `τ` = tangente:
  1. **Patas**: el segmento i lleva la pata delantera si `2i - 1 ≤ drawnLegs` y la trasera si `2i ≤ drawnLegs`. Cadera `= c + n̂*0.7b ± τ*0.25a`; rodilla `= cadera + n̂*0.4s + τ*(0.12s*sin(φ*2 - i*0.9))`; pie `= rodilla + n̂*0.35s - τ*0.1s`. Dos `drawLine` con trazo 0.16s y `StrokeCap.Round` (sin `Path`, para no asignar memoria en cada frame).
  2. **Segmentos** de la cola a la cabeza (i = N..1): centro desplazado por la ondulación `n̂ * 0.06s * sin(φ - i*0.8)`; `withTransform({ rotate(deg(angle), c) }) { drawOval(Color.Black, …, style = Stroke(0.14s), blendMode = BlendMode.Clear); drawOval(bodyColor, topLeft = c - (a, b), size = (2a, 2b)) }`. El óvalo de `Clear` es lo que deja el hueco que separa cada segmento del anterior.
  3. **Cabeza**: círculo de `Clear` (trazo 0.14s) y círculo de radio R. Dirección de la mirada `f` = −tangente en t = 0.
  4. **Ojo** en `e = h + f*0.35R + up*0.1R` (`up = (0,-1)`): óvalo de `Clear` de radios `(0.3R, 0.3R*blink)` y pupila de radio 0.13R en `bodyColor` (no se dibuja si `blink < 0.3`).
  5. **Sombrero** (§8.4).
  6. **Antenas**: bases `h + up*0.75R + f*0.25R` y `h + up*0.75R - f*0.15R` (con sombrero, suben 0.5R); puntas `base + normalize(f*0.45 + up*0.9) rotado ±8° (± oscilación de 6°·sin(φ))` × 1.1s; trazo 0.14s con extremo redondo y bolita de radio 0.18s.
  7. **Lentes** (si `glasses`): circunferencia de radio 0.45R alrededor del ojo, trazo 0.1R; puente de `e + f*0.45R` a `e + f*0.75R`; patilla de `e - f*0.45R` a `h - f*0.9R`, trazo 0.08R; color `#1F1A2E`.
- **Animaciones** (`animate = false` → φ = 0, sin parpadeo ni salto):
  - `φ` con `rememberInfiniteTransition().animateFloat(0f, 2π, infiniteRepeatable(tween(2400, easing = LinearEasing)))`.
  - Parpadeo: `LaunchedEffect(Unit) { val rnd = Random(42); while (true) { delay(2500 + rnd.nextLong(3500)); blink.animateTo(0.1f, tween(70)); blink.animateTo(1f, tween(90)) } }`.
  - Salto: `LaunchedEffect(celebrateKey) { if (celebrateKey != 0L) { launch { jump.animateTo(-0.22f*alto, tween(160)); jump.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 300f)) }; pop.animateTo(1.08f, tween(140)); pop.animateTo(1f, spring(0.5f, 400f)) } }`.

### 8.4 Sombreros (h = centro de la cabeza, R, f.x = ±1)
- **CAP** `#F59E0B`: cúpula = media elipse superior de centro `(hx, hy - 0.7R)` y radios `(0.85R, 0.55R)` (`drawArc` 180°→360° con `useCenter = true`); visera = óvalo de centro `(hx + f.x*0.85R, hy - 0.7R)` y tamaño `0.9R × 0.22R`, en `#D97706`.
- **HARD_HAT** `#FACC15`: medio círculo superior de centro `(hx, hy - 0.65R)` y radio 0.95R; ala = `drawRoundRect` desde `(hx - 1.25R, hy - 0.72R)` con tamaño `2.5R × 0.2R` y radio 0.1R; cresta = rectángulo desde `(hx - 0.09R, hy - 1.55R)` de `0.18R × 0.9R`. Ala y cresta en `#EAB308`.
- **MORTARBOARD** `#1F1A2E`: base = rectángulo desde `(hx - 0.6R, hy - 1.05R)` de `1.2R × 0.45R`; tablero = rombo `(hx-1.3R, hy-1.05R)`, `(hx, hy-1.35R)`, `(hx+1.3R, hy-1.05R)`, `(hx, hy-0.8R)` (`Path` con `remember`, solo se trasladan sus puntos); borla = línea de `(hx, hy-1.08R)` a `(hx - f.x*1.1R, hy-0.9R)`, de ahí hacia abajo hasta `hy - 0.45R`, más una cuenta de radio 0.12R, en `#FBBF24`.

### 8.5 Globo (`centi/CentiBubble.kt`)
`Surface(shape = RoundedCornerShape(16.dp), color = bubbleBg, border = BorderStroke(1.dp, bubbleBorder))` con padding de 12×10 dp y `Text` `bodyMedium` de máx. 3 líneas con Ellipsis. El `AnnotatedString` pinta `highlight` (subcadena) en `LocalCentiColors.highlight` y SemiBold. `combinedClickable(onClick = siguiente, onLongClick = ocultar)` sobre el globo **y** sobre Centi.
- Tocar → `tapIndex++` (`rememberSaveable`) → `CentiSpeech.message(ctx, tapIndex)`.
- Pulsación larga → `settings.setCentiHiddenUntil(today.toEpochDay())`, Snackbar "Centi se calla hasta mañana". El globo se oculta mientras `hiddenUntil >= today`; Centi sigue visible.

---

## 9. `CentiSpeech` `[puro]` (`centi/CentiSpeech.kt`)

```kotlin
data class SpeechTask(val title: String, val courseShort: String?, val type: EventType, val due: LocalDate,
                      val weightPercent: Double?)               // solo PERCENT
data class CourseRisk(val courseShort: String, val needed: Double)   // necesita X (0 < X ≤ 20) en lo que falta
data class SpeechContext(val now: LocalDateTime, val pending: List<SpeechTask>, val legs: Int,
                         val justCompletedLegs: Int?, val risks: List<CourseRisk>)
data class CentiMessage(val key: String, val text: String, val highlight: String? = null)
object CentiSpeech {
    fun messages(ctx: SpeechContext): List<CentiMessage>      // por prioridad; la última siempre es GREETING
    fun message(ctx: SpeechContext, tapIndex: Int = 0): CentiMessage = messages(ctx).let { it[Math.floorMod(tapIndex, it.size)] }
    internal fun pick(variants: List<String>, date: LocalDate, key: String): String =
        variants[Math.floorMod(date.toEpochDay().toInt() * 7 + key.hashCode(), variants.size)]
}
```
`today = now.toLocalDate()`. `{t}` = título entre « », y `highlight` = ese título. `{w}` = `ValueFormats.number(peso)`. `{p}` = `" (vale {w}%)"` si tiene peso, o "". `{c}` = `" de " + courseShort` si hay curso. El número de la nota necesaria `{x}` se formatea con 1 decimal y coma, sin ",0".

| Prioridad | key | Condición | Variantes |
|---|---|---|---|
| 1 | MILESTONE | `justCompletedLegs ∈ {25,50,75,100}` | 25: "¡25 patas, jefe! Me gané una gorra." · "¡Llegamos a 25! Mira mi gorra nueva." — 50: "¡50 patas! Ya tengo casco de ingeniero, jefe." · "¡Medio camino! 50 patas y casco puesto." — 75: "¡75 patas! Con estos lentes veo todo clarito." · "75 patas, jefe. Ahora con lentes de estudioso." — 100: "¡100 patas, jefe! Birrete puesto: somos un ciempiés completo." · "¡Cien! Ya me puedo graduar, jefe." |
| 2 | DONE | `justCompletedLegs != null` | "¡Una pata más! Van {n}." · "¡Bien ahí, jefe! Ya van {n} patas." · "Hecho. {n} patas y contando." |
| 3 | OVERDUE | hay pendientes con `due < today` (la más antigua) | "Ojo, jefe: {t} se venció {rel}. ¿Ya la hiciste?" · "{t} sigue pendiente desde {rel}. Márcala si ya está." (`rel` = "ayer" / "hace N días") |
| 4 | TODAY | la primera con `due == today` | "Hoy toca {t}{p}. ¡Tú puedes, jefe!" · "Para hoy: {t}{p}. ¡A darle!" |
| 5 | TOMORROW | la primera con `due == today+1` | "Mañana es {t}{p}. ¿Le damos una revisada hoy?" · "Jefe, mañana toca {t}{p}." |
| 6 | BIG_EXAM | `type == EE`, peso ≥ 25 y `due` en [today+2, today+7] (la primera) | "{t}{c} vale {w}% y es en {d} días. ¿Repasamos?" · "Se viene {t} ({w}%) en {d} días. ¡Con calma y constancia, jefe!" |
| 7 | RISK | `risks` no vacío (el de mayor `needed`) | "En {curso} necesitas {x} en lo que falta, ¡a darle!" · "{curso} está apretado: te falta un {x} de promedio. ¡Vamos, jefe!" (highlight = curso) |
| 8 | WEEK | la primera con `due` en (today+1, domingo de esta semana] | con peso: "¿Qué haremos hoy, jefe? Esta semana toca {t}. ¡Vale {w}%!" · "Esta semana toca {t}. ¡Vale {w}%!"; sin peso: "Esta semana toca {t}." |
| 9 | FREE_WEEK | hay pendientes y ninguna en [today, today+7] | "Semana tranquila: lo próximo es {t}, {rel}." · "Nada para estos días. Lo siguiente: {t}." (`rel` = `relativeDue` en minúscula) |
| 10 | EMPTY | no hay pendientes | "Nada pendiente. ¿Un descanso, jefe?" · "Mazo vacío. Disfruta, jefe." · "Todo al día. ¡Así me gusta!" |
| 11 | GREETING | siempre | 5–11 h: "¡Buenos días, jefe! ¿Qué haremos hoy?" · "¡Arriba, jefe! Un día más, una pata más." — 12–18 h: "¿Qué haremos hoy, jefe?" · "Buenas tardes, jefe. ¿Repasamos el mazo?" — 19–4 h: "Buenas noches, jefe, ¿algo para mañana?" · "Ya es tarde, jefe. Mañana seguimos." |

`risks` sale de `GradeMath` (§10): cursos del ciclo actual con nota pendiente y `13.0 < needed ≤ 20.0`.

**`CentiSpeechTest`** (now = 2026-10-06T15:00, martes):
- Vencida el 10-04 + vence hoy → `messages[0].key == "OVERDUE"`, texto que contiene "hace 2 días" y `highlight` = título; `messages[1].key == "TODAY"`.
- Solo "Examen Escrito 2" EE 30 % el 10-10 → BIG_EXAM, contiene "30%" y "4 días".
- `justCompletedLegs = 35` → DONE, contiene "35"; con 25 → MILESTONE, contiene "gorra".
- Sin pendientes → EMPTY y luego GREETING; a las 08:00 el saludo contiene "Buenos días"; a las 21:00, "Buenas noches".
- `risks = [CourseRisk("Suelos", 14.0)]` → contiene "Suelos" y "14" (y no "14,0").
- Determinismo: el mismo contexto da el mismo texto; `message(ctx, 1)` es `messages[1]`; `message(ctx, size)` es `messages[0]`.
- Rotación: para EMPTY, entre los 7 días siguientes aparecen al menos 2 variantes distintas.

---

## 10. Notas, cursos y ciclos

### 10.1 `GradeMath` `[puro]` (`academic/GradeMath.kt`)
```kotlin
data class Eval(val weight: Double, val grade: Double?)           // solo académicas PERCENT con valor
data class CourseGrades(val accumulated: Double, val evaluatedWeight: Double, val pendingWeight: Double,
                        val totalWeight: Double, val final: Double?, val rounded: Int?, val passed: Boolean?,
                        val needed: Double?)
object GradeMath {
    const val PASS = 10.5
    fun course(evals: List<Eval>): CourseGrades
    fun round2(x: Double): Double = BigDecimal.valueOf(x).setScale(2, RoundingMode.HALF_UP).toDouble()
    fun roundHalfUp(x: Double): Int = BigDecimal.valueOf(round2(x)).setScale(0, RoundingMode.HALF_UP).toInt()
    fun neededToPass(accumulated: Double, pendingWeight: Double): Double?   // null si pendingWeight == 0
    fun weightedAverage(items: List<Pair<Int, Int>>): Double?                // (redondeada, créditos); null si vacío
    fun format2(x: Double): String                                           // "14,70"
    fun format1(x: Double): String                                           // "9,8"; "14" si es entero
}
```
- `accumulated = round2(Σ grade*weight/100)` sobre las que tienen nota. `evaluatedWeight` = Σ pesos con nota; `pendingWeight` = Σ pesos sin nota; `totalWeight` = Σ pesos.
- `final = accumulated` solo si `pendingWeight == 0` y `totalWeight > 0`; `rounded = roundHalfUp(final)`; `passed = final >= 10.5`.
- `needed = round1((10.5 - accumulated) / (pendingWeight / 100))` si `pendingWeight > 0`.
- `weightedAverage = round2(Σ rounded*credits / Σ credits)`.
- Las de puntos no entran en `Eval`: solo se listan.

**`GradeMathTest`** (los datos del Excel con nombres genéricos):
- A (3 cr): (15,13) (25,19) (20,19) (10,15) (30,9) → `final 14.70`, `rounded 15`.
- B (4 cr): (15,14) (20,10) (20,7) (20,10) (25,14) → 11.00, 11.
- C (4 cr): (25,7) (25,11) (10,17) (15,17) (25,14) → 12.25, 12.
- D (3 cr): (5,15) (20,11) (5,17) (20,11) (20,18) (30,11) → 12.90, 13.
- E (3 cr): (5,19) (35,13) (5,17) (20,18) (35,19) → 16.60, 17.
- F (3 cr): (25,15) (25,17) (25,19) (25,19) → 17.50, 18.
- `weightedAverage([(15,3),(11,4),(12,4),(13,3),(17,3),(18,3)]) == 14.05` y `format2 → "14,05"`.
- `needed`: acumulado 4.2 con 70 pendiente → 9.0; 11.0 con 30 → negativo (≤ 0); 2.0 con 40 → 21.3 (> 20); 0 pendiente → null.
- `passed`: 10.5 → true; 10.49 → false. Pesos que suman 95 → `totalWeight == 95.0`.

`GradeMessages.courseLine(g: CourseGrades, pendingCards: Int): String` `[puro]`:
- `totalWeight == 0` o ninguna nota → `"Aún sin notas · $pendingCards cartas pendientes"` (singular "1 carta pendiente").
- Con pendiente: `"${pct(evaluated)}% evaluado · "` +
  - `needed ≤ 0` → "¡Ya aprobaste, jefe!"
  - `needed > 20` → "ni con 20 en lo que falta llegas. Habla con tu profe, jefe."
  - si no → "necesitas **{format1(needed)}** en lo que falta para aprobar" (se devuelve también la subcadena que va en negrita).
- Todo evaluado → `"Nota final ${format2(final)} · Aprobado"` o `"Desaprobado"`.
- Aviso aparte: `weightWarning(total) = if (abs(total - 100) > 0.01) "Los pesos suman ${number(total)}%" else null`.
Tests: un caso por rama.

### 10.2 Pantalla Notas (`ui/grades/GradesScreen.kt` + `GradesViewModel`)
- `GradesViewModel` combina el ciclo actual, sus cursos, `observeAll()` y las patas → `GradesUi(cycle, cards: List<CourseCardUi>, average: Double?, averageCount: Int, legs: Int)`. `CourseCardUi(course, grades: CourseGrades, line, boldPart, warning, pendingCards, progress = evaluatedWeight / max(totalWeight, 100))`.
- Evaluaciones de un curso = eventos con `courseId == course.id`, `type.isAcademic`, `valueKind == PERCENT` y `value != null` (pendientes y hechas). Cartas pendientes = todas las pendientes del curso.
- Pantalla: `TopAppBar` "Notas" (con subtítulo "ciclo 2026-2") y acción "+" (→ `CourseEditDialog` para crear).
  - **Cabecera** (`Card` con `Brush.linearGradient(headerStart, headerEnd)`, radio 24 dp, padding 20 dp): fila con `CentiView(legs, Modifier.size(132.dp, 96.dp), bodyColor = onHeader, celebrateKey = …)` y una columna con "34 / 100" (`displaySmall`, Black, onHeader; si legs > 100, "100+" y debajo "¡140 patas!") y "patas de Centi este ciclo. Cada carta hecha le da una pata." (`bodyMedium`). Debajo, separador al 20 % y la fila "Promedio ponderado" + `format2(average)` (`headlineSmall`, Bold) o "—" con "Aparece cuando un curso tenga todas sus notas".
  - **Tarjetas de curso** (`LazyColumn`, 12 dp entre ellas): `Card` con barra izquierda de 5 dp del acento; nombre (`titleMedium`, Bold) + `"${credits} cr"`; a la derecha `format2(accumulated)` en el acento (`titleLarge`, Bold), o "–" sin notas; `LinearProgressIndicator(progress)` en el acento con track `surfaceVariant`; línea de mensaje (`bodyMedium`, `onSurfaceVariant`, con el número en negrita); aviso de pesos en `error`. Toque → `curso/{id}`.
  - Sin ciclo o sin cursos: Centi + "Aún no hay cursos. Importa un sílabo o toca + para crear uno."

### 10.3 Pantalla de curso (`ui/grades/CourseDetailScreen.kt` + `CourseDetailViewModel(courseId)`)
- `TopAppBar` con el nombre corto; acciones: editar (`CourseEditDialog`) y papelera (`AlertDialog` "¿Borrar el curso? Sus cartas quedarán sin curso." → `deleteCourse` → volver atrás).
- Resumen: acumulado, % evaluado, mensaje, nota final y redondeada ("14,70 → 15 · Aprobado") y aviso de pesos.
- Lista de evaluaciones ordenadas por fecha. Cada fila: chip con `abbr` (`TypeColors`), título (una línea), "Sem. N" (`CycleMath.weekOf`), un `OutlinedTextField` compacto para el peso (72 dp, sufijo "%") y otro para la nota (72 dp, `placeholder` "—"). Se guarda con el `ImeAction.Done` o al perder el foco: peso → `save(event.copy(value = …))`; nota → `setGrade(id, GradeInput.parse(..))`; si el texto no es válido, error en el campo y no se guarda. Una pendiente lleva la etiqueta "pendiente". Al tocar el título se abre `editar?eventId=`.
- Sección "Puntos (no cuentan para el promedio)" con las POINTS del curso, solo para ver.
- Botón "Añadir evaluación" → diálogo con tipo (chips de académicas), título (por defecto `type.label`), semana (número), peso %, nota opcional y la casilla "Ya pasó (marcar como hecha)", marcada si la fecha (`fridayOfWeek`) es anterior a hoy. Crea un `Event` académico con PERCENT, `valueOf = "de la nota"`, `dateEstimated = true`, `week`, `courseId` y `status` DONE (con `completedAt = now`) si la casilla está marcada.

### 10.4 Cursos y ciclos
- `ui/grades/CourseEditDialog.kt`: nombre (al escribir, el nombre corto se rellena con `CourseNames.shortName` hasta que el usuario lo toque), nombre corto (máx. 18), código (opcional), créditos (stepper 1..10, por defecto 3) y `ColorPicker` (`ui/components/ColorPicker.kt`: 8 círculos de 32 dp con anillo de 3 dp en el seleccionado; por defecto `nextColor` de los colores usados en el ciclo). Crear → `saveCourse(Course(cycleId = actual, …))`.
- Ajustes (`ui/settings/SettingsScreen.kt`, renombrado desde `PermissionsScreen.kt`), en este orden: Tema · Recordatorios (interruptor) · **Ciclos** (lista con el actual marcado; toque → diálogo para editar nombre, lunes de inicio con `DatePicker` normalizado a lunes y semanas (8..24); "Marcar como actual"; botón "Nuevo ciclo" que propone el nombre siguiente y el lunes siguiente al fin del actual) · Permisos (como v2) · Probar recordatorio. `SettingsViewModel` con `CourseRepository` y `AppSettings`.

---

## 11. Importar sílabo

### 11.1 Tokens
`centi/syllabus/PdfToken.kt` `[puro]`:
```kotlin
/** Palabra con posición. y crece hacia abajo; x, y, w en unidades de la página; h ≈ alto de la letra (em). */
data class PdfToken(val page: Int, val x: Float, val y: Float, val w: Float, val h: Float, val text: String) {
    val cx: Float get() = x + w / 2
    val right: Float get() = x + w
}
```
- **PDF con texto** (`syllabus/PdfTextExtractor.kt`, Android): `PDFBoxResourceLoader.init(appContext)` una sola vez (perezoso, `AtomicBoolean`). `contentResolver.openInputStream(uri).use { PDDocument.load(it) }.use { doc -> … }` en `Dispatchers.IO`. Subclase de `com.tom_roush.pdfbox.text.PDFTextStripper` con `sortByPosition = true`, `startPage = 1`, `endPage = min(numberOfPages, 8)`, que sobrescribe `writeString(text: String, positions: MutableList<TextPosition>)`: recorre `positions` y corta la palabra en cada `unicode` en blanco. Por palabra: `x = first.xDirAdj`, `y = first.yDirAdj`, `w = last.xDirAdj + last.widthDirAdj - x`, `h = first.fontSizeInPt`, `text` = concatenación de `unicode`; `page` = contador incrementado en `startPage(PDPage)`. Llamar a `stripper.getText(doc)` y descartar el resultado. `InvalidPasswordException` → error "El PDF está protegido". Capturar `Throwable` (también errores de clase) → error "No pude leer el PDF".
- **Escaneado / OCR** (`syllabus/OcrTokenExtractor.kt`): si el PDF da menos de 30 tokens con letras, o el usuario pulsa "Intentar con OCR": `PdfLoader.forEachPage(context, uri, maxPages = 6, maxSide = 2400) { page, bitmap -> … }` (nuevo; renderiza **una página cada vez** y llama a `recycle` después, para no tener 6 bitmaps grandes en memoria). Con ML Kit, por cada `TextBlock.lines[].elements[]` con `boundingBox` r: `PdfToken(page, r.left, r.bottom - 0.2f*r.height(), r.width(), r.height(), element.text)`. `TextRecognizerHelper` gana `suspend fun recognizeTokens(bitmap, page): List<PdfToken>`.

### 11.2 Algoritmo `SyllabusParser` `[puro]` (`centi/syllabus/SyllabusParser.kt`)
Validado con un prototipo sobre los dos sílabos reales y su versión con ruido OCR. Sin estado y determinista.

```kotlin
data class SyllabusRow(val number: Int?, val week: Int?, val typeText: String, val weightPercent: Double, val grading: String)
data class ParsedSyllabus(val courseName: String?, val code: String?, val credits: Int?, val rows: List<SyllabusRow>) {
    val weightSum: Double get() = rows.sumOf { it.weightPercent }
}
object SyllabusParser { fun parse(tokens: List<PdfToken>): ParsedSyllabus }
```
Definiciones: `norm(s)` = minúsculas, NFD sin marcas diacríticas y sin `:` al final. `u` = mediana de `h` (PDF: 9 pt; OCR: alto de caja). `lines(tokens, tol)` = ordenar por (page, y, x) y agrupar mientras `|y - y_del_primero| ≤ tol` en la misma página; cada línea, ordenada por x.

**A. Información general** (líneas con `tol = 0.3u`):
- `valueOf(label)`: primera línea con al menos 2 tokens, `norm(primero) == label` y `segundo.x - primero.right > 2u`. Valor = el resto de tokens de la línea. Se añaden las líneas siguientes de la misma página cuyo primer token tenga `|x - valueX| ≤ u` y cuya separación vertical con la anterior sea ≤ 2u.
- `courseName = valueOf("asignatura") ?: valueOf("curso")`, pasado por `CourseNames.prettify`.
- `code` = primer `\d{4,8}` de `valueOf("codigo")`.
- `credits` de `valueOf("creditos")`: `\((\d{1,2})\)` → si no, `^\s*(\d{1,2})\b` → si no, primera palabra en {uno/un 1, dos 2, tres 3, cuatro 4, cinco 5, seis 6, siete 7, ocho 8, nueve 9, diez 10} → si no, null.

**B. Columnas de la tabla de Evaluación**
1. `classify(t)` sobre `norm(t.text)`: NUM si casa con `^(n\.?\s?[ºo°]\.?|nro\.?|no\.|#)$`; WEEK si es "semana" o "sem."; WEIGHT si es "peso", "ponderacion" o "porcentaje"; GRADING si es "calificacion" o "modalidad"; si no, null.
2. Token de cabecera = el primero, en orden (page, y), con `classify == WEIGHT` tal que los tokens de su página con `|Δy| ≤ 0.5u` aportan **≥ 3 tipos distintos**. Así no se confunde con la tabla "Programa analítico" (Semana/Tema/Contenido/Evaluación, sin "Peso"). Si no hay → `rows = []`. Sea `hp`, `hy` su página y su y.
3. Banda de cabecera = tokens de `hp` con `|y - hy| ≤ 1.5u`. Los clasificados dan una columna cada uno (`left = x`, `right = right`). Los demás se agrupan por solape horizontal, en orden de x: un token entra en un grupo si solapa con algún miembro con tolerancia 0.5u. El grupo que contiene "tipo", "evaluacion", "evaluaciones", "instrumento" o "actividad" es TYPE; los otros son OTHER (por ejemplo "Logro" o "Uso de IA").
4. Columnas ordenadas por `left`; frontera entre k y k+1 = `(right_k + left_{k+1}) / 2`. `colOf(t)` = columna cuyo intervalo contiene `t.cx`. Rango de tabla = `[primera.left - u, última.right + u]`.

**C. Cuerpo**
5. Cabeceras repetidas = tokens de páginas > hp que cumplen el criterio del paso 2.
6. Cuerpo = líneas (`tol = 0.3u`) posteriores a la cabecera (en `hp` con `y > hy + 1.5u`, o en `hp+1` y `hp+2`), **hasta** la primera línea cuyo primer token normalizado case con `^[ivxl]+\.$` (títulos "VI.", "VIII.") o empiece por "referencias" o "bibliografia". Solo cuentan los tokens con `cx` dentro del rango de tabla y que no estén a ≤ 1.5u de una cabecera repetida de su página.

**D. Filas (anclas)**
7. Para cada token de la columna WEIGHT (orden page, y) que aún no se haya usado: grupo = tokens WEIGHT de la misma página con `|Δy| ≤ 0.35u`, ordenados por x; `w = concatenación sin espacios` debe casar con `^(\d{1,3}(?:[.,]\d+)?)\s*%$`. Si existe la columna NUM, hace falta un token NUM de la misma página con `|Δy| ≤ 0.35u` que case con `^\d{1,2}$` (el más cercano); si no lo hay, se descarta. Ancla = `(page, y = media de y del grupo, num, peso)`. El emparejamiento es **por parejas**, no por líneas agrupadas: con ruido OCR, las líneas de media altura de las celdas multilínea se mezclarían con la del ancla.
8. Bandas verticales del ancla i (con `tol = 0.5u`):
   - Si la anterior está en la misma página → `top = (a_{i-1} + a_i) / 2`. Si la siguiente está en la misma página → `bottom = (a_i + a_{i+1}) / 2`.
   - Si **no** hay siguiente en la página: con anterior en la página → `dUp = max(a_i - y)` de los tokens de la página con `top < y < a_i` (0 si no hay) y `bottom = a_i + dUp + tol` (simetría: las celdas están centradas en vertical); sin anterior en la página → `bottom = chainDown(a_i) + tol`, donde `chainDown` avanza por los tokens de debajo mientras el salto sea ≤ 2u.
   - Si **no** hay anterior en la página → `dDown = max(y - a_i)` de los tokens con `a_i < y ≤ bottom` y `top = a_i - dDown - tol`.
   - Se calculan primero los `top/bottom` por punto medio, después `bottom` y al final `top`.
   - La frontera por punto medio es correcta para celdas de hasta 3 líneas, sea cual sea el alto de la fila vecina.
9. Celda de la fila i = tokens de su página con `top ≤ y < bottom`.
10. **Continuación por salto de página**: si el ancla i es la primera de su página y la i−1 está en una página anterior, los tokens de la página de i con `y < top_i`, recorridos de abajo arriba desde `min(y de la celda i)`, se añaden a la fila i−1 mientras el salto sea ≤ 2u y no haya una cabecera repetida por encima. Si la página siguiente a la última ancla no tiene anclas, sus tokens de cuerpo desde arriba (encadenados con saltos ≤ 2u) son la continuación de la última fila.
11. Texto de una columna en una fila = sus tokens agrupados en líneas (`tol = 0.5u`) en orden (page, y), con los tokens de cada línea por x, unidos con " ".
12. `SyllabusRow(number = num, week = primer \d{1,2} del texto WEEK, typeText = texto TYPE, weightPercent = peso del ancla, grading = texto GRADING)`.

**E. Mapeo** (`SyllabusTypeMapper.map(typeText): EventType` `[puro]`, sobre `norm`, gana la primera regla que case): contiene "examen" → EE; "laboratorio" → LB; "practica" → PR; "sustentacion", "exposicion" o "presentacion" → SU; "informe" → IF; "trabajo", "proyecto" o "investigacion" → TI; "participacion" → PP; "ejercicio", "evaluacion continua" o "colaborativ" → EC; "tarea" → TA; si no → PR. Tests: "Examen Escrito 1" → EE; "Práctica en laboratorio 1" → LB; "Práctica calificada 2" → PR; "Trabajo de investigación" → TI; "Proyecto final" → TI; "Informe de laboratorio" → LB (gana "laboratorio"); "Informe final" → IF; "Sustentación" → SU; "Exposición grupal" → SU; "Ejercicio Colaborativo" → EC; "Evaluación continua" → EC; "Participación" → PP; "Tarea 3" → TA; "Control de lectura" → PR.

`Modality.label(grading)` `[puro]`: busca `(\d{1,3})\s*%\s*(grupal|individual)` sobre `norm`. Con dos palabras distintas → `"60% grupal, 40% individual"`; con una → esa palabra ("grupal"); sin %, la primera de las palabras "grupal"/"individual" que aparezca; si no → "". Tests: "100% Grupal" → "grupal"; "60% grupal 40% individual" → "60% grupal, 40% individual"; "Individual" → "individual"; "" → "".

### 11.3 Fixtures y resultados esperados (`SyllabusParserTest`)
- Recursos: `app/src/test/resources/syllabus/710090.txt` y `710059.txt` = **copia exacta** de los bloques del Apéndice A (extraerlos con el script del Apéndice B, no a mano). Formato: líneas `#` = comentario; el resto `page x y w h text` separados por espacios (el texto nunca lleva espacios). Lectura: `trim().split(Regex("\\s+"), limit = 6)`.
- **710090**: `courseName = "Tecnología de los materiales"`, `code = "710090"`, `credits = 3`, `weightSum = 100.0`. Filas (number, week, typeText, peso, grading → tipo mapeado, modalidad):
  1. (1, 3, "Práctica en laboratorio 1", 5.0, "100% Grupal") → LB, "grupal"
  2. (2, 6, "Examen Escrito 1", 20.0, "100% Individual") → EE, "individual"
  3. (3, 9, "Práctica en laboratorio 2", 5.0, "100% Grupal") → LB, "grupal"
  4. (4, 11, "Examen Escrito 2", 20.0, "100% Individual") → EE, "individual"
  5. (5, 13, "Trabajo de investigación", 20.0, "100% Grupal") → TI, "grupal"
  6. (6, 15, "Examen Escrito 3", 30.0, "100% Individual") → EE, "individual"
  
  Fechas con `startEpochDay = 20689`: 2026-09-11, 2026-10-02, 2026-10-23, 2026-11-06, 2026-11-20, 2026-12-04.
- **710059**: `"Fundamentos del Planeamiento Urbano y Regional"`, `"710059"`, 3, suma 100.0:
  1. (1, 5, "Sustentación", 25.0, "100% individual") → SU, "individual"
  2. (2, 11, "Trabajo de Investigación", 25.0, "60% grupal 40% individual") → TI, "60% grupal, 40% individual" (la celda cruza el salto de página)
  3. (3, 14, "Ejercicio Colaborativo", 25.0, "60% grupal 40% individual") → EC, "60% grupal, 40% individual"
  4. (4, 16, "Participación", 25.0, "100% individual") → PP, "individual"
  
  Fechas: 2026-09-25, 2026-11-06, 2026-11-27, 2026-12-11.
- Casos sintéticos (derivados del fixture 710059 dentro del test):
  - *Cabecera repetida*: copiar a la página 4 los tokens de la página 3 con `|y - 717.84| ≤ 13.5`, con `y' = y - 717.84 + 50`, y sumar 40 a la y de los tokens originales de la página 4 → mismas 4 filas.
  - *Sin N.º*: quitar los tokens con `x < 90` de la página 3 con `y > 700` y de la página 4 con `y < 150` → 4 filas con `number == null` y las mismas semanas, tipos y pesos.
  - *Sin tabla*: solo los tokens de la página 1 → `rows` vacío, con nombre, código y créditos correctos.
  - *Ruido OCR*: para cada fixture, `seed` 1..50 con `java.util.Random(seed)`, por token y en este orden `r1 = nextFloat()` (x) y `r2 = nextFloat()` (y): `h' = h*1.15f*3.27f`, `x' = x*3.27f + (r1 - 0.5f)*0.15f*h'`, `y' = y*3.27f + (r2 - 0.5f)*0.15f*h'`, `w' = w*3.27f` → resultado idéntico al de los fixtures limpios. (El prototipo aguantó 1000/1000 con jitter hasta 0,2.)
- `credits`: "Tres (3)" → 3, "4" → 4, "Cuatro" → 4, "" → null (con mini listas de tokens).

### 11.4 Pantalla de importación (`ui/importer/ImportSyllabusScreen.kt` + `ImportSyllabusViewModel`)
- Al entrar en `importar` con estado `PICKING`, se lanza `OpenDocument(arrayOf("application/pdf"))` una sola vez (`rememberSaveable`). Si se cancela → `onClose()`.
- Estados: `PICKING`, `READING` (Centi mini + "Leyendo el sílabo…"), `REVIEW`, `NO_TABLE` ("No encontré la tabla de evaluación en este PDF." con los botones "Intentar con OCR" si aún no se usó, y "Crear cartas a mano" → `editar`), `ERROR` (mensaje + "Volver").
- `ImportUi(status, usedOcr, code, courseName, shortName, credits, colorIndex, existingCourseId: Long?, cycleId, cycles, rows: List<ImportRow>, duplicates: Int)`; `ImportRow(include, number, title, type, week, date: LocalDate?, weight, modality, duplicate)`.
- Al terminar de leer: ciclo = el actual. Curso = `findMatch(cycleId, name, code)`; si existe, se toman su nombre, nombre corto, créditos y color; si no, `shortName(name)`, `credits ?: 3` y `nextColor`. Fila: `title = typeText.ifBlank { type.label }`, `type = map(typeText)`, `date = week?.let { fridayOfWeek(cycle, it) }`. Sin semana → `include = false` y "Sin semana: elige la fecha" (al tocarlo, `DatePicker`). **Duplicados**: con curso existente, se marca `duplicate` si alguna de sus cartas tiene el mismo `syllabusNumber` o la misma `week` y `CourseNames.key(title)`; esas filas quedan desmarcadas, con la etiqueta "Ya existe".
- UI (maqueta, pantalla 2): título "Encontré N evaluaciones" (`headlineMedium`, Bold); subtítulo `"Sílabo ${code} · revisa y crea las cartas de una vez"`; selector de ciclo pequeño ("Ciclo 2026-2 ▾") si hay más de uno; tarjeta del curso (punto de color + nombre editable, "Nuevo curso · color asignado automáticamente" o "Curso existente", `ColorPicker`, créditos y nombre corto); aviso de duplicados si los hay; filas (`Checkbox` · título con un chip `type.badge` en `TypeColors` · `"Sem. ${week} · ${chipDate(date)} · ${modality}"` · peso a la derecha en el acento, `titleLarge`). Al tocar una fila se abre un diálogo para editar título, tipo (chips), semana (que recalcula la fecha) y peso. Si `weightSum ≠ 100` → aviso en `error`: "Los pesos suman 95%". Debajo, Centi mini + globo con "Las fechas son el viernes de cada semana. Si el profe confirma el día, lo cambias en la carta.". Botón fijo abajo: `Button("Crear ${k} cartas")`, deshabilitado si k = 0.
- Crear: `db.withTransaction { curso nuevo o actualizado; insertAll(events) }` y después programar recordatorios (dentro de `EventRepository.insertAll`). Cada evento: `title`, `type`, `courseId`, `dueDateEpochDay = date`, `dueMinuteOfDay = 23*60+59`, `notes = ""`, `valueKind = PERCENT`, `value = weight`, `valueOf = "de la nota"`, `dateEstimated = true`, `week`, `modality`, `syllabusNumber = number`, `createdAt = now`. Después volver al Mazo (`popBackStack`) y mostrar el Snackbar "${k} cartas creadas" con el host de `LocalTaskCompletion`.

---

## 12. Archivos

**Nuevos** (`centi/`):
- `data/EventCategory.kt`, `data/EventStatus.kt`, `data/Course.kt`, `data/Cycle.kt`, `data/CourseDao.kt`, `data/CycleDao.kt`, `data/CourseRepository.kt`, `data/CourseNames.kt` `[puro]`, `data/Migration1To2.kt` `[puro]`, `data/DbMigrations.kt`
- `academic/CycleMath.kt`, `academic/GradeMath.kt`, `academic/GradeMessages.kt`, `academic/GradeInput.kt` (todos `[puro]`)
- `settings/AppSettings.kt`
- `centi/CentiLayout.kt` `[puro]`, `centi/Accessories.kt` `[puro]`, `centi/CentiSpeech.kt` `[puro]`, `centi/CentiView.kt`, `centi/CentiBubble.kt`
- `syllabus/PdfToken.kt`, `syllabus/SyllabusParser.kt`, `syllabus/SyllabusTypeMapper.kt`, `syllabus/Modality.kt` (todos `[puro]`), `syllabus/PdfTextExtractor.kt`, `syllabus/OcrTokenExtractor.kt`
- `ui/theme/CentiColors.kt`
- `ui/tasks/CompletionViewModel.kt`
- `ui/components/GradeDialog.kt`, `ui/components/ColorPicker.kt`, `ui/components/TypeChip.kt`, `ui/components/EventFormats.kt`
- `util/ValueFormats.kt` `[puro]` (se saca de `DateFormats.kt`)
- `ui/deck/DeckHeader.kt`, `ui/deck/DeckFilter.kt` `[puro]`
- `ui/grades/GradesScreen.kt`, `GradesViewModel.kt`, `CourseDetailScreen.kt`, `CourseDetailViewModel.kt`, `CourseEditDialog.kt`
- `ui/importer/ImportSyllabusScreen.kt`, `ImportSyllabusViewModel.kt`
- `ui/settings/SettingsViewModel.kt`
- `res/drawable/ic_grades.xml`, `res/drawable/ic_syllabus.xml`, `res/values-night/themes.xml`
- Tests: `data/Migration1To2Test.kt`, `data/CourseNamesTest.kt`, `academic/CycleMathTest.kt`, `academic/GradeMathTest.kt`, `academic/GradeMessagesTest.kt`, `academic/GradeInputTest.kt`, `centi/CentiLayoutTest.kt`, `centi/AccessoriesTest.kt`, `centi/CentiSpeechTest.kt`, `syllabus/SyllabusParserTest.kt`, `syllabus/SyllabusTypeMapperTest.kt`, `syllabus/ModalityTest.kt`, `ui/deck/DeckFilterTest.kt`; recursos `app/src/test/resources/syllabus/710090.txt` y `710059.txt`.

**Modificados**: `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/proguard-rules.pro`, `.github/workflows/android.yml`, `AppContainer.kt`, `CentiApp.kt`, `MainActivity.kt`, `data/AppDatabase.kt`, `data/Event.kt`, `data/EventType.kt`, `data/EventDao.kt`, `data/EventRepository.kt`, `reminders/ReminderTimes.kt`, `reminders/ReminderScheduler.kt`, `reminders/ReminderReceiver.kt`, `reminders/NotificationHelper.kt`, `ocr/SuggestionParser.kt`, `ocr/PdfLoader.kt` (`forEachPage`), `ocr/TextRecognizerHelper.kt` (`recognizeTokens`), `ui/navigation/CentiNavHost.kt`, `ui/tasks/TasksViewModel.kt`, `ui/components/TaskCompletion.kt`, `ui/components/TaskActionsSheet.kt`, `ui/components/TaskTile.kt`, `ui/deck/DeckScreen.kt`, `ui/deck/DeckCard.kt`, `ui/deck/DeckState.kt`, `ui/all/AllTasksScreen.kt`, `ui/calendar/CalendarScreen.kt`, `ui/calendar/CalendarViewModel.kt`, `ui/calendar/MonthGrid.kt`, `ui/edit/EditEventScreen.kt`, `ui/edit/EditEventViewModel.kt`, `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `util/DateFormats.kt`, `res/values/strings.xml`, `res/values/themes.xml`, `README.md`; tests `ReminderTimesTest.kt` y `SuggestionParserTest.kt`.

**Renombrado**: `ui/settings/PermissionsScreen.kt` → `ui/settings/SettingsScreen.kt` (`git mv`).

**Borrados**: `settings/CycleSettings.kt`, `ocr/WeekDates.kt`.

---

## 13. Bloques

### G1 — Datos, migración, tipos, tema, completar = hecha, recordatorios
1. Dependencias de test, `testOptions`, `versionName 3.0`, cambios de CI (§2).
2. Enums `[puro]`, `CourseNames`, `CycleMath`, `GradeInput`, `ReminderTimes` (nueva API) y sus tests. **Probar en local con kotlinc** (Apéndice C).
3. Entidades, DAO, `Migration1To2` + `DbMigrations` + `SeedCallback`, `AppDatabase` v2, `CourseRepository`, `EventRepository`, `AppSettings` (y borrar `CycleSettings`), `AppContainer`. `Migration1To2Test`: en local corren todos salvo `schemaMatchesExported2Json`, que se salta.
4. Adaptar lo que ya existe para que compile con el modelo nuevo **sin rediseñar todavía**: `type.label` en lugar de `labelRes`; `subject` → nombre corto del curso; `observePendingBetween`; `TasksViewModel` filtra pendientes; `SuggestionParser` con los tipos nuevos y sus tests; borrar `WeekDates` y usar `fridayOfWeek`.
5. Tema: `Color.kt`, `CentiColors`, `Theme.kt`, `themes.xml` (+ night) y selector en `MainActivity`. `SettingsScreen` (renombrado) con Tema, Recordatorios y Ciclos (lista, editar, nuevo y actual) más Permisos.
6. `CompletionViewModel`, `TaskCompletion` (marcar como hecha + Deshacer + petición de nota), `GradeDialog`, `TaskActionsSheet`, notificación "Hecha", `ReminderReceiver`/`Scheduler`/`NotificationHelper`.
7. `EditEventScreen`/VM: Académica/Evento, chips de tipo, selector de curso + `CourseEditDialog` (crear, ya lo necesita), nota, fecha estimada, "Marcar como pendiente", `copy()` del evento cargado, ruta con `pick`.
8. Push → CI en verde. Revisar en el log el `2.json` (todas las columnas y `defaultValue` como en §3.2) y que `Migration1To2Test` pasó **sin saltarse** el test de esquema.

Verificación G1:
- Tests: `Migration1To2Test` (6), `CourseNamesTest`, `CycleMathTest`, `GradeInputTest`, `ReminderTimesTest` y el `SuggestionParserTest` actualizado.
- Teléfono, **primero con debug**: instalar el APK debug de v2 (artefacto de un run de `claude/app-v2`), crear 3 tareas con materia ("Cálculo II", "cálculo ii", "Física"), una de tipo Congreso y una Otro, e instalar encima el debug de G1 → abre sin cerrarse; las tareas siguen ahí; Editar muestra el curso "Cálculo II" para las dos primeras y "Física" para la otra; los tipos son TA/EE/Congreso/Otro.
- Después, el release firmado sobre el v2 instalado: los datos reales se conservan.
- Completar desde la hoja → desaparece del Mazo y aparece "¿Qué nota sacaste?" si tiene peso %; Deshacer → vuelve. "Hecha" desde la notificación (con "Probar recordatorio" y una tarea creada para mañana). Tema Claro/Oscuro/Sistema cambia al momento y la barra de estado es legible. Un examen de 30 % a 8 días programa 3 avisos (comprobable en la depuración de alarmas, o al menos ver que llega el de 7 días si la fecha lo permite).

### G2 — Mazo rediseñado, Todas/Calendario con colores, Centi y CentiSpeech
1. `CentiLayout`, `Accessories`, `CentiSpeech`, `DeckFilter` y sus tests (`[puro]`, primero en local).
2. `CentiView` (§8.3–8.4) y `CentiBubble`.
3. `DateFormats.cardDate/weekdayShort`, `ValueFormats.corner/short`, `TypeChip`, `accentFor`.
4. `DeckCardFace`, `DeckStripe`, `DeckState` (fases OUT/RETURN), `DeckHeader`, `DeckScreen` (pila, chips, fila de Centi, estado vacío).
5. `TasksViewModel` (`TasksUi`, patas, riesgos de `GradeMath`: incluir `GradeMath` y `GradeMessages` aquí si no se adelantaron), contexto de `CentiSpeech` y celebración.
6. Barra de 4 pestañas (Notas provisional = pantalla "Próximamente" con Centi hasta G3), FAB con menú (Importar abre "Próximamente" hasta G4).
7. `TaskTile`, `AllTasksScreen` ("Mostrar hechas"), Calendario con colores de curso.

Verificación G2:
- Tests: `CentiLayoutTest`, `AccessoriesTest`, `CentiSpeechTest`, `DeckFilterTest` y `DeckOrderTest` (sin cambios).
- Teléfono: la carta frontal parece de casino (curso arriba a la izquierda, "20%" arriba a la derecha, el mismo bloque girado abajo a la izquierda, insignia, título, fecha y semana, cuenta atrás); hasta 4 franjas de colores arriba con "Corto · título" y valor; al arrastrar, las franjas suben; al lanzar, la carta sale y vuelve por detrás como última franja, sin parpadeos; con 1 carta, vuelve al frente. Chips: filtrar por curso y por Eventos. Centi ondula, parpadea y salta al completar; el globo cambia al tocarlo y se oculta con pulsación larga. Probar en oscuro: franjas con contenedor oscuro, cara `#221E2B`, borde del color del curso. TalkBack: "Pasar a la siguiente".

### G3 — Notas, cursos y ciclos, patas
1. `GradeMath`, `GradeMessages` y sus tests (si no se hicieron en G2), con el test de los 6 cursos → 14,05.
2. `GradesViewModel` + `GradesScreen` (cabecera con Centi grande, patas y promedio; tarjetas).
3. `CourseDetailViewModel` + `CourseDetailScreen` (edición en línea, añadir evaluación, editar y borrar curso).
4. `ColorPicker` definitivo y `CourseEditDialog` con autocolor.

Verificación G3:
- Tests: `GradeMathTest` (los 6 cursos, 14,05), `GradeMessagesTest`.
- Teléfono: crear el curso "Prueba" (3 cr) y 2 evaluaciones (40 % con nota 12 y 60 % sin nota) → "40% evaluado · necesitas **9,5**…" ((10,5 − 4,8)/0,6 = 9,5); ponerle 15 a la segunda → "Nota final 13,80 · Aprobado" y el promedio ponderado aparece. Pesos 95 % → aviso. Borrar el curso → sus cartas siguen sin curso. Patas: marcar 2 cartas como hechas suma 2 y Centi crece; con 25 o más aparece la gorra (para probar, crear y completar cartas rápidas o subir temporalmente las patas en una build de debug; **no** dejar ese atajo en el código).

### G4 — Importar sílabo
1. Fixtures (Apéndice A → recursos con el script del Apéndice B), `PdfToken`, `SyllabusParser`, `SyllabusTypeMapper`, `Modality` y sus tests. **En local con kotlinc antes del push.**
2. Dependencia `pdfbox-android` + reglas R8; `PdfTextExtractor`; `PdfLoader.forEachPage`; `OcrTokenExtractor`.
3. `ImportSyllabusViewModel` + `ImportSyllabusScreen`; conectar la entrada del menú del FAB.
4. CI: comprobar que `assembleRelease` (R8) pasa con las reglas. Si falla por clases faltantes, añadir las de `missing_rules.txt`.

Verificación G4:
- Tests: `SyllabusParserTest` (2 fixtures + 4 sintéticos + créditos), `SyllabusTypeMapperTest`, `ModalityTest`.
- Teléfono (**release**, para probar R8): importar el PDF real 710090 → "Encontré 6 evaluaciones", curso "Tecnología de los materiales", 3 créditos, pesos de 5/20/5/20/20/30, fechas vie 11 sep … vie 4 dic y modalidades → "Crear 6 cartas" → aparecen en el Mazo filtradas por el curso, con "Fecha estimada", y en Notas. Importar el 710059 → 4 filas; la 2 con "60% grupal, 40% individual". Volver a importar el 710090 → aviso de duplicados con las 6 filas desmarcadas. Un PDF escaneado (foto de una hoja exportada a PDF) → pasa a OCR o muestra "No encontré la tabla" con el botón OCR.

---

## 14. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| La validación de Room falla tras migrar (columna, default o índice distinto) → la app se cierra al abrir | Test JVM contra el `2.json` real en CI; mismos literales en `@ColumnInfo` y en `ALTER`; si falla en el teléfono, la transacción se revierte y la base queda en v1 sin perder nada: se corrige y se reinstala. Probar primero en debug. Nunca `fallbackToDestructiveMigration`. |
| Un nombre de `type` desconocido en la base hace que el conversor de enums de Room lance una excepción | `TYPE_SQL` cubre los 4 valores v1; el test comprueba que no queda ningún tipo fuera del enum. |
| Al guardar desde Editar se pierden `status`/`grade`/`week`/`courseId` | `loaded.copy(...)` (§5.2); comprobarlo en la revisión del código. |
| pdfbox-android rompe con R8 (clases faltantes o reflexión) | `-keep class com.tom_roush.**` + `-dontwarn`; paso de CI `assembleRelease` aunque no haya keystore; probar la importación en release. Alternativa: solo OCR (§1). |
| pdfbox-android sin mantenimiento (2023) o con un PDF raro | Captura de `Throwable` → mensaje y botón OCR; procesar como máximo 8 páginas. |
| APK más pesado (BouncyCastle + pdfbox) | R8 en release reduce BC a lo que se alcanza; `abiFilters` como en v2. |
| Memoria en el OCR de varias páginas | `forEachPage` con una sola página en memoria y `recycle`. |
| Sílabos con otra plantilla (sin N.º, otra cabecera, celdas alineadas arriba) | Anclas solo por Peso cuando no hay N.º (testeado); palabras clave alternativas; la pantalla de revisión deja editar todo; "Crear cartas a mano". |
| Animación del mazo: parpadeo al cambiar `topId` | Avance y `snapTo` en la misma corrutina sin suspender (patrón de v2); el `zIndex` se fija por fase. |
| Rendimiento del Canvas con 50 segmentos y 100 patas | `drawLine`/`drawOval` sin `Path` por frame; geometría con `remember`; `Offscreen` solo en el Canvas. |
| Samsung (One UI) y el ahorro de batería retrasa los avisos de 7/3 días | Igual que v2: alarmas exactas + aviso de batería en Ajustes; los avisos se reprograman en BOOT/TIME_SET/MY_PACKAGE_REPLACED. |
| Más alarmas por carta (hasta 3) | Pocas decenas en total; se cancelan las 4 posibles al marcar como hecha o borrar. |
| El tema forzado distinto del sistema da un fogonazo al arrancar | `values-night` + `windowBackground`; el fogonazo solo ocurre si el modo forzado no coincide con el del sistema (aceptable). |
| La rotación de frases de CentiSpeech depende de `String.hashCode` | Es estable por especificación en la JVM/ART; el test fija el resultado. |

---

## Apéndice A — Fixtures (copiar tal cual; los extrae el script del Apéndice B)

```text fixture-710090
# Sílabo 710090: tokens palabra a palabra extraídos con PDFBox 2.0.27 (sortByPosition).
# Solo información general (sin docentes) y la sección de evaluación. Columnas (separadas por espacio): page x y w h text
# x, w: puntos PDF desde la izquierda; y: línea base desde arriba; h: tamaño de fuente en pt.
1 262.73 62.52 42.69 9.00 SÍLABO
1 308.91 62.52 40.36 9.00 2026-2
1 79.46 85.94 58.76 9.00 FACULTAD
1 141.60 85.94 15.07 9.00 DE
1 160.19 85.94 70.67 9.00 INGENIERÍA
1 79.46 97.94 52.95 9.00 CARRERA
1 135.84 97.94 15.07 9.00 DE
1 154.41 97.94 70.58 9.00 INGENIERÍA
1 79.46 109.94 32.01 9.00 CIVIL
1 96.38 133.46 8.58 9.00 I.
1 130.22 133.46 69.10 9.00 Información
1 202.67 133.46 42.50 9.00 general
1 85.82 158.90 61.10 9.00 Asignatura
1 214.25 158.90 60.63 9.00 Tecnología
1 278.29 158.90 13.58 9.00 de
1 295.32 158.90 16.21 9.00 los
1 314.88 158.90 59.52 9.00 materiales
1 85.82 172.70 23.99 9.00 Tipo
1 113.28 172.70 13.58 9.00 de
1 130.32 172.70 60.13 9.00 asignatura
1 214.37 172.70 54.89 9.00 Obligatoria
1 85.82 186.50 25.97 9.00 Área
1 214.37 186.50 64.58 9.00 Construcción
1 85.82 200.30 38.28 9.00 Código
1 214.37 200.30 38.13 9.00 710090
1 85.82 214.10 28.37 9.00 Nivel
1 214.37 214.10 28.60 9.00 Sexto
1 85.82 227.78 57.33 9.00 Modalidad
1 214.37 227.78 50.30 9.00 Presencial
1 85.82 241.46 61.10 9.00 Naturaleza
1 214.37 241.46 80.63 9.00 Teórico-práctica
1 85.82 255.29 52.63 9.00 Requisito
1 214.37 255.29 53.58 9.00 Tecnología
1 271.46 255.29 14.82 9.00 del
1 289.95 255.29 42.84 9.00 concreto
1 85.82 269.09 46.43 9.00 Créditos
1 214.37 269.09 21.49 9.00 Tres
1 239.31 269.09 15.41 9.00 (3)
1 85.82 282.89 32.77 9.00 Horas
1 121.93 282.89 13.69 9.00 de
1 138.96 282.89 33.16 9.00 teoría
1 214.37 282.89 18.86 9.00 Dos
1 236.82 282.89 15.41 9.00 (2)
1 85.82 296.57 32.77 9.00 Horas
1 121.93 296.57 13.69 9.00 de
1 138.96 296.57 45.13 9.00 práctica
1 214.37 296.57 18.86 9.00 Dos
1 236.82 296.57 15.41 9.00 (2)
2 84.14 353.21 44.69 9.00 Semana
2 166.10 353.21 30.64 9.00 Tema
2 318.53 353.21 56.74 9.00 Contenido
2 467.38 353.21 60.33 9.00 Evaluación
3 96.38 281.81 10.62 9.00 V.
3 130.22 281.81 60.33 9.00 Evaluación
3 79.46 305.69 11.53 9.00 La
3 94.46 305.69 22.29 9.00 nota
3 120.36 305.69 21.29 9.00 final
3 145.32 305.69 12.14 9.00 de
3 160.92 305.69 8.83 9.00 la
3 173.26 305.69 52.87 9.00 asignatura
3 229.63 305.69 22.26 9.00 (NF)
3 255.43 305.69 11.16 9.00 es
3 270.15 305.69 8.59 9.00 el
3 282.40 305.69 47.39 9.00 promedio
3 333.24 305.69 53.28 9.00 ponderado
3 389.98 305.69 12.26 9.00 de
3 405.68 305.69 14.02 9.00 las
3 423.17 305.69 27.60 9.00 notas
3 454.24 305.69 48.81 9.00 obtenidas
3 506.52 305.69 12.18 9.00 en
3 522.26 305.69 8.57 9.00 el
3 79.46 317.69 38.92 9.00 proceso
3 121.81 317.69 12.26 9.00 de
3 137.60 317.69 53.32 9.00 evaluación
3 194.47 317.69 43.00 9.00 continua
3 240.98 317.69 33.66 9.00 (EVC):
3 475.54 343.25 20.79 9.00 Uso
3 499.76 343.25 13.58 9.00 de
3 190.22 354.41 23.99 9.00 Tipo
3 217.68 354.41 13.58 9.00 de
3 472.18 354.89 44.50 9.00 herram.
3 81.74 360.65 17.95 9.00 N.º
3 103.58 360.65 44.69 9.00 Semana
3 279.05 360.65 26.66 9.00 Peso
3 327.67 360.65 64.05 9.00 Calificación
3 414.55 360.65 31.94 9.00 Logro
3 462.94 366.53 45.73 9.00 basadas
3 512.10 366.53 13.80 9.00 en
3 180.62 366.89 60.23 9.00 evaluación
3 487.90 378.05 13.13 9.00 IA
3 474.82 390.89 24.78 9.00 Nivel
3 503.27 390.89 10.86 9.00 2:
3 154.34 396.65 39.36 9.00 Práctica
3 197.17 396.65 12.18 9.00 en
3 212.90 396.65 54.45 9.00 laboratorio
3 87.14 402.41 7.08 9.00 1
3 122.66 402.41 6.33 9.00 3
3 283.85 402.41 17.08 9.00 5%
3 326.45 402.41 29.76 9.00 100%
3 359.79 402.41 33.17 9.00 Grupal
3 424.63 402.41 11.85 9.00 L3
3 460.03 402.53 47.78 9.00 Permitido
3 511.26 402.53 17.43 9.00 con
3 207.77 408.17 6.33 9.00 1
3 462.94 413.93 62.98 9.00 restricciones
3 474.82 426.77 24.78 9.00 Nivel
3 503.27 426.77 10.86 9.00 3:
3 87.14 432.67 7.08 9.00 2
3 122.66 432.67 6.33 9.00 6
3 167.06 432.67 40.14 9.00 Examen
3 210.83 432.67 33.74 9.00 Escrito
3 248.03 432.67 6.33 9.00 1
3 280.61 432.67 23.44 9.00 20%
3 318.41 432.67 29.76 9.00 100%
3 351.75 432.67 49.35 9.00 Individual
3 416.35 432.67 28.29 9.00 L1-L5
3 471.10 438.43 46.80 9.00 Prohibido
3 474.82 451.27 24.78 9.00 Nivel
3 503.27 451.27 10.86 9.00 2:
3 154.34 457.03 39.36 9.00 Práctica
3 197.17 457.03 12.18 9.00 en
3 212.90 457.03 54.45 9.00 laboratorio
3 87.14 462.79 7.08 9.00 3
3 122.66 462.79 6.33 9.00 9
3 283.85 462.79 17.08 9.00 5%
3 326.45 462.79 29.76 9.00 100%
3 359.79 462.79 33.17 9.00 Grupal
3 424.63 462.79 11.85 9.00 L3
3 460.03 462.79 47.78 9.00 Permitido
3 511.26 462.79 17.43 9.00 con
3 207.77 468.67 6.33 9.00 2
3 462.94 474.43 62.98 9.00 restricciones
3 474.82 487.51 24.78 9.00 Nivel
3 503.27 487.51 10.86 9.00 3:
3 87.14 493.39 7.08 9.00 4
3 119.54 493.39 12.69 9.00 11
3 167.06 493.39 40.14 9.00 Examen
3 210.83 493.39 33.74 9.00 Escrito
3 248.03 493.39 6.33 9.00 2
3 280.61 493.39 23.44 9.00 20%
3 318.41 493.39 29.76 9.00 100%
3 351.75 493.39 49.35 9.00 Individual
3 416.35 493.39 28.29 9.00 L1-L5
3 471.10 499.15 46.80 9.00 Prohibido
3 474.82 512.23 24.78 9.00 Nivel
3 503.27 512.23 10.86 9.00 2:
3 183.98 517.99 38.07 9.00 Trabajo
3 225.61 517.99 12.14 9.00 de
3 87.14 523.75 7.08 9.00 5
3 119.54 523.75 12.69 9.00 13
3 280.61 523.75 23.44 9.00 20%
3 326.45 523.75 29.76 9.00 100%
3 359.79 523.75 33.17 9.00 Grupal
3 415.03 523.75 15.51 9.00 L3,
3 433.99 523.75 11.88 9.00 L5
3 460.03 523.75 47.78 9.00 Permitido
3 511.26 523.75 17.43 9.00 con
3 178.10 529.63 65.42 9.00 investigación
3 462.94 535.39 62.98 9.00 restricciones
3 474.82 548.83 24.78 9.00 Nivel
3 503.27 548.83 10.86 9.00 3:
3 87.14 554.59 7.08 9.00 6
3 119.54 554.59 12.69 9.00 15
3 167.06 554.59 40.14 9.00 Examen
3 210.83 554.59 33.74 9.00 Escrito
3 248.03 554.59 6.33 9.00 3
3 280.61 554.59 23.44 9.00 30%
3 318.41 554.59 29.76 9.00 100%
3 351.75 554.59 49.35 9.00 Individual
3 416.35 554.59 28.29 9.00 L1-L5
3 471.10 560.47 46.80 9.00 Prohibido
3 96.38 585.07 15.79 9.00 VI.
3 130.22 585.07 65.88 9.00 Referencias
3 534.10 776.64 6.03 9.00 3
```

```text fixture-710059
# Sílabo 710059: tokens palabra a palabra extraídos con PDFBox 2.0.27 (sortByPosition).
# Solo información general (sin docentes) y la sección de evaluación. Columnas (separadas por espacio): page x y w h text
# x, w: puntos PDF desde la izquierda; y: línea base desde arriba; h: tamaño de fuente en pt.
1 254.09 78.98 42.69 9.00 SÍLABO
1 300.27 78.98 40.36 9.00 2026-2
1 56.66 103.22 58.76 9.00 FACULTAD
1 118.80 103.22 15.07 9.00 DE
1 137.39 103.22 70.67 9.00 INGENIERÍA
1 56.66 115.46 52.95 9.00 CARRERA
1 113.04 115.46 15.07 9.00 DE
1 131.61 115.46 70.58 9.00 INGENIERÍA
1 205.58 115.46 32.12 9.00 CIVIL
1 74.66 139.70 9.00 9.00 I.
1 110.66 139.70 69.10 9.00 Información
1 183.11 139.70 42.50 9.00 general
1 62.66 165.50 61.10 9.00 Asignatura
1 199.37 165.50 75.96 9.00 Fundamentos
1 278.78 165.50 17.09 9.00 del
1 299.28 165.50 76.99 9.00 Planeamiento
1 379.75 165.50 40.67 9.00 Urbano
1 423.87 165.50 6.48 9.00 y
1 433.82 165.50 48.87 9.00 Regional
1 62.66 180.14 23.99 9.00 Tipo
1 90.12 180.14 13.58 9.00 de
1 107.16 180.14 60.13 9.00 asignatura
1 199.37 180.14 54.89 9.00 Obligatoria
1 62.66 194.78 25.97 9.00 Área
1 199.37 194.78 64.58 9.00 Construcción
1 62.66 209.42 38.28 9.00 Código
1 199.37 209.42 38.13 9.00 710059
1 62.66 224.18 28.37 9.00 Nivel
1 199.37 224.18 41.51 9.00 Séptimo
1 62.66 238.85 57.33 9.00 Modalidad
1 199.37 238.85 50.30 9.00 Presencial
1 62.66 253.49 61.10 9.00 Naturaleza
1 199.37 253.49 80.63 9.00 Teórico-práctica
1 62.66 268.13 52.63 9.00 Requisito
1 199.37 268.13 53.58 9.00 Tecnología
1 256.46 268.13 12.14 9.00 de
1 272.08 268.13 8.83 9.00 la
1 284.42 268.13 64.57 9.00 Construcción
1 352.54 268.13 8.39 9.00 II
1 62.66 282.77 46.43 9.00 Créditos
1 199.37 282.77 21.49 9.00 Tres
1 224.31 282.77 15.41 9.00 (3)
1 62.66 297.41 32.77 9.00 Horas
1 98.77 297.41 13.69 9.00 de
1 115.80 297.41 33.16 9.00 teoría
1 199.37 297.41 18.86 9.00 Dos
1 221.82 297.41 15.41 9.00 (2)
1 62.66 312.05 32.77 9.00 Horas
1 98.77 312.05 13.69 9.00 de
1 115.80 312.05 45.13 9.00 práctica
1 199.37 312.05 18.86 9.00 Dos
1 221.82 312.05 15.41 9.00 (2)
2 64.70 515.23 44.69 9.00 Semana
2 165.38 515.23 30.64 9.00 Tema
2 323.11 515.23 56.74 9.00 Contenido
2 467.02 515.23 60.33 9.00 Evaluación
3 74.66 650.50 22.06 9.00 VII.
3 110.66 650.50 60.33 9.00 Evaluación
3 56.66 674.86 11.53 9.00 La
3 70.95 674.86 22.29 9.00 nota
3 96.02 674.86 21.40 9.00 final
3 120.38 674.86 12.17 9.00 de
3 135.13 674.86 8.85 9.00 la
3 146.76 674.86 52.88 9.00 asignatura
3 202.42 674.86 22.25 9.00 (NF)
3 227.48 674.86 11.07 9.00 es
3 241.39 674.86 8.59 9.00 el
3 252.90 674.86 47.29 9.00 promedio
3 302.90 674.86 53.29 9.00 ponderado
3 358.89 674.86 12.29 9.00 de
3 373.88 674.86 14.04 9.00 las
3 390.67 674.86 27.48 9.00 notas
3 421.02 674.86 48.69 9.00 obtenidas
3 472.47 674.86 12.18 9.00 en
3 487.46 674.86 8.59 9.00 el
3 498.96 674.86 38.92 9.00 proceso
3 56.66 686.98 12.17 9.00 de
3 72.36 686.98 53.32 9.00 evaluación
3 129.23 686.98 42.89 9.00 continua
3 175.63 686.98 26.81 9.00 (EC):
3 170.78 711.84 23.99 9.00 Tipo
3 198.24 711.84 13.58 9.00 de
3 451.18 711.84 20.79 9.00 Uso
3 475.40 711.84 13.58 9.00 de
3 492.42 711.84 13.24 9.00 IA
3 65.30 717.84 17.95 9.00 N.º
3 98.06 717.84 44.69 9.00 Semana
3 241.85 717.84 26.66 9.00 Peso
3 286.97 717.84 64.05 9.00 Calificación
3 373.75 717.84 31.94 9.00 Logro
3 161.18 723.96 60.23 9.00 evaluación
3 304.15 736.56 29.76 9.00 100%
3 433.18 736.56 24.78 9.00 Nivel
3 461.63 736.56 10.86 9.00 2:
3 476.02 736.56 47.78 9.00 Permitido
3 70.82 742.68 7.08 9.00 1
3 117.26 742.68 6.33 9.00 5
3 158.90 742.68 64.83 9.00 Sustentación
3 243.41 742.68 23.44 9.00 25%
3 374.35 742.68 15.51 9.00 L1,
3 393.31 742.68 11.88 9.00 L2
3 295.03 748.80 47.89 9.00 individual
3 436.42 748.80 17.46 9.00 con
3 457.54 748.80 62.98 9.00 restricciones
3 164.42 761.40 38.07 9.00 Trabajo
3 206.05 761.40 12.14 9.00 de
3 372.55 761.40 15.51 9.00 L1,
3 391.51 761.40 15.62 9.00 L2,
3 70.82 767.52 7.08 9.00 2
3 114.14 767.52 12.69 9.00 11
3 243.41 767.52 23.44 9.00 25%
3 289.61 767.52 23.43 9.00 60%
3 316.50 767.52 31.70 9.00 grupal
3 433.30 767.52 24.78 9.00 Nivel
3 461.75 767.52 10.86 9.00 1:
3 476.14 767.52 47.78 9.00 Permitido
3 157.94 773.52 66.86 9.00 Investigación
3 383.83 773.52 11.85 9.00 L3
4 307.39 67.32 23.43 9.00 40%
4 295.03 79.46 47.89 9.00 individual
4 289.61 92.06 23.43 9.00 60%
4 316.50 92.06 31.70 9.00 grupal
4 170.30 98.18 42.00 9.00 Ejercicio
4 372.55 98.18 15.51 9.00 L1,
4 391.51 98.18 15.62 9.00 L2,
4 70.82 104.30 7.08 9.00 3
4 114.14 104.30 12.69 9.00 14
4 243.41 104.30 23.44 9.00 25%
4 307.39 104.30 23.43 9.00 40%
4 433.30 104.30 24.78 9.00 Nivel
4 461.75 104.30 10.86 9.00 1:
4 476.14 104.30 47.78 9.00 Permitido
4 159.86 110.30 63.02 9.00 Colaborativo
4 374.35 110.30 15.51 9.00 L3,
4 393.31 110.30 11.88 9.00 L4
4 295.03 116.42 47.89 9.00 individual
4 304.15 129.02 29.76 9.00 100%
4 372.55 129.02 15.51 9.00 L1,
4 391.51 129.02 15.62 9.00 L2,
4 433.18 129.02 24.78 9.00 Nivel
4 461.63 129.02 10.86 9.00 2:
4 476.02 129.02 47.78 9.00 Permitido
4 70.82 135.14 7.08 9.00 4
4 114.14 135.14 12.69 9.00 16
4 159.62 135.14 63.50 9.00 Participación
4 243.41 135.14 23.44 9.00 25%
4 295.03 141.26 47.89 9.00 individual
4 374.35 141.26 15.51 9.00 L3,
4 393.31 141.26 11.88 9.00 L4
4 436.42 141.26 17.46 9.00 con
4 457.52 141.26 62.98 9.00 restricciones
4 74.66 165.98 27.46 9.00 VIII.
4 110.66 165.98 65.88 9.00 Referencias
```

## Apéndice B — Extraer los fixtures y regenerarlos

Extraer del plan a los recursos (desde la raíz del repo):
```bash
mkdir -p app/src/test/resources/syllabus
python3 -I - <<'EOF'
import re
s = open('docs/PLAN-v3.md', encoding='utf-8').read()
for code in ('710090', '710059'):
    m = re.search(r'```text fixture-%s\n(.*?)```' % code, s, re.S)
    open('app/src/test/resources/syllabus/%s.txt' % code, 'w', encoding='utf-8').write(m.group(1))
EOF
grep -c . app/src/test/resources/syllabus/*.txt   # 177 y 156 líneas
```

Regenerar con otro sílabo (solo en el scratchpad y **sin commitear el PDF**): PDFBox de escritorio 2.0.27 (`org/apache/pdfbox/pdfbox/2.0.27/pdfbox-2.0.27.jar`, `fontbox-2.0.27.jar` y `commons-logging-1.3.5.jar` de Maven Central). Escribir una subclase de `PDFTextStripper` idéntica a la de `PdfTextExtractor` (§11.1) que imprima `page x y w h text` con 2 decimales y `Locale.ROOT`, y ejecutarla con `-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8`. Filtrar a mano: de la página 1, desde "SÍLABO" hasta la fila "Horas de práctica" (**nunca Coordinador ni Docentes**); la línea de cabecera de "Programa analítico" como distractor; y la sección "Evaluación" desde su numeral hasta el título "Referencias", incluido.

## Apéndice C — Tests `[puro]` en local con kotlinc 2.2.21

```bash
S=<scratchpad>        # p. ej. /tmp/claude-0/s/<id>/scratchpad (en esta sesión ya hay kotlinc y junit en $S/kc)
K=$S/kc; mkdir -p $K && cd $K
[ -d kotlinc ] || { curl -sSfLo kc.zip https://github.com/JetBrains/kotlin/releases/download/v2.2.21/kotlin-compiler-2.2.21.zip && unzip -q kc.zip; }
[ -f junit.jar ] || curl -sSfLo junit.jar https://repo1.maven.org/maven2/junit/junit/4.13.2/junit-4.13.2.jar
[ -f hamcrest.jar ] || curl -sSfLo hamcrest.jar https://repo1.maven.org/maven2/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar
[ -f sqlite.jar ] || curl -sSfLo sqlite.jar https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.53.4.0/sqlite-jdbc-3.53.4.0.jar
[ -f gson.jar ] || curl -sSfLo gson.jar https://repo1.maven.org/maven2/com/google/code/gson/gson/2.13.2/gson-2.13.2.jar
cd /home/user/agenda-u
M=app/src/main/java/io/github/andru1001/centi; T=app/src/test/java/io/github/andru1001/centi
$K/kotlinc/bin/kotlinc \
  $M/data/{EventType,EventCategory,EventStatus,ValueKind,CourseNames,Migration1To2}.kt \
  $M/academic/*.kt $M/reminders/ReminderTimes.kt $M/centi/{CentiLayout,Accessories,CentiSpeech}.kt \
  $M/syllabus/{PdfToken,SyllabusParser,SyllabusTypeMapper,Modality}.kt $M/ui/deck/{DeckOrder,DeckFilter}.kt \
  $M/ocr/{OcrLine,Suggestions,SuggestionParser}.kt $M/util/{DateFormats,ValueFormats}.kt \
  $T/data/{CourseNamesTest,Migration1To2Test}.kt $T/academic/*.kt $T/reminders/*.kt $T/centi/*.kt $T/syllabus/*.kt \
  $T/ui/deck/*.kt $T/ocr/*.kt \
  -cp $K/junit.jar:$K/sqlite.jar:$K/gson.jar -d $S/puro.jar
java -cp $S/puro.jar:app/src/test/resources:$K/junit.jar:$K/hamcrest.jar:$K/sqlite.jar:$K/gson.jar:$K/kotlinc/lib/kotlin-stdlib.jar \
  org.junit.runner.JUnitCore io.github.andru1001.centi.academic.GradeMathTest io.github.andru1001.centi.syllabus.SyllabusParserTest # …
```
Si un archivo de esa lista importa algo de Android o Room, no es `[puro]`: hay que mover esa dependencia fuera (por ejemplo, la sobrecarga de `ValueFormats` que recibe `Event` va en un archivo aparte).
