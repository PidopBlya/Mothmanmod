"""
MOTHMAN — детализированная кубоидная модель "на грани" реализма и Minecraft.
Только кубы и плоскости, поэтому переносится в игру. Проверено на Blender 5.3.

Запуск: Scripting -> Open -> этот файл -> Run Script (Alt+P). Z -> Rendered. Space — анимация.

Экспорт (папка mothman_export рядом с .blend, а если файл не сохранён — в домашней папке):
  mothman.geo.json        геометрия Bedrock (открывается в Blockbench, годится для GeckoLib)
  mothman.animation.json  idle-анимация
  mothman.png             текстура
  mothman_glowmask.png    светящиеся участки
"""

import json
import math
import os
import random

import bpy
import numpy as np
from mathutils import Matrix, Vector

PX = 1 / 16
TEXEL = 2              # пикселей текстуры на 1 единицу модели (обычный Minecraft = 1)
EYE_GLOW = 1.5
EXPORT = True
SETUP_SCENE = True
SEED = 1966
COLLECTION = "Mothman"

rng = random.Random(SEED)
SIDES = ((-1, "R"), (1, "L"))


def V(*a):
    return Vector(a)


# ───────────────────────── ПАЛИТРЫ И ТЕКСТУРЫ ─────────────────────────
def pal(*hexes):
    return [np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)] + [1], np.float32) for h in hexes]


FUR = pal("151317", "201d23", "2c2930", "3b363f", "504850", "6b5f61")
SKIN = pal("1a171a", "252024", "302a2e", "3d3539", "4b4145")
BONE = pal("5a4632", "8c7a5c", "b7a684", "d8cbaa")
CLAW = pal("070608", "0f0e11", "1b191f", "34303a")
MAW = pal("0c0102", "1e0307", "38070d", "5a0d14", "7c1a1c")
RED = pal("2a0000", "640000", "a80500", "e61200", "ff4a22", "ffd8b0")
WING = pal("171312", "241e1b", "342c26", "483d33", "605243", "857259", "a8916c")


def blank(w, h):
    col, glow = np.zeros((h, w, 4), np.float32), np.zeros((h, w, 4), np.float32)
    glow[..., 3] = 1
    return col, glow


def clampi(i, p):
    return p[max(0, min(len(p) - 1, int(i)))]


