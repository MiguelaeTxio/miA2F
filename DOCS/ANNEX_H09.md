# MIA2F — ANEXO HITO 09
# Clase completa con las cuatro destrezas

*Vive en `DOCS/ANNEX_H09.md` — flujo NewFlow Android. Índice de hitos
en `DOCS/ANNEX_ROUTER.md`.*

---

## NOTA DE APERTURA (2026-11-29)

Creado en S4 (hito nuevo sin PCH, `ANNEX_ROUTER.md` §4) a petición de
Miguel Ángel: 5 ejercicios por clase son pocos («para un passé composé
quizás 10 o 20 ejercicios no estarían de más») y la clase principal
debería guiar las cuatro destrezas en vez de dejar que el alumno elija
escuchar o pronunciar.

---

## OBJETIVO DEL HITO

Que «Empezar clase» sea una clase completa guiada por la app sobre la
unidad que toca, con las cuatro destrezas del MCER (comprensión oral,
comprensión escrita, expresión escrita y expresión oral), centrada en
lo que el alumno falla, que se guarde y se retome si se sale a mitad.

## DECISIONES DE MIGUEL ÁNGEL (S4, 2026-11-29)

- **Bloques:** siempre gramática/escritura, más la destreza en la que
  el alumno vaya peor según sus notas («lo suyo es que la destreza la
  elija según vayamos fallando o no, para hacer que los tiempos sean
  más eficientes»).
- **Número de ejercicios:** lo decide la profesora según la dificultad
  de los conceptos y lo que más falla el alumno («que lo decida la
  profesora, eso es lo suyo»); el modelo lo acota entre 8 y 20.
- **Clases largas:** «si se sale a mitad de la clase, que se guarde
  [...] y se toma donde se deja».
- **Aprobado de la clase:** 60 % (nota global). El paso de unidad va
  por el examen de unidad al 80 % (H04).
- Los botones sueltos de escuchar, pronunciar y repasar se quedan como
  práctica libre.

## COMPLETADAS EN S4 (2026-11-29 a 2026-12-02)

Puntos 1-4 de la hoja de ruta anterior, más lo que pidió Miguel Ángel
al usarlos:

- Clases que se guardan y se retoman en su primer ejercicio sin
  responder (`1675cd4`).
- Número de ejercicios entre 8 y 20 según la profesora (`3be3156`).
- Comprensión escrita: «Leer un texto», tipo `reading` (`e2d4c85`).
- Bloque de la destreza más floja (`fe0a592`, `SkillPlanner`), que
  pasó a ser **obligatorio** (`8c2376c`): Miguel Ángel terminó una
  unidad solo escribiendo («Siempre hay que hacer las 4 destrezas!!!»);
  primero la destreza no hecha en la unidad.
- Bloque pendiente calculado por hora de fin y no por id (`ca22e95`):
  una clase retomada quedaba «antes» de la pronunciación del día
  anterior y la app ofrecía una clase nueva.
- «Empezar clase» pasa a **«Continuar progreso»** (`9f7a105`): un
  aviso dice qué toca (bloque de destreza, examen y qué parte) y lleva
  directo.
- Decisión del modelo: cada bloque tiene su nota; no hay nota global
  que combine los dos bloques (no hace falta para aprobar ni avanzar).

---

## HOJA DE RUTA PARA LA SIGUIENTE SESIÓN

1. **Verificación en el móvil:** una clase dejada a medias se retoma
   en el ejercicio donde se dejó; al terminar la parte escrita,
   «Continuar progreso» avisa del bloque de destreza y lleva a él; el
   bloque elige primero la destreza no hecha en la unidad; tras las
   clases, avisa del examen y de cada parte que queda. Todo fallo,
   corregirlo con evidencia (logs subidos a Drive).

---

## REGISTRO DE SESIONES

| Sesión | Fecha | Trabajo realizado |
|---|---|---|
| S4 | 2026-11-29 | Hito creado con sus decisiones y hoja de ruta. |
| S4 | 2026-11-29 a 2026-12-02 | Puntos 1-4 construidos; bloque obligatorio, cálculo por hora de fin y «Continuar progreso». |
