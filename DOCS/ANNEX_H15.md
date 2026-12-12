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

### Llaves (punto 4)

| Llave | Versión | Gemini |
|---|---|---|
| `1234` | Reducida | Ninguna llamada: sin redacción; pronunciación sin evaluación (escuchar la frase y grabarse para compararse). |
| `0485` | Total | Redacción y pronunciación; en Ajustes, gestión de llaves para otros usuarios. |
| Llave de un solo uso | Usuario | Redacción y pronunciación; sin gestión de llaves. |

---

## HOJA DE RUTA

1. Formato en `miCursos`: bancos, textos de comprensión, diccionarios,
   frases y tareas de redacción; validador.
2. Motor de ejercicios sin IA en la app (huecos y 4 opciones,
   corrección local, explicación por opción) y elección al azar.
3. Clase, repaso, práctica y examen con el banco; Escuchar y Leer con
   el contenido escrito; juegos con diccionario.
4. Redacción por unidad y del examen con Gemini; pronunciación igual.
5. Llaves de acceso y versiones.
6. Generar el contenido de fr-a2 por lotes, revisado y validado.
7. Verificación en el móvil.

---

## REGISTRO DE SESIONES
