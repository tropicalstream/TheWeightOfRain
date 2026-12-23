"""The cast. MakeHuman's CC0 anatomy, posed into original faces, with six live expression channels.
python people.py [scale]   writes mesh/<NAME>.fac"""
import math, struct, sys
from pathlib import Path
import numpy as np
sys.path.insert(0, str(Path(__file__).parent))
from kit import ASSETS, MAT, norm
MH = Path(sys.argv[1]) / 'makehuman/data'
V0, groups, g = [], {}, None
for l in open(MH / '3dobjs/base.obj'):
    if l.startswith('v '): V0.append([float(x) for x in l.split()[1:4]])
    elif l.startswith('g '): g = l.split()[1]
    elif l.startswith('f '): groups.setdefault(g, []).append([int(x.split('/')[0]) - 1 for x in l.split()[1:]])
V0 = np.array(V0); cache = {}
def tgt(p):
    if p not in cache:
        d = np.zeros_like(V0)
        for l in open(MH / 'targets' / (p + '.target')):
            if l[0] != '#' and l.strip(): i, *x = l.split(); d[int(i)] = [float(q) for q in x]
        cache[p] = d
    return cache[p]
E = 'expression/units/caucasian/'
UNITS = [[('mouth-open', 1.)], [('mouth-corner-puller', .8), ('mouth-parling', .25)], [('mouth-pursing', .8), ('mouth-protusion', .3)],
         [('eye-left-closure', 1.), ('eye-right-closure', 1.)], [('eyebrows-left-inner-up', 1.), ('eyebrows-right-inner-up', 1.), ('eyebrows-left-up', .5), ('eyebrows-right-up', .5)],
         [('eyebrows-left-down', 1.), ('eyebrows-right-down', 1.), ('nose-compression', .4)]]
