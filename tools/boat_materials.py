#!/usr/bin/env python
"""Bake boat-only albedo charts from the unchanged full-rig G3DJ export.

Optional AUTHORING tool: existing NumPy/Pillow, not game/build dependencies.
Input must be a fresh unmodified export (see models/boat/TEXTURE_SOURCES.md).
Positions, normals, indices, IDs and nodes are retained byte-for-value.
"""
import argparse
import hashlib
import json
import math
from pathlib import Path
import struct

ROOT = Path(__file__).resolve().parents[1]
GEOMETRY = '31a3fa09ca7ddd2c55f07675f9f1fb5e45292f60ab9449ed2bac28447730feed'
ATLAS = (4096, 2048)
PAD = 8
PALETTE = [(48, 65, 143), (44, 64, 132), (112, 122, 122), (128, 101, 69),
           (184, 184, 167), (111, 102, 79), (211, 208, 191), (164, 158, 119),
           (102, 111, 99), (71, 75, 65), (113, 113, 100)]


def geometry_digest(model):
    digest = hashlib.sha256()
    for mesh in model['meshes']:
        digest.update(json.dumps({k: v for k, v in mesh.items() if k != 'vertices'}, sort_keys=True).encode())
        for i in range(0, len(mesh['vertices']), 8):
            digest.update(struct.pack('<6d', *mesh['vertices'][i:i + 6]))
    digest.update(json.dumps(model['nodes'], sort_keys=True).encode())
    return digest.hexdigest()


def make_charts(model, names):
    import numpy as np
    charts = []
    for oi, (mesh, node, name) in enumerate(zip(model['meshes'], model['nodes'], names)):
        vertices = np.array(mesh['vertices']).reshape(-1, 8)
        p = vertices[:, :3]
        extent = np.ptp(p, axis=0)
        mid = int(node['parts'][0]['materialid'].split('_')[-1])
        assert len(node['parts']) == 1 and np.array_equal(mesh['parts'][0]['indices'], np.arange(len(p)))
        box = any(s in name for s in ('board ', 'floor plank', 'cross cleat', 'bench leg', 'long bench', 'seat edging', 'bulkhead', 'resting beam', 'Cleat foot', 'nail '))
        tube = not box and name != 'Hull - open editable quad shell' and name != 'Canopy - editable draped fabric grid' and ' deck' not in name and 'sheer stripe' not in name
        if tube or name.startswith('Hull -') or name.startswith('Canopy -'):
            uv = vertices[:, 6:8].copy()
            # Original ring seam interpolated across the entire circumference.
            # Unwrap only those duplicated triangle corners, leaving geometry intact.
            if tube:
                t = uv.reshape(-1, 3, 2)
                seam = np.ptp(t[:, :, 1], axis=1) > .5
                t[:, :, 1] = np.where(seam[:, None] & (t[:, :, 1] > .75), t[:, :, 1] - 1, t[:, :, 1])
            lo, hi = uv.min(axis=0), uv.max(axis=0)
            if name.startswith('Hull -'):
                metres = [13., 3.2]
            elif name.startswith('Canopy -'):
                metres = [6.4, 2.3]
            elif 'outrigger float' in name:
                metres = [12., .94]
            else:
                metres = [max(.05, float(hi[0] - lo[0]) * 2),
                          .042 if mid in (5, 8, 9) else .18 if mid in (6, 7) else .36]
            charts.append(dict(id=f'{oi}:uv', object=oi, name=name, material=mid, mode='tube' if tube else 'shell',
                               selection=np.arange(len(p)), coords=(uv-lo)/np.maximum(hi-lo, 1e-8), metres=metres))
        else:
            # Three planar charts are the minimum needed to avoid collapsed box
            # side/end UVs. Grain follows each member's actual longest dimension.
            tri = p.reshape(-1, 3, 3)
            face = np.cross(tri[:, 1]-tri[:, 0], tri[:, 2]-tri[:, 0])
            axes = np.repeat(np.argmax(np.abs(face), axis=1), 3)
            for normal_axis in range(3):
                selection = np.flatnonzero(axes == normal_axis)
                if not len(selection):
                    continue
                along = int(np.argmax(extent))
                available = [a for a in range(3) if a != normal_axis]
                if along not in available:
                    along = max(available, key=lambda a: extent[a])
                across = next(a for a in available if a != along)
                uv = p[selection][:, [along, across]]
                lo, hi = uv.min(axis=0), uv.max(axis=0)
                charts.append(dict(id=f'{oi}:axis{normal_axis}', object=oi, name=name, material=mid,
                                   mode='planar', selection=selection, coords=(uv-lo)/np.maximum(hi-lo, 1e-8),
                                   metres=np.maximum(hi-lo, .008).tolist(), endgrain=normal_axis == int(np.argmax(extent))))
    return charts


