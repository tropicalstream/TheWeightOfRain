"""The model shop. Geometry can only be added inside `part(key)`, and key must be in codex.txt,
so nothing on any model exists without a stated function."""
import math, struct, random
from pathlib import Path
import numpy as np
ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'app/src/main/assets'
MAT = dict(paint=0, metal=1, foil=2, window=3, radiator=4, lamp=5, dark=6, cell=7, soot=8, ice=9,
           living=10, grown=11, plume=12, salt=13, cloth=14, skin=15, eye=16, hair=17, glass=18, green=19, screen=20)
LAYER = dict(armour=0, thermal=0, structure=1, crew=2, life=2, sensors=1, comms=1, attitude=1, fuel=3, power=4,
             thrust=4, cargo=3, control=4, road=1, repair=1, memory=3, stowaway=0)

def codex():
    out, sec = {}, None
    for l in (ASSETS / 'codex.txt').read_text().splitlines():
        if l.startswith('['): sec = l.strip('[]')
        elif l and l[0] != '#':
            f = [x.strip() for x in l.split('|')]
            out[f[0]] = dict(name=f[1], system=f[2], section=sec)
    return out
CODEX = codex()

def norm(v): v = np.asarray(v, float); return v / (np.linalg.norm(v) + 1e-12)
def frame(z, up=(0, 1, 0)):
    z = norm(z); up = np.array(up, float)
    if abs(z @ up) > .95: up = np.array([1., 0, 0])
    x = norm(np.cross(up, z)); return np.stack([x, np.cross(z, x), z], 1)

