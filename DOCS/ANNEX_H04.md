# MIA2F — ANEXO HITO 04
# Evaluación continua y criterio de superación

*Vive en `DOCS/ANNEX_H04.md` — flujo NewFlow Android. Ver estado en
`DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-11-26)

Abierto por PCH explícito de Miguel Ángel («PCH a H04») en S2, con
H03 pausado y su punto 8 (verificación en el móvil) pendiente: Miguel
Ángel decidió probarlo todo al final.

---

## OBJETIVO DEL HITO

Que la app sepa, concepto a concepto, en qué punto está el alumno,
con el criterio de `FrancaisA2`: un error solo se da por superado
cuando deja de aparecer en al menos dos sesiones distintas, nunca por
una sola sesión sin errores. Que ese criterio gobierne qué se trabaja
en cada clase, que haya pruebas de repaso periódicas, y que el alumno
vea su progreso.

**Fuera de alcance:** copia en Drive (H05), pronunciación (H06) y
escucha (H07).

---

## CONTEXTO TÉCNICO

- **Registro actual (H03):** Room `study.db` v2 con `study_session`
  (`id`, `unit_id`, `started_at`, `ended_at`, `kind` =
  `lesson`/`test`), `exercise` (`session_id`, `position`,
  `concept_id`, `prompt`, `student_answer`, `correction`,
  `is_correct`) y `concept_error` (`session_id`, `exercise_id`,
  `concept_id`, `description`). DAO en `data/study/StudyDaos.kt`.
- **Planificador actual:** `StudyPlanner` toma como trabajado todo
  concepto acertado al menos una vez (`correctConceptIds`). H04 lo
  sustituye por el estado de cada concepto (punto 2).
- **Regla del test de unidad (acordada con Miguel Ángel en S2, se
  mantiene):** un test con todos los ejercicios bien da la unidad por
  superada y la clase siguiente pasa a la unidad siguiente.
- **Origen del criterio:** `FrancaisA2`,
  `DOCS/MAINS/FRANCAISA2_MASTER_DOCUMENT.md` §4.2.
- Toda tabla o columna nueva de Room va con su migración
  (`StudyDatabase`, versión siguiente), nunca con
  `fallbackToDestructiveMigration`: el progreso del alumno no se
  puede perder.

---

## COMPLETADAS EN S3 (2026-11-26)

Puntos 1-4 de la hoja de ruta (detalle y commits en el registro de
sesiones): estado de cada concepto (`ConceptProgressCalculator`), el
planificador y Gemini usan ese estado, prueba de repaso cada 3 clases
y pantalla «Mi progreso». Falta la verificación en el móvil.

## COMPLETADAS EN S4 (2026-11-29 a 2026-12-01)

- **Notas por porcentaje** (`02487d7`, decisión de Miguel Ángel):
  `Grade.kt` — Suspenso < 60 %, Aprobado 60 %, Notable 70 %,
  Sobresaliente 90 %. Clase aprobada al 60 %.
- **Examen de unidad al 80 %** (`0ecce02`) para pasar de unidad;
  sustituye al «test para saltar unidad». Unidades ya superadas por
  la regla antigua se conservan si hay clases de una unidad posterior.
- **Examen con las cuatro destrezas** (`2595243`, `0209c08`): partes
  escrita, lectura, escucha y oral (`EXAM_PARTS`), 80 % en cada una;
  unidad superada con las cuatro aprobadas; una parte suspendida se
  repite sola. Sin atajo al examen: solo tras las clases de la unidad
  con las cuatro destrezas hechas.

---

## HOJA DE RUTA PARA LA SIGUIENTE SESIÓN

1. **Verificación en el móvil de Miguel Ángel.** Junto con la
   verificación de H03: un concepto fallado aparece en observación; tras acertarlo
   en dos sesiones distintas pasa a superado; tras 3 clases aparece
   la prueba de repaso y su resultado cambia los estados; «Mi
   progreso» refleja todo lo anterior. Examen de unidad: tras las
   clases, «Continuar progreso» lleva a las cuatro partes por orden;
   una parte por debajo del 80 % se repite sola y la unidad solo se
   supera con las cuatro aprobadas.

---

## REGISTRO DE SESIONES

| Sesión | Fecha | Trabajo realizado |
|---|---|---|
| S2 | 2026-11-26 | Hito abierto por PCH. Anexo y hoja de ruta creados. Cierre de sesión (PCS). |
| S3 | 2026-11-26 | Punto 1 hecho (`ae9af3f`): `ConceptProgressCalculator` con los estados sin trabajar / acertado / en observación / superado; clases ordenadas por `id`; una clase sin terminar cuenta igual, porque sus respuestas ya están guardadas. Consultas nuevas `ExerciseDao.outcomes` y `ConceptErrorDao.all`, sin cambio de esquema. |
| S3 | 2026-11-26 | Punto 2 hecho (`faa9cd3`): `StudyPlanner` elige unidad por estado; el resumen para Gemini lista en observación (con errores recientes), superados y acertados; la instrucción prioriza los que están en observación y después los no trabajados. Se retira `correctConceptIds`. |
| S3 | 2026-11-26 | Punto 3 hecho a falta de verificar (`5c3c900`): «Hacer prueba de repaso» destacado tras 3 clases normales terminadas desde el último repaso terminado (los tests no cuentan). Conceptos en observación hasta 8, completados hasta 5 con acertados o superados al azar. Sesión `review` con unidad sintética `review`. `GeminiRepository.generatePerConcept` común a test y repaso; `LessonViewModel`/`LessonScreen` pasan de `isTest` a `kind`; `HomeViewModel` nuevo. |
| S3 | 2026-11-26 | Punto 4 hecho a falta de verificar (`e530efb`): pantalla «Mi progreso» (`ui/progress/`), recuentos por estado en cada unidad y conceptos con su estado al abrirla; el ViewModel se crea con clave nueva en cada apertura. Historial con «Test · unidad» y «Repaso». |
| S3 | 2026-11-26 | Miguel Ángel deja la verificación (punto 5) para el final. PCH a H05. |
| S4 | 2026-11-29 | Notas por porcentaje, examen de unidad al 80 % y examen de cuatro partes (ver COMPLETADAS EN S4). |
