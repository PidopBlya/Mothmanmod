"""Synthesizes the mod's own sounds (numpy + ffmpeg). Run from the project root."""
import json, os, subprocess
import numpy as np

SR = 44100
OUT = "common/src/main/resources/assets/mothman/sounds"
rng = np.random.default_rng(1966)


def t(d): return np.arange(int(d * SR)) / SR
def noise(n): return rng.standard_normal(n)


def band(x, lo, hi):
    f = np.fft.rfft(x); fr = np.fft.rfftfreq(len(x), 1 / SR)
    g = 1 / (1 + (lo / (fr + 1)) ** 6) / (1 + (fr / hi) ** 6)
    return np.fft.irfft(f * g, len(x))


def env(n, attack, release, shape=1.0):
    e = np.ones(n); a, r = int(attack * SR), int(release * SR)
    e[:a] = np.linspace(0, 1, a) ** shape
    e[n - r:] *= np.linspace(1, 0, r) ** shape
    return e


def osc(freq):  # phase accumulation for a frequency curve
    return 2 * np.pi * np.cumsum(freq) / SR


def wander(n, rate, depth):
    k = max(4, int(n / SR * rate) + 2)
    return np.interp(np.linspace(0, k - 1, n), np.arange(k), rng.uniform(-depth, depth, k))


def reverb(x, secs=1.2, wet=.3):
    ir = noise(int(secs * SR)) * np.exp(-t(secs) * 6 / secs)
    ir = band(ir, 150, 4500)
    n = len(x) + len(ir)
    y = np.fft.irfft(np.fft.rfft(x, n) * np.fft.rfft(ir, n), n)
    y *= np.max(np.abs(x)) / (np.max(np.abs(y)) + 1e-9)
    out = np.zeros(n); out[:len(x)] = x * (1 - wet)
    return out + y * wet


def save(name, x, peak=.9):
    x = x / (np.max(np.abs(x)) + 1e-9) * peak
    fade = int(.01 * SR); x[-fade:] *= np.linspace(1, 0, fade)
    os.makedirs(OUT, exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "4", f"{OUT}/{name}.ogg"], input=x.astype(np.float32).tobytes(), check=True)


def screech(d, f0, f1):
    n = len(t(d))
    f = np.interp(np.linspace(0, 1, n), [0, .12, .55, 1], [f0 * .5, f1, f1 * .85, f0 * .6]) * (1 + wander(n, 30, .07))
    ph = osc(f) + 3.5 * np.sin(osc(f * 1.53)) + 1.5 * np.sin(osc(np.full(n, 37.0)))
    x = np.tanh(3 * (np.sin(ph) + .6 * np.sin(ph * 2.01) + .4 * np.sin(osc(f * 1.31))))
    x = x * (.75 + .25 * np.sin(osc(np.full(n, 63.0)))) + band(noise(n), 1800, 9000) * .9
    return reverb(x * env(n, .03, d * .4), 1.6, .35)


def clicks(d, rate, pitch):
    n = len(t(d)); x = np.zeros(n); i = 0.0
    while i < d - .05:
        k = int(i * SR); m = int(.018 * SR)
        x[k:k + m] += np.sin(osc(np.full(m, pitch * rng.uniform(.8, 1.3)))) * np.exp(-t(.018) * 260) * rng.uniform(.4, 1)
        i += 1 / rate * rng.uniform(.6, 1.6)
    return x


def growl(d, f):
    n = len(t(d)); fr = f * (1 + wander(n, 12, .25))
    x = np.tanh(4 * np.sin(osc(fr)) + 2 * np.sin(osc(fr * 2.03))) * (.6 + .4 * np.sin(osc(np.full(n, 23.0))))
    return band(x + noise(n) * .4, 60, 900)


def whisper(d):
    n = len(t(d)); x = np.zeros(n)
    for lo, hi in ((600, 1100), (1400, 2400), (2800, 4200)):
        x += band(noise(n), lo, hi) * np.clip(.5 + wander(n, 7, 1.2), 0, 1)
    return reverb(x * env(n, .25, .4), 1.8, .5)


def flap():
    n = len(t(.5)); x = np.zeros(n)
    for at, a in ((0, 1.0), (.2, .7)):
        m = int(.22 * SR); k = int(at * SR)
        x[k:k + m] += band(noise(m), 60, 700) * env(m, .05, .15) * a
    return x


def knock(force):
    n = len(t(.5)); s = t(.5)
    x = (np.sin(2 * np.pi * rng.uniform(95, 125) * s) * np.exp(-s * 28)
         + .7 * np.sin(2 * np.pi * rng.uniform(210, 280) * s) * np.exp(-s * 45)
         + .5 * np.sin(2 * np.pi * rng.uniform(480, 620) * s) * np.exp(-s * 80)
         + band(noise(n), 300, 3000) * np.exp(-s * 120) * .8)
    return reverb(np.tanh(x * force), .7, .25)


