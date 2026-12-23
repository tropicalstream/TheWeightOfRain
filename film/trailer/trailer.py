"""Cuts the trailer.   trailer.py out.mp4      (numpy, scipy, soundfile, Pillow, ffmpeg)
Pictures come from the opening film's clips and the takes filmed on the glasses for film/. The voices are the game's own recordings.
All times are seconds of the trailer. The score (music.py) has a downbeat on every even second."""
import hashlib, re, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import numpy as np, soundfile as sf
from scipy import signal
from PIL import Image, ImageDraw, ImageFilter, ImageFont
HERE = Path(__file__).resolve().parent; ROOT = HERE.parents[1]; TAKES = ROOT / 'film/takes'; A = ROOT / 'app/src/main/assets'; FPS = 30; S = 48000; END = 98
TITLE, BY, LINK = 'THE WEIGHT OF RAIN', 'by gomie', 'github.com/tropicalstream/TheWeightOfRain'
# start, end, source, second in the source, fade in, fade out.  o: the opening film, by its own clock.  Others: takes.
O = 'o'
CUT = [
 (0, 1, None, 0, 0, 0), (1, 4.5, O, 1.6, .8, 0), (4.5, 6.5, O, 5.1, 0, 0), (6.5, 9, O, 22, 0, 0),                          # the news
 (9, 11.25, O, 32.67, 0, 0), (11.25, 15.5, O, 41.9, 0, 0), (15.5, 17, O, 78.9, 0, 0), (17, 19, O, 24.4, 0, 0),              # stars go out
 (19, 21.5, O, 55, 0, 0), (21.5, 27.5, O, 61.93, 0, 0), (27.5, 29.75, O, 26, 0, 0), (29.75, 33, O, 96.73, 0, .5),           # look up
 (33, 34, None, 0, 0, 0), (34, 37.5, O, 77.2, .3, 0), (37.5, 40, O, 28.65, 0, .2), (40, 46.5, O, 80.95, 0, 0), (46.5, 50, 'j_arc', 1, 0, 0),
 (50, 54, 'a_shaft', 5, 0, 0), (54, 58, 'a_reveal', .2, 0, 0),                                                              # Zuri
 (58, 60, 'a_ascent', 6, 0, 0), (60, 62, 'c_arrive', 4, 0, 0), (62, 64, 'd_rail2', 4, 0, 0), (64, 66, 'd_prox', 8, 0, 0),    # the galaxy
 (66, 68, 'e_port', 1, 0, 0), (68, 70, 'e_port', 10, 0, 0), (70, 72, 'f_cloud', 7, 0, 0), (72, 73.5, 'h_pulsar', 7, 0, 0),
 (73.5, 74.5, 'g_descent', 6, 0, 0), (74.5, 76, 'h_wreck', 5, 0, 0), (76, 77, 'b_debris', 6, 0, 0), (77, 77.5, 'g_harbor', 9, 0, 0), (77.5, 78, 'd_rail', 9, 0, 0),
 (78, 78.5, 'h_liner', 5, 0, 0), (78.5, 79, 'j_arc', 9, 0, 0), (79, 79.5, 'a_ascent', 15, 0, 0), (79.5, 82, 'p_hole', 9, 0, 0),
 (82, 84, None, 0, 0, 0), (84, 88, O, 88.95, .4, 0), (88, 98, 'title', 0, 0, 0)]
# when, first words of the line, from, to (seconds of the recording), how loud, over a radio?
SAY = [(1.5, 'Welcome back!', 0, 7.5, 1, 0), (9.5, "I'm not wishing", 1.5, 5.2, 1, 0), (13.4, 'No. Something goes', .94, 4.2, 1, 0), (17.25, 'Now, the Survey', 2.74, 4.4, 1, 0), (19.25, 'Then why did they', 0, 2.05, 1, 0),
 (21.62, 'So, in a word', 2, 3.25, 1, 0), (23, "Yes! That's", 0, 4.4, 1, 0), (27.55, 'You heard her', 0, 2.1, 1, 0), (30, 'They thanked me', 1.86, 4.1, 1.1, 0),
 (34.9, 'Ambassador? Don', 0, 2, 1.1, 1), (37.75, 'The girl on the roof', 0, 1.9, 1.1, 1), (40.6, 'They told the world', 0, 2.4, 1.15, 0), (43.9, 'Forty one objects', 0, 2.02, 1.15, 0), (46.6, 'Forty one objects', 10.42, 13.5, 1.15, 0),
 (50.4, "And you're the amb", 0, 6.95, 1.15, 0), (58.3, 'Find out who.', 0, 7.5, 1.35, 0), (66.1, 'Oh, my.', 0, 1.7, 1.45, 0), (67.8, "That's no station", 2.12, 4.7, 1.4, 0),
 (70.5, 'We are here. We', 0, 2.3, 1.6, 0), (74.4, 'Something is wrong. The Rail', 5.62, 7.26, 1.6, 0), (79.5, 'I had a speech', 5.92, 8.42, 1.5, 0), (82.25, 'You asked for rain', 5.3, 7.9, 1.25, 0)]

