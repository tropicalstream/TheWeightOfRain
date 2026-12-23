"""Cuts the opening from clips/ into one silent film for the game.   make.py [out.mp4] [--check sheet.jpg]   (numpy, Pillow, ffmpeg)

The voices are not in the film. The game plays them from its own recordings at the times in story.txt (reel opening).
Each shot has a list of (seconds into the shot, seconds into the clip). Between two of these the clip runs evenly, which is how
the lips are brought to the recordings; lips.py finds the times. A view is a crop, so one clip can be cut like several cameras."""
import subprocess, sys
from multiprocessing import Pool
from pathlib import Path
import numpy as np
from PIL import Image
HERE = Path(__file__).resolve().parent; W, H, FPS = 640, 360, 24; WIDE = (0, 0, 1280, 720)
def near(x, y): return (x, y, x + 640, y + 360)
# name, clip, length, times, views (from second, crop), fade in, fade out
CUT = [
 ('studio-dana', 'shot1a-take1', 12.6, [(0, 0), (2.1, 2.1), (3.04, 3.18), (3.52, 3.62), (6.24, 6.36), (6.88, 7.04), (7.84, 8.16), (8.48, 8.94), (9.12, 9.86), (9.44, 10.2), (10.24, 11.14), (12, 12.96), (12.6, 13.55)], [(0, WIDE), (3.3, near(40, 90)), (9.9, WIDE)], .6, 0),
 ('studio-cole', 'shot1b-take1', 7.3, [(0, 0), (1.76, 1.79), (2.4, 2.54), (3.36, 3.56), (4.32, 4.6), (4.48, 4.92), (5.28, 5.76), (5.44, 6.06), (5.6, 6.22), (7.3, 7.9)], [(0, WIDE), (2.45, near(640, 30))], 0, 0),
 ('street', 'shot2-take1', 11.3, [(0, 0), (11.3, 11.3)], [(0, WIDE)], 0, 0),
 ('roof', 'shot3-take1', 10.3, [(0, .75), (.5, 1.25), (.78, 1.44), (1.26, 1.82), (1.9, 2.3), (2.7, 3.04), (3.02, 3.3), (4.14, 4.42), (4.62, 4.72), (5.42, 5.36), (5.74, 5.6), (10.3, 10.2)], [(0, WIDE)], 0, 0),
 ('telescope', 'shot4-take1', 10.3, None, [(0, WIDE)], .15, 0),
 ('pencil', 'shot5-take1', 7.6, [(0, 0), (7.6, 7.6)], [(0, WIDE)], 0, 0),
 ('phone', 'shot6-take1', 16.9, [(0, 0), (4.12, 4.12), (5.12, 5), (5.6, 5.42), (6.28, 6.02), (6.74, 6.34), (7.36, 6.88), (8, 7.42), (8.46, 7.9), (9, 8.6), (16.9, 16.7)], [(0, WIDE)], 0, .1),
 ('boulders', 'shot7-take1', 4.5, [(0, .5), (4.5, 5)], [(0, WIDE)], .5, .4),
 ('shaft', 'shot8-take1', 8, [(0, 0), (8, 8)], [(0, WIDE)], .5, .2),
 ('glory', 'shot9-take1', 5.6, [(0, 0), (5.6, 5.6)], [(0, WIDE)], .5, 1),
 ('dark', None, .6, None, None, 0, 0),
 ('alone', 'shot10-take1', 5, [(0, 0), (.25, .1), (.96, .72), (1.26, 1.04), (1.5, 1.2), (2.5, 2.2), (2.8, 2.55), (3.5, 3.31), (4.2, 3.9), (5, 4.95)], [(0, WIDE)], .4, .5)]

DIM = dict(pencil=.7)  # a white page is the brightest thing in the film, and on the glasses it is a lamp

def clip(name):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(HERE / f'clips/{name}.mp4'), '-vf', 'scale=1280:720', '-pix_fmt', 'rgb24', '-f', 'rawvideo', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, 'u1').reshape(-1, 720, 1280, 3)
def view(f, box):
    x0, y0, x1, y1 = box; f = f[y0:y1, x0:x1]
    return f.astype('f4') if f.shape[1] == W else np.asarray(f).reshape(H, 2, W, 2, 3).astype('f4').mean((1, 3))

