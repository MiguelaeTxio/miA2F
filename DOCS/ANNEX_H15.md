# MIA2F — ANEXO HITO 15
# Contenido sin IA (bancos y diccionarios) y llaves de acceso

*Vive en `DOCS/ANNEX_H15.md` — flujo NewFlow Android. Índice de hitos
en `DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-12-12)

Creado en S6 (hito nuevo sin PCH). Tras el cálculo de coste de S6
(0,25–3,5 $ por usuario y día con todo en Gemini), Miguel Ángel:

> «Reducir al máximo las llamadas a Gemini, los juegos se solucionan
> con diccionarios amplios, los ejercicios con base de datos y metiendo
> rellenar huecos, elegir entre 4 respuestas, dejaríamos las llamadas
> única y exclusivamente para la pronunciación, la audición con TTS lo
> solucionamos.»

Decisiones de Miguel Ángel sobre la propuesta del modelo:

1. **Redacción:** opción (a): Gemini solo para una tarea de redacción
   por unidad y para la parte escrita del examen (como la producción
   escrita del DELF), además de la pronunciación.
2. **Explicaciones:** «Correcto»: cada respuesta incorrecta del banco
   lleva escrita su explicación; el registro de errores por concepto y
   el plan de estudio siguen igual.
3. **Banco:** «Banco grande, ha de ser bastante grande para que no
   resulte repetitivo. Y una elección el azar bien constituida.»
4. **Llaves de acceso:**

> «Hay que añadir una llave, cuando se instala si se introduce `1234`
> versión reducida sin llamadas (sin redacción) y con clave `0485`
> versión total y un diccionario de claves por un solo uso al que iría
> añadiendo claves desde la propios ajustes desde una versión total
> para otros usuarios con redacción pero sin acceso a esta versión
> total (claves en ajustes).»

---

## DISEÑO

### Contenido en `miCursos` (generado una vez, revisado y fijo)

- **Banco de ejercicios por concepto**, del orden de 40 por concepto
  (66 conceptos en fr-a2, unos 2.600 ejercicios). Tipos: rellenar
  huecos (respuesta exacta, con variantes aceptadas) y elegir entre 4.
  Cada opción incorrecta lleva su explicación en castellano.
- **Escuchar y Leer:** diálogos y textos escritos de antemano por
  unidad, con preguntas de 4 opciones en el idioma del curso (como la
  comprensión del DELF). El diálogo lo lee la voz del móvil.
- **Diccionarios de los juegos:** parejas verbo–sustantivo,
  castellano–idioma y verbo–participio, amplios y por unidad.
- **Frases de pronunciación** por concepto.
- **Tareas de redacción**, una por unidad, y la del examen.

### Elección al azar (punto 3)

Sin repetir hasta agotar: cada concepto baraja su banco y lo recorre
entero antes de volver a barajar (bolsa barajada guardada por curso y
alumno). Lo fallado vuelve antes (repaso), lo acertado varias veces
se espacia. El orden de las 4 opciones se baraja cada vez.

### Acceso por QR (punto 4, rediseñado el 2026-12-12)

Sustituye a los códigos `1234`/`0485` y a las llaves de un solo uso.
Miguel Ángel, tras ver que el repositorio es público y pensando en los
alumnos de la Escuela Oficial de Idiomas:

> «Versión total con el código QR. [...] En ajustes metemos quiero
> acceder a acceso total o versión total. Le das y accedes al QR. [...]
> una opción para que se use una clave de Gemini que pagara la Escuela
> Oficial de Idiomas [...] tendría que ser la Escuela de Idiomas la que
> te presenta el QR. Con el QR eliminaríamos el tema de claves [...] la
> directora aquí en este caso se llama Sofía. Ella tendría su QR en su
> móvil, llega un alumno, le daría acceso y el alumno no guarda su QR
> en su móvil, con lo cual todo el mundo tendría acceso a la aplicación
> si pertenecen a la Escuela Oficial de Idiomas, y nadie que esté fuera
> de la Escuela Oficial de Idiomas podría usar la aplicación ni
> siquiera en el nivel reducido, sin disponer del QR. Otra cosa es que
> alguien robe el QR, pero [...] es de una pequeña aplicación.»

| QR | Lo tiene | Da acceso a |
|---|---|---|
| Escuela (acceso) | Sofía, en su móvil | Versión reducida: todo el contenido fijo, sin Gemini. |
| Escuela con Gemini (futuro) | Sofía | Versión con redacción y pronunciación, con una clave de Gemini que paga la Escuela y que viaja en el QR. |
| Total | Miguel Ángel, guardado en su Drive | Versión total (la de Miguel Ángel y Silvia): redacción, pronunciación con su propia clave, logs a Drive. Se pide en Ajustes → «Acceso total». |

- Sin QR la app no se puede usar (lectura del modelo: la versión
  reducida también exige el QR de la Escuela, según «nadie que esté
  fuera [...] ni siquiera en el nivel reducido»).
- El móvil del alumno solo guarda que tiene acceso, nunca el QR: no
  puede enseñárselo a otro.
- Seguridad, decisión del modelo: el QR lleva una ficha aleatoria
  larga; la app (código público) solo guarda su huella SHA-256, que no
  permite fabricar el QR. Cambiar un QR es publicar una versión con la
  huella nueva.
- **Drive** para el progreso se mantiene opcional: cada alumno decide
  si da permiso a su Drive («que decidan los propios alumnos»).

---

## HOJA DE RUTA

1. Formato en `miCursos`: bancos, textos de comprensión, diccionarios,
   frases y tareas de redacción; validador.
2. Motor de ejercicios sin IA en la app (huecos y 4 opciones,
   corrección local, explicación por opción) y elección al azar.
3. Clase, repaso, práctica y examen con el banco; Escuchar y Leer con
   el contenido escrito; juegos con diccionario.
4. Redacción por unidad y del examen con Gemini; pronunciación igual.
5. Acceso por QR (Escuela, Escuela con Gemini, total) y versiones.
6. Generar el contenido de fr-a2 por lotes, revisado y validado.
7. Verificación en el móvil.

---

## ESTADO

- **Punto 1 hecho** (S6): formato de contenido por unidad en
  `miCursos` (`17df6a7`): `content` en course.json y `content/uNN.json`
  con `exercises`, `comprehension`, `pairs`, `pronunciation` y
  `writing`; validador y README.
- **Punto 2 hecho** (S6, `6dc6c81`, build 48958059548 verde):
  `ContentRepository` (baja y guarda el contenido por curso y unidad
  al renovar el temario), `BankLessonBuilder` (clase 2-3 por concepto
  entre 8 y 20; examen y repaso 1 por concepto; práctica 10 por ronda,
  primero lo fallado), `BankPicker` (nada repetido en la sesión; lo
  fallado vuelve tras 3 usos más del concepto; después lo nunca visto
  al azar; después lo más antiguo), `BankCorrector` (4 opciones con la
  explicación de la elegida; huecos con puntuación, mayúsculas,
  espacios, apóstrofos y guiones como despistes leves; una letra o
  tilde distinta es error, decisión del modelo: en francés una letra
  suele ser concordancia), Room v5 (`exercise.bank_id`), 4 botones en
  la pantalla de clase. Mientras una unidad no tenga banco, sigue con
  Gemini.

## REGISTRO DE SESIONES