def voice(first):
    for l in (A / 'story.txt').read_text().splitlines():
        m = re.match(r'^([A-Z]+)(?:\{(\w+)\})?: (.+)$', l)
        if m and m[3].startswith(first): x, r = sf.read(A / 'voice' / (hashlib.md5(f'{m[1]}|{m[2] or ""}|{m[3]}'.encode()).hexdigest()[:12] + '.ogg'), dtype='float64'); return (x if x.ndim == 1 else x.mean(1)), r
    raise SystemExit(f'no line starts: {first}')
def talk():
    out = np.zeros(END * S)
    for t, first, a, b, v, radio in SAY:
        x, r = voice(first); x = x[int(a * r):int(b * r)]; k = min(len(x) // 4, int(.03 * r)); x[:k] *= np.linspace(0, 1, k); x[-k:] *= np.linspace(1, 0, k); x = signal.resample_poly(x, S, r)
        if radio: x = signal.sosfilt(signal.butter(2, [350, 3300], 'bandpass', fs=S, output='sos'), np.tanh(x * 2.2)) * .9
        x *= .11 / np.sqrt(np.mean(x[np.abs(x) > .02] ** 2)) * v; i = int(t * S); x = x[:len(out) - i]; out[i:i + len(x)] += x
    return out
def effect(name): x, r = sf.read(A / f'fx/{name}.ogg', dtype='float64'); x = x if x.ndim == 2 else np.stack([x, x], 1); return signal.resample_poly(x, S, r)
def mix(score, out):
    m, r = sf.read(score, dtype='float64'); assert r == S; v = talk(); e = signal.sosfiltfilt(signal.butter(1, 5, fs=S, output='sos'), np.abs(v)); duck = 1 - .62 * np.clip(e / .035, 0, 1); n = np.arange(len(m)) / S; duck = np.where(n >= 58, 1 - (1 - duck) * .85, duck)
    ir = np.random.default_rng(3).normal(size=int(1.3 * S)) * np.exp(-np.arange(int(1.3 * S)) / S * 6); ir /= np.linalg.norm(ir); room = signal.fftconvolve(v, ir)[:len(v)] * .11; y = m * duck[:, None] * .86 + (v + room)[:, None]
    def add(name, t, g, long=9):
        nonlocal y; x = effect(name)[:int(long * S)].copy(); k = int(.4 * S); x[-k:] *= np.linspace(1, 0, k)[:, None]; i = int(t * S); x = x[:len(y) - i]; y[i:i + len(x)] += x * g
    add('boom', 34, .5); add('jump', 55.5, .3); add('boom', 58, .4); add('thrust_loop', 58, .22, 2.2); add('rail_loop', 62, .22, 2.2); add('alarm', 74.4, .16); add('boom', 84, .35); add('boom', 88, .6); add('rain_loop', 88, .30); 
    q = int(8.6 * S); x = effect('rain_loop')[:END * S - 96 * S]; y[96 * S:96 * S + len(x)] += x * .30 * np.linspace(1, 0, len(x))[:, None]
    y *= np.clip((END - n) / 2.5, 0, 1)[:, None]; sf.write(out, np.tanh(y * 1.05).astype('f4'), S)

# ---- pictures
def run(*a, **k): return subprocess.run(['ffmpeg', '-v', 'error', '-y', *map(str, a)], check=True, **k)
def opening(out):
    """The opening film again, but at the size its clips were made. Close views take a wider crop, which stays sharper."""
    sys.path.insert(0, str(ROOT / 'film/intro')); import make as K; from multiprocessing import get_context
    K.W, K.H = 1280, 720; near = {K.near(40, 90): (0, 70, 704, 466), K.near(640, 30): (400, 0, 1280, 495)}
    def view(f, box): return np.asarray(f, 'f4') if box == K.WIDE else np.asarray(Image.fromarray(np.ascontiguousarray(f[near[box][1]:near[box][3], near[box][0]:near[box][2]])).resize((1280, 720), Image.LANCZOS)).astype('f4')
    K.view = view; enc = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '1280x720', '-r', '24', '-i', '-', '-c:v', 'libx264', '-crf', '10', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', '-g', '12', '-colorspace', 'bt709', '-vf', 'scale=out_color_matrix=bt709', str(out)], stdin=subprocess.PIPE)
    K.DIM = {'pencil': .85}
    with get_context('fork').Pool(3) as pool:
        for shot in pool.imap(K.made, K.CUT): enc.stdin.write(shot.tobytes())
    enc.stdin.close(); assert enc.wait() == 0
FONT = '/System/Library/Fonts/HelveticaNeue.ttc'
def face(size, thin=True):
    for i in range(20):
        try: f = ImageFont.truetype(FONT, size, index=i)
        except OSError: break
        if f.getname()[1] == ('Thin' if thin else 'Light'): return f
    raise SystemExit('Helvetica Neue is missing')
def spaced(text, font, gap):
    w = sum(font.getlength(c) for c in text) + gap * (len(text) - 1); im = Image.new('L', (int(w) + 40, int(font.size * 1.6))); d = ImageDraw.Draw(im); x = 20
    for c in text: d.text((x, font.size * .2), c, 255, font); x += font.getlength(c) + gap
    return np.asarray(im, 'f4') / 255
def title(secs):
    """Rain in the dark, and the name. The name arrives on the hit, the rest with the five notes."""
    g = np.random.default_rng(5); n = 260; x, y, z = g.uniform(-60, 1980, n), g.uniform(0, 1300, n), g.uniform(.25, 1, n); parts = [(spaced(TITLE, face(118), 26), 400, (1, 1, 1), 0, .5), (spaced(BY, face(50, False), 6), 610, (.88, .95, .97), 1.6, .9), (spaced(LINK, face(44, False), 2), 760, (.55, .95, 1), 2.6, .9)]
    yy, xx = np.mgrid[:1080, :1920]; glow = np.exp(-(((xx - 960) / 900) ** 2 + ((yy - 470) / 330) ** 2) * 1.6)[..., None] * np.array([10, 22, 34], 'f4')
    for k in range(round(secs * FPS)):
        t = k / FPS; im = Image.new('L', (1920, 1080)); d = ImageDraw.Draw(im)
        for a, b, c in zip(x, y, z): q = (b + t * 1500 * c) % 1300 - 100; d.line((a - q * .05, q, a - (q + 90 * c) * .05, q + 90 * c), int(16 + 46 * c * c), 1 + (c > .8))
        f = glow * min(1, t / 1.5 + .4) + np.asarray(im, 'f4')[..., None] * np.array([.62, .82, .95], 'f4') * .9
        for m, top, col, at, dur in parts:
            u = np.clip((t - at) / dur, 0, 1); h, w = m.shape; l = 960 - w // 2; r = f[top:top + h, l:l + w]; f[top:top + h, l:l + w] = r * (1 - m[..., None] * u) + m[..., None] * u * np.array(col, 'f4') * 255
        u = np.clip((t - .5) / 1.2, 0, 1); f[572:574, int(960 - 330 * u):int(960 + 330 * u)] = np.array([90, 200, 215]) * (u ** .5)
        yield np.clip(f * (1 + 2.2 * np.exp(-t * 7)) * np.clip((secs - t) / 1.6, 0, 1), 0, 255).astype('u1')
LIFT = ",curves=all='0/0 0.03/0.03 0.12/0.22 0.4/0.55 1/1'"      # the roofs are nearly black
HUD = {'a_ascent', 'g_descent', 'h_wreck', 'b_debris', 'd_rail'}     # real play: framed to leave out the control hints along the top
ENC = ['-r', FPS, '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '12', '-pix_fmt', 'yuv420p', '-g', '30', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-video_track_timescale', '30000', '-an']
def portrait():
    """Where Zuri's picture is solid: her head and shoulders, on a soft dark patch that melts into the shaft."""
    im = Image.new('L', (608, 726), 0); d = ImageDraw.Draw(im); q = 1.3; d.ellipse([(x * q) for x in (106, 26, 372, 372)], 255); d.rectangle([x * q for x in (150, 300, 330, 440)], 255); d.polygon([(x * q, y * q) for x, y in ((0, 436), (120, 372), (356, 372), (468, 420), (468, 558), (0, 558))], 255); im = im.filter(ImageFilter.GaussianBlur(7))
    yy, xx = np.mgrid[:726, :608]; edge = np.clip(np.minimum(np.minimum(xx, 607 - xx), yy) / 90, 0, 1); return np.maximum(np.asarray(im, 'f4'), 150 * edge ** 1.5).clip(0, 255).astype('u1')
def piece(tmp, k, q):
    a, b, src, at, fi, fo = q; n = round(b * FPS) - round(a * FPS); out = tmp / f'{k:03}.mp4'; fade = (f',fade=t=in:d={fi}' if fi else '') + (f',fade=t=out:st={n / FPS - fo}:d={fo}' if fo else '')
    if src is None: run('-f', 'lavfi', '-i', f'color=black:s=1920x1080:r={FPS}', '-frames:v', n, *ENC, out)
    elif src == 'title':
        p = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '1920x1080', '-r', str(FPS), '-i', '-', '-vf', 'scale=out_color_matrix=bt709', *map(str, ENC), str(out)], stdin=subprocess.PIPE)
        for f in title(b - a): p.stdin.write(f.tobytes())
        p.stdin.close(); assert p.wait() == 0
    elif src == O: run('-ss', at, '-i', tmp / 'opening.mp4', '-vf', f'fps={FPS},scale=1920:1080:flags=lanczos,unsharp=5:5:.5{LIFT if a == 37.5 else ""},tpad=stop_mode=clone:stop_duration=1{fade}', '-frames:v', n, *ENC, out)
    elif src in ('a_shaft', 'a_reveal'):   # Zuri, as the game shows her: a hologram at your side. She is filmed saying another line.
        z = 3.95 + a - 50.4; m = tmp / f'zuri{k}.png'; Image.fromarray(portrait()).save(m); close = ',fade=t=out:st=3.1:d=0.3:alpha=1' if b == 58 else ''; come = ',fade=t=in:d=0.35:alpha=1' if a == 50 else ''
        run('-ss', at, '-i', TAKES / f'{src}.mp4', '-ss', z, '-i', TAKES / 'b_tune.mp4', '-loop', 1, '-i', m, '-filter_complex', f"[0:v]fps={FPS},crop=2560:1440,scale=1920:1080[b];[1:v]fps={FPS},crop=468:558:910:762,scale=608:726:flags=lanczos,eq=brightness=.02:contrast=1.08,format=yuv444p[f];[2:v]fps={FPS},format=gray[m];[f][m]alphamerge{come}{close}[z];[b][z]overlay=90:354:shortest=0{fade}", '-frames:v', n, *ENC, out)
    else: run('-ss', at, '-i', TAKES / f'{src}.mp4', '-vf', f'fps={FPS},crop={"2310:1299:565:122" if src in HUD else "2560:1440"},scale=1920:1080:flags=lanczos{fade}', '-frames:v', n, *ENC, out)
    return out
