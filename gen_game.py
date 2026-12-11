# AR Qal'a Hujumi — 3D o'yin obyektlari (GLB), miniaturalar, ikonka va ovoz effektlarini yaratish.
# Ishga tushirish: python3 gen_game.py <assets_papka> <res_papka>
import sys, os, wave, numpy as np, trimesh
from trimesh.visual.material import PBRMaterial

OUT = sys.argv[1] if len(sys.argv) > 1 else "assets"
RES = sys.argv[2] if len(sys.argv) > 2 else None
for d in ("models", "thumbs", "sounds"):
    os.makedirs(f"{OUT}/{d}", exist_ok=True)


def col(h, rough=0.7, metal=0.0, emis=None):
    h = h.lstrip("#")
    return [int(h[i:i + 2], 16) for i in (0, 2, 4)] + [255], rough, metal, emis


def box(sx, sy, sz, x=0, y=0, z=0):  # pastki tomoni y da
    m = trimesh.creation.box(extents=[sx, sy, sz])
    m.apply_translation([x, y + sy / 2, z]); return m


def cyl(r, h, x=0, y=0, z=0, sec=32):
    m = trimesh.creation.cylinder(radius=r, height=h, sections=sec)
    m.apply_transform(trimesh.transformations.rotation_matrix(-np.pi / 2, [1, 0, 0]))
    m.apply_translation([x, y + h / 2, z]); return m


def cone(r, h, x=0, y=0, z=0, sec=24):
    m = trimesh.creation.cone(radius=r, height=h, sections=sec)
    m.apply_transform(trimesh.transformations.rotation_matrix(-np.pi / 2, [1, 0, 0]))
    m.apply_translation([x, y, z]); return m


def sph(r, x=0, y=0, z=0, sub=2):
    m = trimesh.creation.icosphere(subdivisions=sub, radius=r)
    m.apply_translation([x, y, z]); return m


def star_prism(R=0.05, r=0.022, t=0.02):
    ang = np.pi / 2 + np.arange(10) * np.pi / 5
    rad = np.where(np.arange(10) % 2 == 0, R, r)
    pts = np.c_[rad * np.cos(ang), rad * np.sin(ang)]
    v = [[0, 0, t / 2], [0, 0, -t / 2]]
    v += [[x, y, t / 2] for x, y in pts] + [[x, y, -t / 2] for x, y in pts]
    f = []
    for i in range(10):
        j = (i + 1) % 10
        f += [[0, 2 + i, 2 + j], [1, 12 + j, 12 + i], [2 + i, 12 + i, 12 + j], [2 + i, 12 + j, 2 + j]]
    m = trimesh.Trimesh(vertices=np.array(v), faces=np.array(f), process=True)
    m.fix_normals(); return m


WOOD, WOOD_D = col("#C8873F"), col("#7A4A1E")
STONE, STONE_D = col("#9AA0A6", .95), col("#6D737A", .95)
GREEN, GREEN_D = col("#5CC94A", .6), col("#2F8F2A", .6)
PURPLE, PURPLE_D = col("#8E44AD", .6), col("#5B2C6F", .6)
WHITE, BLACK = col("#FFFFFF", .3), col("#151515", .3)
RED, RED_D = col("#E53935", .5), col("#8E1B19", .5)
GOLD = col("#FFC82E", .25, .6, [0.35, 0.25, 0.0])
YEL = col("#FFE14D", .4)
GRASS, SOIL = col("#6FCF57", .9), col("#8D5A2B", .9)
FIRE = col("#FF8A1F", 1.0, 0.0, [1.0, 0.45, 0.05])
BALL = col("#B23A2E", .45, .2)
HORN = col("#F5E6C4", .5)


def ball():
    return [(sph(0.035, y=0, sub=3), BALL), (sph(0.012, 0.018, 0.018, 0.024), col("#FF8A80", .3))]


