# MIA2F — ANEXO HITO 08
# Resolución de problemas y retoques en uso real

*Vive en `DOCS/ANNEX_H08.md` — flujo NewFlow Android. Índice de hitos
en `DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-11-29)

Creado en el cierre de S3 (modelo de sesiones por tarea, hito nuevo sin
PCH, `ANNEX_ROUTER.md` §4). Miguel Ángel, verbatim: *«La aplicación ya
está en uso. Por tanto lo que toca son resolución de errores y
retoques.»*

---

## OBJETIVO DEL HITO

Recoger las incidencias y los retoques que salgan al usar la app a
diario, cada uno con su diagnóstico, su corrección y su verificación
en el móvil. Si una tarea pertenece claramente a otro hito (p. ej. un
fallo de la copia en Drive, H05), se anota allí; aquí van las que no
tienen otro sitio o mezclan varios.

---

## MÉTODO

1. **Logs antes que suposiciones.** El modelo pide «pulsa Subir logs a
   Drive y dime listo», lee primero `mia2f_logs_manifest.txt` en la
   carpeta «miA2F - Intercambio Claude» y comprueba que la hora
   «Subida:» es posterior a la petición; si no, avisa y no
   diagnostica (`com-actions-relay` §7). Nunca se pide pegar logs al
   chat.
2. Leer el código real implicado antes de cambiar nada
   (`MASTER_DOCUMENT.md` §4.1).
3. Un commit por corrección, con compilación verde comprobada, y
   verificación en el móvil con criterio objetivo.

---

## HOJA DE RUTA PARA LA SIGUIENTE SESIÓN

1. **Atender la tarea que indique Miguel Ángel** (error o retoque) con
   el método de arriba, clasificándola en su hito.
2. **Verificaciones en el móvil todavía sin hacer**, que se cierran
   según Miguel Ángel las vaya haciendo con el uso, cada una con su
   lista exacta en su anexo: H01 punto 1 (móvil de Silvia y primera
   subida de logs), H03 punto 1 (clases, tests, historial y
   despistes), H04 punto 1 (estados de los conceptos, repaso, «Mi
   progreso»), H05 punto 1 (copia y restauración en los dos móviles),
   H06 punto 1 (pronunciación) y H07 punto 1 (escucha).

---

## REGISTRO DE SESIONES

| Sesión | Fecha | Trabajo realizado |
|---|---|---|
| S3 | 2026-11-29 | Hito creado en el cierre de S3. |