def join(tmp, out):
    # one gain for the whole mix: levelling it out would flatten the climb
    log = subprocess.run(['ffmpeg', '-hide_banner', '-nostats', '-i', str(tmp / 'mix.wav'), '-af', 'ebur128=framelog=quiet', '-f', 'null', '-'], capture_output=True, text=True).stderr; gain = -13.5 - float(re.findall(r'I:\s+(-?[\d.]+) LUFS', log)[-1])
    run('-f', 'concat', '-safe', 0, '-i', tmp / 'list.txt', '-i', tmp / 'mix.wav', '-map', '0:v', '-map', '1:a', '-c:v', 'libx264', '-preset', 'medium', '-crf', '20', '-pix_fmt', 'yuv420p', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-af', f'volume={gain:.2f}dB,alimiter=limit=.87:level=0:attack=3:release=80', '-ar', S, '-c:a', 'aac', '-b:a', '256k', '-t', END, '-movflags', '+faststart', out)
    print(out, f'{out.stat().st_size / 1e6:.0f} MB')
if __name__ == '__main__':
    out = Path(sys.argv[1]).resolve(); tmp = Path(sys.argv[2] if len(sys.argv) > 2 else tempfile.mkdtemp()); tmp.mkdir(exist_ok=True); assert all(p[1] == q[0] for p, q in zip(CUT, CUT[1:])) and CUT[-1][1] == END
    others = sum(b - a for a, b, s, *_ in CUT if s not in (None, O, 'title', 'a_shaft', 'a_reveal')); print(f'{others:.1f} s from other scenes')
    if not (tmp / 'opening.mp4').exists(): opening(tmp / 'opening.mp4')
    if not (tmp / 'music.wav').exists(): subprocess.run([sys.executable, HERE / 'music.py', tmp / 'music.wav'], check=True)
    mix(tmp / 'music.wav', tmp / 'mix.wav'); parts = list(ThreadPoolExecutor(4).map(lambda q: piece(tmp, *q), enumerate(CUT))); (tmp / 'list.txt').write_text(''.join(f"file '{p}'\n" for p in parts))
    join(tmp, out)
