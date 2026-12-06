#!/usr/bin/env python3
"""Synthesize the voice blips: short vowel-like syllables, one voice per speaker's gender and age.

Each voice gets VARIANTS samples, one per vowel colour, so long lines alternate instead of buzzing.
Names match VoiceBlips.Voice in the game: voice-<sound>-<1..3>.wav. Standard library only.
"""

from math import exp, pi, sin, tau, tanh
from pathlib import Path
from random import Random
from struct import pack
import wave


ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets"
RATE = 44100
# Adult male formants (Hz, bandwidth) for "a", "e" and "o".
VOWELS = (
    ((730, 90), (1090, 110), (2440, 160)),
    ((530, 70), (1840, 100), (2480, 160)),
    ((570, 80), (840, 90), (2410, 160)),
)
# Each variant also nudges the pitch so the three never sound like one sample.
VARIANT_PITCH = (1.0, 1.035, .975)

# sound: (pitch Hz, formant scale, length s, breath, rasp, radio)
VOICES = {
    "papa": (112, 1.00, .070, .05, .06, False),           # man, ~40s, low and warm
    "maria-young": (225, 1.15, .060, .05, 0, False),      # woman, ~30s
    "maria": (200, 1.12, .065, .08, .02, False),          # woman, ~50s
    "vincent-child": (330, 1.32, .045, .03, 0, False),    # small boy
    "vincent": (140, 1.03, .055, .04, 0, False),          # young man, ~22
    "carlo-child": (280, 1.25, .050, .04, 0, False),      # boy of 8
    "carlo": (125, 1.00, .060, .05, .02, False),          # man of 24
    "lina": (190, 1.10, .050, .14, .05, False),           # older woman, ~60
    "beto": (92, .95, .085, .08, .25, False),             # man, ~45, gruff
    "rosa": (210, 1.13, .060, .06, 0, False),             # woman, ~45
    "anchor": (210, 1.12, .055, .03, 0, True),            # woman on the television
    "reporter": (120, 1.00, .055, .03, 0, True),          # man on the television and radio
}


def formant_gain(frequency, formants, scale):
    gain = 0.0
    for centre, width in formants:
        centre *= scale
        width *= scale
        gain += 1 / (1 + ((frequency - centre) / width) ** 2)
    return gain


def radio_gain(frequency):
    """A small speaker: no lows, no highs."""
    low = 1 / (1 + (420 / frequency) ** 4)
    high = 1 / (1 + (frequency / 3200) ** 4)
    return low * high


def blip(pitch, scale, length, breath, rasp, radio, vowel, rng):
    count = round(length * RATE)
    harmonics = []
    for k in range(1, 60):
        frequency = k * pitch
        if frequency > 5200:
            break
        gain = formant_gain(frequency, vowel, scale) / k ** .55
        if radio:
            gain *= radio_gain(frequency)
        harmonics.append((k, gain, rng.uniform(0, tau)))

    track = []
    phase = 0.0
    hiss = 0.0
    for i in range(count):
        t = i / RATE
        # A syllable glides down a little and shivers with the speaker's breath.
        f0 = pitch * (1.02 - .07 * t / length) * (1 + .006 * sin(tau * 5.5 * t))
        phase += tau * f0 / RATE
        sample = sum(gain * sin(k * phase + offset) for k, gain, offset in harmonics)
        if rasp:
            sample *= 1 - rasp * (.5 + .5 * sin(phase / 2))
        hiss += .35 * (rng.uniform(-1, 1) - hiss)
        sample += breath * 2.2 * hiss * (1 - t / length)
        if radio:
            sample = tanh(1.6 * sample)
        attack = min(1, t / .006)
        release = (1 - t / length) ** 1.4
        track.append(sample * attack * release)
    return track


def save_sound(destination, samples, peak):
    scale = peak * 32767 / max(map(abs, samples))
    pcm = [round(sample * scale) for sample in samples]
    with wave.open(str(destination), "wb") as sound:
        sound.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
        sound.writeframes(pack(f"<{len(pcm)}h", *pcm))


def generate(destination=ASSETS):
    for index, (sound, (pitch, scale, length, breath, rasp, radio)) in enumerate(VOICES.items()):
        rng = Random(1000 + index)
        for variant, vowel in enumerate(VOWELS):
            samples = blip(pitch * VARIANT_PITCH[variant], scale, length, breath, rasp, radio, vowel, rng)
            save_sound(destination / f"voice-{sound}-{variant + 1}.wav", samples, .55)


if __name__ == "__main__":
    generate()
