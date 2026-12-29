"""Builds the structure templates (.nbt) and their worldgen json. Run from the project root."""
import gzip, json, math, os, random, struct

DATA = "common/src/main/resources/data/mothman"
rng = random.Random(1966)


# ───────── NBT ─────────
class Int(int): pass


def _tag(v):
    if isinstance(v, bool): return 1
    if isinstance(v, int): return 3
    if isinstance(v, str): return 8
    if isinstance(v, list): return 9
    return 10


def _payload(v):
    k = _tag(v)
    if k == 1: return struct.pack(">b", v)
    if k == 3: return struct.pack(">i", v)
    if k == 8:
        b = v.encode("utf-8")
        return struct.pack(">H", len(b)) + b
    if k == 9:
        return bytes([_tag(v[0]) if v else 0]) + struct.pack(">i", len(v)) + b"".join(map(_payload, v))
    out = b""
    for name, val in v.items():
        n = name.encode()
        out += bytes([_tag(val)]) + struct.pack(">H", len(n)) + n + _payload(val)
    return out + b"\0"


# ───────── строитель ─────────
class S:
    def __init__(self, w, h, d):
        self.size, self.b, self.nbt = (w, h, d), {}, {}

    def set(self, x, y, z, name, **props):
        if 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2]:
            self.b[(x, y, z)] = (name, {k: str(v).lower() for k, v in props.items()})
            self.nbt.pop((x, y, z), None)

    def fill(self, x0, y0, z0, x1, y1, z1, name, **props):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, name, **props)

    def mix(self, x0, y0, z0, x1, y1, z1, names, weights):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, rng.choices(names, weights)[0])

    def get(self, x, y, z):
        return self.b.get((x, y, z), (None, {}))[0]

    def chest(self, x, y, z, table, facing="north"):
        self.set(x, y, z, "chest", facing=facing)
        self.nbt[(x, y, z)] = {"id": "minecraft:chest", "LootTable": "minecraft:chests/" + table}

    def door(self, x, y, z, facing, kind="spruce_door"):
        for half, dy in (("lower", 0), ("upper", 1)):
            self.set(x, y + dy, z, kind, half=half, facing=facing, hinge="left", open=False)

    def connect(self):
        sides = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
        for (x, y, z), (name, p) in list(self.b.items()):
            if not (name.endswith("pane") or name == "iron_bars" or name.endswith("fence")):
                continue
            for side, (dx, _, dz) in sides.items():
                o = self.get(x + dx, y, z + dz)
                solid = o and not any(k in o for k in ("air", "stairs", "slab", "door", "web", "lantern", "torch", "ladder", "candle", "skull", "chest", "bed"))
                if name.endswith("fence"):
                    solid = solid and (o.endswith("fence") or not any(k in o for k in ("pane", "bars", "leaves")))
                p[side] = "true" if solid else "false"

    def save(self, name):
        self.connect()
        palette, index, blocks = [], {}, []
        for pos, (n, p) in sorted(self.b.items()):
            key = (n, tuple(sorted(p.items())))
            if key not in index:
                index[key] = len(palette)
                entry = {"Name": "minecraft:" + n}
                if p:
                    entry["Properties"] = p
                palette.append(entry)
            block = {"pos": list(pos), "state": index[key]}
            if pos in self.nbt:
                block["nbt"] = self.nbt[pos]
            blocks.append(block)
        root = {"DataVersion": 3465, "size": list(self.size), "palette": palette, "blocks": blocks, "entities": []}
        os.makedirs(DATA + "/structures", exist_ok=True)
        with gzip.GzipFile(f"{DATA}/structures/{name}.nbt", "wb", mtime=0) as f:
            f.write(b"\x0a\0\0" + _payload(root))


def webs(s, n):
    air = [p for p, (name, _) in s.b.items() if name == "air"]
    corners = [p for p in air if sum(s.get(p[0] + dx, p[1] + dy, p[2] + dz) not in (None, "air")
                                     for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1), (0, 0, -1))) >= 2]
    for p in rng.sample(corners, min(n, len(corners))):
        s.set(*p, "cobweb")


