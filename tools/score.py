"""Compose and render the score and every sound effect. python tools/score.py PIANO_DIR [name ...]
Each cue is two synchronised loops: `bed` always plays, `drive` rises with danger or effort.
The rain motif (5 falling notes, uneven like drops) hides in every cue until chapter 11 explains it."""
import re, sys
from multiprocessing import Pool
from pathlib import Path
import numpy as np, soundfile as sf
from scipy import signal
A = Path(__file__).resolve().parents[1] / 'app/src/main/assets'; S = 32000; TAU = 2 * np.pi; PIANO = Path(sys.argv[1]) if len(sys.argv) > 1 else None
hz = lambda m: 440 * 2 ** ((m - 69) / 12); sec = lambda d: np.arange(int(d * S)) / S
NOTE = dict(C=0, D=2, E=4, F=5, G=7, A=9, B=11); _p = {}
def bp(x, lo, hi, o=2): return signal.sosfilt(signal.butter(o, [lo, min(hi, S * .49)], 'bandpass', fs=S, output='sos'), x)
def lp(x, f, o=2): return signal.sosfilt(signal.butter(o, f, fs=S, output='sos'), x)
def piano(m, d, v=.6):
    global _p
    if 'files' not in _p:
        _p['files'] = {}
        for f in PIANO.glob('*v7.flac'):
            q = re.match(r'([A-G])(#?)(\d)v7', f.name)
            if q: _p['files'][12 * (int(q[3]) + 1) + NOTE[q[1]] + (q[2] == '#')] = f
    b = min(_p['files'], key=lambda k: abs(k - m))
    if b not in _p: x, r = sf.read(_p['files'][b], dtype='float32', frames=48000 * 9); _p[b] = (x if x.ndim == 2 else np.c_[x, x], r)
    x, r = _p[b]; step = r / S * 2 ** ((m - b) / 12); n = min(int(d * S), int(len(x) / step) - 2); i = np.arange(n) * step; k = i.astype(int); a = (i - k)[:, None]; y = x[k] * (1 - a) + x[k + 1] * a
    e = np.minimum(1, (n - np.arange(n)) / (S * .5))[:, None]; y = np.stack([lp(y[:, c], 900 + 5200 * v, 1) for c in (0, 1)], 1); return y * e * v * 2.6
def organ(m, d, v=.5, bright=.5):
    t = sec(d); f = hz(m); e = np.minimum(1, t / .16) * np.minimum(1, (d - t) / .4); y = np.zeros((len(t), 2))
    for k, a in ((.5, .5), (1, 1), (2, .62), (3, .22 * bright), (4, .42 * bright), (6, .13 * bright), (8, .22 * bright)):
        for c in (0, 1): y[:, c] += a * np.sin(TAU * f * k * (1 + (c - .5) * .0011 * (k % 3 + 1)) * t + k * c)
    ch = bp(np.random.default_rng(int(m)).normal(size=len(t)), f * 1.9, f * 4.1) * np.exp(-t * 9) * .4
    return (y + ch[:, None]) * e[:, None] * v * .16
def strings(m, d, v=.5, bright=1500, att=1.1):
    t = sec(d); f = hz(m); g = np.random.default_rng(int(m * 7 + d)); y = np.zeros((len(t), 2)); e = np.minimum(1, t / att) ** 1.4 * np.minimum(1, (d - t) / min(1.6, d / 3))
    for k in range(7):
        w = 1 + g.normal() * .0028 + .0032 * np.sin(TAU * g.uniform(4.4, 5.9) * t + g.uniform(0, 6)) * np.minimum(1, t / 1.5); ph = np.cumsum(f * w) / S + g.uniform(); s = 2 * (ph % 1) - 1; p = g.uniform(.12, .88); y += s[:, None] * np.sqrt([1 - p, p])
    n = bp(g.normal(size=len(t)), 1800, 6500)[:, None] * .05; y = np.stack([lp(y[:, c], bright * (1 + .3 * v), 2) for c in (0, 1)], 1); return (y * .075 + n * .1) * e[:, None] * v
