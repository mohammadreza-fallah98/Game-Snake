"""Synthesizes every sound of the game into app/src/main/res/raw. Original material, standard library only.

Usage:  python tools/audio/make_sounds.py [output_dir]
"""

import math
import pathlib
import random
import struct
import sys
import wave

RATE = 22050
OUTPUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res/raw")
random.seed(5)


def buffer(seconds):
    return [0.0] * round(seconds * RATE)


def pitch(note):
    """Frequency of a MIDI note number."""
    return 440.0 * 2 ** ((note - 69) / 12)


def sine(p):
    return math.sin(2 * math.pi * p)


def triangle(p):
    return 2 * abs(2 * (p % 1) - 1) - 1


def warm(p):
    return (sine(p) + 0.28 * sine(2 * p) + 0.10 * sine(3 * p)) / 1.38


def bell(p):
    return (sine(p) + 0.35 * sine(2.76 * p)) / 1.35


def tone(out, start, seconds, freq, volume, shape=sine, attack=0.005, decay=None, release=0.02, end_freq=None,
         wrap=False):
    """Adds one note. With wrap, a tail past the end continues at the beginning (seamless loop)."""
    count = round(seconds * RATE)
    first = round(start * RATE)
    phase = 0.0
    for i in range(count):
        t = i / RATE
        phase += (freq if end_freq is None else freq * (end_freq / freq) ** (i / count)) / RATE
        envelope = min(1.0, t / attack) * min(1.0, (seconds - t) / release)
        if decay:
            envelope *= math.exp(-t / decay)
        index = first + i
        if wrap:
            index %= len(out)
        elif index >= len(out):
            break
        out[index] += shape(phase) * envelope * volume


def noise(out, start, seconds, volume, decay, smooth=0.0, wrap=False):
    """Noise burst; smooth between 0 (bright hiss) and 1 (dull rumble)."""
    first = round(start * RATE)
    held = 0.0
    previous = 0.0
    for i in range(round(seconds * RATE)):
        t = i / RATE
        value = random.uniform(-1, 1)
        if smooth > 0:
            held += (1 - smooth) * (value - held)
            value = held * (1 + 2 * smooth)
        else:
            value, previous = (value - previous) / 2, value
        index = first + i
        if wrap:
            index %= len(out)
        elif index >= len(out):
            break
        out[index] += value * volume * math.exp(-t / decay) * min(1.0, (seconds - t) / 0.01)