class Model:
    def __init__(s, name, seed=56):
        s.name = name; s.r = random.Random(seed); s.np = np.random.default_rng(seed)
        s.V, s.N, s.U, s.C, s.M, s.I = [], [], [], [], [], []
        s.n = 0; s.mats = [np.eye(4)]; s.key = None; s.keys = []; s.inst = []; s.group = 0
        s.groups = [dict(axis=(0, 0, 1), origin=(0, 0, 0), rate=0.)]; s.tris = 0
    # placement
    def at(s, x=0, y=0, z=0, rx=0, ry=0, rz=0, sc=1): return _Push(s, x, y, z, rx, ry, rz, sc)
    def part(s, key): return _Part(s, key)
    def spin(s, axis, origin, rate): s.groups.append(dict(axis=axis, origin=origin, rate=rate)); return _Group(s, len(s.groups) - 1)
    def raw(s, v, f, n=None, uv=None, col=(.6, .6, .6), glow=0., mat='paint', smooth=False):
        assert s.key, 'Geometry without a function is not allowed'
        v = np.asarray(v, float); f = np.asarray(f, int)
        if len(f) == 0: return
        if not smooth and n is None:
            v = v[f].reshape(-1, 3); 
            if uv is not None: uv = np.asarray(uv)[f].reshape(-1, 2)
            f = np.arange(len(v)).reshape(-1, 3)
        if n is None:
            fn = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); n = np.zeros_like(v)
            for k in range(3): np.add.at(n, f[:, k], fn)
        n = np.asarray(n, float); n = n / (np.linalg.norm(n, axis=1, keepdims=True) + 1e-12)
        if uv is None:  # box projection in model units, so panel lines keep one real scale
            a = np.abs(n).argmax(1); uv = np.stack([np.where(a == 0, v[:, 2], v[:, 0]), np.where(a == 1, v[:, 2], v[:, 1])], 1)
        T = s.mats[-1]; wv = v @ T[:3, :3].T + T[:3, 3]; wn = n @ np.linalg.inv(T[:3, :3])
        wn /= np.linalg.norm(wn, axis=1, keepdims=True) + 1e-12
        if np.linalg.det(T[:3, :3]) < 0: f = f[:, ::-1]
        c = np.asarray(col, float)
        c = np.broadcast_to(c, (len(v), 3)) if c.ndim == 1 else c
        g = np.broadcast_to(np.asarray(glow, float), (len(v),))
        sysn = CODEX[s.key]['system']; pid = s.keys.index(s.key)
        meta = np.zeros((len(v), 5), int); meta[:, 0] = MAT[mat]; meta[:, 1] = pid; meta[:, 2] = s.seed
        meta[:, 3] = LAYER.get(sysn, 1); meta[:, 4] = s.group
        s.V.append(wv); s.N.append(wn); s.U.append(np.asarray(uv, float)); s.C.append(np.concatenate([c, g[:, None]], 1)); s.M.append(meta)
        s.I.append(f + s.n); s.n += len(v); s.tris += len(f)
        lo, hi = wv.min(0), wv.max(0); b = s.bnd
        b[0] = np.minimum(b[0], lo); b[1] = np.maximum(b[1], hi)
    # primitives, all centred, z is the long axis
    def box(s, x, y, z, ch=None, **k):
        h = np.array([x, y, z]) / 2; ch = min(h) * .16 if ch is None else ch
        if ch <= 0 or min(h) < .02:
            c = np.array([[i, j, l] for i in (-1, 1) for j in (-1, 1) for l in (-1, 1)]) * h
            f = [[0, 1, 3], [0, 3, 2], [4, 6, 7], [4, 7, 5], [0, 4, 5], [0, 5, 1], [2, 3, 7], [2, 7, 6], [0, 2, 6], [0, 6, 4], [1, 5, 7], [1, 7, 3]]
            return s.raw(c, f, **k)
        v, idx = [], {}
        for i in (-1, 1):
            for j in (-1, 1):
                for l in (-1, 1):
                    for a in range(3):
                        p = np.array([i, j, l]) * (h - ch); p[a] = (i, j, l)[a] * h[a]; idx[i, j, l, a] = len(v); v.append(p)
        f = []
        def quad(a, b, c, d):
            p = [np.array(v[q]) for q in (a, b, c)]
            m = np.cross(p[1] - p[0], p[2] - p[0])
            if m @ (p[0] + p[2]) < 0: a, b, c, d = d, c, b, a
            f.extend([[a, b, c], [a, c, d]])
        for a in range(3):
            o = [q for q in range(3) if q != a]
            for sg in (-1, 1):
                def g(p, q): t = [0, 0, 0]; t[a] = sg; t[o[0]] = p; t[o[1]] = q; return idx[(*t, a)]
                quad(g(-1, -1), g(1, -1), g(1, 1), g(-1, 1))
            for p in (-1, 1):
                for q in (-1, 1):
                    def e(l, ax): t = [0, 0, 0]; t[a] = l; t[o[0]] = p; t[o[1]] = q; return idx[(*t, ax)]
                    quad(e(-1, o[0]), e(1, o[0]), e(1, o[1]), e(-1, o[1]))
        for i in (-1, 1):
            for j in (-1, 1):
                for l in (-1, 1):
                    t = [idx[i, j, l, a] for a in range(3)]; f.append(t if i * j * l > 0 else t[::-1])
        s.raw(v, f, **k)
    def lathe(s, prof, seg=24, arc=(0, 2 * math.pi), cap=False, **k):
        """prof: list of (radius, z). Smooth round, creased along the profile."""
        a = np.linspace(arc[0], arc[1], seg + 1)
        for (r0, z0), (r1, z1) in zip(prof[:-1], prof[1:]):
            if abs(r0 - r1) + abs(z0 - z1) < 1e-6: continue
            cs = np.stack([np.cos(a), np.sin(a)], 1); L = math.hypot(r1 - r0, z1 - z0)
            nn = np.array([(z1 - z0) / L, (r0 - r1) / L])
            v = np.concatenate([np.c_[cs * r0, np.full(seg + 1, z0)], np.c_[cs * r1, np.full(seg + 1, z1)]])
            n = np.tile(np.c_[cs * nn[0], np.full(seg + 1, nn[1])], (2, 1)); w = max(r0, r1)
            uv = np.concatenate([np.c_[a * w, np.full(seg + 1, z0 + r0 * abs(nn[1]))], np.c_[a * w, np.full(seg + 1, z0 + L)]])
            i = np.arange(seg); q = seg + 1
            f = np.concatenate([np.c_[i, i + 1, i + q + 1], np.c_[i, i + q + 1, i + q]])
            s.raw(v, f, n=n, uv=uv, **k)
        if cap:
            for (r, z), sg in ((prof[0], -1), (prof[-1], 1)):
                if r > 1e-4: s.disc(r, z, sg, seg, **k)
    def disc(s, r, z=0, sg=1, seg=24, **k):
        a = np.linspace(0, 2 * math.pi, seg, endpoint=False)
        v = np.r_[np.c_[np.cos(a) * r, np.sin(a) * r, np.full(seg, z)], [[0, 0, z]]]; i = np.arange(seg)
        f = np.c_[i, (i + 1) % seg, np.full(seg, seg)]
        s.raw(v, f if sg > 0 else f[:, ::-1], n=np.tile([0, 0, sg], (seg + 1, 1)), uv=v[:, :2], **k)
    def cyl(s, r, l, seg=16, cap=True, bev=.08, **k):
        b = min(r, l) * bev
        s.lathe([(r - b, -l / 2), (r, -l / 2 + b), (r, l / 2 - b), (r - b, l / 2)], seg, cap=cap, **k)
    def cone(s, r0, r1, l, seg=16, cap=True, **k): s.lathe([(r0, -l / 2), (r1, l / 2)], seg, cap=cap, **k)
    def ball(s, r, seg=20, sq=(1, 1, 1), smooth=True, warp=None, **k):
        R = seg // 2; t = np.linspace(0, math.pi, R + 1); p = np.linspace(0, 2 * math.pi, seg + 1); T, P = np.meshgrid(t, p, indexing='ij')
        d = np.stack([np.sin(T) * np.cos(P), np.cos(T), np.sin(T) * np.sin(P)], -1).reshape(-1, 3)
        v = d * r * np.array(sq)
        if warp: v = v * warp(d)[:, None]
        i, j = np.meshgrid(np.arange(R), np.arange(seg), indexing='ij'); a = (i * (seg + 1) + j).ravel()
        f = np.concatenate([np.c_[a, a + 1, a + seg + 2], np.c_[a, a + seg + 2, a + seg + 1]])
        n = d / np.array(sq) if not warp else None
        s.raw(v, f, n=n, uv=np.c_[P.ravel() * r, T.ravel() * r], smooth=True, **k)
    def torus(s, R, r, seg=48, sec=12, arc=(0, 2 * math.pi), sq=1., **k):
        a = np.linspace(arc[0], arc[1], seg + 1); b = np.linspace(0, 2 * math.pi, sec + 1); A, B = np.meshgrid(a, b, indexing='ij')
        v = np.stack([(R + r * np.cos(B)) * np.cos(A), (R + r * np.cos(B)) * np.sin(A), r * sq * np.sin(B)], -1).reshape(-1, 3)
        n = np.stack([np.cos(B) * np.cos(A), np.cos(B) * np.sin(A), np.sin(B) / sq], -1).reshape(-1, 3)
        i, j = np.meshgrid(np.arange(seg), np.arange(sec), indexing='ij'); q = (i * (sec + 1) + j).ravel()
        f = np.concatenate([np.c_[q, q + sec + 1, q + sec + 2], np.c_[q, q + sec + 2, q + 1]])
        s.raw(v, f, n=n, uv=np.c_[A.ravel() * R, B.ravel() * r], **k)
    def tube(s, pts, r, sec=6, cap=False, **k):
        """Pipe along a polyline. r may be a list for a taper."""
        P = np.asarray(pts, float); m = len(P); r = np.broadcast_to(np.asarray(r, float), (m,))
        t = np.gradient(P, axis=0) if m > 2 else np.repeat((P[1] - P[0])[None], 2, 0); b = np.linspace(0, 2 * math.pi, sec + 1)
        v, n, uv, x = [], [], [], None; d = 0
        for i in range(m):
            z = norm(t[i])
            if x is None: x = frame(z)[:, 0]
            x = norm(x - z * (x @ z)); y = np.cross(z, x)
            if i: d += np.linalg.norm(P[i] - P[i - 1])
            o = np.cos(b)[:, None] * x + np.sin(b)[:, None] * y
            v.append(P[i] + o * r[i]); n.append(o); uv.append(np.c_[b * r.max(), np.full(sec + 1, d)])
        i, j = np.meshgrid(np.arange(m - 1), np.arange(sec), indexing='ij'); q = (i * (sec + 1) + j).ravel()
        f = np.concatenate([np.c_[q, q + 1, q + sec + 2], np.c_[q, q + sec + 2, q + sec + 1]])
        s.raw(np.concatenate(v), f, n=np.concatenate(n), uv=np.concatenate(uv), **k)
    def beam(s, a, b, w, sec=4, **k): s.tube([a, b], w, sec, **k)
    def truss(s, a, b, w, bays, r, legs=4, **k):
        """Triangulated girder from a to b."""
        a, b = np.array(a, float), np.array(b, float); F = frame(b - a)
        c = [F[:, 0] * math.cos(t) * w + F[:, 1] * math.sin(t) * w for t in [math.pi / 4 + i * 2 * math.pi / legs for i in range(legs)]]
        for i in range(legs): s.beam(a + c[i], b + c[i], r * 1.5, 6, **k)
        for j in range(bays + 1):
            p = a + (b - a) * j / bays
            for i in range(legs):
                s.beam(p + c[i], p + c[(i + 1) % legs], r, 4, **k)
                if j < bays:
                    q = a + (b - a) * (j + 1) / bays; s.beam(p + c[(i + j) % legs], q + c[(i + j + 1) % legs], r * .8, 4, **k)
    def plate(s, w, h, t=.06, **k): s.box(w, h, t, ch=0, **k)
    def surface(s, fn, nu, nv, **k):
        u, v = np.meshgrid(np.linspace(0, 1, nu + 1), np.linspace(0, 1, nv + 1), indexing='ij')
        p = np.array([fn(a, b) for a, b in zip(u.ravel(), v.ravel())]); i, j = np.meshgrid(np.arange(nu), np.arange(nv), indexing='ij'); q = (i * (nv + 1) + j).ravel()
        f = np.concatenate([np.c_[q, q + nv + 1, q + nv + 2], np.c_[q, q + nv + 2, q + 1]]); s.raw(p, f, smooth=True, **k)
    def save(s, ao=22, reach=None):
        V = np.concatenate(s.V); N = np.concatenate(s.N); U = np.concatenate(s.U); C = np.concatenate(s.C); M = np.concatenate(s.M); I = np.concatenate(s.I)
        span = np.linalg.norm(V.max(0) - V.min(0)); reach = reach or span * .05
        A = occlusion(V, N, I, ao, reach, s.np)
        order = np.argsort(M[I[:, 0], 4], kind='stable'); I = I[order]; gi = M[I[:, 0], 4]
        U = np.clip(U, -60000, 60000)
        vb = np.zeros(len(V), dtype=[('p', '<f4', 3), ('n', 'i1', 4), ('u', '<f4', 2), ('c', 'u1', 4), ('m', 'u1', 4)])
        vb['p'] = V; vb['n'][:, :3] = np.round(N * 127); vb['n'][:, 3] = M[:, 3]; vb['u'] = U
        vb['c'] = np.clip(C * 255, 0, 255).astype('u1'); vb['m'][:, :3] = M[:, :3]; vb['m'][:, 3] = np.clip(A * 255, 0, 255)
        out = ASSETS / f'mesh/{s.name}.msh'; keys = '\n'.join(s.keys).encode()
        with open(out, 'wb') as f:
            f.write(b'RAIN' + struct.pack('<6i', len(V), I.size, len(s.groups), len(s.inst), len(keys), 0)); f.write(vb.tobytes()); f.write(I.astype('<u4').tobytes())
            for g, d in enumerate(s.groups): f.write(struct.pack('<7f2i', *d['axis'], *d['origin'], d['rate'], int((gi < g).sum()) * 3, int((gi == g).sum()) * 3))
            for k, g, b in s.inst: f.write(struct.pack('<2i6f', k, g, *b[0], *b[1]))
            f.write(keys)
        print(f'{s.name}: {len(I)} triangles, {len(V)} vertices, {len(s.inst)} working parts of {len(s.keys)} kinds, span {span:.0f}', flush=True)

