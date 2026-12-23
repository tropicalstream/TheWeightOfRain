"""Photograph scenes on the glasses into one contact sheet.  tour.py <out.jpg> scene[:shot[:at]] ...   also  chapter/act[@seconds][!head]"""
import subprocess, sys, time, io
from PIL import Image, ImageDraw, ImageStat
SER = [l.split()[0] for l in subprocess.run(['adb', 'devices'], capture_output=True, text=True).stdout.splitlines()[1:] if l.endswith('device')][0]
adb = lambda *a: subprocess.run(['adb', '-s', SER, *a], capture_output=True).stdout
go = lambda *a: adb('shell', 'am', 'start', '-n', 'com.rayneo.weightofrain/.MainActivity', *a)
out, tiles = sys.argv[1], []
if not adb('shell', 'pidof', 'com.rayneo.weightofrain').strip(): go(); time.sleep(7)
for q in sys.argv[2:]:
    head = '0,0,0'
    if '!' in q: q, head = q.split('!')
    go('--es', 'head', head)
    if '/' in q:
        wait = 5.
        if '@' in q.split('/')[1][1:]: i = q.rindex('@'); wait = float(q[i + 1:]); q = q[:i]
        c, a = q.split('/'); go('--es', 'chapter', c, '--es', 'act', a); time.sleep(wait)
    else:
        f = q.split(':'); x = ['--es', 'scene', f[0]] + (['--es', 'shot', f[1]] if len(f) > 1 and f[1] else []) + ['--ef', 'at', f[2] if len(f) > 2 else '1.0']; go(*x); time.sleep(1.9)
    im = Image.open(io.BytesIO(adb("exec-out", "screencap", "-p"))).convert("RGB"); e = im.crop((0, 0, 640, 480)); apl = ImageStat.Stat(e.convert("L")).mean[0] / 2.55
    ImageDraw.Draw(e).text((8, 462), f'{q}   light {apl:.0f}%', fill=(255, 255, 0)); tiles.append(e)
n = min(3, len(tiles)); r = -(-len(tiles) // n); sheet = Image.new('RGB', (640 * n, 480 * r))
for k, t in enumerate(tiles): sheet.paste(t, (640 * (k % n), 480 * (k // n)))
sheet.save(out, quality=88); print(out, sheet.size)