# The stars that go out. The clip lit and put out its three stars at the wrong moments and showed the rim of the eyepiece, so
# its own empty sky and its own stars are put together again here, each star dark for exactly two seconds, along one line.
STARS = [(551, 387, 1.4, 3.4), (699, 310, 4.4, 6.4), (858, 211, 7.4, 99)]
def telescope(c, n):
    sky = c[-30].astype('f4').copy(); yy, xx = np.mgrid[:720, :1280]; lit = []
    turned = sky[::-1]; level = np.median(sky[560:700, 380:440], (0, 1)) - np.median(turned[560:700, 500:780], (0, 1)); hide = np.clip((190 - np.hypot(xx - 637, (yy - 735) * 1.0)) / 30, 0, 1)[..., None]; sky = sky * (1 - hide) + (turned + level) * hide
    for x, y, _, _ in STARS:
        d = np.clip(c[12].astype('f4') - c[-30], 0, 255); lit.append(d * np.clip(1.6 - np.hypot(xx - x, yy - y) / 60, 0, 1)[..., None])
    for k in range(n):
        t = k / FPS; f = sky.copy()
        for q, (_, _, out, back) in zip(lit, STARS):
            if not out <= t < back: f += q * (.94 + .06 * np.sin(t * 23 + out) * np.sin(t * 9.1))
        dx, dy = 2.2 * np.sin(t * 1.3) + 1.1 * np.sin(t * 5.7), 1.8 * np.sin(t * 1.7 + 1) + .9 * np.sin(t * 6.9); im = Image.fromarray(np.clip(f, 0, 255).astype('u1'))
        yield np.asarray(im.transform((1280, 720), Image.AFFINE, (1, 0, dx, 0, 1, dy), Image.BILINEAR).resize((W, H), Image.BOX)).astype('f4')

def shot(name, src, secs, times, views, fin, fout):
    n = round(secs * FPS)
    if src is None or not (HERE / f'clips/{src}.mp4').exists(): frames = (np.zeros((H, W, 3), 'f4') for _ in range(n)); src and print('MISSING', src)
    else:
        c = clip(src)
        if name == 'telescope': frames = telescope(c, n)
        else:
            a, b = zip(*times); at = [min(len(c) - 1, int(np.interp(k / FPS, a, b) * FPS + .5)) for k in range(n)]
            frames = (view(c[i], [v for s, v in views if s <= k / FPS + 1e-6][-1]) for k, i in enumerate(at))
    for k, f in enumerate(frames):
        g = min(1, (k + 1) / FPS / fin if fin else 1, (secs - k / FPS) / fout if fout else 1); yield np.clip((f - 5) * 255 / 250 * g * DIM.get(name, 1), 0, 255).astype('u1')

def made(q): return np.stack(list(shot(*q)))

if __name__ == '__main__':
    out = Path(sys.argv[1]) if len(sys.argv) > 1 and sys.argv[1][0] != '-' else HERE.parents[1] / 'app/src/main/assets/film/opening.mp4'; out.parent.mkdir(exist_ok=True)
    enc = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-', '-vf', 'scale=out_color_matrix=bt709:out_range=tv', '-c:v', 'libx264', '-preset', 'slow', '-crf', '15', '-profile:v', 'high', '-bf', '2', '-g', '48', '-pix_fmt', 'yuv420p', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-color_range', 'tv', '-movflags', '+faststart', str(out)], stdin=subprocess.PIPE)
    t = 0.; tiles = []
    pool = Pool(3)
    for q, frames in zip(CUT, pool.imap(made, CUT)):
        k = 0
        for f in frames:
            enc.stdin.write(f.tobytes()); k += 1
            if k % FPS == 1: tiles.append(f)
        print(f'{t:6.2f}  {q[0]:12} {k / FPS:5.2f} s'); t += k / FPS
    enc.stdin.close(); enc.wait(); print(f'{t:6.2f}  end   {out}  {out.stat().st_size / 1e6:.1f} MB')
    if '--check' in sys.argv:
        n = 10; s = Image.new('RGB', (n * 256, -(-len(tiles) // n) * 144)); [s.paste(Image.fromarray(f).resize((256, 144)), (i % n * 256, i // n * 144)) for i, f in enumerate(tiles)]; s.save(sys.argv[sys.argv.index('--check') + 1], quality=88)