def crate():
    p = [(box(0.14, 0.14, 0.14), WOOD)]
    e, t = 0.146, 0.018
    for sx in (-1, 1):
        for sz in (-1, 1):
            p.append((box(t, e, t, sx * (e / 2 - t / 2), -0.003, sz * (e / 2 - t / 2)), WOOD_D))
    for y in (-0.003, 0.14 - t + 0.003):
        p += [(box(e, t, t, 0, y, sz * (e / 2 - t / 2)), WOOD_D) for sz in (-1, 1)]
        p += [(box(t, t, e, sx * (e / 2 - t / 2), y, 0), WOOD_D) for sx in (-1, 1)]
    # diagonal taxta (old va orqa)
    for sz in (-1, 1):
        d = box(0.17, 0.016, 0.006)
        d.apply_translation([0, -0.008, 0])
        d.apply_transform(trimesh.transformations.rotation_matrix(np.pi / 4, [0, 0, 1]))
        d.apply_translation([0, 0.07, sz * 0.072]); p.append((d, WOOD_D))
    return p


def stone():
    p = [(box(0.14, 0.14, 0.14), STONE)]
    for (x, y, z, s) in [(-0.035, 0.1, 0.071, 0.03), (0.03, 0.04, 0.071, 0.025), (0.071, 0.09, -0.02, 0.028),
                         (-0.071, 0.05, 0.03, 0.026), (0.02, 0.141, 0.02, 0.03)]:
        p.append((box(s, s * 0.6 if y > 0.14 else s, s * 0.3 if abs(z) > 0.07 else s, x, y - s / 2 if y < 0.14 else y - 0.004, z), STONE_D))
    return p


def monster(body=GREEN, dark=GREEN_D, R=0.07, boss=False):
    p = [(sph(R, y=R, sub=3), body), (sph(R * 0.45, 0, R * 0.48, R * 0.62), col("#B9F6A8" if not boss else "#D7B5E8", .6))]
    for sx in (-1, 1):
        p.append((sph(R * 0.26, sx * R * 0.36, R * 1.28, R * 0.72), WHITE))
        p.append((sph(R * 0.12, sx * R * 0.36, R * 1.28, R * 0.95), BLACK))
        p.append((sph(R * 0.22, sx * R * 0.55, R * 0.1, R * 0.25), dark))  # oyoqlar
        if boss:
            h = cone(R * 0.18, R * 0.55, sx * R * 0.55, R * 1.7, 0)
            h.apply_transform(trimesh.transformations.rotation_matrix(sx * -0.35, [0, 0, 1], [sx * R * 0.55, R * 1.7, 0]))
            p.append((h, HORN))
        else:
            p.append((sph(R * 0.2, sx * R * 0.7, R * 1.75, 0), dark))  # quloqlar
    mouth = box(R * 0.6, R * 0.1, R * 0.12, 0, R * 0.95, R * 0.94)
    p.append((mouth, BLACK))
    if boss:
        p.append((box(R * 0.9, R * 0.18, R * 0.9, 0, R * 1.93, 0), GOLD))  # toj
        for sx in (-1, 0, 1):
            p.append((cone(R * 0.12, R * 0.25, sx * R * 0.32, R * 2.1, 0), GOLD))
    return p


def tnt():
    p = [(cyl(0.06, 0.14), RED), (cyl(0.062, 0.018, y=0.02), BLACK), (cyl(0.062, 0.018, y=0.1), BLACK),
         (cyl(0.05, 0.004, y=0.14), RED_D), (cyl(0.006, 0.04, y=0.14), YEL), (sph(0.012, 0, 0.185, 0), FIRE)]
    p.append((box(0.07, 0.03, 0.006, 0, 0.055, 0.061), YEL))  # "TNT" yorlig'i
    return p


def star():
    s = star_prism(); return [(s, GOLD)]


def platform():
    p = [(cyl(0.6, 0.03, y=0.01, sec=64), GRASS), (cyl(0.62, 0.012, y=0, sec=64), SOIL)]
    for a in np.linspace(0, 2 * np.pi, 9)[:-1]:  # chetdagi toshlar
        p.append((sph(0.03, 0.6 * np.cos(a), 0.035, 0.6 * np.sin(a)), STONE))
    return p


