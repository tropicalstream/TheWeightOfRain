"""Record the cast with Fish Audio S3 Pro.   voice.py audition | record [WHO,..] | choose [WHO,..] | master | all | narrate
master puts the chosen takes in the game; narrate puts them in the film.

Words come from story.txt and film/narration.txt. How each line is said comes from tools/acting.txt.
Every line is recorded several times. Whisper listens to each take, and the most expressive one with every word right is kept.
The key is read from FISH_API_KEY, the Mac's keychain (service "fish-audio") or a comment in tools/acting.txt. It is never printed.
The voices are Fish Audio "voice design" characters: invented from a written description, not copied from a person."""
import hashlib, json, os, re, subprocess, sys, threading, time, urllib.error, urllib.request
from concurrent.futures import ThreadPoolExecutor
from difflib import SequenceMatcher
from pathlib import Path
import numpy as np, soundfile as sf
from scipy import signal
ROOT = Path(__file__).resolve().parents[1]; A = ROOT / 'app/src/main/assets'; OUT = A / 'voice'; FILM = ROOT / 'film/narration'; RAW = ROOT / 'recordings'
SR = 44100; Z = SR / 24000; TAKES = 3; MODEL = os.environ.get('FISH_MODEL', 's3-pro-free'); EAR = os.environ.get('WHISPER_DIR', '.')
# voice, room, pitch in semitones. Extra voices are the ones that auditioned.
CAST = dict(
 VAEL=('9d3b5f1223 b996229d3a 8d880d4a63', 'ship', 0), SAYER=('0e6926b039 467b78684f 274434b325', 'ship', 0), DOC=('acbc93229c 86cf55e5b6 4636558c95', 'ship', 0),
 MUIR=('0533ba82f2 2a2de074c4 8fc159b6d6', 'ship', 0), ZURI=('1381f9dfb8 cbece08b6f', 'ship', 0), RUTH=('41df1f46b4 9025aa206c', 'mine', 0),
 VARGA=('22220edad3 c0895051e9 b56e770a4f', 'hall', 0), KEEPER=('159f9ac5e1 46b8806609 f9a20ae486', 'keeper', 0), LISTENER=('bc0a3294ee dd0adf745d 7c6c81914d', 'close', 0),
 CHOIR=('cbc3add1f5 81953f2b73', 'choir', 0), CHART=('a15e5d80e0 1ef15d6ff5', 'chart', 0), TENDER=('dc35256b76 ed25fad025 e99f5bcf6f', 'tender', 0),
 ASHE=('98448d1c19 0ccc2dbed0', 'radio', 0), ORU=('2d78d8c180 fbc1029c01', 'radio', 0), NURSE=('b26dffd659 7c6c81914d', 'keeper2', 0), NINE=('7ef6d6b732 f0a1d3070d', 'hall', 0),
 ELDER=('74ac8c5688 8ad12589bb', 'shore', 0), PIA=('81953f2b73', 'shore', 0), DANA=('7c6c81914d', 'hall', 0), COLE=('5b76ad5289', 'hall', 0), BARGE=('d0bebbef4b 23a787dc50', 'radio', 0))
CAST['NARRATOR'] = (CAST['TENDER'][0], 'narrator', CAST['TENDER'][2])
SPEED = {'dc35256b76': .86, '159f9ac5e1': .94}      # the ones who tend and the ones who keep are in no hurry
MOOD = dict(soft=.72, slow=.92, urgent=1.12, dry=.9, weak=.62)
SAY = {'Vael': 'Vayl', 'Carinae': 'Kareenee', 'Oru': 'Oroo', 'Ashe': 'Ash', 'Muir': 'Myoor'}
LINE = re.compile(r'^(?:ok |no |help |why |solve )?([A-Z]+)(?:\{(\w+)\})?: (.+)$'); TAG = re.compile(r'\[[^\]]*\]')
def key(who, how, text): return hashlib.md5(f'{who}|{how}|{text}'.encode()).hexdigest()[:12]
def bare(t): return re.sub(r'\s+', ' ', re.sub(r'</?\w+>', '', TAG.sub('', t))).strip()

