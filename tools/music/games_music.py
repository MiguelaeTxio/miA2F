"""
Generates app/src/main/res/raw/games_music.ogg (S6, H11):
  python3 tools/music/games_music.py music.wav
  ffmpeg -i music.wav -c:a libvorbis -q:a 4 games_music.ogg

Original sneaky cool-jazz loop for the miA2F games, synthesised from
scratch (no samples, no third-party material).
---
Bucle original de jazz «sigiloso» para los juegos de miA2F, sintetizado
desde cero (sin muestras ni material de terceros).
"""
import sys
import wave

import numpy as np

SR = 44100
BPM = 116
BEAT = 60.0 / BPM
BARS = 16
LOOP_BEATS = BARS * 4
LOOP_SEC = LOOP_BEATS * BEAT
TAIL = 3.0
rng = np.random.default_rng(7)

LOG = open(sys.argv[2] if len(sys.argv) > 2 else "/tmp/sneak.log", "a")


def log(msg):
    print(msg, flush=True)
    LOG.write(msg + "\n")
    LOG.flush()


def swing(beat):
    whole = np.floor(beat)
    frac = beat - whole
    if abs(frac - 0.5) < 1e-6:
        return whole + 2.0 / 3.0
    return beat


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


def bass_note(midi, dur):
    f = hz(midi)
    n = int((dur + 0.4) * SR)
    t = np.arange(n) / SR
    sig = np.zeros(n)
    for k, a in enumerate([1.0, 0.55, 0.28, 0.15, 0.08, 0.04], 1):
        sig += a * np.sin(2 * np.pi * f * k * t) * np.exp(-t * (2.2 + k))
    env = np.minimum(t / 0.006, 1.0)
    release = np.clip((dur + 0.35 - t) / 0.35, 0, 1)
    return sig * env * release


def sax_note(midi, dur):
    f = hz(midi)
    n = int((dur + 0.12) * SR)
    t = np.arange(n) / SR
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5.2 * t) * np.clip(
        (t - 0.12) / 0.15, 0, 1)
    phase = 2 * np.pi * f * np.cumsum(vib) / SR
    bright = 0.55 + 0.45 * np.exp(-t * 6)
    sig = np.zeros(n)
    for k in range(1, 14):
        amp = (1.0 / k) * bright ** (k - 1)
        if k % 2 == 0:
            amp *= 0.6
        sig += amp * np.sin(k * phase)
    breath = rng.normal(0, 1, n)
    breath = np.convolve(breath, np.ones(12) / 12, "same") * 0.03
    env = np.minimum(t / 0.025, 1.0) * np.clip((dur + 0.1 - t) / 0.1, 0, 1)
    return (sig + breath) * env * 0.35


def piano_chord(midis, dur):
    n = int((dur + 0.5) * SR)
    t = np.arange(n) / SR
    sig = np.zeros(n)
    for m in midis:
        f = hz(m)
        sig += np.sin(2 * np.pi * f * t) * np.exp(-t * 3.0)
        sig += 0.3 * np.sin(2 * np.pi * 2 * f * t) * np.exp(-t * 6.0)
    trem = 1 + 0.15 * np.sin(2 * np.pi * 4.5 * t)
    env = np.minimum(t / 0.004, 1.0) * np.clip((dur + 0.3 - t) / 0.3, 0, 1)
    return sig * trem * env / len(midis)


def noise_hit(dur, lo, hi, decay):
    n = int(dur * SR)
    t = np.arange(n) / SR
    spec = np.fft.rfft(rng.normal(0, 1, n))
    freqs = np.fft.rfftfreq(n, 1 / SR)
    spec[(freqs < lo) | (freqs > hi)] = 0
    sig = np.fft.irfft(spec, n)
    sig /= np.max(np.abs(sig)) + 1e-9
    return sig * np.exp(-t / decay)


def kick():
    n = int(0.25 * SR)
    t = np.arange(n) / SR
    f = 50 + 40 * np.exp(-t * 30)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 14)


