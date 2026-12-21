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
2. Clasificaciones en PythonAnywhere — pendiente de dónde alojarlo
   (ver hoja de ruta).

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