def strands(w, h, p=FUR, base=2.0):
    """Шерсть: отдельные пряди с тёмным корнем и светлым кончиком."""
    col, glow = blank(w, h)
    for y in range(h):
        for x in range(w):
            col[y, x] = clampi(base + rng.choice((-1, -1, 0, 0)), p)
    for _ in range(max(2, w * h // 5)):
        x, y, ln = rng.randrange(w), rng.randrange(-2, h), rng.randrange(3, 7)
        lean = rng.choice((0, 0, 0, 1, -1))
        for k in range(ln):
            xx, yy = x + (lean if k > ln // 2 else 0), y + k
            if 0 <= xx < w and 0 <= yy < h:
                col[yy, xx] = clampi(base - 1.5 + 3.2 * k / ln, p)
    return col, glow


def p_fur(w, h):
    return strands(w, h)


def p_skin(w, h):
    col, glow = blank(w, h)
    for y in range(h):
        for x in range(w):
            col[y, x] = clampi(2 + rng.choice((-1, 0, 0, 0, 1)), SKIN)
    for _ in range(w * h // 14):                      # складки
        x, y = rng.randrange(w), rng.randrange(h)
        for k in range(rng.randrange(2, 5)):
            if x + k < w:
                col[min(h - 1, y + k // 3), x + k] = SKIN[0]
                if y > 0:
                    col[y - 1, x + k] = SKIN[3]
    return col, glow


def p_rib(w, h):
    col, glow = p_skin(w, h)
    col[: max(1, h // 3), :] = SKIN[4]
    return col, glow


def p_claw(w, h):
    col, glow = blank(w, h)
    for y in range(h):
        for x in range(w):
            col[y, x] = clampi(1 + rng.choice((-1, 0, 0)), CLAW)
    col[:, max(0, w // 3)] = CLAW[3]
    return col, glow


def p_tooth(w, h):
    col, glow = blank(w, h)
    for y in range(h):
        for x in range(w):
            col[y, x] = clampi(2.2 + rng.choice((-1, 0, 0, 1)), BONE)
    return col, glow


def p_gullet(w, h):
    """Глотка: кольца мелких зубов, уходящие в темноту (видно при раскрытии)."""
    col, glow = blank(w, h)
    for y in range(h):
        for x in range(w):
            u, v = (x + .5) / w * 2 - 1, (y + .5) / h * 2 - 1
            d, a = math.hypot(u, v), math.atan2(v, u)
            col[y, x] = clampi(d * 3.6 + rng.choice((-1, 0, 0)), MAW)
            for ring, count in ((.82, 18), (.52, 13), (.27, 8)):
                if abs(d - ring + .07 * abs(math.sin(a * count / 2))) < .065:
                    col[y, x] = BONE[3 if ring > .8 else 2 if ring > .5 else 1]
            if d < .14:
                col[y, x] = MAW[0]
            if d > 1:
                col[y, x, 3] = 0
    return col, glow


def p_flesh(w, h):
    col, glow = blank(w, h)
    for y in range(h):
        for x in range(w):
            col[y, x] = clampi(2 + rng.choice((-1, -1, 0, 0, 1)) + (x % 3 == 0), MAW)
    return col, glow


def p_eye(w, h):
    """Фасеточный глаз: шахматные ячейки, тёмный край, блик."""
    col, glow = blank(w, h)
    for y in range(h):
        for x in range(w):
            u, v = (x + .5) / w - .5, (y + .5) / h - .5
            d = math.hypot(u, v) * 2
            i = 3.6 - d * 2.2 - (((x + (y // 2) % 2) % 2 == 0) or (y % 3 == 2)) * .9
            col[y, x] = clampi(i + .4, RED)
            glow[y, x] = col[y, x]
    gx, gy = max(0, w // 4), max(0, h // 4)
    col[gy, gx] = glow[gy, gx] = RED[5]
    if w > 5:
        col[gy, gx + 1] = col[gy + 1, gx] = glow[gy, gx + 1] = glow[gy + 1, gx] = RED[4]
    return col, glow


def p_face(w, h):
    col, glow = strands(w, h, base=1.6)
    for y in range(h):
        for x in range(w):
            u, v = (x + .5) / w, (y + .5) / h
            d = min(math.hypot(u - .22, v - .34), math.hypot(u - .78, v - .34))
            if d < .25:                                   # запавшие глазницы
                col[y, x] = FUR[0]
            elif d < .33:
                col[y, x] = clampi(4 + rng.choice((-1, 0, 0)), FUR)
    return col, glow


def p_tuft(w, h):
    """Клок меха: сплошной сверху, рваные острые пряди снизу."""
    col, glow = strands(w, h, base=2.2)
    ln = 0
    for x in range(w):
        ln = rng.randrange(h // 3, h // 2 + 1) if x % 3 != 1 else rng.randrange(2 * h // 3, h + 1)
        col[ln:, x, 3] = 0
    col[0, ::2, 3] = 0
    return col, glow


def p_feather(w, h):
    col, glow = blank(w, h)
    mid = w // 2
    for y in range(h):
        col[y, mid] = SKIN[4]
        if y % 2 == 0:
            reach = max(1, int(mid * math.sin(math.pi * (y + 1.5) / (h + 2)) ** .6))
            for k in range(1, reach + 1):
                for x in (mid - k, mid + k):
                    yy = y - k // 2
                    if 0 <= x < w and 0 <= yy < h:
                        col[yy, x] = SKIN[3] if k < reach - 1 else FUR[4]
    return col, glow


OUTLINE = {
    "fore": [(0, .42), (.25, .22), (.62, .03), (1, 0), (.95, .22), (.86, .34), (.90, .48),
             (.72, .60), (.70, .76), (.48, .72), (.36, .86), (.18, .70), (0, .62)],
    "hind": [(0, 0), (.35, .04), (.72, .16), (.88, .38), (.74, .46), (.82, .66), (.60, .68),
             (.56, 1.0), (.38, .78), (.24, .90), (.14, .60), (0, .30)],
}


def paint_wing(kind, w, h):
    pts = OUTLINE[kind]
    col, glow = blank(w, h)
    asp = h / w
    root = (0, .5) if kind == "fore" else (0, .12)
    spot, sr = ((.66, .28), .15) if kind == "fore" else ((.45, .42), .17)

    def inside(u, v):
        res = False
        for (x1, y1), (x2, y2) in zip(pts, pts[1:] + pts[:1]):
            if (y1 > v) != (y2 > v) and u < (x2 - x1) * (v - y1) / (y2 - y1) + x1:
                res = not res
        return res

    holes = [(rng.uniform(.3, .82), rng.uniform(.3, .68), rng.uniform(.015, .035)) for _ in range(6)]
    for y in range(h):
        for x in range(w):
            u, v = (x + .5) / w, (y + .5) / h
            if not inside(u, v) or any(math.hypot(u - a, (v - b) * asp) < r for a, b, r in holes):
                continue
            d = math.hypot(u - root[0], (v - root[1]) * asp)
            i = 2 + math.sin(d * 36 + math.sin(v * 19) * 1.6 + math.sin(u * 13)) * 1.25
            col[y, x] = clampi(i + rng.uniform(-.7, .9), WING)

    def line(a, b, color):
        n = int(max(w, h) * 1.5)
        for k in range(n + 1):
            u, v = a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n
            x, y = min(w - 1, int(u * w)), min(h - 1, int(v * h))
            if col[y, x, 3]:
                col[y, x] = color

    for tx, ty in pts[1:-1]:                              # прожилки
        mid = ((root[0] + tx) / 2, (root[1] + ty) / 2 - .05)
        line(root, mid, WING[0])
        line(mid, (tx, ty), WING[0])
        line(mid, (mid[0] + (tx - mid[0]) * .85, mid[1] + (ty - mid[1]) * .3 + .08), WING[1])

    solid = col[..., 3] > 0
    for y in range(h):
        for x in range(w):
            if not solid[y, x]:
                continue
            u, v = (x + .5) / w, (y + .5) / h
            near = solid[max(0, y - 1):y + 2, max(0, x - 1):x + 2]
            if u > .06 and (near.size < 9 or not near.all()):
                col[y, x] = WING[0]                       # тёмная кромка
            d = math.hypot(u - spot[0], (v - spot[1]) * asp) / sr
            if d < 1:                                     # пятно-"глаз"
                col[y, x] = WING[0] if d > .76 else WING[6] if d > .56 else WING[0]
                if d < .42:
                    col[y, x] = glow[y, x] = RED[2 if d > .25 else 3]
                    glow[y, x] = RED[1]
                    if math.hypot((u - spot[0]) / .028, (v - spot[1]) * asp / .062) < 1:
                        col[y, x], glow[y, x] = CLAW[0], (0, 0, 0, 1)
    return col, glow


# ───────────────────────── АТЛАС ─────────────────────────
class Atlas:
    """Складывает куски текстур; размер подбирается в конце."""

    def __init__(self):
        self.items = []

    def add(self, col, glow):
        self.items.append((col, glow))
        return len(self.items) - 1

    def pack(self):
        order = sorted(range(len(self.items)), key=lambda i: -self.items[i][0].shape[0])
        for size in (512, 1024, 2048):
            x = y = row = 0
            pos = {}
            for i in order:
                h, w = self.items[i][0].shape[:2]
                if x + w > size:
                    x, y, row = 0, y + row + 1, 0
                if y + h > size:
                    break
                pos[i] = (x, y, w, h)
                x, row = x + w + 1, max(row, h)
            else:
                col = np.zeros((size, size, 4), np.float32)
                glow = np.zeros((size, size, 4), np.float32)
                glow[..., 3] = 1
                for i, (x, y, w, h) in pos.items():
                    col[y:y + h, x:x + w], glow[y:y + h, x:x + w] = self.items[i]
                return size, pos, col, glow
        raise RuntimeError("Текстуры не помещаются в 2048")


atlas = Atlas()
BONES = {}             # имя: (родитель, начало, конец)
CUBES = []             # dict(bone, c, size, basis, faces)


def bone(name, parent, head, tail):
    BONES[name] = (parent, Vector(head), Vector(tail))


def rot(x=0, y=0, z=0):
    return (Matrix.Rotation(math.radians(z), 3, "Z") @ Matrix.Rotation(math.radians(y), 3, "Y")
            @ Matrix.Rotation(math.radians(x), 3, "X"))


# множитель яркости грани и вертикальный градиент — "запечённое" освещение
SHADE = {"front": 1.0, "back": .82, "left": .88, "right": .88, "top": 1.18, "bottom": .66}


def box(b, center, size, paint=p_fur, r=(0, 0, 0), basis=None, faces=None):
    size = tuple(round(s * 4) / 4 for s in size)
    w, d, h = (max(1, round(s * TEXEL)) for s in size)
    dims = {"front": (w, h), "back": (w, h), "left": (d, h), "right": (d, h), "top": (w, d), "bottom": (w, d)}
    ids = {}
    for name, (tw, th) in dims.items():
        col, glow = (faces or {}).get(name, paint)(tw, th)
        col = col.copy()
        ramp = np.linspace(1.08, .86, th)[:, None, None] if name not in ("top", "bottom") else 1
        if paint is not p_eye:
            col[..., :3] = np.clip(col[..., :3] * SHADE[name] * ramp, 0, 1)
        ids[name] = atlas.add(col, glow)
    CUBES.append(dict(bone=b, c=Vector(center), size=size, basis=basis or rot(*r), faces=ids))


def along(a, b):
    """Базис куба, у которого ось Z смотрит от b к a."""
    z = (Vector(a) - Vector(b)).normalized()
    ref = Vector((1, 0, 0)) if abs(z.x) < .9 else Vector((0, 1, 0))
    x = (ref - z * ref.dot(z)).normalized()
    return Matrix((x, z.cross(x), z)).transposed()


def limb(bn, a, b, w, d, paint=p_fur, over=.6):
    a, b = Vector(a), Vector(b)
    box(bn, (a + b) / 2, (w, d, (a - b).length + over), paint, basis=along(a, b))


def chain(bn, pts, widths, paint=p_fur, over=.5):
    for a, b, w in zip(pts, pts[1:], widths):
        limb(bn, a, b, w, w, paint, over)


def plane(b, top_center, width, down, painter, normal_hint=(0, -1, 0), pre=None):
    """Плоскость с прозрачностью: верхний край в top_center, свисает по вектору down."""
    down = Vector(down)
    z = -down.normalized()
    y = -Vector(normal_hint)
    y = (y - z * y.dot(z)).normalized()
    x = y.cross(z)
    length = round(down.length * 4) / 4
    tw, th = max(1, round(width * TEXEL)), max(1, round(length * TEXEL))
    col, glow = pre or painter(tw, th)
    CUBES.append(dict(bone=b, c=Vector(top_center) + down.normalized() * length / 2,
                      size=(width, 0, length), basis=Matrix((x, y, z)).transposed(),
                      faces={"front": atlas.add(col, glow)}))


def tuft(b, pos, out, width, length, lean=.55):
    out = Vector(out).normalized()
    down = (V(0, 0, -1) + out * lean + V(rng.uniform(-.12, .12), rng.uniform(-.12, .12), 0)).normalized()
    plane(b, pos, width, down * length * rng.uniform(.85, 1.15), p_tuft, out)


def ruff(b, center, rx, ry, count, width, length, lean=.6, skip_front=0.0):
    """Кольцо клочьев вокруг эллипса."""
    c = Vector(center)
    for i in range(count):
        a = 2 * math.pi * (i + rng.uniform(-.2, .2)) / count
        out = V(math.sin(a), math.cos(a), 0)
        if out.y < -skip_front:
            continue
        tuft(b, c + V(out.x * rx, out.y * ry, rng.uniform(-.5, .5)), out, width, length, lean)


# ───────────────────────── СБОРКА ─────────────────────────
def build():
    bone("root", None, (0, 0, 0), (0, 0, 6))
    bone("hips", "root", (0, 2, 24), (0, 0, 29))
    bone("chest", "hips", (0, 0, 29), (0, -3, 40))
    bone("head", "chest", (0, -4, 40), (0, -6, 48))

    # ── таз и впалый живот ──
    box("hips", (0, 1.6, 25), (7, 5.5, 5))
    for s, _ in SIDES:
        box("hips", (s * 3, 1.7, 24.5), (3.5, 4.5, 4.5), r=(0, s * 20, 0))
    box("hips", (0, 1.2, 28.5), (5, 3.5, 4), p_skin, r=(6, 0, 0))
    box("hips", (0, .5, 31.5), (6, 4, 3.5), p_skin, r=(14, 0, 0))

    # ── грудная клетка, горб, рёбра ──
    box("chest", (0, -.2, 34), (8.5, 5.5, 4), p_skin, r=(14, 0, 0))
    box("chest", (0, -.8, 37), (11.5, 7.5, 5), r=(18, 0, 0))
    box("chest", (0, -.6, 40), (13.5, 6.5, 3.5), r=(20, 0, 0))
    box("chest", (0, 1.6, 40.6), (9, 6, 4), r=(32, 0, 0))
    box("chest", (0, -3.6, 43), (5, 4.5, 4), r=(38, 0, 0))
    for i in range(4):
        z = 37.8 - i * 1.9
        for s, _ in SIDES:
            front = -5.1 + i * .7
            limb("chest", (s * .7, front, z - .9), (s * (3.9 - i * .25), front + .3, z), .8, .8, p_rib, .4)
            limb("chest", (s * (3.9 - i * .25), front + .3, z), (s * (5.4 - i * .5), -1.8, z + 1.1), .8, .8, p_rib, .4)
    limb("chest", (0, -5.3, 39), (0, -3.2, 31.5), 1.1, .8, p_rib)
    for s, _ in SIDES:
        limb("chest", (s * .8, -4.2, 41.6), (s * 7.6, -2.2, 41.4), .9, .9, p_rib)          # ключицы
    for i, (y, z) in enumerate([(4.3, 26), (3.6, 30), (4.2, 33.5), (5.2, 37), (5.6, 40.5), (4.6, 43)]):
        b = "hips" if z < 31 else "chest"
        box(b, (0, y - .5, z), (1.8, 1.8, 1.8), p_skin, r=(45, 0, 0))                   # позвонки
        limb(b, (0, y, z), (0, y + 1.6, z + .9), .9, .9, p_tooth, .2)
        limb(b, (0, y + 1.6, z + .9), (0, y + 2.1, z + 2.2), .5, .5, p_tooth, .2)

    # ── воротник и мех на теле ──
    ruff("chest", (0, -1.6, 43.8), 5.8, 4.4, 20, 4, 6, .8)
    ruff("chest", (0, -.2, 42.2), 7.6, 5.0, 24, 4.5, 6.5, .55)
    for x in (-4.5, -2.2, 0, 2.2, 4.5):
        tuft("chest", (x, -5.0 + abs(x) * .25, 40.6 - abs(x) * .1), (x * .1, -1, 0), 3, 4.2, .25)
    for s, _ in SIDES:
        for x, z, ln in ((7.6, 42.6, 6), (9.6, 41.4, 5.5)):
            for y in (-3.2, 1.2):
                tuft("chest", (s * x, y, z), (s * .7, y * .25, 0), 4, ln, .5)
    ruff("chest", (0, .8, 38.5), 6.3, 4.4, 14, 4, 5.5, .2, .25)
    ruff("hips", (0, 1.6, 26.5), 4.4, 3.2, 14, 3, 4.5, .35)
    for x in (-3.5, 0, 3.5):
        tuft("chest", (x, 4.6, 40), (0, 1, 0), 4, 7, .35)

    # ── голова ──
    box("head", (0, -6.6, 45.2), (11, 8, 8.5), faces={"front": p_face})
    box("head", (0, -6.2, 49.8), (8.5, 6.5, 1.5))
    box("head", (0, -7.0, 40.6), (8, 6, 1.5))
    box("head", (0, -2.4, 45), (8.5, 1.5, 6.5))
    for s, _ in SIDES:
        box("head", (s * 5.9, -6.4, 44.8), (1.2, 6, 6))
        # большой гранёный глаз из трёх кубов
        e = V(s * 3.15, -11.0, 45.9)
        box("head", e, (4.5, 1.6, 2.5), p_eye)
        box("head", e + V(0, .03, 0), (2.5, 1.65, 4.5), p_eye)
        box("head", e + V(0, -.25, 0), (3.5, 1.8, 3.5), p_eye)
        box("head", (s * 5.6, -10.8, 43.0), (1.2, 1, 1.2), p_eye)               # вторая пара
        limb("head", (s * .4, -11.6, 47.2), (s * 3.4, -11.9, 49.0), 1.4, 1.5)   # брови
        limb("head", (s * 3.4, -11.9, 49.0), (s * 6.0, -10.0, 49.6), 1.1, 1.2)
        for k, (x, z) in enumerate(((4.6, 49.5), (6.0, 47), (6.2, 43.5), (5.2, 41))):
            tuft("head", (s * x, -8 + k % 2, z), (s, -.15, 0), 3.5, 4.5, .9)
    ruff("head", (0, -5.6, 50.2), 3.8, 2.8, 9, 3, 3.5, 1.2, .4)

    # ── клюв и новый рот: сомкнутый зубчатый шов из двух жвал ──
    chain("head", [(0, -10.8, 44.6), (0, -12.6, 43.8), (0, -13.2, 42.4), (0, -12.9, 41.2)],
          (1.6, 1.1, .6), p_claw, .3)
    plane("head", (0, -10.75, 42.7), 6.4, (0, 0, -5.5), p_gullet)               # глотка внутри
    for i in range(12):                                                        # клыки по кругу
        a = 2 * math.pi * (i + .5) / 12
        rim = V(2.8 * math.sin(a), -10.85, 40.0 + 2.4 * math.cos(a))
        tip = rim.lerp(V(0, -10.9, 40.0), .5 if i % 2 else .34)
        limb("head", rim, rim.lerp(tip, .6), .45, .25, p_tooth, .1)
        limb("head", rim.lerp(tip, .6), tip, .25, .25, p_tooth, .1)
    for s, d in SIDES:
        m = "mandible_" + d
        bone(m, "head", (s * 3.5, -10.8, 40.4), (s * .3, -11.6, 40.4))
        for w, z, h in ((3.6, 41.7, 1.9), (3.1, 40.0, 1.6), (2.2, 38.5, 1.5)):   # сужается книзу
            box(m, (s * w / 2, -11.4, z), (w, .9, h), p_fur, faces={"back": p_flesh})
        limb(m, (s * 3.5, -11.2, 42.3), (s * 2.6, -11.3, 39.0), 1.0, 1.0, p_fur)
        limb(m, (s * 1.7, -11.5, 38.0), (s * .4, -11.9, 37.0), .8, .7, p_claw)     # крюк снизу
        for k in range(7):                                                        # иглы внахлёст
            z = 42.4 - k * .74 - (.37 if s > 0 else 0)
            ln = 1.7 if k % 3 == 1 else 1.1
            limb(m, (s * .55, -11.95, z), (s * (.55 - ln), -12.0, z - .2), .25, .25, p_tooth, .1)
        for k, (x, z) in enumerate(((3.6, 42.6), (3.2, 40.8), (2.4, 39.2))):
            tuft(m, (s * x, -11.7, z), (s, -.5, 0), 2.0, 3.0, .5)

    for s, d in SIDES:
        # ── усики ──
        a = "antenna_" + d
        pts = [V(s * 3, -7, 49.8), V(s * 5, -7.2, 53.5), V(s * 7.6, -5.8, 56.6), V(s * 11.2, -3.2, 58)]
        bone(a, "head", pts[0], pts[1])
        chain(a, pts, (.9, .7, .5), p_skin, .2)
        for p0, p1, wd in zip(pts, pts[1:], (4.5, 6, 4.5)):
            plane(a, p1, wd, p0 - p1, p_feather)

        # ── ноги ──
        hip, knee = V(s * 3.2, 2, 24), V(s * 4.6, -4.5, 15)
        hock, foot = V(s * 4.6, 4, 6), V(s * 4.8, 0, 1.2)
        th, sh, ft = "thigh_" + d, "shin_" + d, "foot_" + d
        bone(th, "hips", hip, knee)
        bone(sh, th, knee, hock)
        bone(ft, sh, hock, foot)
        chain(th, [hip, hip.lerp(knee, .55) + V(0, -.3, 0), knee], (4.6, 3.4), p_fur, 1.0)
        box(sh, knee, (2.6, 2.8, 2.6), p_skin, r=(45, 0, 0))
        chain(sh, [knee, knee.lerp(hock, .45) + V(0, .5, 0), hock], (3.0, 1.9), p_fur, .8)
        box(ft, hock, (2.2, 2.2, 2.2), p_skin, r=(30, 0, 0))
        chain(ft, [hock, foot], (1.8,), p_skin)
        box(ft, foot + V(0, -.5, -.1), (3.4, 3, 1.8), p_skin)
        for y, z, ln in ((-3.2, 21, 5), (1.8, 19.5, 5.5)):
            tuft(th, (s * 6, y, z), (s, y * .15, 0), 4, ln, .25)
            tuft(th, (s * 3.8, y - 1.6 if y < 0 else y + 1.6, z), (0, y, 0), 4, ln, .25)
        tuft(sh, (s * 4.7, .9, 11.5), (0, 1, 0), 2.5, 4.5, .4)
        for t in (-1, 0, 1):
            p0 = foot + V(t * 1.2, -1.5, -.1)
            p1 = p0 + V(t * 1.0, -2.3, .5)
            p2 = p1 + V(t * .9, -2.0, -.9)
            chain(ft, [p0, p1, p2], (1.2, .9), p_skin, .3)
            chain(ft, [p2, p2 + V(t * .3, -1.4, .1), p2 + V(t * .5, -2.0, -.8)], (.7, .4), p_claw, .2)
        chain(ft, [foot + V(0, 1, 0), foot + V(0, 3.2, 0), foot + V(0, 4.2, -.9)], (1.1, .6), p_claw, .2)

        # ── руки ──
        shl, elbow, wrist = V(s * 8.5, -1, 40), V(s * 13, 1.5, 26), V(s * 13.5, -4, 12)
        arm, fore, hand = "arm_" + d, "forearm_" + d, "hand_" + d
        bone(arm, "chest", shl, elbow)
        bone(fore, arm, elbow, wrist)
        bone(hand, fore, wrist, wrist + V(0, -1, -4))
        box(arm, shl + V(-s * .6, 0, -.2), (4.6, 4.8, 4.6), r=(10, s * 25, 0))
        box(arm, shl + V(-s * .6, 0, -.2), (3.8, 5.2, 3.8), r=(10, s * 70, 0))
        chain(arm, [shl, shl.lerp(elbow, .5), elbow], (3.3, 2.4), p_fur, .8)
        box(fore, elbow, (2.6, 2.8, 2.6), p_skin, r=(45, 0, 0))
        chain(fore, [elbow, elbow.lerp(wrist, .22), elbow.lerp(wrist, .6), wrist], (2.4, 3.2, 1.9), p_fur, .7)
        for t, ln in ((.05, 4), (.3, 6.5), (.52, 5.5)):
            p = elbow.lerp(wrist, t)
            tuft(fore, p + V(s * 1.2, .8, 0), (s * .5, 1, 0), 3.5, ln, .45)
        tuft(arm, shl + V(s * 2, .5, -2), (s, .3, 0), 4, 6, .35)
        box(hand, wrist + V(0, -.5, -1.6), (3.4, 2.0, 3.4), p_skin, r=(-15, 0, 0))
        fingers = [(V((i - 1) * 1.2, -.9, -2.8), V((i - 1) * .8, -1.7, -ln), V((i - 1) * .2, .2, -2.6))
                   for i, ln in enumerate((4.0, 5.0, 4.4))]
        fingers.append((V(-s * 1.6, -.6, -.9), V(-s * 1.1, -1.6, -2.6), V(0, -.2, -1.8)))
        for base, m1, m2 in fingers:
            p0 = wrist + base
            p1 = p0 + m1 * .55 + V(0, -.6, 0)
            p2 = p0 + m1
            p3 = p2 + m2
            chain(hand, [p0, p1, p2, p3], (1.1, .85, .7), p_skin, .25)
            box(hand, p1, (1.25, 1.25, 1.25), p_skin, r=(45, 0, 0))
            chain(hand, [p3, p3 + V(0, -.2, -1.6), p3 + V(0, .8, -2.7)], (.6, .35), p_claw, .2)

        # ── крылья: по 3 сегмента с нарастающим изгибом ──
        for kind, top, ry, span, height, sweeps in (
                ("fore", 57, 4.6, 40, 36, (16, 27, 42)), ("hind", 34, 5.4, 28, 31, (10, 20, 32))):
            cuts = (0, .36, .68, 1.0)
            tw, th_ = round(span * TEXEL), round(height * TEXEL)
            col, glow = WINGS[kind]
            start = V(s * 2.5, ry, top)
            parent = "chest"
            for k in range(3):
                a0, a1 = cuts[k], cuts[k + 1]
                x0, x1 = round(a0 * tw), round(a1 * tw)
                width = (x1 - x0) / TEXEL
                c, sn = math.cos(math.radians(sweeps[k])), math.sin(math.radians(sweeps[k]))
                u = V(s * c, sn, 0)
                name = f"wing_{kind}_{d}" + ("" if k == 0 else f"_{k + 1}")
                pivot = V(start.x, start.y, 39 if kind == "fore" else 33)
                bone(name, parent, pivot, pivot + u * width)
                part = (col[:, x0:x1], glow[:, x0:x1])
                if s < 0:
                    part = tuple(p[:, ::-1] for p in part)
                plane(name, start + u * width / 2, width, (0, 0, -height), None,
                      (s * sn, -c, 0), pre=part)

                def edge(a, b):
                    return start + u * span * (a - a0) + V(0, 0, -height * b)

                if kind == "fore":                                      # костяк крыла
                    spine = [(0, .42), (.25, .22), (.36, .17), (.62, .03), (.68, .025), (1, 0)]
                    seg = [(spine[0], spine[1], spine[2]), (spine[2], spine[3], spine[4]),
                           (spine[4], spine[5])][k]
                    pts = [edge(*q) for q in seg]
                    if k == 0:
                        pts[0] = V(s * 2.5, ry, 40)
                    chain(name, pts, [(1.6, 1.3), (1.1, .9), (.7,)][k], p_skin, .5)
                    if k < 2:
                        p = pts[-1]
                        chain(name, [p, p + V(s * .4, -.6, 2.2), p + V(s * 1.6, -1.2, 3.0)],
                              (.8, .45), p_claw, .2)
                start = start + u * width
                parent = name


# ───────────────────────── МЕШ И СКЕЛЕТ В BLENDER ─────────────────────────
# порядок углов: низ-лево, низ-право, верх-право, верх-лево (вид снаружи)
CORNERS = {
    "front": [(-1, -1, -1), (1, -1, -1), (1, -1, 1), (-1, -1, 1)],
    "back": [(1, 1, -1), (-1, 1, -1), (-1, 1, 1), (1, 1, 1)],
    "right": [(-1, 1, -1), (-1, -1, -1), (-1, -1, 1), (-1, 1, 1)],
    "left": [(1, -1, -1), (1, 1, -1), (1, 1, 1), (1, -1, 1)],
    "top": [(1, 1, 1), (-1, 1, 1), (-1, -1, 1), (1, -1, 1)],
    "bottom": [(1, -1, -1), (-1, -1, -1), (-1, 1, -1), (1, 1, -1)],
}


def clear_previous():
    col = bpy.data.collections.get(COLLECTION)
    if col:
        for ob in list(col.objects):
            bpy.data.objects.remove(ob, do_unlink=True)
        bpy.data.collections.remove(col)
    for name in ("Cube", "Light", "Camera"):
        ob = bpy.data.objects.get(name)
        if ob:
            bpy.data.objects.remove(ob, do_unlink=True)
    col = bpy.data.collections.new(COLLECTION)
    bpy.context.scene.collection.children.link(col)
    return col


def image(name, data):
    old = bpy.data.images.get(name)
    if old:
        bpy.data.images.remove(old)
    n = data.shape[0]
    img = bpy.data.images.new(name, n, n, alpha=True)
    img.pixels.foreach_set(np.ascontiguousarray(data[::-1]).ravel())
    img.pack()
    return img


def material(tex, glow):
    mat = bpy.data.materials.new("Mothman_Mat")
    mat.use_nodes = True
    nt = mat.node_tree
    bsdf = next(n for n in nt.nodes if n.type == "BSDF_PRINCIPLED")
    nodes = []
    for img in (tex, glow):
        node = nt.nodes.new("ShaderNodeTexImage")
        node.image, node.interpolation = img, "Closest"
        nodes.append(node)
    nt.links.new(nodes[0].outputs["Color"], bsdf.inputs["Base Color"])
    nt.links.new(nodes[0].outputs["Alpha"], bsdf.inputs["Alpha"])
    nt.links.new(nodes[1].outputs["Color"], bsdf.inputs["Emission Color"])
    bsdf.inputs["Emission Strength"].default_value = EYE_GLOW
    bsdf.inputs["Roughness"].default_value = .9
    bsdf.inputs["Specular IOR Level"].default_value = .12
    mat.surface_render_method = "DITHERED"
    return mat


def make_rig(col):
    arm = bpy.data.armatures.new("Mothman_Rig")
    rig = bpy.data.objects.new("Mothman_Rig", arm)
    col.objects.link(rig)
    bpy.context.view_layer.objects.active = rig
    bpy.ops.object.mode_set(mode="EDIT")
    for name, (parent, head, tail) in BONES.items():
        eb = arm.edit_bones.new(name)
        eb.head, eb.tail = head * PX, tail * PX
        if parent:
            eb.parent = arm.edit_bones[parent]
    bpy.ops.object.mode_set(mode="OBJECT")
    arm.display_type = "STICK"
    return rig


def rect_uv(rect, size):
    x, y, w, h = rect
    u0, u1, v0, v1 = x / size, (x + w) / size, 1 - (y + h) / size, 1 - y / size
    return [u0, v0, u1, v0, u1, v1, u0, v1]


def make_meshes(col, rig, mat, size, pos):
    for bname in BONES:
        verts, faces, uvs = [], [], []
        for cube in (c for c in CUBES if c["bone"] == bname):
            half = [s / 2 for s in cube["size"]]
            for fname, idx in cube["faces"].items():
                n = len(verts)
                verts += [(cube["c"] + cube["basis"] @ V(*(k * h for k, h in zip(corner, half)))) * PX
                          for corner in CORNERS[fname]]
                faces.append((n, n + 1, n + 2, n + 3))
                uvs += rect_uv(pos[idx], size)
        if not faces:
            continue
        me = bpy.data.meshes.new("mm_" + bname)
        me.from_pydata(verts, [], faces)
        me.uv_layers.new(name="UVMap").data.foreach_set("uv", uvs)
        me.materials.append(mat)
        me.update()
        ob = bpy.data.objects.new("mm_" + bname, me)
        col.objects.link(ob)
        ob.parent = rig
        ob.vertex_groups.new(name=bname).add(range(len(verts)), 1.0, "REPLACE")
        ob.modifiers.new("Armature", "ARMATURE").object = rig


# ───────────────────────── АНИМАЦИЯ ─────────────────────────
def animation_keys():
    """{кость: {кадр: (x, y, z)}} — повороты вокруг мировых осей Blender, градусы."""
    keys = {}

    def key(b, f, x=0, y=0, z=0):
        keys.setdefault(b, {})[f] = (x, y, z)

    for f, k in ((1, 0), (25, 1), (49, 0), (73, 1), (97, 0)):
        key("chest", f, x=k * 3)
        for s, d in SIDES:
            key("arm_" + d, f, y=-s * k * 2.5)
            key("forearm_" + d, f, x=-k * 3)
            key("wing_fore_" + d, f, z=s * (k * 10 - 3))
            key(f"wing_fore_{d}_2", f, z=s * k * 6)
            key(f"wing_fore_{d}_3", f, z=s * k * 7)
            key("wing_hind_" + d, f, z=s * (k * 7 - 2))
            key(f"wing_hind_{d}_2", f, z=s * k * 4)
            key("antenna_" + d, f, x=k * 8, y=s * k * 4)
            key("hand_" + d, f, x=k * 7)
    for f, t in ((1, 0), (38, 0), (41, 28), (64, 28), (66, -6), (69, 0), (97, 0)):
        key("head", f, y=t)
    # шов раскрывается: жвалы расходятся в стороны
    for f, o in ((1, 0), (38, 0), (43, 62), (47, 48), (51, 72), (55, 56), (62, 68), (68, 0), (97, 0)):
        for s, d in SIDES:
            key("mandible_" + d, f, z=s * o, y=-s * o * .22)
    return keys


def animate(rig, keys):
    scene = bpy.context.scene
    scene.frame_start, scene.frame_end, scene.render.fps = 1, 96, 24
    for name, frames in keys.items():
        pb = rig.pose.bones[name]
        rest = pb.bone.matrix_local.to_3x3()
        pb.rotation_mode = "QUATERNION"
        for f, r in frames.items():
            pb.rotation_quaternion = (rest.inverted() @ rot(*r) @ rest).to_quaternion()
            pb.keyframe_insert("rotation_quaternion", frame=f)
    action = rig.animation_data.action                 # линейные ключи, как в Blockbench
    curves = getattr(action, "fcurves", None) or [
        fc for layer in action.layers for strip in layer.strips
        for bag in strip.channelbags for fc in bag.fcurves]
    for fc in curves:
        for kp in fc.keyframe_points:
            kp.interpolation = "LINEAR"
    scene.frame_set(1)


# ───────────────────────── ЭКСПОРТ (формат Bedrock / Blockbench) ─────────────────────────
TO_BB = Matrix(((-1, 0, 0), (0, 0, 1), (0, 1, 0)))     # оси Blender -> оси Blockbench
FACE_NAMES = {"front": "north", "back": "south", "right": "east", "left": "west",
              "top": "up", "bottom": "down"}


def num(v):
    v = round(float(v), 3)
    return 0 if v == 0 else v


def file_rotation(matrix):
    e = (TO_BB @ matrix @ TO_BB.transposed()).to_euler("XYZ")
    return [num(-math.degrees(e.x)), num(-math.degrees(e.y)), num(math.degrees(e.z))]


def swap(v):
    return [num(v[0]), num(v[2]), num(v[1])]


def face_uv(rect, fname):
    x, y, w, h = rect
    if fname in ("top", "bottom"):
        return {"uv": [x + w, y + h], "uv_size": [-w, -h]}
    return {"uv": [x, y], "uv_size": [w, h]}


def export(folder, size, pos, tex, glow, keys):
    os.makedirs(folder, exist_ok=True)
    bones = []
    for name, (parent, head, _) in BONES.items():
        entry = {"name": name, "pivot": swap(head)}
        if parent:
            entry["parent"] = parent
        cubes = []
        for c in (c for c in CUBES if c["bone"] == name):
            s = c["size"]
            cube = {"origin": swap(c["c"] - V(*s) / 2), "size": swap(s)}
            angles = file_rotation(c["basis"])
            if any(angles):
                cube["pivot"], cube["rotation"] = swap(c["c"]), angles
            uv = {FACE_NAMES[f]: face_uv(pos[i], f) for f, i in c["faces"].items()}
            if s[1] == 0:                    # обратная сторона плоскости — зеркально
                x, y, w, h = pos[c["faces"]["front"]]
                uv["south"] = {"uv": [x + w, y], "uv_size": [-w, h]}
            cube["uv"] = uv
            cubes.append(cube)
        if cubes:
            entry["cubes"] = cubes
        bones.append(entry)
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.mothman", "texture_width": size, "texture_height": size,
                        "visible_bounds_width": 8, "visible_bounds_height": 5,
                        "visible_bounds_offset": [0, 2, 0]},
        "bones": bones}]}
    anim = {"format_version": "1.8.0", "animations": {"animation.mothman.idle": {
        "loop": True, "animation_length": 4.0, "bones": {
            b: {"rotation": {f"{(f - 1) / 24:.4f}": file_rotation(rot(*r)) for f, r in sorted(fr.items())}}
            for b, fr in keys.items()}}}}
    for fname, data in (("mothman.geo.json", geo), ("mothman.animation.json", anim)):
        with open(os.path.join(folder, fname), "w", encoding="utf-8") as fh:
            json.dump(data, fh, separators=(",", ":"))
    for img, fname in ((tex, "mothman.png"), (glow, "mothman_glowmask.png")):
        out = img.copy()
        if "glow" in fname:                  # маска свечения: чёрное -> прозрачное
            px = np.array(out.pixels[:], np.float32).reshape(-1, 4)
            px[:, 3] = (px[:, :3].max(axis=1) > .01).astype(np.float32)
            out.pixels.foreach_set(px.ravel())
        out.filepath_raw, out.file_format = os.path.join(folder, fname), "PNG"
        out.save()
        bpy.data.images.remove(out)
    print("Экспорт:", folder)


# ───────────────────────── СЦЕНА ─────────────────────────
def setup_scene(col):
    scene = bpy.context.scene
    world = scene.world or bpy.data.worlds.new("World")
    scene.world = world
    world.use_nodes = True
    bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
    bg.inputs["Color"].default_value = (.06, .075, .1, 1)
    scene.view_settings.view_transform = "Standard"
    target = V(0, 0, 1.85)

    def aim(ob, p):
        ob.location = p
        ob.rotation_euler = (target - Vector(p)).to_track_quat("-Z", "Y").to_euler()
        col.objects.link(ob)

    for name, p, energy, color, sz in (
            ("Key", (-3.5, -4.5, 5), 620, (.86, .9, 1.0), 1.5), ("Fill", (4, -3, 1.2), 270, (.6, .68, 1.0), 3),
            ("Rim", (2.5, 3.5, 4.5), 420, (.65, .72, 1.0), 1), ("Rim2", (-3.5, 3, 2), 200, (1.0, .5, .4), 1)):
        light = bpy.data.lights.new("MM_" + name, "AREA")
        light.energy, light.color, light.size = energy, color, sz
        aim(bpy.data.objects.new("MM_" + name, light), p)
    cam = bpy.data.cameras.new("MM_Camera")
    cam.lens = 55
    cam_ob = bpy.data.objects.new("MM_Camera", cam)
    aim(cam_ob, (-2.9, -8.2, 2.0))
    scene.camera = cam_ob
    scene.render.resolution_x = scene.render.resolution_y = 1200


WINGS = {}


def main():
    if bpy.context.object and bpy.context.object.mode != "OBJECT":
        bpy.ops.object.mode_set(mode="OBJECT")
    col = clear_previous()
    WINGS["fore"] = paint_wing("fore", 40 * TEXEL, 36 * TEXEL)
    WINGS["hind"] = paint_wing("hind", 28 * TEXEL, 31 * TEXEL)
    build()
    size, pos, tex_data, glow_data = atlas.pack()
    tex, glow = image("mothman_texture", tex_data), image("mothman_glow", glow_data)
    rig = make_rig(col)
    make_meshes(col, rig, material(tex, glow), size, pos)
    keys = animation_keys()
    animate(rig, keys)
    if EXPORT:
        base = bpy.path.abspath("//") if bpy.data.filepath else os.path.expanduser("~")
        export(os.path.join(base, "mothman_export"), size, pos, tex, glow, keys)
    if SETUP_SCENE:
        setup_scene(col)
    print(f"Mothman готов: {len(CUBES)} кубов и плоскостей, {len(BONES)} костей, текстура {size}x{size}")


main()
