#!/usr/bin/env python3
"""ultimate_survival のアート一式を決定的に生成する。
実行: python3 agent/art/gen.py  (リポジトリ直下で)
生成物: assets/ultimate_survival/{textures,models,items,blockstates,lang} と agent/art/*.png
"""
import json, math, os, random, colorsys
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
AS = os.path.join(ROOT, "src/main/resources/assets/ultimate_survival")
ART = os.path.join(ROOT, "agent/art")
NS = "ultimate_survival"

def wjson(rel, obj):
    p = os.path.join(AS, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2, sort_keys=False)
        f.write("\n")

def wpng(rel, img):
    p = os.path.join(AS, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    (img.im if isinstance(img, T) else img).save(p)

# ---------------------------------------------------------------- 描画補助
def darken(c, f=0.5):
    r, g, b = [x / 255 for x in c[:3]]
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    s = min(1.0, s * 1.15 + 0.05)
    r, g, b = colorsys.hsv_to_rgb(h, s, v * f)
    return (round(r * 255), round(g * 255), round(b * 255), 255)

class T:
    def __init__(self, w=16, h=16):
        self.im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.w, self.h = w, h
    def p(self, x, y, c):
        x, y = int(x), int(y)
        if 0 <= x < self.w and 0 <= y < self.h:
            self.im.putpixel((x, y), tuple(c[:3]) + (255,))
    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.im.getpixel((x, y))
        return (0, 0, 0, 0)
    def line(self, x0, y0, x1, y1, c):
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx = 1 if x0 < x1 else -1
        sy = 1 if y0 < y1 else -1
        err = dx + dy
        while True:
            self.p(x0, y0, c)
            if x0 == x1 and y0 == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy; x0 += sx
            if e2 <= dx:
                err += dx; y0 += sy
    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.p(x, y, c)
    def poly(self, pts, c):
        d = ImageDraw.Draw(self.im)
        d.polygon(pts, fill=tuple(c[:3]) + (255,))
    def outline(self, f=0.5):
        src = self.im.copy()
        for y in range(self.h):
            for x in range(self.w):
                if src.getpixel((x, y))[3] == 0:
                    ns = []
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nx, ny = x + dx, y + dy
                        if 0 <= nx < self.w and 0 <= ny < self.h:
                            q = src.getpixel((nx, ny))
                            if q[3]:
                                ns.append(q)
                    if ns:
                        # 隣の色のうち最も暗い物を基準に、色相を保って暗くする
                        q = min(ns, key=lambda c: sum(c[:3]))
                        self.im.putpixel((x, y), darken(q, f))
        return self

def hexc(s):
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))

# パレット（暗→明）
BARK  = [hexc(x) for x in ("3b2a1a", "52391f", "6b4a2b", "85603a")]
WOOD  = [hexc(x) for x in ("7a5530", "9a7140", "b88c52", "d2a96c")]
PALE  = [hexc(x) for x in ("b99455", "d2b074", "e6cb98", "f3e4bb")]
STEEL = [hexc(x) for x in ("5d6872", "8793a0", "b9c3cc", "e6ecf0")]
STONE = [hexc(x) for x in ("55555a", "75757a", "929296", "b0b0b2")]
CORD  = [hexc(x) for x in ("7d5f33", "9c7a45", "bd9a5c", "d8bc82")]
GREEN = [hexc(x) for x in ("46621f", "62832f", "87a845", "b0c868")]
CLAYR = [hexc(x) for x in ("756d62", "8f877a", "a89f90", "bdb4a3")]   # 生の粘土(灰色がかった)
CLAYF = [hexc(x) for x in ("6e2f1e", "8e3f27", "a85232", "c26a42")]   # 焼けた赤茶

# ---------------------------------------------------------------- アイテム絵
def diag_stick(t, x0, y0, x1, y1, cols, thick=2):
    n = max(abs(x1 - x0), abs(y1 - y0))
    for i in range(n + 1):
        x = x0 + (x1 - x0) * i / n
        y = y0 + (y1 - y0) * i / n
        t.p(round(x), round(y), cols[2])
        if thick >= 2:
            t.p(round(x) + 1, round(y), cols[1])
            t.p(round(x), round(y) - 1, cols[3])

def tex_steel_knife():
    t = T()
    # 木の柄
    for i in range(4):
        x, y = 2 + i, 13 - i
        t.p(x, y, WOOD[2]); t.p(x + 1, y, WOOD[1]); t.p(x, y + 1, WOOD[0])
    t.p(1, 14, WOOD[0]); t.p(2, 14, WOOD[1])
    t.p(3, 12, WOOD[3]); t.p(4, 11, WOOD[3])
    # 鍔
    t.p(4, 9, STEEL[0]); t.p(5, 10, STEEL[1]); t.p(6, 11, STEEL[0])
    t.p(5, 9, STEEL[1]); t.p(6, 10, STEEL[0])
    # 刃
    for i in range(9):
        x, y = 6 + i, 9 - i
        t.p(x, y, STEEL[3])          # 峰のハイライト
        if i < 8:
            t.p(x, y + 1, STEEL[2])
        if i < 6:
            t.p(x - 1, y + 1, STEEL[1])
        if i < 3:
            t.p(x - 1, y + 2, STEEL[0])
    t.p(14, 1, STEEL[3])
    return t.outline()

def tex_pebble():
    t = T()
    rows = {5: (5, 9), 6: (4, 11), 7: (3, 12), 8: (3, 12), 9: (3, 12), 10: (4, 11), 11: (5, 10)}
    rng = random.Random(11)
    for y, (a, b) in rows.items():
        for x in range(a, b + 1):
            k = 2
            if y <= 6 or (x - a) < 2 and y < 9: k = 3
            if y >= 10 or x >= b - 1: k = 1
            if rng.random() < 0.12: k = max(0, k - 1)
            t.p(x, y, STONE[k])
    t.p(5, 6, STONE[3]); t.p(6, 6, STONE[3]); t.p(4, 7, STONE[3])
    t.p(8, 8, STONE[0]); t.p(9, 9, STONE[1])
    t.p(11, 11, STONE[0])
    return t.outline()

