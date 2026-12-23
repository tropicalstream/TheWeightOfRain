"""Check every sound: decodes, is not silent, does not clip, voices sit at one level, loops join.  listen.py"""
import subprocess, sys, re
import numpy as np
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
A = Path(__file__).parent.parent / 'app/src/main/assets'
def look(p):
    r = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(p), '-f', 'f32le', '-ac', '2', '-ar', '24000', '-'], capture_output=True)
    x = np.frombuffer(r.stdout, np.float32).reshape(-1, 2)
    if r.stderr or not len(x): return p, None
    a = np.abs(x).max(1); loud = a > .02; rms = float(np.sqrt((x[loud] ** 2).mean())) if loud.any() else 0.
    return p, dict(secs=len(x) / 24000, peak=float(a.max()), db=20 * np.log10(max(rms, 1e-6)), lead=float(np.argmax(loud)) / 24000 if loud.any() else 99, seam=float(np.abs(x[0] - x[-1]).max() / (np.percentile(np.abs(np.diff(x, axis=0)), 99.5) + 1e-4)), clip=int((a > .999).sum()))
with ThreadPoolExecutor(6) as ex: R = list(ex.map(look, sorted(p for d in ('voice', 'music', 'fx') for p in (A / d).glob('*.ogg'))))
bad = []
for d in ('voice', 'music', 'fx'):
    q = [(p, r) for p, r in R if p.parent.name == d]; g = [r for _, r in q if r]; db = np.array([r['db'] for r in g])
    print(f"{d}: {len(q)} files, {sum(r['secs'] for r in g) / 60:.1f} minutes, level {db.mean():.1f} dB (spread {db.std():.1f}), loudest peak {max(r['peak'] for r in g):.2f}")
    for p, r in q:
        if r is None: bad.append(f'{p.name} does not decode'); continue
        if r['peak'] < .03: bad.append(f'{p.name} is nearly silent ({r["peak"]:.3f})')
        if r['clip'] > 20: bad.append(f'{p.name} clips {r["clip"]} samples')
        if d == 'voice' and (abs(r['db'] - db.mean()) > 6 or r['lead'] > .6): bad.append(f'{p.name} level {r["db"]:.1f} dB, starts after {r["lead"]:.2f} s')
        if p.stem.endswith(('_loop', '_bed', '_drive')) and r['seam'] > 1.5: bad.append(f'{p.name} clicks where it loops ({r["seam"]:.1f} times its normal step)')
print('\n'.join(bad) or 'no faults')
