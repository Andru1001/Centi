# Plan v1 — Agenda U

App Android personal (sideload) para anotar Tareas, Exámenes, Congresos y Otros, con recordatorios a las 9:00 locales 2 días y 1 día antes. Room, Compose + Material 3, UI en español, APK compilado en GitHub Actions.

El contenedor de desarrollo tiene JDK, keytool y `/opt/gradle/bin/gradle`, pero no Android SDK y Google Maven (dl.google.com) está bloqueado: la compilación solo se verifica en CI.

## 1. Versiones (`gradle/libs.versions.toml`)

| Clave | Versión | Estado |
|---|---|---|
| Gradle wrapper | 8.14.3 | verificada |
| AGP | 8.13.0 | sin verificar (alternativa 8.12.0). No usar AGP 9.x |
| Kotlin (android + compose plugin) | 2.2.21 | verificada |
| KSP | 2.2.21-2.0.5 | verificada |
| Compose BOM | 2025.09.00 | sin verificar (alternativa 2025.06.00) |
| Room | 2.7.2 | sin verificar |
| navigation-compose | 2.9.0 | sin verificar |
| lifecycle runtime-compose / viewmodel-compose | 2.9.0 | sin verificar |
| activity-compose | 1.10.1 | sin verificar |
| core-ktx | 1.16.0 | sin verificar |
| junit | 4.13.2 | verificada |

Del BOM: ui, ui-tooling-preview, material3, material-icons-core, ui-tooling (debugImplementation).
compileSdk 36, targetSdk 36, minSdk 26, Java/JVM 17. Sin desugaring (java.time desde API 26).
Si CI falla al resolver una versión, cambiar solo esa por su alternativa.

## 2. Archivos

```
.gitignore                      .gradle/, build/, local.properties, .idea/, *.iml (NO ignorar keystore ni gradle-wrapper.jar)
settings.gradle.kts             pluginManagement {google(), mavenCentral(), gradlePluginPortal()}, FAIL_ON_PROJECT_REPOS, include(":app")
build.gradle.kts                plugins alias(...) apply false (android.application, kotlin.android, kotlin.compose, ksp)
gradle.properties               org.gradle.jvmargs=-Xmx4g, android.useAndroidX=true, android.nonTransitiveRClass=true
gradle/libs.versions.toml
gradlew, gradlew.bat, gradle/wrapper/*   (gradlew ejecutable en git)
keystore/debug.keystore         keystore debug fijo, commiteado
.github/workflows/android.yml
app/build.gradle.kts
app/schemas/                    esquemas Room exportados (commitear)
app/src/main/AndroidManifest.xml
app/src/main/res/values/strings.xml, themes.xml
app/src/main/res/drawable/ic_launcher_foreground.xml, ic_notification.xml
app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml, ic_launcher_round.xml
app/src/main/java/com/agendau/
  AgendaApp.kt            Application: crea AppContainer, canal de notificaciones, rescheduleAll() en applicationScope (idempotente)
  AppContainer.kt         DI manual: database, eventDao, reminderScheduler, notificationHelper, repository, applicationScope (SupervisorJob + Dispatchers.Default)
  MainActivity.kt         enableEdgeToEdge, AgendaTheme, AgendaNavHost; lee EXTRA_EVENT_ID en onCreate/onNewIntent (singleTop) para abrir edición
  data/EventType.kt       enum TAREA, EXAMEN, CONGRESO, OTRO con etiqueta (resId)
  data/Event.kt           @Entity
  data/EventDao.kt
  data/AppDatabase.kt     @Database(entities=[Event], version=1, exportSchema=true)
  data/EventRepository.kt único punto de escritura: guarda + programa/cancela recordatorios
  reminders/ReminderTimes.kt      función pura computeTriggers(dueDate, now: Instant, zone): List<Pair<Int /*offset*/, Instant>>
  reminders/ReminderScheduler.kt  schedule(event), cancel(eventId), rescheduleAll(events)
  reminders/ReminderReceiver.kt   ACTION_REMIND y ACTION_MARK_DONE
  reminders/RescheduleReceiver.kt BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED
  reminders/NotificationHelper.kt createChannel(), show(event, offset), cancel(id)
  util/Permissions.kt     comprobaciones (notificaciones, alarmas exactas, batería) e intents a Ajustes
  util/DateFormats.kt     Locale("es","ES"): "lunes, 16 de diciembre", "HH:mm", "Hoy"/"Mañana"/"Vencidos"
  ui/theme/Color.kt, Type.kt, Theme.kt   dinámico en API 31+, esquema fijo de respaldo, isSystemInDarkTheme()
  ui/navigation/AgendaNavHost.kt   Scaffold con NavigationBar ("Próximos", "Calendario"), FAB "+", rutas string
  ui/components/EventCard.kt       título, chip de tipo, materia, hora, checkbox completado
  ui/components/PermissionsCard.kt avisos con botones según lo que falte
  ui/list/EventListViewModel.kt, EventListScreen.kt
  ui/calendar/CalendarViewModel.kt, CalendarScreen.kt, MonthGrid.kt
  ui/edit/EditEventViewModel.kt, EditEventScreen.kt
  ui/settings/PermissionsScreen.kt  estado de 3 permisos, "Probar recordatorio (1 min)", ayuda Samsung
app/src/test/java/com/agendau/reminders/ReminderTimesTest.kt
```