def tex_plant_fiber():
    t = T()
    strands = [
        [(2, 13), (3, 12), (3, 11), (4, 10), (5, 9), (5, 8), (6, 7), (7, 6), (8, 5), (9, 4)],
        [(5, 14), (5, 13), (6, 12), (7, 11), (7, 10), (8, 9), (9, 8), (10, 7), (11, 6), (12, 5)],
        [(8, 14), (8, 13), (9, 12), (9, 11), (10, 10), (11, 9), (11, 8), (12, 7), (13, 6), (13, 5)],
        [(3, 9), (4, 8), (5, 7), (6, 6), (6, 5), (7, 4), (8, 3), (9, 2)],
    ]
    for i, s in enumerate(strands):
        for j, (x, y) in enumerate(s):
            t.p(x, y, GREEN[1 + ((i + j) % 3 == 0) + (j > 6)])
    for (x, y) in [(3, 13), (6, 13), (9, 13), (13, 4), (12, 4), (10, 3)]:
        t.p(x, y, GREEN[3])
    return t.outline()

def tex_cordage():
    t = T()
    # 輪にまとめた紐（撚りの斜め縞が見える）と垂れた端
    for y in range(16):
        for x in range(16):
            dx, dy = (x + 0.5 - 7.5) / 6.4, (y + 0.5 - 7.5) / 5.6
            r = math.hypot(dx, dy)
            ix, iy = (x + 0.5 - 7.5) / 3.2, (y + 0.5 - 7.5) / 2.4
            if r <= 1 and math.hypot(ix, iy) > 1:
                ang = math.atan2(dy, dx)
                k = int((ang + math.pi) / (2 * math.pi) * 14 + r * 3) % 2
                c = CORD[2 + k] if dy < 0.1 else CORD[0 + k + (dy < 0.5)]
                t.p(x, y, c)
    t.line(11, 11, 13, 14, CORD[2]); t.line(12, 11, 14, 14, CORD[1])
    t.p(13, 15, CORD[3]); t.p(14, 15, CORD[2]); t.p(12, 15, CORD[1])
    return t.outline()

def draw_axe_head(t, pts):
    t.poly(pts, STONE[2])
    xs = [p[0] for p in pts]; ys = [p[1] for p in pts]
    for y in range(min(ys), max(ys) + 1):
        for x in range(min(xs), max(xs) + 1):
            if t.get(x, y)[3]:
                rel = (y - min(ys)) / max(1, (max(ys) - min(ys)))
                t.p(x, y, STONE[3] if rel < 0.25 else STONE[2] if rel < 0.55 else STONE[1] if rel < 0.85 else STONE[0])

def tex_stone_axe_head():
    t = T()
    draw_axe_head(t, [(2, 5), (8, 4), (13, 2), (14, 3), (14, 11), (13, 12), (8, 11), (2, 10)])
    # 打ち欠きの面（刃は右）
    for (x, y) in [(5, 6), (6, 7), (5, 8), (9, 5), (9, 9), (10, 7)]:
        t.p(x, y, STONE[0])
    for (x, y) in [(3, 6), (4, 7), (8, 6), (11, 4), (12, 5), (11, 8)]:
        t.p(x, y, STONE[3])
    for y in range(3, 12):
        t.p(14, y, STONE[3]) if t.get(14, y)[3] else None
    return t.outline()

def tex_stone_axe():
    t = T()
    # 柄
    for i in range(10):
        x, y = 2 + i, 14 - i
        t.p(x, y, WOOD[2]); t.p(x + 1, y, WOOD[1]); t.p(x, y + 1, WOOD[0]); t.p(x - 1, y, WOOD[3]) if i % 3 == 0 else None
    # 頭
    draw_axe_head(t, [(8, 1), (12, 1), (15, 3), (15, 7), (12, 8), (9, 6)])
    t.p(13, 2, STONE[3]); t.p(14, 4, STONE[3]); t.p(14, 6, STONE[3])
    t.p(11, 4, STONE[0]); t.p(12, 6, STONE[0])
    # 紐で縛った跡（斜めの巻き）
    for i, (x, y) in enumerate([(6, 9), (7, 8), (8, 7)]):
        c = CORD[3] if i % 2 == 0 else CORD[1]
        t.p(x, y, c); t.p(x + 1, y, CORD[2]); t.p(x - 1, y + 1, c)
        t.p(x, y + 1, CORD[0]); t.p(x + 1, y + 1, CORD[0])
    t.p(5, 10, CORD[2]); t.p(4, 11, CORD[1]); t.p(5, 11, CORD[1])   # 垂れた端
    return t.outline()

def tex_firewood():
    t = T()
    # 四つ割り：木口（扇形）を手前に、割れ面と樹皮が見える
    cx, cy, R = 3, 13, 8.2
    def shape(ox, oy, front):
        for y in range(16):
            for x in range(16):
                dx, dy = x - cx, cy - y
                if dx >= 0 and dy >= 0 and dx * dx + dy * dy <= R * R:
                    d = math.hypot(dx, dy)
                    arc = d > R - 1.6
                    xx, yy = x + ox, y + oy
                    if front:
                        if arc:
                            c = BARK[2] if (x + y) % 3 else BARK[1]
                        else:
                            ring = int(d) % 3
                            c = (PALE[2], PALE[1], PALE[3])[ring]
                            if dx <= 1 or dy <= 1:   # 割れ面の縁
                                c = PALE[3] if ring != 1 else PALE[2]
                    else:
                        c = BARK[1] if arc else WOOD[1]
                        if not arc and (dx <= 1 or dy <= 1): c = WOOD[0]
                    t.p(xx, yy, c)
    for k in range(5, 0, -1):
        shape(k, -k, False)
    shape(0, 0, True)
    # 割れ面の筋
    for x in (4, 6): t.p(x, 12, WOOD[1])
    for y in (11, 9): t.p(3, y, WOOD[1])
    t.p(8, 10, BARK[3]); t.p(9, 8, BARK[3])
    return t.outline()