CHORDS = ["Em7", "Em7", "Am7", "Em7", "C7", "B7", "Em7", "B7",
          "Am7", "Am7", "Em7", "Em7", "F7", "B7", "Em7", "B7"]
ROOT = {"Em7": 40, "Am7": 45, "C7": 48, "B7": 47, "F7": 41}
VOICE = {"Em7": [55, 59, 62, 66], "Am7": [55, 60, 64, 67],
         "C7": [52, 55, 58, 62], "B7": [57, 61, 63, 66],
         "F7": [57, 60, 63, 67]}
QUAL = {"Em7": [0, 3, 7, 10], "Am7": [0, 3, 7, 10], "C7": [0, 4, 7, 10],
        "B7": [0, 4, 7, 10], "F7": [0, 4, 7, 10]}

MELODY = [
    [(1.5, .4, 64), (2, .4, 67), (2.5, .4, 69), (3, 1, 70)],
    [(0, 1.5, 71), (2.5, .4, 69), (3, .4, 67), (3.5, .4, 64)],
    [(1, .4, 72), (1.5, .4, 69), (2, 1.5, 64)],
    [(1.5, .4, 62), (2, .4, 63), (2.5, 1.3, 64)],
    [(0.5, .4, 70), (1, .4, 67), (1.5, .4, 64), (2, 1.5, 72)],
    [(0, .45, 75), (0.5, .45, 74), (1, 1, 71), (2.5, .4, 69), (3, .4, 66)],
    [(0, 2, 67), (2.5, .4, 64), (3, .4, 62)],
    [(0, .4, 63), (0.5, 2, 71)],
    [(0, .4, 76), (0.5, .4, 74), (1, .4, 72), (1.5, 1.5, 69)],
    [(1.5, .4, 72), (2, .4, 74), (2.5, 1, 76)],
    [(0, .4, 79), (0.5, .4, 78), (1, 1.5, 76), (3, .4, 71)],
    [(0, 1.5, 74), (2.5, .4, 71), (3, .4, 70)],
    [(0, .4, 69), (0.5, .4, 72), (1, 1.5, 75)],
    [(0, .4, 75), (0.5, .4, 71), (1, .4, 69), (1.5, 1.5, 66)],
    [(1, .4, 67), (1.5, .4, 66), (2, 1.8, 64)],
    [(2, .4, 63), (2.5, .4, 66), (3, .4, 69)],
]


def walking(bar):
    chord = CHORDS[bar]
    nxt = CHORDS[(bar + 1) % BARS]
    r = ROOT[chord]
    q = QUAL[chord]
    target = ROOT[nxt]
    approach = target - 1 if bar % 2 == 0 else target + 1
    return [r, r + q[1], r + q[2], approach]


total = BARS
for bar in range(BARS):
    base = bar * 4
    for i, m in enumerate(walking(bar)):
        put(bass_note(m, BEAT * 0.9), (base + i) * BEAT, -0.15, 0.9)
    for beat, dur, m in MELODY[bar]:
        put(sax_note(m, dur * BEAT), swing(base + beat) * BEAT, 0.2, 0.55)
    for beat in (1.5, 3.5) if bar % 2 == 0 else (1.5, 2.5):
        put(piano_chord(VOICE[CHORDS[bar]], BEAT * 0.35),
            swing(base + beat) * BEAT, 0.35, 0.22)
    for beat in (0, 1, 1.5, 2, 3, 3.5):
        accent = 0.7 if beat in (1, 3) else 0.45
        put(noise_hit(0.25, 5500, 11000, 0.07), swing(base + beat) * BEAT,
            -0.4, 0.07 * accent / 0.7)
    for beat in (1, 3):
        put(noise_hit(0.2, 400, 4000, 0.06), (base + beat) * BEAT, 0.1,
            0.05)
    for beat in (0, 2):
        put(kick(), (base + beat) * BEAT, 0.0, 0.25)
    log("[%d/%d] compás %d" % (bar + 1, total, bar + 1))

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
