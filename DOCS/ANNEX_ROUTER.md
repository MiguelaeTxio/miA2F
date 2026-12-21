# MIA2F — ENRUTADOR DE ANEXOS

*Vive en `DOCS/ANNEX_ROUTER.md`. Editar y commitear como cualquier otro
archivo del proyecto, vía `newflow-android-edit`.*

---

## 1. Función

**Modelo de trabajo vigente desde 2026-11-29, decisión de Miguel Ángel:
sesiones por tarea, no por hito.** Ya no hay un hito «EN PROGRESO» ni
«PAUSADO»: todos los hitos están abiertos y cada sesión trabaja en una
tarea (y sus tareas relacionadas), que puede caer en uno o varios
hitos. Varias sesiones pueden estar abiertas a la vez.

Este archivo es ahora:

1. **El índice de hitos** (tabla de abajo): qué anexo corresponde a
   cada hito. `DOCS/MASTER_DOCUMENT.md` sigue siendo la descripción de
   cada hito (§3).
2. **El puntero a las sesiones abiertas:** son las bitácoras de
   `DOCS/SESSION/BITACORAS/` (una por sesión, ver su `README.md`). La
   carpeta es la «bitácora general»: no hay un archivo compartido que
   editen todas, para que dos sesiones a la vez no choquen en git.

---

## 2. Tabla de Enrutamiento

| Hito | Título resumido | Anexo |
|---|---|---|
| H01 | Esqueleto, CI/CD, actualizaciones in-app y conexión con Gemini | `DOCS/ANNEX_H01.md` |
| H02 | Repositorio de cursos y temario A2 según el MCER | `DOCS/ANNEX_H02.md` |
| H03 | La profesora: sesiones con ejercicios y corrección | `DOCS/ANNEX_H03.md` |
| H04 | Evaluación continua y criterio de superación | `DOCS/ANNEX_H04.md` |
| H05 | Copia y restauración del progreso en Drive | `DOCS/ANNEX_H05.md` |
| H06 | Pronunciación | `DOCS/ANNEX_H06.md` |
| H07 | Escucha | `DOCS/ANNEX_H07.md` |
| H08 | Resolución de problemas y retoques en uso real | `DOCS/ANNEX_H08.md` |
| H09 | Clase completa con las cuatro destrezas | `DOCS/ANNEX_H09.md` |
| H10 | Práctica libre por tema | `DOCS/ANNEX_H10.md` |
| H11 | Juegos de vocabulario | `DOCS/ANNEX_H11.md` |
| H12 | Sincronización entre dispositivos | `DOCS/ANNEX_H12.md` |
| H13 | Interfaz: cristal biselado, sin scroll y con menos toques | `DOCS/ANNEX_H13.md` |
| H14 | Varios cursos, idiomas y niveles | `DOCS/ANNEX_H14.md` |
| H15 | Contenido sin IA (bancos y diccionarios) y llaves de acceso | `DOCS/ANNEX_H15.md` |
| H16 | Rachas, comodines y clasificaciones | `DOCS/ANNEX_H16.md` |

---

## 3. Protocolo de Enrutamiento (desde 2026-11-29)

1. La sesión arranca con la tarea que Miguel Ángel indica; no se
   pregunta por dónde empezar.
2. El modelo clasifica la tarea en su hito (tabla de la sección 2) y lo
   declara en la bitácora de la sesión y en el PAH.
3. Cada tarea relacionada que surja va a su propio hito, aunque no sea
   el de la tarea inicial. Se anota en la tabla de tareas de la
   bitácora.
4. Al cerrar, `COMPLETADAS EN S{N}` en el anexo de cada hito tocado
   (cada sesión escribe solo su entrada; hoja de ruta solo en lo
   trabajado).

---

## 4. Hito nuevo

Si una tarea no encaja en ningún hito, el modelo crea el hito nuevo sin
preguntar y sin PCH: hace `git pull` antes (por si otra sesión usó el
número), crea `DOCS/ANNEX_H{nn}.md`, añade la fila a la tabla de la
sección 2 y su descripción a `DOCS/MASTER_DOCUMENT.md` §3, y lo anota
en la bitácora.

---

## 5. Nota sobre H07

H07 (Escucha) fue el último hito marcado EN PROGRESO en el modelo
anterior. Se mantiene como un hito más del índice, sin marcador
especial.

---

## 6. Histórico del modelo anterior (hito EN PROGRESO, hasta 2026-11-29)

- **2026-11-26** — Inicialización del proyecto. H01 abierto EN
  PROGRESO.
- **2026-11-26** — PCH explícito de Miguel Ángel («PCH a H02»): **H01
  pasa a PAUSADO** con el punto 8 de su hoja de ruta pendiente
  (verificación en el móvil de su esposa, que se hará cuando ella
  esté disponible). **H02 (Repositorio de cursos y temario A2 según
  el MCER) abierto EN PROGRESO**, tras rediseñar la app como curso
  completo con Gemini de profesora y progreso copiado en Drive.
- **2026-11-26** — PCH explícito de Miguel Ángel («PCH a H03»), tras
  verificar en su móvil el aviso de «sin conexión» (único punto que
  quedaba en H02). **H02 pasa a PAUSADO** sin trabajo pendiente.
  **H03 (La profesora: sesiones con ejercicios y corrección) abierto
  EN PROGRESO.**
- **2026-11-26** — PCH explícito de Miguel Ángel («PCH a H04»).
  **H03 pasa a PAUSADO** con los puntos 1-7 hechos y el punto 8
  (verificación en su móvil) pendiente: Miguel Ángel decidió probarlo
  todo al final. **H04 (Evaluación continua y criterio de superación)
  abierto EN PROGRESO.**
- **2026-11-26** — PCH explícito de Miguel Ángel («PCH a H05») en S3.
  **H04 pasa a PAUSADO** con los puntos 1-4 hechos y el punto 5
  (verificación en su móvil) pendiente, que hará al final junto con
  el punto 8 de H03. **H05 (Copia y restauración del progreso en
  Drive) abierto EN PROGRESO.**
- **2026-11-26** — PCH explícito de Miguel Ángel («PCH a H06») en S3.
  **H05 pasa a PAUSADO** con los puntos 1-6 hechos y el punto 7
  (verificación en los dos móviles) pendiente, que hará al final junto
  con H03 punto 8 y H04 punto 5. **H06 (Pronunciación) abierto EN
  PROGRESO.**
- **2026-11-26** — PCH explícito de Miguel Ángel («PCH a H07») en S3.
  **H06 pasa a PAUSADO** con los puntos 1-6 hechos y el punto 7
  (verificación en su móvil) pendiente, para el final. **H07 (Escucha)
  abierto EN PROGRESO.**