def voices(m, d, v=.5, vowel='a'):
    t = sec(d); f = hz(m); g = np.random.default_rng(int(m * 3)); F = dict(a=((700, 1), (1150, .6), (2700, .25)), o=((430, 1), (800, .45), (2600, .12)), u=((320, 1), (690, .2), (2400, .06)))[vowel]; y = np.zeros((len(t), 2)); e = np.sin(np.pi * np.clip(t / d, 0, 1)) ** .6
    for k in range(6):
        ph = np.cumsum(f * (1 + g.normal() * .003 + .006 * np.sin(TAU * g.uniform(4.6, 5.8) * t + g.uniform(0, 6)))) / S; src = signal.sawtooth(TAU * ph) + .12 * g.normal(size=len(t)); p = k / 5
        s = sum(a * bp(src, fc * .9, fc * 1.11) for fc, a in F); y += s[:, None] * np.sqrt([1 - p, p])
    return y * e[:, None] * v * .30
def bell(m, d=4, v=.4):
    t = sec(d); f = hz(m); y = sum(a * np.sin(TAU * f * r * t) * np.exp(-t * q) for r, a, q in ((1, 1, 1.1), (2.76, .5, 2.2), (5.4, .25, 4.2), (.5, .3, .8), (8.9, .1, 8))); p = (m % 7) / 7; return y[:, None] * np.sqrt([1 - p, p]) * v * .35
def sub(m, d, v=.6): t = sec(d); return (np.sin(TAU * hz(m) * t + .6 * np.sin(TAU * hz(m) * .5 * t)) * np.minimum(1, t / .8) * np.minimum(1, (d - t) / .8))[:, None] * [1, 1] * v * .42
def drum(v=1., f=52, d=1.4): t = sec(d); x = np.sin(TAU * np.cumsum(f * (1 + 1.9 * np.exp(-t * 26))) / S) * np.exp(-t * 4.2) + lp(np.random.default_rng(1).normal(size=len(t)), 700) * np.exp(-t * 22) * .8; return np.tanh(x * 1.4)[:, None] * [1, 1] * v * .7
def tick(v=.5, f=2600, p=.5): t = sec(.09); x = bp(np.random.default_rng(int(f)).normal(size=len(t)), f * .8, f * 1.3) * np.exp(-t * 90); return x[:, None] * np.sqrt([1 - p, p]) * v * 1.4
def anvil(v=.5, f=310): t = sec(1.8); x = sum(np.sin(TAU * f * r * t + r) * np.exp(-t * (3 + r)) for r in (1, 1.47, 2.09, 2.56, 3.9)); return x[:, None] * [.8, 1] * v * .16
def pluck(m, d=1.6, v=.4, p=.5):
    n = int(S / hz(m)); b = np.random.default_rng(int(m)).uniform(-1, 1, n); b = lp(b, 4200, 1); N = int(d * S); y = np.zeros(N); y[:n] = b; a = np.zeros(n + 2); a[0] = 1; a[n] = -.4985; a[n + 1] = -.4985; y = signal.lfilter([1], a, y); return (y * np.minimum(1, (N - np.arange(N)) / 3000))[:, None] * np.sqrt([1 - p, p]) * v
class Loop:
    def __init__(s, d): s.d = d; s.x = np.zeros((int(d * S), 2))
    def put(s, t, y, g=1.):
        i = int((t % s.d) * S); n = len(s.x)
        while len(y): k = min(n - i, len(y)); s.x[i:i + k] += y[:k] * g; y = y[k:]; i = 0
def hall(x, secs, wet, loop=True, hi=5200):
    n = int(secs * S); g = np.random.default_rng(9); t = np.arange(n) / S; o = x.copy()
    for c in (0, 1):
        ir = lp(g.normal(size=n), hi) * np.exp(-t * 6.9 / secs) * np.minimum(1, t / .03); ir /= np.linalg.norm(ir); w = signal.fftconvolve(x[:, c], ir); o[:, c] += wet * w[:len(x)]
        if loop: o[:min(len(x), len(w) - len(x)), c] += wet * w[len(x):][:len(x)]
    return o
