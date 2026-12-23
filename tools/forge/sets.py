"""Rooms you stand in. Metres, y up, viewer near the origin looking down -z."""
import math
import numpy as np
from kit import Model, norm, frame
from ships import *
from ships import lampat

def mine():
    m = Model('mine', 1996); R = 34; SALT = (.56, .47, .44)
    g = np.random.default_rng(2)
    def wall(u, v):
        a = u * T; y = -75 + v * 170; r = R + 1.6 * math.sin(a * 9 + y * .11) * math.sin(y * .23) + .9 * math.sin(a * 23 + y * .4) + (4 * math.exp(-((y + 40) / 9) ** 2))
        return np.array([math.cos(a) * r, y, math.sin(a) * r])
    with m.part('mine.shaft'): m.surface(wall, 96, 64, col=SALT, mat='salt')
    for k, y in enumerate(range(-70, 92, 13)):
        with m.at(0, y, 0, rx=math.pi / 2), m.part('mine.rail'):
            m.torus(27, .8, 72, 6, col=(.30, .30, .33), mat='metal')
            for x, z, a in ring(6, 24, math.pi / 6):     # between the rails: her radiators, at 0 and 180, pass between them
                with m.at(x, z, 0, rz=a): m.box(5.5, 2.4, 3.2, col=(.62, .36, .2), mat='metal'); m.box(5.8, .7, 1.0, col=(.95, .7, .1))
        for x, z, a in ring(12, 31, k):
            with m.at(x, y + 5, z, ry=-a), m.part('mine.lamp'): m.box(.5, .5, 2.2, col=DARK); m.box(.7, .3, 1.9, ch=0, col=(1, .62, .22), glow=1, mat='lamp')
    for x, z, a in ring(6, 27.0): 
        with m.part('mine.rail'): m.beam((x, -75, z), (x, 95, z), .7, 8, col=(.42, .42, .45), mat='metal'); m.beam((x * 1.05, -75, z * 1.05), (x * 1.05, 95, z * 1.05), .25, 6, col=(.6, .3, .15), mat='metal')
    for y in (-42, 10):                          # working galleries
        with m.at(0, y, 0, rx=math.pi / 2), m.part('mine.crane'):
            m.lathe([(27.5, 0), (32.5, 0), (32.5, .4), (27.5, .4), (27.5, 0)], 72, col=(.35, .35, .36), mat='metal')
            for x, z, a in ring(60, 27.7): m.beam((x, z, 0), (x, z, -1.2), .05, 4, col=(.95, .75, .1))
            m.torus(27.7, .06, 90, 5, col=(.95, .75, .1)) 
    with m.spin((0, 1, 0), (0, 62, 0), 0.), m.at(0, 62, 0), m.part('mine.crane'):   # the gantry, a group of its own: it is run back for a launch
        m.beam((-32, 0, 0), (32, 0, 0), 1.3, 8, col=(.92, .62, .1)); m.beam((-32, 0, 4), (32, 0, 4), 1.3, 8, col=(.92, .62, .1))
        for x in range(-30, 31, 5): m.beam((x, 0, 0), (x + 2.5, 0, 4), .3, 5, col=(.92, .62, .1))
        with m.at(9, -2, 2): m.box(4, 3, 5, col=(.92, .62, .1)); m.beam((0, 0, 0), (0, -13, 0), .12, 5, col=DARK, mat='dark')
        with m.at(9, -16, 2): m.torus(1, .25, 18, 6, arc=(-2.4, 1.6), col=STEEL, mat='metal')
    a = -.9
    with m.at(math.cos(a) * 30, -41.4, math.sin(a) * 30, ry=-a + math.pi / 2):
        with m.part('mine.desk'):
            m.box(4.2, .14, 1.4, col=(.4, .28, .18)); m.beam((-1.8, 0, 0), (-1.8, -1, 0), .08, 5, col=STEEL); m.beam((1.8, 0, 0), (1.8, -1, 0), .08, 5, col=STEEL)
            for k in range(3):
                with m.at(-1.2 + k * 1.2, .6, -.3, rx=-.1): m.box(1.0, .75, .1, col=DARK); m.box(.9, .62, .13, ch=0, col=((.3, 1, .5), (1, .6, .2), (.3, 1, .5))[k], glow=.7, mat='screen')
                with m.at(-1.0 + k * .8, .16, .4, rx=-math.pi / 2): m.cyl(.09, .2, 10, col=((.8, .2, .15), (.9, .9, .85), (.2, .3, .6))[k])
    for k in range(7):
        a = .4 + k * .16
        with m.at(math.cos(a) * 30.4, -41 + (k % 2) * 1.7, math.sin(a) * 30.4, ry=-a), m.part('mine.crate'): m.box(1.6, 1.6, 1.8, col=(.36, .42, .30) if k != 3 else (.85, .85, .9)); m.box(1.64, .2, 1.84, ch=0, col=(.15, .15, .15)); m.box(1.66, .5, .8, ch=0, col=(.9, .8, .4) if k != 3 else (.3, .5, .9))
    with m.at(-24, 14, -20), m.part('mine.detector'):
        m.lathe([(1, -5), (4, -4), (4, 4), (1, 5)], 28, col=(.7, .68, .62), mat='metal', cap=True)
        for y in (-3, 0, 3):
            for x, z, a in ring(16, 4.1):
                with m.at(x, z, y, rz=a): m.ball(.42, 10, col=(1, .62, .2), glow=.3, mat='glass')
    with m.at(22, -72, 12), m.part('mine.pump'): m.cyl(2, 3, 16, col=(.2, .4, .35)); m.tube([(0, 0, 0), (2, 4, 0), (4, 20, 1), (4, 80, 1)], .5, 8, col=(.2, .4, .35))
    m.save(ao=18, reach=9)