# ───────── заброшенный дом ─────────
def house():
    s = S(17, 17, 19)
    s.fill(0, 1, 0, 16, 16, 18, "air")
    s.mix(0, 0, 0, 16, 0, 18, ["coarse_dirt", "podzol", "grass_block"], [3, 3, 2])
    x0, x1, z0, z1 = 2, 14, 5, 15
    s.mix(x0, 0, z0, x1, 1, z1, ["cobblestone", "mossy_cobblestone"], [3, 2])
    s.fill(x0 + 1, 1, z0 + 1, x1 - 1, 1, z1 - 1, "spruce_planks")
    for y in range(2, 11):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    s.set(x, y, z, "dark_oak_planks" if rng.random() < .82 else "spruce_planks")
    for x in (x0, 8, x1):
        for z in (z0, z1):
            s.fill(x, 1, z, x, 10, z, "dark_oak_log", axis="y")
    for y in (6, 10):
        for x in range(x0, x1 + 1):
            for z in (z0, z1):
                s.set(x, y, z, "stripped_dark_oak_log", axis="x")
        for z in range(z0, z1 + 1):
            for x in (x0, x1):
                s.set(x, y, z, "stripped_dark_oak_log", axis="z")
    s.fill(x0 + 1, 6, z0 + 1, x1 - 1, 6, z1 - 1, "spruce_planks")
    for _ in range(9):                                                     # дыры в полу 2 этажа
        s.set(rng.randint(4, 9), 6, rng.randint(7, 12), "air")
    for y in (3, 4, 8):                                                    # окна
        for x in (4, 5, 11, 12):
            for z in (z0, z1):
                if y == 8 or z == z1 or x not in (8,):
                    s.set(x, y, z, "glass_pane")
        for z in (8, 9, 11, 12):
            for x in (x0, x1):
                s.set(x, y, z, "glass_pane")
    s.set(4, 8, z0, "air"); s.set(14, 4, 9, "air"); s.set(12, 8, z1, "cobweb")   # выбитые
    s.door(8, 2, z0, "south")
    s.fill(x0, 1, 2, x1, 1, 4, "spruce_slab", type="top")                  # крыльцо
    s.fill(7, 1, 1, 9, 1, 1, "spruce_stairs", facing="south", half="bottom")
    for x in (x0, 5, 11, x1):
        s.fill(x, 2, 2, x, 4, 2, "spruce_fence")
    s.fill(x0, 5, 2, x1, 5, 4, "spruce_slab", type="bottom")
    s.set(7, 4, 3, "soul_lantern", hanging=True); s.fill(7, 5, 3, 7, 5, 3, "dark_oak_planks")
    for i in range(7):                                                     # крыша
        y = 11 + i
        za, zb = z0 - 1 + i, z1 + 1 - i
        for x in range(x0 - 1, x1 + 2):
            if za < zb:
                if rng.random() > .05:
                    s.set(x, y, za, "deepslate_tile_stairs", facing="south", half="bottom")
                if rng.random() > .05:
                    s.set(x, y, zb, "deepslate_tile_stairs", facing="north", half="bottom")
            elif za == zb:
                s.set(x, y, za, "deepslate_tile_slab", type="bottom")
        for z in range(za + 1, zb):
            for x in (x0, x1):
                s.set(x, y, z, "dark_oak_planks")
    for x in (x0, x1):
        s.set(x, 12, 10, "glass_pane")
    s.fill(12, 1, 13, 13, 18, 14, "bricks"); s.set(12, 16, 13, "cobweb")   # труба
    s.set(12, 2, 13, "air"); s.set(12, 2, 13, "campfire", lit=False)
    for i in range(5):                                                     # лестница
        s.set(13, 2 + i, 7 + i, "spruce_stairs", facing="south", half="bottom")
        s.fill(13, 7, 7 + i, 13, 9, 7 + i, "air")
    s.set(13, 6, 7, "air"); s.set(13, 6, 8, "air"); s.set(13, 6, 9, "air"); s.set(13, 6, 10, "air")
    s.set(13, 6, 11, "spruce_stairs", facing="south", half="bottom")
    s.chest(3, 2, 14, "simple_dungeon")
    s.set(4, 2, 14, "crafting_table"); s.set(5, 2, 14, "furnace", facing="north"); s.set(6, 2, 14, "barrel", facing="up")
    s.fill(3, 2, 10, 3, 4, 12, "bookshelf"); s.set(3, 4, 11, "cobweb")
    s.fill(7, 2, 9, 8, 2, 9, "spruce_fence"); s.fill(7, 3, 9, 8, 3, 9, "spruce_slab", type="bottom")
    s.set(6, 2, 9, "spruce_stairs", facing="west", half="bottom")
    s.set(10, 2, 11, "dark_oak_stairs", facing="north", half="top")
    for x, z in ((8, 7), (8, 8), (9, 9), (9, 10), (10, 10), (11, 12)):     # след крови
        s.set(x, 2, z, "redstone_wire")
    s.set(11, 2, 13, "skeleton_skull", rotation=6)
    for x, z in ((4, 12), (4, 7)):
        s.set(x, 7, z, "red_bed", part="head", facing="south" if z > 9 else "north")
        s.set(x, 7, z - 1 if z > 9 else z + 1, "red_bed", part="foot", facing="south" if z > 9 else "north")
    s.chest(3, 7, 9, "abandoned_mineshaft", "east")
    s.set(8, 9, 10, "soul_lantern", hanging=True); s.fill(8, 10, 10, 8, 10, 10, "stripped_dark_oak_log", axis="x")
    s.fill(x0 + 1, 10, 10, x1 - 1, 10, 10, "stripped_dark_oak_log", axis="x")
    for x, z in ((1, 3), (15, 3), (1, 17), (15, 17)):                      # мёртвые кусты у дома
        s.set(x, 1, z, "dead_bush"); s.set(x, 0, z, "coarse_dirt")
    for x in range(0, 17):
        if x not in (7, 8, 9) and rng.random() < .75:
            s.set(x, 1, 0, "spruce_fence")
    webs(s, 40)
    return s


