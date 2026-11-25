"""Composes and renders "Reng-e Shadi", an original Persian-style 6/8 dance: python3 persian_groove.py out.wav

Needs numpy. Melody, rhythm and every instrument sound are made here; nothing is sampled. The mode is
Homayun-Esfahan on D (like a harmonic minor), the pulse a cheerful reng of two dotted quarters a bar.
"""
import sys
import wave

import numpy as np

RATE = 48000
BPM = 120  # dotted quarters a minute
EIGHTH = 60 / BPM / 3
rng = np.random.default_rng(11)

# D E F G A Bb C# as semitones from D
SCALE = [0, 2, 3, 5, 7, 8, 11]


def freq(degree):
    """Scale step to hertz; step 0 is D4 and 7 is D5."""
    octave, step = divmod(degree, 7)
    return 293.66 * 2 ** (octave + SCALE[step] / 12)


def env(n, decay, attack=0.002):
    t = np.arange(n) / RATE
    return np.minimum(1, t / attack) * np.exp(-decay * t)


def pluck(f, seconds, bright, strings=1, spread=0.0):
    """Karplus-Strong string. Several slightly detuned strings give a santur's shimmer."""
    n = int(seconds * RATE)
    out = np.zeros(n)
    for k in range(strings):
        wanted = f * (1 + spread * (k - (strings - 1) / 2))
        # A ring of whole samples sounds at RATE / (size + 1/2); it is then resampled into tune.
        size = int(RATE / wanted)
        ratio = wanted * (size + 0.5) / RATE
        m = int(n * ratio) + 2
        ring = rng.uniform(-1, 1, size)
        ring = bright * ring + (1 - bright) * np.convolve(ring, np.ones(5) / 5, "same")
        y = np.zeros(m + size + 1)
        y[:size] = ring
        damp = 0.996 if f > 200 else 0.9985
        # One period at a time: each is the average of two neighbours in the period before.
        for start in range(size, m + 1, size):
            end = min(start + size, m + 1)
            prev = y[start - size : end - size]
            before = y[start - size - 1 : end - size - 1] if start > size else np.concatenate(([0], y[: end - size - 1]))
            y[start:end] = damp * 0.5 * (prev + before)
        out += np.interp(np.arange(n) * ratio, np.arange(len(y)), y)
    return out / strings * np.minimum(1, (n - np.arange(n)) / (0.02 * RATE))


def santur(f, seconds):
    body = pluck(f, seconds, 0.9, strings=3, spread=0.0022)
    hit = rng.normal(0, 1, int(0.012 * RATE)) * env(int(0.012 * RATE), 300)
    body[: len(hit)] += 0.25 * hit
    return body


def tom():
    n = int(0.45 * RATE)
    t = np.arange(n) / RATE
    f = 78 + 46 * np.exp(-t * 30)
    return np.sin(2 * np.pi * np.cumsum(f) / RATE) * env(n, 11) + 0.25 * np.sin(2 * np.pi * 2.1 * np.cumsum(f) / RATE) * env(n, 26)


def bak(gain=1.0):
    n = int(0.12 * RATE)
    t = np.arange(n) / RATE
    ring = sum(a * np.sin(2 * np.pi * f * t) for f, a in [(410, 0.8), (690, 0.6), (1180, 0.4), (1890, 0.25)])
    return gain * (ring * env(n, 55) + 0.5 * rng.normal(0, 1, n) * env(n, 130))


def daf():
    n = int(0.5 * RATE)
    t = np.arange(n) / RATE
    skin = np.sin(2 * np.pi * (70 + 18 * np.exp(-t * 20)) * t) * env(n, 8)
    return skin + jingle(0.35, 0.35)


def jingle(gain, seconds=0.16):
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    noise = np.diff(rng.normal(0, 1, n + 1))
    ring = sum(np.sin(2 * np.pi * f * t + f) for f in (5200, 6730, 8120, 9410)) / 4
    out = gain * (0.35 * noise + 0.5 * ring) * env(n, 22, 0.004)
    return np.pad(out, (0, int(0.5 * RATE) - n)) if seconds > 0.3 else out


def clap():
    n = int(0.2 * RATE)
    out = np.zeros(n)
    for d in (0, 0.011, 0.023):
        k = int(d * RATE)
        m = n - k
        out[k:] += rng.normal(0, 1, m) * env(m, 60 if d < 0.02 else 24)
    smooth = np.convolve(out, np.ones(6) / 6, "same")
    return out - smooth


# One bar is six eighths. Melody lines: (step, eighths); None rests; long notes are played as tremolo.
A = [
    [(0, 1), (2, 1), (4, 1), (4, 2), (5, 1)],
    [(4, 1), (3, 1), (2, 1), (3, 3)],
    [(1, 1), (3, 1), (5, 1), (4, 2), (3, 1)],
    [(2, 1), (3, 1), (1, 1), (2, 3)],
    [(0, 1), (2, 1), (4, 1), (7, 2), (6, 1)],
    [(7, 1), (6, 1), (5, 1), (4, 3)],
    [(5, 1), (4, 1), (3, 1), (2, 1), (1, 1), (6 - 7, 1)],
    [(0, 3), (0, 1), (None, 2)],
]
B = [
    [(7, 2), (8, 1), (9, 2), (8, 1)],
    [(7, 1), (6, 1), (7, 1), (4, 3)],
    [(5, 2), (6, 1), (7, 2), (6, 1)],
    [(5, 1), (4, 1), (3, 1), (4, 3)],
    [(7, 1), (9, 1), (11, 1), (11, 2), (10, 1)],
    [(9, 1), (8, 1), (7, 1), (8, 3)],
    [(7, 1), (6, 1), (5, 1), (4, 1), (3, 1), (1, 1)],
    [(0, 3), (0, 1), (None, 2)],
]
C = [
    [(4, 1), (4, 1), (4, 1), (5, 1), (4, 1), (3, 1)],
    [(4, 3), (None, 3)],
    [(3, 1), (3, 1), (3, 1), (4, 1), (3, 1), (2, 1)],
    [(3, 3), (None, 3)],
    [(2, 1), (2, 1), (2, 1), (3, 1), (2, 1), (1, 1)],
    [(2, 1), (4, 1), (7, 1), (9, 3)],
    [(8, 1), (7, 1), (6, 1), (5, 1), (4, 1), (3, 1)],
    [(4, 1), (1, 1), (6 - 7, 1), (0, 2), (None, 1)],
]
BASS = {"A": [0, 3, 1, 0, 0, 4, 3, 0], "B": [0, 4, 3, 4, 0, 1, 4, 0], "C": [4, 4, 3, 3, 2, 0, 4, 0]}
PARTS = {"A": A, "B": B, "C": C}
FORM = ["drums", "A", "A", "B", "A", "C", "B", "A", "B+", "A+"]


