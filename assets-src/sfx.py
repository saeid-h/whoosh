"""Builds Whoosh's sound effects from scratch: python3 assets-src/sfx.py

Standard library only. Fixed random seed, so the result is reproducible.
"""
import math
import random
import struct
import wave
from pathlib import Path

RATE = 44100
OUT = Path(__file__).parent.parent / "core/audio/src/main/assets/sfx"
rng = random.Random(5)


def silence(seconds):
    return [0.0] * int(RATE * seconds)


def mix(*parts):
    out = [0.0] * max(len(p) for p in parts)
    for part in parts:
        for i, v in enumerate(part):
            out[i] += v
    return out


def at(seconds, part):
    return silence(seconds) + part


def tone(seconds, start, end, decay, gain=1.0, wobble=0.0, overtones=(1.0,)):
    out, phase = [], 0.0
    n = int(RATE * seconds)
    for i in range(n):
        t = i / n
        f = start * (end / start) ** t * (1 + wobble * math.sin(i / RATE * 60))
        phase += 2 * math.pi * f / RATE
        v = sum(a * math.sin(phase * (k + 1)) for k, a in enumerate(overtones))
        attack = min(1.0, i / (RATE * 0.004))
        out.append(v * gain * attack * math.exp(-decay * i / RATE))
    return out


def noise(seconds, low, high, decay, gain=1.0, rise=0.003):
    """Noise whose brightness glides from low to high (0..1), by a changing one-pole filter."""
    out, y = [], 0.0
    n = int(RATE * seconds)
    for i in range(n):
        k = low + (high - low) * i / n
        y += k * (rng.uniform(-1, 1) - y)
        attack = min(1.0, i / (RATE * rise))
        out.append(y * gain * attack * math.exp(-decay * i / RATE))
    return out


def arpeggio(notes, step, length, gain=0.4):
    parts = [at(i * step, tone(length, f, f, 7, gain, overtones=(1, 0.35, 0.15))) for i, f in enumerate(notes)]
    return mix(*parts)


def rough(part, rate, depth):
    """A growl: the loudness flutters."""
    return [v * (1 - depth * (0.5 + 0.5 * math.sin(2 * math.pi * rate * i / RATE))) for i, v in enumerate(part)]


def soft(part, seconds):
    """A slow start and end, like breath."""
    n = int(RATE * seconds)
    return [v * min(1.0, i / n, (len(part) - i) / n) for i, v in enumerate(part)]


SOUNDS = {
    "swish": noise(0.22, 0.10, 0.55, 16, 0.8, rise=0.05),
    "splat": mix(noise(0.28, 0.55, 0.05, 15, 1.1), tone(0.22, 320, 70, 16, 0.8), at(0.05, noise(0.18, 0.3, 0.1, 22, 0.6))),
    "combo": mix(arpeggio([659, 880, 1109], 0.055, 0.3, 0.34), noise(0.15, 0.6, 0.1, 25, 0.5)),
    "ink": tone(0.55, 150, 90, 3.5, 0.7, wobble=0.35, overtones=(1, 0.6, 0.4, 0.25)),
    "super": arpeggio([523, 659, 784, 1047, 1319], 0.06, 0.45, 0.28),
    "thud": mix(tone(0.3, 190, 55, 12, 1.0), noise(0.12, 0.4, 0.05, 30, 0.8)),
    "kasplash": mix(noise(1.1, 0.7, 0.04, 3.4, 1.3), tone(0.7, 240, 40, 6, 1.0), at(0.12, noise(0.8, 0.4, 0.1, 5, 0.8))),
    "tick": tone(0.14, 740, 740, 24, 0.5, overtones=(1, 0.3)),
    "go": tone(0.5, 1109, 1109, 6, 0.5, overtones=(1, 0.5, 0.2)),
    "choose": mix(tone(0.1, 620, 620, 22, 0.4), at(0.07, tone(0.25, 930, 930, 12, 0.45, overtones=(1, 0.3)))),
    "star": mix(tone(0.6, 1319, 1319, 6, 0.4, overtones=(1, 0.2, 0.3)), at(0.05, tone(0.5, 1976, 1976, 7, 0.25))),
    "drum": mix(tone(0.28, 210, 105, 14, 1.0, overtones=(1, 0.35)), noise(0.06, 0.5, 0.1, 60, 0.5)),
    "cymbal": mix(noise(0.6, 0.95, 0.9, 7, 0.9), *[tone(0.5, f, f, 8, 0.10) for f in (3120, 4370, 5210, 6890)]),
    "boom": mix(tone(0.9, 120, 34, 4.5, 1.2), noise(0.5, 0.5, 0.03, 8, 1.0), noise(0.8, 0.95, 0.8, 5, 0.4)),
    "miss": tone(0.25, 260, 190, 14, 0.25),
    # Each hero's call. Short, because every swing makes one.
    "lion": rough(mix(tone(0.42, 170, 95, 5, 0.9, overtones=(1, 0.8, 0.6, 0.45, 0.3)), noise(0.4, 0.12, 0.05, 7, 0.8, rise=0.04)), 31, 0.7),
    "owl": soft(tone(0.34, 390, 330, 4, 0.9, overtones=(1, 0.12)), 0.06),
    "robot": mix(*[at(i * 0.06, tone(0.07, f, f, 10, 0.5, overtones=(1, 0, 0.33, 0, 0.2))) for i, f in enumerate((660, 990, 825))]),
    "triceratops": soft(tone(0.4, 88, 165, 4, 0.9, wobble=0.04, overtones=(1, 0.7, 0.5, 0.2)), 0.04),
    # Boxing: a balloon popping, and a soft rubbery bounce.
    "pop": mix(noise(0.09, 0.95, 0.5, 45, 1.2, rise=0.001), tone(0.08, 900, 300, 40, 0.5)),
    "boing": tone(0.4, 140, 330, 6, 0.8, wobble=0.06, overtones=(1, 0.4, 0.15)),
}


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, samples in SOUNDS.items():
        top = max(abs(v) for v in samples)
        # Soft clipping keeps loud sounds round instead of harsh.
        shaped = [math.tanh(1.4 * v / top) / math.tanh(1.4) * 0.85 for v in samples]
        with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(b"".join(struct.pack("<h", int(v * 32767)) for v in shaped))


if __name__ == "__main__":
    main()
