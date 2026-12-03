# MIA2F — ANEXO HITO 03
# La profesora: sesiones con ejercicios y corrección

*Vive en `DOCS/ANNEX_H03.md` — flujo NewFlow Android. Ver estado en
`DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-11-26)

Abierto por PCH explícito de Miguel Ángel («PCH a H03») en S2, tras
verificar en su móvil el último punto de H02. El temario ya llega al
móvil (H02); este hito convierte a Gemini en la profesora que lo
trabaja con el alumno (ver `MASTER_DOCUMENT.md` §1, pieza 2).

---

## OBJETIVO DEL HITO

Que el alumno pueda abrir una **clase** desde el inicio, recibir
ejercicios escritos de la unidad que le toca, contestarlos, recibir
la corrección de Gemini con el método de `FrancaisA2`, y que cada
clase quede **registrada en el móvil** (fecha, unidad, ejercicios,
respuestas, correcciones y errores por concepto).

**Fuera de alcance** (hitos posteriores, no adelantarlos): pruebas de
evaluación continua y criterio de concepto superado (H04), copia en
Drive (H05), pronunciación (H06) y escucha (H07).

---

## CONTEXTO TÉCNICO

- **Punto de partida en el código:** `GeminiRepository` (único punto
  con el identificador del modelo, hoy `gemini-3.5-flash`, y una
  instrucción de corrección de frases sueltas), `GeminiApiService` y
  `GeminiDtos` (`generateContent` REST v1beta con `systemInstruction`
  y `contents`), `CourseRepository` (curso guardado como `Course` con
  unidades y conceptos de identificador estable, ver `CourseDtos.kt`)
  y `MarkdownText` para mostrar texto con formato. La navegación es
  por estados en `AppRoot` de `MainActivity.kt`, no NavGraph.
- **Room aún no está en el proyecto.** Hay que añadirlo con versiones
  compatibles con Kotlin 2.3.10, KSP 2.3.9 y Hilt 2.59.2 (ver nota de
  `RESUMPTION_POINT.md` sobre `multiplatform-markdown-renderer`: no
  subir Kotlin/KSP/Hilt de rebote).
- **Identificadores de concepto:** todo error registrado apunta a un
  `Concept.id` existente en el curso guardado
  (p. ej. `fr-a2.u01.presente-etre-avoir`). Gemini solo puede elegir
  entre los identificadores que se le pasan; la app descarta o marca
  cualquier otro (nunca lo guarda tal cual).
- **Método de corrección:** el de `FrancaisA2`
  (`MiguelaeTxio/FrancaisA2`), directriz §4.8 del documento maestro.
  Se lee del propio repositorio antes de redactar los prompts, nunca
  de memoria.
- **Directriz §4.5:** todo lo relativo a la API de Gemini (salida
  estructurada en JSON, conversación de varios turnos, modelo vigente)
  y a Room se verifica en la documentación oficial en el momento de
  implementarlo.

### Comprobado en S2 (punto 1, 2026-11-26)

- **Documentación oficial:** `ai.google.dev/gemini-api/docs/...`
  redirige ahora a `aistudio.google.com/docs/...`. Índice:
  `https://aistudio.google.com/llms.txt`.
- **API:** la documentación presenta la Interactions API como la
  predeterminada para trabajo nuevo y `generateContent` como API
  heredada **que sigue admitida**, sin fecha de retirada
  (`https://aistudio.google.com/docs/deprecations.md`). Se mantiene
  `generateContent` v1beta, que es lo que ya funciona en la app: cada
  llamada de la profesora lleva todo su contexto, así que no hace
  falta la conversación con estado de Interactions.
- **Salida estructurada en REST**
  (`https://aistudio.google.com/docs/structured-output.md?generate-content=true`
  y `https://aistudio.google.com/api-reference/generate-content/generate-content.md`):
  `generationConfig.responseFormat.text` con `mimeType`
  `"APPLICATION_JSON"` y `schema` (JSON Schema). Es la forma del
  ejemplo REST oficial; se usa esa. Palabras clave admitidas:
  `type` (`string`, `number`, `integer`, `boolean`, `object`,
  `array`, `null`), `title`, `description`, `properties`, `required`,
  `additionalProperties`, `enum`, `format`, `minimum`, `maximum`,
  `items`, `prefixItems`, `minItems`, `maxItems`, `anyOf`, `$ref`.
  `minLength`, `maxLength` y similares se ignoran: se validan en la
  app.
- **Varios turnos:** `contents` con entradas `role` `user`/`model` y
  sus `parts`, en orden.
