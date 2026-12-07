#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""無人島ジェネレータ（決定的）。

使い方: python3 agent/island/gen.py
出力:
  src/main/resources/data/ultimate_survival/island/island.dat  （MOD が読む島データ）
  agent/island/preview_top.png, preview_3d.png, stats.txt

座標: x=東(+)/西(-)、z=南(+)/北(-)（マイクラと同じ）。島データの左上（北西）隅が
ワールド座標 (ORIGIN_X, ORIGIN_Z)。高さはワールドの y そのまま。

island.dat の形式（gzip で包んだビッグエンディアン。Java の DataInputStream でそのまま読める）:
  4byte  magic "USI1"
  int    originX, originZ, sizeX, sizeZ, baseY
  short  パレット数 P、続けて P 個の UTF（u16 長さ + ASCII）"minecraft:oak_leaves[distance=1,persistent=true]" 形式
         パレット 0 番は必ず minecraft:air
  int    spawnX, spawnY, spawnZ
  short  動物数 A、続けて A 個 {UTF エンティティID, int x, int y, int z}
  列データ: z=0..sizeZ-1 の外側ループ、x=0..sizeX-1 の内側ループで 1 列ずつ
         u8 ラン数 R（0 = この列は触らない）、続けて R 個 {u8 パレット番号, u8 長さ}
         ランは y=baseY から上へ順に積む。最後のランより上は触らない（空気のまま）