def tex_kindling():
    t = T()
    cols = [PALE[2], PALE[1], PALE[3], PALE[2]]
    ends = [(10, 5), (12, 5), (14, 5), (15, 7)]
    for i in range(4):
        x0, y0 = 1 + 2 * i, 14
        x1, y1 = ends[i]
        t.line(x0, y0, x1, y1, cols[i])
        t.p(x1, y1, PALE[3]); t.p(x0, y0, PALE[0])   # 割れ口
    for (x, y) in [(5, 10), (8, 11), (10, 9), (12, 8)]:
        t.p(x, y, PALE[0])
    # 紐で束ねる
    for x in range(7, 11):
        t.p(x, x, CORD[0]); t.p(x + 1, x, CORD[2])
    return t.outline()

def tex_feather_stick():
    t = T()
    for i in range(12):
        x, y = 2 + i, 13 - i
        t.p(x, y, PALE[1]); t.p(x + 1, y, PALE[0])
    curl = (0xf6, 0xee, 0xd6); shade = (0xd9, 0xc9, 0x9f)
    # くるくるの削りくず
    for cx, cy in ((5, 10), (8, 7), (11, 4)):
        # 左上へ巻く
        for (dx, dy, c) in [(-1, -1, curl), (-2, -1, curl), (-3, 0, shade), (-2, 1, curl), (-1, 1, shade)]:
            t.p(cx + dx, cy + dy, c)
        # 右下へ巻く
        for (dx, dy, c) in [(2, 2, curl), (3, 2, curl), (4, 1, shade), (3, 0, curl), (2, 0, shade)]:
            t.p(cx + dx, cy + dy, c)
    t.p(14, 2, PALE[3]); t.p(13, 3, PALE[2])
    return t.outline()

def tex_bow_drill():
    t = T()
    # 弓（左上に膨らむ曲線）
    p0, p1, p2 = (2, 13), (0, 1), (13, 2)
    prev = None
    for i in range(0, 41):
        s = i / 40
        x = (1 - s) ** 2 * p0[0] + 2 * (1 - s) * s * p1[0] + s * s * p2[0]
        y = (1 - s) ** 2 * p0[1] + 2 * (1 - s) * s * p1[1] + s * s * p2[1]
        t.p(round(x), round(y), WOOD[1] if i % 5 else WOOD[2])
        t.p(round(x) + 1, round(y), WOOD[0]) if t.get(round(x) + 1, round(y))[3] == 0 and i % 3 == 0 else None
    # 弦
    t.line(2, 13, 13, 2, CORD[3])
    # 錐（弦に巻いた棒）
    t.line(6, 7, 10, 11, WOOD[3]); t.line(7, 7, 11, 11, WOOD[2]); t.line(7, 6, 11, 10, WOOD[1])
    t.p(11, 12, BARK[1]); t.p(12, 12, BARK[0])   # 先端の焦げ
    t.p(5, 6, WOOD[3])
    return t.outline()

def tex_wooden_spear():
    t = T()
    for i in range(14):
        x, y = 1 + i, 14 - i
        t.p(x, y, WOOD[2]); t.p(x + 1, y, WOOD[1]) if i < 11 else None
        t.p(x, y + 1, WOOD[0]) if i < 11 else None
        if i % 4 == 1: t.p(x - 1, y, WOOD[3])
    # 削り出した穂先（焼き締めた色）
    for (x, y, c) in [(11, 4, PALE[2]), (12, 3, PALE[3]), (13, 2, BARK[3]), (14, 1, BARK[2]),
                      (12, 4, PALE[1]), (13, 3, BARK[3]), (14, 2, BARK[1]), (15, 0, BARK[1])]:
        t.p(x, y, c)
    return t.outline()

def pot_shape(t, cols, interior, water=None, steam=False, rng_seed=3, layers=False):
    rng = random.Random(rng_seed)
    prof = {5: 5, 6: 6, 7: 6, 8: 7, 9: 7, 10: 6, 11: 6, 12: 5, 13: 4}   # 半幅
    for y, hw in prof.items():
        for x in range(8 - hw, 8 + hw):
            u = (x - (8 - hw)) / (2 * hw)
            k = 3 if u < 0.2 else 2 if u < 0.5 else 1 if u < 0.8 else 0
            if rng.random() < 0.10: k = max(0, min(3, k + rng.choice((-1, 1))))
            t.p(x, y, cols[k])
    # 口縁（楕円のリング）
    for y in range(2, 8):
        for x in range(0, 16):
            d = ((x + 0.5 - 8) / 5.6) ** 2 + ((y + 0.5 - 5) / 2.7) ** 2
            din = ((x + 0.5 - 8) / 4.1) ** 2 + ((y + 0.5 - 5) / 1.8) ** 2
            if din <= 1:
                t.p(x, y, water[1] if water else interior)
            elif d <= 1:
                u = (x - 2) / 12
                t.p(x, y, cols[3] if u < 0.4 else cols[2] if u < 0.75 else cols[1])
    if water:
        t.p(6, 5, water[2]); t.p(7, 4, water[2]); t.p(10, 5, water[0]); t.p(9, 6, water[0])
    else:
        t.p(6, 5, darken(interior, 1.4)); t.p(9, 4, darken(interior, 0.8))
    if steam:
        for (x, y) in [(6, 2), (7, 1), (6, 0), (9, 2), (10, 1), (9, 0), (8, 3)]:
            t.p(x, y, (0xf2, 0xf5, 0xf8))
        t.p(7, 2, (0xd8, 0xe0, 0xe8)); t.p(10, 2, (0xd8, 0xe0, 0xe8))
    return t

def tex_raw_clay_pot():
    t = pot_shape(T(), CLAYR, (0x4d, 0x47, 0x3e), rng_seed=5)
    return t.outline()

def tex_clay_pot():
    t = pot_shape(T(), CLAYF, (0x3a, 0x1a, 0x12), rng_seed=7)
    return t.outline()

