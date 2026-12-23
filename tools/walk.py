"""Use the game on the glasses with real taps and slides, photographing after each step.  walk.py <out.jpg> step ...
steps: t tap, r / l slide, b back, wN wait N seconds, p photograph, x=chapter[/act] start a chapter, learn = know every part, x restart app"""
import subprocess, sys, time, io
from PIL import Image
sh = lambda *a: subprocess.run(['adb', *a], capture_output=True).stdout
PK = 'com.rayneo.weightofrain'; go = lambda *a: sh('shell', 'am', 'start', '-n', PK + '/.MainActivity', *a); shots = []
def mine(): # never press anything unless the game itself is in front
    if PK.encode() not in b''.join(l for l in sh('shell', 'dumpsys', 'activity', 'activities').splitlines() if b'mResumedActivity' in l or b'topResumedActivity' in l): sys.exit('another window is in front: stopping')
for s in sys.argv[2:]:
    if s == 'p': shots.append(Image.open(io.BytesIO(sh('exec-out', 'screencap', '-p'))).convert('RGB').crop((0, 0, 640, 480))); continue
    if s[0] == 'w': time.sleep(float(s[1:])); continue
    if s == 'x': sh('shell', 'am', 'force-stop', PK); go(); time.sleep(8); continue
    if s == 'learn': go('--es', 'learn', '1'); time.sleep(.3); continue
    if s.startswith('x='): c = s[2:].split('/'); go('--es', 'chapter', c[0], *(['--es', 'act', c[1]] if len(c) > 1 else [])); time.sleep(1); continue
    mine(); sh('shell', 'input', *dict(t=['tap', '640', '240'], r=['swipe', '500', '240', '760', '240', '120'], l=['swipe', '760', '240', '500', '240', '120'], b=['keyevent', '4'])[s]); time.sleep(.5)
n = min(3, len(shots)); sheet = Image.new('RGB', (640 * n, 480 * -(-len(shots) // n)))
for k, i in enumerate(shots): sheet.paste(i, (640 * (k % n), 480 * (k // n)))
sheet.save(sys.argv[1], quality=88)
