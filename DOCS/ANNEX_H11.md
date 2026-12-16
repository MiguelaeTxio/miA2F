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
  se lee como la tercera (no se describe otra). **S6:** la primera
  tanda baja a 40 s (Miguel Ángel: «En relacionados la primera tanda
  son muchos segundos. Tampoco es cuestión de matar al personal nada
  más empezar, pero si es necesario que se esté alerta desde el
  principio para mantener las competitividad»).
- **Presión (S6):** Miguel Ángel: «hay que meter más presión con
  destellos y sonido». En los juegos de parejas: cuenta atrás
  «Preparados, listos, ¡ya!» con pitidos antes de cada tanda, pitido
  y destello verde al acertar, pitido de error y destello rojo al
  fallar, la pantalla se va tiñendo de rojo según corre el tiempo y
  aviso sonoro al acabar la tanda. En todos los juegos (también los de
  la banca), un tic cada segundo de los últimos 5 segundos. Los
  sonidos son comunes (`GameSounds` en `TimedGameParts.kt`).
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

## COMPLETADAS EN S4 (2026-11-30 a 2026-12-03)

- **Parejas contra el reloj** (`48a6889`): sección Juegos con
  Relacionados, Bilingües y Participios, tres tandas, relleno al
  quedar 2 parejas, puntos por aciertos por minuto y récords
  (`GameRecordStore`).
- **Être o avoir** (`c605560` … `4041674`), diseñado con Miguel Ángel
  por iteraciones. Reglas finales:
  - Partida de 50: los 17 de la regla de Dr. y Mrs. Vandertramp, 8
    pronominales al azar de 16 y 25 verbos de avoir al azar de 40
    (`AuxiliaryGame`, lista fija sin Gemini). Cada participio sale con
    su infinitivo (levé: lever/avoir frente a se lever/être).
  - Banca de 30 s: el tiempo hasta pulsar se resta; fallar resta el
    doble.
  - Tope por participio: 1,75 s al empezar; cada fallo (error o tope
    agotado) lo baja 0,25 s, con suelo de 0,5 s. Agotarlo es fallo.
  - Tres fallos seguidos acaban la partida.
  - Fondo que vira al rojo mientras corre el tope; destello verde o
    rojo al resolver; pitido corto al acertar y tono de error al
    fallar (`ToneGenerator`, sin archivos de audio).
  - «Preparados… Listos… ¡YA!» con pitidos antes de empezar.
  - Créditos finales: GAME OVER (o FIN), motivo, aciertos, fallos,
    participios jugados, récord y la lista «Para repasar» con los
    fallados.
  - Récord: número de aciertos de la partida (clave
    `auxiliary_right_50cap`).

---

## COMPLETADAS EN S5 (2026-12-03, cerrada el 2026-12-16)

- **Concordancias** (`7809578`): sujeto + être conjugado + hueco y tres
  concordancias del mismo participio, una correcta. Datos en
  `data/games/ConcordanceGame.kt` (reutiliza las listas de être de
  `AuxiliaryGame`). 50 frases: los 33 verbos de être una vez y 17
  repetidos al azar, sin repetir verbo con el mismo sujeto; 16 sujetos
  de género y número inequívocos (il, elle, ils, elles y nominales);
  infinitivo encima de la frase; «assis» solo tiene tres formas.
  Récord `concordance_right_50cap`, tarjeta en Juegos.
- Miguel Ángel: «Hiper difícil. Hay que aumentar un poco el tiempo
  inicial.» Tope inicial de 1,75 s a 2,5 s solo en Concordancias
  (`8f524ba`). En S6 los topes por pregunta se sustituyeron por el
  reloj común `TimeBank`.
- Builds 47155369016 y 47157316889 verdes.

---

## COMPLETADAS EN S6 (2026-12-09 a 2026-12-16)

- Más presión en los juegos (`45e8c5c`): cuenta atrás con pitidos,
  destellos y sonido por acierto o fallo, fondo que enrojece, tic en los
  últimos segundos, primera tanda de Relacionados más corta.
- Desde H15: los juegos de parejas usan los diccionarios de cada unidad
  en `miCursos` (sin Gemini).