def tex_water_pot(kind):
    water = {
        "raw":      [hexc("5c5a2e"), hexc("6e6c38"), hexc("8b8a4c")],   # 濁った緑茶色
        "filtered": [hexc("5f8478"), hexc("77a191"), hexc("a5c9bb")],   # 少し澄んだ
        "boiled":   [hexc("2f6fc4"), hexc("4a90e2"), hexc("a8d4ff")],   # 澄んだ青
    }[kind]
    t = pot_shape(T(), CLAYF, None, water=water, steam=(kind == "boiled"), rng_seed=7)
    return t.outline()

def tex_water_filter():
    t = T()
    prof = {5: 5, 6: 6, 7: 6, 8: 7, 9: 7, 10: 6, 11: 6, 12: 5, 13: 4}
    layer_cols = {  # 上から 繊維 / 砂 / 木炭 / 砂利
        0: GREEN[2], 1: GREEN[1], 2: hexc("d9c88a"), 3: hexc("c8b673"), 4: hexc("2c2a2a"),
        5: hexc("3d3a3a"), 6: hexc("77777a"), 7: hexc("94949a"), 8: hexc("6a6a6e"),
    }
    rng = random.Random(9)
    for y, hw in prof.items():
        for x in range(8 - hw, 8 + hw):
            edge = x < 8 - hw + 1 or x >= 8 + hw - 1
            if edge:
                u = (x - (8 - hw)) / (2 * hw)
                t.p(x, y, CLAYF[3] if u < 0.5 else CLAYF[1])
            else:
                if y <= 6: c = GREEN[1] if (x + y) % 2 else GREEN[2]
                elif y <= 8: c = hexc("e2d192") if rng.random() > .2 else hexc("c2b06c")
                elif y <= 10: c = hexc("26242a") if rng.random() > .25 else hexc("4a4750")
                else: c = hexc("8a8a8e") if rng.random() > .3 else hexc("66666a")
                t.p(x, y, c)
    # 層の境目に影
    for y in (9, 11):
        for x in range(8 - prof[y] + 1, 8 + prof[y] - 1):
            c = t.get(x, y)
            t.p(x, y, darken(c, 0.8))
    for y in range(2, 8):
        for x in range(0, 16):
            d = ((x + 0.5 - 8) / 5.6) ** 2 + ((y + 0.5 - 5) / 2.7) ** 2
            din = ((x + 0.5 - 8) / 4.1) ** 2 + ((y + 0.5 - 5) / 1.8) ** 2
            if din <= 1:
                t.p(x, y, GREEN[2] if (x + y) % 2 else GREEN[1])
            elif d <= 1:
                u = (x - 2) / 12
                t.p(x, y, CLAYF[3] if u < 0.4 else CLAYF[2] if u < 0.75 else CLAYF[1])
    return t.outline()

# ---------------------------------------------------------------- ブロック用テクスチャ（縁取り無し・16x16埋め）
def tex_firewood_side(horizontal=False):
    t = T()
    rng = random.Random(21)
    for x in range(16):
        base = [2, 1, 2, 3, 2, 1, 0, 1, 2, 2, 3, 2, 1, 0, 1, 2][x]
        for y in range(16):
            k = base
            if rng.random() < 0.18: k = max(0, min(3, k + rng.choice((-1, 1))))
            if (x * 7 + y * 3) % 23 == 0: k = 0
            t.p(x, y, BARK[k])
    for y in (3, 9, 13):   # 横に走る割れ目
        for x in range(16):
            if (x + y) % 5 < 3: t.p(x, y, BARK[0])
    return t.im.transpose(Image.Transpose.TRANSPOSE) if horizontal else t.im

def tex_firewood_end():
    t = T()
    rng = random.Random(22)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d > 7.3:
                k = BARK[1] if rng.random() < .6 else BARK[2]
            else:
                ring = int(d * 1.15) % 3
                k = (WOOD[3], WOOD[2], WOOD[1])[ring]
                if rng.random() < .08: k = WOOD[1]
                if d < 1.6: k = WOOD[0]
            t.p(x, y, k)
    for i in range(1, 8):   # 乾燥割れ
        t.p(8 + i, 8, WOOD[0]) if i < 5 else None
    return t.im

def tex_kindling_side():
    t = T()
    rng = random.Random(23)
    for x in range(16):
        base = [1, 2, 1, 3, 2, 1, 2, 3, 1, 2, 2, 1, 3, 2, 1, 2][x]
        for y in range(16):
            k = base
            if rng.random() < 0.15: k = max(0, min(3, k + rng.choice((-1, 1))))
            t.p(x, y, PALE[k])
    return t.im

def tex_shavings():
    t = T()
    rng = random.Random(24)
    for y in range(16):
        for x in range(16):
            k = rng.choice([(0xf4, 0xec, 0xd4), (0xe8, 0xdc, 0xbc), (0xfa, 0xf6, 0xe8), (0xd8, 0xc8, 0xa0)])
            t.p(x, y, k)
    # くるくるの筋
    for cx, cy in ((3, 3), (11, 4), (6, 10), (13, 12), (2, 13)):
        for (dx, dy) in [(0, 0), (1, 0), (2, 1), (2, 2), (1, 3), (0, 3)]:
            t.p((cx + dx) % 16, (cy + dy) % 16, (0xc4, 0xb0, 0x84))
    return t.im

def tex_ember():
    t = T()
    rng = random.Random(25)
    for y in range(16):
        for x in range(16):
            r = rng.random()
            k = (0xff, 0x8a, 0x1c) if r < .5 else (0xff, 0xa8, 0x2e) if r < .8 else (0xff, 0xd0, 0x5a)
            t.p(x, y, k)
    for (x, y) in [(3, 3), (4, 4), (5, 4), (9, 8), (10, 9), (11, 9), (6, 12), (13, 3), (2, 10), (12, 13)]:
        t.p(x, y, (0xc8, 0x34, 0x10))
    for (x, y) in [(7, 6), (8, 7), (13, 6), (5, 9), (10, 12)]:
        t.p(x, y, (0xff, 0xf0, 0x9a))
    return t.im

