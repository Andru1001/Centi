# Centi — app Android de tareas y eventos universitarios

## Flujo de trabajo con modelos
- Conversación principal (Opus): coordina y decide.
- `planner` (Opus): diseña antes de cada funcionalidad.
- `builder` (Sonnet): implementa el plan.
- `researcher` (Haiku): busca docs/versiones y localiza código.
Para cada funcionalidad: researcher (si hace falta) → planner → builder → revisión.

## Producto
- Dispositivo objetivo: Samsung Galaxy S25 Ultra (Android 15+/One UI).
- Cartas académicas (examen, práctica, laboratorio, trabajo, informe, sustentación, evaluación continua, participación, tarea; con abreviatura y peso en %) y eventos (congreso, charla, taller, etc.), agrupadas por curso dentro de un ciclo académico (v3).
- Recordatorios según el peso a las 9:00: peso >= 25 %: 7, 3 y 1 día antes; 10-24 %: 3 y 1; el resto y los eventos: 1 día antes. Ajuste para volver a 2 y 1 días.
- Completar una carta la marca como hecha (no la borra); si tiene peso se puede anotar la nota (0-20). Las notas alimentan la pestaña Notas (promedio ponderado del ciclo, aprobado con 10,5).
- Datos locales en el teléfono (Room, `centi.db`; la migración 1 a 2 conserva los datos de v2).