Rutas: `lista`, `calendario`, `editar?eventId={eventId}` (Long, −1 = nuevo), `permisos`. Rutas string (sin kotlinx-serialization).
ViewModels: `viewModelFactory { initializer { val c = (this[APPLICATION_KEY] as AgendaApp).container; XxxViewModel(c.repository, createSavedStateHandle()) } }`.

## 3. Modelo de datos

```
@Entity(tableName = "events", indices = [Index("dueDateEpochDay")])
Event(
  @PrimaryKey(autoGenerate = true) id: Long = 0,
  title: String,
  type: EventType,          // Room guarda enums por nombre
  subject: String,          // puede ir vacía
  dueDateEpochDay: Long,    // LocalDate.toEpochDay()
  dueMinuteOfDay: Int,      // 0..1439, hora local de pared
  notes: String,
  completed: Boolean = false,
  createdAt: Long           // epoch millis
)
```

Fecha/hora como hora de pared local: un examen a las 10:00 sigue a las 10:00 aunque cambie la zona; las 9:00 se recalculan con `ZoneId.systemDefault()` al programar.

DAO:
- `observeUpcoming(today): Flow<List<Event>>` — `WHERE dueDateEpochDay >= :today OR completed = 0 ORDER BY dueDateEpochDay, dueMinuteOfDay` (incluye vencidos sin completar)
- `observeBetween(start, end): Flow<List<Event>>`
- `observeById(id): Flow<Event?>`, `suspend getById(id): Event?`
- `suspend getPendingFrom(today): List<Event>` — `completed = 0 AND dueDateEpochDay >= :today`
- `suspend insert(e): Long`, `update(e)`, `delete(e)`, `setCompleted(id, done)`

Repository:
- `save(e)`: insert/update y luego `scheduler.schedule(e.copy(id))`
- `delete(e)`: cancela y borra
- `setCompleted(id, done)`: si done cancela alarmas y notificación; si no, reprograma
- `rescheduleAll()`: programa cada evento de `getPendingFrom(today)`

## 4. Recordatorios

Regla (`ReminderTimes`): para offset en (2, 1), `trigger = ZonedDateTime.of(dueDate.minusDays(offset), LocalTime.of(9,0), zone).toInstant()`; solo si `trigger > now`. Siempre, no solo al crear. Eventos completados no se programan.

`requestCode = (eventId * 10 + offset).toInt()`, también id de notificación.

`ReminderScheduler.schedule(event)`:
1. `cancel(event.id)` primero (ambos offsets).
2. Si completado, terminar.
3. Por trigger: PendingIntent a `ReminderReceiver`, action `com.agendau.action.REMIND`, extras `eventId` y `offset`, `getBroadcast(ctx, requestCode, intent, FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT)`.
4. Si `SDK_INT < 31 || canScheduleExactAlarms()` → `setExactAndAllowWhileIdle(RTC_WAKEUP, ...)`; si no → `setAndAllowWhileIdle` (respaldo).

