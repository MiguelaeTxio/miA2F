# PUNTO DE REANUDACIÓN — miA2F

**Última sesión cerrada:** S2 (2026-11-26).
**Sesiones abiertas:** las bitácoras de `DOCS/SESSION/BITACORAS/`

> Desde 2026-11-29 (sesiones por tarea) este archivo **no es el punto de
> continuidad mientras una sesión está abierta**: lo es su bitácora.
> Al cerrar la sesión se sigue actualizando como hasta ahora. El
> índice de hitos vive en `DOCS/ANNEX_ROUTER.md`.

---

## Qué hacer en la siguiente sesión — EMPEZAR POR AQUÍ

1. **Empezar directamente, sin preguntar**, por el punto 1 de la hoja
   de ruta de `DOCS/ANNEX_H07.md` (documentación de voces de
   TextToSpeech) y seguir en orden.
2. Si en cualquier momento Miguel Ángel trae resultados de la
   verificación de H03 (punto 8), H04 (punto 5), H05 (punto 7) o H06
   (punto 7),
   atenderlos antes de seguir: todo fallo real se corrige en el
   momento, con evidencia.

## Pendientes fuera del hito activo

- **H06, punto 7:** verificación de la pronunciación en el móvil de
  Miguel Ángel (lista exacta en `ANNEX_H06.md`).
- **H05, punto 7:** verificación de la copia y la restauración en
  Drive en los dos móviles (lista exacta en `ANNEX_H05.md`). En el
  móvil de su esposa, al actualizar verá «¿Ya usabas miA2F en otro
  móvil?»: debe pulsar «No, empiezo de cero».
- **H03, punto 8, y H04, punto 5:** verificación en el móvil de
  Miguel Ángel, que decidió hacer al final y en conjunto. Listas
  exactas en `ANNEX_H03.md` (clase completa, test con algún fallo y
  test aprobado, historial tras cerrar la app) y `ANNEX_H04.md`
  (estados de los conceptos, prueba de repaso tras 3 clases, «Mi
  progreso»).
- **H01, punto 8:** verificación en el móvil de la esposa de Miguel
  Ángel (instalar desde
  `https://github.com/MiguelaeTxio/miA2FReleases/releases/latest/download/miA2F.apk`,
  poner su nombre, escanear el QR que muestra el móvil de Miguel Ángel
  en Ajustes → «Pasar la clave a otro móvil» y probar la conexión).
  Se hace cuando ella esté disponible; Miguel Ángel avisa.

## Contexto técnico útil

- Gemini: `generateContent` v1beta, modelo `gemini-3.5-flash` en
  `GeminiRepository` (único punto); JSON con
  `generationConfig.responseFormat.text`. Proyecto `mia2f-515910` en
  prepago. La clave no admite restricción por app de Android (ver
  `MASTER_DOCUMENT.md` §2.3). Documentación oficial ahora en
  `aistudio.google.com/docs` (ver `ANNEX_H03.md`, «Comprobado en S2»).
- Room 2.8.5, `study.db` versión 2. Todo cambio de esquema lleva
  migración; nunca `fallbackToDestructiveMigration`.
- `multiplatform-markdown-renderer` está fijado en 0.40.0: la 0.46.0
  exige compileSdk 37 y está compilada con Kotlin 2.4, que el
  procesador de Hilt aún no lee. No subirla sin subir antes Kotlin,
  KSP y Hilt.
- Temario: repositorio público `MiguelaeTxio/miCursos`, validar con
  `python3 tools/validate_course.py` antes de cada commit y subir
  `version` en `index.json` y en el `course.json` al cambiarlo.
- `api.github.com` sobre `miA2FReleases` no está accesible desde la
  sesión (403); el estado de compilación se lee con `gh run list`
  sobre `miA2F`.
