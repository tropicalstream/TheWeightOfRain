"""The cutting room. Joins takes, narration, titles, score and sound into one film.
film_edit.py plan | sound | sheet OUT.jpg [step] | picture [workers] | all      The cut itself is written in film/cut.py."""
import json, subprocess, sys, os, math, re
from pathlib import Path
from concurrent.futures import ProcessPoolExecutor
import numpy as np, soundfile as sf
from scipy import signal
from PIL import Image, ImageDraw, ImageFont, ImageFilter
ROOT = Path(__file__).resolve().parents[1]; FILM = ROOT / 'film'; TAKES = Path(os.environ.get('TAKES', FILM / 'takes')); ASSETS = ROOT / 'app/src/main/assets'; WORK = FILM / 'work'; WORK.mkdir(exist_ok=True)
W, H, FPS, SR = 3440, 1440, 30, 48000; SPF = SR // FPS; K = H / 1080   # lettering is laid out on a frame 1080 high
TIMING = json.loads((FILM / 'narration/timing.json').read_text())

class Take:
    """A take and its log: when each line was spoken, in seconds."""
    def __init__(s, name):
        s.name = name; s.says = []; s.marks = []; s.len = 0.
        p = TAKES / f'{name}.txt'; s.there = p.exists()
        if not s.there: return
        for l in p.read_text().splitlines():
            n, rest = l.split(' ', 1); t = int(n) / FPS
            if rest.startswith('say '): _, d, who, text = rest.split(' ', 3); s.says.append((t, t + (float(d) if d != 'null' else 0), who, text))
            elif rest == 'end': s.len = t
            else: s.marks.append((t, rest))
        s.len = max(s.len - 1 / FPS, 0)
    def line(s, text):
        for q in s.says:
            if q[3].startswith(text): return q
        print('MISSING', s.name, text, [q[3][:24] for q in s.says]); return (0., 5., '', '') if os.environ.get('TAKES') else 1 / 0
        raise KeyError(f'{s.name}: nobody says "{text}"  ({[q[3][:24] for q in s.says]})')
    def on(s, text): return max(0, s.line(text)[0] - .12)
    def off(s, text): return min(s.len, s.line(text)[1] + .28)
_t = {}
def take(n): return _t.setdefault(n, Take(n))

class Clip:
    def __init__(s, name, a=0., b=None, x=0., fin=0., fout=0., voice=1., fx=1., gap=0., narr=(), cards=(), music=None, speed=1., away=()):
        s.name, s.x, s.fin, s.fout, s.voice, s.fx, s.gap, s.narr, s.cards, s.music = name, x, fin, fout, voice, fx, gap, list(narr), list(cards), music
        q = take(name) if name else None; f = lambda v: (q.on(v) if v[0] == '<' and False else (q.off(v[:-1]) if v.endswith('$') else q.on(v))) if isinstance(v, str) else v
        s.a = f(a); s.b = f(b) if b is not None else (q.len if q else 0.); s.b = min(s.b, q.len) if q and q.there else s.b; s.n = max(1, round((s.b - s.a) * FPS)); s.t = 0
        s.away = []                                                  # (first frame, last frame, clip), counted from the start of this one
        for start, secs, other, frm in away:
            k0 = max(0, round((f(start) - s.a) * FPS)); k1 = min(s.n, round(((f(secs) if isinstance(secs, str) else f(start) + secs) - s.a) * FPS)); o = Clip(other, frm, frm + (k1 - k0) / FPS)
            if o.n < k1 - k0 and o.b: k1 = k0 + o.n
            s.away.append((k0, k1, o))
def lay(clips):
    """Gives every clip its first frame. x is a dissolve from the clip before, gap is black before it."""
    t = 0
    for c in clips: c.t = t - round(c.x * FPS) + round(c.gap * FPS); t = c.t + c.n
    return t

# ---- lettering
def font(size, face='Avenir Next', idx=0): return ImageFont.truetype(f'/System/Library/Fonts/{face}.ttc', size, index=idx)
FACES = {}
def find(style):
    if style not in FACES:
        for i in range(20):
            try: f = ImageFont.truetype('/System/Library/Fonts/Avenir Next.ttc', 20, index=i)
            except OSError: break
            FACES[f.getname()[1]] = i
    return FACES.get(style, 0)