`cancel(id)`: por offset, mismo Intent y action con `FLAG_NO_CREATE or FLAG_IMMUTABLE`; si no es null, `alarmManager.cancel(pi)` y `pi.cancel()`; luego `notificationHelper.cancel(requestCode)`.

`ReminderReceiver` (exported=false), `goAsync()` + `launch` en applicationScope con `pending.finish()` en finally:
- REMIND: `getById`; si null o completado, nada. Si `areNotificationsEnabled()`, `show(event, offset)`.
- MARK_DONE: `repository.setCompleted(id, true)`.

`RescheduleReceiver` (exported=true; acciones protegidas del sistema): valida la action, `goAsync`, `repository.rescheduleAll()`. Además `rescheduleAll()` en `AgendaApp.onCreate` (cubre forzar detención o que Samsung mate la app).

Canal: id `recordatorios`, nombre "Recordatorios", descripción "Avisos 2 días y 1 día antes de cada evento", IMPORTANCE_HIGH, creado en `Application.onCreate`.

Notificación: smallIcon `ic_notification`; título "En 2 días: {título}" / "Mañana: {título}"; texto "{Tipo} · {Materia} · {fecha} {HH:mm}"; CATEGORY_REMINDER, PRIORITY_HIGH, autoCancel. Content intent a MainActivity con `EXTRA_EVENT_ID` (mismo requestCode, IMMUTABLE). Acción "Marcar completado": broadcast MARK_DONE con action distinta para no chocar con el PendingIntent de la alarma.

Alarma exacta: **USE_EXACT_ALARM** (API 33+, concedido al instalar, sin restricción de Play en sideload). Además `SCHEDULE_EXACT_ALARM` con `maxSdkVersion="32"`. API 26-30 no necesita permiso. Mantener `canScheduleExactAlarms()` por defensa. No usar `setAlarmClock`.

Batería (Samsung): comprobar `PowerManager.isIgnoringBatteryOptimizations(pkg)`; botón "Permitir en segundo plano" → `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` con `package:` (permiso `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), respaldo `ACTION_APPLICATION_DETAILS_SETTINGS`. Ayuda: "En Samsung: Ajustes › Aplicaciones › Agenda U › Batería › Sin restricciones, y comprueba que no esté en 'Aplicaciones en suspensión'".

POST_NOTIFICATIONS: en API 33+ pedir con `rememberLauncherForActivityResult(RequestPermission)` en el primer arranque (LaunchedEffect en NavHost). Si se deniega, `PermissionsCard` con botón a `ACTION_APP_NOTIFICATION_SETTINGS`.

## 5. Manifest

Permisos: POST_NOTIFICATIONS, USE_EXACT_ALARM, SCHEDULE_EXACT_ALARM (maxSdkVersion=32), RECEIVE_BOOT_COMPLETED, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS.

`<application>`: `android:name=".AgendaApp"`, label `@string/app_name` ("Agenda U"), icon/roundIcon mipmap, theme `@style/Theme.AgendaU` (hereda de `android:Theme.Material.Light.NoActionBar`).

- MainActivity: exported=true, singleTop, MAIN/LAUNCHER.
- ReminderReceiver: exported=false.
- RescheduleReceiver: exported=true, intent-filter BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED.

## 6. Build, firma y CI

`app/build.gradle.kts`:
- namespace y applicationId `com.agendau`
- `versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1`, `versionName = "1.0.$versionCode"`
- signingConfig debug con `rootProject.file("keystore/debug.keystore")`, storePassword/keyPassword `android`, alias `androiddebugkey`
- `buildFeatures.compose = true`; Java 17; `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }`
- `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`

Keystore (una vez, commitear):
```
keytool -genkeypair -keystore keystore/debug.keystore -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

`.github/workflows/android.yml`: `on: [push, workflow_dispatch]`, job en ubuntu-latest:
checkout@v4 → setup-java@v4 (temurin 17) → gradle/actions/setup-gradle@v4 → `chmod +x gradlew` → `./gradlew testDebugUnitTest assembleDebug --stacktrace` → upload-artifact@v4 (`agenda-u-debug-${{ github.run_number }}`, `app/build/outputs/apk/debug/*.apk`, `if-no-files-found: error`).

