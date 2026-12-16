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

### Acceso por QR (punto 5, rediseño definitivo del 2026-12-12)

Miguel Ángel (11:36), sobre el diseño anterior:

> «tenemos entonces 3 versiones [...] Versión total, la mía. TOTAL.
> Versión sin acceso a cambios técnicos. MEDIA. Versión sin acceso a
> técnica ni IA. BÁSICA. Por tanto tenemos la básica que activa Sophie
> a los alumnos, una futura para pago pq IA con una cuenta de la
> escuela y la mía con mi cuenta que pago yo. La idea es poder generar
> el nuevo QR cada curso y que el alumnado pueda elegir solo un curso,
> en el que esté matriculado, para un año lectivo solamente. [...] se
> le dice claramente que únicamente puede elegir un curso por año y que
> caduca al final del calendario lectivo. [...] La versión total debe
> poder dar la opción de generar el nuevo QR junto con la fecha de
> caducidad y guardarlo en mi Drive y poder pasárselo a Sophie.»

| Versión | Quién | Gemini | Ajustes técnicos | Curso |
|---|---|---|---|---|
| TOTAL | Miguel Ángel y Silvia | Sí, clave propia (paga Miguel Ángel) | Sí, y genera los QR | Libre |
| MEDIA (futura) | Alumnos, QR de la Escuela | Sí, clave de la Escuela, que viaja en el QR | No | Uno por año lectivo |
| BÁSICA | Alumnos, QR que enseña la directora | No | No | Uno por año lectivo |

- **Activación del alumno:** instala la app, escanea el QR del móvil
  de la directora y elige su curso, con un aviso claro de que solo
  puede elegir uno por año lectivo y de que caduca en la fecha del QR.
  Al caducar, la app se bloquea hasta escanear el QR del curso
  siguiente, que permite elegir de nuevo.
- **Generar QR (solo TOTAL):** versión (BÁSICA o MEDIA, esta con la
  clave de Gemini de la Escuela) y fecha de caducidad; la app crea la
  imagen, la guarda en el Drive de Miguel Ángel y permite compartirla
  (para enviársela a la directora).
- **Seguridad (decisión del modelo):** firma digital. Los QR de alumno
  van firmados; la app (código público) solo lleva la clave pública,
  que sirve para comprobar pero no para firmar. La clave privada viaja
  en el QR TOTAL, que vive en el Drive de Miguel Ángel: con él, su
  móvil, su tablet y el de Silvia pasan a TOTAL y pueden generar QR.
  Nadie sin el QR TOTAL puede fabricar un QR válido.
- **Ajustes técnicos** (ocultos en BÁSICA y MEDIA): clave de Gemini,
  probar conexión, logs, cambio de curso y generar QR. Se quedan
  Actualizar y la copia del progreso en el Drive del propio alumno
  (opcional).
- **Límite conocido:** sin servidor, quien desinstala y vuelve a
  instalar puede elegir otro curso con el mismo QR del año.
- Drive para el progreso, opcional para todos («que decidan los
  propios alumnos»).

---

## HOJA DE RUTA

1. Formato en `miCursos`: bancos, textos de comprensión, diccionarios,
   frases y tareas de redacción; validador.
2. Motor de ejercicios sin IA en la app (huecos y 4 opciones,
   corrección local, explicación por opción) y elección al azar.
3. Clase, repaso, práctica y examen con el banco; Escuchar y Leer con
   el contenido escrito; juegos con diccionario.
4. Redacción por unidad y del examen con Gemini; pronunciación igual.
5. Versiones TOTAL, MEDIA y BÁSICA con QR firmados, curso por año
   lectivo con caducidad y generador de QR en la TOTAL.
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
- **Punto 3 hecho** (S6, `fb94545`, build 48964377898 verde):
  Escuchar y Leer con un texto del banco de la unidad (al azar sin
  repetir hasta usarlos todos; un texto cuenta como usado cuando se
  usan sus preguntas) y preguntas de 4 opciones corregidas en el
  móvil; juegos de parejas con una muestra al azar de los diccionarios
  de las unidades alcanzadas (entre 20 y 60 parejas, sin dos que
  compartan palabra). Gemini solo mientras falte el contenido.
