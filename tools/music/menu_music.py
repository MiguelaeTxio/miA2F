"""
Generates app/src/main/res/raw/menu_music.ogg (S6, H11):
  python3 tools/music/menu_music.py music.wav
  ffmpeg -i music.wav -c:a libvorbis -q:a 4 menu_music.ogg

Original café-musette waltz for the menu of miA2F, synthesised from
scratch (no samples, no third-party material): accordion with the
musette detune, oom-pah-pah bass and chords.
---
Vals de café musette original para el menú de miA2F, sintetizado desde
cero (sin muestras ni material de terceros): acordeón con la desafinación
musette, bajo y acordes de «um-pa-pa».
"""
import sys
import wave

import numpy as np

SR = 44100
BPM = 168
BEAT = 60.0 / BPM
BARS = 32
LOOP_SEC = BARS * 3 * BEAT
TAIL = 2.0
LOG = open(sys.argv[2] if len(sys.argv) > 2 else "/tmp/menu.log", "a")


def log(msg):
    print(msg, flush=True)
    LOG.write(msg + "\n")
    LOG.flush()


def hz(midi):
    return 440.0 * 2 ** ((midi - 69) / 12.0)


N = int((LOOP_SEC + TAIL) * SR)
left = np.zeros(N)
right = np.zeros(N)


def put(sig, t0, pan=0.0, gain=1.0):
    i = int(t0 * SR)
    if i >= N:
        return
    sig = sig[: N - i] * gain
    left[i:i + len(sig)] += sig * (1 - pan) / 2 * 2 ** 0.5
    right[i:i + len(sig)] += sig * (1 + pan) / 2 * 2 ** 0.5


def reed(f, t):
    sig = np.zeros_like(t)
    for k in range(1, 12):
        amp = 1.0 / k if k % 2 else 0.5 / k
        sig += amp * np.sin(2 * np.pi * f * k * t)
    return sig


def accordion(midi, dur, cents=(0.0, -7.0, 7.0)):
    f = hz(midi)
    n = int((dur + 0.08) * SR)
    t = np.arange(n) / SR
    sig = sum(reed(f * 2 ** (c / 1200.0), t) for c in cents) / len(cents)
    env = np.minimum(t / 0.03, 1.0) * np.clip((dur + 0.06 - t) / 0.06, 0, 1)
    swell = 1 + 0.06 * np.sin(2 * np.pi * 0.8 * t)
    return sig * env * swell * 0.35


def bass(midi, dur):
    return accordion(midi, dur, cents=(0.0,)) * 1.2


CHORDS = (["Am", "Am", "E7", "E7", "E7", "E7", "Am", "Am",
           "Dm", "Dm", "Am", "Am", "E7", "E7", "Am", "Am",
           "C", "C", "G7", "G7", "G7", "G7", "C", "C",
           "F", "F", "C", "A7", "Dm", "E7", "Am", "Am"])
ROOT = {"Am": 45, "E7": 40, "Dm": 50, "C": 48, "G7": 43, "F": 41,
        "A7": 45}
VOICE = {"Am": [57, 60, 64], "E7": [56, 59, 62], "Dm": [57, 62, 65],
         "C": [55, 60, 64], "G7": [55, 59, 65], "F": [57, 60, 65],
         "A7": [55, 61, 64]}
FIFTH = {"Am": 40, "E7": 47, "Dm": 45, "C": 43, "G7": 50, "F": 48,
         "A7": 40}

MELODY = [
    [(0, 1, 76), (1, 1, 72), (2, 1, 69)],
    [(0, 2, 71), (2, 1, 72)],
    [(0, 1, 71), (1, 1, 68), (2, 1, 64)],
    [(0, 2, 74), (2, 1, 72)],
    [(0, 1, 71), (1, .5, 72), (1.5, .5, 71), (2, 1, 69)],
    [(0, 2, 68), (2, 1, 71)],
    [(0, 1, 72), (1, 1, 76), (2, 1, 81)],
    [(0, 3, 76)],
    [(0, 1, 77), (1, 1, 74), (2, 1, 69)],
    [(0, 2, 72), (2, 1, 74)],
    [(0, 1, 76), (1, 1, 72), (2, 1, 69)],
    [(0, 2, 72), (2, 1, 71)],
    [(0, 1, 71), (1, 1, 74), (2, 1, 80)],
    [(0, 2, 76), (2, 1, 74)],
    [(0, 1, 72), (1, 1, 71), (2, 1, 72)],
    [(0, 3, 69)],
    [(0, 1, 67), (1, 1, 72), (2, 1, 76)],
    [(0, 2, 79), (2, 1, 77)],
    [(0, 1, 74), (1, 1, 71), (2, 1, 67)],
    [(0, 2, 77), (2, 1, 76)],
    [(0, 1, 74), (1, .5, 76), (1.5, .5, 74), (2, 1, 71)],
    [(0, 2, 74), (2, 1, 67)],
    [(0, 1, 72), (1, 1, 76), (2, 1, 79)],
    [(0, 3, 76)],
    [(0, 1, 77), (1, 1, 81), (2, 1, 84)],
    [(0, 2, 81), (2, 1, 77)],
    [(0, 1, 76), (1, 1, 72), (2, 1, 67)],
    [(0, 1, 73), (1, 1, 76), (2, 1, 79)],
    [(0, 2, 77), (2, 1, 74)],
    [(0, 1, 76), (1, 1, 71), (2, 1, 68)],
    [(0, 2, 69), (2, 1, 71)],
    [(0, 1, 72), (1, 1, 74), (2, 1, 75)],
]

for bar in range(BARS):
    base = bar * 3
    chord = CHORDS[bar]
    low = ROOT[chord] if bar % 2 == 0 else FIFTH[chord]
    put(bass(low, BEAT * 0.8), base * BEAT, -0.2, 0.55)
    for beat in (1, 2):
        for m in VOICE[chord]:
            put(accordion(m, BEAT * 0.45, cents=(0.0, 5.0)),
                (base + beat) * BEAT, -0.1, 0.16)
    for beat, dur, m in MELODY[bar]:
        put(accordion(m, dur * BEAT * 0.92), (base + beat) * BEAT, 0.15,
            0.6)
    log("[%d/%d] compás %d" % (bar + 1, BARS, bar + 1))

loop_n = int(LOOP_SEC * SR)
for ch in (left, right):
    ch[:N - loop_n] += ch[loop_n:]
out = np.stack([left[:loop_n], right[:loop_n]], axis=1)
out /= np.max(np.abs(out))
out *= 0.85
pcm = (out * 32767).astype(np.int16)
with wave.open(sys.argv[1], "wb") as w:
    w.setnchannels(2)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes(pcm.tobytes())
log("Hecho: %.1f s" % LOOP_SEC)
