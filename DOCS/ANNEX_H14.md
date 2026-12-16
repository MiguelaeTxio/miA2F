# MIA2F — ANEXO HITO 14
# Varios cursos, idiomas y niveles

*Vive en `DOCS/ANNEX_H14.md` — flujo NewFlow Android. Índice de hitos
en `DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-12-09)

Creado en S6 (hito nuevo sin PCH, `ANNEX_ROUTER.md` §4). Miguel Ángel:
«Hay que tener en cuenta que ampliaremos con más cursos y más idiomas,
dependiendo del idioma y del nivel tendremos que actuar en
consecuencia.» Y a continuación: «Hay que dejarlo preparado para
introducir más cursos y niveles.» Directriz vinculante en
`MASTER_DOCUMENT.md` §4.9.

---

## OBJETIVO DEL HITO

Que dar de alta un curso nuevo (otro nivel de francés u otro idioma)
sea publicar su `course.json` en `miCursos`, sin tocar el código de la
app, y que cada curso lleve su propio progreso.

## DISEÑO (S6)

- **Catálogo y curso activo.** La app lee `index.json` de `miCursos`,
  guarda una copia de cada curso que se usa y recuerda el curso
  activo (por defecto `fr-a2`). En Ajustes se elige el curso.
- **Progreso por curso.** Cada clase guarda el curso al que pertenece
  (`study_session.course_id`, Room v4; las clases anteriores son de
  `fr-a2`). Todo el progreso, el historial, las clases a medias y la
  copia en Drive se filtran o se etiquetan por curso.
- **Ficha didáctica del curso** (`teaching`, opcional en `course.json`):
  nombre del idioma en castellano, voz del dispositivo, examen oficial
  de referencia y en qué idioma van las preguntas de comprensión. Lo
  que falte se deduce del idioma del curso.
- **Prompts de Gemini, voz y textos** toman idioma y nivel del curso
  activo; nada fijado a francés o a A2.
- **Juegos.** Los de datos propios del francés («Être o avoir»,
  «Concordancias») solo aparecen con cursos de francés; los de
  vocabulario generados por Gemini sirven para cualquier idioma.

---

## HOJA DE RUTA

1. Catálogo de cursos y curso activo; selector en Ajustes.
2. Progreso separado por curso (Room v4) y copia en Drive por curso.
3. Ficha didáctica del curso y prompts de Gemini sin francés/A2 fijo.
4. Voz del curso, textos de interfaz y juegos por idioma.
5. Guía para dar de alta un curso en `miCursos` (README y validador).
6. Verificación en el móvil.

---

## ESTADO (S6, 2026-12-09)

- Puntos 1-5 hechos, todos con build verde: catálogo y curso activo
  (`a185ab9`), progreso por curso con Room v4 y copia de Drive formato
  3 (`abd2928`), ficha didáctica y prompts (`ec1c7b0`), voz, textos y
  juegos (`99c3c16`); en `miCursos`, ficha `teaching` en el formato,
  validador y guía «Dar de alta un curso nuevo» (`576c04c`, fr-a2
  pasa a la versión 3 con su ficha).
- Queda el 6: verificación en el móvil. Comprobar que el progreso
  anterior sigue entero tras la migración a Room v4, que Ajustes →
  Curso lista «Francés A2 (MCER)» como curso actual, y que la copia en
  Drive se sincroniza entre móvil y tablet (los dos deben tener la
  versión nueva: una versión anterior rechaza la copia de formato 3).
- Decisiones del modelo: una sola copia en Drive con las clases de
  todos los cursos (cada una con su curso), no una por curso;
  `instructionLanguage` sigue siendo siempre `es` porque la app está en
  castellano (el validador lo exige); los récords de juegos de parejas
  van por curso y los de fr-a2 conservan su clave; las preguntas de
  comprensión van en el idioma del curso salvo que su ficha diga
  `instruction`.

## COMPLETADAS EN S6 (2026-12-09)

Puntos 1-5 (ver «Estado»). Directriz §4.9 del documento maestro: idioma
y nivel salen del archivo de curso.

## HOJA DE RUTA PARA LA SIGUIENTE SESIÓN

1. **Punto 6, verificación en el móvil**, con los criterios de
   «Estado». Cualquier fallo, corregirlo con evidencia.

## REGISTRO DE SESIONES
