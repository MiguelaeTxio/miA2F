# MIA2F — ANEXO HITO 11
# Juegos de vocabulario

*Vive en `DOCS/ANNEX_H11.md` — flujo NewFlow Android. Índice de hitos
en `DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-11-30)

Creado en S4 (hito nuevo sin PCH, `ANNEX_ROUTER.md` §4). Miguel Ángel:
«meter una sección `Juegos` con `Relacionados`, `bilingües`, un juego
por ejemplo de parejas, dos columnas de palabras [...] el alumno tiene
que emparejar unos botones con otros, con tiempo [...] gana puntos por
aciertos por minuto, primera tanda, 5 filas y 1 minuto, segunda tanda
7 filas y 30 segundos, y cuarta tanda 10 filas y 10 segundos. Cuando
faltan 2 parejas se rellenan los botones con nuevas parejas. En
bilingües, palabra en español y en francés, tb añadimos verbos
irregulares con sus participios. Establecemos récords para que el
alumno se supere a sí mismo.»

---

## DECISIONES

- **Juegos:** Relacionados (verbo francés ↔ sustantivo francés
  relacionado con esa acción), Bilingües (español ↔ francés) y
  Participios (verbo irregular ↔ participio pasado). Lectura del
  modelo: los participios como tercer juego de la sección.
- **Tandas:** 5 filas en 60 s, 7 en 30 s, 10 en 10 s. «Cuarta tanda»
  se lee como la tercera (no se describe otra).
- **Relleno:** cuando quedan 2 parejas sin emparejar, los huecos se
  rellenan con parejas nuevas.
- **Puntos:** aciertos por minuto de cada tanda (aciertos × 60 ÷
  segundos); la partida suma las tres. Fallar no resta (no pedido).
- **Récords:** por juego, de la partida y de cada tanda, guardados en
  el móvil (SharedPreferences; no entran en la copia de progreso).
- **Palabras:** las genera Gemini al empezar cada partida, A2, con el
  vocabulario de las unidades ya alcanzadas; sin repetir textos en el
  tablero.

---

## HOJA DE RUTA

1. **Sección Juegos** con los tres juegos y sus récords.
2. **Juego de parejas** con tandas, temporizador, relleno y puntos.
3. **Récords** de partida y por tanda, con aviso de récord nuevo.
4. **Verificación en el móvil.**

---

## REGISTRO DE SESIONES

| Sesión | Fecha | Trabajo realizado |
|---|---|---|
| S4 | 2026-11-30 | Hito creado con sus decisiones y hoja de ruta. |