- Reloj común `TimeBank` en todos los juegos (`a92c643`): salida a
  10 s (primero 5 s, «demasiado poco»), acierto en t s suma
  referencia − t, el reloj no se para; parejas en una sola partida con
  tablero que se rellena; fuera topes por pregunta y fin por tres
  fallos seguidos.
- Niveles al llegar a 20 s (`26314b2`): el reloj vuelve a 10 s y el
  fallo cuesta el doble en cada nivel; en parejas, 10 filas desde el
  nivel 2 y referencia 2,5 s y 2 s desde el 3. Récord: nivel y luego
  número.
- Fallo con castigo fijo de 1 s doblado por nivel (antes el doble de lo
  tardado, que sacaba de la partida con un solo fallo lento).
- «Être o avoir» más difícil: referencia 2 s, 1,5 s y 1 s
  (`GamePace`); los demás, bien según Miguel Ángel.
- Música original sin derechos: jazz sigiloso en los juegos y vals
  musette en el menú (`tools/music/`), reproductor único `AppMusic`
  (silencio en clases y ejercicios); pestaña Sonido en Ajustes para
  quitar música y pitidos.
- Detalle de cada punto en las secciones de S6 del registro.

---

## HOJA DE RUTA PARA LA SIGUIENTE SESIÓN

1. **Más juegos a partir del contenido de fr-a2** (tarea fijada por
   Miguel Ángel al cerrar S6). Recorrer los temarios y el contenido de
   las 12 unidades en `miCursos` (`fr/A2/course.json` y
   `fr/A2/content/uNN.json`) y presentar a Miguel Ángel una propuesta
   de juegos nuevos, cada uno ligado a conceptos concretos del curso,
   con la mecánica común ya construida (`TimeBank`, `GamePace`,
   niveles, pitidos, destellos, música, récord por nivel). Construir
   los que apruebe, uno por commit con build verde. Todo el contenido
   que necesiten (listas de verbos, frases, pares) va en `miCursos`
   dentro del formato de unidad (§4.9: nada fijo al francés en la app)
   y pasa el validador.
2. **Verificación en el móvil** de los juegos: reloj, niveles, castigo
   fijo, «Être o avoir» con la referencia nueva, música de menú y de
   juegos, pestaña Sonido. Ajustar los valores con lo que diga Miguel
   Ángel.

---

## IDEAS PARA OTROS IDIOMAS (S6, 2026-12-09)

Miguel Ángel: «En los de inglés, podía ser el tener juegos para
practicar los paradigmas de los verbos irregulares y alguna que otra
particularidad del idioma.» Se construye cuando exista el primer curso
de inglés (H14), no antes. Propuesta del modelo, confirmada por
Miguel Ángel: «Me parece perfecto!!!»

- **Paradigmas** (contra la banca, como «Être o avoir»): sale el
  infinitivo y se eligen el pasado y el participio (go – went – gone).
  La mecánica sería común a todos los idiomas y la lista de verbos iría
  en el temario de cada curso en `miCursos`, así sirve igual para el
  alemán (gehen – ging – gegangen) sin tocar la app (§4.9).
- **Particularidades del inglés A2**, una por juego: *make* o *do*;
  *in*, *on* o *at* con horas y fechas; *much* o *many*; falsos amigos
  (*actually* no es «actualmente»).

## REGISTRO DE SESIONES

| Sesión | Fecha | Trabajo realizado |
|---|---|---|
| S4 | 2026-11-30 | Hito creado con sus decisiones y hoja de ruta. |
| S4 | 2026-11-30 a 2026-12-03 | Parejas contra el reloj y «Être o avoir» construidos. |

### Reloj común de todos los juegos (S6, 2026-12-13)

Propuesta de Miguel Ángel, sustituye a las tandas y a la banca de 30 s:

- `TimeBank`: se empieza con 10 s (primero 5 s; Miguel Ángel lo sube
  a 10 tras probarlo) y el reloj no se para mientras se
  piensa. Acertar en t segundos suma 3 - t (contestar en menos de
  1,5 s hace ganar tiempo neto); fallar resta el doble de lo tardado.
  La partida acaba cuando el reloj llega a cero.