# ───────── разрушенная часовня с колокольней и кладбищем ─────────
def chapel():
    s = S(21, 27, 25)
    s.fill(0, 1, 0, 20, 26, 24, "air")
    s.mix(0, 0, 0, 20, 0, 24, ["coarse_dirt", "podzol", "grass_block", "gravel"], [3, 3, 3, 1])
    stone = (["stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks"], [5, 3, 2])
    x0, x1, z0, z1 = 5, 15, 7, 22
    s.mix(x0, 0, z0, x1, 0, z1, ["polished_andesite", "stone_bricks", "mossy_stone_bricks"], [3, 2, 1])
    for y in range(1, 9):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if (x in (x0, x1) or z in (z0, z1)) and not (y > 5 and rng.random() < .14 * (y - 5)):
                    s.set(x, y, z, rng.choices(*stone)[0])
    for z in (10, 13, 16, 19):                                             # окна и контрфорсы
        for x, out in ((x0, -1), (x1, 1)):
            for y, b in ((3, "red_stained_glass_pane"), (4, "gray_stained_glass_pane"), (5, "red_stained_glass_pane")):
                s.set(x, y, z, b)
            s.fill(x + out, 1, z + 2, x + out, 5, z + 2, "stone_bricks")
            s.set(x + out, 6, z + 2, "stone_brick_stairs", facing="east" if out < 0 else "west", half="bottom")
    for i in range(6):                                                     # крыша с прорехами
        y = 9 + i
        for z in range(z0, z1 + 1):
            for x, f in ((x0 - 1 + i, "east"), (x1 + 1 - i, "west")):
                if not (11 < z < 16 and i > 1) and rng.random() > .1:
                    s.set(x, y, z, "dark_oak_stairs", facing=f, half="bottom")
        for x in range(x0 + i, x1 - i + 1):
            s.set(x, y, z1, rng.choices(*stone)[0])
    for z in range(z0, z1 + 1):
        if not 11 < z < 16:
            s.set(10, 15, z, "dark_oak_slab", type="bottom")
    s.fill(10, 4, z1, 10, 7, z1, "white_stained_glass_pane"); s.fill(9, 6, z1, 11, 6, z1, "white_stained_glass_pane")
    # колокольня
    tx0, tx1, tz0, tz1 = 7, 13, 2, 8
    for y in range(1, 21):
        for x in range(tx0, tx1 + 1):
            for z in range(tz0, tz1 + 1):
                if x in (tx0, tx1) or z in (tz0, tz1):
                    if not (16 <= y <= 18 and (x in (9, 10, 11) or z in (4, 5, 6))):
                        s.set(x, y, z, rng.choices(*stone)[0])
    s.fill(tx0 + 1, 1, tz0 + 1, tx1 - 1, 20, tz1 - 1, "air")
    s.fill(tx0 + 1, 15, tz0 + 1, tx1 - 1, 15, tz1 - 1, "spruce_planks")
    for i in range(4):
        y = 21 + i
        for x in range(tx0 + i, tx1 - i + 1):
            s.set(x, y, tz0 + i, "deepslate_tile_stairs", facing="south", half="bottom")
            s.set(x, y, tz1 - i, "deepslate_tile_stairs", facing="north", half="bottom")
        for z in range(tz0 + i + 1, tz1 - i):
            s.set(tx0 + i, y, z, "deepslate_tile_stairs", facing="east", half="bottom")
            s.set(tx1 - i, y, z, "deepslate_tile_stairs", facing="west", half="bottom")
    s.set(10, 24, 5, "deepslate_tiles"); s.set(10, 25, 5, "lightning_rod"); 
    s.fill(8, 19, 5, 12, 19, 5, "dark_oak_log", axis="x"); s.set(10, 18, 5, "bell", attachment="ceiling", facing="north")
    for y in range(1, 17):
        s.set(tx0 + 1, y, 5, "ladder", facing="east")
    s.door(10, 1, tz0, "south", "dark_oak_door")
    s.fill(9, 1, tz1, 11, 3, tz1, "air"); s.fill(9, 1, z0, 11, 3, z0, "air")
    for z in range(11, 19, 2):                                             # скамьи
        for x in (6, 7, 8, 12, 13, 14):
            if rng.random() < .85:
                s.set(x, 1, z, "spruce_stairs", facing="north", half="bottom")
    s.fill(8, 1, 20, 12, 1, 21, "stone_brick_slab", type="top")            # алтарь
    s.set(10, 1, 20, "chiseled_stone_bricks"); s.set(10, 2, 20, "skeleton_skull", rotation=0)
    for x in (8, 12):
        s.set(x, 2, 20, "candle", candles=4, lit=True)
    s.chest(13, 1, 21, "stronghold_corridor")
    for z in range(11, 20):
        if rng.random() < .7:
            s.set(10, 1, z, "redstone_wire")
    for x in (2, 17):                                                      # могилы
        for z in range(9, 23, 3):
            for gx in (x, x + 1 if x == 2 else x - 1 + 2):
                if rng.random() < .75:
                    s.set(gx, 0, z, "coarse_dirt")
                    s.set(gx, 1, z + 1, rng.choice(["stone_brick_wall", "cobblestone_wall", "mossy_cobblestone_wall"]))
                    if rng.random() < .3:
                        s.set(gx, 1, z, "dead_bush")
    for x in range(21):
        for z in (0, 24):
            if abs(x - 10) > 1 and rng.random() < .8:
                s.set(x, 1, z, "dark_oak_fence")
    for z in range(25):
        for x in (0, 20):
            if rng.random() < .8:
                s.set(x, 1, z, "dark_oak_fence")
    for x, z in ((8, 1), (12, 1)):
        s.set(x, 1, z, "stone_bricks"); s.set(x, 2, z, "soul_lantern")
    webs(s, 55)
    return s


