# MIA2F — ANEXO HITO 13
# Interfaz: cristal biselado, sin scroll y con menos toques

*Vive en `DOCS/ANNEX_H13.md` — flujo NewFlow Android. Índice de hitos
en `DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-12-03)

Creado en S5 (hito nuevo sin PCH, `ANNEX_ROUTER.md` §4). Miguel Ángel:
«queda un punto importante que es cuidar la interfaz, hacerla bonita,
eliminar los scrolls. Hay que esforzarse por eliminar los scrolls
porque cuanto más scroll haya que hacer, peor UX tiene. Intentar que
sean los menos toques posibles para llegar a los sitios y marcos,
plaquitas de cristal biselado queda muy bien. No sé, vamos a diseñar
una interfaz que sea atrayente.»

---

## DECISIONES

- **Estilo:** fondo oscuro en degradado (azul noche a violeta) con
  halos de luz difusos; paneles y botones como placas de cristal
  translúcido con borde biselado (luz arriba a la izquierda, sombra
  abajo a la derecha) y esquinas redondeadas. Texto claro. Iconos con
  emoji (la app no lleva la librería de iconos de Material).
- **Base común:** tema propio (`ui/theme/`) que pinta el fondo en toda
  la app y da colores oscuros y translúcidos a los componentes de
  Material, para que las pantallas aún no rediseñadas encajen desde el
  primer día. Márgenes de las barras del sistema resueltos en la raíz
  (la app apunta a SDK 36: en Android 15+ dibuja bajo la barra de
  estado).
- **Sin scroll:** los menús y pantallas de opciones caben en una
  pantalla, repartiendo el alto disponible (filas con peso) en vez de
  apilar y desplazar. Solo se desplaza lo que por naturaleza es una
  lista larga (historial, temario, texto de una clase), y dentro de su
  panel, no la pantalla entera.
- **Menos toques:** todo lo de la pantalla de inicio a un toque; cada
  juego a dos toques desde el inicio.

---

## HOJA DE RUTA

1. Tema y componentes de cristal (`ui/theme/`): fondo, panel, placa
   pulsable, cabecera de pantalla con «Volver».
2. Inicio sin scroll: cabecera, saludo, «Continuar progreso» como placa
   principal, rejilla de placas para el resto de secciones, avisos
   compactos.
3. Juegos: rejilla de placas sin scroll; pantallas de los juegos con
   el estilo nuevo y la introducción sin desplazar.
4. Ajustes, Mi progreso, Historial, Temario y Práctica libre.
5. Clase, Escucha/Lectura y Pronunciación.
6. Verificación en el móvil.

---

## COMPLETADAS EN S5 (2026-12-03, cerrada el 2026-12-16)

- Puntos 1-5 hechos (commits `81cb4a1`, `5b86afd`, `3bbbd08`,
  `0c845c8`; los cuatro builds verdes). Queda el 6: verificación en el
  móvil.
- Heredan el tema sin rediseño propio (no tienen scroll que quitar):
  perfil del primer arranque, avisos de copia en Drive, diálogos y la
  comprobación de voz.

## COMPLETADAS EN S6 (2026-12-04 a 2026-12-16)

- Miguel Ángel, en el móvil: «Se ve muy bien, y la interfaz nueva es
  muy bonita».
- Fallo real del móvil: los textos grandes se solapaban al ocupar dos
  líneas (nota de Pronunciación). Interlineado ≈ 1,15 × tamaño en todos
  los textos de 24 sp o más (`ba8654a`).
- Ajustes con 8 pestañas en la TOTAL (Sonido y Copia nuevas): los
  nombres se cortan, los iconos se distinguen.

## HOJA DE RUTA PARA LA SIGUIENTE SESIÓN

1. **Seguir con el punto 6** (verificación en el móvil) a medida que
   Miguel Ángel use la app: cada fallo o retoque que señale, corregirlo
   con evidencia y build verde.

## REGISTRO DE SESIONES