def pack(charts):
    # One shared atlas is ~42.7 MiB with RGBA mipmaps, independent of node count.
    # Preserve higher along-grain sampling; small cords get a useful 16px minimum.
    for density in (210, 190, 170, 150, 130, 110):
        for c in charts:
            c['size'] = [max(16, math.ceil(m*density)) for m in c['metres']]
        ordered = sorted(charts, key=lambda c: (-c['size'][1], -c['size'][0], c['id']))
        shelves = []
        for c in ordered:
            w, h = [n + 2*PAD for n in c['size']]
            candidates = [s for s in shelves if s[2] >= h and s[0]+w <= ATLAS[0]]
            if candidates:
                shelf = min(candidates, key=lambda s: ATLAS[0]-s[0]-w)
            else:
                y = sum(s[2] for s in shelves)
                if w > ATLAS[0] or y+h > ATLAS[1]:
                    break
                shelf = [0, y, h]
                shelves.append(shelf)
            c['origin'] = [shelf[0]+PAD, shelf[1]+PAD]
            shelf[0] += w
        else:
            return density
    raise ValueError('Boat charts exceed fixed atlas budget')


def shade(c, donor):
    import numpy as np
    from PIL import Image
    w, h = c['size']
    length, width = c['metres']
    rng = np.random.default_rng(5100 + c['object']*13 + c['material'])
    x, y = np.meshgrid(np.linspace(0, length, w), np.linspace(0, width, h))
    # Continuous reflected scan sampling, dephased by member, with slow transverse
    # warp. Only wood uses the photographed donor; cloth/rope are authored here.
    ox, oy = rng.uniform(0, 1, 2)
    def mirror(t):
        return 1-np.abs(np.mod(t, 2)-1)
    sx = mirror(x/1.18 + ox + .008*np.sin(y*17+x*1.3))
    sy = mirror(y/.24 + oy + .035*np.sin(x*1.7+oy*7))
    scan = donor[(sy*(donor.shape[0]-1)).astype(int), (sx*(donor.shape[1]-1)).astype(int)]
    lum = scan @ np.array([.2126, .7152, .0722])
    grain = np.clip((lum - 88)/48, -.9, .9)
    coarse = np.array(Image.fromarray(rng.integers(70, 185, (5, 9), dtype=np.uint8)).resize((w, h), Image.Resampling.BICUBIC))/255-.5
    fine = np.array(Image.fromarray(rng.integers(50, 205, (13, 49), dtype=np.uint8)).resize((w, h), Image.Resampling.BILINEAR))/255-.5
    mid = c['material']
    base = np.array(PALETTE[mid], dtype=float)
    variation = 1 + coarse*.10 + fine*.045 + rng.uniform(-.025, .025)
    if mid in (0, 1, 4):
        # Paint is still largely intact: subtle raised grain, chalking and small
        # irregular edge losses, not a blanket of dark speckles or peeling sheets.
        variation += grain*.19
        edge_distance = np.minimum(y, width-y)
        if c['mode'] == 'tube':
            # No false wear line at the arbitrary UV circumference seam.
            edge_distance = np.minimum(x, length-x)
        edge = np.exp(-edge_distance/.014)
        if c['mode'] == 'tube' and any(s in c['name'] for s in ('gunwale', 'inside top rail', 'bamboo rail', 'bamboo spar')):
            # Hands, ropes and loading brush the upper side of these members.
            edge = np.maximum(edge, .88*np.exp(-((y/max(width, .01)-.25)/.075)**2))
        breakup = np.clip(.48 + fine*2.0 + grain*.33 + coarse*.45, 0, 1)
        wear = np.clip((edge*breakup-.56)*3, 0, .85)
        if c['name'].startswith('Hull -'):
            # Clean, maintained lower hull: faint salt wash, not algae/rot.
            variation += .025*np.exp(-((y-width*.5)/.3)**2)
        if 'float' in c['name']:
            # Local chafe at the four existing lashing stations, not painted bands.
            chafe = sum(np.exp(-((x/length-t)/.004)**2) for t in (.128, .361, .599, .831))
            wear = np.maximum(wear, np.clip(chafe*(breakup-.42)*.70, 0, .45))
        color = base*variation[..., None]
        exposed = np.array([137, 125, 99])*(1+grain[..., None]*.17)
        color = color*(1-wear[..., None])+exposed*wear[..., None]
    elif mid in (3, 10):
        variation += grain*.34
        color = base*variation[..., None]
        # The floor has a narrow, sun-grey traffic polish, not heavy dirt.
        if mid == 10:
            polish = .055*np.exp(-((y-width*.5)/max(.025, width*.3))**2)
            color += polish[..., None]*np.array([75, 72, 58])
        if c.get('endgrain'):
            rings = np.sin(np.sqrt((x-length*.15)**2+(y-width*.35)**2)*900)
            color *= 1+rings[..., None]*.035
    elif mid == 7:
        fibres = np.sin(y*1100 + .4*np.sin(x*6))*.025
        nodes = np.exp(-(np.sin((x+ox)*math.pi/.37)/.045)**2)
        color = base*(variation+grain*.10+fibres-nodes*.08)[..., None]
    elif mid in (5, 8):
        # Restrained helical strands on the existing round cords. The minimum
        # chart width avoids replacing real open net geometry with opaque fabric.
        helix = np.sin(x*450 + y/max(width, .01)*math.pi*6)
        fibre = np.sin(x*1200+y/max(width, .01)*math.pi*22)
        color = base*(variation + helix*.055 + fibre*.018)[..., None]
    elif mid == 6:
        # Woven cloth: low-contrast yarn + broad sun fade and a narrow hem tint.
        weave = (np.sin(x*1500)+np.sin(y*1500))*.008
        hem = np.exp(-np.minimum(y, width-y)/.025)*.04 if c['mode'] == 'shell' else 0
        color = base*(variation + weave - hem)[..., None]
    elif mid == 2:
        # Dull galvanized fittings, not orange rust or mirror chrome.
        color = base*(variation+fine*.12)[..., None]
    else:
        color = base*(variation+grain*.08)[..., None]
    return np.clip(color, 0, 255).astype(np.uint8)