def tex_leaf_bed_top():
    t = T()
    rng = random.Random(26)
    leafc = [hexc(x) for x in ("2f5a1c", "3f7a26", "58952f", "78b341", "9cc65a")]
    for y in range(16):
        for x in range(16):
            t.p(x, y, leafc[rng.choice((0, 1, 1, 2, 2, 2, 3))])
    # 葉の形
    for cx, cy in ((3, 3), (10, 2), (6, 7), (13, 8), (2, 11), (9, 12), (14, 14)):
        t.p(cx, cy, leafc[4]); t.p(cx + 1, cy + 1, leafc[3]); t.p(cx + 1, cy, leafc[4]); t.p(cx, cy + 1, leafc[0])
    # 草（細い線）
    for sx, sy in ((1, 6), (7, 1), (12, 5), (5, 14), (11, 10)):
        for i in range(3):
            t.p(sx + (i > 1), sy + i, hexc("a6c94a") if i == 0 else hexc("6e9a30"))
    return t.im

def tex_leaf_bed_side():
    t = T()
    rng = random.Random(27)
    leafc = [hexc(x) for x in ("2f5a1c", "3f7a26", "58952f", "78b341")]
    for y in range(16):
        for x in range(16):
            if y < 4:
                t.p(x, y, leafc[rng.choice((1, 2, 2, 3))])
            elif y < 8:
                t.p(x, y, hexc("8a6a35") if rng.random() < .6 else hexc("a58847"))   # 枯れ草
            else:
                t.p(x, y, hexc("6b5232") if rng.random() < .5 else hexc("7d6140"))
    for x in range(0, 16, 3):
        t.p(x, 4, leafc[0]); t.p(x + 1, 5, hexc("6b5232"))
    return t.im

# ---------------------------------------------------------------- 一覧
ITEMS = [  # id, 日本語名, テクスチャ関数, handheld
    ("steel_knife", "鋼のナイフ", tex_steel_knife, True),
    ("pebble", "石ころ", tex_pebble, False),
    ("plant_fiber", "植物繊維", tex_plant_fiber, False),
    ("cordage", "植物の紐", tex_cordage, False),
    ("stone_axe_head", "石の斧頭", tex_stone_axe_head, False),
    ("stone_axe", "石斧", tex_stone_axe, True),
    ("firewood", "薪", tex_firewood, False),
    ("kindling", "焚き付け", tex_kindling, False),
    ("feather_stick", "フェザースティック", tex_feather_stick, False),
    ("bow_drill", "弓きり式の道具", tex_bow_drill, True),
    ("wooden_spear", "木の槍", tex_wooden_spear, True),
    ("raw_clay_pot", "生の土器", tex_raw_clay_pot, False),
    ("clay_pot", "土器", tex_clay_pot, False),
    ("water_pot_raw", "土器の水（生水）", lambda: tex_water_pot("raw"), False),
    ("water_pot_filtered", "土器の水（ろ過）", lambda: tex_water_pot("filtered"), False),
    ("water_pot_boiled", "土器の水（煮沸）", lambda: tex_water_pot("boiled"), False),
    ("water_filter", "ろ過器", tex_water_filter, False),
]
LEAF_BED_NAME = "寝床"
FIRE_PIT_NAME = "組んだ焚き火"

# ---------------------------------------------------------------- ブロックモデル（要素）
TEX_REF = {"bs": "#bark_v", "bh": "#bark_h", "be": "#bark_end", "ks": "#kind", "sh": "#shav", "em": "#ember"}

def box(f, t, faces, rot=None):
    e = {"from": list(f), "to": list(t), "faces": faces}
    if rot: e["rotation"] = rot
    return e

def F(tex, uv): return {"uv": uv, "texture": tex}

def log_vertical(cx, cz, h, w, rot=None, y0=0):
    """縦の薪（側面は縦筋、上下は木口）。rot で傾ける"""
    x0, x1, z0, z1 = cx - w / 2, cx + w / 2, cz - w / 2, cz + w / 2
    uvs = [0, 0, w, h]
    faces = {"north": F("#bark_v", uvs), "south": F("#bark_v", [w, 0, 2 * w, h]),
             "east": F("#bark_v", [0, 2, w, h + 2]), "west": F("#bark_v", [w, 2, 2 * w, h + 2]),
             "up": F("#bark_end", [0, 0, 16, 16]), "down": F("#bark_end", [0, 0, 16, 16])}
    # uv は 0..16 に収める
    for k in ("north", "south", "east", "west"):
        u = faces[k]["uv"]
        faces[k]["uv"] = [u[0], u[1], u[2], min(16, u[3])]
    return box((x0, y0, z0), (x1, y0 + h, z1), faces, rot)

def log_x(y0, z0, w, hgt, xa=2, xb=14):
    """X方向に寝かせた薪"""
    L = xb - xa
    faces = {"north": F("#bark_h", [0, 0, L, hgt]), "south": F("#bark_h", [0, 4, L, 4 + hgt]),
             "up": F("#bark_h", [0, 8, L, 8 + w]) if False else F("#bark_h", [0, 8, L, 8 + w]),
             "down": F("#bark_h", [0, 8, L, 8 + w]),
             "west": F("#bark_end", [0, 0, 16, 16]), "east": F("#bark_end", [0, 0, 16, 16])}
    return box((xa, y0, z0), (xb, y0 + hgt, z0 + w), faces)

def log_z(y0, x0, w, hgt, za=2, zb=14):
    """Z方向に寝かせた薪（上面の筋は縦＝Z方向）"""
    L = zb - za
    faces = {"north": F("#bark_end", [0, 0, 16, 16]), "south": F("#bark_end", [0, 0, 16, 16]),
             "up": F("#bark_v", [0, 0, w, L]), "down": F("#bark_v", [4, 0, 4 + w, L]),
             "west": F("#bark_h", [0, 0, L, hgt]), "east": F("#bark_h", [0, 4, L, 4 + hgt])}
    return box((x0, y0, za), (x0 + w, y0 + hgt, zb), faces)