- **Punto 4 hecho** (S6, `b0b20d7` + `8549b43` + `b4f3345`, build
  49013302495 verde): destreza «Expresión escrita» (`writing`) y
  quinta parte del examen «Redacción» (`exam_writing`), en la pantalla
  de clase con una sola tarea del banco (al azar sin repetir; las de
  examen marcadas `exam`), corregida por Gemini y aprobada como la
  expresión escrita del examen oficial (cumple la tarea y se entiende
  con errores propios del nivel). Sin tareas en el banco, una genérica
  de los objetivos de la unidad (40-60 palabras). El examen pasa a
  cinco partes y el examen de una unidad exige también la redacción;
  las unidades aprobadas con el examen de cuatro partes antes del
  2026-12-12 23:00 siguen superadas. Pronunciación con frases del
  banco (5 por práctica); Gemini solo las evalúa.
- **Punto 5 hecho** (S6, `7ce0e2a`, `6265eba` + `509bc7a`, build
  49016016425 verde):
  - `AccessQr`: QR TOTAL con la clave privada (se comprueba firmando
    un reto y verificándolo con la clave pública de la app) y QR de
    alumno firmados (ECDSA P-256) con versión, caducidad, fecha de
    emisión y, en la MEDIA, la clave de Gemini de la Escuela.
  - `AccessRepository`: versión, curso del año y caducidad; la clave
    de firma, cifrada con el Keystore. Sin acceso o caducado (se mira
    al volver a la app), solo la pantalla de activación: escanear el
    QR y elegir curso con el aviso de un curso por año lectivo. Con un
    QR del mismo año ya usado no se puede cambiar de curso.
  - BÁSICA: Gemini bloqueado en `GeminiRepository.call` (aviso), sin
    redacción ni expresión oral en destrezas ni examen
    (`StudySession.examParts`), pronunciación para grabarse y
    compararse con el modelo, sin nota.
  - Ajustes: TOTAL con Curso, Clave, Probar, Logs y «QR» (generador:
    versión, caducidad con el 30 de junio por defecto, clave de la
    Escuela en la MEDIA; se comparte con el menú del sistema, que
    incluye guardarlo en Drive). BÁSICA y MEDIA: Actualizar, Drive y
    «Acceso» (versión, curso, caducidad, paso a la TOTAL).
  - QR total subido al Drive de Miguel Ángel (ver
    `SESSION_VARIABLES.md`, «Acceso por QR»).
  - Decisión del modelo: el QR se guarda en Drive desde el menú de
    compartir del sistema en lugar de subirlo la app, para no pedir
    otro permiso de Drive.
  - Límite conocido: desinstalar y reinstalar permite elegir otro curso
    con el QR del mismo año (sin servidor no se puede impedir).
- **Punto 6 hecho** (S6): unidad 1 publicada en `miCursos`
  (`114513d`, fr-a2 versión 4) para que Miguel Ángel la revise antes de
  seguir con las demás: 240 ejercicios (40 por cada concepto de
  gramática y vocabulario; los dos de fonética se practican con la
  pronunciación), 4 diálogos y 4 textos con 4 preguntas, diccionarios
  de los tres juegos, 26 frases de pronunciación y 6 tareas de
  redacción (2 de examen). Validador sin errores.
  - Miguel Ángel da el visto bueno («Me fío de tu francés») y se sigue
    con el mismo formato, una unidad por commit en `miCursos`:
    u02 (`b9a7f2e`, 200 ejercicios), u03 (`f3c1435`, 320, con
    diccionario de participios), u04 (`0d0363d`, 120). Cada unidad
    sube la versión del curso y del índice.
  - Después: u05 (`6841612`), u06 (`21d1b30`), u07 (`47e06e9`), u08
    (`c2ed156`), u09 (`1120933`), u10 (`b5637e9`), u11 (`38e373b`) y
    u12 (`76f655f`). u05 y u10 pasan a versión 2 por dos retoques
    (pareja trivial del juego bilingüe; «bien meilleur» en un diálogo).
  - Total fr-a2 (versión 15): 2200 ejercicios (40 por cada concepto de
    gramática, vocabulario y comunicación; los 11 de fonética se
    practican con la pronunciación), 96 textos de comprensión con 4
    preguntas, 312 frases de pronunciación, 72 tareas de redacción
    (24 de examen) y diccionarios de los juegos en todas las unidades
    (participios en u01 y u03). Validador sin errores.

## COMPLETADAS EN S6 (2026-12-12 a 2026-12-16)

- Puntos 1-6 hechos (ver «Estado»): contenido fijo en `miCursos` (fr-a2
  versión 15, 12 unidades, 2200 ejercicios), motor sin IA, Escuchar,
  Leer y juegos con contenido fijo, redacción y pronunciación con
  Gemini, versiones TOTAL/MEDIA/BÁSICA por QR firmado.