- Parejas (Relacionados, Bilingües, Participios): una sola partida con
  un tablero de 5 filas que se rellena; cada pareja intentada es una
  respuesta, cronometrada desde la anterior. Récord: parejas por
  partida.
- Être o avoir y Concordancias: sin tope por pregunta ni fin por tres
  fallos seguidos; siguen las 50 preguntas.
- Récords con claves nuevas (las puntuaciones de antes no son
  comparables).
- Igual en todos: tres pitidos idénticos y espaciados en la cuenta
  atrás, pitido cada segundo y pantalla tiñéndose de rojo con menos de
  3 s, destello verde o rojo al contestar y aviso al acabar.
- Commit `a92c643`. Los valores 5 s y 3 s quedan para ajustar al
  probar.

### Niveles (S6, 2026-12-13)

Miguel Ángel: al llegar el reloj a 20 s se sube de nivel y el reloj
vuelve a 10 s. En cada nivel el fallo resta el doble que en el
anterior (×2, ×4, ×8…). En las parejas, además, el tablero pasa de 5 a
10 filas en el nivel 2 (más no caben sin desplazar) y desde el nivel 3
el acierto se mide contra 2,5 s y desde el 4 contra 2 s. Aviso de
nivel: destello dorado, tres pitidos y «¡Nivel N!». Récord: primero el
nivel y luego parejas o aciertos (`TimeBank.score`, claves nuevas).
Commit `26314b2`, build 49135365575 verde.

### Fallo con castigo fijo (S6, 2026-12-13)

Miguel Ángel: con el doble de lo tardado, un solo fallo lento sacaba de
la partida. Ahora un fallo resta 1 s fijo (además de lo que ha corrido
el reloj), que se dobla en cada nivel (1 s, 2 s, 4 s…). Elegido 1 s
frente a 0,5 s para que no compense tocar al azar en las parejas.

### Être o avoir más difícil (S6, 2026-12-13)

Miguel Ángel: «Être o avoir» era demasiado fácil; los demás, bien. Con
dos botones la respuesta es casi refleja, así que su referencia baja:
el acierto suma 2 s menos lo tardado en los niveles 1 y 2, 1,5 s en el
3 y 1 s desde el 4 (`GamePace.AUXILIARY`). Parejas y Concordancias no
cambian.

### Música de fondo (S6, 2026-12-13)

Miguel Ángel pide música ambiente sin derechos de autor, del estilo de
«La pantera rosa». Se compone y sintetiza desde cero un bucle original
de jazz «sigiloso» (16 compases, 116 bpm, 33 s, Mi menor; contrabajo
caminando, saxo con sordina, piano eléctrico, escobillas), sin muestras
ni material de terceros: `tools/music/games_music.py` →
`res/raw/games_music.ogg`. Suena en bucle, baja (volumen 0,35), en las
pantallas de todos los juegos; se pausa en segundo plano.

### Banda sonora del menú (S6, 2026-12-13)

Miguel Ángel: el menú lleva su propia banda sonora, que se corta al
entrar en el temario o en cualquier ejercicio y da paso a la de juegos
en la sección de juegos. Se compone un vals de café musette original
(32 compases en 3/4, 168 bpm, 34 s; acordeón con desafinación musette,
bajo y acordes de «um-pa-pa»): `tools/music/menu_music.py` →
`res/raw/menu_music.ogg`. Un solo reproductor en `MainActivity`
(`ui/music/AppMusic.kt`): menú en Inicio, Historial y Progreso; juegos
en la lista de juegos y en cada juego (sin reiniciarse al pasar de uno
a otro); silencio en Temario, Ajustes, clases, práctica, escucha,
lectura y pronunciación.

### Música y sonidos en Ajustes (S6, 2026-12-13)

Miguel Ángel: en Ajustes se deben poder quitar la música y los sonidos.
Pestaña «Sonido» en todas las versiones (TOTAL, MEDIA y BÁSICA) con dos
interruptores: Música (bandas sonoras del menú y de los juegos) y
Sonidos (pitidos de los juegos). Se guardan en el móvil
(`data/sound/SoundSettings`), activados por defecto.