- **Modelo:** `gemini-3.5-flash` es estable (GA desde 2026-05-19) y
  sin fecha de retirada anunciada; se mantiene. Hay Flash más nuevos
  (3.6, 3.7, 3.8); en 3.6 y posteriores `temperature`, `topP` y
  `topK` se ignoran. Cambiar de modelo es tocar una constante.
- **Método de `FrancaisA2`** (`DOCS/MAINS/FRANCAISA2_MASTER_DOCUMENT.md`
  §4.2, §4.4 y §4.5, y `DOCS/PROGRESS/FRANCAISA2_STUDENT_PROGRESS.md`):
  corrección en castellano, honesta y directa, constructiva y nunca
  condescendiente; no silenciar errores reales para no desanimar; ante
  una duda gramatical genuina no afirmar una regla sin certeza (en la
  app: decir que hay duda en vez de inventar); un error se considera
  recurrente solo tras aparecer en dos sesiones distintas (criterio de
  H04, no de este hito). Los errores se anotan por patrón (auxiliar,
  concordancia del participio, acentos, calcos del español, etc.), que
  en la app se traduce a error asociado a un concepto del temario.

---

## COMPLETADAS EN S2 (2026-11-26)

Puntos 1 a 7 de la hoja de ruta de abajo (que se conserva intacta por
ser la vigente al pausar el hito), todos con compilación verde en
GitHub Actions y Release publicada. Detalle y commits en el registro
de sesiones. Decisiones técnicas:

- `generateContent` v1beta con salida estructurada
  `generationConfig.responseFormat.text` (`APPLICATION_JSON` +
  esquema), modelo `gemini-3.5-flash`.
- Room 2.8.5, base de datos `study.db` en versión 2 (la 2 añade
  `study_session.kind`, migración `MIGRATION_1_2`), sin exportar
  esquema.
- Un concepto cuenta como trabajado cuando se ha **acertado** al menos
  una vez (`ExerciseDao.correctConceptIds`), no con solo responderlo:
  necesario para que el test de unidad funcione como se acordó.
- Pantallas en `ui/lesson/` (clase y test, mismo ViewModel con
  `start(test)`) y `ui/history/`; cada clase o test usa un ViewModel
  nuevo (`hiltViewModel(key = …)`), porque sin NavHost vive en la
  actividad.

Incidencias de prueba real: ninguna. Miguel Ángel hizo una clase
parcial (2 ejercicios, 1 error real «en Madrid» por «à Madrid») que
apareció bien en el historial; se corrigió la errata «1 errores».

**Pendiente: punto 8** (verificación en el móvil). Miguel Ángel
decidió probarlo todo al final.

---

## COMPLETADAS EN S3 (2026-11-27)

- **Corrección menos estricta** (`f29dbde`), petición de Miguel Ángel
  tras usar la app: un punto o un guion que faltaban hacían fallar el
  ejercicio y el test. `correctAnswer` (clases, tests y repasos) lleva
  `MINOR_SLIPS_RULE`: los despistes de escritura no son errores.
- **Reincidencia** (`ff526c1`), segunda petición: un despiste es falta
  leve y, a la tercera vez del mismo tipo, grave. Gemini los devuelve
  en `slips` con su tipo (`SlipType`: puntuación, guiones, mayúsculas,
  espacios, comillas y apóstrofos, letras por despiste);
  `WritingSlipPolicy` decide en la app contando los avisos del mismo
  tipo en las últimas 20 respuestas escritas (`REPEAT_WINDOW`, decisión
  del modelo): 1.º y 2.º, «Detalle de escritura (aviso N de 3)»; 3.º en
  adelante, «Falta grave por reincidencia», error del concepto del
  ejercicio y ejercicio mal. Las tildes y la gramática cuentan siempre.
  Room v3 con la tabla `writing_slip` (migración 2→3, SQL igual al que
  genera Room); copia de Drive en formato 2 con `writingSlips`.

## COMPLETADAS EN S4 (2026-11-29 a 2026-12-03)

- **Despistes inventados por Gemini** (`1001257`, `5fb5068`): con la
  corrección idéntica a la respuesta se descartan los despistes;
  `SlipCheck` solo acepta un despiste de puntuación, guiones, comillas
  o mayúsculas si esos caracteres difieren entre respuesta y
  corrección (Gemini decía «falta el punto final» habiéndolo).
- **Profesora como en A2 real** (`02487d7`): los despistes nunca
  suspenden (deroga la reincidencia de S3); una palabra mal tecleada
  reconocible es despiste.