# ───────── сторожевая вышка ─────────
def tower():
    s = S(13, 30, 13)
    s.fill(0, 1, 0, 12, 29, 12, "air")
    s.mix(1, 0, 1, 11, 0, 11, ["coarse_dirt", "gravel", "podzol"], [2, 1, 2])
    H = 20
    for y in range(1, H):
        inset = 1 if y < 7 else 2 if y < 14 else 3
        for x in (inset, 12 - inset):
            for z in (inset, 12 - inset):
                s.set(x, y, z, "stripped_spruce_log", axis="y")
        if y in (6, 13, H - 1):
            for k in range(inset, 13 - inset):
                for p in ((k, inset), (k, 12 - inset)):
                    s.set(p[0], y, p[1], "spruce_fence")
                for p in ((inset, k), (12 - inset, k)):
                    s.set(p[0], y, p[1], "spruce_fence")
    for y in (7, 14):                                                       # переходы между ярусами
        inset = 2 if y == 7 else 3
        for x in (inset - 1, inset, 12 - inset, 13 - inset):
            for z in (inset - 1, inset, 12 - inset, 13 - inset):
                s.set(x, y - 1, z, "spruce_planks")
    s.fill(6, 1, 6, 6, H - 1, 6, "stripped_spruce_log", axis="y")
    for y in range(1, H + 1):
        s.set(6, y, 5, "ladder", facing="north")
    s.fill(1, H, 1, 11, H, 11, "spruce_planks"); s.set(6, H, 5, "ladder", facing="north")
    for y in range(H + 1, H + 5):
        for x in range(2, 11):
            for z in range(2, 11):
                if x in (2, 10) or z in (2, 10):
                    if x in (2, 10) and z in (2, 10):
                        s.set(x, y, z, "dark_oak_log", axis="y")
                    elif y in (H + 2, H + 3):
                        if rng.random() > .12:
                            s.set(x, y, z, "glass_pane")
                    else:
                        s.set(x, y, z, "dark_oak_planks")
    s.door(6, H + 1, 2, "south")
    for k in range(1, 12):
        for x, z in ((k, 1), (k, 11), (1, k), (11, k)):
            if rng.random() > .15:
                s.set(x, H + 1, z, "spruce_fence")
    for i in range(5):
        y = H + 5 + i
        for x in range(1 + i, 12 - i):
            for z in range(1 + i, 12 - i):
                if x in (1 + i, 11 - i) or z in (1 + i, 11 - i):
                    if rng.random() > .06:
                        s.set(x, y, z, "dark_oak_slab" if i == 4 else "spruce_planks" if i else "dark_oak_slab", **({"type": "bottom"} if i in (0, 4) else {}))
    s.set(6, H + 9, 6, "lightning_rod")
    s.chest(8, H + 1, 8, "abandoned_mineshaft"); s.set(3, H + 1, 8, "barrel", facing="up")
    s.set(3, H + 1, 3, "cartography_table"); s.set(8, H + 1, 4, "spruce_stairs", facing="east", half="bottom")
    s.fill(3, H + 4, 6, 9, H + 4, 6, "dark_oak_log", axis="x"); s.set(6, H + 3, 6, "soul_lantern", hanging=True)
    for p in ((2, 1, 9), (3, 1, 3), (9, 1, 9)):
        s.set(*p, "bone_block", axis="x")
    s.set(9, 1, 3, "skeleton_skull", rotation=3)
    webs(s, 28)
    return s


