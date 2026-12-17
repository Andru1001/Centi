# Centi — app Android de tareas y eventos universitarios

## Flujo de trabajo con modelos
- Conversación principal (Opus): coordina y decide.
- `planner` (Opus): diseña antes de cada funcionalidad.
- `builder` (Sonnet): implementa el plan.
- `researcher` (Haiku): busca docs/versiones y localiza código.
Para cada funcionalidad: researcher (si hace falta) → planner → builder → revisión.

## Reglas de código
- No escribir comentarios en el código (ni `//`, ni `/* */`, ni KDoc, ni `<!-- -->`, ni `#` en scripts o configuración). Solo código.

## Producto
- Dispositivo objetivo: Samsung Galaxy S25 Ultra (Android 15+/One UI).
- Tareas académicas (examen, práctica, laboratorio, trabajo, informe, sustentación, evaluación continua, participación, tarea; con abreviatura y peso en %) y eventos (congreso, charla, taller, etc.), agrupadas por curso dentro de un ciclo académico. En Inicio se ven como tarjetas apiladas; la app no usa las palabras "mazo", "carta" ni "pata" (lo comprueba `NoForbiddenWordsTest`).
- Centi es el logo original animado con sprites (`design/centi-anim`, `centi/AnimatedCenti.kt`): reposo, caminando, ¡hecha!, enojado (easter egg: 10 toques en 5 s) y mensajes de ayuda en un globo. Respeta "quitar animaciones" del sistema.
- Recordatorios según el peso a las 9:00: peso >= 25 %: 7, 3 y 1 día antes; 10-24 %: 3 y 1; el resto y los eventos: 1 día antes. Ajuste para volver a 2 y 1 días.
- Completar una tarea la marca como hecha (no la borra); si tiene peso se puede anotar la nota (0-20). Las notas alimentan la pestaña Notas (promedio ponderado del ciclo, aprobado con 10,5; cabecera con Centi y "llevas N de M trabajos hechos").
- Datos locales en el teléfono (Room, `centi.db`; la migración 1 a 2 conserva los datos de v2; v4 añade la migración 2 a 3: horario, subtareas, adjuntos).
- v4 completa (H1–H4, rama `claude/app-v4`, plan en `docs/PLAN-v4.md`): Centi animado, easter egg, tarjetas nuevas y renombrado; subtareas y adjuntos; horario y fechas estimadas; "Empieza hoy" (chip y aviso opcional a las 9:00), semana pesada, mensajes útiles de Centi y simulador "¿y si saco…?" en el detalle del curso.
