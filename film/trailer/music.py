"""The trailer's score, on the game's own instruments (tools/score.py).   music.py out.wav
120 beats a minute, so a bar is two seconds and every even second is a downbeat. trailer.py cuts on the same grid.
The rain theme (five falling notes) starts as a single bell, and by the end the whole orchestra is playing it."""
import sys
from pathlib import Path
import numpy as np, soundfile as sf
from scipy import signal
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / 'tools')); argv, sys.argv = sys.argv, sys.argv[:1]
import score as K
S = K.S = 48000; END = 98; TAU = 2 * np.pi; g = np.random.default_rng(56)
class Part:
    def __init__(s): s.x = np.zeros((int((END + 6) * S), 2))
    def put(s, t, y, v=1.):
        i = int(t * S)
        if i < 0: y = y[-i:]; i = 0
        y = y[:len(s.x) - i]; s.x[i:i + len(y)] += y * v
low, string, choir, metal, hits = (Part() for _ in range(5))

# ---- instruments the game does not have
def taiko(v, big=0):
    n = int(2.2 * S); y = np.zeros((n, 2)); t = np.arange(n) / S
    for k, (f, p) in enumerate(((44 - 6 * big, .5), (58, .25), (71, .78))):
        d = int(g.uniform(0, .009) * S); x = np.sin(TAU * np.cumsum(f * (1 + 1.6 * np.exp(-t * 30))) / S) * np.exp(-t * (2.6 if big else 5)) + K.bp(g.normal(size=n), 90, 1400) * np.exp(-t * 34) * .9
        y[d:] += np.tanh(x[:n - d] * 1.7)[:, None] * np.sqrt([1 - p, p])
    return y * v * .42
def snare(v): n = int(.3 * S); t = np.arange(n) / S; return ((K.bp(g.normal(size=n), 700, 7000) * np.exp(-t * 22) + np.sin(TAU * 185 * t) * np.exp(-t * 30) * .5)[:, None] * [.8, .9]) * v * .5
def braam(m, d, v):
    t = np.arange(int(d * S)) / S; y = np.zeros((len(t), 2)); e = np.minimum(1, t / .06) * np.exp(-t * 1.1 / d) * np.minimum(1, (d - t) / .8)
    for k, q in enumerate((m, m + 12, m + 12.09, m + 19, m + 24, m + 23.93)):
        s = signal.sawtooth(TAU * K.hz(q) * (1 + .002 * np.sin(TAU * 4 * t + k)) * t + k); p = k / 5; y += s[:, None] * np.sqrt([1 - p, p])
    bright = [K.lp(y[:, c], 2600) for c in (0, 1)]; dark = [K.lp(y[:, c], 420) for c in (0, 1)]; w = np.exp(-t * 2.4 / d * 2)
    return np.tanh(np.stack([b * w + a * (1 - w) for b, a in zip(bright, dark)], 1) * .5) * e[:, None] * v * .8
def riser(d, v):
    n = int(d * S); t = np.arange(n) / S; u = t / d; x = g.normal(size=n); lo = K.bp(x, 200, 900); hi = K.bp(x, 1500, 8000); tone = signal.sawtooth(TAU * np.cumsum(K.hz(50) * 2 ** (2 * u ** 2)) / S)
    return ((lo * (1 - u) + hi * u) * 1.1 + K.lp(tone, 3000) * .25)[:, None] * [.9, 1] * (u ** 2.4)[:, None] * v * .5
def drop(v): t = np.arange(int(3 * S)) / S; return (np.sin(TAU * np.cumsum(28 + 60 * np.exp(-t * 1.6)) / S) * np.exp(-t * 1.1))[:, None] * [1, 1] * v * .8
def theme(part, t, root, fn, beat, v):
    for (b, s), nx in zip(K.RAIN, [q[0] for q in K.RAIN[1:]] + [4.2]): part.put(t + b * beat, fn(root + s, (nx - b) * beat + .5, v))
bell = lambda m, d, v: K.bell(m, 4, v)
def chord(part, t, root, tones, d, v, bright=1500, att=.6): [part.put(t - .05, K.strings(root + k, d + .7, v, bright, att)) for k in tones]
m_, M_ = (0, 3, 7), (0, 4, 7)