def occlusion(V, N, I, rays, reach, rng):
    from mathutils.bvhtree import BVHTree
    from mathutils import Vector
    t = BVHTree.FromPolygons([Vector(p) for p in V], I.tolist()); g = (1 + 5 ** .5) / 2
    k = np.arange(rays) + .5; z = np.sqrt(1 - k / rays); r = np.sqrt(k / rays); ph = 2 * math.pi * k / g; L = np.c_[r * np.cos(ph), r * np.sin(ph), z]
    key = np.round(np.c_[V / (reach * .02), N * 4]).astype(int); _, first, inv = np.unique(key, axis=0, return_index=True, return_inverse=True); out = np.ones(len(first))
    for a, i in enumerate(first):
        F = frame(N[i]); o = Vector(V[i] + N[i] * reach * .004); h = 0.
        for d in (L @ F.T):
            hit = t.ray_cast(o, Vector(d), reach)[3]
            if hit is not None: h += 1 - hit / reach
        out[a] = (1 - h / rays) ** 1.5
    return out[inv.ravel()]

class _Push:
    def __init__(s, m, x, y, z, rx, ry, rz, sc):
        s.m = m; c = [math.cos(a) for a in (rx, ry, rz)]; d = [math.sin(a) for a in (rx, ry, rz)]
        X = np.array([[1, 0, 0], [0, c[0], -d[0]], [0, d[0], c[0]]]); Y = np.array([[c[1], 0, d[1]], [0, 1, 0], [-d[1], 0, c[1]]]); Z = np.array([[c[2], -d[2], 0], [d[2], c[2], 0], [0, 0, 1]])
        s.T = np.eye(4); s.T[:3, :3] = (Y @ X @ Z) * np.array(sc); s.T[:3, 3] = (x, y, z)
    def __enter__(s): s.m.mats.append(s.m.mats[-1] @ s.T); return s.m
    def __exit__(s, *a): s.m.mats.pop()
class _Group:
    def __init__(s, m, g): s.m, s.g = m, g
    def __enter__(s): s.o = s.m.group; s.m.group = s.g; return s.m
    def __exit__(s, *a): s.m.group = s.o
class _Part:
    def __init__(s, m, key): assert key in CODEX, f'{key} has no function in codex.txt'; s.m, s.k = m, key
    def __enter__(s):
        m = s.m; s.old = (m.key, getattr(m, 'box_', None), getattr(m, 'seed', 0)); s.oldbox = m.__dict__.get('bnd'); m.key = s.k
        if s.k not in m.keys: m.keys.append(s.k)
        m.__dict__['bnd'] = [np.full(3, 1e9), np.full(3, -1e9)]; m.seed = m.r.randrange(256); return m
    def __exit__(s, *a):
        m = s.m; b = m.__dict__['bnd']
        if b[0][0] < 1e8: m.inst.append((m.keys.index(s.k), m.group, b))
        m.key, _, m.seed = s.old
        if s.oldbox is None: m.__dict__.pop('bnd')
        else: m.__dict__['bnd'] = s.oldbox