- **Número de ejercicios** lo decide la profesora, entre 8 y 20
  (`3be3156`, ver H09).

---

## HOJA DE RUTA PARA LA SIGUIENTE SESIÓN

1. **Verificación en el móvil de Miguel Ángel.** Una clase completa
   real: correcciones en castellano, sin callar errores, cada error con
   su concepto, y la clase en el historial tras cerrar y abrir la app.
   Un test aprobado (la siguiente clase cambia de unidad) y uno con
   algún fallo (sigue en la unidad). Despistes: una respuesta sin punto
   final sale como detalle de escritura, cuenta como correcta y nunca
   suspende; una respuesta con punto final no recibe ningún aviso de
   punto. La actualización a Room v3 no
   debe cerrar la app (si lo hace, `crash_log.txt` vía «Subir logs a
   Drive»). Todo fallo, corregirlo con evidencia.

---

## REGISTRO DE SESIONES

| Sesión | Fecha | Trabajo realizado |
|---|---|---|
| S2 | 2026-11-26 | Hito abierto por PCH. Anexo y hoja de ruta creados. |
| S2 | 2026-11-26 | Punto 1 hecho: documentación de Gemini comprobada y método de `FrancaisA2` leído (ver «Comprobado en S2»). |
| S2 | 2026-11-26 | Punto 2 hecho: Room 2.8.5 (última estable, comprobada en `developer.android.com/jetpack/androidx/releases/room`; `room-ktx` ya va dentro de `room-runtime`), compilador por KSP, tablas `study_session`, `exercise` y `concept_error`, DAO y `DatabaseModule` (`b791453`, compilación verde). Esquema sin exportar (`exportSchema = false`) porque CI no puede devolver al repo el JSON que genera. |
| S2 | 2026-11-26 | Punto 3 hecho: `StudyPlanner` elige la unidad (primera con conceptos sin practicar; si no queda ninguna, la de más errores recientes) y redacta el resumen de progreso para Gemini (conceptos practicados y últimos 30 errores con su concepto). |
| S2 | 2026-11-26 | Punto 4 hecho: `GeminiRepository.generateExercises` (5 ejercicios por clase) y `correctAnswer`, con `generationConfig.responseFormat.text` y esquema cuyo `conceptId` es un `enum` con los conceptos de la unidad; la app vuelve a filtrar y descarta lo que no cuadre. Instrucción de profesora con el método de `FrancaisA2`. `TeacherResult` separa «sin conexión» de los demás errores. |
| S2 | 2026-11-26 | Punto 5 hecho a falta de verificar en el móvil (punto 7): botón «Empezar clase» en el inicio (activo con temario guardado), `LessonScreen` + `LessonViewModel` en `ui/lesson/`. Cada ejercicio corregido se guarda al momento en Room; al terminar, la clase se cierra (`ended_at`) y se muestra un resumen. Sin conexión, aviso legible y «Reintentar». Cada clase usa un ViewModel nuevo (`hiltViewModel(key = …)`), porque sin NavHost vive en la actividad. |
| S2 | 2026-11-26 | Punto 6 hecho a falta de verificar en el móvil (punto 7): botón «Historial de clases» en el inicio, `HistoryScreen` + `HistoryViewModel` en `ui/history/`. Lista con fecha, unidad, ejercicios hechos, errores y «sin terminar» si la clase no se cerró (consulta `observeSummaries`); detalle con enunciado, respuesta, corrección y errores por concepto. |
| S2 | 2026-11-26 | Prueba parcial de Miguel Ángel en su móvil: clase de la unidad 1 con 2 ejercicios hechos y 1 error real («en Madrid» por «à Madrid»), visible en el historial como «sin terminar». Propone saltar unidades con tests; se acuerda y se añade como punto 7 (la verificación pasa a ser el 8). |
| S2 | 2026-11-26 | Punto 7 hecho a falta de verificar en el móvil (punto 8): botón «Hacer test para saltar unidad»; `GeminiRepository.generateTest` con esquema de una propiedad obligatoria por concepto (un ejercicio por concepto, ninguno puede faltar); columna `kind` en `study_session` (`lesson`/`test`, migración 1→2); el test se marca como «Test» en el historial y dice si está superado (todo bien). Para que el salto funcione, el planificador cuenta como trabajado solo el concepto **acertado** al menos una vez (`correctConceptIds`), en clase o en test: los fallados mantienen la unidad. Errata «1 errores» corregida (singular/plural en el historial). |
| S2 | 2026-11-26 | Miguel Ángel deja la verificación (punto 8) para el final. PCH a H04. |
