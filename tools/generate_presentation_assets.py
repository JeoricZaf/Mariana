#!/usr/bin/env python3
"""Generate original audio and bitmap text atlases. Runtime does not require Python."""
from pathlib import Path
import math, wave, shutil
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from generate_fishing_audio import generate as generate_fishing_audio

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / 'src/main/resources/assets'
DEST.mkdir(parents=True, exist_ok=True)

def font_atlas(name, font_path, size):
    font = ImageFont.truetype(font_path, size)
    ascent, descent = font.getmetrics()
    width = 1024
    rows, cells = [], []
    x=y=2
    row_height=ascent+descent+6
    for code in range(32,127):
        char=chr(code)
        box=font.getbbox(char,anchor='lt')
        advance=round(font.getlength(char))
        gw=max(1,box[2]-box[0]); gh=max(1,box[3]-box[1])
        if x+gw+4>=width:
            x=2; y+=row_height
        cells.append((code,x,y,gw,gh,box[0],font.getbbox(char)[1],advance,char))
        x+=gw+5
    height=1
    while height<y+row_height: height*=2
    img=Image.new('RGBA',(width,height),(255,255,255,0))
    draw=ImageDraw.Draw(img)
    lines=[f'info face="{Path(font_path).stem}" size={size} bold=0 italic=0 charset="" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=1,1',
           f'common lineHeight={ascent+descent} base={ascent} scaleW={width} scaleH={height} pages=1 packed=0',
           f'page id=0 file="{name}.png"',f'chars count={len(cells)}']
    for code,x,y,w,h,xo,yo,advance,char in cells:
        draw.text((x-xo,y),char,font=font,fill='white',anchor='lt')
        lines.append(f'char id={code} x={x} y={y} width={w} height={h} xoffset={xo} yoffset={yo} xadvance={advance} page=0 chnl=15')
    img.save(DEST/f'{name}.png')
    (DEST/f'{name}.fnt').write_text('\n'.join(lines)+'\n')

fonts=ROOT/'tools/fonts/alegreya'
font_atlas('body',str(fonts/'AlegreyaSans-Regular.ttf'),28)
font_atlas('bold',str(fonts/'AlegreyaSans-Bold.ttf'),30)
font_atlas('display',str(fonts/'AlegreyaSC-Bold.ttf'),112)

RATE=22050
rng=np.random.default_rng(82835)
def save_sound(name, samples):
    samples=np.asarray(samples)
    peak=max(1.0,float(np.max(np.abs(samples))))
    samples=np.int16(np.clip(samples/peak,-1,1)*32767)
    with wave.open(str(DEST/(name+'.wav')),'wb') as f:
        f.setnchannels(1);f.setsampwidth(2);f.setframerate(RATE);f.writeframes(samples.tobytes())

def noise_loop(seconds, smooth, amount):
    n=int(RATE*seconds); t=np.arange(n)/RATE
    raw=rng.standard_normal(n)
    smooth_noise=np.convolve(np.pad(raw,(smooth,smooth),mode='wrap'),np.ones(smooth)/smooth,mode='same')[smooth:-smooth]
    return smooth_noise*amount*(0.7+0.3*np.sin(2*np.pi*t/seconds))

save_sound('sea',noise_loop(8,55,1.6))
save_sound('wind',noise_loop(8,18,.65))
save_sound('rain',noise_loop(6,3,.2))
for name,notes,length in [('buy',[440,659.25],.32),('fail',[196,146.83],.5)]:
    t=np.arange(int(length*RATE))/RATE; sig=np.zeros_like(t)
    for j,freq in enumerate(notes):
        start=j*length/(len(notes)*2)
        at=np.maximum(0,t-start)
        sig+=np.sin(2*np.pi*freq*at)*np.exp(-at*9)*(t>=start)*.17
    sig*=np.minimum(1,t*90)*np.minimum(1,(length-t)*35)
    save_sound(name,sig)
t=np.arange(3*RATE)/RATE
thunder=noise_loop(3,35,1.6)*(1-np.exp(-t*12))*np.exp(-t*1.3)
save_sound('thunder',thunder)
t=np.arange(int(.65*RATE))/RATE
bark=np.zeros_like(t)
for start in [0,.28]:
 a=np.maximum(0,t-start)
 envelope=(t>=start)*(1-np.exp(-a*120))*np.exp(-a*22)
 bark+=envelope*(.22*np.sin(2*np.pi*155*a)+.13*np.sin(2*np.pi*310*a)+.08*rng.standard_normal(len(t)))
save_sound('bark',bark)
generate_fishing_audio(DEST)
print('Generated fonts and original procedural audio in',DEST)


def generate_creak(destination):
    """Original looping timber strain: bowed harmonics, stick-slip rasp and small cracks."""
    import random, struct
    rate = 22050
    duration = 3.6
    random_source = random.Random(281026)
    samples = []
    phase = 0.0
    filtered_noise = 0.0
    for i in range(int(rate * duration)):
        t = i / rate
        envelope = 0.0
        for start, length, strength in ((0.08, 1.35, 1.0), (1.83, 1.42, 0.83)):
            u = (t - start) / length
            if 0 < u < 1:
                envelope += math.sin(math.pi * u) ** 0.85 * strength
        fundamental = 91 + 21 * math.sin(t * 3.4) + 7 * math.sin(t * 14.7)
        phase += 2 * math.pi * fundamental / rate
        slip = 0.62 + 0.38 * math.sin(2 * math.pi * (28 * t + 4 * math.sin(t * 2.1))) ** 2
        filtered_noise = filtered_noise * 0.78 + random_source.uniform(-1, 1) * 0.22
        tone = math.sin(phase) * 0.24 + math.sin(phase * 2.03) * 0.15 + math.sin(phase * 4.09) * 0.065
        sample = envelope * (tone * slip + filtered_noise * 0.36)
        for crack in (0.51, 0.89, 2.17, 2.66):
            elapsed = t - crack
            if 0 <= elapsed < 0.055:
                sample += random_source.uniform(-1, 1) * 0.15 * math.exp(-elapsed * 115)
        samples.append(max(-1, min(1, sample)))
    with wave.open(str(destination), 'wb') as sound:
        sound.setnchannels(1)
        sound.setsampwidth(2)
        sound.setframerate(rate)
        sound.writeframes(b''.join(struct.pack('<h', round(sample * 32767)) for sample in samples))

generate_creak(DEST / 'creak.wav')


def generate_ending_engine(destination):
    """Original small-engine loop with a repeating exhaust pulse and mechanical harmonics."""
    rate = 22050
    phase = np.arange(rate, dtype=float) * (2 * np.pi * 28 / rate)
    pulse = (.5 + .5 * np.cos(phase)) ** 6
    rumble = np.sin(phase * 2) * .18 + np.sin(phase * 3) * .07
    tick = pulse * (np.sin(phase * 11) * .12 + np.sin(phase * 23) * .06)
    with wave.open(str(destination), 'wb') as sound:
        sound.setparams((1, 2, rate, 0, 'NONE', 'not compressed'))
        sound.writeframes(np.asarray((rumble + tick) * 32767, dtype='<i2').tobytes())


generate_ending_engine(DEST / 'ending-engine.wav')
