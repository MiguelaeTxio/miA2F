# MIA2F — ANEXO HITO 01
# Esqueleto, CI/CD, actualizaciones in-app y conexión con Gemini

*Vive en `DOCS/ANNEX_H01.md` — flujo NewFlow Android. Ver estado en
`DOCS/ANNEX_ROUTER.md`.*

---

## OBJETIVO DEL HITO

Tener miA2F instalada y actualizándose sola en los dos dispositivos,
con perfil de alumno, clave de API guardada cifrada y una primera
llamada real a la API de Gemini que demuestre que la cadena
completa funciona antes de construir ningún ejercicio.

---

## REQUISITOS PREVIOS (los hace Miguel Ángel, fuera del repositorio)

1. Crear el repositorio **público** `MiguelaeTxio/miA2FReleases`
   (vacío, con un README para que tenga rama `main`).
2. Añadir en `miA2F` → Settings → Secrets and variables → Actions:
   - `RELEASES_REPO_LAST_TOKEN`: token con permiso de escritura de
     contenido sobre `miA2FReleases`.
   - `DEBUG_KEYSTORE_BASE64`: keystore de debug propia de miA2F
     (generada el 2026-11-26), para firmar siempre con la misma clave
     y que las actualizaciones no choquen. Huellas en
     `DOCS/SESSION_VARIABLES.md`.
3. Disponer de una clave de la API de Gemini (Google AI Studio,
   proyecto `mia2f-515910`, clave `miA2F Android`), restringida a la
   Gemini API; la restricción por app de Android no está disponible
   para estas claves, ver `MASTER_DOCUMENT.md` §2.3.
4. Permiso *Workflows* de la aplicación de Claude en GitHub sobre
   `miA2F`, para poder pushear `.github/workflows/`.
5. Registrar el paquete `com.miguelaetxio.mia2f` en la Android
   Developer Console (verificación de desarrollador de Android),
   aportando un APK firmado con la keystore de miA2F (cualquier
   Release de `miA2FReleases` sirve). Hoy no bloquea la instalación en
   España (la aplicación global está anunciada para 2027), pero se
   deja hecho igual que con MiMoo.

---

## COMPLETADAS EN S3 (2026-11-26 a 2026-11-29)

- **Android Developer Console** (`16a3619`): el paquete
  `com.miguelaetxio.mia2f` figura como *Registered* y la huella SHA-256
  como *Verified*; al ser un paquete nuevo no hace falta
  `adi-registration.properties`. Pendiente retirado.
- **Logs de diagnóstico y subida a Drive** (`14ee0b2`), pedidos por
  Miguel Ángel antes de las pruebas en el móvil, como en MiMoo
  (`com-actions-relay` §7). `data/log/AppLog`: un archivo por área en
  `filesDir/logs` (`crash_log`, `app_debug`, `gemini_debug`,
  `study_debug`, `speech_debug`, `drive_debug`), con fecha y hora por
  línea, recorte a las últimas 400 líneas por encima de 200 KB y
  captura de excepciones no capturadas. Se registra cada llamada a
  Gemini (operación, duración, tamaños, código HTTP, cuerpo del error o
  comienzo de una respuesta ilegible; la clave va en cabecera y nunca
  se registra), Drive, el plan de cada clase y repaso, el temario, la
  voz y la grabación. Ajustes → «Logs de diagnóstico» → «Subir logs a
  Drive»: carpeta «miA2F - Intercambio Claude», cada archivo
  sobrescrito en su sitio, `mia2f_logs_manifest.txt` el último.
  Comprobado que el conector de Drive del modelo es la cuenta de
  Miguel Ángel (ve las carpetas de intercambio de MiMoo y miBT); los
  logs del móvil de Silvia irían a su propio Drive.
- **Enlace para Silvia** entregado a Miguel Ángel (punto 8 en marcha).

---

## HOJA DE RUTA

1. **Verificación en el móvil de Silvia** (punto 8 del plan original):
   instalar desde
   `https://github.com/MiguelaeTxio/miA2FReleases/releases/latest/download/miA2F.apk`,
   poner su nombre, escanear el QR que muestra el móvil de Miguel Ángel
   en Ajustes → «Pasar la clave a otro móvil» y comprobar «Probar
   conexión». Si algo falla, corregirlo con evidencia.
2. **Primera subida real de logs.** Miguel Ángel pulsa Ajustes → «Subir
   logs a Drive»; el modelo busca la carpeta «miA2F - Intercambio
   Claude» con su conector de Drive, lee primero
   `mia2f_logs_manifest.txt` y comprueba que la hora «Subida:» es
   posterior a la petición (`com-actions-relay` §7). Si la carpeta no
   aparece, la app y el conector usan cuentas distintas: resolverlo
   antes de usar los logs para diagnosticar.

---

## REGISTRO DE SESIONES

| Sesión | Fecha | Trabajo realizado |
|---|---|---|
| — | 2026-11-26 | Proyecto inicializado (documentación base). Decidido solo Gemini. Puntos 1-5 hechos (v6): esqueleto, workflow, actualización in-app, perfil, clave cifrada en Ajustes; clave `miA2F Android` creada y guardada en el móvil de Miguel Ángel. Hechos: `miA2FReleases` creado, secrets `RELEASES_REPO_LAST_TOKEN` y `DEBUG_KEYSTORE_BASE64` creados. |
| — | 2026-11-26 (tarde) | Puntos 6 y 7 hechos: prueba de conexión real con Gemini (`gemini-3.5-flash`) con Markdown renderizado (v11, `multiplatform-markdown-renderer` 0.40.0 tras descartar la 0.46.0 por exigir compileSdk 37 y Kotlin 2.4), paso de la clave por QR (v12) y actualizaciones arriba del todo en Ajustes (v13). Verificado en el móvil de Miguel Ángel: actualización in-app, clave, corrección y QR. **Pendiente: punto 8 en el móvil de su esposa** (instalar, escanear el QR, probar conexión). |