def tri(q): return [t for f in q for t in ([f[0], f[1], f[2]], [f[0], f[2], f[3]])]
# race weights (african, asian, caucasian), age 0..1 (young..old), shaping targets
CAST = dict(
 VAEL=dict(sex='male', race=(.0, .3, .7), old=.35, skin=(.80, .64, .52), hair=(.05, .05, .06), style='short', brow=1.0, suit=(.10, .22, .36), eye=(.25, .45, .6),
   t={'head/head-rectangular': .5, 'head/head-fat-decr': .7, 'chin/chin-prominent-incr': .3, 'nose/nose-hump-incr': .3, 'cheek/l-cheek-bones-incr': .8, 'cheek/r-cheek-bones-incr': .8, 'eyebrows/eyebrows-angle-up': .7}),
 SAYER=dict(sex='male', race=(.05, .0, .95), old=.45, skin=(.86, .66, .53), hair=(.10, .065, .04), style='sweep', brow=1.1, suit=(.62, .28, .14), eye=(.30, .20, .12), collar='turtle',
   t={'head/head-oval': .5, 'nose/nose-scale-vert-incr': .3, 'chin/chin-width-decr': .2, 'mouth/mouth-scale-horiz-incr': .5}),
 DOC=dict(sex='male', race=(.0, .0, 1.), old=.80, skin=(.85, .64, .54), hair=(.42, .38, .35), style='short', brow=1.0, suit=(.14, .34, .34), eye=(.30, .50, .75),
   t={'head/head-rectangular': .3, 'eyes/l-eye-bag-incr': .8, 'eyes/r-eye-bag-incr': .8, 'forehead/forehead-scale-vert-incr': .3, 'mouth/mouth-laugh-lines-in': .6}),
 MUIR=dict(sex='male', race=(.0, .0, 1.), old=.55, skin=(.90, .66, .56), hair=(.36, .15, .06), style='curl', brow=1.3, suit=(.50, .13, .10), eye=(.30, .50, .45), beard=1.,
   t={'head/head-round': .6, 'head/head-fat-incr': .5, 'chin/chin-width-incr': .5, 'nose/nose-scale-horiz-incr': .5}),
 ZURI=dict(sex='female', race=(1., .0, .0), old=.20, skin=(.42, .26, .18), hair=(.035, .028, .026), style='wrap', brow=.8, suit=(.46, .10, .20), eye=(.16, .09, .05), lips=(.45, .165, .175), rings=1,
   t={'head/head-oval': .7, 'cheek/l-cheek-bones-incr': .6, 'cheek/r-cheek-bones-incr': .6}),
 RUTH=dict(sex='female', race=(.7, .0, .3), old=.75, skin=(.50, .33, .24), hair=(.55, .54, .55), style='bob', brow=.7, suit=(.30, .30, .32), eye=(.18, .11, .07), specs=1, t={'head/head-square': .3}),
 VARGA=dict(sex='female', race=(.0, .1, .9), old=.50, skin=(.84, .63, .50), hair=(.62, .62, .66), style='back', brow=.9, suit=(.13, .13, .16), eye=(.42, .46, .50), lips=(.62, .32, .30),
   t={'head/head-diamond': .5, 'head/head-fat-decr': .6, 'chin/chin-prominent-incr': .2, 'eyebrows/eyebrows-angle-up': .3}),
 NINE=dict(sex='male', race=(.0, .7, .3), old=.40, skin=(.80, .62, .47), hair=(.04, .04, .045), style='sweep', brow=.9, suit=(.28, .26, .20), eye=(.14, .09, .06), t={'head/head-oval': .4}),
 ELDER=dict(sex='female', race=(.2, .5, .3), old=1.0, skin=(.50, .52, .60), hair=(.80, .82, .86), style='long', brow=.4, suit=(.20, .28, .34), eye=(.75, .85, .95), t={'head/head-scale-vert-incr': .9, 'neck/neck-scale-vert-incr': .6, 'nose/nose-scale-vert-decr': .5, 'head/head-fat-decr': .8}),
 # the evening news, and the one person who rang in
 PIA=dict(sex='female', race=(.0, .35, .65), old=.0, skin=(.84, .66, .55), hair=(.13, .07, .04), style='long', brow=1.0, suit=(.62, .44, .10), eye=(.22, .34, .24), collar='turtle', t={'head/head-round': .4, 'head/head-oval': .3}),
 DANA=dict(sex='female', race=(.1, .0, .9), old=.28, skin=(.88, .68, .56), hair=(.40, .22, .10), style='back', brow=.8, suit=(.70, .12, .30), eye=(.25, .45, .62), lips=(.66, .27, .28), t={'head/head-oval': .6, 'mouth/mouth-scale-horiz-incr': .5, 'cheek/l-cheek-bones-incr': .5, 'cheek/r-cheek-bones-incr': .5}),
 COLE=dict(sex='male', race=(.45, .0, .55), old=.38, skin=(.62, .43, .32), hair=(.05, .04, .035), style='short', brow=1.0, suit=(.12, .26, .52), eye=(.18, .11, .07), t={'head/head-square': .5, 'chin/chin-prominent-incr': .4, 'mouth/mouth-scale-horiz-incr': .6}))