def stick(x, z, h, y0=0, rot=None, w=1):
    f = F("#kind", [0, 0, w, h])
    faces = {k: dict(f) for k in ("north", "south", "east", "west")}
    faces["up"] = F("#kind", [0, 0, 2, 2]); faces["down"] = F("#kind", [0, 0, 2, 2])
    return box((x, y0, z), (x + w, y0 + h, z + w), faces, rot)

def stick_x(y0, z, xa, xb):
    L = xb - xa
    faces = {"north": F("#kind", [0, 0, L, 1]), "south": F("#kind", [0, 0, L, 1]),
             "up": F("#kind", [0, 0, L, 1]), "down": F("#kind", [0, 0, L, 1]),
             "east": F("#kind", [0, 0, 1, 1]), "west": F("#kind", [0, 0, 1, 1])}
    return box((xa, y0, z), (xb, y0 + 1, z + 1), faces)

def mound(f, t, tex):
    fc = {k: F(tex, [0, 0, 8, 8]) for k in ("north", "south", "east", "west", "up", "down")}
    return box(f, t, fc)

def lean(cx, cz, h, w, axis, angle, origin):
    return log_vertical(cx, cz, h, w, {"origin": list(origin), "axis": axis, "angle": angle})

def fire_pit_elements(style, stage):
    els = []
    if style == "teepee":
        # 3本を中心に立てかける。傾き 22.5°：根元 4.5 離れ、高さ 12 でほぼ中心へ
        els.append(lean(8, 12.5, 12, 3, "x", -22.5, (8, 0, 12.5)))                 # 南側
        els.append(lean(8, 3.5, 12, 3, "x", 22.5, (8, 0, 3.5)))                  # 北側
        els.append(lean(3.5, 8, 12, 3, "z", -22.5, (3.5, 0, 8)))                   # 西側
        # 焚き付け（中に細い割り木）
        els.append(stick(7, 7, 6, rot={"origin": [7.5, 0, 7.5], "axis": "x", "angle": -22.5}))
        els.append(stick(8, 8, 6, rot={"origin": [8.5, 0, 8.5], "axis": "z", "angle": 22.5}))
        els.append(stick(7, 8, 5))
        els.append(stick_x(0, 9, 6, 11))
    else:
        # 井桁：2段（各段2本）。下段 X方向、上段 Z方向
        els.append(log_x(0, 2, 4, 4)); els.append(log_x(0, 10, 4, 4))
        els.append(log_z(4, 2, 4, 4)); els.append(log_z(4, 10, 4, 4))
        # 中に焚き付け（真ん中の空間）
        els.append(stick_x(0, 7, 6, 10)); els.append(stick_x(1, 8, 6, 10))
        els.append(stick(7, 7, 5)); els.append(stick(8, 8, 5))
    if stage == "tinder":
        els.append(mound((5.5, 0, 5.5), (10.5, 1.5, 10.5), "#shav"))
        els.append(mound((6.5, 1.5, 6.5), (9.5, 3, 9.5), "#shav"))
        els.append(mound((4.5, 0, 7), (6, 1, 9), "#shav"))
    elif stage == "ember":
        els.append(mound((5.5, 0, 5.5), (10.5, 1.5, 10.5), "#ember"))
        els.append(mound((6.5, 1.5, 6.5), (9.5, 2.5, 9.5), "#ember"))
    return els

def fire_pit_model(style, stage):
    return {"parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}:block/firewood_side",
                         "bark_v": f"{NS}:block/firewood_side", "bark_h": f"{NS}:block/firewood_side_h",
                         "bark_end": f"{NS}:block/firewood_end", "kind": f"{NS}:block/kindling_side",
                         "shav": f"{NS}:block/shavings", "ember": f"{NS}:block/ember"},
            "elements": fire_pit_elements(style, stage)}

def leaf_bed_model():
    faces = {"up": F("#top", [0, 0, 16, 16]), "down": F("#side", [0, 0, 16, 16]),
             "north": F("#side", [0, 13, 16, 16]), "south": F("#side", [0, 13, 16, 16]),
             "east": F("#side", [0, 13, 16, 16]), "west": F("#side", [0, 13, 16, 16])}
    return {"parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}:block/leaf_bed_top", "top": f"{NS}:block/leaf_bed_top",
                         "side": f"{NS}:block/leaf_bed_side"},
            "elements": [box((0, 0, 0), (16, 3, 16), faces)]}