# ---- what is said, and how
def lines():
    """File name -> (who, mood, words): the game's lines, then the film's."""
    seen = {}
    for l in (A / 'story.txt').read_text().splitlines():
        m = LINE.match(l); c = re.match(r'^clue \S+ \| ([A-Z]+) \| (.+)$', l)
        if c: seen[key(c.group(1), '', c.group(2))] = (c.group(1), '', c.group(2))
        if m: seen[key(m.group(1), m.group(2) or '', m.group(3))] = (m.group(1), m.group(2) or '', m.group(3))
    return seen
def narration():
    return {k: ('NARRATOR', how, text) for k, how, text in ([q.strip() for q in l.split('|')] for l in (ROOT / 'film/narration.txt').read_text().splitlines() if l.strip() and l[0] != '#')}
def acting():
    d = {}
    for l in (ROOT / 'tools/acting.txt').read_text().splitlines():
        if l.strip() and l[0] != '#': who, t = l.split(': ', 1); d[who, bare(t)] = t
    return d
def script(only=()):
    act = acting(); return {k: (who, how, text, act[who, text]) for k, (who, how, text) in {**lines(), **narration()}.items() if not only or who in only}

# ---- the studio
_ids = {}
def voice_id(short):
    if not _ids: _ids.update(json.loads((ROOT / 'tools/voices.json').read_text()))
    return _ids[short]['id']
def secret():
    k = os.environ.get('FISH_API_KEY') or subprocess.run(['security', 'find-generic-password', '-s', 'fish-audio', '-w'], capture_output=True, text=True).stdout.strip()
    m = None if k else re.search(r'sk-[\w-]{16,}', (ROOT / 'tools/acting.txt').read_text()); k = m.group() if m else k
    if not k: sys.exit('No Fish Audio key. Save it with:  security add-generic-password -a "$USER" -s fish-audio -w')
    return k
slow_down = threading.Event(); stop = threading.Event()
def speak(token, voice, text, path):
    """One take. Waits its turn when the service is busy; stops everything if the key or the account is refused."""
    if path.exists() or stop.is_set(): return
    for a, b in SAY.items(): text = re.sub(rf'\b{a}\b', b, text)
    body = json.dumps(dict(text=text, reference_id=voice_id(voice), format='wav', sample_rate=SR, latency='normal', language='en', prosody=dict(speed=SPEED.get(voice, 1)))).encode()
    for go in range(9):
        try:
            r = urllib.request.urlopen(urllib.request.Request('https://api.fish.audio/v1/tts', body, {'Authorization': 'Bearer ' + token, 'Content-Type': 'application/json', 'model': MODEL, 'User-Agent': 'python'}), timeout=120)
            d = r.read(); x = pcm(d)
            if len(x) < SR * .25: raise OSError('silence')
            path.parent.mkdir(parents=True, exist_ok=True); sf.write(path, x, SR, subtype='PCM_16'); return
        except urllib.error.HTTPError as e:
            why = e.read()[:200].decode('utf8', 'replace')
            if e.code in (401, 402, 403): stop.set(); print('REFUSED', e.code, why, flush=True); return
            if e.code == 400: print('BAD', path.name, why, flush=True); return
        except OSError as e: why = str(e)
        time.sleep(min(40, 1.5 * 2 ** go) * (1 + .3 * (hash(path.name) % 10) / 10))
    print('GAVE UP', path, why, flush=True)