body = tri(groups['body']); skirt = V0[:, 1]
NOSE = V0[:13380][V0[:13380, 1] > 6.0]; 
def build(name, c):
    v = V0.copy(); y, o = 1 - c['old'], c['old']
    for r, w in zip(('african', 'asian', 'caucasian'), c['race']):
        if w: v += w * (y * tgt(f'macrodetails/{r}-{c["sex"]}-young') + o * tgt(f'macrodetails/{r}-{c["sex"]}-old'))
    v += y * tgt(f'macrodetails/universal-{c["sex"]}-young-averagemuscle-averageweight') + o * tgt(f'macrodetails/universal-{c["sex"]}-old-averagemuscle-averageweight')
    for p, w in c['t'].items():
        if (MH / 'targets' / (p + '.target')).exists(): v += w * tgt(p)
        else: print('  no target', p)
    M = [sum(w * tgt(E + n) for n, w in u) for u in UNITS]
    eyeL, eyeR = (v[np.unique(np.array(groups[f'helper-{s}-eye']))].mean(0) for s in 'lr'); mid = (eyeL + eyeR) / 2
    S = .1                                       # decimetres to metres
    neck = mid[1] - 1.62; cut = mid[1] - 5.3     # keep head, neck and shoulders
    for sd in (-1, 1):                            # lower the arms from the anatomist's pose
        jx, jy = sd * 1.72, mid[1] - 2.55; w = np.clip((sd * v[:, 0] - 1.35) / .75, 0, 1); w = w * w * (3 - 2 * w); a = -sd * .62 * w; dx, dy = v[:, 0] - jx, v[:, 1] - jy
        v[:, 0] = np.where(w > 0, jx + dx * np.cos(a) - dy * np.sin(a), v[:, 0]); v[:, 1] = np.where(w > 0, jy + dx * np.sin(a) + dy * np.cos(a), v[:, 1])
    P, N, C, MT, D, I = [], [], [], [], [], []
    base = 0
    def add(p, f, col, mat, dl=None, n=None, glow=0.):
        nonlocal base
        p = np.asarray(p, float); f = np.asarray(f)
        if n is None:
            fn = np.cross(p[f[:, 1]] - p[f[:, 0]], p[f[:, 2]] - p[f[:, 0]]); n = np.zeros_like(p)
            for k in range(3): np.add.at(n, f[:, k], fn)
        n = n / (np.linalg.norm(n, axis=1, keepdims=True) + 1e-9); col = np.broadcast_to(np.asarray(col, float), (len(p), 3))
        P.append((p - mid) * S); N.append(n); C.append(np.c_[col, np.broadcast_to(np.asarray(glow, float), (len(p),))]); MT.append(np.broadcast_to(np.asarray(mat), (len(p),)))
        D.append(np.zeros((6, len(p), 3)) if dl is None else np.asarray(dl) * S); I.append(f + base); base += len(p)
    # skin and suit
    f = np.array(body); keep = (v[f][:, :, 1] > cut).all(1) & (np.abs(v[f][:, :, 0]) < 3.6).all(1); f = f[keep]; used, inv = np.unique(f, return_inverse=True); f = inv.reshape(-1, 3); p = v[used]
    dl = [m[used] for m in M]; ly = p[:, 1] - mid[1]; lz = p[:, 2] - mid[2]; lx = p[:, 0]
    # the lip line, located from the mouth-open unit
    mo = tgt(E + 'mouth-open')[used]; 
    lipsU = v[np.unique(np.array(groups['helper-upper-teeth']))].mean(0); mouth = np.array([0, lipsU[1] - .02, p[(np.abs(lx) < .1) & (np.abs(p[:, 1] - lipsU[1]) < .15), 2].max()])
    front = np.clip((p[:, 2] - mouth[2] + .55) / .4, 0, 1)
    # the red of the lips is exactly the skin that MakeHuman's lip-volume shapes move, and the inside edge between them
    up, lo = (np.linalg.norm(tgt(f'mouth/mouth-{k}lip-volume-incr')[used], axis=1) for k in ('upper', 'lower')); red = (up > .005) | (lo > .012)
    inner = (np.abs(V0[used, 0]) < .24) & (V0[used, 1] > 6.49) & (V0[used, 1] < 6.70) & (V0[used, 2] > 1.42) & (used < 13380)
    inner &= ~((np.abs(V0[used, 0]) > .15) & ((V0[used, 1] < 6.592) | (V0[used, 1] > 6.655)))      # the skin above and below the corners is not lip
    lip = np.clip(np.maximum((up - .003) / .007, (lo - .008) / .010), 0, 1); lip[inner & ~red] = 1.
    col = np.tile(np.array(c['skin']), (len(p), 1)); g = np.random.default_rng(3)
    lipc = np.array(c.get('lips', np.array(c['skin']) * [.86, .62, .60])); col = col * (1 - lip[:, None] * .85) + lipc * lip[:, None] * .85
    blush = np.exp(-(((np.abs(lx) - .52) / .3) ** 2 + ((ly + .55) / .3) ** 2)) * np.clip(lz + .6, 0, 1); col *= 1 - blush[:, None] * np.array([.0, .13, .12])
    sock = np.exp(-(((np.abs(lx) - abs(eyeL[0])) / .30) ** 2 + (ly / .22) ** 2)); col *= 1 - sock[:, None] * (.20 + .12 * c['old'])
    bx = np.abs(lx); by = .33 - .10 * np.clip((bx - .45) / .35, 0, 1) + .04 * c['brow']; br = .25 * np.exp(-((ly - by) / (.058 * c['brow'])) ** 2) * np.clip((bx - .10) / .08, 0, 1) * np.clip((.78 - bx) / .15, 0, 1) * np.clip((lz + .45) / .2, 0, 1)
    col = col * (1 - br[:, None] * .9) + np.array(c['hair']) * br[:, None] * .9
    mat = np.full(len(p), MAT['skin'])
    # scalp: above a hairline that dips in front of the ears
    hl = (.60 if c['old'] < .7 or c['sex'] == 'female' else .70) + .05 * np.clip((np.abs(lx) - .15) / .25, 0, 1) - .30 * np.clip((np.abs(lx) - .50) / .3, 0, 1) - 1.05 * np.clip((-.35 - lz) / .55, 0, 1) - .55 * np.clip((-1.0 - lz) / .5, 0, 1)
    scalp = ly > hl
    beard = np.zeros(len(p))
    if c.get('beard'):
        jaw = np.clip((-.62 - ly) / .12, 0, 1) * np.clip((ly + 1.75) / .2, 0, 1) * np.clip((lz + 1.05) / .25, 0, 1); must = np.exp(-(((lx) / .36) ** 4 + ((p[:, 1] - mouth[1] - .15) / .085) ** 4)) * front
        beard = np.clip(jaw * (1 - np.exp(-((lx / .30) ** 4 + ((p[:, 1] - mouth[1]) / .15) ** 4)) * front) + must, 0, 1)
        col = col * (1 - .85 * beard[:, None]) + np.array(c['hair']) * 1.15 * .85 * beard[:, None]; mat[beard > .5] = MAT['hair']
    elif c['sex'] == 'male':
        st = np.clip((-.6 - ly) / .2, 0, 1) * np.clip((ly + 1.6) / .2, 0, 1) * np.clip((lz + .9) / .3, 0, 1); col *= 1 - st[:, None] * np.array([.16, .13, .09])
    nk = mid[1] - 1.98 + .22 * np.clip((lz + .4), -1, 1) * -1; collar = (.42 if c.get('collar') else .0); suit = (p[:, 1] < np.minimum(nk + collar + .30, mid[1] - 1.86)) | ((np.abs(lx) > .74) & (ly < -1.05))
    q = p.copy(); nrm = np.zeros_like(p); fn = np.cross(p[f[:, 1]] - p[f[:, 0]], p[f[:, 2]] - p[f[:, 0]])
    for k in range(3): np.add.at(nrm, f[:, k], fn)
    nrm /= np.linalg.norm(nrm, axis=1, keepdims=True) + 1e-9
    q[suit] += nrm[suit] * .075; q[beard > .5] += nrm[beard > .5] * .045; sc = np.tile(np.array(c['suit'], float), (len(p), 1)); ax = np.abs(lx)
    
    col[suit] = np.clip(sc, 0, 1)[suit]; mat[suit] = MAT['cloth']
    # drop the inner mouth and eyeballs that belong to other groups
    add(q, f, col, mat, dl)
    # hair shells, combed out of the scalp itself
    style = c['style']; hs = np.where(scalp)[0]; hset = set(hs.tolist()); hf = np.array([t for t in f if all(i in hset for i in t)])
    if len(hf) and style:
        L = dict(short=.15, sweep=.26, curl=.32, wrap=.17, bob=.36, back=.18, long=.32)[style]
        for sh in range(8):
            k = (sh + .5) / 8; h = p + nrm * (L * k)[None] if False else p + nrm * L * k
            if style == 'sweep': h = h + np.array([.12, .05, .05]) * k * np.clip(ly - .6, 0, 1)[:, None]
            if style == 'curl': h = h + nrm * (.07 * np.sin(p[:, 0] * 14) * np.sin(p[:, 1] * 13) * np.sin(p[:, 2] * 15))[:, None] * k
            if style in ('bob', 'long'): h = h + np.array([0, -1., 0]) * (np.clip(.55 - ly, 0, 2) * .55 * k)[:, None] + nrm * (.10 * k * np.clip(.7 - ly, 0, 1))[:, None]
            wrapc = np.array([.55, .20, .08]) if style == 'wrap' else np.array(c['hair']) * (.72 + .5 * k); band = wrapc
            u, iv = np.unique(hf, return_inverse=True); cc = np.tile(band, (len(u), 1))
            if style == 'wrap': st = (np.sin(p[u][:, 1] * 17 + p[u][:, 0] * 5) > .25)[:, None]; cc = np.where(st, [.85, .52, .12], cc)
            add(h[u], iv.reshape(-1, 3), cc, MAT['cloth' if style == 'wrap' else 'hair'], glow=0. if style == 'wrap' else k)
            if style == 'wrap' and sh > 2: break
        if style == 'wrap':                      # the knot
            b = ball(.34, (0, 1.0, -.75), (1.15, .9, 1)); add(b[0] + mid, b[1], (.85, .52, .12), MAT['cloth'])
        if style in ('back',): b = ball(.36, (0, .15, -1.55), (1, .95, .8)); add(b[0] + mid, b[1], c['hair'], MAT['hair'])
        if style in ('bob', 'long'):              # curtain of hair around the sides and back
            drop = 1.35 if style == 'bob' else 2.7; a = np.linspace(.80, 2 * math.pi - .80, 40); rows = 12; pts = []
            for r in range(rows + 1):
                t = r / rows
                for w in a: yy = 1.12 - t * (drop + .5); rr = (.98 * math.sqrt(max(.05, 1 - ((yy - .15) / 1.12) ** 2)) if yy > .15 else .98 + .10 * math.sin(min(1, (.15 - yy)) * 2.2)) + .012 * math.sin(w * 46); pts.append([math.sin(w) * rr, yy, math.cos(w) * rr * 1.04 - .44])
            idx = [[r * 40 + k, r * 40 + k + 1, (r + 1) * 40 + k + 1] for r in range(rows) for k in range(39)] + [[r * 40 + k, (r + 1) * 40 + k + 1, (r + 1) * 40 + k] for r in range(rows) for k in range(39)]
            pts = np.array(pts); K = np.array([.02 + .5 * (r / rows) ** 3 + .5 * max(0, 1 - min(k, 39 - k) / 3) for r in range(rows + 1) for k in range(40)]); add(pts + mid, idx, c['hair'], MAT['hair'], glow=K); add(pts * [.97, 1, .97] + mid, np.array(idx)[:, ::-1], np.array(c['hair']) * .5, MAT['hair'])
    # brows: a ribbon of hair laid on the skin, so they move with it
    front_v = np.where((lz > -.75) & (np.abs(ly) < .8))[0]; FP = p[front_v]
    for s in (-1, 1):
        rows = [[], [], []]; dls = [[], [], []]
        for u in np.linspace(0, 1, 14):
            x = s * (.13 + .52 * u); yy = mid[1] + .245 + .075 * math.sin(u * 2.4) - .10 * max(0, u - .55) / .45; th = .040 * c['brow'] * (1 - .72 * u ** 2) * min(1, .45 + u * 4)
            for r, o in enumerate((-1, 0, 1)):
                d = np.hypot(FP[:, 0] - x, FP[:, 1] - yy - o * th); near = np.argsort(d)[:5]; w = 1 / (d[near] + .02); w /= w.sum(); vi = front_v[near]
                rows[r].append([x, yy + o * th, (p[vi, 2] * w).sum() + (.034 if o == 0 else .016)]); dls[r].append([(m[used][vi] * w[:, None]).sum(0) for m in M])
        pts = np.array(rows).reshape(-1, 3); dd = np.array(dls).reshape(-1, 6, 3).transpose(1, 0, 2); F = [t for r in range(2) for k in range(13) for t in ([r * 14 + k, r * 14 + k + 1, (r + 1) * 14 + k + 1], [r * 14 + k, (r + 1) * 14 + k + 1, (r + 1) * 14 + k])]
        add(pts, F if s > 0 else np.array(F)[:, ::-1], np.array(c['hair']) * .75 + np.array(c['skin']) * .16, MAT['hair'], dd, glow=.30)
    # eyes: one ball each, iris and pupil painted by the shader from the local direction
    for s, e in (('l', eyeL), ('r', eyeR)):
        ev = v[np.unique(np.array(groups[f'helper-{s}-eye']))]; r = (ev.max(0) - ev.min(0)).max() / 2 * .97; b = ball(r, (0, 0, 0), (1, 1, 1), 22); add(b[0] + e, b[1], c['eye'], MAT['eye'], n=b[0])
        for part in ('1', '2'):
            grp = f'helper-{s}-eyelashes-{part}'
            if grp in groups: ff = np.array(tri(groups[grp])); u, iv = np.unique(ff, return_inverse=True); add(v[u], iv.reshape(-1, 3), (.03, .02, .02), MAT['hair'], [m[u] for m in M])
    for grp, cc in (('helper-upper-teeth', (.82, .80, .74)), ('helper-lower-teeth', (.74, .72, .66)), ('helper-tongue', (.55, .22, .22))):
        ff = np.array(tri(groups[grp])); u, iv = np.unique(ff, return_inverse=True); add(v[u], iv.reshape(-1, 3), cc, MAT['paint'], [m[u] for m in M])
    # wardrobe with a job: collar ring, mission patch, headset or spectacles
    ny = nk.mean() + collar if hasattr(nk, 'mean') else nk
    b = torus(.0, .0)
    neckv = p[(np.abs(p[:, 1] - (mid[1] - 1.80)) < .10) & (np.abs(p[:, 0]) < .8)]; cx, cz = 0., neckv[:, 2].mean(); rx = np.abs(neckv[:, 0]).max(); rz = (neckv[:, 2].max() - neckv[:, 2].min()) / 2
    a = np.linspace(0, 2 * math.pi, 41); band = np.array([[rx * fr * math.sin(w), yy + .10 * -math.cos(w), cz + rz * fr * math.cos(w)] for yy, fr in ((mid[1] - 2.06, 1.30), (mid[1] - 1.80, 1.21), (mid[1] - 1.44, 1.15), (mid[1] - 1.43, 1.08), (mid[1] - 1.80, 1.06)) for w in a])
    add(band, [t for r in range(4) for k in range(40) for t in ([r * 41 + k, r * 41 + k + 1, (r + 1) * 41 + k + 1], [r * 41 + k, (r + 1) * 41 + k + 1, (r + 1) * 41 + k])], np.array(c['suit']) * .8, MAT['cloth'])
    tp, tf = torus(1., .055); tp = tp * [rx * 1.31, 1, rz * 1.31] + [0, mid[1] - 2.04, cz]; add(tp, tf, np.array(c['suit']) * 1.5 + .04, MAT['metal'] if not c.get('collar') else MAT['cloth'])
    if name in ('VAEL', 'ZURI', 'MUIR'):         # headset: ear cup and boom
        b = ball(.17, (-.92 if name != 'MUIR' else .92, -.22, -.62), (.55, 1.2, 1)); add(b[0] + mid, b[1], (.12, .13, .15), MAT['dark'])
        s = -1 if name != 'MUIR' else 1; t = tubep([(s * .93, -.3, -.5), (s * .82, -.72, .05), (s * .42, -1.0, .42)], .022); add(t[0] + mid, t[1], (.15, .15, .17), MAT['dark'])
        b = ball(.05, (s * .40, -1.0, .43), (1, 1, 1)); add(b[0] + mid, b[1], (.2, .9, .5), MAT['lamp'], glow=.8)
    if c.get('specs'):
        for s in (-1, 1):
            tp, tf = torus(.235, .016, True); add(tp + [s * abs(eyeL[0]), mid[1] - .02, eyeL[2] + .36], tf, (.75, .6, .3), MAT['metal']); t = tubep([(s * .62, 0, .30), (s * .86, .02, -.1), (s * .88, -.02, -.6)], .02); add(t[0] + mid, t[1], (.75, .6, .3), MAT['metal'])
        t = tubep([(-.07, 0, .42), (0, .03, .45), (.07, 0, .42)], .02); add(t[0] + mid, t[1], (.75, .6, .3), MAT['metal'])
    if c.get('rings'):
        for s in (-1, 1): tp, tf = torus(.13, .022, True); add(tp[:, [2, 1, 0]] + [s * .86, mid[1] - .78, mid[2] - .55], tf, (.95, .7, .25), MAT['metal'])
    pt = np.array([[-.17, -.17, 0], [.17, -.17, 0], [.17, .17, 0], [-.17, .17, 0]]) * 1.3; at = p[(np.abs(p[:, 0] - .95) < .25) & (np.abs(p[:, 1] - (mid[1] - 3.2)) < .25)]
    if len(at) and name not in ('PIA', 'DANA', 'COLE'): add(pt + [.95, mid[1] - 3.2, at[:, 2].max() + .10], [[0, 1, 2], [0, 2, 3]], (.85, .82, .7), MAT['paint'])
    P, N, C, MT, I = np.concatenate(P), np.concatenate(N), np.concatenate(C), np.concatenate(MT), np.concatenate(I); D = np.concatenate(D, 1)
    vb = np.zeros(len(P), dtype=[('p', '<f4', 3), ('n', 'i1', 4), ('c', 'u1', 4), ('m', 'u1', 4), ('d', '<f2', (6, 4))])
    vb['p'] = P; vb['n'][:, :3] = np.round(N * 127); vb['c'] = np.clip(C * 255, 0, 255).astype('u1'); vb['m'][:, 0] = MT; vb['m'][:, 3] = 255; vb['d'][:, :, :3] = D.transpose(1, 0, 2)
    e = [(eyeL - mid) * S, (eyeR - mid) * S]
    with open(ASSETS / f'mesh/{name}.fac', 'wb') as fo: fo.write(b'FACE' + struct.pack('<2i6f', len(P), I.size, *e[0], *e[1])); fo.write(vb.tobytes()); fo.write(I.astype('<u4').tobytes())
    print(name, len(I), 'triangles, spans', np.round(P.min(0), 2), np.round(P.max(0), 2))
