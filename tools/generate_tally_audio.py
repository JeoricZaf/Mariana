"""Generate only the original end-of-day tally sounds; standard library, no runtime dependency."""
from pathlib import Path
import math
import random
import struct
import wave

DEST = Path(__file__).resolve().parents[1] / "src/main/resources/assets"
RATE = 22050


def generate():
    for name, duration in (("tally-tick", .045), ("tally-complete", .38)):
        rng = random.Random(713)
        samples = []
        for i in range(int(RATE * duration)):
            t = i / RATE
            if name == "tally-tick":
                # Soft timber tap with a little pencil-like texture.
                value = (.30 * math.sin(2 * math.pi * 720 * t)
                         + .12 * math.sin(2 * math.pi * 1180 * t)
                         + .08 * rng.uniform(-1, 1)) * math.exp(-t * 110)
            else:
                value = 0
                for start, hz in ((0, 523.25), (.07, 659.25), (.14, 783.99)):
                    age = t - start
                    if age >= 0:
                        value += .18 * math.sin(2 * math.pi * hz * age) * math.exp(-age * 14)
            value *= min(1, t * 1600) * min(1, (duration - t) * 100)
            samples.append(round(max(-1, min(1, value)) * 32767))
        with wave.open(str(DEST / (name + ".wav")), "wb") as sound:
            sound.setnchannels(1)
            sound.setsampwidth(2)
            sound.setframerate(RATE)
            sound.writeframes(struct.pack("<" + "h" * len(samples), *samples))


if __name__ == "__main__":
    generate()