# ---- 0 to 33: something is counting
low.put(0, K.sub(26, 33, .55))
for k in range(16): v = .14 + .024 * k; hits.put(1 + 2 * k, K.drum(v, 42)); hits.put(1.32 + 2 * k, K.drum(v * .7, 40))
for k in range(9, 58): metal.put(k / 2, K.tick(.10 + .004 * k, 2300 if k % 2 else 3100, .35 + .3 * (k % 2)))
theme(metal, 1, 62, bell, .75, .40); theme(metal, 9.5, 62, bell, .75, .46); theme(metal, 17, 62, bell, .75, .46)
for t, r, c, v in ((8, 50, m_, .22), (13, 46, M_, .28), (17, 43, m_, .30), (21, 46, M_, .36), (24, 45, (0, 5, 7, 12), .48)): chord(string, t, r, c, 4.4, v, 1100 + 1800 * v, 1.6)
string.put(13, K.strings(86, 14.5, .17, 4200, 9)); string.put(21, K.strings(87, 6.6, .20, 4600, 5)); hits.put(24, riser(3.6, .45)); string.put(29.6, K.strings(81, 3.6, .22, 3000, 1)); metal.put(30, K.bell(74, 4, .3)); metal.put(31.9, K.bell(65, 5, .4))

# ---- 34 to 58: somebody aimed them
hits.put(34, taiko(1.5, 1)); low.put(34, braam(26, 4.5, .9)); low.put(34, K.sub(26, 16, .6)); hits.put(38, taiko(1.2, 1)); low.put(38, braam(22, 2.4, .6))
for k in range(1, 6): hits.put(34 + k, taiko(.4 + .08 * k))
hits.put(40, taiko(1.5, 1)); low.put(40, braam(26, 4, .9)); hits.put(38.6, riser(1.4, .4))
BARS = [(40, 38, m_), (42, 34, M_), (44, 41, M_), (46, 36, M_), (48, 34, M_), (49, 33, M_)]
def ostinato(t, r, c, bars, v, div, up=12):
    seq = (0, 0, c[1], 0, c[2], 0, c[1], 0) if div == 4 else (0, 12, c[1], 12, c[2], 12, c[1] + 12, c[2])
    for k in range(int(bars * 2 * div)): string.put(t + k / div, K.strings(r + up + seq[k % 8], 1 / div + .05, v * (1.25 if k % 4 == 0 else .85), 3000, .012))
for n, (t, r, c) in enumerate(BARS):
    d = (BARS[n + 1][0] if n + 1 < len(BARS) else 50) - t; ostinato(t, r, c, d / 2, .55 + .06 * n, 4); chord(string, t, r + 24, c, d, .30 + .03 * n, 1900, .25)
    for k in range(int(d * 2)): hits.put(t + k / 2, taiko((.95, .3, .5, .42)[k % 4] * (.75 + .06 * n)))
theme(choir, 42, 62, lambda m, d, v: K.voices(m, d, v, 'o'), .9, .42)
hits.put(48.6, riser(1.4, .5)); hits.put(50, taiko(1.2, 1))
low.put(50, K.sub(29, 8, .6)); chord(string, 50, 53, (0, 7, 16), 4, .42, 2100, .8); chord(string, 54, 50, (0, 7, 15), 2, .44, 2200, .5); chord(string, 56, 45, (0, 7, 12, 16), 2, .52, 2700, .4); choir.put(50, K.voices(65, 4.6, .3, 'u')); choir.put(54, K.voices(69, 4.2, .34, 'o')); theme(metal, 50.5, 65, bell, .8, .34)
for k in range(16): hits.put(50 + k / 2, K.drum(.22 + .02 * k, 50))
hits.put(55.4, riser(2.6, .9)); [hits.put(56 + k / 8, snare(.10 + .035 * k)) for k in range(16)]

# ---- 58 to 82: it climbs, and never comes back down
CLIMB = [(38, m_), (34, M_), (41, M_), (36, M_), (43, m_), (34, M_), (38, m_), (45, M_), (41, m_), (37, M_), (39, M_), (36, M_)]
for n, (r, c) in enumerate(CLIMB):
    t = 58 + 2 * n; f = .62 + .034 * n; hits.put(t, taiko(1.25 * f + .3, 1)); low.put(t, K.sub(r - 12, 2.2, .75)); ostinato(t, r, c, 1, .62 * f + .2, 8 if n > 3 else 4)
    chord(string, t, r + 24, c, 2, .62 * f, 2600 + 160 * n, .12); chord(string, t, r + 36, c[:2], 2, .40 * f, 3400, .12)
    for k in range(8 if n < 4 else 16): q = k / (4 if n < 4 else 8); p = (1, .3, .45, .3, .8, .3, .5, .6)[k % 8] if n < 4 else (1, .22, .4, .55, .3, .22, .8, .3)[k % 8]; hits.put(t + q, taiko(p * f * .95))
    hits.put(t + 1, snare(.55 * f)); n >= 8 and [hits.put(t + k / 8, snare(.12 + .02 * (n - 8) + .012 * k)) for k in range(16)]
    if n % 2 == 0: low.put(t, braam(r - 12 if r > 37 else r, 2.2, .55 * f + .1))
    if n > 3: [choir.put(t, K.voices(r + 24 + k, 2.5, .50 * f, 'a')) for k in c]
    if n > 7: [low.put(t, K.organ(r + 12 + k, 2.1, .55 * f, 1.)) for k in c]