# ───────── гнездо: мёртвое дерево с коконами ─────────
def nest():
    s = S(23, 24, 23)
    s.fill(0, 1, 0, 22, 23, 22, "air")
    c = 11
    for x in range(23):
        for z in range(23):
            d = math.hypot(x - c, z - c)
            if d <= 11:
                s.set(x, 0, z, rng.choices(["podzol", "coarse_dirt", "soul_soil", "bone_block"], [4, 4, 2, 1])[0])
            if 8.2 < d <= 10.2:
                for y in range(1, 1 + rng.randint(1, 3)):
                    s.set(x, y, z, rng.choices(["dark_oak_wood", "stripped_dark_oak_wood", "cobweb"], [5, 2, 2])[0])
    for x in (10, 11, 12):                                                  # проход
        for z in range(0, 5):
            s.fill(x, 1, z, x, 4, z, "air")
    for y in range(1, 18):
        r = 2.4 if y < 3 else 1.6 if y < 10 else 1.0
        for x in range(8, 15):
            for z in range(10, 18):
                if math.hypot(x - c, z - 14) <= r + rng.random() * .4:
                    s.set(x, y, z, "dark_oak_wood")

    def branch(a, y, length, rise):
        x, z = c, 14
        for i in range(1, length + 1):
            x = round(c + math.cos(a) * i); z = round(14 + math.sin(a) * i); yy = round(y + rise * i)
            s.set(x, yy, z, "dark_oak_wood")
            if i > 3 and i % 3 == 0:                                        # кокон на цепи
                drop = rng.randint(2, 5)
                for k in range(1, drop):
                    s.set(x, yy - k, z, "chain", axis="y")
                for k in range(drop, drop + 3):
                    s.set(x, yy - k, z, "cobweb")
                s.set(x, yy - drop - 1, z, "bone_block", axis="y")
                for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if rng.random() < .6:
                        s.set(x + dx, yy - drop - 1, z + dz, "cobweb")

    for a, y, ln, rise in ((-2.6, 14, 9, .15), (-.5, 15, 9, .2), (-1.6, 17, 8, .35), (.7, 12, 7, .25), (2.4, 13, 8, .3), (1.6, 16, 6, .6)):
        branch(a, y, ln, rise)
    for _ in range(30):
        x, z = rng.randint(4, 18), rng.randint(4, 18)
        if s.get(x, 1, z) == "air" and math.hypot(x - c, z - c) < 8:
            s.set(x, 1, z, rng.choice(["skeleton_skull", "cobweb", "dead_bush", "bone_block"]), **{})
            if s.get(x, 0, z) != "coarse_dirt":
                s.set(x, 0, z, "coarse_dirt")
    for x, z in ((6, 6), (16, 6), (5, 16), (17, 15)):
        s.set(x, 1, z, "soul_campfire", lit=True)
    s.chest(11, 1, 11, "simple_dungeon")
    return s


