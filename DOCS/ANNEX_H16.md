# MIA2F — ANEXO HITO 16
# Rachas, comodines y clasificaciones

*Vive en `DOCS/ANNEX_H16.md` — flujo NewFlow Android. Índice de hitos
en `DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-12-21)

Creado en S8 (hito nuevo sin PCH). Miguel Ángel pregunta si estaría
bien un sistema de rachas; sobre la propuesta del modelo:

> «Todos los comodines de racha podrían ser ganados en juegos tras
> superar ciertos umbrales o batir récords. Incluso un sistema de
> récords para todos los usuarios, le daría mucha competitividad.»

Decisiones (2026-12-21):

1. **Día hecho:** basta con una actividad terminada (clase, repaso,
   escucha, lectura, pronunciación, redacción, examen o partida).
2. **Comodines:** sí. Se ganan al batir un récord propio (no el primero
   de cada juego), al llegar por primera vez al nivel 3 y al 5 de un
   juego, y cada 7 días de racha. Como mucho 3 guardados; un día sin
   actividad gasta uno.
3. **Aviso a las 20 h:** sí, solo si ese día no se ha practicado y hay
   racha que mantener; se puede quitar en Ajustes → Sonido.
4. **Clasificaciones de todos los usuarios:** servidor en
   PythonAnywhere (Miguel Ángel: «Móntalo en PythonAnywhere»). GitHub
   público descartado para escribir récords: haría falta un token de
   escritura dentro del APK.

---

## ESTADO

1. Racha, comodines, aviso, calendario — hecho en S8 (ver registro).
2. Clasificaciones — hecho en S8: servidor dentro de CampuStudiOnline
   (Miguel Ángel: no hay sitio para otra web app en PythonAnywhere;
   repositorio `campustudionline_repo`, hito H40, app `mia2f_ranking`,
   API en `https://www.campustudionline.com/mia2f/api/`).

---

## REGISTRO DE SESIONES

### S8 — racha y comodines (2026-12-21)

- `StreakCalculator`: repasa los días desde la primera actividad; el
  resultado solo depende de los días con actividad y de los comodines
  ganados, así dos móviles con el mismo historial coinciden.
- Días de clase: hora de fin de las sesiones de Room (también las
  anteriores a la racha). Días de juego y comodines: `StreakStore`,
  alimentado desde `GameRecordStore.saveIfBetter`, por donde pasa toda
  partida terminada.
- Copia del progreso: campo `streak` opcional en la copia (sin subir el
  formato), unión al combinar.
- Inicio: «🔥 N 🛡️ M» junto a Ajustes, en gris con «Hoy aún no»; abre
  «Mi progreso», que muestra el calendario del mes.
- Aviso sobre cualquier pantalla con campanilla al encender la llama
  del día o al ganar un comodín.
- Aviso a las 20 h con WorkManager; permiso de notificaciones pedido
  una vez desde el Inicio.

### S8 — clasificaciones (2026-12-21)

- Servidor: app `mia2f_ranking` de CampuStudiOnline (su S035, H40).
  Prueba de origen con la clave pública de los QR: la TOTAL firma
  `miA2F-ranking:<player_id>` (`AccessQr.signRanking`); alumnado y
  profesorado mandan su QR, que el servidor solo comprueba. Grupos:
  `familia` (TOTAL) y `escuela-<caducidad>` (año lectivo).
- La app guarda cifrado el QR con el que se activa (alumno o
  profesorado) para poder presentarlo; un profesor activado antes usa
  uno de los QR de alumno que lleva. Un alumno activado antes de S8
  tendría que volver a activar (aún no hay alumnos reales).
- `RankingRepository`: alta con alias (solo se publica el alias), id
  de instalación aleatorio, token del servidor; sube todos los récords
  con niveles 2 s después de cada partida y al abrir una clasificación.
- Juegos → 🏆: alias, «Mi grupo» / «General», un juego cada vez (◀ ▶),
  los 10 primeros y el puesto propio.

### S8 — recordman de todos los juegos y aviso de versión (2026-12-23)

- Miguel Ángel: récords por juego (por curso/grupo y general) y además
  un recordman de todos los juegos; fórmula: «puntos por puesto y suma
  de niveles, conjuntándolo». Servidor: `overall/` (CampuStudiOnline
  H40): en cada juego 10, 8, 6, 5, 4, 3, 2 o 1 por puesto más el nivel
  alcanzado. La app manda los juegos de su curso activo.
- 🏆: primera entrada «👑 Recordman de todos los juegos», con «Mi
  grupo» / «General» y el desglose de los puntos propios por juego.
- Miguel Ángel: al iniciar, comprobar si hay versión nueva y avisar.
  `StartupUpdatePrompt`: comprobación silenciosa al arrancar; si hay
  versión, ventana con el mismo flujo de Ajustes → Actualizar
  (descargar e instalar). Sin novedad o sin conexión, no sale nada.

### S8 — duelos (2026-12-23)

- Miguel Ángel: buscar partida; cuando coinciden dos, un juego al azar
  al que ambos tengan acceso y 3 rondas. Decisiones: solo el grupo; 60 s
  buscando y caduca; reto directo a un alias; clasificación de duelos
  (más adelante, liguilla); ronda sin terminar perdida y 2 min sin
  aparecer, duelo perdido.
- Servidor: CampuStudiOnline H40 (`duels.py`, modelo `Duel`). Sin
  websockets en PythonAnywhere: la app consulta el estado cada 2 s, y
  esa consulta marca que el jugador sigue ahí.
- Juegos de duelo: los de «Elige rápido» del curso (incluido
  Contrarreloj). Mismas preguntas para los dos: unidades del menos
  avanzado y azar con semilla (`QuickGame.newGame(pool, random)`); solo
  se emparejan móviles con la misma versión del contenido
  (`curso@versión`).
- App: Juegos → ⚔️ (sala: buscar rival, retar a alguien del grupo,
  tabla ganados/empatados/perdidos), espera con cuenta atrás, rondas
  con marcador y resultado. Aviso «⚔️ X te reta» sobre cualquier
  pantalla (consulta cada 10 s con la app delante). Salir de una ronda
  a medias manda 0 puntos (ronda perdida).

### S8 — avisos (2026-12-27)

- Miguel Ángel: avisos cuando hay retos, cuando se gana o se pierde,
  cuando empiezan las rondas y, sobre todo, recordatorios y pérdidas de
  racha.
- Racha: tres momentos con WorkManager (`StreakReminder.Moment`): 20 h
  y 22:30 si hoy no hay actividad y hay racha; 9 h, comodín gastado
  anoche o racha perdida (`StreakStore.lastStreak` guarda la racha de
  la noche). Interruptor «Avisos de racha» en Ajustes → Sonido.
- Duelos (canal «Duelos»): con la app en segundo plano mientras Android
  la mantenga viva, reto recibido (consulta cada 30 s detrás, 10 s
  delante), rival encontrado, tu turno, duelo sin rival y resultado.
- Con la app cerrada del todo: avisos push con Firebase Cloud
  Messaging (proyecto Firebase «miA2F» de Miguel Ángel). El workflow
  escribe `app/google-services.json` desde el secreto
  `GOOGLE_SERVICES_JSON` (no se versiona: el repositorio es público).
  `PushService` muestra los avisos en el canal «Duelos» con los mismos
  ids que los locales (2009 reto, 2010 duelo), y `RankingRepository`
  manda el identificador de Firebase al servidor al darse de alta y al
  renovarse. El servidor (CampuStudiOnline H40) avisa de reto, duelo en
  marcha, turno, resultado y abandono.