def bake(input_file, output, donor_file, names_file):
    import numpy as np
    from PIL import Image
    model = json.loads(input_file.read_text())
    assert geometry_digest(model) == GEOMETRY, 'Input is not the measured full-rig boat'
    names = json.loads(names_file.read_text())
    assert len(names) == len(model['meshes']) == 184
    # Prevent a second bake treating atlas UVs as original length coordinates.
    assert all(t['filename'].split('/')[-1] != 'working-bangka-albedo.png'
               for m in model['materials'] for t in m.get('textures', [])), 'Use a fresh export, not the baked runtime'
    charts = make_charts(model, names)
    density = pack(charts)
    source = Image.open(donor_file).convert('RGB')
    # Five separate real planks, excluding photographed gaps and nail heads.
    # Rotate so U is longitudinal. No extra plank seams are stamped on geometry.
    donors = [np.asarray(source.crop((x+32, 400, x+375, 2048)).transpose(Image.Transpose.ROTATE_90), dtype=float)
              for x in (0, 410, 820, 1230, 1640)]
    image = Image.new('RGB', ATLAS, PALETTE[4])
    arrays = [np.array(m['vertices']).reshape(-1, 8) for m in model['meshes']]
    records = []
    for c in charts:
        tile = shade(c, donors[c['object'] % len(donors)])
        # Extruded padding survives linear sampling and mip generation.
        padded = np.pad(tile, ((PAD, PAD), (PAD, PAD), (0, 0)), mode='edge')
        x, y = c['origin']
        image.paste(Image.fromarray(padded), (x-PAD, y-PAD))
        uv = (c['coords']*(np.array(c['size'])-1)+np.array([x+.5, y+.5]))/ATLAS
        arrays[c['object']][c['selection'], 6:8] = uv
        records.append({k: v for k, v in c.items() if k not in ('selection', 'coords')})
    output.mkdir(parents=True, exist_ok=True)
    (output/'textures').mkdir(exist_ok=True)
    atlas = output/'textures/working-bangka-albedo.png'
    image.save(atlas, optimize=True)
    for mesh, array in zip(model['meshes'], arrays):
        # Do NOT round the existing geometry; only replace the UV slots.
        for i, uv in enumerate(array[:, 6:8]):
            mesh['vertices'][i*8+6:i*8+8] = [round(float(v), 10) for v in uv]
    for m in model['materials']:
        m['diffuse'] = [1, 1, 1]
        m['specular'] = [.08, .085, .09] if m['id'] == 'material_002' else [0, 0, 0]
        m['shininess'] = 12 if m['id'] == 'material_002' else 1
        m['textures'] = [dict(id=m['id']+'_diffuse', type='DIFFUSE', filename='textures/working-bangka-albedo.png')]
    assert geometry_digest(model) == GEOMETRY
    # Keep large numeric arrays compact to avoid multi-million-line exports.
    (output/'boat.g3dj').write_text(json.dumps(model, sort_keys=True, separators=(',', ':'))+'\n', encoding='utf-8')
    metadata = dict(geometry_sha256=GEOMETRY, atlas_sha256=hashlib.sha256(atlas.read_bytes()).hexdigest(),
                    atlas_size=list(ATLAS), pixels_per_metre=density, padding_px=PAD, objects=names,
                    donor_sha256=hashlib.sha256(donor_file.read_bytes()).hexdigest(), charts=records)
    (output/'materials.json').write_text(json.dumps(metadata, indent=2)+'\n', encoding='utf-8')
    print(json.dumps(dict(charts=len(charts), density=density, atlas_bytes=atlas.stat().st_size,
                          geometry_sha256=GEOMETRY, output=str(output)), indent=2))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--input', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--donor', type=Path, default=ROOT/'third-party-sources/boat-materials/wood_planks_grey_diff_2k.jpg')
    parser.add_argument('--names', type=Path, default=ROOT/'tools/boat-material-objects.json')
    args = parser.parse_args()
    bake(args.input, args.output, args.donor, args.names)