class Song:
    def __init__(self, seconds):
        self.dry = np.zeros((int(seconds * RATE) + RATE * 2, 2))
        self.wet = np.zeros_like(self.dry)

    def add(self, when, sound, gain, pan=0.0, room=0.2):
        # A little looseness, as hands have.
        i = max(0, int((when + rng.normal(0, 0.003)) * RATE))
        sound = sound[: len(self.dry) - i] * gain
        stereo = np.outer(sound, [np.sqrt((1 - pan) / 2), np.sqrt((1 + pan) / 2)])
        self.dry[i : i + len(sound)] += stereo
        self.wet[i : i + len(sound)] += stereo * room


def drums(song, start, level, fill):
    e = lambda k: start + k * EIGHTH
    song.add(e(0), tom(), 0.62 * level, -0.05)
    song.add(e(2), bak(), 0.20 * level, 0.15)
    song.add(e(3), tom(), 0.46 * level, -0.05)
    song.add(e(4), bak(0.7), 0.16 * level, 0.15)
    song.add(e(5), bak(), 0.22 * level, 0.15)
    song.add(e(0), daf(), 0.30 * level, 0.25)
    for k in range(6):
        song.add(e(k), jingle(1.0), (0.13 if k % 3 == 0 else 0.075) * level, 0.35)
    if level > 0.9:
        song.add(e(3), clap(), 0.13, -0.3, 0.35)
    if fill:
        # Riz: a finger roll that leads into the next part.
        for k in range(12):
            song.add(e(3) + k * EIGHTH / 4, bak(0.5), 0.05 + 0.014 * k, 0.15)


def melody(song, start, bar, octave, gain, pan):
    when = start
    for step, length in bar:
        seconds = length * EIGHTH
        if step is not None:
            f = freq(step + octave * 7)
            if length >= 3:
                strokes = length * 4
                for k in range(strokes):
                    shape = 0.65 + 0.35 * np.sin(np.pi * k / strokes)
                    song.add(when + k * EIGHTH / 4, santur(f, 0.5), gain * 0.62 * shape, pan, 0.4)
            else:
                song.add(when, santur(f, 0.9), gain, pan, 0.4)
                if length == 2:
                    song.add(when + EIGHTH, santur(f, 0.6), gain * 0.45, pan, 0.4)
        when += seconds


def reverb(x):
    n = int(1.1 * RATE)
    tail = rng.normal(0, 1, (n, 2)) * np.exp(-5.5 * np.arange(n) / RATE)[:, None]
    tail[: int(0.012 * RATE)] = 0
    size = 1 << int(np.ceil(np.log2(len(x) + n)))
    out = np.fft.irfft(np.fft.rfft(x, size, axis=0) * np.fft.rfft(tail, size, axis=0), size, axis=0)[: len(x)]
    return out / np.sqrt(n) * 2.2


def main(path):
    bar = 6 * EIGHTH
    bars = 4 + 8 * (len(FORM) - 1)
    song = Song(bars * bar)
    at = 0
    for name in FORM:
        if name == "drums":
            for i in range(4):
                drums(song, at * bar, 0.75, i == 3)
                at += 1
            continue
        key, full = name[0], name.endswith("+") or name == "C"
        for i, line in enumerate(PARTS[key]):
            start = at * bar
            drums(song, start, 1.0 if full or key == "B" else 0.85, i == 7)
            melody(song, start, line, 0, 0.30, -0.15)
            if full:
                melody(song, start, line, 1, 0.13, 0.35)
            root = freq(BASS[key][i] - 14)
            song.add(start, pluck(root, 0.7, 0.25), 0.50, 0, 0.08)
            song.add(start + 3 * EIGHTH, pluck(root, 0.5, 0.25), 0.38, 0, 0.08)
            song.add(start + 5 * EIGHTH, pluck(root * 1.4983, 0.3, 0.25), 0.22, 0, 0.08)
            at += 1
    mix = song.dry + reverb(song.wet)
    mix = np.tanh(mix / np.abs(mix).max() * 1.5) * 0.85
    end = int(bars * bar * RATE)
    # The tail is folded onto the start, so that the loop has no hole.
    mix[: len(mix) - end] += mix[end:]
    mix = np.clip(mix[:end], -1, 1)
    with wave.open(path, "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes((mix * 32767).astype("<i2").tobytes())
    print(f"{bars} bars, {end / RATE:.1f} s, peak {np.abs(mix).max():.2f}")


if __name__ == "__main__":
    main(sys.argv[1])