brass = lambda m, d, v: (braam(m - 12, d, v) + K.strings(m + 12, d, v, 3800, .05))
theme(choir, 58, 62, brass, 1.7, .42); theme(choir, 66, 62, brass, 1.7, .52); theme(choir, 74, 65, brass, 1.6, .66); theme(choir, 74, 77, lambda m, d, v: K.voices(m, d, v, 'a'), 1.6, .7)
hits.put(76.5, riser(5.5, 1.3))
CUT = 82

# ---- 84 to the end: the title
for t, r, c, v in ((84, 46, M_, .5), (86, 48, M_, .66)): chord(string, t, r, c, 2, v, 2600, .6); chord(string, t, r + 12, c, 2, v * .8, 3200, .6); [choir.put(t, K.voices(r + 12 + k, 2.4, v, 'a')) for k in c]; low.put(t, K.sub(r - 24, 2.3, .7)); hits.put(t, taiko(1., 1))
[hits.put(86 + k / 8, snare(.08 + .035 * k)) for k in range(16)]; [hits.put(86 + k / 4, taiko(.3 + .08 * k)) for k in range(8)]; hits.put(84, riser(4, 1.2))
hits.put(88, taiko(2.2, 1)); hits.put(88.02, taiko(1.6, 1)); hits.put(88, drop(.9)); low.put(88, braam(26, 6, 1.1)); low.put(88, K.sub(26, 9.5, .8)); chord(string, 88, 50, (0, 7, 12, 16), 7, .62, 2800, .1); chord(string, 88, 62, (0, 7, 16), 7, .5, 3200, .1); [choir.put(88, K.voices(62 + k, 7, .62, 'a')) for k in (0, 7, 12, 16)]; [low.put(88, K.organ(38 + k, 6, .6, .8)) for k in (0, 7, 12)]
theme(metal, 89, 74, bell, .8, .75); theme(metal, 89, 62, bell, .8, .5); hits.put(92, taiko(.7, 1))

def wet(x, secs, w, hi=5200): return K.hall(x, secs, w, False, hi)
if __name__ == '__main__':
    x = wet(string.x * 1.0, 2.6, .34) * .85 + wet(choir.x, 3.6, .55) * .8 + wet(metal.x, 4.2, .7) + low.x * .62 + wet(hits.x, 2.2, .22, 3000) * .95
    n = np.arange(len(x)) / S; gate = np.where(n < CUT, 1., 0.); k = (n >= CUT) & (n < CUT + .5); gate[k] = np.exp(-(n[k] - CUT) * 14); gate[n >= 84] = 1.      # the stop: everything, then nothing
    y = x * gate[:, None]; q = drop(.75); i = int(CUT * S); y[i:i + len(q)] += q * np.minimum(1, np.maximum(0, (2 - np.arange(len(q)) / S) / .3))[:, None]
    for t in (82.9, 83.24): b = K.drum(.6, 42); i = int(t * S); y[i:i + len(b)] += b
    loud = np.interp(n, [0, 9, 27, 33, 34, 50, 57, 58, 74, 82, 84, 88, 90, 98], [.8, .9, 1.1, .8, 1, 1.12, .95, 1.1, 1.22, 1.35, 1.1, 1.35, 1.1, .9]); y = K.bp(y[:, 0], 24, 18000, 1)[:, None] * [1, 0] + K.bp(y[:, 1], 24, 18000, 1)[:, None] * [0, 1]
    y = y * loud[:, None]; r = np.sqrt(np.mean(y[58 * S:82 * S] ** 2)); y = np.tanh(y * .26 / r * 1.0) * .92; y *= np.clip((END - n) / 3.5, 0, 1)[:, None]
    sf.write(argv[1], y[:END * S].astype('f4'), S); print(' '.join(f'{t}:{20 * np.log10(np.sqrt(np.mean(y[t * S:(t + 4) * S] ** 2)) + 1e-6):.0f}' for t in range(0, 96, 4)))