RAIN = ((0, 12), (.62, 10), (1.05, 7), (2.1, 5), (2.42, 3))          # the motif: beats, semitones over the root
def motif(L, t, root, fn, beat=.75, v=.5): [L.put(t + b * beat, fn(root + s, v * (.8 + .3 * (i % 2 == 0)))) for i, (b, s) in enumerate(RAIN)]
def cue(name):
    P = lambda m, v=.5: piano(m, 6, v); m_, M_ = [0, 3, 7], [0, 4, 7]
    C = dict(  # bar seconds, [(root, chord)], wet
     deep=(8, [(38, m_), (34, M_), (41, M_), (36, [0, 7, 14])], .7), rise=(4, [(38, m_), (34, M_), (41, M_), (36, M_), (38, m_), (43, m_), (34, M_), (45, [0, 5, 7])], .5),
     dread=(9, [(38, [0, 1, 7]), (37, [0, 6, 13]), (38, [0, 3, 6]), (36, [0, 1, 8])], .8), industry=(6, [(43, [0, 7, 10]), (41, [0, 7, 14]), (46, M_), (41, [0, 5, 7])], .45),
     awe=(8, [(34, [0, 7, 16]), (41, [0, 7, 16]), (38, [0, 7, 15]), (36, [0, 7, 17])], .8), machine=(6, [(40, [0, 7, 12]), (40, [0, 6, 12]), (43, [0, 7, 11]), (38, [0, 7, 14])], .5),
     bazaar=(5, [(45, [0, 7, 13]), (45, [0, 7, 16]), (46, M_), (43, m_)], .4), choir=(9, [(41, [0, 7, 14, 16]), (38, [0, 7, 15]), (46, [0, 4, 11]), (36, [0, 7, 14])], 1.), harbor=(8, [(43, [0, 7, 11, 14]), (40, [0, 7, 15]), (48, M_), (38, [0, 5, 7])], .6),
     clockwork=(6, [(37, m_), (45, M_), (42, m_), (44, [0, 4, 10])], .45), danger=(4, [(38, m_), (38, [0, 3, 8]), (39, M_), (37, [0, 4, 10]), (38, m_), (43, m_), (39, M_), (45, [0, 4, 10])], .4),
     organ=(8, [(38, m_), (34, M_), (43, m_), (45, [0, 5, 7]), (38, m_), (41, M_), (36, M_), (45, M_)], 1.), vast=(10, [(29, [0, 7, 12, 19]), (34, [0, 7, 12, 16]), (31, [0, 7, 12, 15]), (36, [0, 7, 14, 19])], 1.1),
     rain=(8, [(38, [0, 7, 16]), (35, [0, 8, 12]), (43, [0, 7, 11]), (45, [0, 5, 7])], .6), theme=(7, [(38, M_), (47, m_), (43, M_), (45, M_), (42, m_), (43, M_), (40, m_), (45, [0, 5, 7])], .7))
    bar, ch, wet = C[name]; n = max(1, round(48 / (bar * len(ch)))); D = bar * len(ch) * n; B, R = Loop(D), Loop(D); g = np.random.default_rng(len(name)); T = [(i * bar, *ch[i % len(ch)]) for i in range(len(ch) * n)]
    for i, (t, r, c) in enumerate(T):
        up = [r + 12 + k for k in c]
        if name in ('deep', 'awe', 'harbor', 'rain', 'theme', 'dread'):
            B.put(t - .5, sub(r, bar + 1.2, .5)); [B.put(t - .6 + k * .1, strings(q, bar + 2, .42 if name != 'dread' else .34, 1100 if name != 'theme' else 2300)) for k, q in enumerate(up)]
        if name == 'deep':
            if i % 2 == 0: motif(B, t + 1, r + 24, P, 1.1, .34)
            [R.put(t + k * bar / 4, drum(.5 if k else .8, 44)) for k in range(4)]; R.put(t, strings(r + 24 + c[1], bar + 1, .4, 2400))
        elif name == 'rise':
            [B.put(t, strings(q, bar + 1, .5, 1900, .5)) for q in up]; B.put(t, sub(r, bar + .3, .6)); [B.put(t + k * bar / 8, piano(up[k % len(c)] + 12 * (k % 3 == 2), 2, .34)) for k in range(8)]
            [R.put(t + k * bar / 8, drum(1. if k % 4 == 0 else .45, 50 + 8 * (k % 3))) for k in range(8)]; [R.put(t, organ(q + 12, bar + .3, .5)) for q in up]; R.put(t, strings(up[-1] + 12 + (2 if i % 2 else 0), bar + .5, .6, 3000, .3))
        elif name == 'dread':
            [B.put(t + k * 11 / 4, tick(.35, 1500 + 200 * k, k / 4)) for k in range(int(bar / 2.75))]; R.put(t, strings(r + 37, bar + 1, .35, 3500, 3)); [R.put(t + k * bar / 6, drum(.7 if k in (0, 1) else .0, 40)) for k in range(2)]
            if i % 4 == 1: motif(B, t + 2, r + 25, P, 1.5, .24)
        elif name == 'industry':
            B.put(t, sub(r - 12, bar + .5, .5)); [B.put(t, strings(q, bar + 1, .4, 1500)) for q in up]; [B.put(t + k * bar / 6, anvil(.42 if k % 3 else .8, 230 + 60 * (k % 2))) for k in range(6)]; [R.put(t + k * bar / 12, pluck(r + (0, 12, 7, 12, 10, 12)[k % 6] + 12, 1, .5, .3 + .4 * (k % 2))) for k in range(12)]; [R.put(t + k * bar / 3, drum(.8, 55)) for k in range(3)]
            if i % 4 == 2: motif(B, t, r + 24, P, .7, .3)
        elif name == 'awe':
            [B.put(t - .5, voices(q + 12, bar + 2, .5, 'o')) for q in up[:2]]; B.put(t + 1, bell(up[-1] + 24, 6, .25)); R.put(t, organ(r + 12, bar + .5, .6)); R.put(t, strings(up[-1] + 12, bar + 1, .5, 2600))
            if i % 2: motif(B, t + 2, r + 24, P, 1.2, .32)
        elif name == 'machine':
            B.put(t, sub(r - 12, bar + .5, .5)); [B.put(t + k * bar / 16, tick(.3 if k % 4 else .6, 1800 + 700 * ((k * 5) % 4), (k * 3 % 7) / 7)) for k in range(16)]; [B.put(t, organ(q, bar + .2, .28, .15)) for q in up]; [R.put(t + k * bar / 12, pluck(up[k % len(up)] + 12, .8, .42, (k % 5) / 5)) for k in range(12)]; [R.put(t + k * bar / 4, drum(.6, 60)) for k in range(4)]
            if i % 4 == 3: motif(B, t, r + 36, lambda m, v: bell(m, 3, v), .8, .4)
        elif name == 'bazaar':
            sc = [0, 1, 4, 5, 7, 8, 11, 12]; B.put(t, sub(r - 12, bar + .3, .42)); [B.put(t + k * bar / 8, drum(.55 if k in (0, 3, 6) else .22, 78 + 40 * (k % 2), .5)) for k in range(8)]; [B.put(t + k * bar / 16 + g.normal() * .012, pluck(r + 12 + sc[(k * 3 + i * 2) % 8], 1.4, .46 if k % 4 else .7, g.uniform(.2, .8))) for k in range(16) if g.random() < .72]; [B.put(t, strings(q, bar + 1, .25, 1400)) for q in up]
            [R.put(t + k * bar / 16, tick(.5, 4200, .3 + .4 * (k % 2))) for k in range(16)]; R.put(t, voices(up[1] + 12, bar + .5, .4)); 
            if i % 4 == 0: motif(B, t, r + 24, lambda m, v: pluck(m, 2, v * 1.6), .6, .5)
        elif name == 'choir':
            [B.put(t - 1 + k * .3, voices(q + 12, bar + 3, .55, 'aou'[k % 3])) for k, q in enumerate(up)]; B.put(t, sub(r, bar + 1, .5)); R.put(t, strings(up[-1] + 12, bar + 2, .5, 2400, 2)); R.put(t + bar / 2, voices(up[1] + 24, bar * .7, .3, 'a')); motif(B, t + 3, r + 24, lambda m, v: voices(m, 1.6, v, 'u'), 1.3, .4) if i % 2 else None
        elif name in ('harbor', 'rain'):
            [B.put(t + k * bar / 8 + g.normal() * .02, piano(up[(k * 2) % len(up)] + 12 * (k % 4 > 1), 4, .30 + .08 * (k == 0))) for k in range(8) if name == 'harbor' or k % 2 == 0]; motif(B, t + .2, r + 24, P, 1.0 if name == 'harbor' else .95, .36 if name == 'harbor' else .55); R.put(t, strings(up[-1] + 12, bar + 1, .5, 2500))
        elif name == 'clockwork':
            [B.put(t + k * bar / 12, tick(.7 if k % 2 == 0 else .4, 2300 if k % 2 == 0 else 3100, .5)) for k in range(12)]; [B.put(t + k * bar / 6, bell(up[k % len(up)] + 24, 2.2, .32)) for k in range(6)]; [B.put(t, strings(q, bar + 1, .3, 1300)) for q in up]; B.put(t, sub(r - 12, bar, .4)); [R.put(t + k * bar / 24, piano(up[(k * 2) % len(up)] + 24, 1, .28)) for k in range(24)]; [R.put(t + k * bar / 4, drum(.6, 56)) for k in range(4)]
        elif name == 'danger':
            B.put(t, sub(r - 12, bar + .2, .7)); [B.put(t, strings(q, bar + .8, .5, 1700, .3)) for q in up]; [B.put(t + k * bar / 8, strings(r + (0, 0, 3, 0, 5, 0, 3, 1)[k], bar / 7, .8, 2600, .03)) for k in range(8)]; [R.put(t + k * bar / 16, drum((1, .3, .3, .6)[k % 4], (48, 70, 62, 54)[k % 4], .7)) for k in range(16)]; [R.put(t, organ(q, bar + .1, .5, .8)) for q in up]
        elif name == 'organ':
            [B.put(t, organ(q, bar + .35, .52, .3)) for q in up]; B.put(t, organ(r, bar + .35, .7, .1)); [B.put(t + k * bar / 8, organ(up[(0, 1, 2, 1, 2, 1, 0, 1)[k] % len(up)] + 12, bar / 7.4, .34, .5)) for k in range(8)]; [R.put(t, organ(q + 12, bar + .3, .6, 1.)) for q in up]; R.put(t, sub(r - 12, bar + .5, .8)); R.put(t, strings(up[-1] + 12, bar + 1, .7, 3200)); R.put(t, drum(1, 38, 2.4))
        elif name == 'vast':
            [B.put(t - 1, organ(q, bar + 2, .4, .12)) for q in (r + k for k in c)]; [B.put(t - 1, voices(q + 24, bar + 3, .42, 'u')) for q in (r + c[1], r + c[2])]; B.put(t, sub(r, bar + 1, .7)); R.put(t, voices(r + 36 + c[-1] - 12, bar + 1, .5, 'a')); R.put(t, strings(r + 24 + c[-1], bar + 2, .5, 2200, 3))
        if name == 'theme':
            motif(B, t + .1, r + 24, P, .85, .62); [B.put(t + k * bar / 8, piano(up[(k * 2) % 3] , 3, .30)) for k in range(8)]; [R.put(t - .3, voices(q + 12, bar + 1.5, .5, 'a')) for q in up]; R.put(t, strings(up[-1] + 24, bar + 1, .6, 3600, .8)); R.put(t, organ(r + 12, bar + .3, .55, .5)); R.put(t, drum(.8, 46, 2))
    for tag, L, lvl in (('bed', B, .10), ('drive', R, .085)):
        x = hall(L.x, 3.4 if wet > .6 else 2.2, wet * .55); x = x - x.mean(0); x = np.tanh(x * lvl / (np.sqrt(np.mean(x * x)) + 1e-6)) * .92; sf.write(A / f'music/{name}_{tag}.ogg', x.astype('f4'), S, format='OGG', subtype='VORBIS')
    print('score', name, round(D), 's', flush=True)