CREW = dict(VAEL=(-1.75, -2.35), SAYER=(1.75, -2.35), ZURI=(-2.65, -.35), MUIR=(2.65, -.35), DOC=(0.95, -3.05))
def bridge():
    m = Model('bridge', 5)
    with m.part('br.rib'):
        for k in range(12):
            a = T * k / 12 + T / 24
            m.tube([(math.cos(a) * r, y, math.sin(a) * r) for r, y in ((4.1, -1.25), (4.35, 0), (4.1, 1.15), (3.1, 2.1), (1.2, 2.55))], .12, 8, col=(.34, .36, .39), mat='metal')
        for r, y in ((4.3, .35), (3.7, 1.62), (1.3, 2.55), (4.15, -1.2)):
            with m.at(0, y, 0, rx=math.pi / 2): m.torus(r, .09, 60, 6, col=(.34, .36, .39), mat='metal')
    for k in range(12):
        a = T * k / 12; front = abs(math.remainder(a - 1.5 * math.pi, T)) < 1.2
        def pane(u, v, ins=0.):
            b = a + (u - .5) * (T / 12 * .82); t = v
            r, y = np.interp(t, [0, .45, 1], [4.3, 4.05, 3.15]), np.interp(t, [0, .45, 1], [.42, 1.15, 2.05]); return np.array([math.cos(b) * (r - ins), y, math.sin(b) * (r - ins)])
        if front:
            with m.part('br.window'):
                for (u0, v0), (u1, v1) in (((0, 0), (1, 0)), ((0, 1), (1, 1)), ((0, 0), (0, 1)), ((1, 0), (1, 1))): m.beam(pane(u0, v0, .02), pane(u1, v1, .02), .055, 6, col=(.62, .52, .3), mat='metal')
        else:
            with m.part('br.cable'): m.surface(lambda u, v: pane(1 - u, v, -.12), 3, 3, col=(.15, .16, .18), mat='dark')
            for q in range(9):
                with m.part('br.cable' if q % 3 else 'br.pipe'): m.tube([pane(.1 + q * .1, v, .02) for v in (0, .3, .6, 1)], .035 if q % 3 else .06, 6, col=((.25, .65, .3), (.12, .12, .13), (.45, .18, .08))[q % 3], mat='dark' if q % 3 else 'paint')
            for q in range(4):
                p = pane(.2 + .2 * q, .22 + .5 * (q % 2), .1)
                with m.at(*p, ry=-a), m.part('br.console'): m.box(.16, .2, .3, col=(.3, .31, .33)); m.box(.05, .05, .2, col=(1, .4, .1), glow=.7, mat='lamp') if False else None
                with m.at(*(p * .975), ry=-a), m.part('br.light'): m.box(.05, .03, .16, ch=0, col=(1, .35, .12), glow=.8, mat='lamp')
    with m.at(0, -1.27, 0, rx=math.pi / 2), m.part('br.rib'):
        m.lathe([(4.2, 0), (.01, 0)], 48, col=(.16, .17, .19), mat='metal')
    for k in range(40):
        x, z = m.r.uniform(-3.6, 3.6), m.r.uniform(-3.6, 3.4)
        if x * x + z * z < 14:
            with m.at(x, -1.25, z), m.part('br.pipe'): m.box(.5, .02, .5, ch=0, col=(.24, .25, .27), mat='metal')
    names = dict(VAEL='br.science', ZURI='br.comms', MUIR='br.engine', DOC='br.medical', SAYER='sense.tele')
    tint = dict(VAEL=(.35, .75, 1), ZURI=(.75, .5, 1), MUIR=(1, .6, .2), DOC=(.3, 1, .6), SAYER=(1, .85, .5))
    for who, (x, z) in CREW.items():
        a = math.atan2(z, x); o = np.array([math.cos(a), 0, math.sin(a)]); key = names[who]; c = tint[who]
        with m.at(x + o[0] * .62, -.62, z + o[2] * .62, ry=-a + math.pi / 2):
            pass
        # console sits between the crew member and the wall
        with m.at(x + o[0] * .75, -.55, z + o[2] * .75, ry=-a - math.pi / 2):
            with m.part(key):
                m.box(1.5, .75, .5, col=(.27, .28, .30))
                with m.at(0, .45, -.05, rx=.5):
                    m.box(1.42, .06, .55, col=(.12, .13, .15))
                    for q in range(5):
                        with m.at(-.56 + q * .28, .035, -.1): m.box(.24, .02, .22, ch=0, col=c, glow=(.45, .8, .3, .65, .5)[q], mat='screen')
                    for q in range(22):
                        with m.at(-.63 + (q % 11) * .126, .05, .12 + .1 * (q // 11)): m.box(.07, .04, .055, ch=0, col=c if m.r.random() < .3 else (.5, .5, .5), glow=.8 if m.r.random() < .3 else 0, mat='lamp')
            with m.part('br.console'):
                with m.at(0, 1.05, -.2, rx=.12):
                    m.box(1.15, .62, .05, col=(.10, .11, .13)); m.box(1.06, .52, .07, ch=0, col=tuple(v * .55 for v in c), glow=.33, mat='screen')
        with m.at(x, -.75, z, ry=-a + math.pi / 2), m.part('br.seat'):
            m.box(.62, .12, .55, col=(.18, .18, .2), mat='cloth'); m.beam((0, 0, 0), (0, -.5, 0), .09, 8, col=STEEL, mat='metal')
            with m.at(0, .22, .28, rx=-.1): m.box(.58, .44, .1, col=(.2, .2, .22), mat='cloth')
    with m.at(0, -.62, -1.5), m.part('br.helm'):
        m.beam((0, -.6, 0), (0, 0, 0), .08, 10, col=STEEL, mat='metal'); m.tube([(-.3, .22, 0), (-.28, .02, 0), (0, -.02, 0), (.28, .02, 0), (.3, .22, 0)], .035, 8, col=DARK, mat='dark')
        with m.at(0, .02, .03): m.box(.16, .1, .05, col=(.2, .2, .22)); m.box(.1, .05, .07, ch=0, col=(.4, 1, .7), glow=.8, mat='screen')
    for s in (-1, 1):
        with m.at(s * .42, -.55, -.15), m.part('br.chair'): m.box(.1, .07, .55, col=(.28, .2, .14), mat='cloth'); m.beam((0, -.6, 0), (0, 0, 0), .04, 6, col=STEEL, mat='metal')
    duck(m, .72, -.03, -3.72, .06)
    m.save(ao=26, reach=.9)

def yardhall():
    m = Model('yardhall', 33); R = 60
    curve = lambda z: R - math.sqrt(R * R - min(abs(z), 55) ** 2)
    zs = np.linspace(-52, 14, 34)
    with m.part('hall.arch'):
        for x0, x1, h in ((-7, 7, -1.7),):
            m.surface(lambda u, v: np.array([x1 + (x0 - x1) * v, h + curve(zs[0] + (zs[-1] - zs[0]) * u), zs[0] + (zs[-1] - zs[0]) * u]), 33, 6, col=(.24, .23, .23), mat='metal')
    for z in zs[::2]:
        y = curve(z)
        with m.part('hall.arch'): m.tube([(math.cos(a) * 7.4, y - 1.8 + math.sin(a) * 7.0, z) for a in np.linspace(0, math.pi, 15)], .28, 6, col=(.45, .36, .28), mat='metal')
        with m.part('hall.lamp'):
            for s in (-1, 1): m.beam((s * 2.4, y + 4.7, z - 1.4), (s * 2.4, y + 4.7, z + 1.4), .09, 5, col=(1, .80, .55), glow=1, mat='lamp')
    for i, z in enumerate(np.arange(-46, 8, 6)):
        for s in (-1, 1):
            y = curve(z); c = [(1, .5, .2), (.4, 1, .8), (1, .3, .5), (1, .85, .5), (.5, .7, 1)][(i + (s > 0) * 2) % 5]
            with m.at(s * 6.1, y - .1, z):
                with m.part('hall.shop' if i % 3 else 'hall.door'):
                    m.box(1.6, 3.2, 4.4, col=(.33, .30, .28)); 
                    with m.at(-s * .84, .2, 0): m.box(.1, 1.5, 3.6, ch=0, col=c if i % 3 else (.9, .7, .1), glow=.6 if i % 3 else .1, mat='window' if i % 3 else 'paint')
                    with m.at(-s * 1.1, 1.35, 0): m.box(.7, .1, 4.2, col=c, mat='cloth')
                    if i % 3:
                        for q in range(7):
                            with m.at(-s * .95, -.75 + .0, -1.6 + q * .5): m.box(.3, .3, .3, col=m.r.choice([(.8, .3, .2), (.3, .6, .4), (.9, .8, .5)]))
                with m.at(-s * .6, 2.1, 0), m.part('hall.shop'): m.box(.12, .6, 2.6, ch=0, col=c, glow=.9, mat='lamp')
    with m.at(0, 1.7, -13), m.part('hall.manifest'):
        m.box(6.4, 3.4, .2, col=DARK)
        for r in range(17):
            for q in range(5):
                on = not (r == 9 and q == 3); w = m.r.uniform(.6, 1.0)
                with m.at(-2.5 + q * 1.22, 1.5 - r * .18, .12): m.box(w, .07, .02, ch=0, col=(.55, .85, 1) if on else (1, .35, .1), glow=.85, mat='lamp')
        for s in (-1, 1): m.beam((s * 2.8, -3.4, 0), (s * 2.8, -1.7, 0), .1, 6, col=STEEL, mat='metal')
    for k in range(12):
        x, z = m.r.choice((-1, 1)) * m.r.uniform(2.6, 4.6), m.r.uniform(-26, -4); y = curve(z) - 1.3
        with m.at(x, y, z, ry=m.r.uniform(-.3, .3)), m.part('hall.crate'): m.box(1.1, .8, .8, col=(.78, .80, .76)); m.box(1.14, .1, .84, ch=0, col=(.2, .55, .3)); m.box(.3, .2, .86, ch=0, col=(.5, 1, .6), glow=.5, mat='window')
    m.save(ao=20, reach=3)

def listener():
    """The quiet room and the one who sits in it."""
    m = Model('listener', 40)
    with m.part('port.listener'):
        m.ball(7, 40, col=(.05, .05, .065), mat='cloth')
        with m.at(0, -1.6, 0, rx=math.pi / 2): m.lathe([(5, 0), (.01, 0)], 40, col=(.05, .05, .07), mat='cloth')
        for k in range(150):                    # every voice arrives by one thread
            d = norm(np.array([m.r.gauss(0, 1), abs(m.r.gauss(0, .8)) + .1, m.r.gauss(0, 1)])); e = np.array([0, -.1, -2.8]) + norm(d + np.array([0, .3, 0])) * .62
            c = m.r.choice([WARM, COOL, (1, .5, .6), (.5, 1, .8), (.8, .6, 1)]); m.tube([d * 6.8, d * 3.6 + [0, -.7, -1.2], e], .008, 3, col=c, glow=.6, mat='lamp')
    with m.at(0, -.25, -2.8), m.part('port.listener'):
        SK = (.42, .40, .52)
        m.tube([(0, -1.3, 0), (0, -.8, .06), (0, -.25, 0), (0, .1, -.02), (0, .26, 0)], [.62, .46, .26, .10, .09], 26, col=(.30, .25, .38), mat='cloth')
        with m.at(0, .50, .03): m.ball(.27, 34, sq=(.82, 1.12, .92), col=SK, mat='skin')
        for s in (-1, 1):                         # no eyes to speak of; vast ears, folded like leaves
            def ear(u, v): return np.array([s * (.18 + .52 * math.sin(u * 1.5) * (.35 + .65 * math.sin(v * math.pi))), .52 + (v - .42) * 1.0 * math.sin(u * 1.45 + .15), -.04 - .22 * u * u + .10 * math.sin(v * 7) * u])
            m.surface(ear, 16, 18, col=(.55, .42, .55), mat='skin'); m.surface(lambda u, v: ear(u, 1 - v), 16, 18, col=(.62, .44, .52), mat='skin')
            for q in range(6): m.tube([ear(u, .14 + q * .14) for u in np.linspace(.05, 1, 9)], np.linspace(.014, .004, 9), 5, col=(1, .72, .6), glow=.35, mat='living')
            with m.at(s * .10, .55, .24): m.ball(.034, 12, sq=(1.5, .45, .5), col=(.05, .04, .07), mat='eye')
            m.tube([(s * .26, -.3, .05), (s * .44, -.7, .2), (s * .24, -.95, .5), (s * .05, -.96, .56)], [.10, .085, .06, .045], 12, col=(.30, .25, .38), mat='cloth')
            for f in range(4): m.tube([(s * .05, -.96, .56), (s * (.0 - f * .012), -1.0 - f * .012, .64), (-s * (.04 + f * .01), -1.03, .67)], [.022, .017, .008], 6, col=SK, mat='skin')
        m.tube([(-.05, .37, .245), (0, .362, .262), (.05, .37, .245)], .009, 6, col=(.3, .2, .3), mat='skin')
    m.save(ao=20, reach=1.2)

def coldhall():
    m = Model('coldhall', 42)
    with m.at(0, -1.7, -20, rx=0), m.part('cold.rack'): m.box(3.4, .1, 50, ch=0, col=(.2, .22, .25), mat='metal')
    n = 0
    for z in np.arange(4, -44, -2.5):
        for s in (-1, 1):
            for y in range(4):
                n += 1; hero = abs(z + 3.5) < .1 and s > 0 and y == 1; Y = -1.2 + y * 1.15
                with m.at(s * 2.7, Y, z):
                    with m.part('cold.bed'):
                        m.box(1.8, .85, 2.1, col=(.55, .60, .64))
                        with m.at(-s * .72, .05, 0): m.box(.5, .6, 1.8, ch=.12, col=(.35, .72, .95) if not hero else (1, .78, .5), glow=(.34 if m.r.random() < .92 else .02) if not hero else .85, mat='glass')
                    with m.at(-s * .95, -.32, .5), m.part('cold.plate'): m.box(.03, .12, .5, ch=0, col=(.85, .85, .8) if not hero else (1, .9, .6), glow=.15 if not hero else .8, mat='paint')
                    with m.at(-s * .95, -.3, -.75), m.part('cold.pump'): m.cyl(.09, .24, 10, col=(.7, .2, .15)); m.ball(.03, 6, col=(.3, 1, .5), glow=1, mat='lamp')
            with m.part('cold.rack'): m.beam((s * 1.75, -1.7, z + 1.2), (s * 1.75, 3.1, z + 1.2), .07, 6, col=(.42, .45, .48), mat='metal'); m.beam((-1.75, 3.05, z + 1.2), (1.75, 3.05, z + 1.2), .06, 6, col=(.42, .45, .48), mat='metal')
            with m.part('cold.pipe'):
                m.beam((s * 1.45, 2.9, z), (s * 1.45, 2.9, z - 2.5), .11, 8, col=(.75, .82, .86)); m.beam((s * 1.2, 2.95, z), (s * 1.2, 2.95, z - 2.5), .05, 6, col=(.2, .45, .75))
    m.save(ao=18, reach=1.6)
def town():
    """A roof, a street, a big screen, and a sky that nobody is looking at."""
    m = Model('town', 19); G = -38; BRICK = [(.34, .24, .21), (.30, .29, .31), (.38, .33, .28), (.25, .27, .31)]
    def block(x, z, w, d, top, lit=.5, face=True):
        with m.at(x, (top + G) / 2, z), m.part('town.block'): m.box(w, top - G, d, ch=.3, col=m.r.choice(BRICK)); 
        with m.at(x, top + .4, z), m.part('town.block'): m.box(w + 1, .8, d + 1, ch=.1, col=(.22, .22, .24))
        if m.r.random() < .5:
            with m.at(x + m.r.uniform(-w, w) * .25, top + 2, z), m.part('town.tank'): m.box(4, 3.4, 4, col=(.27, .25, .25))
        n = max(2, int(w / 4.4)); rows = int((top - G) / 4.4)
        with m.part('town.window'):
            for r in range(1, rows):
                for q in range(n):
                    if m.r.random() > lit: continue
                    c = (.52, .70, 1.) if m.r.random() < .72 else (1., .74, .42)
                    with m.at(x + (q - (n - 1) / 2) * w / n, top - r * 4.4 + .6, z + d / 2 + .06): m.box(1.7, 2.0, .1, ch=0, col=c, glow=m.r.uniform(.35, .8), mat='window')
            if abs(x) > 34:                      # the side that faces the street
                s = -1 if x > 0 else 1
                for r in range(1, rows):
                    for q in range(int(d / 5)):
                        if m.r.random() > lit: continue
                        with m.at(x + s * (w / 2 + .06), top - r * 4.4 + .6, z - d / 2 + 3 + q * 5): m.box(.1, 2.0, 1.7, ch=0, col=(.52, .70, 1.), glow=m.r.uniform(.3, .75), mat='window')
    with m.part('town.roof'):
        with m.at(0, -1.75, 3): m.box(20, .4, 13, ch=.05, col=(.23, .22, .23), mat='cloth')
        with m.at(0, -1.12, -3.3): m.box(20, .95, .4, ch=.04, col=(.34, .28, .25))
        with m.at(0, -.60, -3.3): m.box(20.2, .12, .56, ch=.03, col=(.45, .43, .41))
        with m.at(0, (G - 2) / 2, 3): m.box(19, -G - 2, 12, col=(.30, .24, .22))
    with m.part('town.candle'):
        for k in range(9):
            with m.at(-7.6 + k * 1.55 + (k % 3) * .12, -.44, -3.3): m.box(.11, .22, .11, ch=0, col=(.9, .85, .7)); 
            with m.at(-7.6 + k * 1.55 + (k % 3) * .12, -.28, -3.3): m.ball(.035, 8, sq=(1, 1.9, 1), col=(1, .66, .24), glow=.9, mat='lamp')
    with m.at(1.95, -1.5, -2.25), m.part('town.scope'):
        for a in (0, 2.1, 4.2): m.beam((0, .75, 0), (math.cos(a) * .42, 0, math.sin(a) * .42), .025, 6, col=(.45, .33, .2))
        with m.at(0, 1.02, 0, rx=2.25, ry=.35): m.cyl(.13, 1.15, 22, col=(.75, .73, .68)); m.cyl(.145, .08, 22, col=DARK, mat='metal')
        with m.at(.17, .82, .16): m.cyl(.03, .16, 10, col=DARK, mat='metal')
    with m.at(-6.4, .9, .4), m.part('town.tank'):
        with m.at(0, 0, 0, rx=math.pi / 2): m.cyl(1.25, 2.4, 22, col=(.42, .30, .20)); 
        for x, z, a in ring(4, 1.0, .8): m.beam((x, -2.5, z), (x, -1.1, z), .07, 6, col=STEEL, mat='metal')
    for x, z, h in ((-3.9, -2.7, 2.1), (4.6, -2.5, 2.7), (6.4, .5, 1.9)):
        with m.part('town.dish'):
            m.beam((x, -1.5, z), (x, -1.5 + h, z), .03, 6, col=STEEL, mat='metal')
            for q in range(4): m.beam((x - .42 + q * .05, -1.5 + h - q * .16, z), (x + .42 - q * .05, -1.5 + h - q * .16, z), .012, 4, col=STEEL, mat='metal')
    with m.at(0, G - .5, -90), m.part('town.lamp'): m.box(760, 1, 760, ch=0, col=(.045, .045, .055), mat='dark')
    with m.at(-6, -4, -68), m.part('town.block'): m.box(48, 68, 18, ch=.4, col=(.19, .20, .24))
    with m.part('town.screen'):                 # two people in a lit box, eleven storeys high
        with m.at(-6, 8, -58.6): m.box(38, 22, .5, ch=0, col=(.035, .11, .26), glow=.05, mat='lamp')
        for k in range(7):
            with m.at(-23 + k * 5.7, 9, -58.2): m.box(.22, 16, .1, ch=0, col=(.10, .30, .55), glow=.10, mat='lamp')
        with m.at(-6, 16.6, -58.1): m.box(30, .3, .1, ch=0, col=(1, .62, .30), glow=.12, mat='lamp')
        for x0, y0, x1, y1 in ((-25.6, -3.4, 13.6, -3.4), (-25.6, 19.4, 13.6, 19.4), (-25.6, -3.4, -25.6, 19.4), (13.6, -3.4, 13.6, 19.4)): m.beam((x0, y0, -57), (x1, y1, -57), .55, 6, col=(.34, .35, .38), mat='metal')
        with m.at(-6, -1.4, -53.4): m.box(36, 3.6, 1.6, ch=.3, col=(.30, .06, .14)); m.box(36.2, .3, 1.7, ch=0, col=(1, .7, .3), glow=.35, mat='lamp')
    for k in range(9):                           # the street, to either side of the screen and behind it
        block(-150 + k * 36 + m.r.uniform(-4, 4), -112 - m.r.uniform(0, 34), m.r.uniform(24, 31), 24, m.r.uniform(-12, 22), .5)
    for s in (-1, 1):
        for k in range(4): block(s * (50 + 5 * (k % 2)), -44 - k * 36, 26, 31, m.r.uniform(-12, 6 + 4 * k), .5)
    for k in range(13): block(-260 + k * 44, -235 - m.r.uniform(0, 60), 34, 24, m.r.uniform(-14, 26), .38)
    for s in (-1, 1):
        for k in range(6):
            x, z = s * 15 - 6, -8 - k * 9
            with m.part('town.lamp'): m.beam((x, G, z), (x, G + 8, z), .12, 6, col=STEEL, mat='metal'); m.beam((x, G + 8, z), (x - s * 1.8, G + 8.3, z), .1, 5, col=STEEL, mat='metal')
            with m.at(x - s * 1.8, G + 8.1, z), m.part('town.lamp'): m.box(1.1, .2, .5, ch=0, col=(1, .72, .40), glow=.9, mat='lamp')
    with m.part('town.candle'):                 # people practising for the night, one flame each
        for k in range(420):
            x, z = m.r.gauss(-6, 9), m.r.uniform(-50, -6)
            if abs(x + 6) < 19:
                with m.at(x, G + 1.5, z): m.box(.26, .34, .26, ch=0, col=m.r.choice([(1, .62, .24), (1, .74, .40), (1, .55, .30)]), glow=m.r.uniform(.4, 1), mat='lamp')
    m.save(ao=16, reach=14)
ALL = [mine, bridge, yardhall, listener, coldhall, town]