# ───────── бункер-пещера (район TNT) ─────────
def bunker():
    s = S(25, 22, 25)
    c = 12
    shell = (["light_gray_concrete", "cobblestone", "mossy_cobblestone", "andesite"], [4, 3, 3, 1])
    for x in range(25):                                                     # большой купол-камера
        for y in range(0, 12):
            for z in range(25):
                d = math.hypot(math.hypot(x - c, z - c) / 11.0, max(0, y - 3) / 8.0)
                if d <= 1.0:
                    if y == 0 or d > .86:
                        s.set(x, y, z, rng.choices(*shell)[0])
                    else:
                        s.set(x, y, z, "air")
    for x, z in ((6, 8), (17, 7), (7, 17), (18, 16)):                       # колонны
        s.fill(x, 1, z, x, 9, z, "cobbled_deepslate")
    for _ in range(90):                                                     # сталактиты и паутина
        x, z = rng.randint(3, 21), rng.randint(3, 21)
        for y in range(10, 3, -1):
            if s.get(x, y, z) == "air" and s.get(x, y + 1, z) not in (None, "air", "cobweb"):
                if math.hypot(x - c, z - c) > 4:
                    s.set(x, y, z, "cobweb" if rng.random() < .65 else "pointed_dripstone",
                          **({}))
                    if s.get(x, y, z) == "pointed_dripstone":
                        s.set(x, y, z, "pointed_dripstone", vertical_direction="down", thickness="tip")
                break
    for x, z in ((9, 9), (15, 10), (10, 16), (14, 14), (12, 6)):
        s.set(x, 0, z, "bone_block", axis="y"); s.set(x, 1, z, "skeleton_skull", rotation=rng.randint(0, 15))
    for x, z in ((12, 18), (6, 12), (18, 12)):
        s.set(x, 1, z, "soul_lantern")
    s.chest(12, 1, 20, "simple_dungeon"); s.chest(5, 1, 13, "abandoned_mineshaft", "east")
    s.fill(11, 1, 19, 13, 1, 19, "redstone_wire")
    # шахта на поверхность
    for y in range(9, 20):
        s.fill(11, y, 2, 13, y, 4, "cobblestone")
        s.set(12, y, 3, "ladder", facing="south")
    for y in range(1, 20):
        s.set(12, y, 2, "cobblestone")
        s.set(12, y, 3, "ladder", facing="south")
    s.fill(12, 1, 4, 12, 3, 5, "air")
    # наземный бетонный вход-холм
    for x in range(8, 17):
        for y in range(16, 22):
            for z in range(0, 9):
                d = math.hypot(math.hypot(x - 12, z - 4) / 4.4, (y - 16) / 4.6)
                if d <= 1.0:
                    s.set(x, y, z, "air" if d < .68 and y > 16 else rng.choices(*shell)[0] if d < .86 or y < 17 else "grass_block")
    s.fill(11, 17, 0, 13, 18, 3, "air")
    s.set(12, 16, 3, "ladder", facing="south")
    s.fill(11, 19, 0, 13, 19, 0, "iron_bars"); s.set(11, 17, 0, "iron_bars"); s.set(11, 18, 0, "iron_bars")
    return s