# ---- sound effects: every one belongs to a machine or a place
def N(d, seed=1): return np.random.default_rng(seed).normal(size=int(d * S))
def env(t, a, r): return np.minimum(1, t / a) * np.exp(-t * r)
def loopify(x, f=.5): k = int(f * S); a = np.linspace(0, 1, k); y = x[:-k].copy(); y[:k] = y[:k] * np.sqrt(a) + x[-k:] * np.sqrt(1 - a); return y
def fx():
    F = {}; t = sec(.12); F['tick'] = np.sin(TAU * 1900 * t) * np.exp(-t * 70) * .5; t = sec(.4); F['yes'] = (np.sin(TAU * 660 * t) + .6 * np.sin(TAU * 990 * t)) * env(t, .004, 12); F['no'] = np.sin(TAU * 196 * t + np.sin(TAU * 98 * t)) * env(t, .01, 9); F['back'] = np.sin(TAU * np.cumsum(700 - 900 * t) / S) * env(t, .004, 14)
    t = sec(.8); F['scan'] = sum(np.sin(TAU * np.cumsum(420 * k + 900 * k * t) / S) / k for k in (1, 2, 3)) * np.sin(np.pi * t / .8) * .4
    t = sec(1.6); F['lock'] = sum(np.sin(TAU * hz(m) * t) * env(np.maximum(0, t - i * .07), .005, 4) * (t > i * .07) for i, m in enumerate((74, 81, 86))); F['trace'] = sum(np.sin(TAU * hz(m) * t) * env(np.maximum(0, t - i * .16), .01, 3) * (t > i * .16) for i, m in enumerate((86, 84, 81, 79, 77))) * .7
    t = sec(1.4); F['latch'] = (bp(N(1.4), 90, 900) * np.exp(-t * 16) * 2 + np.sin(TAU * 64 * t) * np.exp(-t * 7) * 1.4 + sum(np.sin(TAU * f * t) * np.exp(-t * 9) for f in (311, 467, 733)) * .3 + np.roll(bp(N(1.4, 2), 500, 3000) * np.exp(-t * 40), int(.12 * S)) * 1.3); F['hit'] = np.tanh((lp(N(1.4, 3), 500) * np.exp(-t * 7) * 2 + np.sin(TAU * 48 * t) * np.exp(-t * 5)) * 2); F['ice'] = bp(N(1.4, 4), 1400, 8000) * np.exp(-t * 11) * (1 + 2 * (N(1.4, 5) > 2.4)) + np.sin(TAU * 90 * t) * np.exp(-t * 9)
    t = sec(2.6); F['boom'] = np.tanh((lp(N(2.6, 6), 160) * 3 + np.sin(TAU * 34 * t)) * np.exp(-t * 1.9) * 2); F['push'] = bp(N(2.6, 7), 60, 420) * np.sin(np.pi * t / 2.6) ** 2 * 2; F['jump'] = bp(N(2.6, 8), 200, 2400) * (t / 2.6) ** 3 * 2 + np.sin(TAU * np.cumsum(60 + 700 * (t / 2.6) ** 3) / S) * (t / 2.6) ** 2
    t = sec(1.2); F['alarm'] = np.sin(TAU * np.where((t * 2.5) % 1 < .5, 620, 480) * t) * .35 * (1 - t / 1.2) ** .3; F['drip'] = np.sin(TAU * np.cumsum(900 + 1700 * np.minimum(t * 9, 1) ** 2) / S) * np.exp(-t * 17) * .7; F['pulse'] = np.tanh(np.sin(TAU * np.cumsum(1500 * np.exp(-t * 9) + 90) / S) * np.exp(-t * 8) * 2); F['heart'] = sum(np.sin(TAU * 50 * np.maximum(0, t - o)) * np.exp(-np.maximum(0, t - o) * 17) * (t > o) * a for o, a in ((0, 1), (.26, .7)))
    t = sec(8.4); T0 = 4.8; u = np.clip(t / T0, 0, 1); w = np.maximum(0, t - T0); after = t >= T0; sweep = np.sin(TAU * np.cumsum(38 + 190 * u ** 3) / S) + .5 * np.sin(TAU * np.cumsum(57.3 + 287 * u ** 3) / S)
    F['rend'] = np.where(after, 0, (sweep * .5 + bp(N(8.4, 21), 300, 5200) * u * 1.1) * u ** 2.2) + after * (lp(N(8.4, 22), 150) * 7 * np.exp(-w * 1.3) + bp(N(8.4, 23), 700, 7000) * np.exp(-w * 9) * 2.2 + np.sin(TAU * 31 * w) * np.exp(-w * .9) * 1.6 + sum(np.sin(TAU * f * w + f) * np.exp(-w * .8) for f in (98, 147, 220.5, 294)) * .22 * np.minimum(1, w / .5))
    if ONLY: F = {k: F[k] for k in ONLY}
    L = {}; d = 9; t = sec(d); hum = lambda f, n=6: sum(np.sin(TAU * f * k * t + k) / k ** 1.3 for k in range(1, n))
    L['ship'] = hum(56) * .35 + lp(N(d), 340) * .9 + bp(N(d, 2), 1200, 2600) * .05; L['mine'] = lp(N(d, 3), 180) * 1.3 + hum(41, 3) * .3; L['hall'] = bp(N(d, 4), 180, 900) * (.7 + .3 * np.sin(TAU * t / 3)) + bp(N(d, 5), 900, 2400) * .25 * (1 + np.sin(TAU * 2.3 * t) * np.sin(TAU * .7 * t)); L['machine'] = hum(82, 9) * .22 * (1 + .5 * np.sin(TAU * 4 * t)) + lp(N(d, 6), 500) * .4
    L['port'] = sum(bp(N(d, 10 + k), f, f * 1.7) * (1 + np.sin(TAU * r * t + k)) * .35 for k, (f, r) in enumerate(((210, .9), (420, 1.7), (800, 2.9), (1500, 3.7)))); L['cold'] = lp(N(d, 7), 260) + hum(49, 4) * .3 + np.sin(TAU * 1180 * t) * .012; L['wind'] = bp(N(d, 8), 160, 700) * (1 + .7 * np.sin(TAU * t / 4.5)); L['hole'] = lp(N(d, 9), 70, 3) * 5 + hum(27.5, 4) * .5; L['pulsar'] = np.tanh(3 * np.maximum(0, np.sin(TAU * 30 * t)) ** 6 * (np.sin(TAU * 118 * t) + .5 * lp(N(d, 11), 900))) * .7
    surf = sum(np.maximum(0, np.sin(TAU * t / p + o)) ** 3 * a for p, o, a in ((4.5, 0, 1), (3, 2, .5))); L['surf'] = bp(N(d, 12), 220, 3800) * (.12 + surf); r = N(d, 13); drops = np.zeros(len(t)); g = np.random.default_rng(14)
    for _ in range(620): i = g.integers(0, len(t) - 900); q = np.arange(900) / S; drops[i:i + 900] += np.sin(TAU * g.uniform(700, 3400) * q) * np.exp(-q * g.uniform(90, 260)) * g.uniform(.1, 1) ** 2
    L['rain'] = bp(r, 900, 9000) * .22 + bp(N(d, 15), 200, 800) * .14 + drops * .55; L['thrust'] = np.tanh(lp(N(d, 16), 240, 3) * 5 + hum(38, 5) * .4) ; L['beam'] = (signal.sawtooth(TAU * 110 * t) * .3 + np.sin(TAU * 440 * t) * .3) * (1 + .3 * np.sin(TAU * 11 * t)); L['rail'] = bp(N(d, 17), 120, 1700) * (1 + .5 * np.sin(TAU * t * 2 / 3)) + hum(73, 8) * .4; L['tone'] = np.sin(TAU * 440 * t); L['static'] = bp(N(d, 18), 500, 5200)
    for k, x in F.items(): sf.write(A / f'fx/{k}.ogg', (np.tanh(x / (np.abs(x).max() + 1e-9) * 1.1) * .62).astype('f4'), S, format='OGG', subtype='VORBIS')
    for k, x in ({}).items() if ONLY else L.items():
        if k != 'tone': x = loopify(x)
        else: x = x[:S * 4]
        sf.write(A / f'fx/{k}_loop.ogg', (np.tanh(x * .16 / np.sqrt(np.mean(x * x))) * .9).astype('f4'), S, format='OGG', subtype='VORBIS')
    print('effects', len(F) + len(L), flush=True)
CUES = 'deep rise dread industry awe machine bazaar choir harbor clockwork danger organ vast rain theme'.split()
ONLY = [n[3:] for n in sys.argv[2:] if n.startswith('fx:')]   # fx:NAME makes that one effect
def job(n): fx() if n.startswith('fx') else cue(n)
if __name__ == '__main__':
    want = sys.argv[2:] or ['fx'] + CUES
    with Pool(3) as p: p.map(job, want, chunksize=1)
