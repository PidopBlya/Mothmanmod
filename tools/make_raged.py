"""Builds the enraged (mutated) model and textures from the normal ones. Run: python3 tools/make_raged.py"""
import copy, json, os, random
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "common/src/main/resources/assets/mothman")
random.seed(7)

with open(f"{ROOT}/geo/entity/mothman.geo.json") as f:
    geo = json.load(f)
g = geo["minecraft:geometry"][0]
W, H = g["description"]["texture_width"], g["description"]["texture_height"]
g["description"]["identifier"] = "geometry.mothman_raged"
g["description"]["texture_height"] = H + 128          # new swatches go below the old texture

# ── textures ──
base = Image.open(f"{ROOT}/textures/entity/mothman.png").convert("RGBA")
glow = Image.open(f"{ROOT}/textures/entity/mothman_glowmask.png").convert("RGBA")
tex = Image.new("RGBA", (W, H + 128))
mask = Image.new("RGBA", (W, H + 128))
skin = base.copy()
px = skin.load()
for y in range(skin.height):
    for x in range(skin.width):
        r, gr, b, a = px[x, y]
        if a:                                          # sickly, raw-looking hide
            px[x, y] = (min(255, int(r * 1.15) + 14), int(gr * .82), int(b * .80), a)
veins = ImageDraw.Draw(skin)
for _ in range(900):
    x, y = random.randrange(W), random.randrange(H)
    for _ in range(random.randint(5, 16)):
        nx, ny = x + random.randint(-2, 2), y + random.randint(-1, 3)
        if 0 <= nx < W and 0 <= ny < H and base.getpixel((nx, ny))[3]:
            veins.point((nx, ny), fill=(120 + random.randrange(50), 8, 14, 255))
        x, y = nx, ny
tex.paste(skin, (0, 0))
mask.paste(glow, (0, 0))

SWATCH = {"flesh": (0, (128, 34, 34)), "dark": (1, (62, 14, 20)), "bone": (2, (205, 190, 160)),
          "eye": (3, (255, 168, 20)), "pus": (4, (172, 150, 70)), "maw": (5, (30, 2, 6))}
