# MIA2F — VARIABLES DE SESIÓN (NewFlow Android)

*Vive en `DOCS/SESSION_VARIABLES.md` — editable directamente en
GitHub o vía `newflow-android-edit`. No es una skill.*

| Variable | Valor |
|---|---|
| `ANDROID_APP_NAME` | miA2F |
| `ANDROID_PACKAGE` | `com.miguelaetxio.mia2f` |
| `ANDROID_GITHUB_REPO` | `https://github.com/MiguelaeTxio/miA2F.git` |
| `ANDROID_GITHUB_OWNER` | MiguelaeTxio |
| `ANDROID_GITHUB_BRANCH` | main |
| `LOCAL_CLONE_PATH` (workspace del modelo) | `/home/claude/mia2f` |
| `MASTER_DOCUMENT_PATH` | `DOCS/MASTER_DOCUMENT.md` |
| `ROUTER_PATH` (única fuente de verdad del hito EN PROGRESO) | `DOCS/ANNEX_ROUTER.md` |
| `ANNEX_PATH_PATTERN` | `DOCS/ANNEX_H{NN}.md` |
| `RESUMPTION_POINT_PATH` | `DOCS/RESUMPTION_POINT.md` |
| `RELEASES_REPO` (público, Releases + `manifest.json`) | `MiguelaeTxio/miA2FReleases` |
| `COURSES_REPO` (público, temarios de los cursos; ver `MASTER_DOCUMENT.md` §2.7) | `MiguelaeTxio/miCursos` |
| `CHAT_COURSE_REPO` (curso por chat con Claude, origen del método de corrección) | `MiguelaeTxio/FrancaisA2` |
| `GCP_PROJECT` (Gemini API de miA2F; cuenta de facturación `cuenta_pago_el_campus`, nivel de pago) | `miA2F` — ID `mia2f-515910` |
| `GEMINI_KEY_NAME` (nombre de la clave en AI Studio; el valor nunca vive aquí) | `miA2F Android` |
| `DRIVE_OAUTH_CLIENTS` (Google Auth Platform de `mia2f-515910`, H05; los Client ID no se usan en el código) | `miA2F Android` (tipo Android, paquete + SHA-1 de abajo) y `miA2F Web` (tipo Web application, sin URIs) |
| `DRIVE_EXCHANGE_FOLDER` (logs de diagnóstico subidos desde Ajustes → «Subir logs a Drive»; ver `com-actions-relay` §7) | `miA2F - Intercambio Claude`, en el Drive de la cuenta de Google del móvil que sube. Manifiesto: `mia2f_logs_manifest.txt` (se sube el último) |
| `DRIVE_OAUTH_AUDIENCE` | External, en Testing; 2 test users (la cuenta de Google de Miguel Ángel y la de su esposa); scope `drive.file` en Data Access |

## Secrets de GitHub Actions (no vive el valor aquí, solo el nombre)

- `RELEASES_REPO_LAST_TOKEN` — escritura sobre `miA2FReleases`.
- `DEBUG_KEYSTORE_BASE64` — keystore de debug propia de miA2F
  (generada el 2026-11-26; alias `androiddebugkey`, contraseñas por
  defecto de debug de Android). No es la de MiMoo: al ser otro
  paquete, no necesita compartir firma. Huellas públicas, para
  verificar la keystore restaurada en el workflow y para restringir
  claves de API de Google al paquete:
  - SHA-1: `2E:D2:47:BF:4F:19:50:E4:97:03:77:FC:A8:8C:FE:E1:C2:F0:B2:A7`
  - SHA-256: `8A:14:BE:97:22:F4:17:61:39:EC:08:ED:FA:30:81:DF:84:10:28:2A:2E:9E:1C:6A:52:8D:EB:24:9A:78:6F:1E`

## Clave de la API de Gemini

**No es un secret de GitHub Actions y nunca entra en el APK.** Se
introduce en Ajustes de cada dispositivo y se guarda cifrada allí. Ver
`MASTER_DOCUMENT.md` §2.3 y §4.6.

## Acceso por QR (H15)

- **QR total:** archivo `miA2F QR total.png` en la raíz del Drive de
  Miguel Ángel (cuenta `nummenor@gmail.com`), subido el 2026-12-12.
  Contiene la clave privada de firma (ECDSA P-256, PKCS#8): activa la
  versión TOTAL y permite firmar QR de alumnos. **No hay más copias**:
  la del entorno del modelo se borró al subirla. Si se pierde, hay que
  generar un par de claves nuevo, cambiar `PUBLIC_KEY` en
  `data/access/AccessQr.kt`, publicar la app y volver a generar todos
  los QR.
- **Clave pública:** en el código, `AccessQr.PUBLIC_KEY` (no es
  secreta).
- **QR de alumnos:** los genera la TOTAL en Ajustes → QR y se
  comparten desde allí (Drive, WhatsApp...). Prefijo
  `MIA2F-ACCESS:v1:`; el TOTAL, `MIA2F-TOTAL:v1:`.

## Notas

- Ningún token de GitHub vive en este archivo ni en ningún otro
  archivo del repositorio (`newflow-android-token`).
