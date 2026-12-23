"""The opening as the game plays it, with voices and music, for watching on a computer.   preview.py out.mp4   (lettering is left out)"""
import hashlib, re, subprocess, sys
from pathlib import Path
A = Path(__file__).resolve().parents[2] / 'app/src/main/assets'; s = (A / 'story.txt').read_text(); s = s[s.index('reel opening'):]; secs = float(s.split()[2]); s = s[:s.index('\nold\n')]
i, f, v, music = ['-i', str(A / 'film/opening.mp4')], [], [], [(0, 'harbor')]
for t, w in re.findall(r'^at ([\d.]+) (.+)$', s, re.M):
    m = re.match(r'([A-Z]+)(?:\{(\w+)\})?: (.+)', w)
    if m: v.append((float(t), A / 'voice' / (hashlib.md5(f'{m[1]}|{m[2] or ""}|{m[3]}'.encode()).hexdigest()[:12] + '.ogg')))
    elif w.startswith('music '): music.append((float(t), w[6:]))
for n, (t, p) in enumerate(v): i += ['-i', str(p)]; f.append(f'[{n + 1}:a]aresample=48000,aformat=channel_layouts=stereo,adelay={int(t * 1000)}:all=1[v{n}]')
for n, (t, c) in enumerate(music):
    k = len(v) + 1 + n; end = music[n + 1][0] + 1 if n + 1 < len(music) else secs; i += ['-stream_loop', '-1', '-i', str(A / f'music/{c}_bed.ogg')]
    f.append(f'[{k}:a]aresample=48000,aformat=channel_layouts=stereo,atrim=0:{end - t},volume=.45,afade=t=in:d=1,afade=t=out:st={end - t - 1.2}:d=1.2,asetpts=PTS-STARTPTS,adelay={int(t * 1000)}:all=1[m{n}]')
f.append(''.join(f'[v{n}]' for n in range(len(v))) + f'amix={len(v)}:normalize=0,asplit[va][vb]'); f.append(''.join(f'[m{n}]' for n in range(len(music))) + f'amix={len(music)}:normalize=0[ma]'); f.append('[ma][vb]sidechaincompress=threshold=.03:ratio=4:attack=30:release=500[mb];[va][mb]amix=2:normalize=0,alimiter=limit=.9[a]')
subprocess.run(['ffmpeg', '-v', 'error', '-y', *i, '-filter_complex', ';'.join(f), '-map', '0:v', '-map', '[a]', '-vf', 'scale=1280:720:flags=lanczos', '-c:v', 'libx264', '-crf', '18', '-preset', 'veryfast', '-c:a', 'aac', '-b:a', '192k', '-t', str(secs), '-movflags', '+faststart', sys.argv[1]], check=True)