def scratch(d):
    n = len(t(d)); x = np.zeros(n)
    for base in (rng.uniform(1900, 2300), rng.uniform(2900, 3500)):
        f = base * (1 + wander(n, 18, .09))
        x += np.sin(osc(f) + 2 * np.sin(osc(f * .27)))
    stick = np.clip(.45 + wander(n, 55, 1.0), 0, 1)
    return reverb((x * .6 + band(noise(n), 2500, 9000)) * stick * env(n, .04, .25), .5, .2)


def crunch():
    n = len(t(.7)); x = band(noise(n), 80, 900) * np.exp(-t(.7) * 9)
    for _ in range(14):
        k = rng.integers(0, int(.45 * SR)); m = int(rng.uniform(.008, .03) * SR)
        x[k:k + m] += band(noise(m + 64), 700, 6000)[:m] * np.exp(-np.arange(m) / m * 4) * rng.uniform(1, 2.5)
    return np.tanh(x * 1.5)


def heartbeat():
    n = len(t(.8)); x = np.zeros(n)
    for at, a in ((0, 1.0), (.24, .7)):
        s = t(.3); k = int(at * SR)
        x[k:k + len(s)] += np.sin(osc(62 - 70 * s)) * np.exp(-s * 16) * a
    return x


def drone(d=8.0):
    n = len(t(d)); s = t(d); x = np.zeros(n)
    for f in (41, 43.4, 61.7, 87, 123.2):
        x += np.sin(2 * np.pi * f * s + wander(n, .7, 4)) * (.5 + .5 * np.sin(2 * np.pi * rng.uniform(.1, .4) * s + rng.uniform(0, 6)))
    x += band(noise(n), 200, 700) * .5 * np.clip(wander(n, .6, 1), 0, 1)
    return x * env(n, 2.0, 2.5)


def jumpscare():
    a, b = screech(1.3, 500, 1900), screech(1.3, 420, 2600)
    n = max(len(a), len(b)); x = np.zeros(n); x[:len(a)] += a; x[:len(b)] += b
    s = t(.5); x[:len(s)] += np.tanh(6 * np.sin(osc(90 - 80 * s))) * np.exp(-s * 7) * 1.5
    return np.tanh(x * 1.8)


def put(x, k, part, a=1.0):
    x[k:k + len(part)] += part[:max(0, len(x) - k)] * a


def steps(count, gap, wood):
    x = np.zeros(int((count * gap + .5) * SR))
    for i in range(count):
        s = t(.3); k = int((i * gap + rng.uniform(0, .04)) * SR)
        hit = np.sin(osc(70 - 90 * s)) * np.exp(-s * 18) + band(noise(len(s)), 200, 2200 if wood else 900) * np.exp(-s * 30) * .6
        put(x, k, hit, 1.0 if i % 2 == 0 else .75)
    return reverb(x, .9, .3)


def roof():
    x = np.zeros(int(3.6 * SR))
    for at in (0, .55, .9, 1.7):
        put(x, int(at * SR), knock(3.0), rng.uniform(.6, 1))
    put(x, int(2.2 * SR), scratch(.9), .5)
    return band(x, 50, 2200)


def creak(d):
    n = len(t(d)); f = rng.uniform(180, 320) * (1 + wander(n, 5, .35))
    x = np.tanh(5 * np.sin(osc(f)) * np.clip(np.sin(osc(28 + wander(n, 6, 18))), 0, 1))
    return reverb(band(x, 250, 3500) * env(n, .2, .3), 1.0, .3)


def moan(d, f0):
    n = len(t(d)); f = np.interp(np.linspace(0, 1, n), [0, .4, 1], [f0, f0 * 1.45, f0 * .7]) * (1 + wander(n, 9, .03))
    x = np.sin(osc(f)) + .5 * np.sin(osc(f * 2.02)) + .25 * np.sin(osc(f * 3.03))
    return reverb(band(x + noise(n) * .15, 120, 1600) * env(n, d * .3, d * .4), 2.6, .65)


def far_scream(f):
    return reverb(band(screech(1.8, f * .7, f * 1.6), 250, 1700), 3.2, .7)


def rustle(d):
    n = len(t(d))
    return band(noise(n), 1200, 7000) * np.clip(wander(n, 11, 1.4), 0, 1) ** 2 * env(n, .1, .4)


def tap():
    x = np.zeros(int(1.6 * SR))
    for at in (0, .42, .63):
        s = t(.25)
        put(x, int(at * SR), np.sin(2 * np.pi * rng.uniform(2300, 2900) * s) * np.exp(-s * 38) + band(noise(len(s)), 3000, 9000) * np.exp(-s * 160))
    return reverb(x, .8, .35)


