# MIA2F — ANEXO HITO 12
# Sincronización entre dispositivos

*Vive en `DOCS/ANNEX_H12.md` — flujo NewFlow Android. Índice de hitos
en `DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-11-30)

Creado en S4 (hito nuevo sin PCH, `ANNEX_ROUTER.md` §4). Miguel Ángel
preguntó qué pasa con el progreso usando dos dispositivos con la misma
cuenta, y confirmó: «Estoy usando mi tablet y mi móvil.» Con la copia
de H06/H07 (un único `mia2f_progreso.json` sobrescrito entero) el
último dispositivo en subir borraba de Drive las clases del otro, y
restaurar sustituía todo el progreso local.

---

## OBJETIVO DEL HITO

Que varios dispositivos con la misma cuenta de Google junten su
progreso en vez de sustituirse, sin perder nada de ninguno.

## DISEÑO (S4)

- `ProgressMerger`: unión de la copia local y la de Drive. Una clase es
  la misma si coinciden `startedAt`, `kind` y `unitId`; en cada
  posición de ejercicio gana la versión respondida (la local si lo
  están las dos), con sus errores y despistes; `endedAt` el primero no
  nulo. Todo se renumera en orden cronológico (el criterio de H04
  ordena por id), así que los dos dispositivos acaban con los mismos
  id.
- `ProgressBackupRepository.sync()`: descarga, junta, sustituye el
  local por el combinado solo si trajo algo, sube el combinado.
- Sincronización automática al mostrarse el inicio: lo pendiente
  siempre; traer cambios, como mucho una vez por minuto si el
  dispositivo ya sincronizó. Los botones de empezar se bloquean
  mientras sincroniza (los id se renumeran).
- Desaparecen «Restaurar desde Drive», la copia «de otro móvil»
  (`ForeignCopy`) y «Sustituir la copia»: un solo «Sincronizar ahora».
- Fuera de la sincronización: clave de Gemini y récords de juegos.
- Limitación: no hay borrados que propagar (la app no borra clases).

---

## HOJA DE RUTA

1. **Combinación y sincronización** (hecho en S4).
2. **Verificación con el móvil y la tablet:** actualizar los dos,
   sincronizar en ambos y comprobar que cada uno tiene las clases de
   los dos.

---

## REGISTRO DE SESIONES

| Sesión | Fecha | Trabajo realizado |
|---|---|---|
| S4 | 2026-11-30 | Hito creado; combinación y sincronización construidas. |
