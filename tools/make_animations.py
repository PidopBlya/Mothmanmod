"""Adds the state animations to mothman.animation.json. Run: python3 tools/make_animations.py
Angles are (x, y, z) in degrees: model faces -Y, Z is up.
 x+ leans forward (limbs hanging down swing back), y: s*-angle spreads a limb outward, z: s*angle folds a wing back."""
import json, math, os

PATH = os.path.join(os.path.dirname(__file__), "..", "common/src/main/resources/assets/mothman/animations/entity/mothman.animation.json")


def mat(x, y, z):
    cx, sx, cy, sy, cz, sz = (f(math.radians(a)) for a in (x, y, z) for f in (math.cos, math.sin))
    return [[cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx],
            [sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx],
            [-sy, cy * sx, cy * cx]]


def file_rot(x, y, z):
    """world-axis rotation -> Bedrock keyframe values"""
    m = mat(x, y, z)
    t = [[-1, 0, 0], [0, 0, 1], [0, 1, 0]]
    mul = lambda a, b: [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    r = mul(mul(t, m), [list(c) for c in zip(*t)])
    b = math.asin(max(-1, min(1, -r[2][0])))
    a = math.atan2(r[2][1], r[2][2])
    c = math.atan2(r[1][0], r[0][0])
    return [round(-math.degrees(a), 3) + 0, round(-math.degrees(b), 3) + 0, round(math.degrees(c), 3) + 0]


def anim(length, frames, loop=True, step=0.05):
    """frames: [(time, {bone: (x,y,z)}, root_offset_or_None)] ; smooth-interpolated and baked."""
    bones = sorted({b for _, p, *_ in frames for b in p})
    n = max(1, round(length / step))
    out = {b: {"rotation": {}} for b in bones}
    pos = {}
    for i in range(n + 1):
        t = length * i / n
        k = max(j for j, f in enumerate(frames) if f[0] <= t + 1e-6)
        a, z = frames[k], frames[min(k + 1, len(frames) - 1)]
        u = 0 if z[0] == a[0] else (t - a[0]) / (z[0] - a[0])
        u = u * u * (3 - 2 * u)
        key = f"{t:.4f}"
        for b in bones:
            va, vz = a[1].get(b, (0, 0, 0)), z[1].get(b, (0, 0, 0))
            out[b]["rotation"][key] = file_rot(*(p + (q - p) * u for p, q in zip(va, vz)))
        oa = a[2] if len(a) > 2 else (0, 0, 0)
        oz = z[2] if len(z) > 2 else (0, 0, 0)
        o = [p + (q - p) * u for p, q in zip(oa, oz)]        # Blender (x, y, z)
        pos[key] = [round(o[0], 3), round(o[2], 3), round(o[1], 3)]
    if any(any(v) for v in pos.values()):
        out.setdefault("root", {})["position"] = pos
    data = {"animation_length": length, "bones": out}
    data["loop"] = True if loop else "hold_on_last_frame"
    return data


def both(**parts):
    """mirrored pose: values given for the left side (+X), right side mirrored."""
    pose = {}
    for name, (x, y, z) in parts.items():
        pose[name + "_L"] = (x, y, z)
        pose[name + "_R"] = (x, -y, -z)
    return pose


def wings(fold, lift=0, tip=1.0, hind=None):
    """fold: z-angle back; lift: flap (negative y raises the tip)."""
    h = fold * .8 if hind is None else hind
    p = {}
    for bone, f, l in (("wing_fore", fold, lift), ("wing_hind", h, lift * .7)):
        for s, d in ((1, "L"), (-1, "R")):
            p[f"{bone}_{d}"] = (0, -s * l, s * f)
            p[f"{bone}_{d}_2"] = (0, -s * l * .4 * tip, s * f * .25)
            p[f"{bone}_{d}_3"] = (0, -s * l * .4 * tip, s * f * .25)
    return p


def P(*dicts, **extra):
    out = {}
    for d in dicts:
        out.update(d)
    out.update(extra)
    return out


MOUTH = lambda o: {"mandible_L": (0, -o * .22, o), "mandible_R": (0, o * .22, -o)}
A = {}

# ── полёт: медленное парение высоко в небе ──
def soar(lift, bob):
    return (P(wings(8, lift), both(arm=(28, -8, 0), forearm=(-20, 0, 0), thigh=(25, 0, 0), shin=(20, 0, 0), foot=(35, 0, 0)),
              chest=(8, 0, 0), hips=(12, 0, 0), head=(-28, 0, 0), root=(58, 0, 0)), (0, 10, 6 + bob))
A["glide"] = anim(3.0, [(0, *soar(12, 0)), (1.1, *soar(30, 1.5)), (1.7, *soar(-24, -1.5)), (3.0, *soar(12, 0))])

# ── пикирование: крылья сложены, когти вперёд ──
def dive(shake):
    return (P(wings(62 + shake, 26), both(arm=(-135, -18, 0), forearm=(-18, 0, 0), hand=(-30, 0, 0),
              thigh=(-20, -6, 0), shin=(10, 0, 0), foot=(-25, 0, 0)), MOUTH(64),
              chest=(10, 0, 0), head=(-45, 0, 0), root=(62, 0, 0)), (0, 10, 6))
A["dive"] = anim(0.4, [(0, *dive(0)), (0.2, *dive(7)), (0.4, *dive(0))])

# ── в окне: пригнулся, ладонь на стекле, медленно склоняет голову ──
def peek(tilt, mouth, lean):
    return (P(wings(74, -6), both(thigh=(-55, -10, 0), shin=(95, 0, 0), foot=(-40, 0, 0)), MOUTH(mouth),
              root=(0, 0, 0), hips=(12, 0, 0), chest=(30 + lean, 0, 0), head=(-42 - lean, tilt, 0),
              arm_L=(-28, -24, 0), forearm_L=(-112, 0, 0), hand_L=(-22, 0, 0),
              arm_R=(-12, 8, 0), forearm_R=(-20, 0, 0)), (0, 2, -8))
A["peek"] = anim(6.0, [(0, *peek(0, 0, 0)), (1.6, *peek(0, 0, 0)), (2.6, *peek(34, 0, 2)), (4.0, *peek(34, 0, 2)),
                       (4.15, *peek(-12, 46, 8)), (4.5, *peek(-10, 0, 6)), (6.0, *peek(0, 0, 0))])

# ── стук: три удара костяшками (на 0.25, 0.5 и 0.75 с) ──
def knock(a, tilt=0, lean=0):
    return (P(wings(70, -4), both(shin=(8, 0, 0)), chest=(12 + lean, 0, 0), head=(-6, tilt, 0),
              arm_R=(-24 - a * .3, 10, 14), forearm_R=(-128 + a * .7, 0, 0), hand_R=(-20 + a * .5, 0, 0),
              arm_L=(6, -4, 0)), (0, 0, 0))
A["knock"] = anim(1.2, [(0, *knock(0)), (0.15, *knock(0)), (0.25, *knock(42, 4, 3)), (0.35, *knock(0, 4)),
                        (0.5, *knock(44, 8, 4)), (0.6, *knock(0, 8)), (0.75, *knock(48, 12, 5)), (0.9, *knock(0, 6)),
                        (1.2, *knock(0))])
A["wait_door"] = anim(3.0, [(0, *knock(-4, 0)), (1.0, *knock(-4, 30, 10)), (2.2, *knock(-4, 30, 10)), (3.0, *knock(-4, 0))])

# ── скрежет окна: когти медленно тянутся сверху вниз по стеклу ──
def scrape(arm, fore, tilt, mouth=0, jit=0):
    return (P(wings(72, -5), both(thigh=(-40, -8, 0), shin=(70, 0, 0), foot=(-30, 0, 0)), MOUTH(mouth),
              hips=(8, 0, 0), chest=(22, 0, jit), head=(-30, tilt, 0),
              arm_R=(arm * .62, 16, 10), forearm_R=(fore - 58 + jit, 0, 0), hand_R=(-18 + jit * 2, 0, 0),
              arm_L=(-22, -24, 0), forearm_L=(-108, 0, 0), hand_L=(-20, 0, 0)), (0, 2, -6))
A["scratch"] = anim(2.0, [(0, *scrape(-135, -30, 14)), (0.3, *scrape(-125, -34, 18, 12, 3)),
                          (0.55, *scrape(-108, -38, 22, 20, -3)), (0.8, *scrape(-90, -42, 24, 24, 3)),
                          (1.05, *scrape(-72, -44, 20, 16, -3)), (1.3, *scrape(-58, -40, 12)),
                          (2.0, *scrape(-135, -30, 14))])

# ── убийство животного (4 с): присел → схватил → поднял → рвёт → замер и смотрит ──
crouch = dict(both(thigh=(-62, -12, 0), shin=(108, 0, 0), foot=(-46, 0, 0)))
def grab_pose(arm, fore, chest, head, mouth, tilt=0, legs=True, z=-9, spread=10, wing=30, twist=0):
    return (P(wings(62 - wing, wing), crouch if legs else both(thigh=(-8, 0, 0), shin=(12, 0, 0)), MOUTH(mouth),
              chest=(chest, 0, twist), head=(head, tilt, twist),
              arm_L=(arm, spread, 0), arm_R=(arm, -spread, 0), forearm_L=(fore, 0, 0), forearm_R=(fore, 0, 0),
              hand_L=(-25, 0, 0), hand_R=(-25, 0, 0)), (0, 0, z if legs else 0))
A["kill"] = anim(4.0, [
    (0.0, *grab_pose(10, -10, 20, -15, 0, z=-4)),
    (0.4, *grab_pose(30, -40, 34, -30, 30, z=-12, spread=-12, wing=10)),      # замах
    (0.6, *grab_pose(-70, -18, 42, -30, 60, z=-11, spread=0, wing=45)),       # бросок
    (0.8, *grab_pose(-58, -40, 34, -20, 30, z=-9, spread=14)),                # сжал
    (1.4, *grab_pose(-42, -68, 0, 14, 20, legs=False, spread=15, wing=55)),   # поднял
    (1.7, *grab_pose(-38, -76, 10, 22, 70, 20, legs=False, spread=15, wing=50)),
    (1.85, *grab_pose(-36, -80, 16, 28, 8, -22, legs=False, spread=16, twist=14)),   # укус
    (2.05, *grab_pose(-38, -76, 8, 16, 60, 24, legs=False, spread=12, twist=-16)),   # рвёт
    (2.25, *grab_pose(-35, -80, 18, 26, 10, -24, legs=False, spread=14, twist=16)),
    (2.45, *grab_pose(-40, -74, 8, 18, 66, 18, legs=False, spread=12, twist=-12)),
    (2.9, *grab_pose(-20, -30, 38, 6, 20, z=-13)),                            # бросил
    (3.3, *grab_pose(-6, -20, 30, -34, 0, z=-12)),
    (4.0, *grab_pose(-6, -20, 26, -30, 0, 36, z=-12)),                        # смотрит на тебя
], loop=False)
A["eat"] = anim(1.2, [(0, *grab_pose(-34, -54, 52, -4, 50, 8, z=-13)), (0.3, *grab_pose(-30, -66, 58, 8, 4, -10, z=-14)),
                      (0.6, *grab_pose(-34, -54, 50, -10, 58, 6, z=-13)), (0.9, *grab_pose(-30, -68, 57, 6, 0, -8, z=-14)),
                      (1.2, *grab_pose(-34, -54, 52, -4, 50, 8, z=-13))])

# ── пещера: висит вниз головой, как летучая мышь, закутавшись в крылья ──
HANG_H = 47
def cocoon(breathe, open_=0.0, look=0.0, tilt=0.0):
    p = {}
    fold = 1 - open_
    for s, d in ((1, "L"), (-1, "R")):
        # крылья обёрнуты вперёд вокруг тела
        p[f"wing_fore_{d}"] = (0, s * 4 * fold, s * (-62 * fold + 8) + s * breathe)
        p[f"wing_fore_{d}_2"] = (0, 0, -s * 52 * fold)
        p[f"wing_fore_{d}_3"] = (0, 0, -s * 46 * fold)
        p[f"wing_hind_{d}"] = (0, 0, s * (-50 * fold))
        p[f"wing_hind_{d}_2"] = (0, 0, -s * 50 * fold)
        p[f"wing_hind_{d}_3"] = (0, 0, -s * 40 * fold)
    return (P(p, both(arm=(-28, 7, 0), forearm=(-118, 0, 0), hand=(-20, 0, 0), thigh=(-16, 3, 0), shin=(26, 0, 0), foot=(46, 0, 0),
                      antenna=(40, 0, 0)), root=(0, 180, 0), chest=(8 + breathe * .4, 0, 0),
              head=(14 - look, tilt, 0)), (0, 0, HANG_H))
A["hang"] = anim(4.0, [(0, *cocoon(0)), (2.0, *cocoon(5)), (4.0, *cocoon(0))])
A["hang_look"] = anim(3.0, [(0, *cocoon(0, 0.0, 0)), (0.6, *cocoon(2, .34, 30, 0)), (1.4, *cocoon(2, .34, 30, 40)),
                            (2.0, *cocoon(2, .34, 34, -35)), (3.0, *cocoon(0, .34, 30, 0))])

def falling(roll, pitch, height, spread, mouth):
    return (P(wings(62 - spread, spread), both(arm=(-60, -55, 0), forearm=(-40, 0, 0), thigh=(-30, -20, 0), shin=(45, 0, 0)),
              MOUTH(mouth), root=(pitch, roll, 0), head=(-20, 0, 0)), (0, 0, height))
A["drop"] = anim(0.9, [(0, *cocoon(0, .34, 30, 0)), (0.2, *falling(150, 10, 44, 50, 70)), (0.55, *falling(30, 25, 10, 40, 70)),
                       (0.9, *falling(0, 14, 0, 0, 40))], loop=False)

# ── лаз в 2 блока: присел и подтягивает себя обеими руками ──
def pull(arm, fore, lean, thigh, shin, surge, bob):
    return (P(wings(40, -8), both(arm=(arm, -10, 0), forearm=(fore, 0, 0), hand=(-10, 0, 0),
              thigh=(thigh, -16, 0), shin=(shin, 0, 0), foot=(thigh * -.2 - shin * .45, 0, 0), antenna=(55, 0, 0)),
              hips=(18, 0, 0), chest=(lean, 0, 0), head=(-lean - 14, 0, 0)), (0, surge, -18.5 + bob))
reach, plant, drag = pull(-158, -18, 56, -88, 128, 4, 1), pull(-142, -36, 62, -94, 134, 1, -0.5), pull(-134, -64, 50, -72, 122, -7, 2)
A["duck"] = anim(1.3, [(0, *reach), (0.35, *plant), (0.9, *drag), (1.3, *reach)])
for bone in ("wing_fore_L", "wing_fore_R", "wing_hind_L", "wing_hind_R"):       # крылья поджаты, чтобы не цеплять потолок
    A["duck"]["bones"][bone]["scale"] = [0.36, 0.36, 0.36]

# ── ярость: растягивает жертву и отрывает конечности (первые 2.8 с, потом исчезает) ──
def rend(arm, spread, fore, chest, head, mouth, twist=0, lift=0):
    return (P(wings(10, 34), crouch if lift == 0 else both(thigh=(-8, 0, 0), shin=(12, 0, 0)), MOUTH(mouth),
              chest=(chest, 0, twist), head=(head, 0, -twist),
              arm_L=(arm, -spread, 0), arm_R=(arm, spread, 0), forearm_L=(fore, 0, 0), forearm_R=(fore, 0, 0),
              hand_L=(-35, -spread * .4, 0), hand_R=(-35, spread * .4, 0)), (0, 0, 0 if lift else -9))
A["kill_raged"] = anim(2.8, [
    (0.0, *rend(10, 0, -10, 20, -15, 0)),
    (0.45, *rend(-75, -8, -20, 40, -30, 60)),                    # бросок
    (0.75, *rend(-55, -10, -45, 30, -15, 30)),                    # схватил двумя руками
    (1.4, *rend(-80, -14, -50, -6, 6, 40, lift=1)),               # поднял
    (1.75, *rend(-84, -6, -40, -10, 20, 75, lift=1)),
    (1.9, *rend(-80, 34, -20, -14, 24, 80, 10, lift=1)),          # рывок в стороны
    (2.05, *rend(-82, 6, -44, -4, 14, 30, -8, lift=1)),
    (2.3, *rend(-74, 68, -8, -18, 30, 85, 16, lift=1)),           # отрывает
    (2.55, *rend(-40, 92, -4, -22, -28, 90, -10, lift=1)),        # разводит куски, ревёт
    (2.8, *rend(-30, 96, -6, -16, -34, 70, lift=1)),
], loop=False)

# ── жертва вырвалась: отшатнулся, закрылся, мотает головой ──
def recoil(lean, arm, spread, head_z, mouth, back):
    return (P(wings(30, 20), both(thigh=(-18, -6, 0), shin=(34, 0, 0), foot=(-16, 0, 0)), MOUTH(mouth),
              chest=(lean, 0, head_z * .4), head=(lean * .8, head_z, head_z),
              arm_L=(arm, -spread, 0), arm_R=(arm, spread, 0), forearm_L=(-70, 0, 0), forearm_R=(-70, 0, 0)), (0, back, -3))
A["stagger"] = anim(2.5, [(0, *recoil(10, -50, 0, 0, 20, 0)), (0.2, *recoil(-34, -20, 55, 0, 85, 7)),
                          (0.55, *recoil(-20, -110, -10, 26, 40, 8)), (0.9, *recoil(14, -115, -12, -26, 10, 7)),
                          (1.3, *recoil(18, -100, -6, 18, 0, 6)), (1.8, *recoil(6, -40, 10, -8, 50, 4)),
                          (2.5, *recoil(8, -6, 6, 0, 0, 0))], loop=False)

with open(PATH, encoding="utf-8") as f:
    data = json.load(f)
for name, a in A.items():
    data["animations"]["animation.mothman." + name] = a
with open(PATH, "w", encoding="utf-8") as f:
    json.dump(data, f, separators=(",", ":"))
print("animations:", len(data["animations"]))
