# Requisitos v5 — correcciones de los betatesters (aprobadas por el usuario)

Base: `main` (v4 publicada como release v4.0.32). Trabajo en `claude/app-v5`. Regla del proyecto: sin comentarios en el código.

## 1. Unir el curso del horario con el del sílabo
- Caso real: el usuario importa primero el horario (crea el curso "Tec. de materiales", nombre recortado de la captura) y luego el sílabo, que crea otro curso "Tecnología de los materiales". Deben ser el mismo curso.
- Al importar un sílabo, buscar el curso existente del ciclo actual por código, por nombre normalizado y, si no, con el emparejamiento difuso de `CourseMatcher` (el mismo del horario) entre el nombre del sílabo y el nombre / `scheduleName` / nombre corto de los cursos existentes. Si hay un candidato claro, la pantalla de revisión lo preselecciona como "curso existente" (el usuario puede cambiarlo a nuevo). Al crear: el curso toma el nombre completo del sílabo, conserva su horario y su `scheduleName`, y actualiza código y créditos.
- Simétrico: al importar un horario cuando ya existe el curso creado por el sílabo, el emparejamiento ya funciona (v4); verificar con test que también empareja cuando el curso existente tiene nombre completo.
- **"Unir con otro curso"** en el detalle del curso (menú): elegir el otro curso del mismo ciclo, confirmar, y pasar al curso que se conserva todas las tareas, sesiones de horario y adjuntos del otro; conservar el nombre más largo, el código y créditos no vacíos, el `scheduleName` no vacío; borrar el curso sobrante; reprogramar recordatorios si hace falta. Transacción. Test JVM de la lógica pura de fusión de campos.

## 2. Notas al instante
- En el detalle del curso, al escribir una nota o un peso (y en el simulador), la nota del curso, el mensaje "necesitas X" y el promedio ponderado se actualizan en cada pulsación, sin cerrar el teclado ni pulsar OK. Valor inválido o vacío a medio escribir: no rompe ni guarda basura (se ignora hasta que sea válido). Guardado en base con debounce corto (~400 ms) o al salir; la UI usa el valor en memoria inmediatamente.

## 3. Centi enojado se corta
- En el easter egg, al sacudirse, el dibujo (cuerpo y símbolo de enojo) se recorta por los bordes. El área de dibujo debe incluir margen suficiente para la amplitud de la sacudida, el símbolo de enojo y los destellos de ¡hecha!, en todos los tamaños (Inicio, vacío, Notas, diálogos), sin cambiar el tamaño visual de Centi en reposo.

## 4. Editar tarea: Peso, "De" y partes con nota
- Textos: "Cantidad" → **"Peso"**; "Notas" (campo de texto libre) → **"Descripción"** (también donde se muestre).
- Selector de valor: **Ninguno / Con peso** (se elimina "Puntos"). Con peso = porcentaje (0–100) + campo **"De"** como lista desplegable con dos opciones: **"de la nota total"** (por defecto) y **"Otro… (escribir)"** que muestra un campo de texto. En tarjetas y Notas se muestra "25 %" y debajo "de la nota total" o el texto escrito.
- **Partes con nota (opcional)**: interruptor "Dividir en partes" con dos modos:
  - **Por porcentaje**: cada parte tiene nombre, porcentaje de la actividad y nota 0–20 opcional. Aviso si los porcentajes no suman 100.
  - **Por puntos (sobre 20)**: cada parte tiene nombre, puntos máximos y puntos obtenidos (0–máx). Aviso si los máximos no suman 20.
  - Añadir, editar, borrar y reordenar partes. Resumen en vivo: "Nota del trabajo hasta ahora: 15,7 · 60 % de las partes con nota · falta Exposición (40 %)" o "17,5 / 20 · Póster 7/8 · Exposición 10,5/12".
  - Con partes, la nota de la actividad se calcula sola (no se escribe a mano). Para Notas: por porcentaje, la actividad aporta Σ(nota·%parte/100)·peso/100 y cuenta como evaluada solo la fracción con nota (peso·Σ%parte con nota/100), de modo que "necesitas X" y el % evaluado son correctos con partes pendientes; por puntos, la nota es Σ obtenidos cuando todas tienen nota, y mientras falten, cuenta evaluada la fracción Σmáx con nota/20 con nota parcial Σobtenidos·20/Σmáx con nota. Funciones puras con tests (incluido el ejemplo de la maqueta: 40 %→15, 20 %→17, 40 % sin nota ⇒ 15,67 sobre el 60 %; y Póster 8→7, Exposición 12→10,5 ⇒ 17,5).
  - El diálogo "¿Qué nota sacaste?" al completar una tarea con partes abre las partes en lugar de una sola nota.
  - En el detalle del curso, una evaluación con partes muestra su nota calculada (no editable en línea) y al tocarla se abre Editar; el simulador permite simular las partes pendientes.
- Se elimina la sección "Puntos (no cuentan para el promedio)" del detalle del curso.
- **Pasos** (checklist sin nota) se mantienen tal cual, separados de las partes.
- Sugerencias desde foto/PDF de rúbrica: las líneas "Póster 8 p.", "Exposición 12 p." bajo un entregable se sugieren como **partes por puntos** (chip "Usar como partes") en lugar de pasos.
- Maqueta aprobada: `design/mockups/centi-subnotas.png` (la opción "de la nota EVC" que aparece en la maqueta se descartó: solo "de la nota total" y "Otro… (escribir)").

## 5. Datos
- Migración Room 3 → 4 sin perder datos: tabla de partes (id, eventId con cascada, posición, nombre, modo implícito en el evento, porcentaje o puntos máximos, nota/puntos obtenidos), columna en `events` para el modo de partes (NONE / PERCENT / POINTS) y lo que haga falta para "De" ("de la nota total" por defecto; el texto libre en `valueOf`). Las tareas existentes con `valueKind = POINTS` pasan a NONE y su "N pts" se antepone a la descripción. `valueOf` vacío o "de la nota" → "de la nota total". Test JVM contra `4.json` (y commitear `4.json` extraído del log de CI como en v4).

## 6. Fuera de alcance
- Compartir curso, widget y recorrido inicial con Centi siguen para el final.