# ---------------------------------------------------------------- 簡易レンダラ
def _sub(a, b): return (a[0] - b[0], a[1] - b[1], a[2] - b[2])
def _add(a, b): return (a[0] + b[0], a[1] + b[1], a[2] + b[2])
def _mul(a, k): return (a[0] * k, a[1] * k, a[2] * k)
def _rot(v, origin, axis, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    x, y, z = _sub(v, origin)
    if axis == "x": y, z = y * c - z * s, y * s + z * c
    elif axis == "y": x, z = x * c + z * s, -x * s + z * c
    else: x, y = x * c - y * s, x * s + y * c
    return _add((x, y, z), origin)
def _rotv(v, axis, deg): return _rot(v, (0, 0, 0), axis, deg)

def face_geom(e, name):
    x0, y0, z0 = e["from"]; x1, y1, z1 = e["to"]
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    return {
        "up": ((x0, y1, z0), (dx, 0, 0), (0, 0, dz), (0, 1, 0)),
        "down": ((x0, y0, z1), (dx, 0, 0), (0, 0, -dz), (0, -1, 0)),
        "north": ((x1, y1, z0), (-dx, 0, 0), (0, -dy, 0), (0, 0, -1)),
        "south": ((x0, y1, z1), (dx, 0, 0), (0, -dy, 0), (0, 0, 1)),
        "west": ((x0, y1, z0), (0, 0, dz), (0, -dy, 0), (-1, 0, 0)),
        "east": ((x1, y1, z1), (0, 0, -dz), (0, -dy, 0), (1, 0, 0)),
    }[name]

SHADE = {(0, 1, 0): 1.0, (0, -1, 0): 0.5}

def render_model(model, texdir, size=360, yaw=-35, pitch=38, scale=None, bg=None):
    texs = {}
    for k, v in model["textures"].items():
        if k == "particle": continue
        texs[k] = Image.open(os.path.join(AS, "textures", v.split(":")[1] + ".png")).convert("RGBA")
    S = 4
    W = size * S
    scale = (scale or size / 26) * S
    img = Image.new("RGBA", (W, W), bg or (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    ya, pa = math.radians(yaw), math.radians(pitch)
    cy, sy_, cp, sp = math.cos(ya), math.sin(ya), math.cos(pa), math.sin(pa)
    def view(p):
        x, y, z = p[0] - 8, p[1], p[2] - 8
        x1 = x * cy + z * sy_; z1 = -x * sy_ + z * cy
        up = y * cp - z1 * sp
        depth = z1 * cp + y * sp
        return (W / 2 + x1 * scale, W * 0.62 - up * scale, depth)
    def viewn(n):
        x1 = n[0] * cy + n[2] * sy_; z1 = -n[0] * sy_ + n[2] * cy
        return (x1, n[1] * cp - z1 * sp, z1 * cp + n[1] * sp)
    polys = []
    # 地面（薄い土ブロックの上面）
    g = [(0, 0, 0), (16, 0, 0), (16, 0, 16), (0, 0, 16)]
    polys.append((-1e9, [view(p)[:2] for p in g], (0x6e, 0x8a, 0x44, 255)))
    for e in model["elements"]:
        rot = e.get("rotation")
        for name, f in e["faces"].items():
            P0, Du, Dv, N = face_geom(e, name)
            u1, v1, u2, v2 = f["uv"]
            tex = texs[f["texture"].lstrip("#")]
            nu = max(1, math.ceil(abs(u2 - u1) * 2)); nv = max(1, math.ceil(abs(v2 - v1) * 2))
            def pt(s, t):
                p = _add(P0, _add(_mul(Du, s), _mul(Dv, t)))
                if rot: p = _rot(p, rot["origin"], rot["axis"], rot["angle"])
                return p
            n = _rotv(N, rot["axis"], rot["angle"]) if rot else N
            vn = viewn(n)
            if vn[2] * 0 + (vn[1] * -1 * 0) : pass
            # カメラ向き: 視線ベクトル(カメラ方向)は view 空間で (0, sp, cp) を元の上向きへ。ここでは深度成分で判定
            if vn[2] <= 0.0001 and not (vn[1] > 0.0001 * 0 and False):
                # 画面手前を向く面のみ: view空間の depth 成分 > 0
                continue
            shade = SHADE.get(tuple(N), 0.8 if abs(N[2]) else 0.62)
            centre = view(pt(0.5, 0.5))
            cells = []
            for i in range(nu):
                for j in range(nv):
                    s0, s1 = i / nu, (i + 1) / nu; t0, t1 = j / nv, (j + 1) / nv
                    uu = u1 + (s0 + s1) / 2 * (u2 - u1); vv = v1 + (t0 + t1) / 2 * (v2 - v1)
                    tx = min(15, max(0, int(uu))); ty = min(15, max(0, int(vv)))
                    c = tex.getpixel((tx, ty))
                    col = (round(c[0] * shade), round(c[1] * shade), round(c[2] * shade), 255)
                    q = [view(pt(s0, t0))[:2], view(pt(s1, t0))[:2], view(pt(s1, t1))[:2], view(pt(s0, t1))[:2]]
                    cells.append((q, col))
            polys.append((centre[2], cells, None))
    polys.sort(key=lambda a: a[0])
    for depth, body, col in polys:
        if col is not None:
            d.polygon(body, fill=col)
        else:
            for q, c in body:
                d.polygon(q, fill=c, outline=c)
    return img.resize((size, size), Image.Resampling.LANCZOS)

# ---------------------------------------------------------------- 書き出し
def font(sz):
    for p in ("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"):
        if os.path.exists(p):
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()

def main():
    # テクスチャ・item・model
    for iid, name, fn, handheld in ITEMS:
        wpng(f"textures/item/{iid}.png", fn())
        wjson(f"models/item/{iid}.json", {
            "parent": "minecraft:item/handheld" if handheld else "minecraft:item/generated",
            "textures": {"layer0": f"{NS}:item/{iid}"}})
        wjson(f"items/{iid}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{iid}"}})
    # 寝床アイテム（ブロックモデル参照）
    wjson("items/leaf_bed.json", {"model": {"type": "minecraft:model", "model": f"{NS}:block/leaf_bed"}})
    # ブロックテクスチャ
    wpng("textures/block/firewood_side.png", tex_firewood_side())
    wpng("textures/block/firewood_side_h.png", tex_firewood_side(True))
    wpng("textures/block/firewood_end.png", tex_firewood_end())
    wpng("textures/block/kindling_side.png", tex_kindling_side())
    wpng("textures/block/shavings.png", tex_shavings())
    wpng("textures/block/ember.png", tex_ember())
    wpng("textures/block/leaf_bed_top.png", tex_leaf_bed_top())
    wpng("textures/block/leaf_bed_side.png", tex_leaf_bed_side())
    # fire_pit
    variants = {}
    models = {}
    for style in ("teepee", "cabin"):
        for stage in ("laid", "tinder", "ember"):
            mid = f"fire_pit_{style}_{stage}"
            models[(style, stage)] = fire_pit_model(style, stage)
            wjson(f"models/block/{mid}.json", models[(style, stage)])
            variants[f"stage={stage},style={style}"] = {"model": f"{NS}:block/{mid}"}
    wjson("blockstates/fire_pit.json", {"variants": variants})
    # leaf_bed
    lb = leaf_bed_model()
    wjson("models/block/leaf_bed.json", lb)
    wjson("blockstates/leaf_bed.json", {"variants": {"": {"model": f"{NS}:block/leaf_bed"}}})
    # lang
    lang = {f"item.{NS}.{iid}": name for iid, name, _, _ in ITEMS}
    lang[f"item.{NS}.leaf_bed"] = LEAF_BED_NAME
    lang[f"block.{NS}.leaf_bed"] = LEAF_BED_NAME
    lang[f"block.{NS}.fire_pit"] = FIRE_PIT_NAME
    wjson("lang/ja_jp.json", lang)
    wjson("lang/en_us.json", lang)

    # プレビュー
    cols, cw, ch, sc = 6, 8 * 16 + 40, 8 * 16 + 70, 8
    entries = [(iid, name) for iid, name, _, _ in ITEMS] + [("leaf_bed", LEAF_BED_NAME)]
    rows = math.ceil(len(entries) / cols)
    pv = Image.new("RGB", (cols * cw, rows * ch + 50), (0x2a, 0x2c, 0x30))
    pd = ImageDraw.Draw(pv)
    pd.text((16, 12), "ultimate_survival アイテム一覧（8倍）", font=font(22), fill=(235, 235, 235))
    fnt = font(16)
    for i, (iid, name) in enumerate(entries):
        cx, cy = (i % cols) * cw, (i // cols) * ch + 50
        pd.rectangle([cx + 8, cy + 6, cx + cw - 8, cy + ch - 8], fill=(0x3a, 0x3d, 0x44))
        if iid == "leaf_bed":
            im = render_model(lb, None, size=128, scale=128 / 21, bg=None)
            im = im.resize((128, 128))
        else:
            im = Image.open(os.path.join(AS, f"textures/item/{iid}.png")).convert("RGBA").resize((128, 128), Image.Resampling.NEAREST)
        pv.paste(im, (cx + 20, cy + 14), im)
        tw = pd.textlength(name, font=fnt)
        pd.text((cx + cw / 2 - tw / 2, cy + 150), name, font=fnt, fill=(240, 240, 240))
        tw = pd.textlength(iid, font=font(11))
        pd.text((cx + cw / 2 - tw / 2, cy + 176), iid, font=font(11), fill=(150, 155, 165))
    pv.save(os.path.join(ART, "preview.png"))

    labels = {"laid": "組んだだけ (laid)", "tinder": "削りくず (tinder)", "ember": "火種 (ember)"}
    sz = 380
    fp = Image.new("RGB", (3 * sz, 2 * sz + 40), (0x2a, 0x2c, 0x30))
    fd = ImageDraw.Draw(fp)
    for r, style in enumerate(("teepee", "cabin")):
        for c, stage in enumerate(("laid", "tinder", "ember")):
            im = render_model(models[(style, stage)], None, size=sz, scale=sz / 24)
            fp.paste(im, (c * sz, r * sz + 40), im)
            fd.text((c * sz + 12, r * sz + 48), f"{'ティピー' if style == 'teepee' else '井桁'} / {labels[stage]}", font=font(16), fill=(240, 240, 240))
    fd.text((12, 10), "fire_pit 簡易レンダー（斜め上）", font=font(20), fill=(235, 235, 235))
    fp.save(os.path.join(ART, "fire_pit_preview.png"))

    validate()
    print("OK")

# ---------------------------------------------------------------- 検査
def validate():
    ids = [i for i, *_ in ITEMS] + ["leaf_bed"]
    assert len(ids) == 18
    ja = json.load(open(os.path.join(AS, "lang/ja_jp.json"), encoding="utf-8"))
    en = json.load(open(os.path.join(AS, "lang/en_us.json"), encoding="utf-8"))
    assert ja == en
    for i in ids:
        assert f"item.{NS}.{i}" in ja, i
        assert os.path.exists(os.path.join(AS, f"items/{i}.json")), i
    for b in ("fire_pit", "leaf_bed"):
        assert f"block.{NS}.{b}" in ja, b
        assert os.path.exists(os.path.join(AS, f"blockstates/{b}.json")), b
    def tex_exists(ref):
        ns, path = ref.split(":")
        assert ns == NS, ref
        p = os.path.join(AS, "textures", path + ".png")
        assert os.path.exists(p), ref
        im = Image.open(p)
        assert im.size == (16, 16), (ref, im.size)
    def check_model(ref):
        ns, path = ref.split(":")
        assert ns == NS, ref
        p = os.path.join(AS, "models", path + ".json")
        assert os.path.exists(p), ref
        m = json.load(open(p, encoding="utf-8"))
        tx = m.get("textures", {})
        for k, v in tx.items():
            tex_exists(v)
        for e in m.get("elements", []):
            for v in list(e["from"]) + list(e["to"]):
                assert -16 <= v <= 32, (ref, v)
            if "rotation" in e:
                assert e["rotation"]["angle"] in (-45, -22.5, 0, 22.5, 45), ref
                assert e["rotation"]["axis"] in "xyz"
            for fn, f in e["faces"].items():
                assert len(f["uv"]) == 4
                for v in f["uv"]:
                    assert 0 <= v <= 16, (ref, fn, f["uv"])
                assert f["texture"].startswith("#") and f["texture"][1:] in tx, (ref, f["texture"])
        return m
    for i in ids:
        j = json.load(open(os.path.join(AS, f"items/{i}.json"), encoding="utf-8"))
        ref = j["model"]["model"]
        if i == "leaf_bed":
            check_model(ref)
        else:
            m = check_model(ref)
            assert "layer0" in m["textures"]
    for b in ("fire_pit", "leaf_bed"):
        bs = json.load(open(os.path.join(AS, f"blockstates/{b}.json"), encoding="utf-8"))
        for k, v in bs["variants"].items():
            check_model(v["model"])
    bs = json.load(open(os.path.join(AS, "blockstates/fire_pit.json"), encoding="utf-8"))
    assert len(bs["variants"]) == 6
    for iid, *_ in ITEMS:   # 縁が黒一色でない（不透明で最も暗い画素が純黒でない）
        im = Image.open(os.path.join(AS, f"textures/item/{iid}.png")).convert("RGBA")
        px = [p for p in im.getdata() if p[3]]
        assert px and min(sum(p[:3]) for p in px) > 30, iid

if __name__ == "__main__":
    main()