def explosion():
    return [(sph(0.5, sub=3), FIRE)]


MODELS = [("ball", ball), ("crate", crate), ("stone", stone), ("monster", monster),
          ("boss", lambda: monster(PURPLE, PURPLE_D, 0.09, True)), ("tnt", tnt), ("star", star),
          ("platform", platform), ("explosion", explosion)]


def thumb(parts, path, S=512, out=256):
    from PIL import Image
    a, e = np.radians(-28), np.radians(18)
    Ry = np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])
    Rx = np.array([[1, 0, 0], [0, np.cos(e), -np.sin(e)], [0, np.sin(e), np.cos(e)]])
    R = Rx @ Ry
    light = np.array([0.35, 0.8, 0.6]); light /= np.linalg.norm(light)
    allv = np.vstack([m.vertices for m, _ in parts]) @ R.T
    lo, hi = allv.min(0), allv.max(0); c = (lo + hi) / 2; sc = 0.84 * S / (hi - lo)[:2].max()
    img = np.zeros((S, S, 4)); zb = np.full((S, S), -1e9)
    for m, (rgba, _, _, em) in parts:
        v = m.vertices @ R.T; n = m.face_normals @ R.T
        P = np.c_[(v[:, 0] - c[0]) * sc + S / 2, S / 2 - (v[:, 1] - c[1]) * sc, v[:, 2]]
        base = np.array(rgba[:3]) / 255
        for f, nn in zip(m.faces, n):
            if nn[2] < -1e-6: continue
            t = P[f]; x0, y0 = np.floor(t[:, :2].min(0)).astype(int); x1, y1 = np.ceil(t[:, :2].max(0)).astype(int)
            x0, y0 = max(x0, 0), max(y0, 0); x1, y1 = min(x1, S - 1), min(y1, S - 1)
            if x1 < x0 or y1 < y0: continue
            xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
            (ax_, ay, az), (bx, by, bz), (cx, cy, cz) = t
            d = (by - cy) * (ax_ - cx) + (cx - bx) * (ay - cy)
            if abs(d) < 1e-9: continue
            w1 = ((by - cy) * (xs - cx) + (cx - bx) * (ys - cy)) / d
            w2 = ((cy - ay) * (xs - cx) + (ax_ - cx) * (ys - cy)) / d
            w3 = 1 - w1 - w2; inside = (w1 >= -1e-4) & (w2 >= -1e-4) & (w3 >= -1e-4)
            z = w1 * az + w2 * bz + w3 * cz
            sub = zb[y0:y1 + 1, x0:x1 + 1]; upd = inside & (z > sub)
            sub[upd] = z[upd]
            shade = 0.55 + 0.45 * max(0.0, float(nn @ light)) + 0.1 * nn[1]
            if em is not None: shade = max(shade, 1.0)
            img[y0:y1 + 1, x0:x1 + 1][upd] = [*np.clip(base * shade, 0, 1), 1]
    Image.fromarray((img * 255).astype(np.uint8)).resize((out, out), Image.LANCZOS).save(path)


for name, fn in MODELS:
    parts = fn(); scene = trimesh.Scene()
    for i, (m, (rgba, rough, metal, em)) in enumerate(parts):
        m = m.copy()
        kw = dict(baseColorFactor=rgba, roughnessFactor=rough, metallicFactor=metal)
        if em is not None: kw["emissiveFactor"] = em
        m.visual = trimesh.visual.TextureVisuals(material=PBRMaterial(**kw))
        scene.add_geometry(m, node_name=f"{name}_{i}")
    scene.export(f"{OUT}/models/{name}.glb")
    if name not in ("platform",):
        thumb(parts, f"{OUT}/thumbs/{name}.png")
    print(name, os.path.getsize(f"{OUT}/models/{name}.glb"))

# ---------------- Ovoz effektlari (WAV, 22050 Hz, mono) ----------------
SR = 22050
rng = np.random.default_rng(7)


