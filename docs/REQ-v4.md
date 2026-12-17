# Requisitos v4 — Centi (aprobados por el usuario)

Base: rama `claude/app-v3` (v3 terminada: G1–G4 de `docs/PLAN-v3.md`). Trabajo en `claude/app-v4`, creada desde `claude/app-v3`.
El usuario probó v3 en su S25 Ultra en tema oscuro: todo funciona. Lo que sigue son las correcciones y funciones nuevas que pidió.

## 1. Centi animado a partir del logo original (aprobado)
- **Se elimina el Centi procedural** de v3 (`CentiLayout`, `CentiView`, `Accessories`, sombreros, patas, hitos) en todas partes: Inicio, globo, diálogos de nota, Notas, estados vacíos, importador.
- Centi = el logo original (`design/logo/centi-original.jpg`, el mismo del ícono de la app) separado en piezas: `design/centi-anim/parts/*.png` (29 sprites blancos con alfa suave: cabeza `seg00`, segmentos `seg01`–`seg11` (11 = cola), 2 antenas, patas) y `design/centi-anim/parts/centi_manifest.json` (posición de cada sprite en un lienzo de 520×400, pivote de cada segmento, punto de unión de patas/antenas, centro y radio del ojo). Se tiñen con ColorFilter.
- Quieto debe verse **idéntico al logo**: solo transformaciones rígidas por pieza (traslación y rotación), nunca escalas que deformen.
- Animaciones (referencia exacta de amplitudes y fases en `design/centi-anim/render.py`, función `frame`; el usuario aprobó el GIF generado con ese script):
  1. **Reposo** (siempre): onda que recorre los segmentos (desplazamiento vertical ~4 px y rotación ~1,5° en coordenadas del lienzo, desfase 0,55 rad por segmento, periodo ~2,4 s), antenas oscilando ±7°, patas ±5°, parpadeo cada pocos segundos (ojo → rendija).
  2. **Caminando** (al pasar de una tarea a otra en Inicio): onda más rápida y amplia, patas alternadas ±16°.
  3. **¡Hecha!** (al completar): dos saltitos con un ligero retraso por segmento y destellos (estrellas de 4 puntas) cerca de la cabeza.
  4. **Enojado** (easter egg): sacudida horizontal, ceja fruncida recortada sobre el ojo y símbolo de enojo.
- Colores de Centi: **morado más oscuro** que en v3. Claro: `#5B21B6`. Oscuro: `#8B5CF6`. En las cabeceras moradas va en blanco.
- Respeta "reducir animaciones" del sistema (si está activado, Centi quieto salvo el parpadeo).

## 2. Easter egg
- Tocar 10 veces a Centi en Inicio (en ≤ 5 s): animación de enojo y globo **"¡Cha, qué pasa, chochera!"** (2–3 variantes criollas en la misma línea, p. ej. "¡Oe, oe, chochera, ya pe!"). Entre el toque 4 y el 9 puede reaccionar levemente ("Jaja, cosquillas", "Oe…"). Sin vibración molesta.

## 3. Tarjetas de Inicio (correcciones)
- **Quitar la esquina inferior girada 180°.** Usar ese espacio para la información útil; nada debe cortarse (en la captura del usuario "Vencida hace 95 días" salía recortado). La cuenta regresiva y la fecha siempre visibles; el título puede tener 3 líneas máx. con elipsis.
- Mantener la esquina superior derecha con el valor ("5%" y "de la nota").
- **Tarjetas de detrás con diseño propio**: hoy son bloques de color plano idénticos y no se distingue cuántas hay. Cada franja trasera debe tener borde, sombra suave, tono alternado/escalonado y su contenido: punto del color del curso + nombre corto + título + valor. Debe poder contarse cuántas hay a simple vista. Si hay más de 4 detrás, indicarlo ("+3").
- **No usar las palabras "mazo" ni "carta" en la app.** Pestaña "Mazo" → **"Inicio"**. Textos: "1 de 6", "Nueva tarea", "Crear 6 tareas", "Marcar como hecha", "N tareas creadas", etc. Revisar todos los strings y textos fijos (también en notificaciones, Snackbars, Centi y accesibilidad).
- Tema oscuro: el acento morado actual (`#D2BBFF`) es demasiado pastel; usar un morado algo más intenso (p. ej. `#A78BFA`) manteniendo contraste AA.

## 4. Notas
- Quitar las patas de Centi y el contador "N / 100".
- Cabecera: Centi animado + texto tipo **"Este ciclo llevas 2 de 18 trabajos hechos en tus 4 cursos. Vamos paso a paso."** (frases variadas, sin infantilizar) + promedio ponderado como ahora.
- **Simulador "¿y si saco…?"** en el detalle del curso: modo simulación donde se escriben notas hipotéticas para las evaluaciones pendientes; muestra la nota final simulada, aprobado/desaprobado y el promedio ponderado del ciclo simulado. No guarda nada; botón "Limpiar". Diferenciar visualmente (p. ej. borde punteado, etiqueta "Simulación").