def save(name, samples, peak):
    loudest = max(abs(s) for s in samples)
    scale = peak * 32767 / loudest
    OUTPUT.mkdir(parents=True, exist_ok=True)
    with wave.open(str(OUTPUT / f"{name}.wav"), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(struct.pack(f"<{len(samples)}h", *(round(s * scale) for s in samples)))
    print(f"SOUND {name}: {len(samples) / RATE:.2f} s, {len(samples) * 2 // 1024} KiB")


def music():
    """Eight bars of A minor at 112 bpm that loop without a seam."""
    beat = 60 / 112
    bar = 4 * beat
    out = buffer(8 * bar)
    chords = [(57, 60, 64), (53, 57, 60), (60, 64, 67), (55, 59, 62),
              (57, 60, 64), (53, 57, 60), (50, 53, 57), (52, 56, 59)]
    for number, chord in enumerate(chords):
        start = number * bar
        for note in chord:
            tone(out, start, bar + 0.35, pitch(note), 0.055, warm, attack=0.35, release=0.4, wrap=True)
        for step in (0, 2, 3.5):
            tone(out, start + step * beat, 0.5, pitch(chord[0] - 24), 0.22, triangle, decay=0.28, wrap=True)
        climb = [chord[0], chord[1], chord[2], chord[0] + 12, chord[2], chord[1], chord[2], chord[0] + 12]
        for eighth, note in enumerate(climb):
            at = start + eighth * beat / 2
            tone(out, at, 0.3, pitch(note + 12), 0.085, triangle, decay=0.11, wrap=True)
            tone(out, at + 0.75 * beat, 0.3, pitch(note + 12), 0.028, triangle, decay=0.11, wrap=True)
        for quarter in range(4):
            if quarter % 2 == 0:
                tone(out, start + quarter * beat, 0.18, 120, 0.28, sine, decay=0.07, end_freq=42, wrap=True)
            noise(out, start + (quarter + 0.5) * beat, 0.07, 0.05, 0.02, wrap=True)
    melody = [(4, 0, 76, 1.5), (4, 1.5, 72, 0.5), (4, 2, 69, 2), (5, 0, 72, 1), (5, 1, 74, 1), (5, 2, 77, 2),
              (6, 0, 74, 1.5), (6, 1.5, 77, 0.5), (6, 2, 81, 2), (7, 0, 80, 1), (7, 1, 76, 1), (7, 2, 71, 2)]
    for number, offset, note, length in melody:
        tone(out, number * bar + offset * beat, length * beat + 0.3, pitch(note), 0.075, bell, decay=0.5, wrap=True)
    return out


def eat():
    out = buffer(0.22)
    noise(out, 0.0, 0.05, 0.35, 0.015, smooth=0.5)
    tone(out, 0.0, 0.09, pitch(69), 0.6, warm, decay=0.08, end_freq=pitch(76))
    tone(out, 0.075, 0.14, pitch(81), 0.6, warm, decay=0.06)
    return out


def golden():
    out = buffer(0.75)
    for i, note in enumerate((76, 80, 83, 88, 92)):
        tone(out, i * 0.07, 0.45, pitch(note), 0.4, bell, decay=0.18)
    return out


def bonus():
    """Calls attention to a golden apple that just appeared."""
    out = buffer(0.6)
    for i, note in enumerate((88, 83, 88)):
        tone(out, i * 0.11, 0.35, pitch(note), 0.4, bell, decay=0.12)
    return out


def crash():
    out = buffer(1.5)
    noise(out, 0.0, 0.3, 0.8, 0.08, smooth=0.85)
    tone(out, 0.0, 0.45, 190, 0.7, triangle, decay=0.2, end_freq=45)
    for start, note, length in ((0.38, 69, 0.22), (0.60, 65, 0.22), (0.82, 57, 0.65)):
        tone(out, start, length, pitch(note), 0.35, warm, attack=0.02, decay=0.4, release=0.1)
    return out


def magic():
    """Drinking a magic bottle: a rising shimmer."""
    out = buffer(0.7)
    tone(out, 0.0, 0.45, pitch(60), 0.35, sine, attack=0.02, release=0.1, end_freq=pitch(84))
    for i, note in enumerate((72, 76, 79, 84, 88)):
        tone(out, 0.12 + i * 0.06, 0.3, pitch(note), 0.3, bell, decay=0.12)
    return out


def hurt():
    out = buffer(0.4)
    noise(out, 0.0, 0.12, 0.55, 0.04, smooth=0.6)
    tone(out, 0.0, 0.3, 320, 0.7, triangle, decay=0.12, end_freq=110)
    return out


def boom():
    out = buffer(0.9)
    noise(out, 0.0, 0.7, 1.0, 0.18, smooth=0.9)
    noise(out, 0.0, 0.1, 0.6, 0.03, smooth=0.2)
    tone(out, 0.0, 0.7, 120, 0.9, sine, decay=0.25, end_freq=32)
    return out


def shield():
    out = buffer(0.6)
    tone(out, 0.0, 0.55, pitch(83), 0.5, bell, decay=0.14)
    tone(out, 0.0, 0.55, pitch(90), 0.3, bell, decay=0.20)
    noise(out, 0.0, 0.04, 0.4, 0.01)
    return out


def ghost():
    out = buffer(0.8)
    for detune in (0.0, 0.13):
        tone(out, 0.0, 0.75, pitch(62 + detune), 0.35, warm, attack=0.18, release=0.3, end_freq=pitch(79 + detune))
    noise(out, 0.05, 0.6, 0.12, 0.3, smooth=0.75)
    return out


def prize():
    out = buffer(0.45)
    tone(out, 0.0, 0.1, pitch(84), 0.55, warm, decay=0.09, end_freq=pitch(91))
    tone(out, 0.11, 0.3, pitch(96), 0.5, bell, decay=0.1)
    return out


def dash():
    out = buffer(0.3)
    noise(out, 0.0, 0.26, 0.45, 0.12, smooth=0.45)
    tone(out, 0.0, 0.2, 240, 0.45, warm, attack=0.02, end_freq=760)
    return out


def brake():
    out = buffer(0.28)
    noise(out, 0.0, 0.22, 0.5, 0.09)
    tone(out, 0.0, 0.22, 980, 0.3, triangle, decay=0.12, end_freq=430)
    return out


def hiss():
    """The rival snake shows up: a long hiss over two low warning notes."""
    out = buffer(1.0)
    noise(out, 0.0, 0.9, 0.8, 0.45)
    for start, note in ((0.05, 45), (0.4, 44)):
        tone(out, start, 0.3, pitch(note), 0.4, warm, attack=0.03, release=0.1)
    return out


def fanfare():
    out = buffer(1.6)
    for start, note, length in ((0.0, 72, 0.18), (0.16, 76, 0.18), (0.32, 79, 0.18), (0.50, 84, 0.9)):
        tone(out, start, length, pitch(note), 0.45, warm, decay=0.5, release=0.08)
        tone(out, start, length, pitch(note + 7), 0.18, bell, decay=0.3)
    return out


def tick():
    out = buffer(0.08)
    tone(out, 0.0, 0.07, pitch(93), 0.6, sine, decay=0.02)
    return out


def growl():
    out = buffer(0.8)
    noise(out, 0.0, 0.7, 0.35, 0.5, smooth=0.85)
    for i in range(9):
        tone(out, i * 0.07, 0.09, 95 - i * 3, 0.55, triangle, release=0.03)
    return out


def chomp():
    out = buffer(0.5)
    for start in (0.0, 0.17):
        noise(out, start, 0.09, 0.8, 0.025, smooth=0.55)
        tone(out, start, 0.11, 230, 0.6, triangle, decay=0.05, end_freq=90)
    return out


save("music", music(), 0.80)
save("eat", eat(), 0.85)
save("golden", golden(), 0.80)
save("bonus", bonus(), 0.70)
save("crash", crash(), 0.90)
save("magic", magic(), 0.80)
save("hurt", hurt(), 0.85)
save("boom", boom(), 0.95)
save("shield", shield(), 0.75)
save("ghost", ghost(), 0.70)
save("prize", prize(), 0.80)
save("dash", dash(), 0.75)
save("brake", brake(), 0.65)
save("hiss", hiss(), 0.85)
save("fanfare", fanfare(), 0.85)
save("tick", tick(), 0.60)
save("growl", growl(), 0.85)
save("chomp", chomp(), 0.90)