def save(name, x):
    x = np.clip(x / (np.abs(x).max() + 1e-9) * 0.85, -1, 1)
    with wave.open(f"{OUT}/sounds/{name}.wav", "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((x * 32767).astype(np.int16).tobytes())


def tt(d): return np.arange(int(SR * d)) / SR


def env(n, a=0.005, r=None):
    e = np.ones(n); k = max(1, int(a * SR)); e[:k] = np.linspace(0, 1, k)
    if r: e *= np.exp(-np.arange(n) / (r * SR))
    return e


def lowpass(x, alpha):
    y = np.zeros_like(x); acc = 0.0
    al = np.broadcast_to(alpha, x.shape)
    for i, v in enumerate(x):
        acc += al[i] * (v - acc); y[i] = acc
    return y


def tone(f, d, r=0.15, kind="sine"):
    t = tt(d); ph = 2 * np.pi * f * t
    w = np.sin(ph) if kind == "sine" else np.sign(np.sin(ph)) * 0.5 + np.sin(ph) * 0.5
    return w * env(len(t), 0.005, r)


t = tt(0.35); save("throw", lowpass(rng.standard_normal(len(t)), 0.08 + 0.3 * t / 0.35) * np.sin(np.pi * t / 0.35))
t = tt(0.18); save("wood", (lowpass(rng.standard_normal(len(t)), 0.25) + 0.6 * np.sin(2 * np.pi * 180 * t)) * env(len(t), 0.001, 0.04))
t = tt(0.12); save("stone", (rng.standard_normal(len(t)) * 0.5 + np.sin(2 * np.pi * 900 * t)) * env(len(t), 0.0005, 0.02))
t = tt(0.3); save("pop", np.sin(2 * np.pi * (300 * t + 1400 * t * t)) * env(len(t), 0.002, 0.09))
t = tt(1.1); save("boom", lowpass(rng.standard_normal(len(t)), 0.06) * env(len(t), 0.002, 0.3)
                  + 0.8 * np.sin(2 * np.pi * (70 - 30 * t) * t) * env(len(t), 0.002, 0.25))
save("star", np.concatenate([tone(f, 0.09, 0.08) for f in (988, 1319, 1760)]))
save("win", np.concatenate([tone(f, d, 0.2, "sq") for f, d in ((523, .14), (659, .14), (784, .14), (1047, .45))]))
save("lose", np.concatenate([tone(f, d, 0.25, "sq") for f, d in ((392, .2), (330, .2), (262, .5))]))
save("tick", tone(880, 0.12, 0.05))
save("go", tone(1320, 0.35, 0.15, "sq"))
save("hurt", np.concatenate([tone(220, 0.08, 0.05, "sq"), tone(170, 0.12, 0.06, "sq")]))
print("sounds ok")

# ---------------- Ilova ikonkasi ----------------
if RES:
    from PIL import Image, ImageDraw
    mon = Image.open(f"{OUT}/thumbs/monster.png").convert("RGBA")
    crt = Image.open(f"{OUT}/thumbs/crate.png").convert("RGBA")
    for folder, px in [("mipmap-mdpi", 48), ("mipmap-hdpi", 72), ("mipmap-xhdpi", 96),
                       ("mipmap-xxhdpi", 144), ("mipmap-xxxhdpi", 192)]:
        S = 512
        icon = Image.new("RGBA", (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(icon)
        d.rounded_rectangle([16, 16, S - 16, S - 16], radius=110, fill=(255, 122, 26, 255))
        d.ellipse([60, 360, 452, 470], fill=(92, 201, 74, 255))
        icon.alpha_composite(crt.resize((230, 230)), (40, 190))
        icon.alpha_composite(mon.resize((300, 300)), (180, 90))
        os.makedirs(f"{RES}/{folder}", exist_ok=True)
        icon.resize((px, px), Image.LANCZOS).save(f"{RES}/{folder}/ic_launcher.png")
    print("icon ok")