def hiss(d):
    n = len(t(d))
    return band(noise(n), 2500, 9000) * env(n, d * .5, d * .2) + growl(d, 80) * env(n, d * .6, .1) * .5


def glass_break():
    x = np.zeros(int(1.2 * SR))
    for _ in range(45):
        s = t(rng.uniform(.03, .18)); k = int(rng.exponential(.12) * SR)
        if k < len(x):
            put(x, k, np.sin(2 * np.pi * rng.uniform(2500, 8000) * s) * np.exp(-s * 30), rng.uniform(.2, 1))
    put(x, 0, band(noise(int(.3 * SR)), 1500, 9000) * np.exp(-t(.3) * 14), 2)
    return x


def join(*parts):
    return np.concatenate(parts)


def mix(*parts):
    x = np.zeros(max(map(len, parts)))
    for part in parts:
        x[:len(part)] += part / (np.max(np.abs(part)) + 1e-9)
    return np.tanh(x * 1.6)


def silence(d):
    return np.zeros(int(d * SR))


# пять скримеров: у каждого своя анимация и свой звук
SCARES = [
    lambda: mix(jumpscare(), heartbeat()),                                        # рывок
    lambda: join(creak(.5), mix(screech(1.2, 900, 2600), hiss(1.2), crunch())),    # сверху вниз головой
    lambda: mix(screech(1.5, 300, 900), scratch(1.3), growl(1.5, 60)),             # когти
    lambda: join(whisper(.7) * .5, mix(jumpscare(), glass_break())),               # выглядывает сбоку
    lambda: mix(screech(1.6, 800, 2900), screech(1.6, 610, 2200), clicks(1.6, 40, 1500)),  # визг
]

S = {
    "ambient": [reverb(clicks(2.2, 14, 900) + growl(2.2, 55) * .35, 1.4, .35) for _ in range(5)],
    "whisper": [whisper(d) for d in (2.0, 2.6, 1.6, 3.2, 1.2)],
    "screech": [screech(1.8, 500, 1500), screech(2.4, 380, 1150), screech(1.4, 700, 2100)],
    "chase": [growl(1.1, f) * env(len(t(1.1)), .1, .3) + clicks(1.1, 22, 1300) * .4 for f in (70, 95)],
    "flap": [flap() for _ in range(3)],
    "hurt": [screech(.5, 600, 1400) for _ in range(2)],
    "death": [screech(3.2, 250, 1300)],
    "grab": [np.concatenate([flap(), screech(.9, 600, 1800)])],
    "kill": [crunch() for _ in range(3)],
    **{f"scare{i}": [make()] for i, make in enumerate(SCARES)},
    "steps": [steps(4, .55, False), steps(3, .7, False), steps(6, .28, False)],
    "steps_wood": [steps(4, .6, True), steps(3, .8, True), steps(7, .25, True)],
    "roof": [roof() for _ in range(3)],
    "creak": [creak(d) for d in (1.2, 1.8, .8, 2.2)],
    "moan": [moan(3.0, 180), moan(4.0, 130), moan(2.5, 260)],
    "far_scream": [far_scream(f) for f in (600, 850, 450)],
    "chitter": [reverb(clicks(d, r, p), 1.8, .5) for d, r, p in ((1.2, 25, 1800), (2.0, 12, 1100), (.8, 38, 2400))],
    "rustle": [rustle(d) for d in (1.2, 2.0, .8)],
    "tap": [tap() for _ in range(3)],
    "hiss": [reverb(hiss(d), 1.2, .3) for d in (1.4, 2.0)],
    "hum": [mix(moan(5.0, 82), drone(5.0)) * .8 for _ in range(2)],
    "knock": [knock(1.6) for _ in range(3)],
    "knock_hard": [knock(5.0) for _ in range(3)],
    "scratch": [scratch(d) for d in (.9, 1.3, .7)],
    "heartbeat": [heartbeat()],
    "breath": [reverb(band(noise(len(t(2.4))), 250, 1800) * np.abs(np.sin(np.pi * t(2.4) / 1.2)) ** 2 + growl(2.4, 48) * .1, .8, .25) for _ in range(2)],
    "drone": [drone()],
    "crawl": [clicks(.45, 18, 600) for _ in range(3)],
    "swim": [band(noise(len(t(.6))), 150, 1800) * env(len(t(.6)), .15, .35) for _ in range(2)],
}
index = {}
for name, variants in S.items():
    names = []
    for i, x in enumerate(variants):
        save(f"{name}{i}", x, .7 if name in ("drone", "whisper", "breath", "ambient", "rustle", "hum", "moan") else .92)
        names.append({"name": f"mothman:{name}{i}", "stream": name == "drone"})
    index[name] = {"subtitle": f"subtitles.mothman.{name}", "sounds": names}
with open("common/src/main/resources/assets/mothman/sounds.json", "w") as f:
    json.dump(index, f, indent=1)
print(len(S), "sound events")
