"""The second trailer: the rooftop and the asteroids from the opening film, then the game itself - the Opus, the drying Earth,
the road opening, and each people moving in its own way.   trailer2.py out.mp4 [workdir]     (same needs as trailer.py)
Its takes are in film/trailer/shots.txt. To film them, put that list where film/shots.txt is, run tools/film_shoot.sh all and
tools/film_fetch.sh, then put film/shots.txt back."""
import subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import numpy as np, soundfile as sf
from scipy import signal
from PIL import Image
import trailer as T
HERE = Path(__file__).resolve().parent; S = T.S; FPS = T.FPS; T.END = END = 96; O = T.O; TAKES = T.TAKES
W = (2560, 1440, 440, 0)            # the middle of the 21:9 take
def at_(w, x, y): return (w, w * 9 // 16, x, y)      # a closer view, for what is small in the take
# start, end, source, second in the source, fade in, fade out, crop (width, height, x, y)
CUT = [
 (0, 1, None, 0, 0, 0, 0), (1, 6.7, O, 31.2, .8, 0, 0), (6.7, 11.4, O, 44.4, 0, 0, 0), (11.4, 14, O, 54.6, 0, 0, 0),        # the girl on the roof
 (14, 18.5, O, 76.3, 0, 0, 0), (18.5, 21, O, 65.8, 0, .4, 0), (21, 22, None, 0, 0, 0, 0),                                    # the asteroids
 (22, 25.6, 'n_reveal', 3.6, .8, 0, W), (25.6, 29.8, 'n_shaft', 1.5, 0, 0, W), (29.8, 33.4, 'zuri', 5.6, 0, 0, W), (33.4, 37, 'zuri', 8.6, 0, .4, W),   # the Opus
 (37, 38, None, 0, 0, 0, 0), (38, 41.7, 'n_strata', 2, .4, 0, at_(2560, 180, 0)), (41.7, 46.8, 'n_survey', 13.6, 0, 0, at_(2240, 600, 120)), (46.8, 52, 'n_radar', 14, 0, 0, W),    # a drying world
 (52, 56, 'n_ascent', 9, 0, 0, at_(1920, 760, 150)), (56, 61, 'n_portal', 6, 0, 0, W), (61, 66, 'n_portal', 20.7, 0, 0, W),                                    # the road
 (66, 68.5, 'n_calves', 4, 0, 0, at_(2560, 200, 0)), (68.5, 70, 'n_veil', 6.5, 0, 0, at_(2240, 640, 140)), (70, 71.5, 'n_port', 5.5, 0, 0, at_(2240, 600, 0)),
 (71.5, 73, 'n_chart', 9.5, 0, 0, at_(2560, 280, 0)), (73, 74.5, 'n_listen', 4, 0, 0, W), (74.5, 76.2, 'n_keep', 6.2, 0, 0, at_(1600, 760, 330)), (76.2, 77.5, 'n_ember', 4.4, 0, 0, at_(1600, 800, 480)),
 (77.5, 78, 'n_coats', 6.6, 0, 0, at_(2400, 520, 60)), (78, 78.5, 'n_nurse', 9, 0, 0, at_(2240, 500, 100)), (78.5, 79, 'n_war', 6, 0, 0, W), (79, 79.5, 'n_row', 6, 0, 0, W),
 (79.5, 80, 'n_barge', 12.8, 0, 0, at_(1920, 800, 220)),
 (80, 85, 'n_tree', 6, 0, 1, at_(2560, 100, 0)), (85, 86, None, 0, 0, 0, 0), (86, 96, 'title', 0, 0, 0, 0)]
# when, first words of the line, from, to (seconds of the recording), how loud, over a radio?
SAY = [(1.5, "I'm not wishing", 0, 5.2, 1, 0), (6.9, 'No. Something goes', 0, 10.26, 1, 0), (18.8, "Yes! That's", 2.7, 4.5, 1, 0),
 (22.4, 'And this is what', 0, 2.85, 1.2, 0), (25.8, "She's called the Opus", 0, 3.35, 1.2, 0), (29.8, "And you're the amb", 0, 6.95, 1.15, 0),
 (38.2, 'Before we go, I have', 0, 3.2, 1.15, 0), (41.7, 'The ground remembers', 0, 4.75, 1.15, 0), (46.8, "So that's the patient", 0, 6.6, 1.2, 0),
 (58.7, 'Find out who.', 0, 7.3, 1.35, 0), (66.3, 'We are here. We', 0, 7.9, 1.35, 0), (74.4, 'Then one maker', 0, 5.6, 1.5, 0),
 (80.4, 'You asked for rain. We are', 0, 5.2, 1.25, 0)]

def mix(score, out):
    m, r = sf.read(score, dtype='float64'); assert r == S; T.SAY = SAY; v = T.talk(); e = signal.sosfiltfilt(signal.butter(1, 5, fs=S, output='sos'), np.abs(v)); n = np.arange(len(m)) / S
    duck = 1 - .62 * np.clip(e / .035, 0, 1); duck = np.where(n >= 56, 1 - (1 - duck) * .85, duck)
    ir = np.random.default_rng(3).normal(size=int(1.3 * S)) * np.exp(-np.arange(int(1.3 * S)) / S * 6); ir /= np.linalg.norm(ir); y = m * duck[:, None] * .86 + (v + signal.fftconvolve(v, ir)[:len(v)] * .11)[:, None]
    def add(name, t, g, long=9):
        x = T.effect(name)[:int(long * S)].copy(); k = int(.4 * S); x[-k:] *= np.linspace(1, 0, k)[:, None]; i = int(t * S); x = x[:len(y) - i]; y[i:i + len(x)] += x * g
    for q in (('boom', 14, .45), ('boom', 22, .3), ('thrust_loop', 52, .25, 4), ('jump', 53.6, .25), ('rend', 56.2, .5), ('boom', 58, .5), ('rail_loop', 60, .2, 6), ('boom', 80, .35), ('rain_loop', 80, .18, 5), ('boom', 86, .6)): add(*q)
    x = T.effect('rain_loop'); x = np.tile(x, (int(10 * S / len(x)) + 1, 1))[:10 * S]; y[86 * S:96 * S] += x * .30 * np.linspace(1, .3, len(x))[:, None]
    y *= np.clip((END - n) / 2.5, 0, 1)[:, None]; sf.write(out, np.tanh(y * 1.05).astype('f4'), S)

def piece(tmp, k, q):
    a, b, src, at, fi, fo, box = q; n = round(b * FPS) - round(a * FPS); out = tmp / f'{k:03}.mp4'; fade = (f',fade=t=in:d={fi}' if fi else '') + (f',fade=t=out:st={n / FPS - fo}:d={fo}' if fo else '')
    if src is None or src == 'title': return T.piece(tmp, k, (a, b, src, at, fi, fo))
    if src == O: T.run('-ss', at, '-i', tmp / 'opening.mp4', '-vf', f'fps={FPS},scale=1920:1080:flags=lanczos,unsharp=5:5:.5{T.LIFT if at in (31.2,) else ""},tpad=stop_mode=clone:stop_duration=1{fade}', '-frames:v', n, *T.ENC, out); return out
    w, h, x, y = box; frame = f'fps={FPS},crop={w}:{h}:{x}:{y},scale=1920:1080:flags=lanczos'
    if src == 'zuri':   # Zuri as the game shows her, a hologram at your side, over the Opus
        m = tmp / f'zuri{k}.png'; Image.fromarray(T.portrait()).save(m); z = 0.04 + a - 29.8; come = ',fade=t=in:d=0.35:alpha=1' if a == 29.8 else ''; close = ',fade=t=out:st=3.2:d=0.4:alpha=1' if b == 37 else ''
        T.run('-ss', at, '-i', TAKES / 'n_shaft.mp4', '-ss', z, '-i', TAKES / 'n_zuri.mp4', '-loop', 1, '-i', m, '-filter_complex', f"[0:v]{frame}[b];[1:v]fps={FPS},crop=468:558:910:762,scale=608:726:flags=lanczos,eq=brightness=.02:contrast=1.08,format=yuv444p[f];[2:v]fps={FPS},format=gray[m];[f][m]alphamerge{come}{close}[z];[b][z]overlay=90:354:shortest=0{fade}", '-frames:v', n, *T.ENC, out)
    else: T.run('-ss', at, '-i', TAKES / f'{src}.mp4', '-vf', frame + f',tpad=stop_mode=clone:stop_duration=1{fade}', '-frames:v', n, *T.ENC, out)
    return out

if __name__ == '__main__':
    out = Path(sys.argv[1]).resolve(); tmp = Path(sys.argv[2] if len(sys.argv) > 2 else tempfile.mkdtemp()); tmp.mkdir(exist_ok=True); assert all(p[1] == q[0] for p, q in zip(CUT, CUT[1:])) and CUT[-1][1] == END
    if not (tmp / 'opening.mp4').exists(): T.opening(tmp / 'opening.mp4')
    if not (tmp / 'music.wav').exists(): subprocess.run([sys.executable, HERE / 'music2.py', tmp / 'music.wav'], check=True)
    mix(tmp / 'music.wav', tmp / 'mix.wav'); parts = list(ThreadPoolExecutor(4).map(lambda q: piece(tmp, *q), enumerate(CUT))); (tmp / 'list.txt').write_text(''.join(f"file '{p}'\n" for p in parts))
    T.join(tmp, out)