def text_img(rows, y, shade=True):
    """rows: (words, size, style, tracking, colour, gap after). Returns a cropped mask, colour planes and position."""
    im = Image.new('L', (W, H), 0); d = ImageDraw.Draw(im); y = round(y * K); rows = [(w, round(z * K), st, tr * K, col, round(gap * K)) for w, z, st, tr, col, gap in rows]
    for words, size, style, track, col, gap in rows:
        f = ImageFont.truetype('/System/Library/Fonts/Avenir Next.ttc', size, index=find(style)); tw = sum(d.textlength(ch, font=f) + track for ch in words) - track if track else d.textlength(words, font=f); x = (W - tw) / 2
        if track:
            for ch in words: d.text((x, y), ch, 255, font=f); x += d.textlength(ch, font=f) + track
        else: d.text((x, y), words, 255, font=f)
        y += round(size * 1.32) + gap
    box = im.getbbox()
    if not box: return None
    m = 54; x0, y0 = max(0, (box[0] - m) // 2 * 2), max(0, (box[1] - m) // 2 * 2); x1, y1 = min(W, (box[2] + m + 1) // 2 * 2), min(H, (box[3] + m + 1) // 2 * 2); a = im.crop((x0, y0, x1, y1))
    sh = np.maximum(np.asarray(a.filter(ImageFilter.GaussianBlur(4)), np.float32), np.asarray(a.filter(ImageFilter.GaussianBlur(19)), np.float32) * 1.9).clip(0, 255) / 255 * (.88 if shade else 0); r, g, b = [q / 255 for q in rows[0][4]]
    yy = 16 + 219 * (.2126 * r + .7152 * g + .0722 * b); u = 128 + 224 * (b - (.2126 * r + .7152 * g + .0722 * b)) / 1.8556; v = 128 + 224 * (r - (.2126 * r + .7152 * g + .0722 * b)) / 1.5748
    return np.asarray(a, np.float32) / 255, sh, (yy, u, v), x0, y0
def wrap(t, f, width):
    d = ImageDraw.Draw(Image.new('L', (8, 8))); w = t.split()
    def split(k):
        rows = []; cur = ''
        for q in w:
            if cur and d.textlength(cur + ' ' + q, font=f) > k: rows.append(cur); cur = q
            else: cur = (cur + ' ' + q).strip()
        return rows + [cur]
    n = len(split(width)); k = width
    while k > 200 and len(split(k - 20)) == n: k -= 20            # balance the rows
    return split(k)
NARR = (206, 240, 218)
WHO = {'KEEPER': ('THE KEEPERS', (255, 180, 84)), 'LISTENER': ('THE LISTENER', (92, 225, 230)), 'TENDER': ('THE ONES WHO TEND', (140, 255, 176)), 'CHART': ('THE CHART', (159, 194, 255))}
def overlays(clips):
    """Every title and caption as (first frame, last frame, fade frames, image)."""
    out = []; f = ImageFont.truetype('/System/Library/Fonts/Avenir Next.ttc', 48, index=find('Medium'))  # measured at 1080, drawn at K
    for c in clips:
        for q in c.narr:
            k, at, pos = q[0], q[1], (q[2] if len(q) > 2 else 'low'); t0 = c.t / FPS + at
            for j, (s, e, words) in enumerate(TIMING[k]):
                rows = wrap(words, f, 1560); nx = TIMING[k][j + 1][0] if j + 1 < len(TIMING[k]) else e + (.9 if c.name else 3.4); y = {'low': 988 - 64 * len(rows), 'top': 112, 'mid': 540 - 32 * len(rows)}[pos]; hold = 1.6 if c.name else 3.4; after = min([z[1] for z in c.narr if z[1] > at], default=c.n / FPS) if not c.name else 1e9   # on black, words stay a while
                out.append((round((t0 + s - .05) * FPS), round(min((t0 + min(nx, e + hold)) * FPS - 1, c.t + after * FPS - 10)), 6 if c.name else 14, [(r, 48, 'Medium', 0, NARR, 0) for r in rows], y))
        for at, secs, rows, y in c.cards:
            a, b = c.t + round(at * FPS), c.t + round((at + secs) * FPS)
            if c.name: out.append((a - 6, b + 6, 26, None, .64))         # the scene steps back while a question is asked
            for q in rows: out.append((a, b, 20, [q], y)); y += q[1] * 1.32 + q[5]
        for k0, k1, o in c.away:                                      # lines spoken under a cutaway are lettered here, as the game would
            for a, b, who, words in take(c.name).says:
                i0, i1 = round((a - c.a) * FPS), round((b + .6 - c.a) * FPS); i0, i1 = max(i0, k0), min(i1, k1)
                if i1 - i0 < 12: continue
                g = ImageFont.truetype('/System/Library/Fonts/Avenir Next.ttc', 45, index=find('Medium')); rows = wrap(words, g, 1098); y = min(873, 995 - (len(rows) - 1) * 54); name, col = WHO[who]
                out.append((c.t + i0, c.t + i1, 1, [(name, 36, 'Medium', 0, col, 0)], y - 54)); out += [(c.t + i0, c.t + i1, 1, [(q, 45, 'Medium', 0, (236, 243, 246), 0)], y + 54 * j) for j, q in enumerate(rows)]
    return sorted(out, key=lambda q: q[0])
def card(num, words, at=1.2, secs=4.6):
    """A question, set like the game's own titles."""
    f = 82; rows = [(num, 32, 'Medium', 12, (150, 215, 195), 18)] + [(r, f, 'Regular', 5, (240, 248, 250), 2) for r in words.split('/')]; return (at, secs, rows, 440 - 54 * (len(rows) - 2))

# ---- picture
def black(): return [np.full((H, W), 16, np.uint8), np.full((H // 2, W // 2), 128, np.uint8), np.full((H // 2, W // 2), 128, np.uint8)]
class Reel:
    def __init__(s, c, skip): s.p = subprocess.Popen(['ffmpeg', '-v', 'error', '-hwaccel', 'videotoolbox', '-ss', f'{c.a + skip / FPS + .001:.4f}', '-i', str(TAKES / f'{c.name}.mp4'), '-f', 'rawvideo', '-pix_fmt', 'yuv420p', '-'], stdout=subprocess.PIPE, bufsize=W * H * 3); s.last = None
    def next(s):
        b = s.p.stdout.read(W * H * 3 // 2)
        if len(b) == W * H * 3 // 2: q = np.frombuffer(b, np.uint8); s.last = [q[:W * H].reshape(H, W), q[W * H:W * H * 5 // 4].reshape(H // 2, W // 2), q[W * H * 5 // 4:].reshape(H // 2, W // 2)]
        return s.last
    def close(s): s.p.stdout.close(); s.p.kill(); s.p.wait()
def level(p, k): return p if k >= .999 else [(p[0].astype(np.float32) * k + 16 * (1 - k) + .5).astype(np.uint8)] + [(q.astype(np.float32) * k + 128 * (1 - k) + .5).astype(np.uint8) for q in p[1:]]
def smooth(x): x = min(1., max(0., x)); return x * x * (3 - 2 * x)
def lay_text(p, img, k):
    a, sh, (Y, U, V), x, y = img; h, w = a.shape; p = [p[0].copy(), p[1].copy(), p[2].copy()]; r = p[0][y:y + h, x:x + w].astype(np.float32); r = 16 + (r - 16) * (1 - sh * k); r += (Y - r) * a * k; p[0][y:y + h, x:x + w] = r + .5
    a2 = a.reshape(h // 2, 2, w // 2, 2).mean((1, 3)); s2 = sh.reshape(h // 2, 2, w // 2, 2).mean((1, 3))
    for c, z in ((1, U), (2, V)): r = p[c][y // 2:(y + h) // 2, x // 2:(x + w) // 2].astype(np.float32); r = 128 + (r - 128) * (1 - s2 * k); r += (z - r) * a2 * k; p[c][y // 2:(y + h) // 2, x // 2:(x + w) // 2] = r + .5
    return p
def frames(clips, over, f0, f1, step=1):
    """Yields finished pictures f0..f1."""
    reels = {}; art = {}
    for n in range(f0, f1, step):
        pic = None
        for i, c in enumerate(clips):
            if not (c.t <= n < c.t + c.n) or not c.name: continue
            if i not in reels or step > 1:
                if i in reels: reels[i].close()
                reels[i] = Reel(c, n - c.t)
            p = reels[i].next(); k = n - c.t; g = 1.
            for j, (k0, k1, o) in enumerate(c.away):
                if k0 <= k < k1:
                    if (i, j) not in reels or step > 1:
                        if (i, j) in reels: reels[i, j].close()
                        reels[i, j] = Reel(o, k - k0)
                    p = reels[i, j].next()
            if p is None: raise RuntimeError(f'{c.name} has no picture at {k / FPS:.2f}')
            if c.fin: g *= smooth(k / (c.fin * FPS))
            if c.fout: g *= smooth((c.n - 1 - k) / (c.fout * FPS))
            p = level(p, g)
            if pic is not None and c.x and k < c.x * FPS: z = smooth((k + 1) / (c.x * FPS)); p = [(b.astype(np.float32) * z + a.astype(np.float32) * (1 - z) + .5).astype(np.uint8) for a, b in zip(pic, p)]
            pic = p
        for i in [i for i in reels if clips[i[0] if isinstance(i, tuple) else i].t + clips[i[0] if isinstance(i, tuple) else i].n <= n]: reels.pop(i).close()
        pic = pic or black()
        for j, (a, b, fd, rows, y) in enumerate(over):
            if a <= n < b:
                if rows is None: pic = level(pic, 1 - y * smooth(min((n - a + 1) / fd, (b - n) / fd))); continue
                if j not in art: art[j] = text_img(rows, y)
                pic = lay_text(pic, art[j], smooth(min((n - a + 1) / fd, (b - n) / fd)))
        yield n, pic
    for r in reels.values(): r.close()
def chunk(q):
    i, f0, f1 = q; clips, total = cut(); over = overlays(clips); out = WORK / f'part{i:02d}.mp4'
    e = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'yuv420p', '-s', f'{W}x{H}', '-r', str(FPS), '-color_range', 'tv', '-i', '-', '-c:v', 'hevc_videotoolbox', '-q:v', '68', '-profile:v', 'main', '-g', '60', '-tag:v', 'hvc1', '-pix_fmt', 'yuv420p', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-color_range', 'tv', str(out)], stdin=subprocess.PIPE)
    for n, p in frames(clips, over, f0, f1):
        for z in p: e.stdin.write(z.tobytes())
    e.stdin.close(); assert e.wait() == 0; return str(out)
def picture(workers=4, only=()):
    """only: numbers of the parts to render again, when a change touches nothing else."""
    clips, total = cut(); n = 8; edge = [round(total * k / n) for k in range(n + 1)]; only = only or range(n)
    for i in only: (WORK / f'part{i:02d}.mp4').unlink(missing_ok=True)
    with ProcessPoolExecutor(workers) as ex:
        for p in ex.map(chunk, [(i, edge[i], edge[i + 1]) for i in only]): print(p, flush=True)
    (WORK / 'parts.txt').write_text(''.join(f"file 'part{i:02d}.mp4'\n" for i in range(n)))
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(WORK / 'parts.txt'), '-c', 'copy', '-tag:v', 'hvc1', str(WORK / 'picture.mp4')], check=True)

# ---- sound
def read(p, rate=SR):
    r = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(p), '-f', 'f32le', '-ac', '2', '-ar', str(rate), '-'], capture_output=True, check=True); return np.frombuffer(r.stdout, np.float32).reshape(-1, 2)
def ramp(n, a, b):
    g = np.ones(n, np.float32)
    if a: k = min(n, int(a * SR)); g[:k] *= np.sin(np.linspace(0, np.pi / 2, k))
    if b: k = min(n, int(b * SR)); g[n - k:] *= np.cos(np.linspace(0, np.pi / 2, k))
    return g[:, None]
VOICE_SOS = signal.butter(3, [250, 4500], 'band', fs=SR, output='sos')
def even(x, says, want=10 ** (-26.5 / 20)):
    """Brings each spoken line to one loudness, so nobody has to be leaned toward."""
    g = np.ones(len(x), np.float32); y = signal.sosfilt(VOICE_SOS, x.mean(1)) if len(x) else x; r = SR // 25
    for a, b in says:
        i, j = max(0, int((a - .02) * SR)), min(len(x), int((b + .05) * SR))
        if j - i < SR // 4: continue
        q = y[i:j]; k = q[np.abs(q) > np.abs(q).max() * .04]; v = float(np.sqrt((k * k).mean())) if len(k) else 0
        if v > 1e-4: g[i:j] = min(max(want / v * 1.12, .8), 2.8)
    return x * np.convolve(np.pad(g, r, 'edge'), np.ones(2 * r + 1, np.float32) / (2 * r + 1), 'valid')[:, None]
def sound():
    clips, total = cut(); N = total * SPF; voice = np.zeros((N, 2), np.float32); fx = np.zeros((N, 2), np.float32); narr = np.zeros((N, 2), np.float32); music = np.zeros((N, 2), np.float32)
    for i, c in enumerate(clips):
        t0 = c.t * SPF; n = c.n * SPF
        if c.name:
            nx = clips[i + 1].x if i + 1 < len(clips) else 0.; a0 = round(c.a * FPS) * SPF
            for bus, kind, gain in ((voice, 'voice', c.voice), (fx, 'fx', c.fx)):
                if not gain: continue
                x = np.memmap(TAKES / f'{c.name}.{kind}.pcm', np.int16, 'r').reshape(-1, 2)[a0:a0 + n].astype(np.float32) / 26000 * gain; edge = .02 if kind == 'voice' else .25
                if kind == 'voice': x = even(x, [(a - c.a, b - c.a) for a, b, _, _ in take(c.name).says if b > c.a and a < c.b])
                x = x * ramp(len(x), max(c.x, c.fin, edge), max(nx, c.fout, edge)); x = x[:max(0, N - t0)]; bus[t0:t0 + len(x)] += x
        for q in c.narr: x, sr = sf.read(FILM / f'narration/{q[0]}.wav', dtype='float32'); x = signal.resample_poly(x, SR // sr, 1); s = t0 + int(q[1] * SR); x = x[:max(0, N - s)]; narr[s:s + len(x)] += x[:, None]
    # the score: each cue loops from where it enters until the next one takes over
    cues = [(c.t * SPF, *c.music) for c in clips if c.music]; cues.append((N, None, 0, 0)); store = {}
    for (s, name, gain, drive), (e, *_) in zip(cues, cues[1:]):
        if not name: continue
        if name not in store: store[name] = [read(ASSETS / f'{"fx" if name == "rain_loop" else "music"}/{name}{t}.ogg') for t in (('',) if name == 'rain_loop' else ('_bed', '_drive'))]
        n = min(N - s, e - s + int(3.2 * SR)); x = np.zeros((n, 2), np.float32)
        for y, g in zip(store[name], (1., drive)):
            if g: reps = -(-n // len(y)); x += np.tile(y, (reps, 1))[:n] * g
        music[s:s + n] += x * ramp(n, 2.2 if s else .8, 3.2) * gain
    talk = np.abs(voice).max(1) + np.abs(narr).max(1); hop = 480; env = talk[:N // hop * hop].reshape(-1, hop).max(1) > .035; g = np.zeros(len(env)); v = 0.
    for i, q in enumerate(env):                                           # the score makes room for speech, a little ahead of it
        ahead = env[i:i + 18].any(); v += ((1. if ahead else 0.) - v) * (.10 if ahead else .018); g[i] = v
    d = np.interp(np.arange(N), np.arange(len(g)) * hop, g).astype(np.float32)[:, None]
    mix = voice * 1.0 + narr * 1.05 + fx * .62 * (1 - .50 * d) + music * .80 * (1 - .70 * d)
    sf.write(WORK / 'mix.wav', mix.astype(np.float32), SR, subtype='FLOAT')
    r = subprocess.run(['ffmpeg', '-hide_banner', '-i', str(WORK / 'mix.wav'), '-af', 'loudnorm=I=-16:TP=-1.5:LRA=14:print_format=json', '-f', 'null', '-'], capture_output=True, text=True).stderr; m = json.loads(r[r.rindex('{'):r.rindex('}') + 1])
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', str(WORK / 'mix.wav'), '-af', f"loudnorm=I=-16:TP=-1.5:LRA=14:measured_I={m['input_i']}:measured_TP={m['input_tp']}:measured_LRA={m['input_lra']}:measured_thresh={m['input_thresh']}:offset={m['target_offset']}:linear=true", '-ar', str(SR), str(WORK / 'sound.wav')], check=True)
    np.save(WORK / 'speech.npy', np.stack([np.abs(voice).max(1)[:N // hop * hop].reshape(-1, hop).max(1), np.abs(narr).max(1)[:N // hop * hop].reshape(-1, hop).max(1)])); print('mix', {k: m[k] for k in ('input_i', 'input_tp', 'input_lra')})
def join(out):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', str(WORK / 'picture.mp4'), '-i', str(WORK / 'sound.wav'), '-c:v', 'copy', '-af', 'aresample=192000,alimiter=limit=.68:attack=2:release=60:level=false,aresample=48000', '-c:a', 'aac', '-b:a', '320k', '-movflags', '+faststart', '-metadata', 'title=Someone in the Garden', str(out)], check=True)

def cut():
    ns = {}; exec(compile((FILM / 'cut.py').read_text(), 'cut.py', 'exec'), dict(Clip=Clip, take=take, card=card, FPS=FPS, TIMING=TIMING), ns); c = ns['FILM']; return c, lay(c)
def clock(s): return f'{int(s // 60)}:{s % 60:04.1f}'
def plan():
    clips, total = cut(); warn = []
    for c in clips:
        s = c.t / FPS; print(f"{clock(s):>7} {c.n / FPS:5.1f}s  {c.name or '(black)':<11}{' x' + str(c.x) if c.x else '':<6}{(c.music[0] or 'silence') if c.music else '':<11}{' '.join(q[0] for q in c.narr)}")
        if c.name and c.voice:
            for a, b, who, words in take(c.name).says:
                for q in c.narr:
                    n0, n1 = c.a + q[1], c.a + q[1] + TIMING[q[0]][-1][1]
                    if a < n1 and b > n0 and b > c.a and a < c.b: warn.append(f'{clock(s)} {c.name}: narration {q[0]} talks over {who}')
                if a < c.b - .05 < b - .1 and a > c.a - .2: warn.append(f'{clock(s)} {c.name}: cuts {who} off, "{words[:40]}" needs {b - c.b:.1f}s more')
        for q in c.narr:
            if q[1] + TIMING[q[0]][-1][1] > c.n / FPS + .8: warn.append(f'{clock(s)} {c.name}: narration {q[0]} runs {q[1] + TIMING[q[0]][-1][1] - c.n / FPS:.1f}s past the cut')
    print(f'\n{clock(total / FPS)} in {len(clips)} clips'); print('\n'.join(warn) or 'no clashes')
def sheet(out, step=6.):
    clips, total = cut(); over = overlays(clips); ims = []
    for n, p in frames(clips, over, 0, total, round(step * FPS)):
        y = (p[0][::8, ::8].astype(np.float32) - 16) / 219; u = (p[1][::4, ::4].astype(np.float32) - 128) / 224; v = (p[2][::4, ::4].astype(np.float32) - 128) / 224; rgb = np.stack([y + 1.5748 * v, y - .1873 * u - .4681 * v, y + 1.8556 * u], -1); im = Image.fromarray((rgb.clip(0, 1) * 255).astype(np.uint8)); ImageDraw.Draw(im).text((6, 4), clock(n / FPS), fill=(255, 255, 0)); ims.append(im)
    k = 5; per = 55; o = Path(out)
    for s in range(0, len(ims), per):
        g = ims[s:s + per]; im = Image.new('RGB', (430 * k, 180 * -(-len(g) // k)));
        for i, q in enumerate(g): im.paste(q, (430 * (i % k), 180 * (i // k)))
        im.save(o.with_name(f'{o.stem}{s // per}.jpg'), quality=85)
if __name__ == '__main__':
    a = sys.argv[1:] or ['plan']
    if a[0] == 'plan': plan()
    if a[0] == 'sheet': sheet(a[1], float(a[2]) if len(a) > 2 else 6.)
    if a[0] in ('sound', 'all'): sound()
    if a[0] in ('picture', 'all'): picture(int(a[1]) if len(a) > 1 else 4, [int(q) for q in a[2].split(',')] if len(a) > 2 else ())
    if a[0] in ('join', 'all'): join(FILM / 'Someone in the Garden.mp4')