BUILDS = {"house": (house, 3), "chapel": (chapel, 2), "tower": (tower, 2), "nest": (nest, 2), "bunker": (bunker, 2)}


def dump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=1)


def worldgen():
    for name, _ in BUILDS.items():
        under = name == "bunker"
        dump(f"{DATA}/worldgen/structure/{name}.json", {
            "type": "minecraft:jigsaw", "biomes": "#mothman:has_structure", "step": "surface_structures",
            "terrain_adaptation": "none" if under else "beard_thin", "spawn_overrides": {},
            "start_pool": "mothman:" + name, "size": 1, "start_height": {"absolute": -16 if under else 0},
            "project_start_to_heightmap": "WORLD_SURFACE_WG", "max_distance_from_center": 80, "use_expansion_hack": False})
        dump(f"{DATA}/worldgen/template_pool/{name}.json", {"fallback": "minecraft:empty", "elements": [{"weight": 1, "element": {
            "element_type": "minecraft:single_pool_element", "location": "mothman:" + name,
            "processors": "minecraft:empty", "projection": "rigid"}}]})
    dump(f"{DATA}/worldgen/structure_set/mothman.json", {
        "structures": [{"structure": "mothman:" + n, "weight": w} for n, (_, w) in BUILDS.items()],
        "placement": {"type": "minecraft:random_spread", "spacing": 18, "separation": 7, "salt": 19661115}})
    dump(f"{DATA}/tags/worldgen/biome/has_structure.json", {"replace": False, "values": [
        "#minecraft:is_forest", "#minecraft:is_taiga", "#minecraft:is_hill", "#minecraft:is_savanna",
        "minecraft:plains", "minecraft:sunflower_plains", "minecraft:snowy_plains", "minecraft:swamp", "minecraft:meadow"]})


if __name__ == "__main__":
    for name, (fn, _) in BUILDS.items():
        rng.seed(name)
        s = fn()
        s.save(name)
        print(name, s.size, sum(n != "air" for n, _ in s.b.values()), "blocks")
    worldgen()
