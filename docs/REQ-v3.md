# Requisitos v3 — Centi (aprobados por el usuario)

Base: rama `claude/app-v2` (v2 descrita en `docs/PLAN-v2.md`). Trabajo en `claude/app-v3`.
Maqueta aprobada: `design/mockups/centi-diseno-v3.png` (pantallas 1 Mazo, 2 Importar sílabo, 3 Cursos/Notas). Los datos de la maqueta son inventados.

## 1. Tema claro y oscuro
- Ajuste "Tema": Sistema (por defecto) / Claro / Oscuro, guardado en SharedPreferences.
- Paleta oscura cuidada (no negro puro): fondo ~`#141218`, superficies de carta ~`#221E2B`, textos `#E6E0E9`, morado de marca claro `#D2BBFF` para acentos. Las cartas en oscuro mantienen el color del curso en la franja y la esquina, con el resto de la cara oscura.
- Todos los colores (cursos, tipos, globo de Centi) tienen variante clara y oscura con contraste suficiente.

## 2. Ciclos y cursos
- **Ciclo**: nombre ("2026-2"), lunes de la semana 1, número de semanas (16 por defecto). Precargado: **2026-2, inicio lunes 24 de agosto de 2026** (fuente: ulima.edu.pe). El usuario puede crear otro ciclo y marcarlo como actual. Sustituye al ajuste "Inicio del ciclo" de v2.
- **Curso**: nombre, nombre corto (p. ej. "TECNO", editable; por defecto derivado del nombre), código (p. ej. 710090, opcional), créditos (entero, por defecto 3), color (índice de una paleta de 8 colores distinguibles entre sí y del morado de marca, con variantes clara y oscura), ciclo.
- Color asignado automáticamente: el primero de la paleta no usado por otro curso del ciclo; editable.
- Las tareas académicas pertenecen a un curso (opcional pero sugerido). El campo de texto "materia" de v2 se convierte en curso (ver migración).

## 3. Tipos: académicas y eventos
Al crear, primero se elige **Académica** o **Evento**.
- **Académicas** (con abreviatura, como las usa el usuario en su Excel): Examen `EE`, Práctica `PR`, Laboratorio calificado `LB`, Trabajo de investigación / proyecto `TI`, Informe `IF`, Sustentación / exposición `SU`, Ejercicio o evaluación continua `EC`, Participación `PP`, Tarea `TA`.
- **Eventos** (sin nota): Congreso, Charla, Taller, Sesión de laboratorio, Visita técnica, Otro.
- Regla: lo que tiene peso en la nota es académico.

## 4. Completar ya no borra
- Completar = estado HECHA con fecha de completado. Sale del Mazo, de Todas y del Calendario (filtro "mostrar hechas" opcional en Todas), pero se conserva para Notas y para las patas de Centi.
- Al completar una académica con peso, Centi pregunta (opcional) "¿Qué nota sacaste?" (0–20, admite decimales con coma o punto; se puede omitir y ponerla luego en Notas).
- Se mantiene "Deshacer". La acción "Completar" de la notificación marca como hecha.
- Borrar de verdad: desde Editar (icono de papelera con confirmación).

## 5. Pantalla Mazo (rediseño, pantalla 1 de la maqueta)
- Cabecera: "centi" (marca), icono de Ajustes. Línea "Semana N de 16 · ciclo 2026-2" con barra de progreso del ciclo (fuera de ciclo: "Ciclo terminado" / "Empieza en X días").
- Chips de filtro por curso (Todos + un chip por curso con su color) y uno "Eventos".
- **Mazo vertical apilado**: carta delantera completa; detrás se ven hasta 4 cartas como franjas escalonadas por arriba (~28 dp cada una, escala ligeramente menor) mostrando solo color del curso, "Curso corto · título" y el valor. Mantener la interacción de v2: arrastrar a cualquier lado lanza la carta estilo Tinder y pasa al fondo; la siguiente sube; al final vuelve al principio. Al lanzar, la animación debe verse como si la carta fuera a ponerse detrás.
- **Cara de la carta**: aspecto de carta de casino (fondo crema `#FFFDF9` en claro, superficie oscura en oscuro, borde fino y marco interior del color del curso).
  - Arriba a la izquierda: cuadradito del color + nombre del curso.
  - **Esquina superior derecha**: valor grande ("20%" o "2p") y debajo en pequeño de qué es ("de la nota", "de la nota EVC", "del examen 2", según `valueOf`). Eventos: "★" y "Evento".
  - **Esquina inferior izquierda**: lo mismo girado 180°, como una baraja real.
  - Centro: insignia de tipo (p. ej. "EXAMEN · EE"), título grande, fecha larga + "Semana N", y "Fecha estimada" si viene de una semana del sílabo y no se ha confirmado; cuenta regresiva ("En 3 días", "Mañana", "Vencida hace 2 días" en rojo).
