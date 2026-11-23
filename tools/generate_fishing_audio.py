#!/usr/bin/env python3
"""Synthesize the original fishing cues as mono PCM assets using the standard library."""

from math import exp, pi, sin, tau
from pathlib import Path
from random import Random
from struct import pack
import wave


ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets"
RATE = 44100


def mix(track, start, duration, voice):
    first = round(start * RATE)
    length = min(round(duration * RATE), len(track) - first)
    for i in range(length):
        track[first + i] += voice(i / RATE)


def noise(length, rng, low_hz, high_hz):
    """Two one-pole filters isolate the useful part of the noise spectrum."""
    low_step = 1 - exp(-tau * low_hz / RATE)
    high_step = 1 - exp(-tau * high_hz / RATE)
    low = high = 0.0
    for _ in range(length):
        sample = rng.uniform(-1, 1)
        high += high_step * (sample - high)
        low += low_step * (high - low)
        yield high - low


def ratchet(track, start, strength, frequency):
    """A short impulse with two resonances from the spool and its housing."""
    def tooth(t):
        return strength * exp(-t * 690) * (
            sin(tau * frequency * t) + .4 * sin(tau * frequency * 2.31 * t)
        )

    mix(track, start, .009, tooth)


def hook_zip():
    track = [0.0] * round(.105 * RATE)
    rng = Random(17)
    for i, grit in enumerate(noise(len(track), rng, 540, 3600)):
        t = i / RATE
        track[i] = grit * .50 * min(1, t / .009) * exp(-((t - .034) / .024) ** 2)

    ratchet(track, .002, .24, 740)
    start = .010
    # The line abruptly tightens, then the scrape stops.
    for tooth in range(10):
        strength = (.06 + .12 * sin(pi * (tooth + 1) / 11)) * rng.uniform(.7, 1.15)
        ratchet(track, start, strength, 1020 + tooth * 62 + rng.uniform(-140, 140))
        start += (.008 - tooth * .0005) * rng.uniform(.86, 1.12)
    return track


def cast_reel():
    duration = .25
    track = [0.0] * round(duration * RATE)
    rng = Random(63)
    drag = noise(len(track), rng, 260, 3200)
    air = noise(len(track), rng, 115, 1250)
    for i, (friction, whoosh) in enumerate(zip(drag, air)):
        t = i / RATE
        spin = min(1, t / .014) * (1 - t / duration) ** 2
        throw = min(1, t / .018) * exp(-t * 21)
        track[i] = .34 * spin * friction + .65 * throw * whoosh

    ratchet(track, .003, .30, 620)
    start = .011
    while start < .19:
        speed = (1 - start / duration) ** 1.6
        strength = (.024 + .15 * speed) * rng.uniform(.65, 1.10)
        ratchet(track, start, strength, 1260 + 810 * speed + rng.uniform(-180, 180))
        start += rng.uniform(.86, 1.14) / (38 + 118 * speed)
    return track


def progress_splash():
    duration = .223
    track = [0.0] * round(duration * RATE)
    rng = Random(84)
    body = noise(len(track), rng, 180, 1870)
    spray = noise(len(track), rng, 950, 6700)
    for i, (water, fizz) in enumerate(zip(body, spray)):
        t = i / RATE
        impact = (1 - exp(-t * 480)) * exp(-t * 32)
        foam = (1 - exp(-t * 85)) * exp(-t * 25)
        track[i] = 1.12 * water * impact + .68 * fizz * foam

    def plop(t):
        phase = tau * (126 * t + 135 * (1 - exp(-t * 58)) / 58)
        return .30 * sin(phase) * min(1, t * 520) * exp(-t * 48)

    mix(track, 0, .10, plop)
    for start, pitch, strength in ((.024, 550, .15), (.043, 790, .11),
                                    (.066, 495, .13), (.097, 990, .07), (.127, 675, .04)):
        def droplet(t):
            phase = tau * pitch * (t + 9 * t * t)
            return strength * sin(phase) * min(1, t * 640) * exp(-t * 150)

        mix(track, start, .046, droplet)
    return track


def fish_thrash():
    track = [0.0] * round(.205 * RATE)
    rng = Random(321)
    water = noise(len(track), rng, 165, 2300)
    spray = noise(len(track), rng, 900, 5400)
    for i, (slosh, drops) in enumerate(zip(water, spray)):
        t = i / RATE
        impact = (1 - exp(-t * 340)) * exp(-t * 34)
        after = max(0, t - .054)
        wake = (1 - exp(-after * 120)) * exp(-after * 38)
        track[i] = slosh * (1.15 * impact + .62 * wake) + drops * .52 * impact

    def plop(t):
        phase = tau * (110 * t + 120 * (1 - exp(-t * 64)) / 64)
        return .18 * sin(phase) * min(1, t * 340) * exp(-t * 53)

    mix(track, 0, .085, plop)
    return track


