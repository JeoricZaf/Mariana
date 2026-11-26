"""Generate the barangay map and validate walking, using only checked-in inputs (stdlib)."""
import csv
import json
import math
from collections import deque
from pathlib import Path

SOURCE = Path(__file__).resolve().parent
OUTPUT = SOURCE.parents[2] / 'src/main/resources/models/malitbog'


def read_grid(path=SOURCE / 'terrain_heights.csv'):
    with path.open() as source:
        rows = list(csv.reader(source))
    x0, z0, spacing, nx, nz = map(float, rows[0])
    assert spacing > 0 and nx == int(nx) >= 2 and nz == int(nz) >= 2
    rows = [[float(v) for v in row] for row in rows[1:]]
    assert len(rows) == nz and all(len(r) == nx and all(map(math.isfinite, r)) for r in rows)
    return x0, z0, spacing, int(nx), int(nz), rows


def sample(grid, x, z):
    x0, z0, spacing, nx, nz, rows = grid
    gx, gz = max(0, min(nx-1, (x-x0)/spacing)), max(0, min(nz-1, (z-z0)/spacing))
    i, j = min(nx-2, int(gx)), min(nz-2, int(gz))
    tx, tz = gx-i, gz-j
    a = rows[j][i] + tx*(rows[j][i+1]-rows[j][i])
    b = rows[j+1][i] + tx*(rows[j+1][i+1]-rows[j+1][i])
    return a + tz*(b-a)


def interpolate(points, z):
    for (ax, az), (bx, bz) in zip(points, points[1:]):
        if z <= bz:
            return ax + max(0, (z-az)/(bz-az))*(bx-ax)
    return points[-1][0]


def contour(grid):
    x0, z0, step, nx, nz, rows = grid
    points = []
    for j, row in enumerate(rows):
        for i in range(nx-1):
            if row[i] >= .28 > row[i+1]:
                points.append((x0 + step*(i+(.28-row[i])/(row[i+1]-row[i])), z0+j*step))
                break
        else:
            raise ValueError(f'No beach lip at z={z0+j*step}')
    # Split the largest X interpolation error until 16 knots; report the actual maximum.
    indices = {0, len(points)-1}
    while len(indices) < 16:
        curve = [points[i] for i in sorted(indices)]
        index = max(range(len(points)), key=lambda i: abs(points[i][0]-interpolate(curve, points[i][1])))
        indices.add(index)
    curve = [(round(points[i][0],4), points[i][1]) for i in sorted(indices)]
    error = max(abs(x-interpolate(curve,z)) for x,z in points)
    assert error < .12, f'Contour error too large: {error}'
    return curve, error


def rectangle(instance, bounds):
    a = math.radians(instance.get('rot_deg', 0))
    x0,y0,x1,y1 = bounds
    corners = [(instance['x']+x*math.cos(a)-y*math.sin(a),
                -instance['y']-x*math.sin(a)-y*math.cos(a)) for x in (x0,x1) for y in (y0,y1)]
    xs,zs = zip(*corners)
    return [round(v,4) for v in ((min(xs)+max(xs))/2,(min(zs)+max(zs))/2,max(xs)-min(xs),max(zs)-min(zs))]


def walkable(plan, x, z):
    if x > interpolate(plan['shore'],z)-.32:
        return False
    inside = False
    polygon = plan['walkArea']
    for (ax,az),(bx,bz) in zip(polygon,polygon[1:]+polygon[:1]):
        if (az>z) != (bz>z) and x < (bx-ax)*(z-az)/(bz-az)+ax:
            inside = not inside
    return inside and not any(abs(x-bx)<w/2+.23 and abs(z-bz)<d/2+.23
                              for bx,bz,w,d in plan['buildings']+plan['fences']+plan['shedPosts'])


def route(plan, start, end):
    """Four-neighbour 0.25m flood fill; endpoints attach within one cell diagonal."""
    start_cell = tuple(round(v*4) for v in start)
    end_cell = tuple(round(v*4) for v in end)
    assert walkable(plan,*[v/4 for v in start_cell]) and walkable(plan,*[v/4 for v in end_cell])
    queue, parents = deque([start_cell]), {start_cell: None}
    while queue:
        p = queue.popleft()
        if p == end_cell:
            path = []
            while p is not None:
                path.append(tuple(v/4 for v in p)); p = parents[p]
            return path[::-1]
        for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)]:
            q = p[0]+dx,p[1]+dz
            if q not in parents and walkable(plan,q[0]/4,q[1]/4):
                parents[q] = p; queue.append(q)
    raise AssertionError(f'No walking route: {start} -> {end}')