- Toque: editar. Pulsación larga: hoja con "Marcar como hecha", "Editar", "Cancelar" (como v2).
- **Centi abajo a la izquierda** con globo de texto (ver §8). FAB "+" abajo a la derecha (crear manual, importar sílabo, foto/PDF).
- Barra inferior: **Mazo · Todas · Calendario · Notas**.
- Todas y Calendario usan el color del curso (barra lateral / puntos del calendario).

## 6. Notas (pestaña nueva, pantalla 3 de la maqueta, y el Excel del usuario)
El usuario llevaba sus notas en un Excel: un bloque por curso con créditos, y filas por semana con abreviatura del tipo, porcentaje y nota; nota final del curso arriba; abajo el promedio ponderado del ciclo.
- Cabecera: **Promedio ponderado del ciclo** y las patas de Centi (§7).
- Una tarjeta por curso (color del curso): nombre, créditos, nota acumulada, % evaluado, barra de progreso y mensaje:
  - si falta evaluar: "Necesitas X en lo que falta para aprobar" (X = (10,5 − acumulado) / (pendiente/100)), redondeado a 1 decimal; si X ≤ 0: "¡Ya aprobaste, jefe!"; si X > 20: mensaje amable de que no alcanza aunque saques 20.
  - si todo está evaluado: nota final y "Aprobado" / "Desaprobado".
- Al abrir un curso: lista de sus evaluaciones (abreviatura, semana, %, nota) editable en línea; añadir evaluación; editar créditos, nombre corto, color; borrar curso (con confirmación; sus tareas quedan sin curso).
- Se rellena sola con las cartas académicas del curso (las importadas del sílabo y las manuales con peso %). Las de puntos no cuentan para el promedio del curso (solo se muestran).
- **Fórmulas (exactas como en el Excel del usuario):**
  - Nota del curso = Σ(nota × peso / 100) sobre las evaluaciones con nota; se muestra con 2 decimales.
  - Aprueba si la nota final ≥ **10,5** (en la U se redondea a 11).
  - Nota redondeada del curso = redondeo a entero con mitades hacia arriba (14,70 → 15; 12,25 → 12; 17,50 → 18).
  - **Promedio ponderado** = Σ(nota redondeada × créditos) / Σ(créditos) de los cursos con nota final; 4 decimales en pantalla como el Excel (14,0500) o 2 (decidir), redondeo normal.
  - Advertir si los pesos de un curso no suman 100 %.
- **Test obligatorio** con los datos reales del Excel (usar nombres genéricos "Curso A…F" en el repo):
  - A (3 cr): EC 15→13, EE 25→19, EE 20→19, IF 10→15, EE 30→9 ⇒ 14,70
  - B (4 cr): EE 15→14, EE 20→10, EE 20→7, EE 20→10, TI 25→14 ⇒ 11,00
  - C (4 cr): EE 25→7, EE 25→11, LB 10→17, PR 15→17, EE 25→14 ⇒ 12,25
  - D (3 cr): LB 5→15, EE 20→11, LB 5→17, EE 20→11, TI 20→18, EE 30→11 ⇒ 12,90
  - E (3 cr): PR 5→19, EE 35→13, PR 5→17, PR 20→18, EE 35→19 ⇒ 16,60
  - F (3 cr): SU 25→15, TI 25→17, EC 25→19, PP 25→19 ⇒ 17,50
  - Promedio ponderado ⇒ **14,05** (con notas redondeadas 15, 11, 12, 13, 17, 18).

## 7. Las 100 patas de Centi
- Cada carta marcada como hecha en el ciclo actual le da una pata a Centi (contador "34 / 100"; puede pasar de 100 y mostrar "100+").
- **Centi dibujado en Compose (Canvas), procedural**, con el estilo del logo (silueta de segmentos redondeados separados por huecos, patas finas, antenas con bolitas, ojo). Su número de segmentos crece con las patas (1 segmento = 2 patas, con un mínimo visual y un máximo que quepa, curvándose en S o en espiral si es largo). Animaciones: ondulación suave en reposo, parpadeo ocasional, salto/alegría al completar una carta.
- Hitos con accesorio: 25 (gorra), 50 (casco de ingeniero), 75 (lentes), 100 (birrete de graduado). Dibujados en el mismo Canvas.
- El Centi pequeño del Mazo puede tener tamaño fijo pero lleva el accesorio actual.

## 8. Personalidad de Centi (globo de texto)
- Función pura `CentiSpeech.message(contexto)` con reglas por prioridad y variedad (varias frases por situación, rotación determinista por día para que no cambie cada recomposición). Español peruano neutro, cercano, trata al usuario de "jefe". Ejemplos de situaciones:
  - algo vence hoy / mañana (mencionar título y peso), algo vencido sin marcar,
  - examen de peso alto (≥ 25 %) en ≤ 7 días,
  - semana libre o mazo vacío ("Nada pendiente. ¿Un descanso, jefe?"),
  - saludo según la hora ("¿Qué haremos hoy, jefe?", "Buenas noches, jefe, ¿algo para mañana?"),
  - tras completar ("¡Una pata más! Van 35"), hitos de patas,
  - notas: curso en riesgo ("En Suelos necesitas 14 en lo que falta, ¡a darle!").