- Punto 7 empezado en el móvil: «va realmente bien» y los ejercicios ya
  no esperan a cargar. Fallos reales corregidos: textos solapados
  (H13) y la BÁSICA pedía «Escanear clave» de Gemini (`e0636d0`, el
  aviso solo sale en la TOTAL).
- Añadidos tras las pruebas (ver el registro): QR de instalación,
  progreso solo en el móvil y copia en archivo, QR de acceso sin
  compartir ni capturas, versión de profesorado.
- Proceso para la Escuela con clave propia explicado a Miguel Ángel:
  clave en AI Studio con límite de gasto mensual, QR de la media (o de
  profesorado) con esa clave, clave nueva cada curso.

## HOJA DE RUTA PARA LA SIGUIENTE SESIÓN

1. **Punto 7 con el móvil de Sofía** (Miguel Ángel lo prueba el
   2026-12-16): instalar con el QR de instalación, activar con el QR de
   profesorado (si cuesta leerlo, agrandar el QR en pantalla), enseñar
   el QR de alumnos desde su pestaña QR y completar el alta de un
   alumno en otro móvil. Comprobar que las capturas salen en negro.
   Cualquier fallo, corregirlo con evidencia («Subir logs a Drive» si
   es de funcionamiento).
2. **Resto del punto 7**: redacción y pronunciación con Gemini en la
   TOTAL, BÁSICA sin redacción ni corrección con IA, copia en archivo
   y recuperación en el mismo móvil.

## REGISTRO DE SESIONES

### QR de instalación (S6, 2026-12-13)

Miguel Ángel: el enlace para instalar también por QR desde la versión
TOTAL. En Ajustes → QR, botón «📥 QR para instalar la app»: QR con
`https://github.com/MiguelaeTxio/miA2FReleases/releases/latest/download/miA2F.apk`
(siempre la última Release; el APK se llama igual en todas), para
escanear con la cámara y compartir como el QR de acceso. Flujo del
alumno: QR de instalación (cámara) → instalar → QR de acceso (en la
app).

### Progreso solo en el móvil (S6, 2026-12-13)

Miguel Ángel: habrá alumnos que no quieran usar Drive. Ajustes → Copia
(antes «Drive»): elegir «☁️ Drive» o «📱 Solo en el móvil». Solo en el
móvil no sincroniza ni pide nunca la cuenta de Google (antes, tras
cualquier clase quedaba «pendiente» y el inicio intentaba sincronizar).
En los dos modos: «💾 Guardar copia» escribe todo el progreso en un
archivo JSON donde elija el alumno (mismo formato que la copia de
Drive) y «📂 Recuperar» lo junta con el progreso del móvil
(`ProgressMerger`, nunca sustituye). La oferta del primer arranque
permite también recuperar de un archivo.

### QR de acceso sin compartir ni capturas (S6, 2026-12-13)

Miguel Ángel: el QR de acceso de los alumnos (básica y media) no se
comparte y no admite capturas, igual que lo que lleva clave. Se quita
«Compartir» del QR generado y se activa `FLAG_SECURE` mientras se ve
(`ui/common/SecureScreen`); el diálogo «Pasar la clave a otro móvil»
también impide capturas (`SecureFlagPolicy.SecureOn`). El QR de
instalación sí se puede compartir (solo lleva el enlace al APK).

### Versión de profesorado (S6, 2026-12-13)

Miguel Ángel: hace falta una versión para el profesorado, para que la
Escuela enseñe el QR de acceso sin depender del móvil TOTAL. Decisiones
(propuestas 1.3 y 2.3 aceptadas, con la clave de la Escuela):

- La TOTAL genera en Ajustes → QR un «QR de profesorado» (opción
  «Profes.»), con caducidad y la clave de Gemini de la Escuela si la
  hay. Lleva dentro los QR de alumnos del año ya firmados: el de la
  básica siempre y el de la media solo si hay clave
  (`MIA2F-TEACHER:v1:`, misma firma ECDSA).
- La profesora lo escanea al instalar: versión `TEACHER` (con clave:
  como la media) o `TEACHER_BASIC` (sin clave: sin IA). Sin curso fijo
  (pestaña Curso para cambiarlo), sin ajustes técnicos.
- Pestaña «QR» de la profesora: enseña el QR de alumnos (básica o
  media) sin compartir ni capturas. No puede crear QR ni cambiar
  fechas ni claves.
- Cada año: QR de profesorado nuevo.