def pcm(d):
    """The samples of a streamed WAV, whose header may not know its own length."""
    i = d.find(b'data'); ch = int.from_bytes(d[22:24], 'little'); sr = int.from_bytes(d[24:28], 'little'); b = d[i + 8:]; x = np.frombuffer(b[:len(b) // 2 * 2], '<i2').astype(np.float32) / 32768
    x = x[:len(x) // ch * ch].reshape(-1, ch).mean(1); return x if sr == SR else signal.resample_poly(x, SR, sr)
def raw(who, voice, text, n): return RAW / who / f"{hashlib.md5(f'{voice}|{SPEED.get(voice, 1)}|{text}'.encode()).hexdigest()[:12]}.{n}.wav"
def record(jobs):
    token = secret(); jobs = [j for j in jobs if not j[2].exists()]; t = time.time(); print(len(jobs), 'takes to record', flush=True)
    with ThreadPoolExecutor(5) as ex: list(ex.map(lambda j: speak(token, *j), jobs))
    print(sum(j[2].exists() for j in jobs), 'recorded in', round(time.time() - t), 's', flush=True)

# ---- the listener
ONES = 'zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen'.split(); TENS = '. . twenty thirty forty fifty sixty seventy eighty ninety'.split()
def number(n): return ONES[n] if n < 20 else TENS[n // 10] + (' ' + ONES[n % 10] if n % 10 else '') if n < 100 else ONES[n // 100] + ' hundred' + (' and ' + number(n % 100) if n % 100 else '') if n < 1000 else number(n // 1000) + ' thousand' + (' and ' + number(n % 1000) if n % 1000 else '')
def plain(t):
    t = t.lower().replace(',', '').replace('%', ' percent').replace('-', ' '); t = re.sub(r'\d+', lambda m: number(int(m.group())) if int(m.group()) < 10 ** 6 else m.group(), t); return re.sub(r"[^a-z ]", '', t).split()
def hear(files, careful=False):
    """What Whisper heard in each file. The careful pass uses the large model and also times every word piece."""
    files = [f for f in dict.fromkeys(files) if not f.with_suffix('.json').exists() or careful and '"t_dtw": -1' in f.with_suffix('.json').read_text(errors='replace')]
    def batch(b):
        tmp = []; longest = 0
        for f in b: q = f.with_suffix('.16k.wav'); x, _ = sf.read(f, dtype='float32'); longest = max(longest, len(x) / SR + .4); sf.write(q, np.r_[signal.resample_poly(x, 160, 441), np.zeros(4800, 'f4')], 16000, subtype='PCM_16'); tmp.append(q)
        how = ['-m', EAR + '/ggml-turbo.bin', '-dtw', 'large.v3.turbo', '-nfa'] if careful else ['-m', EAR + '/ggml-small.bin', '-bs', '1', '-bo', '1'] + (['-ac', str(int(longest * 50) + 64)] if longest < 28 else [])
        subprocess.run(['whisper-cli', *how, '-l', 'en', '-np', '-ojf', '-t', '4', *sum((['-f', str(q), '-of', str(f.with_suffix(''))] for q, f in zip(tmp, b)), [])], capture_output=True)
        for q in tmp: q.unlink()
    files.sort(key=lambda f: f.stat().st_size)
    for i in range(0, len(files), 40): batch(files[i:i + 40]); print('heard', min(len(files), i + 40), '/', len(files), flush=True)
def heard(f): return ''.join(s['text'] for s in json.loads(f.with_suffix('.json').read_text(errors='replace'))['transcription'])
def melody(x):
    """How far the pitch travels, in semitones, and how much the loudness moves, in dB."""
    y = signal.resample_poly(x, 160, 441); y = y / (np.sqrt(np.mean(y[np.abs(y) > .1 * np.abs(y).max()] ** 2)) + 1e-9) * .1; n = 1280; F = []; E = []
    for a in range(0, len(y) - n, 320):
        w = y[a:a + n]; e = float(np.sqrt((w * w).mean()))
        if e < .012: continue
        E.append(20 * np.log10(e)); c = np.fft.irfft(abs(np.fft.rfft(w * np.hanning(n), 4096)) ** 2)[:300]; k = 36 + int(np.argmax(c[36:270]))
        if c[k] > .5 * c[0]: F.append(16000 / k)
    if len(F) < 5: return 0., 0., 0.
    F = 12 * np.log2(np.array(F) / np.median(F)); F = F[np.abs(F) < 11]; return float(np.std(F)), float(np.std(E)), len(E) * .02
def judge(f, text):
    want, got = plain(' '.join(SAY.get(w, w) for w in text.split())), plain(heard(f)); a, b = ''.join(want), ''.join(got); right = SequenceMatcher(None, a, b, autojunk=False).ratio()
    x, _ = sf.read(f, dtype='float32'); tune, swell, talk = melody(x); pace = len(want) / max(talk, .2)
    score = min(right, .97) * 40 + min(tune, 4.5) * 1.6 + min(swell, 9) * .5 - max(0, pace - 4.6) * 3 - max(0, 1.1 - pace) * 6 - 6 * (np.abs(x).max() > .999)
    return dict(score=round(float(score), 2), right=round(right, 3), tune=round(tune, 2), swell=round(swell, 1), secs=round(len(x) / SR, 1), pace=round(pace, 1), heard=' '.join(got))

# ---- the room
def band(x, lo, hi, o=3): return signal.sosfilt(signal.butter(o, [lo, hi], 'bandpass', fs=SR, output='sos'), x)
def verb(x, secs, wet, lo=200, hi=5200, pre=.012, seed=1):
    n = int(secs * SR * 1.3); g = np.random.default_rng(seed); t = np.arange(n) / SR; ir = g.normal(size=n) * np.exp(-t * 6.9 / secs)
    ir = signal.sosfilt(signal.butter(2, [lo, hi], 'bandpass', fs=SR, output='sos'), ir); ir[:int(pre * SR)] = 0; ir /= np.linalg.norm(ir) + 1e-9
    w = signal.fftconvolve(np.r_[x, np.zeros(int(secs * SR * .8))], ir)[:len(x) + int(secs * SR * .8)]; y = np.r_[x, np.zeros(len(w) - len(x))]; return y + wet * w
def shift(x, semi):
    """Move the pitch, keep the length: a phase vocoder, then a resample."""
    if not semi: return x
    r = 2 ** (semi / 12); n, h = 2048, 512; _, _, F = signal.stft(x, SR, nperseg=n, noverlap=n - h); T = np.arange(0, F.shape[1] - 1.01, 1 / r); ph = np.angle(F[:, 0]); O = np.zeros((F.shape[0], len(T)), complex); w = 2 * np.pi * h * np.arange(F.shape[0]) / n
    for k, s in enumerate(T):
        i = int(s); a = s - i; O[:, k] = ((1 - a) * abs(F[:, i]) + a * abs(F[:, i + 1])) * np.exp(1j * ph); d = np.angle(F[:, i + 1]) - np.angle(F[:, i]) - w; ph += w + d - 2 * np.pi * np.round(d / 2 / np.pi)
    y = signal.istft(O, SR, nperseg=n, noverlap=n - h)[1]; y = signal.resample(y, max(1, int(len(y) / r))); return np.pad(y, (0, max(0, len(x) - len(y))))[:len(x)]
def layer(x, parts):
    """The same voice more than once: (semitones, level, delay in milliseconds)."""
    y = np.zeros(len(x) + int(max(p[2] for p in parts) * SR / 1000) + 1)
    for s, a, d in parts: v = shift(x, s); d = int(d * SR / 1000); y[d:d + len(v)] += a * v
    return y
def place(x, room, seed):
    g = np.random.default_rng(seed); t = np.arange(len(x)) / SR
    if room == 'ship': return verb(x, .28, .10, 260, 4200, .006)
    if room == 'mine': return verb(x, 1.9, .20, 150, 3200, .03)
    if room == 'hall': return verb(x, .9, .13, 220, 4600, .018)
    if room == 'shore': return verb(x, .5, .06, 300, 3000, .03)
    if room == 'close': return verb(x, .16, .04, 200, 3000, .002)
    if room == 'chart': return verb(layer(x, ((0, 1, 0), (0, .22, 7.9), (0, .13, 13.8))), 1.3, .15, 300, 6000, .02)
    if room == 'radio':
        y = np.tanh(band(x, 320, 3600) * 4) / 2.7; n = len(y); return np.r_[g.normal(size=int(.05 * SR)) * .015, y + band(g.normal(size=n), 700, 4200) * .0035, g.normal(size=int(.07 * SR)) * .035 * np.linspace(1, 0, int(.07 * SR))]
    if room == 'keeper': return verb(.74 * x + .34 * x * np.sin(2 * np.pi * 62 * t) + .24 * shift(x, -12), .7, .18, 300, 5000, .01)
    if room == 'keeper2': return verb(.9 * x + .14 * x * np.sin(2 * np.pi * 88 * t), .35, .11, 300, 5000, .006)
    if room == 'choir': return verb(layer(x, ((0, .9, 0), (-5, .34, 27), (4, .28, 53), (7, .26, 80), (-12, .28, 107), (12, .09, 133))), 3.2, .46, 200, 6000, .03)
    if room == 'tender': return verb(layer(x, ((0, .9, 0), (-12, .42, 21), (-7, .14, 130), (12, .05, 250))), 4.2, .46, 80, 3800, .05)
    if room == 'narrator': return verb(layer(x, ((0, 1., 0), (-12, .24, 18), (-7, .07, 125))), 3.2, .20, 100, 4000, .05)
def tidy(x):
    """Trim the ends, take out rumble, and even the level a little: enough to be heard, not enough to flatten a whisper."""
    x = signal.sosfiltfilt(signal.butter(2, 60, 'highpass', fs=SR, output='sos'), x.astype(float)); e = np.sqrt(signal.sosfiltfilt(signal.butter(1, 12, fs=SR, output='sos'), x * x).clip(1e-12)); on = np.where(e > max(e.max() * .025, .002))[0]
    a, b = max(0, on[0] - int(.05 * SR)), min(len(x), on[-1] + int(.14 * SR)); x, e = x[a:b], e[a:b]; ref = np.sqrt(np.mean(x[e > e.max() * .1] ** 2)); x = x * (np.maximum(e, ref * .15) / ref) ** -.24
    f = int(.01 * SR); x[:f] *= np.linspace(0, 1, f); f = int(.05 * SR); x[-f:] *= np.linspace(1, 0, f); return x / (np.sqrt(np.mean(x[np.abs(x) > .1 * np.abs(x).max()] ** 2)) + 1e-9) * .1, a / SR
def finish(f, who, how, seed):
    x, cut = tidy(sf.read(f, dtype='float32')[0]); _, room, semi = CAST[who]; y = place(shift(x, semi), 'radio' if how == 'radio' else room, seed); return np.tanh(y * MOOD.get(how, 1.) * 1.85) * .86, len(x) / SR, cut
def sentences(f, text, cut, secs):
    """When each sentence starts and ends: counted off by what Whisper heard, then moved to the nearest pause."""
    parts = [s.strip() for s in re.findall(r'[^.!?]+[.!?]+', text)] or [text]; tok = [(t['text'], t['t_dtw'] / 100 if t.get('t_dtw', -1) > 0 else t['offsets']['from'] / 1000) for s in json.loads(f.with_suffix('.json').read_text(errors='replace'))['transcription'] for t in s['tokens'] if not t['text'].startswith('[_')]
    x, _ = sf.read(f, dtype='float32'); e = np.sqrt(np.convolve(x * x, np.ones(882) / 882, 'same'))[::441]; quiet = e < e.max() * .04; gaps = []; i = 0
    while i < len(quiet):
        if quiet[i]:
            j = i
            while j < len(quiet) and quiet[j]: j += 1
            if j - i >= 12 and i > 5 and j < len(quiet) - 5: gaps.append((i / 100, j / 100))
            i = j
        else: i += 1
    total = sum(len(''.join(plain(p))) for p in parts); n = 0; edges = []; heardlen = sum(len(''.join(plain(t))) for t, _ in tok) or 1
    for p in parts[:-1]:
        n += len(''.join(plain(p))); c = 0; at = None
        for t, when in tok:
            if c >= n / total * heardlen - .5 and plain(t): at = when; break
            c += len(''.join(plain(t)))
        g = min(gaps, key=lambda g: abs(g[1] - at) - .25 * (g[1] - g[0]) + (9 if edges and g[0] <= edges[-1][1] else 0)) if gaps and at is not None else (at, at); edges.append(g)
    a = [0.] + [g[1] - cut for g in edges]; b = [g[0] - cut for g in edges] + [secs]; return [[round(p, 3), round(q, 3), s] for p, q, s in zip(a, b, parts)]

# ---- a day at the studio
def pick(only=()):
    S = script(only); jobs = {k: [raw(w, CAST[w][0].split()[0], t, n) for n in range(TAKES)] for k, (w, _, _, t) in S.items()}; hear([f for v in jobs.values() for f in v if f.exists()]); best = json.loads((RAW / 'best.json').read_text()) if (RAW / 'best.json').exists() else {}
    with ThreadPoolExecutor(6) as ex: J = dict(zip(S, ex.map(lambda k: [(judge(f, S[k][2]), f) for f in jobs[k] if f.exists()], S)))
    doubt = [f for k, q in J.items() if q and (S[k][0] == 'NARRATOR' or max(j['right'] for j, _ in q) < .97) for _, f in q]; hear(doubt, True)
    for k, q in J.items():
        if any(f in doubt for _, f in q): J[k] = q = [(judge(f, S[k][2]), f) for _, f in q]
        if q: b, f = max(q, key=lambda z: z[0]['score']); best[k] = dict(b, file=str(f.relative_to(ROOT)), who=S[k][0], text=S[k][2])
        else: print('NO TAKE', k, S[k][0], S[k][2])
    (RAW / 'best.json').write_text(json.dumps(best, indent=1)); low = [b for k, b in best.items() if k in S and b['right'] < .93]; print(len(S), 'lines,', len(low), 'to check')
    for b in low: print(f"  {b['right']:.2f} {b['who']}: {b['text']}\n       heard: {b['heard']}")
def master(film=False):
    best = json.loads((RAW / 'best.json').read_text()); G = {} if film else lines(); N = narration() if film else {}; OUT.mkdir(exist_ok=True); FILM.mkdir(exist_ok=True); T = {}
    for f in OUT.glob('*.ogg'):
        if G and f.stem not in G: f.unlink()
    def one(q):
        i, (k, (who, how, text)) = q; f = ROOT / best[k]['file']; y, secs, cut = finish(f, who, how, i)
        if k in G: sf.write(OUT / f'{k}.ogg', y.astype('f4'), SR, format='OGG', subtype='VORBIS')
        else: sf.write(FILM / f'{k}.wav', signal.resample_poly(y, 160, 147).astype('f4'), 48000); T[k] = sentences(f, text, cut, secs)
    with ThreadPoolExecutor(6) as ex: list(ex.map(one, enumerate({**G, **N}.items())))
    if film: (FILM / 'timing.json').write_text(json.dumps({k: T[k] for k in N}, indent=0)); print(len(G), 'lines for the game,', len(N), 'for the film')
AUDITION = dict(NARRATOR=('p4', 'z4', 'h3'))
def audition(only=()):
    """Each candidate reads the two or three most demanding lines of the part."""
    S = script(); jobs = []; look = []
    for who, (voices, _, _) in CAST.items():
        if only and who not in only or who == 'NARRATOR': continue
        L = sorted([(len(TAG.findall(t)) * 12 + min(len(x), 150), x, t) for w, _, x, t in S.values() if w == who], reverse=True); L = [L[i] for i in sorted({0, len(L) // 3, 2 * len(L) // 3})]
        for v in voices.split():
            for _, x, t in L: f = raw(who, v, t, 0); jobs.append((v, t, f)); look.append((who, v, x, f))
    record(jobs); hear([q[3] for q in look if q[3].exists()]); by = {}
    for who, v, x, f in look:
        if f.exists(): by.setdefault((who, v), []).append(judge(f, x))
    names = json.loads((ROOT / 'tools/voices.json').read_text())
    for (who, v), J in by.items(): m = lambda k: np.mean([j[k] for j in J]); print(f"{who:9} {v} {names[v]['title'][:26]:26} score {m('score'):5.1f} right {min(j['right'] for j in J):.2f} tune {m('tune'):.2f} swell {m('swell'):.1f} pace {m('pace'):.1f}")
if __name__ == '__main__':
    what = sys.argv[1] if len(sys.argv) > 1 else 'all'; only = tuple(sys.argv[2].split(',')) if len(sys.argv) > 2 else ()
    if what == 'audition': audition(only)
    if what in ('record', 'all'): record([(CAST[w][0].split()[0], t, raw(w, CAST[w][0].split()[0], t, n)) for n in range(TAKES) for w, _, _, t in script(only).values()])
    if what in ('choose', 'all'): pick(only)
    if what in ('master', 'all'): master()
    if what == 'narrate': master(True)