def make_plan():
    data = json.loads((SOURCE/'barangay_layout.json').read_text())
    grid = read_grid()
    shore,error = contour(grid)
    plan = {'shore': shore, 'buildings': [], 'fences': [], 'shedPosts': []}
    for obj in data['instances']:
        boxes = [rectangle(obj,b) for b in obj.get('collision_local', [])]
        if 'collision_world' in obj:
            boxes.append(obj['collision_world'])
        plan['fences' if obj['asset']=='fence_section' else 'buildings'].extend(boxes)
    plan['buildings'].extend(data['rock_blockers'])
    plan['shedPosts'] = [[x,z,.32,.32] for x in (-31.6,-20.6) for z in (-9,9)]
    # Follow the beach to the existing .32m setback; west/alongshore limits avoid hills/backdrop.
    east = [(interpolate(shore,-46),-46)] + [(x,z) for x,z in shore if -46<z<46] + [(interpolate(shore,46),46)]
    plan['walkArea'] = [(-48,-46)] + east + [(-48,46)]
    # Carlo steps ashore (and boards each morning) on the open beach abreast of the moored bangka, facing inland west.
    plan['landing'],plan['landingYaw'] = [round(interpolate(shore,-6)-1,4),-6],270
    clearance = min(math.hypot(max(abs(plan['landing'][0]-x)-w/2-.23,0),
                               max(abs(plan['landing'][1]-z)-d/2-.23,0))
                    for x,z,w,d in plan['buildings']+plan['fences']+plan['shedPosts'])
    assert clearance >= 1.5, f'Landing clearance {clearance:.4f}m < 1.5m'
    print(f'LANDING {plan["landing"]}: player clearance {clearance:.4f}m')
    # Outside the sari-sari east/front wall at x=-20.91, beyond the .23m player radius.
    plan['shop'] = [-19.7,-14.5]
    # 12.5m offshore clearance; north/south boat orientation.
    plan['mooring'],plan['mooringYaw'] = [round(interpolate(shore,-6)+12.5,4),-6],90
    small_boat = next(obj for obj in data['instances'] if obj['id'] == 'boat_moored_a')
    plan['nearbyBoatMooring'] = [small_boat['x'], -small_boat['y']]
    plan['reach'] = 2.5
    # Pole_3 is 7.25m tall and sunk .25m; warm lamp at its head above sampled terrain.
    plan['lamp'] = [-17.9,round(sample(grid,-17.9,-8)+7,4),-8]
    for name in ['landing','shop']:
        assert walkable(plan,*plan[name]), f'{name} blocked: {plan[name]}'
    assert plan['mooring'][0] > interpolate(shore,plan['mooring'][1])
    boat_x,boat_z = plan['nearbyBoatMooring']
    assert small_boat['afloat'] and boat_x > interpolate(shore,boat_z), 'Small bangka must stay afloat'
    for a,b in [('landing','shop')]:
        path = route(plan,plan[a],plan[b])
        print(f'ROUTE {a} -> {b}: {len(path)} cells at .25m')
    print(f'SHORE 16 knots, max X interpolation error {error:.6f}m against .5m sampled contour')
    return plan,error


def values(value):
    if isinstance(value,(tuple,list)):
        return (';' if value and isinstance(value[0],(tuple,list)) else ',').join(map(values,value))
    return f'{value:.4f}'.rstrip('0').rstrip('.') if isinstance(value,float) else str(value)


def main():
    plan,error = make_plan()
    lines = ['# Generated by assets/source/malitbog/make_layout.py; runtime X east, Y up, -Z north.',
             '# Points x,z; blockers centre x,z,width,length; height grid z-major, metres.',
             f'# 0.28m contour: 16 knots, max sampled X error {error:.6f}m.',
             '# Original fallback/foreshore retained; art must conform seaward of shore.',
             'ground=.28,.055,1.12,.32','foreshore=.10,.85,.12,7','heightGrid=heights.csv']
    for key in ['landing','landingYaw','shop','mooring','mooringYaw','nearbyBoatMooring','reach','lamp','shore','walkArea','buildings','fences','shedPosts']:
        lines.append(f'{key}={values(plan[key])}')
    OUTPUT.mkdir(parents=True,exist_ok=True)
    (OUTPUT/'layout.properties').write_bytes(('\n'.join(lines)+'\n').encode('ascii'))
    (OUTPUT/'heights.csv').write_bytes((SOURCE/'terrain_heights.csv').read_bytes())
    print(f'WROTE {OUTPUT}/layout.properties + heights.csv')


if __name__ == '__main__':
    main()