def catch_success():
    track = [0.0] * round(.31 * RATE)

    def note(t):
        phase = tau * 440 * t
        tone = sin(phase) * exp(-t * 14)
        overtone = .25 * sin(2 * phase) * exp(-t * 30)
        return (1 - exp(-t * 380)) * (tone + overtone)

    # A single pluck after the initial splash transient.
    mix(track, .032, .278, note)
    return track


def shark_crunch():
    track = [0.0] * round(.41 * RATE)
    rng = Random(418)
    wood = noise(len(track), rng, 105, 1580)
    splinters = noise(len(track), rng, 750, 6200)
    cracks = ((.004, 1.0), (.014, .93), (.031, .81), (.057, .71), (.089, .46), (.123, .32))
    for i, (body, grit) in enumerate(zip(wood, splinters)):
        t = i / RATE
        compression = min(1, t * 220) * exp(-t * 13)
        fracture = 0.0
        for start, strength in cracks:
            if t >= start:
                age = t - start
                fracture += strength * min(1, age * 1700) * exp(-age * 155)
        track[i] = body * (1.02 * compression + .72 * fracture) + grit * 1.35 * fracture

    def hull(t):
        phase = tau * (47 * t + 46 * (1 - exp(-t * 23)) / 23)
        strike = .62 * sin(phase) * exp(-t * 22)
        timber = .25 * sin(phase * 2.68) * exp(-t * 31)
        return min(1, t * 270) * (strike + timber)

    mix(track, 0, .33, hull)
    return track


def bail_scoop():
    track = [0.0] * round(.31 * RATE)
    rng = Random(504)
    body = noise(len(track), rng, 120, 2100)
    spray = noise(len(track), rng, 740, 4800)
    for i, (water, drops) in enumerate(zip(body, spray)):
        t = i / RATE
        dip = exp(-((t - .078) / .035) ** 2)
        lift = exp(-((t - .17) / .055) ** 2)
        track[i] = min(1, t * 240) * (water * (dip + .5 * lift) + drops * .46 * dip)

    def gulp(t):
        phase = tau * (144 * t + 720 * t * t)
        return .32 * sin(phase) * min(1, t * 360) * exp(-t * 48)

    mix(track, .063, .10, gulp)
    return track


def bail_pour():
    track = [0.0] * round(.47 * RATE)
    rng = Random(973)
    water = noise(len(track), rng, 160, 2750)
    spray = noise(len(track), rng, 900, 6200)
    for i, (stream, droplets) in enumerate(zip(water, spray)):
        t = i / RATE
        cascade = (1 - exp(-t * 115)) * exp(-t * 9)
        churn = .76 + .24 * sin(tau * (18 * t + 25 * t * t))
        scatter = exp(-((t - .19) / .064) ** 2)
        track[i] = stream * cascade * churn + droplets * (.37 * cascade + .24 * scatter)

    def splash(t):
        phase = tau * (103 * t + 118 * (1 - exp(-t * 42)) / 42)
        return .22 * sin(phase) * min(1, t * 470) * exp(-t * 35)

    mix(track, .03, .16, splash)
    return track


def save_sound(destination, samples, peak):
    scale = peak * 32767 / max(map(abs, samples))
    pcm = [round(sample * scale * min(1, (len(samples) - 1 - i) / (.018 * RATE)))
           for i, sample in enumerate(samples)]
    with wave.open(str(destination), "wb") as sound:
        sound.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
        sound.writeframes(pack(f"<{len(pcm)}h", *pcm))


def generate(destination=ASSETS):
    save_sound(destination / "bite.wav", hook_zip(), .38)
    save_sound(destination / "cast-reel.wav", cast_reel(), .42)
    save_sound(destination / "fishing-splash.wav", progress_splash(), .55)
    save_sound(destination / "fish-thrash.wav", fish_thrash(), .34)
    save_sound(destination / "catch.wav", catch_success(), .44)
    save_sound(destination / "shark-crunch.wav", shark_crunch(), .91)
    save_sound(destination / "bail-scoop.wav", bail_scoop(), .43)
    save_sound(destination / "bail-pour.wav", bail_pour(), .59)


if __name__ == "__main__":
    generate()