"""
import gzip
import math
import os
import random
import struct
from collections import deque

from PIL import Image, ImageDraw, ImageFont

SEED = 20261207
N = 208            # 島データの一辺（ブロック）
HALF = N // 2
ORIGIN_X = -HALF   # 島データ (0,0) のワールド x
ORIGIN_Z = -HALF
BASE_Y = 34        # 列データの開始 y
SEA = 62           # 海の水の一番上のブロック（海面 63）
FLOOR = 38         # 海底の高さ（noise_settings と同じ）
HILL_TOP = 88      # 丘の頂上（海面 + 25）
POND_W = 64        # 池の水面ブロック
TREE_TARGET = 60

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
OUT_DAT = os.path.join(ROOT, 'src', 'main', 'resources', 'data', 'ultimate_survival', 'island', 'island.dat')


# ---------------------------------------------------------------- 乱数とノイズ
class Perlin:
    def __init__(self, seed):
        r = random.Random(seed)
        p = list(range(256))
        r.shuffle(p)
        self.p = p + p
        self.g = []
        for _ in range(256):
            a = r.random() * 2 * math.pi
            self.g.append((math.cos(a), math.sin(a)))

    def noise(self, x, y):
        xi = math.floor(x)
        yi = math.floor(y)
        xf = x - xi
        yf = y - yi
        xi &= 255
        yi &= 255
        p = self.p
        g = self.g
        aa = p[p[xi] + yi]
        ab = p[p[xi] + yi + 1]
        ba = p[p[xi + 1] + yi]
        bb = p[p[xi + 1] + yi + 1]
        u = xf * xf * xf * (xf * (xf * 6 - 15) + 10)
        v = yf * yf * yf * (yf * (yf * 6 - 15) + 10)
        ga, gb, gc, gd = g[aa], g[ba], g[ab], g[bb]
        x1 = ga[0] * xf + ga[1] * yf
        x2 = gb[0] * (xf - 1) + gb[1] * yf
        y1 = x1 + (x2 - x1) * u
        x3 = gc[0] * xf + gc[1] * (yf - 1)
        x4 = gd[0] * (xf - 1) + gd[1] * (yf - 1)
        y2 = x3 + (x4 - x3) * u
        return (y1 + (y2 - y1) * v) * 1.414

    def fbm(self, x, y, octaves=4):
        s = 0.0
        a = 1.0
        f = 1.0
        norm = 0.0
        for _ in range(octaves):
            s += a * self.noise(x * f, y * f)
            norm += a
            a *= 0.5
            f *= 2.0
        return s / norm


NZ = [Perlin(SEED + i * 101) for i in range(12)]
RNG = random.Random(SEED)


def clamp(v, lo, hi):
    return lo if v < lo else hi if v > hi else v


def smoothstep(e0, e1, v):
    t = clamp((v - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def wx(i):
    return i + ORIGIN_X


def wz(k):
    return k + ORIGIN_Z


def inside(i, k):
    return 0 <= i < N and 0 <= k < N


N4 = ((1, 0), (-1, 0), (0, 1), (0, -1))
N8 = N4 + ((1, 1), (1, -1), (-1, 1), (-1, -1))


def grid(v):
    return [[v] * N for _ in range(N)]


# ---------------------------------------------------------------- 1. 海岸線
def island_e(x, z):
    dx = x / 79.0
    dz = (z - 2) / 76.0
    d = math.hypot(dx, dz)
    return 1.0 - d + 0.25 * NZ[0].fbm(x / 44.0 + 3.1, z / 44.0 + 7.7, 4) + 0.17 * NZ[1].fbm(x / 20.0 + 11.0, z / 20.0, 3) \
        + 0.05 * NZ[1].fbm(x / 8.0 - 40.0, z / 8.0, 2)


land = [[island_e(wx(i), wz(k)) > 0 for k in range(N)] for i in range(N)]


def components(mask_fn):
    seen = grid(False)
    comps = []
    for i in range(N):
        for k in range(N):
            if seen[i][k] or not mask_fn(i, k):
                continue
            q = deque([(i, k)])
            seen[i][k] = True
            comp = []
            while q:
                a, b = q.popleft()
                comp.append((a, b))
                for di, dk in N4:
                    c, d = a + di, b + dk
                    if inside(c, d) and not seen[c][d] and mask_fn(c, d):
                        seen[c][d] = True
                        q.append((c, d))
            comps.append(comp)
    return comps


# 一番大きい陸だけ残す・島の中の海（内陸の水たまり）は陸にする
_lc = components(lambda i, k: land[i][k])
_lc.sort(key=len, reverse=True)
for comp in _lc[1:]:
    for i, k in comp:
        land[i][k] = False
for comp in components(lambda i, k: not land[i][k]):
    if not any(i in (0, N - 1) or k in (0, N - 1) for i, k in comp):
        for i, k in comp:
            land[i][k] = True
# 1マスだけの岬・入り江を均す（直線ではないが、ギザギザすぎないように）
for _ in range(2):
    nl = [row[:] for row in land]
    for i in range(1, N - 1):
        for k in range(1, N - 1):
            c = sum(1 for di, dk in N8 if land[i + di][k + dk])
            if land[i][k] and c <= 2:
                nl[i][k] = False
            elif not land[i][k] and c >= 6:
                nl[i][k] = True
    land = nl


def chamfer(mask):
    """mask が True のマスから、mask が False のマスまでの距離（近似ユークリッド）。"""
    INF = 1e9
    d = [[(INF if mask[i][k] else 0.0) for k in range(N)] for i in range(N)]
    a, b = 1.0, 1.4142
    for i in range(N):
        for k in range(N):
            if d[i][k] == 0.0:
                continue
            v = d[i][k]
            if i > 0:
                v = min(v, d[i - 1][k] + a)
                if k > 0:
                    v = min(v, d[i - 1][k - 1] + b)
                if k < N - 1:
                    v = min(v, d[i - 1][k + 1] + b)
            if k > 0:
                v = min(v, d[i][k - 1] + a)
            d[i][k] = v
    for i in range(N - 1, -1, -1):
        for k in range(N - 1, -1, -1):
            if d[i][k] == 0.0:
                continue
            v = d[i][k]
            if i < N - 1:
                v = min(v, d[i + 1][k] + a)
                if k > 0:
                    v = min(v, d[i + 1][k - 1] + b)
                if k < N - 1:
                    v = min(v, d[i + 1][k + 1] + b)
            if k < N - 1:
                v = min(v, d[i][k + 1] + a)
            d[i][k] = v
    return d


dl = chamfer(land)                                   # 陸: 海までの距離
ds = chamfer([[not v for v in row] for row in land])  # 海: 陸までの距離

# ---------------------------------------------------------------- 2. 高さ
HILL_X, HILL_Z = -4.0, -44.0
HILL_PARTS = [(-4.0, -44.0, 33.0, 1.0), (15.0, -49.0, 24.0, 0.78), (-24.0, -38.0, 20.0, 0.55), (4.0, -30.0, 18.0, 0.42)]


def beach_width(x, z):
    south = smoothstep(8, 40, z)
    return 2.6 + 1.4 * (NZ[2].fbm(x / 20.0, z / 20.0, 2) + 0.5) + 8.0 * south


hn = grid(0.0)    # 丘なしの高さ
bump = grid(0.0)  # 丘の形 0..1
for i in range(N):
    for k in range(N):
        x, z = wx(i), wz(k)
        if land[i][k]:
            bw = beach_width(x, z)
            d = dl[i][k]
            if d < bw:
                h = 63.0 + (d / bw) * 1.5
            else:
                h = 64.5 + 3.6 * (1 - math.exp(-(d - bw) / 11.0)) + 1.5 * NZ[3].fbm(x / 26.0, z / 26.0, 3)
            warp = 1 + 0.22 * NZ[4].fbm(x / 16.0, z / 16.0, 3)
            xw = x + 7.0 * NZ[6].fbm(x / 21.0 + 31, z / 21.0, 2)
            zw = z + 7.0 * NZ[6].fbm(x / 21.0 - 17, z / 21.0 + 9, 2)
            b = 0.0
            for (cx, cz, rr, amp) in HILL_PARTS:
                r = math.hypot(xw - cx, (zw - cz) * 1.15) * warp
                t = clamp(1 - r / rr, 0.0, 1.0)
                b = max(b, amp * t * t * (3 - 2 * t))
            # 岩のでこぼこ（丘の上だけ）
            b += 0.16 * b * NZ[10].fbm(x / 7.0 + 5, z / 7.0, 3)
            bump[i][k] = b
        else:
            h = 61.2 - ds[i][k] * 1.3 + 1.2 * NZ[5].fbm(x / 15.0, z / 15.0, 2)
            h = max(float(FLOOR), h)
            e = min(i, k, N - 1 - i, N - 1 - k)
            if e < 6:
                h = FLOOR + (h - FLOOR) * e / 6.0
        hn[i][k] = h



def blur(a, passes):
    for _ in range(passes):
        b = grid(0.0)
        for i in range(N):
            for k in range(N):
                s = 0.0
                c = 0
                for di in (-1, 0, 1):
                    for dk in (-1, 0, 1):
                        ii, kk = i + di, k + dk
                        if inside(ii, kk):
                            s += a[ii][kk]
                            c += 1
                b[i][k] = s / c
        a = b
    return a


# 丘の高さを、ぼかした後の頂上がちょうど HILL_TOP になるよう合わせる
HILL_AMP = 22.0
for _it in range(3):
    hf = blur([[hn[i][k] + (HILL_AMP * bump[i][k] if land[i][k] else 0.0) for k in range(N)] for i in range(N)], 2)
    top = max(hf[i][k] for i in range(N) for k in range(N))
    HILL_AMP += (HILL_TOP + 0.3 - top)

H = grid(0)
for i in range(N):
    for k in range(N):
        v = int(round(hf[i][k]))
        H[i][k] = max(63, v) if land[i][k] else clamp(v, FLOOR, SEA - 1)

# 水: None=乾いた陸 / 数値=水面ブロックの y。fresh=真水（池と小川）
WL = [[(None if land[i][k] else SEA) for k in range(N)] for i in range(N)]
fresh = grid(False)

# ---------------------------------------------------------------- 3. 池
POND_X, POND_Z = -9.0, -3.0
pond_cells = set()
for i in range(N):
    for k in range(N):
        x, z = wx(i), wz(k)
        d = math.hypot((x - POND_X) / 1.3, z - POND_Z)
        r = 5.6 + 1.3 * NZ[6].fbm(x / 7.0, z / 7.0, 2)
        if d < r and land[i][k]:
            pond_cells.add((i, k))
            depth = 1 + int(2.2 * (1 - d / r))
            H[i][k] = POND_W - depth
            WL[i][k] = POND_W
            fresh[i][k] = True
# 池のまわりをくぼませる
_pd = chamfer([[(i, k) not in pond_cells for k in range(N)] for i in range(N)])
for i in range(N):
    for k in range(N):
        if (i, k) in pond_cells or not land[i][k]:
            continue
        d = _pd[i][k]
        if d < 9:
            H[i][k] = max(POND_W + 1, min(H[i][k], POND_W + 1 + int(d * 0.55)))


# ---------------------------------------------------------------- 4. 小川（丘→池→海）
def chaikin(pts, n=3):
    for _ in range(n):
        out = [pts[0]]
        for a, b in zip(pts, pts[1:]):
            out.append((a[0] * 0.75 + b[0] * 0.25, a[1] * 0.75 + b[1] * 0.25))
            out.append((a[0] * 0.25 + b[0] * 0.75, a[1] * 0.25 + b[1] * 0.75))
        out.append(pts[-1])
        pts = out
    return pts


def densify(pts, amp, off):
    pts = chaikin(pts)
    out = []
    s = 0.0
    for a, b in zip(pts, pts[1:]):
        L = math.hypot(b[0] - a[0], b[1] - a[1])
        if L == 0:
            continue
        nx, nz = -(b[1] - a[1]) / L, (b[0] - a[0]) / L
        n = max(1, int(L / 0.25))
        for t in range(n):
            px = a[0] + (b[0] - a[0]) * t / n
            pz = a[1] + (b[1] - a[1]) * t / n
            w = amp * NZ[7].fbm(s / 13.0 + off, 0.37, 2)
            out.append((px + nx * w, pz + nz * w, s))
            s += L / n
    return out


def cell_of(x, z):
    return int(math.floor(x + 0.5)) - ORIGIN_X, int(math.floor(z + 0.5)) - ORIGIN_Z


# 湧き水: 丘の南斜面で高さ 74 以上になる最初の場所
_sx = 9
_si = _sx - ORIGIN_X
_sk = None
for z in range(-14, -45, -1):
    k = z - ORIGIN_Z
    if H[_si][k] >= 74:
        _sk = k
        break
SPRING = (float(_sx), float(wz(_sk)))
leg1 = densify([SPRING, (7.0, SPRING[1] + 7), (3.0, -14.0), (-3.0, -8.0), (POND_X, POND_Z)], 1.4, 0.0)
leg2_ctrl = [(POND_X, POND_Z), (2.0, 2.0), (16.0, 7.0), (32.0, 9.0), (48.0, 15.0), (64.0, 21.0), (80.0, 26.0), (96.0, 30.0)]
leg2_full = densify(leg2_ctrl, 1.8, 40.0)
# 海に着いたところで切る
leg2 = []
for px, pz, s in leg2_full:
    i, k = cell_of(px, pz)
    leg2.append((px, pz, s))
    if inside(i, k) and not land[i][k]:
        break
STREAM_MOUTH = cell_of(leg2[-1][0], leg2[-1][1])


def levels(samples, start_w, floor_w):
    out = []
    w = start_w
    last = -1e9
    for px, pz, s in samples:
        i, k = cell_of(px, pz)
        g = H[i][k] if land[i][k] else SEA
        target = g - 1
        if target < w and s - last >= 1.2 and w > floor_w:
            w -= 1
            last = s
        out.append(w)
    return out


H0 = [row[:] for row in H]  # 掘る前の高さ
spring_w = H0[_si][_sk] - 1
lv1 = levels(leg1, spring_w, POND_W)
lv1[-1] = POND_W
lv2 = levels(leg2, POND_W, SEA + 1)

# 各マスに一番近い小川の点を探す
near_d = grid(1e9)
near_w = grid(0)
near_half = grid(0.0)
stamps = []
for idx, (px, pz, s) in enumerate(leg1):
    stamps.append((px, pz, lv1[idx], 0.75 + 0.45 * idx / len(leg1)))
for idx, (px, pz, s) in enumerate(leg2):
    stamps.append((px, pz, lv2[idx], 1.15 + 0.6 * idx / len(leg2)))
for px, pz, w, half in stamps:
    ci, ck = cell_of(px, pz)
    for i in range(ci - 8, ci + 9):
        for k in range(ck - 8, ck + 9):
            if not inside(i, k):
                continue
            d = math.hypot(wx(i) - px, wz(k) - pz)
            if d < near_d[i][k]:
                near_d[i][k] = d
                near_w[i][k] = w
                near_half[i][k] = half
# 湧き水の小さな溜まり
spring_cells = set()
for i in range(_si - 2, _si + 3):
    for k in range(_sk - 2, _sk + 3):
        if math.hypot(wx(i) - SPRING[0], wz(k) - SPRING[1]) <= 1.6:
            spring_cells.add((i, k))

stream_cells = set()
for i in range(N):
    for k in range(N):
        if not land[i][k] or (i, k) in pond_cells:
            continue
        d = near_d[i][k]
        if d > 8:
            continue
        w = near_w[i][k]
        half = near_half[i][k]
        if d <= half or (i, k) in spring_cells:
            depth = 2 if d < half * 0.45 else 1
            H[i][k] = w - depth
            WL[i][k] = w
            fresh[i][k] = True
            stream_cells.add((i, k))
        else:
            target = w + 1 + int((d - half) * 0.8)
            H[i][k] = min(H[i][k], target)
            if d <= half + 1.6:
                H[i][k] = max(H[i][k], w + 1)
            H[i][k] = max(H[i][k], 63)

# 岸の高さ: 真水の隣の乾いたマスは必ず水面より1つ高く（横に漏れない）
for _ in range(3):
    for i in range(N):
        for k in range(N):
            if not land[i][k] or WL[i][k] is not None:
                continue
            need = 0
            for di, dk in N4:
                ii, kk = i + di, k + dk
                if inside(ii, kk) and fresh[ii][kk]:
                    need = max(need, WL[ii][kk] + 1)
            if H[i][k] < need:
                H[i][k] = need

# ---------------------------------------------------------------- 5. 洞穴（丘の南面）
CAVE_X = -13
_ci = CAVE_X - ORIGIN_X
_zf = None
for z in range(-12, -60, -1):
    k = z - ORIGIN_Z
    if H[_ci][k] >= 72:
        _zf = k + 1
        break
CAVE_F = H[_ci][_zf] + 1          # 洞穴の床の空気の y（床ブロックは CAVE_F-1）
CAVE_W, CAVE_HGT, CAVE_D = 5, 4, 6
cave_air = set()
for i in range(_ci - 9, _ci + 10):
    for k in range(_zf - 13, _zf):
        dx = max(0, abs(i - _ci) - 2)
        dzb = max(0, (_zf - CAVE_D - 1) - k)
        dist = math.hypot(dx * 1.7, dzb)
        need = CAVE_F + 6 - int(dist * 1.25 + 1.2 * NZ[11].fbm(wx(i) / 4.0, wz(k) / 4.0, 2))
        if dist <= 0.5:
            need = max(need, CAVE_F + 5)
        if H[i][k] < need:
            H[i][k] = need
# 入口前を平らに
for i in range(_ci - 4, _ci + 5):
    for k in range(_zf, _zf + 4):
        e = math.hypot((i - _ci) / 3.6, (k - _zf) / 3.2)
        if e <= 1.0 or abs(i - _ci) <= 2 and k == _zf:
            H[i][k] = CAVE_F - 1
for i in range(_ci - 2, _ci + 3):
    for k in range(_zf - CAVE_D, _zf):
        for y in range(CAVE_F, CAVE_F + CAVE_HGT):
            edge_x = abs(i - _ci) == 2
            top = y == CAVE_F + CAVE_HGT - 1
            back = k == _zf - CAVE_D
            if edge_x and top and k <= _zf - 2:
                continue            # 天井の角を丸く
            if back and edge_x and y >= CAVE_F + 2:
                continue            # 奥の角
            cave_air.add((i, k, y))
CAVE_CELLS = {(i, k) for i, k, _ in cave_air}

# ---------------------------------------------------------------- 6. 地面の種類
slope = grid(0)
for i in range(N):
    for k in range(N):
        m = 0
        for di, dk in N4:
            ii, kk = i + di, k + dk
            if inside(ii, kk) and land[ii][kk] and WL[ii][kk] is None:
                m = max(m, abs(H[i][k] - H[ii][kk]))
        slope[i][k] = m


def gravel_zone(x, z):
    return x + 7 * NZ[8].fbm(x / 14.0, z / 14.0, 2) < -13 and z > 6


kind = grid('sea')
for i in range(N):
    for k in range(N):
        x, z = wx(i), wz(k)
        if not land[i][k]:
            kind[i][k] = 'seagravel' if (gravel_zone(x, z) and ds[i][k] < 12) or NZ[9].fbm(x / 11.0, z / 11.0, 2) > 0.42 else 'sea'
            continue
        if fresh[i][k]:
            kind[i][k] = 'pond' if (i, k) in pond_cells else 'stream'
            continue
        hill = HILL_AMP * bump[i][k]
        if (i, k) in CAVE_CELLS or (abs(i - _ci) <= 4 and _zf - CAVE_D - 2 <= k < _zf):
            kind[i][k] = 'rock'
        elif hill > 7.0 + 3.0 * NZ[9].fbm(x / 9.0 + 20, z / 9.0, 2) or (hill > 3 and slope[i][k] >= 2) or (slope[i][k] >= 3 and H[i][k] > 66):
            kind[i][k] = 'rock'
        elif dl[i][k] < beach_width(x, z) and H[i][k] <= 65:
            kind[i][k] = 'gravel' if gravel_zone(x, z) else 'beach'
        else:
            kind[i][k] = 'grass'


def rock_block(x, y, z):
    v = NZ[10].fbm(x / 9.0 + y * 0.13, z / 9.0 - y * 0.07, 2)
    return 'minecraft:andesite' if v > 0.12 else 'minecraft:stone'


def base_block(i, k, y):
    """地形そのもの（木や草を除く）の y のブロック。"""
    top = H[i][k]
    if y > top:
        w = WL[i][k]
        if w is not None and y <= w:
            return 'minecraft:water'
        return 'minecraft:air'
    depth = top - y
    kd = kind[i][k]
    x, z = wx(i), wz(k)
    if kd == 'grass':
        if depth == 0:
            return 'minecraft:grass_block'
        return 'minecraft:dirt' if depth <= 3 else 'minecraft:stone'
    if kd == 'beach':
        if depth <= 2:
            return 'minecraft:sand'
        return 'minecraft:sandstone' if depth == 3 else 'minecraft:stone'
    if kd == 'gravel':
        return 'minecraft:gravel' if depth <= 2 else 'minecraft:stone'
    if kd == 'rock':
        return rock_block(x, y, z)
    if kd in ('sea', 'seagravel'):
        if depth <= 2:
            return 'minecraft:gravel' if kd == 'seagravel' else 'minecraft:sand'
        return 'minecraft:stone'
    # 池・小川の底
    if depth == 0:
        v = NZ[11].fbm(x / 4.0, z / 4.0, 2)
        if kd == 'pond':
            return 'minecraft:sand' if v > 0.1 else 'minecraft:dirt'
        if HILL_AMP * bump[i][k] > 6:
            return 'minecraft:gravel' if v > -0.1 else 'minecraft:stone'
        return 'minecraft:gravel' if v > 0.15 else ('minecraft:sand' if v > -0.2 else 'minecraft:dirt')
    return 'minecraft:dirt' if depth <= 2 else 'minecraft:stone'


over = {}  # (i,k) -> {y: block}


def put(i, k, y, b):
    over.setdefault((i, k), {})[y] = b


def get_over(i, k, y):
    o = over.get((i, k))
    if o is not None and y in o:
        return o[y]
    return None


def block_at(i, k, y):
    if not inside(i, k):
        if y <= FLOOR:
            return 'minecraft:sand'
        return 'minecraft:water' if y <= SEA else 'minecraft:air'
    if (i, k, y) in cave_air:
        return 'minecraft:air'
    o = get_over(i, k, y)
    if o is not None:
        return o
    return base_block(i, k, y)


# ---------------------------------------------------------------- 7. 粘土（川岸）
clay_cand = []
for i in range(N):
    for k in range(N):
        if fresh[i][k]:
            # 水の底で、乾いた岸の隣
            if any(inside(i + di, k + dk) and land[i + di][k + dk] and WL[i + di][k + dk] is None for di, dk in N4):
                clay_cand.append((i, k, H[i][k]))
        elif land[i][k] and WL[i][k] is None and kind[i][k] in ('grass', 'beach'):
            for di, dk in N4:
                ii, kk = i + di, k + dk
                if inside(ii, kk) and fresh[ii][kk] and H[i][k] == WL[ii][kk] + 1:
                    clay_cand.append((i, k, H[i][k]))
                    break
_r = random.Random(SEED + 7)
_r.shuffle(clay_cand)
clay = set()
centers = []
for c in clay_cand:
    if len(centers) >= 13:
        break
    if all(math.hypot(c[0] - o[0], c[1] - o[1]) >= 7 for o in centers):
        centers.append(c)
for cc in centers:
    group = sorted(clay_cand, key=lambda c: math.hypot(c[0] - cc[0], c[1] - cc[1]))
    for c in group[:4]:
        if math.hypot(c[0] - cc[0], c[1] - cc[1]) <= 2.3 and len(clay) < 40:
            clay.add(c)
for c in clay_cand:
    if len(clay) >= 40:
        break
    if any((c[0] + di, c[1] + dk, c[2]) in clay for di, dk in N8):
        clay.add(c)
for i, k, y in clay:
    put(i, k, y, 'minecraft:clay')
    if kind[i][k] == 'grass':
        pass  # 岸の草ブロックが粘土に変わる（下は土のまま）

# ---------------------------------------------------------------- 8. 木
FOREST_X, FOREST_Z = 2.0, 2.0


def forest_p(x, z):
    d = math.hypot((x - FOREST_X) / 1.15, z - FOREST_Z)
    base = 1 - smoothstep(26, 52, d)
    return clamp(base * (0.55 + 0.6 * (NZ[3].fbm(x / 17.0 + 50, z / 17.0, 2) + 0.4)), 0.0, 1.0)


near_fresh = chamfer([[not fresh[i][k] for k in range(N)] for i in range(N)])
trees = []
cands = []
for i in range(3, N - 3):
    for k in range(3, N - 3):
        if kind[i][k] != 'grass' or slope[i][k] > 1 or near_fresh[i][k] < 3.5:
            continue
        if abs(i - _ci) <= 9 and _zf - 12 <= k <= _zf + 5:
            continue
        cands.append((i, k))
_r = random.Random(SEED + 11)
_r.shuffle(cands)
for i, k in cands:
    if len(trees) >= TREE_TARGET:
        break
    x, z = wx(i), wz(k)
    if _r.random() > forest_p(x, z) * 0.9 + 0.012:
        continue
    if any(math.hypot(i - t[0], k - t[1]) < 4.3 for t in trees):
        continue
    sp = 'birch' if _r.random() < 0.36 else 'oak'
    h = _r.randint(4, 6) if sp == 'oak' else _r.randint(5, 6)
    base = H[i][k] + 1
    # 葉が地形に埋まりすぎる斜面は避ける
    bad = False
    for di in range(-2, 3):
        for dk in range(-2, 3):
            if H[i + di][k + dk] >= base + h - 3 or fresh[i + di][k + dk]:
                bad = True
    if bad:
        continue
    trees.append((i, k, sp, h, base))

logs = {}
leaves = {}
for i, k, sp, h, base in trees:
    for y in range(base, base + h):
        logs[(i, k, y)] = sp
    put(i, k, base - 1, 'minecraft:dirt')
for i, k, sp, h, base in trees:
    tr = random.Random(SEED * 31 + i * 1000 + k)
    top = base + h
    for y in range(top - 3, top + 1):
        li = y - top
        r = 2 if li <= -2 else 1
        for di in range(-r, r + 1):
            for dk in range(-r, r + 1):
                if abs(di) == r and abs(dk) == r and (tr.randint(0, 1) == 0 or li == 0):
                    continue
                p = (i + di, k + dk, y)
                if p in logs or p in leaves:
                    continue
                if y <= H[i + di][k + dk]:
                    continue
                leaves[p] = sp
# 葉の distance（丸太から葉づたいの距離）
leaf_dist = {}
q = deque()
for p in logs:
    q.append((p, 0))
seen = set(logs)
while q:
    (i, k, y), d = q.popleft()
    for di, dk, dy in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
        n = (i + di, k + dk, y + dy)
        if n in leaves and n not in seen:
            seen.add(n)
            leaf_dist[n] = d + 1
            q.append((n, d + 1))
for (i, k, y), sp in logs.items():
    put(i, k, y, 'minecraft:%s_log[axis=y]' % sp)
for (i, k, y), sp in leaves.items():
    put(i, k, y, 'minecraft:%s_leaves[distance=%d,persistent=true]' % (sp, min(7, leaf_dist.get((i, k, y), 7))))

# ---------------------------------------------------------------- 9. 草花・ベリー・浜の石
def free_above(i, k, n=1):
    for y in range(H[i][k] + 1, H[i][k] + 1 + n):
        if block_at(i, k, y) != 'minecraft:air':
            return False
    return True


FLOWERS = ['minecraft:dandelion', 'minecraft:poppy', 'minecraft:oxeye_daisy', 'minecraft:azure_bluet', 'minecraft:cornflower']
berries = []
_r = random.Random(SEED + 23)
grass_cells = [(i, k) for i in range(N) for k in range(N) if kind[i][k] == 'grass' and (i, k, H[i][k]) not in clay]
for i, k in grass_cells:
    if block_at(i, k, H[i][k]) != 'minecraft:grass_block':
        continue
    if not free_above(i, k, 2):
        continue
    x, z = wx(i), wz(k)
    fp = forest_p(x, z)
    if 0.25 < fp < 0.65 and len(berries) < 6 and _r.random() < 0.02 and all(math.hypot(i - b[0], k - b[1]) > 10 for b in berries):
        put(i, k, H[i][k] + 1, 'minecraft:sweet_berry_bush[age=3]')
        berries.append((i, k))
        continue
    fl = NZ[2].fbm(x / 8.0 + 9, z / 8.0, 2)
    v = _r.random()
    if fp > 0.5:
        if v < 0.07:
            put(i, k, H[i][k] + 1, 'minecraft:fern')
        elif v < 0.27:
            put(i, k, H[i][k] + 1, 'minecraft:short_grass')
        elif v < 0.29:
            put(i, k, H[i][k] + 1, 'minecraft:bush')
    else:
        if fl > 0.25 and v < 0.16:
            put(i, k, H[i][k] + 1, FLOWERS[int((fl * 37 + x * 0.02) * 10) % len(FLOWERS)])
        elif v < 0.04:
            put(i, k, H[i][k] + 1, 'minecraft:tall_grass[half=lower]')
            put(i, k, H[i][k] + 2, 'minecraft:tall_grass[half=upper]')
        elif v < 0.30:
            put(i, k, H[i][k] + 1, 'minecraft:short_grass')
# 足りなければベリーを足す
for i, k in grass_cells:
    if len(berries) >= 5:
        break
    x, z = wx(i), wz(k)
    if 0.2 < forest_p(x, z) < 0.7 and free_above(i, k, 1) and block_at(i, k, H[i][k]) == 'minecraft:grass_block' \
            and all(math.hypot(i - b[0], k - b[1]) > 8 for b in berries):
        put(i, k, H[i][k] + 1, 'minecraft:sweet_berry_bush[age=3]')
        berries.append((i, k))

# 砂利浜: 石が露出・小さな岩
STONES = ['minecraft:stone', 'minecraft:andesite', 'minecraft:cobblestone', 'minecraft:mossy_cobblestone']
boulders = 0
for i in range(N):
    for k in range(N):
        if kind[i][k] != 'gravel':
            continue
        v = _r.random()
        if v < 0.06:
            put(i, k, H[i][k], STONES[_r.randrange(3)])            # 地面に石が出ている
        elif v < 0.10:
            put(i, k, H[i][k] + 1, STONES[_r.randrange(4)])        # 小さな岩
            boulders += 1
            if _r.random() < 0.3:
                put(i, k, H[i][k] + 2, STONES[_r.randrange(2)])
# 浜にも石を少し
for i in range(N):
    for k in range(N):
        if kind[i][k] == 'beach' and _r.random() < 0.006:
            put(i, k, H[i][k], 'minecraft:gravel')
# 洞穴の床
for i, k, y in cave_air:
    if y == CAVE_F and _r.random() < 0.35:
        put(i, k, CAVE_F - 1, 'minecraft:coarse_dirt')

# ---------------------------------------------------------------- 10. スポーンと動物
_spawn_i = 0 - ORIGIN_X
_spawn_k = None
for k in range(N - 1, -1, -1):
    if land[_spawn_i][k]:
        _spawn_k = k - 4
        break
while kind[_spawn_i][_spawn_k] != 'beach':
    _spawn_k -= 1
SPAWN = (wx(_spawn_i), H[_spawn_i][_spawn_k] + 1, wz(_spawn_k))

animals = []
used = set()


def place_animals(eid, n, cx, cz):
    cells = []
    for i in range(N):
        for k in range(N):
            if kind[i][k] != 'grass' or (i, k) in used:
                continue
            if not all(block_at(i, k, y) in ('minecraft:air', 'minecraft:short_grass') for y in (H[i][k] + 1, H[i][k] + 2)):
                continue
            d = math.hypot(wx(i) - cx, wz(k) - cz)
            cells.append((d, i, k))
    cells.sort()
    got = 0
    for d, i, k in cells:
        if got >= n:
            break
        if any(math.hypot(i - u[0], k - u[1]) < 2 for u in used):
            continue
        used.add((i, k))
        animals.append((eid, wx(i), H[i][k] + 1, wz(k)))
        got += 1


place_animals('minecraft:pig', 3, 18, 22)
place_animals('minecraft:chicken', 4, -12, 20)
place_animals('minecraft:sheep', 2, 4, 30)


# ---------------------------------------------------------------- 11. 列を作る
def column_top(i, k):
    t = H[i][k]
    if WL[i][k] is not None:
        t = max(t, WL[i][k])
    o = over.get((i, k))
    if o:
        t = max(t, max(o))
    return t


def column(i, k):
    return [block_at(i, k, y) for y in range(BASE_Y, column_top(i, k) + 1)]


cols = [[column(i, k) for k in range(N)] for i in range(N)]


def at(i, k, y):
    if not inside(i, k):
        return block_at(i, k, y)
    c = cols[i][k]
    j = y - BASE_Y
    if j < 0:
        return 'minecraft:stone'
    if j >= len(c):
        return 'minecraft:air'
    return c[j]


# ---------------------------------------------------------------- 12. 点検
problems = []
GRAVITY = ('minecraft:sand', 'minecraft:gravel')
PLANTS = ('minecraft:short_grass', 'minecraft:fern', 'minecraft:bush', 'minecraft:sweet_berry_bush[age=3]',
          'minecraft:tall_grass[half=lower]') + tuple(FLOWERS)
SOIL = ('minecraft:grass_block', 'minecraft:dirt', 'minecraft:coarse_dirt')


def solidish(b):
    return b != 'minecraft:air' and b != 'minecraft:water' and not b.startswith('minecraft:short_grass') \
        and b not in PLANTS and not b.startswith('minecraft:tall_grass')


for i in range(N):
    for k in range(N):
        c = cols[i][k]
        for j, b in enumerate(c):
            y = BASE_Y + j
            below = at(i, k, y - 1)
            if b == 'minecraft:water':
                if below == 'minecraft:air':
                    problems.append('水の下が空気 (%d,%d,%d)' % (wx(i), y, wz(k)))
                for di, dk in N4:
                    n = at(i + di, k + dk, y)
                    if n == 'minecraft:water' or solidish(n):
                        continue
                    if n != 'minecraft:air':
                        problems.append('水の隣が植物 (%d,%d,%d)' % (wx(i + di), y, wz(k + dk)))
                        continue
                    # 空気: 真下へ落ちて水に着くなら OK（小さな段差の滝）
                    yy = y - 1
                    while at(i + di, k + dk, yy) == 'minecraft:air':
                        yy -= 1
                    if at(i + di, k + dk, yy) != 'minecraft:water':
                        problems.append('水が漏れる (%d,%d,%d)->(%d,%d)' % (wx(i), y, wz(k), wx(i + di), wz(k + dk)))
            elif b == 'minecraft:air' and y <= SEA:
                problems.append('海面より下に空気 (%d,%d,%d)' % (wx(i), y, wz(k)))
            elif b in GRAVITY and below in ('minecraft:air', 'minecraft:water'):
                problems.append('砂/砂利が浮く (%d,%d,%d)' % (wx(i), y, wz(k)))
            elif b in PLANTS and below not in SOIL:
                problems.append('植物の下が土でない %s (%d,%d,%d) 下=%s' % (b, wx(i), y, wz(k), below))
            elif b == 'minecraft:tall_grass[half=upper]' and below != 'minecraft:tall_grass[half=lower]':
                problems.append('背の高い草の上半分が浮く')
for p, d in leaf_dist.items():
    if d > 6:
        problems.append('葉が丸太から遠い %s' % (p,))
if len(leaf_dist) != len(leaves):
    problems.append('丸太につながらない葉 %d 個' % (len(leaves) - len(leaf_dist)))
sp_i, sp_k = SPAWN[0] - ORIGIN_X, SPAWN[2] - ORIGIN_Z
if at(sp_i, sp_k, SPAWN[1] - 1) != 'minecraft:sand' or at(sp_i, sp_k, SPAWN[1]) != 'minecraft:air' or at(sp_i, sp_k, SPAWN[1] + 1) != 'minecraft:air':
    problems.append('スポーン地点が砂浜の上でない')

# ---------------------------------------------------------------- 13. 書き出し
palette = ['minecraft:air']
pindex = {'minecraft:air': 0}
col_runs = []
touched = 0
for k in range(N):
    for i in range(N):
        c = cols[i][k]
        plain_sea = kind[i][k] == 'sea' and H[i][k] == FLOOR and (i, k) not in over
        if plain_sea:
            col_runs.append([])
            continue
        touched += 1
        runs = []
        for b in c:
            if b not in pindex:
                pindex[b] = len(palette)
                palette.append(b)
            p = pindex[b]
            if runs and runs[-1][0] == p and runs[-1][1] < 255:
                runs[-1][1] += 1
            else:
                runs.append([p, 1])
        assert len(runs) < 256
        col_runs.append(runs)
assert len(palette) < 256, len(palette)

buf = bytearray()
buf += b'USI1'
buf += struct.pack('>iiiii', ORIGIN_X, ORIGIN_Z, N, N, BASE_Y)


def utf(s):
    b = s.encode('ascii')
    return struct.pack('>H', len(b)) + b


buf += struct.pack('>h', len(palette))
for p in palette:
    buf += utf(p)
buf += struct.pack('>iii', *SPAWN)
buf += struct.pack('>h', len(animals))
for eid, x, y, z in animals:
    buf += utf(eid) + struct.pack('>iii', x, y, z)
for runs in col_runs:
    buf.append(len(runs))
    for p, n in runs:
        buf.append(p)
        buf.append(n)
os.makedirs(os.path.dirname(OUT_DAT), exist_ok=True)
with open(OUT_DAT, 'wb') as f:
    # mtime=0 で毎回同じバイト列になる（決定的）
    f.write(gzip.compress(bytes(buf), compresslevel=9, mtime=0))
dat_size = os.path.getsize(OUT_DAT)

# ---------------------------------------------------------------- 14. プレビュー
FONT_PATHS = ['/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc', '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc',
              '/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc']


def font(sz):
    for p in FONT_PATHS:
        if os.path.exists(p):
            try:
                return ImageFont.truetype(p, sz, index=0)
            except Exception:
                pass
    return ImageFont.load_default()


COLORS = {
    'minecraft:grass_block': (96, 156, 62), 'minecraft:dirt': (134, 96, 67), 'minecraft:coarse_dirt': (119, 85, 59),
    'minecraft:sand': (226, 214, 164), 'minecraft:sandstone': (216, 203, 150), 'minecraft:gravel': (140, 134, 130),
    'minecraft:stone': (125, 125, 125), 'minecraft:andesite': (148, 148, 145), 'minecraft:cobblestone': (110, 110, 110),
    'minecraft:mossy_cobblestone': (100, 120, 95), 'minecraft:clay': (160, 166, 184),
    'oak_leaves': (44, 96, 30), 'birch_leaves': (128, 160, 70), 'minecraft:oak_log[axis=y]': (110, 85, 50),
    'minecraft:birch_log[axis=y]': (215, 210, 195),
    'minecraft:short_grass': (110, 170, 70), 'minecraft:fern': (80, 140, 60), 'minecraft:bush': (70, 130, 50),
    'minecraft:tall_grass[half=upper]': (120, 176, 76), 'minecraft:tall_grass[half=lower]': (120, 176, 76),
    'minecraft:dandelion': (250, 220, 40), 'minecraft:poppy': (220, 40, 40), 'minecraft:oxeye_daisy': (240, 240, 230),
    'minecraft:azure_bluet': (225, 235, 245), 'minecraft:cornflower': (80, 110, 220),
    'minecraft:sweet_berry_bush[age=3]': (150, 30, 50),
}


def color_of(b):
    if 'oak_leaves' in b and 'birch' not in b:
        return COLORS['oak_leaves']
    if 'birch_leaves' in b:
        return COLORS['birch_leaves']
    return COLORS.get(b, (255, 0, 255))


def surface(i, k):
    """上から見えるブロックと高さ（水は水面、植物は下の地面に混ぜる）。"""
    c = cols[i][k]
    for j in range(len(c) - 1, -1, -1):
        b = c[j]
        if b == 'minecraft:air':
            continue
        return b, BASE_Y + j
    return 'minecraft:air', BASE_Y


def shade(c, f):
    return tuple(int(clamp(v * f, 0, 255)) for v in c)


def mix(a, b, t):
    return tuple(int(a[n] * (1 - t) + b[n] * t) for n in range(3))


def top_color(i, k):
    b, y = surface(i, k)
    if b == 'minecraft:water':
        bed = H[i][k]
        depth = y - bed
        if fresh[i][k]:
            return mix((60, 170, 235), color_of(base_block(i, k, bed)), 0.25 if depth <= 1 else 0.1), y
        return mix((40, 110, 200), (14, 40, 110), clamp((depth - 1) / 20.0, 0, 1)), y
    c = color_of(b)
    if b in PLANTS or b.startswith('minecraft:tall_grass'):
        g = color_of(at(i, k, y - 1) if b != 'minecraft:tall_grass[half=upper]' else at(i, k, y - 2))
        c = mix(g, c, 0.55)
    return c, y


SC = 4
LEG_W = 300
img = Image.new('RGB', (N * SC + LEG_W, N * SC), (20, 30, 50))
px = img.load()
heights = [[surface(i, k)[1] for k in range(N)] for i in range(N)]
for i in range(N):
    for k in range(N):
        c, y = top_color(i, k)
        hi = heights[max(0, i - 1)][max(0, k - 1)]
        lo = heights[min(N - 1, i + 1)][min(N - 1, k + 1)]
        f = 1.0 + clamp((hi - lo) * 0.06, -0.3, 0.3) + (y - 63) * 0.004
        if WL[i][k] is not None and at(i, k, column_top(i, k)) == 'minecraft:water':
            f = 1.0
        c = shade(c, f)
        for a in range(SC):
            for b in range(SC):
                px[i * SC + a, k * SC + b] = c
d = ImageDraw.Draw(img)
# 等高線（5ブロックごと）
for i in range(N - 1):
    for k in range(N - 1):
        if not land[i][k] or WL[i][k] is not None:
            continue
        for di, dk in ((1, 0), (0, 1)):
            h1, h2 = H[i][k], H[i + di][k + dk]
            if h1 // 5 != h2 // 5 and min(h1, h2) >= 65 and WL[i + di][k + dk] is None:
                x0, y0 = (i + di) * SC, (k + dk) * SC
                if di:
                    d.line([(x0, k * SC), (x0, k * SC + SC - 1)], fill=(60, 60, 50))
                else:
                    d.line([(i * SC, y0), (i * SC + SC - 1, y0)], fill=(60, 60, 50))
f_small = font(14)
f_mid = font(17)
f_big = font(22)


def mark(x, z, color, r=5, outline=(0, 0, 0)):
    cx, cy = (x - ORIGIN_X) * SC + SC // 2, (z - ORIGIN_Z) * SC + SC // 2
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color, outline=outline, width=2)


ANIMAL_COL = {'minecraft:pig': (245, 160, 170), 'minecraft:chicken': (255, 255, 255), 'minecraft:sheep': (200, 200, 200)}
for eid, x, y, z in animals:
    mark(x, z, ANIMAL_COL[eid], 4)
# 洞穴
cx0 = (_ci - 2) * SC
d.rectangle([cx0, (_zf - CAVE_D) * SC, (_ci + 3) * SC - 1, _zf * SC - 1], outline=(255, 120, 0), width=2)
# スポーン
sx, sz = (SPAWN[0] - ORIGIN_X) * SC + 2, (SPAWN[2] - ORIGIN_Z) * SC + 2
star = []
for n in range(10):
    a = -math.pi / 2 + n * math.pi / 5
    r = 11 if n % 2 == 0 else 5
    star.append((sx + r * math.cos(a), sz + r * math.sin(a)))
d.polygon(star, fill=(255, 40, 40), outline=(0, 0, 0))
# 方角
ax, ay = N * SC - 40, 46
d.polygon([(ax, ay - 30), (ax - 12, ay), (ax + 12, ay)], fill=(255, 255, 255), outline=(0, 0, 0))
d.text((ax - 9, ay + 2), 'N', fill=(255, 255, 255), font=f_big)
d.text((ax - 9, ay + 26), '北', fill=(255, 255, 255), font=f_mid)
# 目盛り
d.rectangle([16, N * SC - 30, 16 + 16 * SC, N * SC - 24], fill=(255, 255, 255))
d.text((16, N * SC - 52), '16ブロック', fill=(255, 255, 255), font=f_small)
# 凡例
lx = N * SC + 16
d.text((lx, 14), '無人島 見下ろし図', fill=(255, 255, 255), font=f_big)
d.text((lx, 44), '1ブロック = 4px / 上が北', fill=(200, 200, 200), font=f_small)
legend = [
    ((96, 156, 62), '草地'), ((44, 96, 30), 'オークの葉'), ((128, 160, 70), '白樺の葉'),
    ((226, 214, 164), '砂浜'), ((140, 134, 130), '砂利浜'), ((125, 125, 125), '石'),
    ((148, 148, 145), '安山岩'), ((60, 170, 235), '真水（池・小川）'), ((40, 110, 200), '海'),
    ((160, 166, 184), '粘土'), ((150, 30, 50), 'スイートベリー'), ((250, 220, 40), '花'),
]
yy = 74
for c, t in legend:
    d.rectangle([lx, yy, lx + 18, yy + 18], fill=c, outline=(0, 0, 0))
    d.text((lx + 28, yy - 2), t, fill=(255, 255, 255), font=f_mid)
    yy += 28
for c, t in ((ANIMAL_COL['minecraft:pig'], '豚'), (ANIMAL_COL['minecraft:chicken'], '鶏'), (ANIMAL_COL['minecraft:sheep'], '羊')):
    d.ellipse([lx + 3, yy + 3, lx + 15, yy + 15], fill=c, outline=(0, 0, 0), width=2)
    d.text((lx + 28, yy - 2), t, fill=(255, 255, 255), font=f_mid)
    yy += 28
d.polygon([(lx + 9, yy), (lx + 3, yy + 18), (lx + 18, yy + 7), (lx, yy + 7), (lx + 15, yy + 18)], fill=(255, 40, 40))
d.text((lx + 28, yy - 2), 'スポーン（南の砂浜）', fill=(255, 255, 255), font=f_mid)
yy += 28
d.rectangle([lx, yy, lx + 18, yy + 18], outline=(255, 120, 0), width=2)
d.text((lx + 28, yy - 2), '洞穴', fill=(255, 255, 255), font=f_mid)
yy += 28
d.line([(lx, yy + 9), (lx + 18, yy + 9)], fill=(60, 60, 50), width=2)
d.text((lx + 28, yy - 2), '等高線（5ブロック）', fill=(255, 255, 255), font=f_mid)
yy += 40
d.text((lx, yy), '原点 (0,0) = 図の中央', fill=(200, 200, 200), font=f_small)
d.text((lx, yy + 20), '範囲 x,z = %d..%d' % (ORIGIN_X, ORIGIN_X + N - 1), fill=(200, 200, 200), font=f_small)
img.save(os.path.join(HERE, 'preview_top.png'))

# 斜め上から（南東から北西を見る）。島のまわりだけ切り出す
_lc2 = [(i, k) for i in range(N) for k in range(N) if land[i][k]]
I0 = max(0, min(i for i, _ in _lc2) - 12)
I1 = min(N, max(i for i, _ in _lc2) + 13)
K0 = max(0, min(k for _, k in _lc2) - 12)
K1 = min(N, max(k for _, k in _lc2) + 13)
S3 = 4
YS = 3.4
W3 = int(((I1 - I0) + (K1 - K0)) * S3 + 40)
H3 = int(((I1 - I0) + (K1 - K0)) * S3 * 0.5 + (HILL_TOP + 16 - 63) * YS + 90)
img3 = Image.new('RGBA', (W3, H3), (0, 0, 0, 0))
d3 = ImageDraw.Draw(img3)
OX = 20 + (K1 - K0) * S3
OY = int((HILL_TOP + 16 - 63) * YS) + 70


def proj(i, k, y):
    return OX + ((i - I0) - (k - K0)) * S3, OY + ((i - I0) + (k - K0)) * S3 * 0.5 - (y - 63) * YS


def vis_top(i, k):
    if not inside(i, k):
        return SEA
    return heights[i][k]


for s in range((I1 - I0) + (K1 - K0) - 1):
    for i in range(I0, I1):
        k = K0 + s - (i - I0)
        if k < K0 or k >= K1:
            continue
        c, y = top_color(i, k)
        lf = 0.82 + clamp((y - 60) / 30.0, 0, 1) * 0.36
        a = proj(i, k, y + 1)
        b = proj(i + 1, k, y + 1)
        cc = proj(i + 1, k + 1, y + 1)
        dd = proj(i, k + 1, y + 1)
        is_water = at(i, k, y) == 'minecraft:water'
        # 側面（手前の隣より高い分だけ）
        for (ni, nk, p1, p2, fs) in ((i + 1, k, b, cc, 0.72), (i, k + 1, dd, cc, 0.58)):
            ny = vis_top(ni, nk)
            if ny < y and not is_water:
                q1 = (p1[0], p1[1] + (y - ny) * YS)
                q2 = (p2[0], p2[1] + (y - ny) * YS)
                side = c
                b2 = at(i, k, y)
                if b2 in PLANTS or b2.startswith('minecraft:tall_grass'):
                    side = color_of(at(i, k, y - 1))
                d3.polygon([p1, p2, q2, q1], fill=shade(side, fs * lf))
        d3.polygon([a, b, cc, dd], fill=shade(c, lf))
_bb = img3.getbbox()
_crop = img3.crop((max(0, _bb[0] - 20), max(0, _bb[1] - 80), min(W3, _bb[2] + 20), min(H3, _bb[3] + 20)))
img3 = Image.new('RGB', _crop.size)
d3 = ImageDraw.Draw(img3)
for t in range(_crop.size[1]):
    d3.line([(0, t), (_crop.size[0], t)], fill=mix((120, 170, 225), (205, 225, 245), t / _crop.size[1]))
img3.paste(_crop, (0, 0), _crop)
f3 = font(20)
d3.text((16, 12), '無人島（南東の上空から北西を見る）', fill=(20, 30, 50), font=f3)
d3.text((16, 40), '高さで明るさを変えています（縦は少し強調）。右奥の岩山が北の丘（y=%d）' % HILL_TOP, fill=(20, 30, 50), font=font(15))
img3.save(os.path.join(HERE, 'preview_3d.png'))

# ---------------------------------------------------------------- 15. 統計
cnt = {}
fresh_water = 0
for i in range(N):
    for k in range(N):
        for j, b in enumerate(cols[i][k]):
            cnt[b] = cnt.get(b, 0) + 1
            if b == 'minecraft:water' and fresh[i][k]:
                fresh_water += 1
gravel_total = cnt.get('minecraft:gravel', 0)
gravel_surface = sum(1 for i in range(N) for k in range(N) if surface(i, k)[0] == 'minecraft:gravel')
land_cells = [(i, k) for i in range(N) for k in range(N) if land[i][k]]
lx0 = min(wx(i) for i, _ in land_cells)
lx1 = max(wx(i) for i, _ in land_cells)
lz0 = min(wz(k) for _, k in land_cells)
lz1 = max(wz(k) for _, k in land_cells)
oak = sum(1 for t in trees if t[2] == 'oak')
birch = len(trees) - oak
lines = [
    '無人島 統計（gen.py SEED=%d で決定的）' % SEED,
    '',
    '島データ範囲: x %d..%d, z %d..%d（%d×%d）, y %d から上' % (ORIGIN_X, ORIGIN_X + N - 1, ORIGIN_Z, ORIGIN_Z + N - 1, N, N, BASE_Y),
    '陸の範囲: x %d..%d（%d）, z %d..%d（%d）, 陸の面積 %d マス' % (lx0, lx1, lx1 - lx0 + 1, lz0, lz1, lz1 - lz0 + 1, len(land_cells)),
    '丘の頂上: y=%d（海面+%d）' % (max(H[i][k] for i, k in land_cells), max(H[i][k] for i, k in land_cells) - 63),
    '',
    '木: %d 本（オーク %d・白樺 %d）, 丸太 %d, 葉 %d（全部 persistent=true）' % (len(trees), oak, birch, len(logs), len(leaves)),
    '真水ブロック: %d（池 %d マス, 小川 %d マス, 池の水面 y=%d, 湧き水 y=%d, 河口 (%d,%d)）' % (
        fresh_water, len(pond_cells), len(stream_cells), POND_W, spring_w, wx(STREAM_MOUTH[0]), wz(STREAM_MOUTH[1])),
    '粘土: %d（川岸・池の縁）' % cnt.get('minecraft:clay', 0),
    '砂利: %d（地表に見えるもの %d）, 浜の小岩 %d 個' % (gravel_total, gravel_surface, boulders),
    '洞穴: 入口 x=%d..%d, 床 y=%d, z=%d..%d（幅%d×高さ%d×奥行%d, 空気 %d ブロック）' % (
        wx(_ci - 2), wx(_ci + 2), CAVE_F, wz(_zf - CAVE_D), wz(_zf - 1), CAVE_W, CAVE_HGT, CAVE_D, len(cave_air)),
    'スイートベリー: %d 株, 花・草: 花 %d, 草 %d' % (
        len(berries), sum(cnt.get(f, 0) for f in FLOWERS), cnt.get('minecraft:short_grass', 0) + cnt.get('minecraft:tall_grass[half=lower]', 0)),
    '',
    'スポーン: (%d, %d, %d) 南の砂浜' % SPAWN,
    '動物: ' + ', '.join('%s (%d,%d,%d)' % (e.split(':')[1], x, y, z) for e, x, y, z in animals),
    '',
    'island.dat: %d バイト, パレット %d 種, 触る列 %d / %d' % (dat_size, len(palette), touched, N * N),
    '点検: ' + ('問題なし' if not problems else '%d 件' % len(problems)),
]
lines += ['  ' + p for p in problems[:40]]
with open(os.path.join(HERE, 'stats.txt'), 'w', encoding='utf-8') as f:
    f.write('\n'.join(lines) + '\n')
print('\n'.join(lines))