## 5. Centi con mensajes útiles (además de los de v3)
- **Fecha por confirmar:** si una tarea con fecha estimada (importada del sílabo) vence en ≤ 14 días: "El TI de Tecnología de los materiales es en 2 semanas y solo sé la semana. Confirma la fecha exacta con el profe y cámbiala aquí." Tocar el globo abre esa tarea. En la tarjeta, la etiqueta "Fecha estimada" pasa a ser un botón "Confirmar fecha" que abre el selector de fecha.
- **Semana pesada:** si una semana (del ciclo) tiene ≥ 2 evaluaciones de ≥ 20 % o la suma de pesos ≥ 40 %, avisar con ~7 días: "La semana 11 viene pesada: 2 exámenes que suman 40 %. Ve adelantando."
- **Empieza hoy:** ver §8.
- Curso en riesgo (ya existe en v3): mantener.
- Prioridad de mensajes: vencido sin marcar > vence hoy/mañana > empieza hoy > fecha por confirmar > semana pesada > curso en riesgo > saludo.

## 6. Horario (solo para estimar fechas de entrega; sin avisos de clases)
- **No** se notifican clases ni se muestran clases en Inicio (para eso está la app de la U). El horario sirve para **estimar el día de las entregas**: el sílabo da la semana N y el horario dice qué días hay clase de ese curso.
- Por curso: sesiones semanales (día, hora inicio, hora fin, aula o "Virtual NN"). Editables en el detalle del curso.
- Importar el horario desde una **captura de la app de la U** (imagen o PDF) con OCR (ML Kit) usando posiciones: columnas Lunes…Sábado en una cabecera, bloques con nombre abreviado del curso en mayúsculas ("MEC.DE SUELOS II", "TEC. DE MATERIALES", "MÉTOD.NUMÉRICOS", "FUND. PLAN. URBANO", "COS. Y PRESUPUESTOS", "DINÁMICA") y una línea con hora y aula en formatos como "7–9 AM · O2-504", "11 AM–1 PM · I2-104", "8–10 PM · VIRTUAL 61", "9–11 AM · O2-203" o en dos líneas "O2-504" / "7:00 – 10:00 AM", "11:00 AM – 2:00 PM". Eje de horas a la izquierda (7 AM … 12 AM). El día se asigna por la x del bloque respecto a las cabeceras.
- Emparejar los nombres abreviados con los cursos existentes por coincidencia difusa (prefijos de palabras sin tildes: "TEC. DE MATERIALES" ↔ "Tecnología de los materiales", "FUND. PLAN. URBANO" ↔ "Fundamentos del Planeamiento Urbano y Regional"); pantalla de revisión para confirmar o cambiar el emparejamiento y crear cursos que falten.
- **La captura del usuario contiene su nombre y código de alumno: nunca commitear la imagen ni esos datos; los tests usan tokens sintéticos.** La imagen está en `/root/.claude/uploads/0b7b8c69-f008-513f-9a73-d2c7bcf0c1ae/fa55e96d-image.jpg` solo como referencia de formato.
- **Fecha estimada con horario:** para una evaluación de la semana N de un curso con horario, la fecha estimada pasa a ser el día de la **1.ª clase** de ese curso en esa semana, a la hora de inicio de la clase. En la tarjeta/edición, chips para cambiar a "2.ª clase" o "Viernes". Al importar un sílabo se usa el horario si existe; al guardar un horario nuevo, ofrecer recalcular las fechas estimadas (no confirmadas) de ese curso.

## 7. Subtareas
- Lista de pasos dentro de una tarea: añadir, marcar, borrar, reordenar. Progreso "2/3" visible en la tarjeta de Inicio y en Todas.
- Sugerencias desde foto/PDF de rúbrica: líneas tipo "Póster 8 p.", "Exposición 12 p." bajo un entregable se proponen como subtareas (con sus puntos). Las subtareas no cuentan para la nota.
- Al marcar todas, Centi sugiere marcar la tarea como hecha.

## 8. Semana pesada y "Empieza hoy"
- Para tareas académicas pendientes con peso: fecha sugerida de inicio = vencimiento − antelación, con antelación 14 días si peso ≥ 25 %, 7 si ≥ 15 %, 3 si ≥ 5 %; sin antelación si menor o sin peso.
- Chip "Empieza hoy" en la tarjeta desde esa fecha hasta el vencimiento (si no está hecha) y mensaje de Centi.
- Notificación opcional a las 9:00 el día sugerido de inicio ("Hoy es buen día para empezar el TI de Tecnología de los materiales (20 %)"); ajuste para activarla/desactivarla (activada por defecto). Es un aviso de trabajos, no de clases.
- Detección de semana pesada según §5 (función pura con tests).

## 9. Adjuntos
- Adjuntar PDFs e imágenes a una tarea (selector del sistema; se copian al almacenamiento interno de la app); lista con miniatura/icono y nombre; abrir con otra app vía FileProvider; borrar.
- Al importar un sílabo, el PDF queda adjunto al **curso** (sección "Sílabo" en el detalle del curso, abrible).
- Borrar una tarea o curso borra sus archivos.

## 10. Datos
- Migración Room 2 → 3 sin perder datos (tablas nuevas para sesiones de horario, subtareas y adjuntos; columnas nuevas que hagan falta). Test JVM de la migración como en v3.

## 11. Fuera de alcance (descartado o para el final)
- Descartado: asistencia, respaldo, historial de ciclos, avisos de clases.
- Para el final (v5): compartir un curso con compañeros, widget de pantalla de inicio, recorrido inicial con Centi.