for name, (i, color) in SWATCH.items():
    for y in range(H, H + 64):
        for x in range(i * 64, i * 64 + 64):
            n = random.randint(-22, 22) + (-30 if name in ("flesh", "dark") and (x + y // 3) % 11 == 0 else 0)
            c = tuple(max(0, min(255, v + n)) for v in color) + (255,)
            tex.putpixel((x, y), c)
            if name == "eye":
                mask.putpixel((x, y), c)

def cube(x, y, z, w, h, d, kind, rot=None, pivot=None):
    u = SWATCH[kind][0] * 64 + 8
    v = H + 8
    uv = {face: {"uv": [u, v], "uv_size": [max(1, round(a * 3)), max(1, round(b * 3))]} for face, a, b in
          (("north", w, h), ("south", w, h), ("east", d, h), ("west", d, h), ("up", w, d), ("down", w, d))}
    c = {"origin": [round(x, 2), round(y, 2), round(z, 2)], "size": [w, h, d], "uv": uv}
    if rot:
        c["rotation"] = rot
        c["pivot"] = pivot or [round(x + w / 2, 2), round(y + h / 2, 2), round(z + d / 2, 2)]
    return c

bones = {b["name"]: b for b in g["bones"]}

def add(bone, *cubes):
    bones[bone].setdefault("cubes", []).extend(cubes)

# face: a second split jaw full of long teeth, torn cheeks, uneven extra eyes (front is -z)
add("head",
    cube(-3.5, 36.2, -11.4, 3, 4, 2.5, "flesh", [8, 0, -18]), cube(.5, 35.4, -11.4, 3, 4.6, 2.5, "flesh", [6, 0, 20]),
    cube(-1.5, 37.5, -11.0, 3, 3, 1.5, "maw"),
    *[cube(x, y, -11.9, .5, h, .5, "bone", [r, 0, r * 2]) for x, y, h, r in
      ((-3.2, 36.6, 2.6, -8), (-2.1, 37.4, 1.8, 6), (-1.0, 38.2, 2.2, -4), (.6, 38.0, 2.6, 5), (1.7, 36.8, 2.0, -7), (2.8, 35.8, 3.0, 9))],
    cube(-5.9, 47.2, -11.4, 2.4, 2.4, 1.2, "eye"), cube(3.2, 45.0, -12.0, 1.4, 1.4, 1.0, "eye"),
    cube(1.0, 48.6, -10.8, 1.0, 1.0, 1.0, "eye"), cube(-2.2, 49.8, -10.0, .9, .9, .9, "eye"),
    cube(2.4, 46.6, -10.9, 4.2, 4.2, 3.0, "flesh", [0, 0, 24]), cube(3.6, 49.0, -9.8, 2.4, 2.2, 2.2, "pus", [12, 8, 30]),
    cube(-6.2, 42.0, -10.6, 1.4, 4.4, 2.0, "dark", [0, 0, -8]))
# body: swollen growths, ribs broken outwards, spine spikes
add("chest",
    cube(3.0, 40.0, -1.0, 6.5, 6, 6, "flesh", [15, 20, 18]), cube(5.6, 43.4, .4, 3.6, 3.4, 3.4, "pus", [30, 0, 25]),
    cube(-8.2, 35.0, -4.8, 4, 4.5, 3.5, "flesh", [0, 15, -20]), cube(-7.8, 37.0, -5.6, 1.6, 1.6, 1.2, "eye"),
    *[cube(s * 2.0 - (4.4 if s < 0 else 0), y, -6.0, 4.4, .8, .9, "bone", [0, s * 24, s * 16])
      for y in (33.0, 35.2, 37.4) for s in (-1, 1)],
    *[cube(-.6, y, z, 1.2, 4.2, 1.2, "bone", [-58, 0, 0]) for y, z in ((33.5, 3.6), (37.0, 4.4), (40.5, 4.2))])
add("hips", cube(-5.2, 24.5, 1.0, 3.6, 4, 3.6, "flesh", [0, 0, 20]))
# arms: one bloated forearm, hooked claws on both hands
add("forearm_L", cube(11.0, 16.0, -2.6, 5.4, 7.5, 5.4, "flesh", [6, 12, 6]), cube(14.6, 19.0, -1.0, 2.6, 2.6, 2.6, "pus", [0, 0, 40]))
add("forearm_R", cube(-15.2, 21.0, -.4, 1.2, 4.5, 1.2, "bone", [30, 0, -50]))
for s, side in ((1, "L"), (-1, "R")):
    add(f"hand_{side}", *[cube(s * (12.3 + i * 1.3) - .35, .4, -6.6, .7, 4.6, .7, "bone", [34, 0, -s * (i - 1) * 8]) for i in range(3)])

# four tentacles from the back and shoulders, four links each: tentacle_<n>_<link>
ROOTS = [(-6.0, 39.0, 3.0), (6.0, 39.0, 3.0), (-4.0, 31.0, 3.5), (4.0, 31.0, 3.5)]

for i, (x, y, z) in enumerate(ROOTS):
    side = -1 if x < 0 else 1
    parent, pivot = "chest", [x, y, z]
    for j, (thick, length) in enumerate(((3.0, 8.0), (2.3, 8.0), (1.7, 7.0), (1.1, 6.0))):
        name = f"tentacle_{i}_{j}"
        # each link leans further outwards, back and then curls forward over the shoulder
        rz = -side * (34, 6, -10, -18)[j]
        rx = (38, -18, -30, -36)[j] if i < 2 else (78, -12, -26, -34)[j]
        bone = {"name": name, "parent": parent, "pivot": [round(v, 2) for v in pivot], "rotation": [rx, 0, rz], "cubes": []}
        bone["cubes"].append(cube(pivot[0] - thick / 2, pivot[1], pivot[2] - thick / 2, thick, length + .6, thick,
                                  "flesh" if j % 2 == 0 else "dark"))
        bone["cubes"].append(cube(pivot[0] - thick * .2, pivot[1] + length * .45, pivot[2] - thick / 2 - .5, thick * .4, 1.4, .6, "pus"))
        if j == 3:                                     # grabbing pincers at the tip
            for dx in (-1.1, .5):
                bone["cubes"].append(cube(pivot[0] + dx, pivot[1] + length - .5, pivot[2] - .3, .6, 3.0, .6, "bone",
                                          [0, 0, -dx * 30]))
        g["bones"].append(bone)
        parent, pivot = name, [pivot[0], pivot[1] + length, pivot[2]]

with open(f"{ROOT}/geo/entity/mothman_raged.geo.json", "w") as f:
    json.dump(geo, f, separators=(",", ":"))
tex.save(f"{ROOT}/textures/entity/mothman_raged.png")
mask.save(f"{ROOT}/textures/entity/mothman_raged_glowmask.png")
print("raged model:", len(g["bones"]), "bones")