- Tocar a Centi muestra el siguiente mensaje; mantener pulsado lo oculta hasta mañana.
- Tests de las reglas principales.

## 9. Recordatorios según el peso
- Peso ≥ 25 %: 7, 3 y 1 día antes. Peso 10–24 %: 3 y 1. Peso < 10 %, sin peso o puntos: 1 día antes. Eventos: 1 día antes. Siempre a las 9:00 locales, solo si están en el futuro. Ajuste para desactivar los avisos tempranos (volver a 2 y 1 días).
- Actualizar `ReminderTimes` y sus tests; los requestCode deben seguir siendo únicos por (evento, offset).
- Las hechas no tienen recordatorios.

## 10. Importar sílabo (pantalla 2 de la maqueta)
- Desde el FAB: "Importar sílabo (PDF)". Los sílabos de la U de Lima son PDF con texto digital: extraer **el texto con posiciones** (librería gratuita offline, p. ej. PdfBox-Android `com.tom-roush:pdfbox-android`; verificar versión y licencia Apache 2.0) y reconstruir la tabla. Si el PDF no tiene texto (escaneado), caer a ML Kit (líneas con bounding boxes) con el mismo algoritmo.
- Datos a extraer:
  - "Asignatura" → nombre del curso (p. ej. "Tecnología de los materiales", "Fundamentos del Planeamiento Urbano y Regional").
  - "Código" → 710090. "Créditos" → "Tres (3)" ⇒ 3.
  - Tabla de **Evaluación** con columnas `N.º | Semana | Tipo de evaluación | Peso | Calificación | Logro | Uso de IA`. Las celdas de "Tipo de evaluación" pueden ocupar 2 líneas ("Práctica en laboratorio" / "1"), la tabla puede continuar en la página siguiente, y "Calificación" contiene porcentajes que NO son el peso ("100% Grupal", "60% grupal 40% individual"): usar las posiciones x de las cabeceras para asignar columnas y las filas del N.º/Peso para agrupar.
  - Modalidad grupal/individual (de "Calificación") como dato informativo.
- Ejemplos reales (el texto ya extraído está en la conversación del coordinador; resumen):
  - 710090 Tecnología de los materiales, 3 cr: 1 · sem 3 · Práctica en laboratorio 1 · 5% · Grupal; 2 · 6 · Examen Escrito 1 · 20% · Individual; 3 · 9 · Práctica en laboratorio 2 · 5% · Grupal; 4 · 11 · Examen Escrito 2 · 20%; 5 · 13 · Trabajo de investigación · 20% · Grupal; 6 · 15 · Examen Escrito 3 · 30%.
  - 710059 Fundamentos del Planeamiento Urbano y Regional, 3 cr: 1 · sem 5 · Sustentación · 25%; 2 · 11 · Trabajo de Investigación · 25% (60% grupal 40% individual); 3 · 14 · Ejercicio Colaborativo · 25%; 4 · 16 · Participación · 25% (la fila 2 cruza el salto de página).
- Mapeo de tipo: "Examen…" → EE; "Práctica en laboratorio…" → LB; "Práctica…" / "Práctica calificada" → PR; "Trabajo de investigación" / "Proyecto" → TI; "Informe" → IF; "Sustentación" / "Exposición" → SU; "Ejercicio colaborativo" / "Evaluación continua" → EC; "Participación" → PP; "Tarea" → TA; otro → PR.
- Fecha = viernes de la semana N del ciclo actual (`inicio + (N−1)·7 + 4`), marcada como estimada. Valor = PERCENT con `valueOf` = "de la nota".
- Pantalla de revisión: curso detectado (nuevo o el existente con mismo código o nombre normalizado), color con selector, créditos; lista de evaluaciones con casilla, tipo, semana → fecha, peso, editables; aviso si los pesos no suman 100 %; Centi con un consejo; botón "Crear N cartas". Si el curso ya tenía cartas importadas, avisar de duplicados.
- **Tests** del parser de tabla con fixtures de tokens posicionados (texto + x + y + página) construidos a partir de esos dos sílabos, solo con las secciones de información general (sin nombres de docentes) y de evaluación. **No commitear los PDF originales ni datos personales.**

## 11. Migración de datos
- La app ya está instalada con datos (base `centi.db` v1). Migración Room 1 → 2 sin perder datos: crear tablas de ciclos y cursos, añadir columnas nuevas a `events`, convertir cada `subject` distinto no vacío en un curso del ciclo 2026-2 con color automático, mapear tipos (TAREA→TA, EXAMEN→EE, CONGRESO→evento Congreso, OTRO→evento Otro), estado pendiente.

## 12. Fuera de alcance de v3
Compartir curso con amigos, widget, sonido de baraja, recorrido inicial con Centi (siguiente versión).