def ball(r, c, sq, n=18):
    t = np.linspace(0, math.pi, n // 2 + 1); q = np.linspace(0, 2 * math.pi, n + 1); a, b = np.meshgrid(t, q, indexing='ij'); d = np.stack([np.sin(a) * np.cos(b), np.cos(a), np.sin(a) * np.sin(b)], -1).reshape(-1, 3)
    i, j = np.meshgrid(np.arange(n // 2), np.arange(n), indexing='ij'); k = (i * (n + 1) + j).ravel(); return d * r * np.array(sq) + np.array(c), np.r_[np.c_[k, k + 1, k + n + 2], np.c_[k, k + n + 2, k + n + 1]]
def torus(R, r, up=False, n=40, s=9):
    a, b = np.meshgrid(np.linspace(0, 2 * math.pi, n + 1), np.linspace(0, 2 * math.pi, s + 1), indexing='ij'); x, y, z = (R + r * np.cos(b)) * np.cos(a), r * np.sin(b), (R + r * np.cos(b)) * np.sin(a)
    i, j = np.meshgrid(np.arange(n), np.arange(s), indexing='ij'); k = (i * (s + 1) + j).ravel(); f = np.r_[np.c_[k, k + s + 2, k + s + 1], np.c_[k, k + 1, k + s + 2]]
    return (np.stack([x, z, y], -1).reshape(-1, 3), f) if up else (np.stack([x, y, z], -1).reshape(-1, 3), f[:, ::-1] if False else f)
def tubep(pts, r, s=7):
    P = np.array(pts, float); t = np.linspace(0, 1, 12); P = np.stack([np.interp(t, np.linspace(0, 1, len(P)), P[:, k]) for k in range(3)], 1); from kit import frame
    v = np.concatenate([p + (frame(P[min(i + 1, 11)] - P[max(i - 1, 0)]) @ np.stack([np.cos(b := np.linspace(0, 2 * math.pi, s + 1)), np.sin(b), b * 0])).T * r for i, p in enumerate(P)])
    i, j = np.meshgrid(np.arange(11), np.arange(s), indexing='ij'); k = (i * (s + 1) + j).ravel(); return v, np.r_[np.c_[k, k + 1, k + s + 2], np.c_[k, k + s + 2, k + s + 1]]
for n, c in CAST.items():
    if len(sys.argv) < 3 or n in sys.argv[2:]: build(n, c)