Wrapper: generarlo **antes** de los build.gradle.kts (si no, intenta resolver AGP desde Google Maven): `/opt/gradle/bin/gradle wrapper --gradle-version 8.14.3 --distribution-type bin` con settings mínimo; luego `git update-index --chmod=+x gradlew`. Si falla, generarlo en un directorio temporal y copiar `gradlew*` y `gradle/wrapper/*`.

## 7. UI

**Próximos:** secciones "Vencidos", "Hoy", "Mañana", luego fecha larga (LazyColumn + stickyHeader). TopAppBar con "Mostrar completados" (SavedStateHandle) e icono a Permisos. Tocar tarjeta → editar; checkbox → setCompleted. `today` recalculado en ON_RESUME.

**Calendario:** cabecera "diciembre 2026" con ‹ ›; fila L M X J V S D (empieza lunes); cuadrícula 6×7 a mano (Row/Column con weight); hoy con contorno, seleccionado relleno primary; hasta 3 puntos por tipo bajo el número. ViewModel con `YearMonth` y `selectedDate`; `flatMapLatest` sobre el mes → `observeBetween`; eventos del día seleccionado debajo.

**Crear/editar:** Título (obligatorio), tipo con `SingleChoiceSegmentedButtonRow`, Materia, Fecha (`DatePickerDialog`), Hora (`TimePicker` en AlertDialog, 24 h), Notas multilínea. En edición: "Completado" y borrar con confirmación. Por defecto mañana 23:59. Guardar → `repository.save` + `popBackStack`.

Riesgo: `DatePickerState.selectedDateMillis` es medianoche **UTC**: convertir con `Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()`.

## 8. Bloques

**Bloque 1 — esqueleto, build y CI.** Verificación: CI verde; el APK abre una pantalla con tema dinámico.
1. `.gitignore`, `settings.gradle.kts` mínimo, wrapper 8.14.3, gradlew ejecutable.
2. `libs.versions.toml`, build raíz, `gradle.properties`, `app/build.gradle.kts` completo (Room y KSP incluidos).
3. Keystore y `keytool -list`.
4. Manifest mínimo, strings (es), themes, icono adaptativo vectorial, `ui/theme/*`.
5. `AgendaApp`, `AppContainer` vacío, `MainActivity` con Scaffold de prueba.
6. Workflow. Push y revisar CI; si falla una versión, usar la alternativa.

**Bloque 2 — datos y recordatorios.** Verificación: tests en CI; en el teléfono, la prueba de 1 min notifica con pantalla apagada.
7. `data/*` conectado en AppContainer.
8. `ReminderTimes` + `ReminderTimesTest`: evento en 5 días → 2 triggers; evento mañana 8:00 con now hoy 10:00 → 0; pasado mañana con now hoy 8:00 → 2, con now 9:30 → solo 1 día; cambio de horario en Europe/Madrid → siguen a las 9:00 locales.
9. `NotificationHelper` y `ReminderScheduler`.
10. `ReminderReceiver`, `RescheduleReceiver`, permisos y receivers en manifest, `rescheduleAll` en `AgendaApp.onCreate`.
11. `util/Permissions.kt` y `PermissionsScreen` con "Probar recordatorio (1 min)" (requestCode reservado `Int.MAX_VALUE`).

**Bloque 3 — UI completa.** Verificación manual en el S25 Ultra: crear/editar/completar/borrar, cambio de zona, reinicio, tema claro/oscuro.
12. `AgendaNavHost` + `EXTRA_EVENT_ID` desde notificación.
13. Edición.
14. Lista y `EventCard`.
15. Calendario.
16. `PermissionsCard`, petición de POST_NOTIFICATIONS, pulido de `PermissionsScreen`.
17. Cadenas en `strings.xml`; prueba de actualización del APK encima del anterior.

## 9. Riesgos
- Versiones de Google Maven sin verificar: decide el primer CI.
- "Aplicaciones en suspensión" de Samsung puede retrasar alarmas: exención de batería + `rescheduleAll` al abrir.
- Forzar detención borra alarmas: se recuperan al abrir la app.
- Cambiar de keystore obliga a desinstalar una vez.
- `goAsync` ~10 s: suficiente para pocas consultas a Room.
