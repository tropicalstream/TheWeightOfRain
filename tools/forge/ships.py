import math
import numpy as np
from kit import Model, norm, frame
T = 2 * math.pi
STEEL, WHITE, BONE, DARK = (.46, .49, .52), (.80, .80, .77), (.70, .66, .58), (.13, .14, .16)
GOLD, ORANGE, RED, GRN, BLUE = (.95, .66, .25), (.95, .42, .10), (.95, .13, .08), (.15, .95, .35), (.35, .7, 1.)
WARM, COOL = (1., .74, .42), (.55, .82, 1.)
def ring(n, r, phase=0): return [(math.cos(phase + T * i / n) * r, math.sin(phase + T * i / n) * r, phase + T * i / n) for i in range(n)]

def panelled(m, key, prof, seg, n, col=WHITE, gap=.04, th=.10):
    """A hull shell made of separate numbered tiles, with real gaps between them."""
    for (r0, z0), (r1, z1) in zip(prof[:-1], prof[1:]):
        for i in range(n):
            a = T * (i + gap / 2) / n; b = T * (i + 1 - gap / 2) / n; g = (z1 - z0) * gap
            with m.part(key):
                j = m.r.uniform(-.05, .05); c = tuple(max(0, x + j) for x in col); o = m.r.uniform(0, th * .5)
                m.lathe([(r0 - th, z0 + g), (r0 + o, z0 + g), (r1 + o, z1 - g), (r1 - th, z1 - g)], max(2, seg // n), arc=(a, b), col=c)
def handrail(m, pts, h=.35):
    with m.part('truss.rail'):
        m.tube(pts, .05, 5, col=(.95, .75, .1))
def quad(m, x, y, z, rz):
    with m.at(x, y, z, rz=rz), m.part('rcs.quad'):
        m.box(.9, .7, 1.1, col=BONE)
        for dx, dz, ry in ((0, .8, 0), (0, -.8, math.pi), (.75, 0, math.pi / 2)):
            with m.at(dx, 0, dz, ry=ry): m.lathe([(.12, -.25), (.32, .3), (.28, .3), (.10, -.2)], 10, col=(.3, .27, .25), mat='metal')
def lampat(m, key, x, y, z, c, r=.18):
    with m.at(x, y, z), m.part(key): m.ball(r, 8, col=c, glow=1, mat='lamp')

def opus():
    m = Model('opus')
    # armour: five sheets with stand-off gaps
    for i in range(5):
        with m.at(0, 0, -60 + i * .85), m.part('shield.nose'):
            r = 6.4 + i * .34; m.lathe([(1.2, -.5), (r * .7, -.12), (r, .25), (r, .33), (r * .7, -.02), (1.2, -.4)], 40, col=(BONE, STEEL, GOLD, STEEL, WHITE)[i], mat='foil' if i == 2 else 'paint')
            for x, y, a in ring(8, r * .8, i * .2): m.beam((x, y, 0), (x, y, .85), .07, 5, col=STEEL, mat='metal')
    with m.at(0, 0, -60.6), m.part('sense.lidar'):
        m.cyl(1.25, 1.1, 20, col=DARK, mat='dark')
        for x, y, a in ring(6, .72): 
            with m.at(x, y, -.6): m.ball(.24, 10, col=(1, .15, .1), glow=.9, mat='lamp')
    # storm shelter, bridge and its water jacket
    with m.at(0, 0, -50.5):
        with m.part('tank.water'): m.lathe([(3.4, -4.4), (4.3, -3.6), (4.3, 3.6), (3.4, 4.4)], 32, col=(.2, .42, .55), mat='glass', cap=True)
        with m.part('br.rib'):
            for z in np.linspace(-3.6, 3.6, 7):
                with m.at(0, 0, z): m.torus(3.6, .12, 32, 6, col=STEEL, mat='metal')
        panelled(m, 'hull.panel', [(4.3, -4.8), (4.75, -3.6), (4.75, 0), (4.75, 3.6), (4.2, 4.9)], 48, 16)
        for i in range(8):
            a = math.pi * (.14 + .72 * i / 7)
            with m.at(math.cos(a) * 4.72, math.sin(a) * 4.72, -2.4, rz=a - math.pi / 2), m.part('bridge.dome'):
                m.box(1.35, .42, 1.7, col=STEEL, mat='metal'); m.box(1.05, .5, 1.35, ch=.05, col=WARM, glow=.85, mat='window')
        for i in range(24):
            a = T * i / 24
            with m.at(math.cos(a) * 4.8, math.sin(a) * 4.8, m.r.choice([.6, 2.2, 2.9]), rz=a - math.pi / 2), m.part(m.r.choice(['hull.hatch', 'hull.vent', 'hull.hatch'])):
                m.box(.8, .14, .55, col=BONE); m.box(.5, .2, .1, col=ORANGE); m.box(.1, .2, .4, col=DARK)
    # survey telescope and star trackers
    with m.at(0, 5.7, -48.5, rx=0):
        with m.part('sense.tele'):
            m.lathe([(1.05, 2.4), (1.15, -2.6), (1.02, -2.6), (.95, 2.2)], 28, col=(.25, .26, .29), mat='foil'); m.disc(.95, 1.4, -1, 28, col=(.8, .85, .95), mat='metal')
            m.lathe([(1.2, -2.6), (1.9, -4.2), (1.86, -4.2), (1.16, -2.6)], 28, arc=(.3, math.pi - .3), col=GOLD, mat='foil')
            for a in (0, T / 3, 2 * T / 3): m.beam((0, 0, -2.3), (math.cos(a), math.sin(a), -2.3), .04, 4, col=DARK)
    for sx in (-1, 1):
        with m.at(sx * 3.4, 3.9, -47, rz=-sx * .7), m.part('nav.star'): m.box(.7, .8, .9, col=DARK); m.lathe([(.2, .4), (.34, 1.0), (.3, 1.0)], 12, col=DARK, mat='dark')
    # docking
    with m.at(0, -4.9, -51, rx=math.pi / 2), m.part('dock.collar'):
        m.lathe([(1.5, -.3), (1.7, .5), (1.7, 1.1), (1.25, 1.1), (1.25, .2)], 28, col=STEEL, mat='metal')
        for x, y, a in ring(12, 1.48):
            with m.at(x, y, 1.2, rz=a): m.box(.22, .16, .3, col=GOLD, mat='metal')
    lampat(m, 'dock.light', -1.9, -5.8, -51, RED); lampat(m, 'dock.light', 1.9, -5.8, -51, GRN)
    # habitat ring: 13.6 m at five turns a minute
    with m.spin((0, 0, 1), (0, 0, -36), T / 12), m.at(0, 0, -36):
        R = 13.6
        with m.part('hab.ring'): m.torus(R, 1.75, 96, 14, col=(.55, .56, .56), sq=1.25)
        n = 36
        for i in range(n):
            a = T * i / n
            with m.at(math.cos(a) * R, math.sin(a) * R, 0, rz=a):
                with m.part('hull.panel'): m.box(.16, 2.05, 3.0, col=(WHITE, BONE, WHITE)[i % 3], ch=.03) if False else None
                with m.part('hull.panel'):
                    with m.at(1.82, 0, 0): m.box(.22, 2.12, 2.9, col=(WHITE, (.74, .74, .72), BONE)[i % 3])
                for sz in (-1, 1):
                    with m.at(.15, 0, sz * 2.24), m.part('hab.window' if i % 6 else 'hull.hatch'):
                        m.box(1.5, 1.7, .2, col=STEEL, mat='metal')
                        if i % 6:
                            for dy in (-.45, .45):
                                lit = m.r.random() < .78
                                with m.at(.1, dy, sz * .1): m.box(.62, .6, .12, ch=.02, col=m.r.choice([WARM, WARM, (1, .85, .62), (.6, .85, 1), (1, .5, .75)]) if lit else (.03, .04, .06), glow=.9 if lit else 0, mat='window')
                        else: m.box(.9, .9, .34, col=ORANGE)
                if i % 4 == 0:
                    with m.at(-1.85, 0, 0), m.part('hab.ring'): m.box(.3, .5, 3.2, col=DARK)
        for x, y, a in ring(4, 1, T / 8):
            with m.part('hab.spoke'):
                m.beam((x * 2.4, y * 2.4, 0), (x * 12, y * 12, 0), .62, 14, col=WHITE)
                m.beam((x * 2.4, y * 2.4, 1.0), (x * 12, y * 12, .9), .10, 6, col=(.3, .8, .4)); m.beam((x * 2.4, y * 2.4, -1.0), (x * 12, y * 12, -.9), .10, 6, col=(.7, .7, .7))
                for k in range(2, 12): 
                    with m.at(x * k, y * k, 0, rz=a): m.box(.14, 1.5, 1.5, col=STEEL, mat='metal')
            for k in (.33, .66):
                with m.part('truss.rail'): m.beam((x * 12 * k - y, y * 12 * k + x, .7), (x * 12 * k + y, y * 12 * k - x, .7), .05, 4, col=(.95, .75, .1))
        for i in range(48):
            a = T * i / 48; b = T * (i + 1) / 48
            with m.part('truss.rail'): m.beam((math.cos(a) * 15.75, math.sin(a) * 15.75, 1.2), (math.cos(b) * 15.75, math.sin(b) * 15.75, 1.2), .05, 4, col=(.95, .75, .1))
        with m.part('hab.hub'):
            m.cyl(2.6, 3.0, 28, col=BONE)
            for x, y, a in ring(16, 2.65):
                with m.at(x, y, 0, rz=a): m.box(.2, .5, 2.4, col=(.6, .35, .2), mat='metal')
    with m.spin((0, 0, 1), (0, 0, -31), -T / 4), m.at(0, 0, -31), m.part('hab.counter'):
        m.torus(3.9, .55, 40, 8, col=DARK, mat='metal', sq=1.6); m.cyl(1.4, 1.2, 20, col=STEEL, mat='metal')
        for x, y, a in ring(6, 3.6): m.beam((x * .3, y * .3, 0), (x, y, 0), .18, 6, col=STEEL, mat='metal')
    for z in (-41.5, -30.0):
        with m.at(0, 0, z), m.part('hab.hub'): m.cyl(2.0, 1.4, 24, col=STEEL, mat='metal')
    # spine
    with m.part('truss.spine'): m.truss((0, 0, -45), (0, 0, 33), 1.7, 30, .10, col=(.62, .62, .60), mat='metal')
    for i, (dx, dy, c) in enumerate(((.95, 0, (.2, .2, .22)), (-.95, 0, (.5, .2, .1)), (0, .95, (.15, .3, .5)))):
        with m.part('truss.duct'):
            m.beam((dx, dy, -28), (dx, dy, 32), .26, 8, col=c)
            for z in range(-26, 32, 3):
                with m.at(dx, dy, z): m.box(.7, .7, .18, col=STEEL, mat='metal')
    # hangar
    with m.at(0, -4.2, -24):
        with m.part('bay.door'):
            m.box(6.4, 4.6, 8.4, col=WHITE); m.box(4.8, 3.2, 8.7, col=DARK)
            for i in range(5):
                with m.at(-2 + i, -2.36, 0): m.box(.42, .12, 7.4, ch=.02, col=(.95, .7, .1) if i % 2 else DARK)
        for sx in (-1, 1):
            for k in range(4):
                with m.at(sx * 3.24, .5, -3 + k * 2), m.part('hull.hatch'): m.box(.16, 1.5, 1.3, col=BONE); m.box(.24, .3, .3, col=ORANGE)
        lampat(m, 'dock.light', -3.2, -2.5, -4.3, RED); lampat(m, 'dock.light', 3.2, -2.5, -4.3, GRN)
        with m.part('bay.arm'):
            p = [(3.3, -.5, 3), (5.6, 1.1, 3), (6.3, .5, -1.2), (5.9, -1.2, -4.8), (5.2, -2.1, -5.9)]
            for a, b in zip(p[:-1], p[1:]): m.beam(a, b, .2, 8, col=WHITE)
            for q in p[:-1]:
                with m.at(*q): m.ball(.36, 12, col=ORANGE)
            for s in (-1, 1): m.beam(p[-1], (p[-1][0] + s * .35, p[-1][1] - .6, p[-1][2] - .7), .08, 5, col=STEEL, mat='metal')
    # tanks: three banks, round because round is light
    for bank, z in enumerate((-17.5, -7.5, 2.5)):
        for i in range(3):
            a = T * i / 3 + math.pi / 2 + bank * T / 6; x, y = math.cos(a) * 5.6, math.sin(a) * 5.6
            with m.at(x, y, z):
                with m.part('tank.fuel'): m.ball(3.75, 28, col=(.82, .80, .74))
                with m.part('foil.wrap'):
                    m.lathe([(3.82 * math.sin(t), -3.82 * math.cos(t)) for t in np.linspace(.35, 1.25, 7)], 28, col=GOLD, mat='foil'); m.lathe([(3.82 * math.sin(t), -3.82 * math.cos(t)) for t in np.linspace(1.9, 2.8, 7)], 28, col=GOLD, mat='foil')
                with m.part('hull.hatch'):
                    with m.at(math.cos(a) * 3.8, math.sin(a) * 3.8, 0, rz=a): m.cyl(.7, .3, 12, col=STEEL)
                for q in (-1.3, 1.3):
                    with m.at(0, 0, q), m.part('truss.spine'): m.torus(math.sqrt(3.75 ** 2 - q * q) + .06, .09, 36, 6, col=STEEL, mat='metal')
            with m.part('tank.valve'):
                for q in (-1.3, 1.3): m.beam((x * .22, y * .22, z + q * 2), (x * .55, y * .55, z + q), .16, 6, col=STEEL, mat='metal')
                m.tube([(x * .4, y * .4, z), (x * .25, y * .25, z + .8), (x * .2, y * .2, z + 4)], .2, 8, col=(.7, .72, .75), mat='metal')
                with m.at(x * .3, y * .3, z + .6): m.cyl(.42, .5, 10, col=RED); m.cyl(.3, .9, 8, col=STEEL, mat='metal')
        for i in range(3):
            a = T * i / 3 + math.pi / 2 + bank * T / 6 + T / 6; x, y = math.cos(a) * 3.8, math.sin(a) * 3.8
            for q in (-1, 1):
                with m.at(x + q * -math.sin(a) * .95, y + q * math.cos(a) * .95, z), m.part('tank.gas'):
                    m.lathe([(.05, -2.6), (.6, -2.3), (.8, -1.8), (.8, 1.8), (.6, 2.3), (.05, 2.6)], 14, col=(.35, .5, .42)); m.lathe([(.82, -.5), (.82, -.2)], 14, col=ORANGE)
    # dish on its mast, magnetometer boom
    with m.part('sense.dish'):
        m.truss((0, 2, 11), (0, 11, 11), .5, 6, .06, 3, col=STEEL, mat='metal')
        with m.at(0, 12.6, 11, rx=.5):
            m.lathe([(.3, 1.4), (1.6, 1.0), (3.0, .1), (4.1, -1.1), (4.15, -1.0), (3.0, .22), (1.6, 1.12), (.3, 1.52)], 40, col=WHITE)
            for x, y, a in ring(12, 1): m.beam((x * .4, y * .4, 1.6), (x * 3.9, y * 3.9, -.75), .05, 4, col=STEEL, mat='metal')
            for x, y, a in ring(3, 2.6): m.beam((x, y, .4), (0, 0, -3.1), .05, 5, col=DARK)
            with m.at(0, 0, -3.1): m.cyl(.36, .7, 12, col=DARK); m.ball(.2, 8, col=RED, glow=.8, mat='lamp')
    with m.part('sense.boom'):
        m.truss((0, -2, 15), (0, -19, 15), .32, 16, .035, 3, col=STEEL, mat='metal')
        with m.at(0, -19.4, 15): m.box(.7, .9, .7, col=GOLD, mat='foil')
        with m.at(0, -12, 15): m.box(.5, .5, .5, col=GOLD, mat='foil')
    # radiators: edge-on wings, hot at the root
    for s in (-1, 1):
        with m.at(s * 2.2, 0, 18), m.part('rad.hinge'):
            for z in (-6, 0, 6):
                with m.at(0, 0, z): m.cyl(.5, 1.6, 14, col=ORANGE); m.beam((0, 0, 0), (-s * 1.0, 0, 0), .3, 8, col=STEEL, mat='metal')
        for i in range(9):
            x0 = 3.0 + i * 3.5
            with m.part('rad.panel'):
                h = 1 - i / 9
                for z0 in np.arange(-7.5, 7.5, 2.5):
                    with m.at(s * (x0 + 1.65), 0, 18 + z0 + 1.2):
                        m.box(3.3, .07, 2.3, ch=0, col=(1., .35 + .1 * h, .1), glow=h * .8 + .03, mat='radiator')
            with m.part('truss.spine'):
                m.beam((s * x0, .14, 10.4), (s * x0, .14, 25.4), .07, 5, col=STEEL, mat='metal')
        for z in np.arange(10.6, 25.5, 2.5):
            with m.part('rad.loop'): m.tube([(s * 2, 0, z), (s * 34.4, .12, z), (s * 34.4, .12, z + .35), (s * 2, .1, z + .35)], .08, 6, col=(1, .5, .15), glow=.35, mat='radiator')
        lampat(m, 'nav.beacon', s * 34.8, 0, 18, RED if s < 0 else GRN, .3)
    # shadow shield and machinery
    with m.at(0, 0, 33.6), m.part('shield.shadow'):
        m.lathe([(.8, -.9), (4.6, -.5), (5.0, 0), (5.0, .8), (4.6, 1.2), (.8, 1.2)], 40, col=(.33, .33, .36), mat='metal'); m.lathe([(4.9, -.3), (5.15, 0), (5.15, .7), (4.9, 1.0)], 40, col=(.95, .75, .1))
    with m.at(0, 0, 41):
        with m.part('reactor.core'): m.ball(2.5, 28, col=(.6, .85, 1), glow=.9, mat='lamp', sq=(1, 1, 1.5)); m.lathe([(2.9, -4.5), (3.1, -2), (3.1, 2), (2.9, 4.5)], 32, col=(.42, .44, .48), mat='glass')
        for z in np.linspace(-4.2, 4.2, 8):
            with m.at(0, 0, z), m.part('reactor.coil'):
                m.torus(3.55, .4, 40, 8, col=(.62, .36, .2), mat='metal')
                for x, y, a in ring(8, 3.95):
                    with m.at(x, y, 0, rz=a): m.box(.35, .5, .8, col=DARK)
        for x, y, a in ring(4, 5.2, T / 8):
            with m.at(x, y, 0, rz=a), m.part('reactor.inject'):
                m.box(2.6, 1.0, 1.0, col=BONE); 
                with m.at(1.5, 0, 0, ry=math.pi / 2): m.cyl(.65, .6, 14, col=(.6, .36, .2), mat='metal')
                m.tube([(1, .5, 0), (1.4, 1.1, .5), (.4, 1.2, 2.2), (-.8, .4, 3.0)], .11, 6, col=(.15, .15, .17), mat='dark')
        for x, y, a in ring(4, 4.6, 0):
            with m.at(x, y, 1, rz=a), m.part('reactor.turbine'):
                m.lathe([(.2, -2.6), (.7, -2.2), (.95, -1), (.6, 0), (.9, 1), (.75, 2.4), (.3, 2.7)], 18, col=STEEL, mat='metal')
                m.tube([(0, 0, -2.6), (-.4, 0, -4.2), (-1.4, 0, -5.4)], .28, 8, col=(.65, .5, .3), mat='metal')
        for i in range(12):
            a = T * (i + .5) / 12
            with m.at(math.cos(a) * 4.0, math.sin(a) * 4.0, -5.6, rz=a), m.part('power.battery'): m.box(.8, 1.1, 1.0, col=(.2, .3, .42)); m.box(.9, .2, .2, col=ORANGE)
    # engine
    with m.at(0, 0, 52):
        with m.part('drive.nozzle'):
            m.lathe([(1.5, -5.2), (1.3, -4), (2.2, -2), (3.9, 1.0), (5.4, 4.6), (5.25, 4.6), (3.75, 1.1), (2.05, -1.9), (1.1, -4)], 48, col=(.35, .31, .30), mat='metal')
            for x, y, a in ring(24, 1): m.tube([(x * 1.6, y * 1.6, -3.6), (x * 2.5, y * 2.5, -1.7), (x * 4.15, y * 4.15, 1.1), (x * 5.55, y * 5.55, 4.4)], .07, 5, col=(.6, .4, .28), mat='metal')
        for z, r in ((-2.6, 2.5), (-.4, 3.5), (1.8, 4.6), (3.9, 5.5)):
            with m.at(0, 0, z), m.part('drive.ring'):
                m.torus(r, .34, 48, 8, col=(.6, .34, .2), mat='metal')
                for x, y, a in ring(6, r + .4, z):
                    with m.at(x, y, 0, rz=a): m.box(.6, .6, .8, col=DARK)
        for x, y, a in ring(4, 1, T / 8):
            with m.part('drive.gimbal'): m.beam((x * 3.4, y * 3.4, -6), (x * 3.0, y * 3.0, -1.2), .22, 8, col=WHITE); m.beam((x * 3.3, y * 3.3, -4.6), (x * 3.05, y * 3.05, -2), .32, 10, col=STEEL, mat='metal')
    for z, r in ((-45.5, 4.6), (27, 2.4)):
        for x, y, a in ring(4, r + .4, T / 8): quad(m, x, y, z, a)
    for i, z in enumerate(np.arange(-27, 31, 2.6)):
        a = i * 1.7
        with m.at(math.cos(a) * 1.9, math.sin(a) * 1.9, z, rz=a), m.part(('hull.hatch', 'power.battery', 'tank.valve', 'hull.vent')[i % 4]):
            m.box(.8, 1.2, 1.4, col=(BONE, (.2, .3, .42), STEEL, WHITE)[i % 4]); m.box(.95, .3, .5, col=(ORANGE, DARK, RED, DARK)[i % 4])
            m.tube([(.2, .6, .4), (.5, 1.1, .8), (-.4, 1.2, 1.8)], .07, 5, col=DARK, mat='dark')
    handrail(m, [(1.5, 1.5, z) for z in np.arange(-27, 32, 4)]); handrail(m, [(-1.5, 1.5, z) for z in np.arange(-27, 32, 4)])
    with m.at(0, 5.02, -49.4), m.part('hull.text'): m.box(3.4, .1, 1.1, ch=.02, col=(.85, .85, .82)); m.box(2.8, .16, .5, ch=.02, col=(.08, .09, .12))
    lampat(m, 'nav.beacon', 0, 5.1, -46.2, (1, 1, 1), .22); lampat(m, 'nav.beacon', 0, -5.2, 30, (1, 1, 1), .22)
    duck(m, 1.1, 2.1, 8.2, .55)
    m.save()

def duck(m, x, y, z, s):
    with m.at(x, y, z, sc=s), m.part('stow.duck'):
        m.ball(.8, 16, sq=(1, .75, 1.25), col=(1, .8, .1))
        with m.at(0, .85, -.6): m.ball(.5, 14, col=(1, .8, .1))
        with m.at(0, .78, -1.15): m.box(.4, .12, .4, col=ORANGE)
        for d in (-1, 1):
            with m.at(d * .3, 1.0, -.95): m.ball(.09, 8, col=DARK)
def teapot(m, x, y, z, s):
    with m.at(x, y, z, sc=s), m.part('stow.teapot'):
        with m.at(rx=-math.pi / 2): m.lathe([(.5, -.75), (.95, -.5), (1.05, 0), (.8, .55), (.55, .62), (.1, .8), (.16, .95), (.01, 1.05)], 24, col=(.86, .88, .92))
        m.tube([(.9, -.2, 0), (1.4, .1, 0), (1.75, .65, 0)], [.28, .18, .12], 10, col=(.86, .88, .92)); m.tube([(-.85, .45, 0), (-1.5, .5, 0), (-1.5, -.2, 0), (-.95, -.35, 0)], .1, 8, col=(.86, .88, .92))
        with m.at(0, 0, 1.0): m.ball(.2, 10, col=(.2, .4, .8))

def rock(d, amp=.16, s=1.7, seed=0):
    """Smooth lumpy field from a few sine octaves, stable for any direction."""
    o = np.ones(len(d)); g = np.random.default_rng(seed)
    for k in range(5):
        for _ in range(4):
            w = g.normal(size=3) * s * 1.9 ** k; o += amp * .5 / 1.75 ** k * np.sin(d @ w + g.uniform(0, 7))
    return o

def umbra():
    """310 metres of ancient ice. The crust is a shell with a real wound in it, so the inside can be read."""
    m = Model('umbra', 41); w = lambda d: rock(d, .15, 1.6, 7)
    from kit import CODEX
    # crust in plates, one sector missing
    seg = 72; R = 36
    t = np.linspace(0, math.pi, R + 1); p = np.linspace(0, T, seg + 1)
    P = lambda i, j: np.array([math.sin(t[i]) * math.cos(p[j]), math.cos(t[i]), math.sin(t[i]) * math.sin(p[j])])
    D = np.array([[P(i, j) for j in range(seg + 1)] for i in range(R + 1)]); W = w(D.reshape(-1, 3)).reshape(R + 1, seg + 1)
    cr = np.random.default_rng(3); craters = [(norm(cr.normal(size=3)), cr.uniform(.12, .34)) for _ in range(26)]
    for c, r in craters:
        a = np.arccos(np.clip(D @ c, -1, 1)) / r; W -= np.where(a < 1.25, .10 * r * 2.4 * (np.cos(np.clip(a, 0, 1.25) * math.pi / 1.25) * .8 - .2), 0)
    V = D * W[..., None] * 142 * np.array([1.12, .82, .95])
    wound = norm([.55, .25, -.8])
    for bi in range(0, R, 6):
        for bj in range(0, seg, 6):
            f = []
            for i in range(bi, bi + 6):
                for j in range(bj, bj + 6):
                    c = norm(D[i, j] + D[i + 1, j + 1])
                    if c @ wound > .80 + .05 * math.sin(i * 2.1 + j * 1.7): continue
                    q = lambda a, b: a * (seg + 1) + b
                    f += [[q(i, j), q(i, j + 1), q(i + 1, j + 1)], [q(i, j), q(i + 1, j + 1), q(i + 1, j)]]
            if not f: continue
            cen = V[bi:bi + 7, bj:bj + 7].reshape(-1, 3).mean(0); hot = max((c @ norm(cen)) for c, r in craters)
            with m.part('ice.crater' if hot > .985 else 'ice.crust'):
                f = np.array(f); u, inv = np.unique(f, return_inverse=True); vv = V.reshape(-1, 3)
                fn = np.gradient(V, axis=0); gn = np.gradient(V, axis=1); n = np.cross(gn, fn).reshape(-1, 3)
                n *= np.sign((n * vv).sum(1))[:, None] + 1e-9
                m.raw(vv[u], inv.reshape(-1, 3), n=n[u], uv=np.c_[(D.reshape(-1, 3)[u] @ [1, .3, .2]) * 142, (D.reshape(-1, 3)[u] @ [.1, 1, .4]) * 142], col=(.085, .078, .074), mat='soot')
                m.raw(vv[u] * .955, inv.reshape(-1, 3)[:, ::-1], n=-n[u], col=(.05, .045, .045), mat='soot')
    with m.part('ice.core'): m.ball(122, 56, sq=(1.12, .82, .95), warp=lambda d: w(d) * .97 - .30 * np.clip((d @ wound - .72) / .28, 0, 1) ** .7, col=(.45, .68, .78), mat='ice')
    for i in range(6):
        d = norm(wound + np.random.default_rng(i).normal(size=3) * .28)
        with m.at(*(d * 84)), m.part('ice.void'): m.ball(9 + i * 2, 16, col=(.3, .6, .8), glow=.12, mat='ice')
    c = wound * 72
    with m.at(*c):
        F = frame(wound)
        with m.part('gard.spindle'):
            pts = [tuple(F @ np.array([math.sin(k * .5) * 3, math.cos(k * .43) * 3, -46 + k * 8])) for k in range(12)]
            m.tube(pts, [1.5, 5, 8, 10, 11, 11.5, 11, 9.5, 7.5, 5, 3, 1], 18, col=(.50, .36, .22), mat='grown')
            for k in range(9):
                q = np.array(pts[2 + k]); L = frame(norm(np.array(pts[min(11, 3 + k)]) - q))
                for x, y, a in ring(5, 1, k): m.tube([tuple(q + L @ np.array([x, y, 0]) * r + L[:, 2] * h) for r, h in ((8, 0), (14, 2), (17, 7), (14, 12))], [1.4, 1, .7, .2], 6, col=(.56, .40, .24), mat='grown')
        for k in range(40):
            g = np.random.default_rng(100 + k); d = norm(g.normal(size=3) + wound * .4); a = d * 9; pts = [a]
            for h in range(8): d = norm(d + g.normal(size=3) * .35); pts.append(pts[-1] + d * 8.5)
            with m.part('gard.root'): m.tube(pts, np.linspace(1.1, .12, 9), 5, col=(.75, .55, .30), glow=.25, mat='grown')
    for i in range(14):
        d = norm(np.random.default_rng(60 + i).normal(size=3)); r = 142 * float(w(d[None])[0])
        F = frame(d * np.array([1 / 1.12, 1 / .82, 1 / .95])); q = d * r * np.array([1.12, .82, .95]) * 1.0
        with m.part('gard.jet'):
            m.tube([tuple(q - F[:, 2] * 6), tuple(q + F[:, 2] * 1), tuple(q + F[:, 2] * 4)], [4.6, 3.6, 2.4], 10, col=(.4, .28, .17), mat='grown')
    m.save()

def craftbits(m, n, key_col, R):
    pass

def yard():
    """Ceres Yard. The wheel is 318 m in radius: one turn a minute for a third of a g."""
    m = Model('yard', 12); R = 318
    with m.spin((0, 0, 1), (0, 0, 0), T / 60):
        with m.part('spin.ring'): m.torus(R, 26, 144, 14, sq=1.3, col=(.40, .38, .36))
        N = 72
        for i in range(N):
            a = T * i / N; pink = i % 9 in (3, 4)
            with m.at(math.cos(a) * R, math.sin(a) * R, 0, rz=a):
                with m.part('hull.panel'):
                    with m.at(26.5, 0, 0): m.box(3, 25, 50, col=((.62, .60, .55), (.5, .5, .5), (.66, .55, .42))[m.r.randrange(3)])
                if pink:
                    with m.part('farm.ring'):
                        with m.at(-22, 0, 0): m.lathe([(16, -28), (18, -20), (18, 20), (16, 28)], 14, arc=(math.pi / 2, math.pi * 1.5), col=(.95, .30, .62), glow=.55, mat='green')
                        for z in range(-24, 25, 8):
                            with m.at(-23, 0, z): m.torus(18, .7, 14, 5, arc=(math.pi / 2, math.pi * 1.5), col=STEEL, mat='metal')
                elif i % 9 == 7:
                    with m.part('hull.dome'):
                        with m.at(-24, 0, 0): m.ball(15, 20, sq=(1.1, 1, 1), col=(.35, .75, .6), glow=.35, mat='green')
                        for z in (-9, 0, 9):
                            with m.at(-24, 0, z): m.torus(15, .6, 24, 5, col=STEEL, mat='metal')
                else:
                    with m.at(-25, 0, 0), m.part('yard.tank' if i % 9 == 1 else 'hull.panel'):
                        for z in (-18, -6, 6, 18):
                            with m.at(0, m.r.uniform(-6, 6), z): m.box(m.r.uniform(5, 15), m.r.uniform(9, 18), 10, col=(.5, .48, .46) if i % 9 != 1 else (.75, .73, .68))
                for sz in (-1, 1):
                    for row in range(4):
                        for k in range(3):
                            with m.at(-16 + row * 9, -8 + k * 8, sz * (33.2 - abs(row - 1.5) * 1.7)), m.part('yard.window'):
                                on = m.r.random() < .66; m.box(3.6, 4.6, 1.4, ch=.1, col=m.r.choice([WARM, WARM, (1, .86, .66), COOL, (1, .55, .7)]) if on else (.03, .035, .05), glow=.95 if on else 0, mat='window')
        for x, y, a in ring(6, 1):
            with m.part('spin.spoke'):
                m.beam((x * 40, y * 40, 0), (x * 294, y * 294, 0), 8, 16, col=(.6, .59, .56))
                for k in range(3): m.beam((x * 40, y * 40, (k - 1) * 13), (x * 292, y * 292, (k - 1) * 9), 1.5, 6, col=((.3, .75, .4), (.7, .7, .7), (.8, .45, .15))[k])
            for d in range(60, 290, 18):
                with m.at(x * d, y * d, 0, rz=a), m.part('spin.spoke'): m.box(2.4, 21, 26, col=STEEL, mat='metal')
                for sz in (-1, 1):
                    with m.at(x * d + 0, y * d, sz * 8.2, rz=a), m.part('yard.window'): m.box(4, 3, 1, ch=.05, col=WARM, glow=.8, mat='window')
        for k in range(36):
            a, b = T * k / 36, T * (k + 1) / 36
            for z in (-20, 20):
                with m.part('yard.truss'): m.beam((math.cos(a) * 180, math.sin(a) * 180, z), (math.cos(b) * 180, math.sin(b) * 180, z), 1.3, 5, col=STEEL, mat='metal'); m.beam((math.cos(a) * 180, math.sin(a) * 180, z), (math.cos(b) * 180, math.sin(b) * 180, -z), .8, 4, col=STEEL, mat='metal')
        with m.part('spin.bearing'): m.cyl(44, 62, 40, col=(.55, .52, .48))
    for z in (-38, 38):
        with m.at(0, 0, z), m.part('spin.bearing'):
            m.torus(40, 5, 56, 10, col=(.62, .36, .2), mat='metal')
            for x, y, a in ring(24, 46):
                with m.at(x, y, 0, rz=a): m.box(5, 6, 9, col=DARK)
    # the still spindle: slips, cranes and driver
    with m.part('yard.truss'): m.truss((0, 0, 40), (0, 0, 470), 26, 26, 1.1, col=(.62, .56, .50), mat='metal'); m.truss((0, 0, -40), (0, 0, -240), 22, 14, 1.1, col=(.62, .56, .50), mat='metal')
    for i, z in enumerate(range(80, 460, 62)):
        for s in (-1, 1):
            with m.at(s * 78, 0, z):
                with m.part('dock.slip'):
                    for q in (-22, 0, 22):
                        with m.at(0, 0, q): m.torus(30, 1.3, 32, 6, arc=(-.6 if s < 0 else math.pi - .6 - 1.9 + 1.9, T - 1.2 if s < 0 else math.pi + T - 1.2 - .0), col=(.72, .5, .15), mat='metal')
                    for x, y, a in ring(6, 30): m.beam((x, y, -24), (x, y, 24), .8, 5, col=STEEL, mat='metal')
                    m.beam((-s * 52, 0, 0), (-s * 30, 0, 0), 3, 8, col=STEEL, mat='metal')
                if (i + (s > 0)) % 3:      # a hull being born
                    with m.part('ship.hull'):
                        m.lathe([(2, -40), (9, -32), (13, -14), (13, 18), (8, 34)], 24, col=(.35, .35, .36) if i % 2 else (.6, .3, .2))
                        for q in range(-30, 34, 8): 
                            with m.at(0, 0, q): m.torus(13.6 if abs(q) < 20 else 10, .6, 24, 5, col=STEEL, mat='metal')
                    for q in range(5): lampat(m, 'dock.crane', m.r.uniform(-15, 15), m.r.uniform(8, 16), m.r.uniform(-30, 30), (.7, .85, 1), 1.0)
                lampat(m, 'dock.berth', 0, 34, -26, BLUE if (i == 4 and s > 0) else GRN if i % 2 else (1, .6, .1), 2.4)
    for z in (130, 260, 390):
        with m.at(0, 0, z), m.part('dock.crane'):
            for s in (-1, 1):
                m.beam((0, s * 20, 0), (0, s * 88, 0), 3, 8, col=(.9, .6, .1)); m.beam((0, s * 88, 0), (s * 40, s * 66, 14), 2, 6, col=(.9, .6, .1))
                with m.at(0, s * 88, 0): m.ball(5, 14, col=STEEL, mat='metal')
                with m.at(0, s * 40, 5): m.box(9, 9, 9, col=WARM, glow=.6, mat='window')
    with m.at(0, 0, -150), m.part('slag.launch'):
        m.beam((-240, 0, 0), (240, 0, 0), 3.2, 8, col=STEEL, mat='metal')
        for x in range(-230, 231, 20):
            with m.at(x, 0, 0, ry=math.pi / 2): m.torus(9, 2, 20, 6, col=(.62, .36, .2), mat='metal')
    for s in (-1, 1):
        with m.at(s * 60, 40, -150), m.part('ore.hopper'): m.lathe([(8, -26), (26, 0), (26, 24)], 6, col=(.42, .34, .28)); m.lathe([(24, 24), (4, 27)], 12, col=(.3, .25, .2), mat='soot')
        for k in range(3):
            with m.at(s * (56 + k * 26), -40, -205), m.part('yard.tank'): m.ball(12, 20, col=WHITE); m.torus(12.3, .8, 28, 5, col=STEEL)
        for k in range(5):
            with m.at(s * (55 + k * 52), 0, -262, rx=.35), m.part('solar.wing'): m.box(48, 86, 1.2, ch=.1, col=(.12, .2, .42), mat='cell'); m.beam((-24, 0, 1.2), (24, 0, 1.2), 1.2, 6, col=STEEL, mat='metal')
    with m.at(0, 47, 60), m.part('yard.sign'): m.box(40, 14, 2, col=DARK); [m.raw([[x, y, 1.2], [x + w, y, 1.2], [x + w, y + 1.4, 1.2], [x, y + 1.4, 1.2]], [[0, 1, 2], [0, 2, 3]], col=(1, .62, .15), glow=1, mat='lamp') for x, y, w in [(-18, 4 - k * 3.2, 12 + 5 * (k % 3)) for k in range(4)] + [(4, 4 - k * 3.2, 9) for k in range(4)]]
    with m.at(0, 0, 474), m.part('dock.collar'):
        m.lathe([(13, -6), (15, 4), (15, 8), (10, 8), (10, -2)], 32, col=STEEL, mat='metal'); m.box(3, .8, 1, col=GOLD, glow=1, mat='lamp'); m.box(.8, 3, 1, col=GOLD, glow=1, mat='lamp')
        for x, y, a in ring(12, 12.6):
            with m.at(x, y, 8.6, rz=a): m.box(1.6, 1.2, 1.4, col=GOLD, mat='metal')
    lampat(m, 'dock.light', -18, 0, 478, RED, 1.6); lampat(m, 'dock.light', 18, 0, 478, GRN, 1.6)
    teapot(m, 0, 32, 300, 5)
    with m.at(12, 31, 200, sc=3), m.part('stow.mailbox'): m.beam((0, -2, 0), (0, 0, 0), .1, 6, col=(.4, .26, .15)); m.box(.9, .8, 1.6, col=(.2, .35, .7)); 
    with m.at(13.6, 33, 200, sc=3), m.part('stow.mailbox'): m.box(.08, .9, .3, col=RED)
    m.save()

def horn(m, key, base, d, up, L, r, bend, col, mat='grown', seg=14, sec=10, glow=0.):
    F = frame(d, up); pts = []; rr = []
    for k in range(seg + 1):
        t = k / seg; pts.append(np.array(base) + F @ np.array([0, bend * t * t, L * t])); rr.append(r * (1 - t) ** .75 + r * .02)
    with m.part(key): m.tube(pts, rr, sec, col=col, mat=mat, glow=glow)
    return pts

def gate():
    m = Model('gate', 9)
    with m.part('rail.throat'):
        m.lathe([(118, 0), (95, 10), (60, 30), (30, 66), (12, 120), (3, 220)], 72, col=(.05, .06, .10), glow=.10, mat='living'); m.lathe([(3, -220), (12, -120), (30, -66), (60, -30), (95, -10), (118, 0)], 72, col=(.05, .06, .10), glow=.10, mat='living')
    with m.part('rail.thread'): m.beam((0, 0, -900), (0, 0, 900), .8, 6, col=(.75, .9, 1), glow=1, mat='lamp')
    for i in range(12):
        a = T * i / 12; o = np.array([math.cos(a), math.sin(a), 0]); L = 150 + 46 * math.sin(i * 2.4)
        for s in (-1, 1):
            pts = horn(m, 'rail.anchor', o * 122, norm(o * .45 + np.array([0, 0, s])), -o * s, L, 17, 74 * s, (.44, .32, .20))
            for k in (2, 4, 6, 8, 10):
                q, d = pts[k], norm(pts[k + 1] - pts[k]); F = frame(d); r = 17 * (1 - k / 14) ** .75
                with m.part('rail.collar'): m.tube([q - d * 2.4, q - d, q + d, q + d * 2.4], [r * .98, r * 1.13, r * 1.13, r * .98], 14, col=(.62, .45, .26), mat='grown')
                with m.part('rail.lamp'):
                    for j in range(5):
                        v = F[:, 0] * math.cos(j * T / 5) + F[:, 1] * math.sin(j * T / 5)
                        with m.at(*(q + v * r * 1.13)): m.ball(1.3, 8, col=(.45, .85, 1), glow=1, mat='lamp')
        with m.part('rail.collar'): m.tube([tuple(np.array([math.cos(b), math.sin(b), 0]) * (122 + 7 * math.sin((b - a) * 12 / T * math.pi))) for b in np.linspace(a, a + T / 12, 8)], [15, 12, 10, 9, 9, 10, 12, 15], 14, col=(.40, .28, .17), mat='grown')
        for k in range(30):
            b = a + T / 12 * (k + .5) / 30; h = m.r.uniform(1.5, 5)
            with m.at(math.cos(b) * 111.5, math.sin(b) * 111.5, m.r.uniform(-4, 4), rz=b), m.part('rail.tally'): m.box(1.1, .55, h, ch=0, col=(1, .78, .42) if (i, k) != (3, 11) else (.4, 1, .8), glow=.85, mat='lamp')
        for k in range(3):
            horn(m, 'rail.anchor', o * (126 + k * 3) + np.array([0, 0, (k - 1) * 10]), norm(o + np.array([math.sin(k + i), math.cos(i), (k - 1) * .5]) * .4), (0, 0, 1), 40 + 12 * k, 4.5, 18, (.5, .37, .23), seg=8, sec=7)
    for k in range(60):
        a = m.r.uniform(0, T); r = m.r.uniform(190, 330)
        with m.at(math.cos(a) * r, m.r.uniform(-4, 4), math.sin(a) * r), m.part('rail.dust'): m.ball(m.r.uniform(1.5, 6), 8, warp=lambda d: rock(d, .2, 2, k), col=(.7, .75, .78), mat='ice')
    with m.at(40, 128, 8, sc=5), m.part('stow.gnome'):
        with m.at(0, 0, 0, rx=-math.pi / 2): m.lathe([(.45, 0), (.5, .3), (.35, .9), (.26, 1.0)], 14, col=(.2, .35, .75)); m.lathe([(.3, 1.35), (.24, 1.5), (.02, 2.3)], 14, col=RED)
        with m.at(0, 1.2, 0): m.ball(.26, 12, col=(.9, .65, .5))
        with m.at(0, 1.05, .16): m.ball(.24, 12, sq=(1, 1.2, .7), col=(.95, .95, .92))
    m.save()

def plate():
    """One new shell plate, a kettle's weight of steel. Faces +z."""
    m = Model('plate', 5)
    with m.part('keep.shell'):
        m.box(1.25, 1.75, .14, col=(.72, .62, .44)); m.box(.95, 1.45, .20, col=(.60, .58, .52))
        for x in (-1, 1):
            m.beam((x * .62, -.88, .05), (x * .62, .88, .05), .035, 5, col=(1, .62, .22), glow=1, mat='lamp'); m.beam((-.62, x * .88, .05), (.62, x * .88, .05), .035, 5, col=(1, .62, .22), glow=1, mat='lamp')
            for y in (-1, 1):
                with m.at(x * .42, y * .62, .11): m.ball(.06, 8, col=(.3, .3, .32), mat='metal')
    m.save()

def keeper():
    """One of eleven million. An empty chair that learned to fly."""
    m = Model('keeper', 77); C1, C2 = (.55, .46, .34), (.36, .40, .42)
    for i in range(20):                       # patched shell petals around the cradle
        a = T * i / 10 + (i // 10) * T / 20; el = -.35 if i < 10 else .55
        with m.at(math.cos(a) * 2.5 * math.cos(el), 2.5 * math.sin(el) * 1.1, math.sin(a) * 2.5 * math.cos(el), ry=-a, rz=el), m.part('keep.shell'):
            m.box(.16, 1.9, 1.25, col=(C1, C2, (.6, .33, .2), (.62, .6, .52))[m.r.randrange(4)])
            for q in range(3):
                with m.at(.1, m.r.uniform(-.7, .7), m.r.uniform(-.4, .4)): m.box(.1, m.r.uniform(.2, .6), m.r.uniform(.2, .5), col=(C2, C1, BONE)[q])
    with m.part('keep.cradle'):
        with m.at(0, -.2, 0): m.lathe([(.05, -.2), (.7, -.1), (.95, .35), (1.0, .9), (.86, .9), (.8, .4), (.1, .08)], 20, arc=(0, math.pi * 1.35), col=(.75, .28, .2), mat='cloth')
        with m.at(0, -.55, 0): m.box(1.2, .3, 1.1, col=(.8, .34, .24), mat='cloth')
        with m.at(0, .3, .5, rx=.2): m.box(1.1, 1.4, .25, col=(.8, .34, .24), mat='cloth')
        with m.at(0, 1.3, 0): m.ball(.13, 10, col=WARM, glow=1, mat='lamp')
    with m.part('keep.joint'):
        for s in (-1, 1):
            with m.at(0, s * 2.9, 0, rx=math.pi / 2): m.lathe([(.5, -.35), (1.1, -.15), (1.1, .15), (.5, .35)], 6, col=STEEL, mat='metal'); m.torus(.8, .1, 24, 6, col=GOLD, mat='metal')
    for i in range(6):
        a = T * i / 6 + .3; o = np.array([math.cos(a), 0, math.sin(a)]); u = np.array([0, 1, 0]); t = np.cross(o, u)
        p = [o * 2.5 - u * .5, o * 4.1 + u * (.9 if i % 2 else -1.3), o * 5.6 - u * .4 + t * .5, o * 6.7 - u * .9 + t * .2]
        with m.part('keep.hands'):
            for k, (q, r) in enumerate(zip(p[:-1], p[1:])): m.beam(q, r, .2 - k * .045, 8, col=C2, mat='metal'); m.beam(q + u * .2, r + u * .14, .045, 5, col=(.6, .35, .2), mat='metal')
            for k, q in enumerate(p[:-1]):
                with m.at(*q): m.ball(.34 - k * .06, 12, col=GOLD, mat='metal')
            for k in range(4):
                d = norm(o + t * (k - 1.5) * .4 - u * .1); q = p[-1]; e = q + d * .55; m.beam(q, e, .06, 5, col=STEEL, mat='metal'); m.beam(e, e + norm(d - u * .8) * .4, .045, 5, col=BONE, mat='metal')
                if k == i % 4:
                    with m.at(*(e + d * .1)): m.ball(.07, 6, col=(.5, .8, 1), glow=1, mat='lamp')
    with m.at(0, .55, -2.55):
        with m.part('keep.eye'): m.lathe([(.62, .3), (.72, 0), (.6, -.35), (.45, -.3)], 24, col=DARK, mat='metal'); m.ball(.44, 20, col=(1, .62, .2), glow=.75, mat='lamp')
        with m.part('keep.lamp'):
            for x, y, a in ring(9, .86): 
                with m.at(x, y, -.05): m.ball(.06, 6, col=(1, .6, .2) if a < 5 else (1, 1, 1), glow=1, mat='lamp')
    with m.part('keep.ledger'):
        for k in range(26):
            with m.at(0, -1.5 - k * .045, .3, ry=k * .24): m.lathe([(.5, -.0), (1.25, 0), (1.25, .02), (.5, .02)], 6, col=(.78, .76, .72), mat='metal') if False else m.box(2.0, .03, 1.2, ch=0, col=(.78, .77, .72), mat='metal')
    for i in range(3):
        a = T * i / 3 + .8
        with m.part('keep.sail'):
            q = np.array([math.cos(a), .3, math.sin(a)]); m.beam(q * 2.4 + [0, 1.4, 0], q * 7 + [0, 3.4, 0], .07, 5, col=STEEL, mat='metal')
            for k in range(5):
                d = np.array([-math.sin(a), 0, math.cos(a)]); c0 = q * (3 + k * .85) + [0, 1.75 + k * .37, 0]
                m.raw([c0 - d * 1.3, c0 + d * 1.3, c0 + d * 1.25 + q * .78 + [0, .32, 0], c0 - d * 1.25 + q * .78 + [0, .32, 0]], [[0, 1, 2], [0, 2, 3], [0, 2, 1], [0, 3, 2]], col=(.10, .16, .38), mat='cell')
    with m.at(.6, -1.15, -.9, sc=.32), m.part('stow.piano'):
        m.box(2, 1, 1, col=(.7, .1, .12)); 
        for k in range(8):
            with m.at(-.8 + k * .22, .1, -.6): m.box(.19, .1, .5, ch=0, col=(.95, .95, .9))
    m.save(ao=28)

def wayport():
    """A hundred stations that fell in love. A lit mountain, hung upside down over another."""
    m = Model('wayport', 7); PAL = [WARM, (1, .6, .3), (1, .84, .6), COOL, (.4, 1, .75), (1, .4, .62), (.75, .5, 1), (1, .3, .15)]
    def floors(sgn, H, R0):
        y = 0; k = 0
        while y < H:
            t = y / H; r = R0 * (1 - t) ** 1.25 + 7; h = m.r.uniform(7, 16) * (1 - .4 * t); style = m.r.randrange(5); c = m.r.choice(PAL)
            base = m.r.choice([(.30, .29, .32), (.40, .35, .30), (.24, .30, .34), (.42, .40, .38), (.34, .24, .24)]); n = max(5, int(T * r / 11))
            with m.at(0, sgn * (y + h / 2), 0, ry=k * .37):
                with m.part('port.spire'):
                    with m.at(rx=-math.pi / 2): m.lathe([(r * .9, -h / 2), (r, -h / 2 + 1), (r * (.97 if style != 2 else .8), h / 2 - 1), (r * .86, h / 2)], n if style in (0, 3) else 40, col=base, cap=True)
                for i in range(n):
                    a = T * i / n; x, z = math.cos(a) * r, math.sin(a) * r
                    with m.at(x, 0, z, ry=-a):
                        if style == 0:
                            with m.part('port.light'):
                                for q in range(3):
                                    with m.at(.3, (q - 1) * h * .28, 0): m.box(1.1, h * .13, 6.5, ch=0, col=c, glow=.95 if m.r.random() < .75 else .05, mat='window')
                        elif style == 1:
                            with m.part('port.lungs'): 
                                with m.at(1, 0, 0): m.ball(3.6, 14, sq=(1, h / 9, 1), col=c, glow=.55, mat='green')
                            with m.part('port.bridge'): m.torus(3.9, .35, 14, 5, col=STEEL, mat='metal')
                        elif style == 2:
                            with m.part('port.light'): m.beam((.8, -h * .4, 0), (-r * .16, h * .4, 0), .55, 5, col=c, glow=1, mat='lamp')
                            with m.part('port.bridge'): 
                                with m.at(3, -h * .4, 0): m.box(7, .7, 8, col=base); m.box(6, 1.6, .3, col=STEEL)
                        elif style == 3:
                            with m.part('port.berths' if i % 4 == 0 else 'port.light'):
                                with m.at(1.5, 0, 0): m.box(4, h * .7, 5, col=tuple(v * 1.3 for v in base)); m.box(4.4, h * .42, 1.6, ch=0, col=c, glow=.9, mat='window')
                        else:
                            with m.part('port.spire'): m.tube([(0, -h * .5, 0), (3.2, -h * .1, 0), (2.6, h * .3, 0), (-1, h * .55, 0)], [1.2, 1, .7, .4], 6, col=(.5, .4, .3), mat='grown')
                            with m.part('port.light'):
                                with m.at(3.4, 0, 0): m.ball(.9, 8, col=c, glow=1, mat='lamp')
            y += h; k += 1
        return y
    up = floors(1, 235, 92); dn = floors(-1, 300, 108)
    with m.at(0, up, 0), m.part('port.mast'):
        m.beam((0, 0, 0), (0, 90, 0), 2.2, 8, col=STEEL, mat='metal')
        for k in range(7):
            with m.at(0, 12 + k * 12, 0, rx=math.pi / 2): m.torus(10 - k * 1.1, .5, 28, 5, col=PAL[k], glow=1, mat='lamp')
    with m.spin((0, 1, 0), (0, 0, 0), T / 240):
        with m.part('port.ring'):
            for k in range(7):
                with m.at(0, 0, 0, rx=math.pi / 2 + .0): m.torus(168 + k * 9, 1.6, 120, 6, col=((.62, .4, .22), (.5, .5, .52))[k % 2], mat='metal')
            for i in range(84):
                a = T * i / 84
                with m.at(math.cos(a) * 195, 0, math.sin(a) * 195, ry=-a): m.box(66, 3.4, 2.4, col=STEEL, mat='metal')
        for i in range(28):
            a = T * i / 28
            with m.at(math.cos(a) * 232, 0, math.sin(a) * 232, ry=-a):
                with m.part('port.berths'):
                    m.box(9, 8, 11, col=(.4, .36, .33))
                    for f in range(6):
                        b = T * f / 6; m.tube([(5, math.cos(b) * 3, math.sin(b) * 3), (13, math.cos(b) * 11, math.sin(b) * 11), (24, math.cos(b) * 11, math.sin(b) * 11), (31, math.cos(b) * 6, math.sin(b) * 6)], [1.2, 1.0, .7, .25], 6, col=(.55, .4, .28), mat='grown')
                    with m.at(5, 0, 0): m.ball(1.8, 10, col=PAL[i % 8], glow=1, mat='lamp')
                if i % 3: guest(m, i)
                if i % 4 == 1:
                    with m.part('port.crane'): m.beam((0, 4, 0), (0, 26, 0), .9, 6, col=(.9, .6, .1)); m.beam((-6, 26, 0), (24, 22, 0), .7, 6, col=(.9, .6, .1)); m.beam((20, 22, 0), (20, 12, 0), .2, 4, col=DARK)
    for i in range(6):                         # the oldest floor is made of warships
        a = T * i / 6 + .2
        with m.at(math.cos(a) * 96, 0, math.sin(a) * 96, ry=-a - .6), m.part('port.hull'):
            m.lathe([(1, -58), (9, -36), (13, 0), (12, 30), (7, 50)], 10, col=(.20, .21, .23), mat='metal')
            for q in (-20, 6, 26):
                with m.at(0, 13, q): m.cyl(4, 3, 10, col=(.24, .25, .27)); m.beam((0, 1, 0), (0, 4, -16), .9, 6, col=DARK); m.ball(2.4, 8, col=(.2, .7, .25), glow=.25, mat='green')
    with m.at(0, -8, -104):
        with m.part('port.listener'):
            m.box(22, 22, 16, col=(.09, .09, .11)); 
            with m.at(0, 0, -8.3): m.lathe([(4.2, 0), (5.4, -.6), (5.4, .6)], 32, col=(.3, .26, .2), mat='metal'); m.disc(4.2, -.1, -1, 32, col=(.012, .012, .02), mat='window')
        for k in range(46):
            with m.at(m.r.uniform(-9, 9), -9.5 + m.r.uniform(0, 5) * m.r.random(), -9.2 - m.r.random() * 1.4), m.part('port.flower'):
                m.beam((0, -1, 0), (0, 0, 0), .1, 4, col=(.2, .6, .2)); m.ball(m.r.uniform(.4, .8), 7, sq=(1, .6, 1), col=m.r.choice([(1, .4, .6), (1, .85, .3), (.7, .5, 1), (1, 1, 1), (1, .3, .2)]), glow=.35, mat='green')
    for k in range(5):
        with m.at(0, 40 + k * 26, -max(20, 78 - k * 16), ry=.2), m.part('port.sign'): m.box(26 - k * 3, 7, .8, col=DARK); [m.raw([[x, y, -.6], [x + w, y, -.6], [x + w, y + 1, -.6], [x, y + 1, -.6]], [[0, 2, 1], [0, 3, 2]], col=PAL[(k + q) % 8], glow=1, mat='lamp') for q, (x, y, w) in enumerate([(-10 + k, 1.6, 9), (-10 + k, -.4, 14), (-10 + k, -2.4, 6)])]
    with m.at(14, -12, -108.5, sc=2.4), m.part('stow.bicycle'):
        for x in (-1, 1):
            with m.at(x, 0, 0): m.torus(.62, .05, 24, 5, col=DARK, mat='dark'); [m.beam((0, 0, 0), (math.cos(a) * .6, math.sin(a) * .6, 0), .012, 3, col=STEEL, mat='metal') for a in np.arange(0, T, T / 10)]
        for a, b in (((-1, 0, 0), (-.35, .8, 0)), ((-.35, .8, 0), (.7, .85, 0)), ((1, 0, 0), (.65, 1.1, 0)), ((-1, 0, 0), (0, -.05, 0)), ((0, -.05, 0), (-.4, 1.0, 0)), ((0, -.05, 0), (.7, .8, 0)), ((.4, 1.15, .3), (.65, 1.1, 0)), ((.4, 1.15, -.3), (.65, 1.1, 0))): m.beam(a, b, .05, 6, col=(.1, .6, .5))
        with m.at(-.42, 1.04, 0): m.box(.5, .1, .2, col=(.4, .22, .1))
    m.save(ao=16, reach=26)

def guest(m, i):
    """Visiting ships. No two builders agree on anything but the lights."""
    k = i % 5
    with m.at(44, 0, 0, ry=math.pi / 2, sc=.8):
        if k == 0:
            with m.part('ship.hull'): m.lathe([(1, -20), (6, -12), (7, 4), (4, 15)], 8, col=(.5, .28, .18))
            with m.part('ship.drive'): 
                for x, y, a in ring(3, 4): 
                    with m.at(x, y, 17): m.lathe([(1, -3), (2.6, 3), (2.3, 3)], 12, col=DARK, mat='metal')
        elif k == 1:
            with m.part('ship.hull'): m.beam((0, 0, -24), (0, 0, 18), 1.3, 6, col=STEEL, mat='metal')
            for z in range(-20, 16, 7):
                for x, y, a in ring(4, 5, z):
                    with m.at(x, y, z, rz=a), m.part('ship.cargo'): m.box(5, 5, 6, col=m.r.choice([(.7, .35, .12), (.2, .4, .5), (.5, .5, .45), (.55, .15, .15)]))
        elif k == 2:
            with m.part('ship.hull'): m.ball(8, 20, sq=(1.5, .35, 1), col=(.35, .42, .5), mat='metal')
            with m.part('ship.window'): m.torus(10, .4, 40, 5, sq=1, col=COOL, glow=1, mat='lamp') if False else None
            with m.part('ship.window'):
                for x, y, a in ring(16, 1):
                    with m.at(x * 10, .8, y * 6.8): m.ball(.5, 6, col=COOL, glow=1, mat='lamp')
        elif k == 3:
            with m.part('ship.sail'):
                for x, y, a in ring(5, 1, .3): m.raw([[0, 0, 0], [x * 26, y * 26, 6], [math.cos(a + .9) * 24, math.sin(a + .9) * 24, 7]], [[0, 1, 2], [0, 2, 1]], col=(.85, .7, .4), mat='foil')
            with m.part('ship.hull'): m.lathe([(.5, -8), (2.2, -3), (1.5, 6)], 12, col=BONE)
        else:
            with m.part('ship.hull'): m.tube([(0, 0, -18), (0, 3, -8), (0, 0, 2), (0, -3, 12), (0, 0, 20)], [.8, 4, 5, 4, .6], 14, col=(.25, .42, .32), mat='grown')
            with m.part('ship.arm'):
                for s in (-1, 1): m.tube([(s * 3, 0, -6), (s * 9, 2, -12), (s * 6, 0, -20)], [.9, .6, .2], 6, col=(.35, .5, .4), mat='grown')
    for s in (-1, 1): lampat(m, 'ship.light', 44, s * 7, 0, RED if s < 0 else GRN, .9)

def choir():
    m = Model('choir', 31); L = 1100
    def body(t): return np.array([math.sin(t * 3.2) * 40, math.sin(t * 2.1 + .6) * 30, (t - .5) * L])
    def rad(t): return 62 * math.sin(math.pi * min(1, t * .96 + .03)) ** .7 * (1 - .45 * t) + 2
    N = 60; prof = lambda t: rad(t)
    for k in range(12):
        ts = np.linspace(k / 12, (k + 1) / 12, 6); dark = k == 7
        with m.part('choir.scar' if dark else 'choir.spine'): m.tube([body(t) for t in ts], [prof(t) for t in ts], 28, col=(.03, .035, .05) if dark else (.12, .22, .34), glow=0 if dark else .28, mat='living')
    for k in range(40):
        t = .05 + .9 * k / 40; F = frame(body(t + .01) - body(t))
        with m.part('choir.spine'): m.tube([body(t) + F @ np.array([math.cos(a), math.sin(a), 0]) * prof(t) * 1.015 for a in np.linspace(0, T, 25)], .9, 5, col=(.3, .6, .8), glow=.0 if .57 < t < .68 else .5, mat='living')
    for i, t0 in enumerate((.18, .34, .5, .72, .9)):
        for s in (-1, 1):
            S = 330 * (1 - t0 * .55); b = body(t0); F = frame(body(t0 + .01) - b)
            def fin(u, v): return b + F @ np.array([s * (prof(t0) * .8 + u * S), math.sin(u * 2.4 + i) * 60 * u + (v - .5) * 6, (v - .5) * 150 * (1 - u) ** .6 + u * 130])
            with m.part('choir.sail'): m.surface(fin, 20, 8, col=(.16, .34, .52), glow=.22, mat='living'); m.surface(lambda u, v: fin(u, 1 - v), 20, 8, col=(.16, .34, .52), glow=.22, mat='living')
            for q in range(7):
                with m.part('choir.sail'): m.tube([fin(u, q / 6) for u in np.linspace(0, .97, 10)], np.linspace(2.0, .4, 10), 5, col=(.4, .75, .95), glow=.6, mat='living')
    b = body(.06)
    with m.at(*b), m.part('choir.throat'):
        for k in range(9):
            with m.at(0, 0, -20 - k * 9): m.torus(30 + 26 * math.sin(k / 8 * 2.6), 3, 48, 7, col=(1, .62, .32), glow=.7, mat='living')
        for x, y, a in ring(18, 1): m.tube([(x * 26, y * 26, 0), (x * 54, y * 54, -50), (x * 46, y * 46, -96), (x * 24, y * 24, -130)], [1.6, 1.4, 1, .3], 5, col=(1, .7, .4), glow=.6, mat='living')
    for k in range(60):
        t = m.r.uniform(.1, .95); a = m.r.uniform(.2, math.pi - .2); F = frame(body(t + .01) - body(t)); o = F @ np.array([math.cos(a), math.sin(a), 0])
        with m.part('choir.lantern'):
            q = body(t) + o * prof(t); e = q + o * m.r.uniform(12, 34); m.tube([q, (q + e) / 2 + F[:, 2] * 4, e], [.8, .5, .3], 4, col=(.3, .6, .8), glow=.4, mat='living')
            with m.at(*e): m.ball(m.r.uniform(2, 4.2), 10, col=(1, .8, .5), glow=1, mat='lamp')
    for k in range(9):
        t = .3 + k * .05; F = frame(body(t + .01) - body(t)); q = body(t) - F[:, 1] * prof(t) * .9
        with m.at(*q, rx=math.pi / 2), m.part('choir.gut'): m.lathe([(16, 16), (12, 4), (4, -4)], 16, col=(.5, .3, .5), glow=.3, mat='living')
    for k in range(5):
        with m.spin((0, 1, 0), (-190 + k * 80, -130 - 20 * (k % 2), 150 + k * 60), 0), m.at(-190 + k * 80, -130 - 20 * (k % 2), 150 + k * 60), m.part('choir.young'):
            m.tube([(0, 0, -45), (3, 2, -25), (0, 0, 5), (-3, 2, 40)], [2, 11, 9, 1], 14, col=(.2, .4, .55), glow=.45, mat='living')
            for s in (-1, 1): m.raw([[s * 8, 0, -18], [s * 44, 8, 14], [s * 6, 0, 8]], [[0, 1, 2], [0, 2, 1]], col=(.2, .45, .6), glow=.35, mat='living')
    m.save(ao=14)

def chart():
    m = Model('chart', 64); BR = (.62, .46, .24)
    for k in range(7):
        y = -150 + k * 40; r = 44 - k * 4.2
        with m.at(0, y, 0, rx=-math.pi / 2), m.part('chart.keel'): m.lathe([(r, -20), (r * .72, -10), (r * .68, 8), (r * .92, 20)], 12, col=(.26, .25, .27), mat='metal'); m.torus(r + 1, 1.4, 36, 6, col=BR, mat='metal')
        for x, z, a in ring(12, r + .5):
            with m.at(x, y, z, ry=-a), m.part('chart.shelf'):
                m.box(2.2, 9, 5, col=(.30, .24, .18)); 
                with m.at(1.4, 0, 0): m.ball(1.4, 10, col=(1, .7, .3) if m.r.random() < .8 else (.5, .8, 1), glow=.8, mat='lamp')
    for k in range(190):
        a = k * .16; y = -168 + k * 1.45; r = 47 - k * .145
        with m.at(math.cos(a) * r, y, math.sin(a) * r, ry=-a), m.part('chart.stair'):
            m.box(7, .6, 2.6, ch=0, col=(.55, .52, .48)); 
            if k % 2: m.beam((3.2, 0, 0), (3.2, 5, 0), .16, 4, col=BR, mat='metal')
    with m.part('chart.stair'): m.tube([(math.cos(k * .16) * (50.2 - k * .145), -163 + k * 1.45, math.sin(k * .16) * (50.2 - k * .145)) for k in range(190)], .28, 5, col=BR, mat='metal')
    with m.at(0, 128, 0):
        with m.spin((0, 1, 0), (0, 128, 0), T / 70), m.part('chart.loom'):
            for k in range(5):
                with m.at(0, 0, 0, rx=k * .63, ry=k * .8): m.torus(34 - k * 4, 1.0, 64, 6, col=BR, mat='metal')
            for k in range(130):
                d = norm(m.np.normal(size=3)); e = norm(m.np.normal(size=3)); m.beam(d * 29, e * 29, .13, 3, col=(.6, .85, 1) if k % 9 else (1, .5, .3), glow=.75, mat='lamp')
            m.ball(5, 20, col=(.8, .95, 1), glow=1, mat='lamp')
        with m.at(0, 40, 0), m.part('chart.lamp'): m.lathe([(6, -4), (8, 0), (5, 6), (1, 10)], 16, col=BR, mat='metal') ; m.ball(5, 16, col=(1, .95, .8), glow=1, mat='lamp')
    with m.spin((0, 1, 0), (0, 128, 0), 0), m.at(0, 128, 0, rx=math.pi / 2), m.part('chart.clock'):
        for k in range(48):
            a = T * k / 48
            with m.at(math.cos(a) * 66, math.sin(a) * 66, 0, rz=a): m.box(20, 2.2, 8, col=(.7, .7, .74), mat='metal')
        m.torus(56, 1.6, 90, 8, col=BR, mat='metal'); m.torus(76, 1.6, 90, 8, col=BR, mat='metal')
    for s in (-1, 1):
        with m.at(s * 60, 60, 0, rz=s * .2), m.part('chart.shield'):
            for k in range(7): 
                with m.at(s * k * 3, k * 6 - 20, 0): m.box(3, 5.4, 60, col=(.20, .20, .23), mat='metal')
            m.beam((-s * 44, -20, 0), (0, 0, 0), 1.5, 6, col=STEEL, mat='metal')
    with m.at(0, 60, -33), m.part('chart.window'):
        m.box(16, 22, 5, col=BR, mat='metal'); m.box(12.5, 18, 6, ch=.1, col=WARM, glow=.9, mat='window'); m.box(.8, 18, 7, ch=0, col=BR, mat='metal'); m.box(12.5, .8, 7, ch=0, col=BR, mat='metal')
    with m.at(30, -146, -36, sc=4), m.part('stow.whale'):
        m.ball(1, 18, sq=(.75, .7, 1.6), col=(.28, .38, .52)); m.raw([[0, 0, 1.4], [-.9, .3, 2.4], [0, .2, 2.0], [.9, .3, 2.4]], [[0, 1, 2], [0, 2, 1], [0, 2, 3], [0, 3, 2]], col=(.28, .38, .52))
        with m.at(1.6, -.5, 0): m.lathe([(.3, -.3), (.5, .2)], 12, col=WHITE); m.ball(.35, 10, col=(.75, .35, .8), glow=.2)
    m.save(ao=18, reach=20)

def dawn():
    """The Second Dawn: a mile of second-hand plate, and eleven thousand beds."""
    m = Model('dawn', 11)
    with m.at(0, 0, -300), m.part('dawn.shield'): m.lathe([(4, -52), (48, -38), (74, -8), (78, 14), (70, 20)], 40, col=(.20, .27, .32), mat='ice', cap=True)
    for k in range(9):
        z = -250 + k * 46; torn = k in (4, 5)
        with m.at(0, 0, z):
            n = 20
            for i in range(n):
                a = T * i / n
                if torn and .3 < a < 1.5: continue
                with m.at(math.cos(a) * 61, math.sin(a) * 61, 0, rz=a), m.part('dawn.hull'):
                    m.box(3, 18.4, 43, col=m.r.choice([(.40, .41, .43), (.46, .44, .40), (.36, .40, .45), (.48, .36, .30)]))
                    if m.r.random() < .5:
                        with m.at(1.8, m.r.uniform(-5, 5), m.r.uniform(-14, 14)): m.box(2, 6, 9, col=(.5, .5, .48))
                for q in range(6):
                    with m.at(math.cos(a) * 63, math.sin(a) * 63, -18 + q * 7, rz=a), m.part('dawn.lamp'):
                        on = m.r.random() < (.9 if not torn else .45); m.box(.8, 5, 1.6, ch=0, col=(.55, .85, 1) if on else (.3, .03, .02), glow=.9 if on else .3, mat='window')
            with m.part('dawn.berth'):
                for r in (24, 40):
                    m.torus(r, 2.2, 40, 6, col=(.5, .54, .58), mat='metal')
                    for x, y, a in ring(int(r), r):
                        with m.at(x, y, 0, rz=a): m.box(3.2, 3.6, 38, col=(.62, .7, .74)); m.box(3.5, 1.4, 30, ch=0, col=(.4, .8, 1), glow=.45, mat='window')
    with m.part('dawn.wound'):
        for k in range(46):
            a = m.r.uniform(.2, 1.6); z = m.r.uniform(-84, 4); o = np.array([math.cos(a), math.sin(a), 0]); q = o * 58 + [0, 0, z]; e = q + o * m.r.uniform(6, 26) + m.np.normal(size=3) * 7; m.tube([q, (q + e) / 2 + m.np.normal(size=3) * 3, e], [1.0, .7, .2], 5, col=(.42, .30, .25), mat='metal')
        for z in range(-86, 10, 9):
            with m.at(0, 0, z): m.torus(57, 1.1, 18, 5, arc=(.3, 1.5), col=(.5, .42, .36), mat='metal')
    with m.spin((0, 0, 1), (0, 0, 190), T / 40), m.at(0, 0, 190), m.part('dawn.seed'):
        m.lathe([(30, -28), (44, -20), (44, 20), (30, 28)], 24, col=(.45, .5, .36), cap=True)
        for x, y, a in ring(24, 44.5):
            with m.at(x, y, 0, rz=a): m.box(1.6, 3, 34, col=(.6, .9, .4), glow=.35, mat='green')
    with m.at(0, 78, -170), m.part('dawn.bridge'):
        m.box(42, 20, 60, col=(.5, .5, .5)); m.beam((0, -20, 0), (0, -8, 0), 12, 12, col=STEEL, mat='metal')
        for k in range(9):
            with m.at(-16 + k * 4, 2, -30.4): m.box(3.1, 6, 1.4, ch=.1, col=WARM, glow=.9 if k != 4 else .3, mat='window')
    for x, y, a in ring(6, 1):
        with m.at(x * 88, y * 88, 100, rz=a), m.part('dawn.radiator'): m.box(52, .9, 110, ch=0, col=(1, .4, .15), glow=.22, mat='radiator')
        with m.part('dawn.radiator'): m.beam((x * 60, y * 60, 60), (x * 112, y * 112, 60), 1.4, 6, col=STEEL, mat='metal'); m.beam((x * 60, y * 60, 140), (x * 112, y * 112, 140), 1.4, 6, col=STEEL, mat='metal')
    with m.at(0, 0, 250), m.part('dawn.engine'):
        for x, y, a in ring(8, 30): m.beam((x, y, -30), (x * 1.5, y * 1.5, 46), 3, 8, col=STEEL, mat='metal'); m.beam((x, y, -10), (x * 1.3, y * 1.3, 20), 4.6, 10, col=(.65, .55, .2), mat='metal')
        with m.at(0, 0, 52): m.lathe([(2, 0), (62, -8), (66, 0), (62, 8), (2, 6)], 48, col=(.33, .30, .28), mat='metal')
    with m.at(0, -71, -40, rx=math.pi / 2), m.part('dock.collar'): m.box(2.6, .7, .8, col=GOLD, glow=1, mat='lamp'); m.box(.7, 2.6, .8, col=GOLD, glow=1, mat='lamp')
    with m.at(0, -63, -40, rx=math.pi / 2), m.part('dock.collar'): m.lathe([(9, -3), (11, 5), (11, 9), (7.5, 9), (7.5, 1)], 28, col=STEEL, mat='metal')
    for s in (-1, 1): lampat(m, 'dock.light', s * 15, -66, -40, RED if s < 0 else GRN, 2)
    with m.at(-20, 90, -150, rx=.3, sc=5), m.part('stow.record'): m.cyl(1, .06, 36, col=GOLD, mat='metal'); m.torus(.55, .03, 30, 4, col=(.6, .4, .1), mat='metal')
    m.save(ao=16, reach=26)

def orchard():
    """Grown around the light of falling gas. 400,000 km across. Nothing here was ever a machine."""
    m = Model('orchard', 26)
    def grow(p, d, L, r, depth, g):
        pts = [np.array(p, float)]; d = norm(d); n = 7
        for k in range(n): d = norm(d + g.normal(size=3) * .16 + np.array([0, .05, 0])); pts.append(pts[-1] + d * L / n)
        col = (.34 + depth * .05, .23 + depth * .06, .14 + depth * .05)
        with m.part('gard.trunk' if depth == 0 else 'gard.branch'): m.tube(pts, np.linspace(r, r * .52, n + 1), max(5, 16 - depth * 4), col=col, glow=.03 + .06 * depth, mat='grown')
        if depth < 4:
            for q in range(3 if depth else 6):
                a = g.uniform(0, T); F = frame(d); s = g.uniform(.45, .95); at = pts[int(3 + g.integers(0, 5)) if depth else 2 + q % 6]
                grow(at, d * .75 + (F[:, 0] * math.cos(a) + F[:, 1] * math.sin(a)) * s, L * g.uniform(.56, .74), r * .5, depth + 1, g)
        else:
            for q in range(4):
                e = pts[-1]; f = frame(norm(g.normal(size=3))); s = g.uniform(7, 15)
                with m.part('gard.leaf'): m.raw([e, e + f[:, 0] * s * .4 + f[:, 1] * s * .5, e + f[:, 1] * s, e - f[:, 0] * s * .4 + f[:, 1] * s * .5], [[0, 1, 2], [0, 2, 3], [0, 2, 1], [0, 3, 2]], col=(1, .72, .32), glow=.55, mat='living')
    g = np.random.default_rng(4)
    for s in (1, -1): grow((0, 0, 0), (0.1, s, .1), 230, 34, 0, g)
    with m.part('gard.trunk'): m.ball(40, 28, warp=lambda d: rock(d, .25, 2.2, 5), col=(.36, .25, .15), glow=.03, mat='grown')
    for i in range(11):
        a = T * i / 11; o = np.array([math.cos(a), .12 * math.sin(i * 2), math.sin(a)])
        pts = [o * 30, o * 90 + [0, -14, 0], o * 170 + [0, 8, 0], o * 260, o * 330 + [0, 30 * math.sin(i), 0]]
        with m.part('gard.branch'): m.tube(pts, [13, 9, 6, 4, .8], 9, col=(.40, .28, .17), glow=.05, mat='grown')
        for k in range(5):
            q = o * (110 + k * 38) + np.array([0, -12 - 5 * (k % 2), 0]); sz = m.r.uniform(6, 11)
            with m.at(*q): 
                with m.part('gard.cistern'): m.ball(sz, 14, warp=lambda d: rock(d, .18, 2, i * 9 + k), col=(.09, .10, .12), mat='soot'); m.torus(sz * 1.12, .5, 24, 5, col=(1, .75, .4), glow=.6, mat='living')
        with m.at(*(o * 60 + [0, 46 + 10 * (i % 3), 0])), m.part('gard.seedling'): m.ball(5.2, 16, col=(.2, .5, .9) if i != 6 else (.75, .9, 1), glow=.45 if i != 6 else 1, mat='living'); m.torus(7.4, .45, 28, 5, col=(.6, .44, .26), mat='grown')
    with m.at(0, 0, -44), m.part('gard.seat'):
        for k in range(9): 
            with m.at(0, 0, -k * 3.2): m.torus(30 - k * 3.1, 1.4, 48, 6, col=(1, .74, .4), glow=.45 + .06 * k, mat='living')
        with m.at(0, 0, -30): m.ball(3.4, 14, col=(1, .9, .7), glow=1, mat='lamp')
    for k in range(40):
        d = norm(m.np.normal(size=3) * [1, .4, 1])
        with m.at(*(d * m.r.uniform(190, 340)), rx=m.r.random() * 6, ry=m.r.random() * 6), m.part('gard.fall'): m.tube([(0, 0, 0), (4, 2, 6), (3, 6, 13)], [1.8, 1.3, .2], 6, col=(.30, .21, .13), mat='grown')
    m.save(ao=14, reach=30)

def house():
    m = Model('house', 4); W = (.80, .74, .62)
    with m.part('house.shell'): m.box(16, 1, 14, col=(.4, .38, .36))
    for s, w in ((-1, 14), (1, 14)):
        with m.at(s * 7.5, 4, 0), m.part('house.shell'): m.box(.7, 7, w, col=W)
    with m.at(0, 4, 6.6), m.part('house.shell'): m.box(15, 7, .7, col=W)
    for k in range(26):
        s = m.r.choice((-1, 1))
        with m.at(s * 7.9, m.r.uniform(1.5, 6.5), m.r.uniform(-6, 6)), m.part('house.shell'): m.box(.2, m.r.uniform(.6, 1.6), m.r.uniform(.6, 1.8), col=tuple(c + m.r.uniform(-.08, .08) for c in W))
    for s in (-1, 1):
        with m.at(s * 4, 9.2, 0, rz=-s * .62), m.part('house.shell'): m.box(10.6, .5, 15.4, col=(.45, .20, .16)); [m.raw([[x, .27, -7.6], [x + .1, .27, -7.6], [x + .1, .27, 7.6], [x, .27, 7.6]], [[0, 2, 1], [0, 3, 2]], col=(.3, .13, .1)) for x in np.arange(-5, 5, .8)]
    with m.at(0, 1.6, 1):
        with m.part('house.table'):
            m.box(5, .25, 2.8, col=(.45, .27, .14), mat='metal') if False else m.box(5, .25, 2.8, col=(.45, .27, .14)); [m.beam((x, 0, z), (x, -1.2, z), .14, 6, col=(.4, .24, .12)) for x in (-2.2, 2.2) for z in (-1.1, 1.1)]
            for x, z, sc in ((-1.6, -.8, 1), (1.6, -.8, 1), (-1.6, .8, .9), (1.6, .8, .6)):
                with m.at(x, .16, z, rx=-math.pi / 2): m.lathe([(.05, 0), (.42 * sc, .06), (.5 * sc, .1)], 18, col=(.92, .92, .9)); 
                with m.at(x + .75 * sc, .3, z, rx=-math.pi / 2): m.lathe([(.12, -.14), (.17 * sc + .04, .16)], 12, col=(.7, .8, .9) if sc > .7 else (.95, .8, .4))
                with m.at(x * 1.0, -.5, z * 2.6): m.box(1 * sc, .14, 1 * sc, col=(.5, .3, .16)); m.box(1 * sc, 1.6 * sc, .14, col=(.5, .3, .16)) if z > 0 else None
    with m.at(0, 6, 1):
        with m.part('house.lamp'): m.beam((0, 0, 0), (0, 3, 0), .04, 4, col=DARK); m.ball(.62, 18, col=(1, .8, .45), glow=1, mat='lamp'); [m.raw(np.array([[0, .0, 0], [.18, .05, 0], [.05, .2, 0]]) + [math.cos(k) * 2.6, 1.2 + .7 * math.sin(k * 2.2), math.sin(k) * 2.6], [[0, 1, 2], [0, 2, 1]], col=(1, .85, .5), glow=1, mat='lamp') for k in range(22)]
    with m.at(-4.4, 2.2, -7.2), m.part('house.porch'): m.box(2.4, 4.4, .3, col=(.2, .36, .42)); m.ball(.12, 8, col=GOLD, mat='metal')
    with m.at(-2.4, 5.2, -7.8), m.part('house.porch'): m.box(.5, .7, .5, col=DARK); m.ball(.34, 12, col=(1, .72, .35), glow=1, mat='lamp')
    with m.at(5.2, 3, 4.6), m.part('house.arm'):
        m.box(3, 2, 1.8, col=STEEL, mat='metal')
        for s in (-1, 1): m.tube([(s, 1, 0), (s * 1.3, 2.4, -.6), (s * .8, 1.7, -1.8), (s * .4, 1.2, -2.1)], .13, 7, col=WHITE); 
        m.ball(.3, 12, col=(.4, .9, .8), glow=.7, mat='lamp')
    with m.at(-5.4, 2.6, 4.5), m.part('house.cold'): m.box(3.4, 4, 3.2, col=(.55, .62, .66)); m.box(.9, 3.2, 3.4, ch=.05, col=(.5, .85, 1), glow=.5, mat='window')
    with m.at(3.4, 2.4, -7.6), m.part('house.garden'):
        m.box(4, .7, 1, col=(.5, .28, .15))
        for k in range(26): 
            x = m.r.uniform(-1.8, 1.8); m.beam((x, .3, 0), (x + m.r.uniform(-.2, .2), m.r.uniform(.8, 1.5), m.r.uniform(-.3, .3)), .05, 4, col=(.25, .65, .25), mat='green', glow=.1)
    with m.at(3.4, 4.6, -7.2), m.part('hab.window'): m.box(4.2, 3, .3, col=(.9, .9, .85)); m.box(3.6, 2.4, .4, ch=.03, col=WARM, glow=.8, mat='window')
    for s in (-1, 1):
        with m.at(s * 5, -2.4, 1, rx=0), m.part('house.tank'): m.cyl(1.5, 9, 18, col=(.62, .66, .7)); m.lathe([(1.54, -1), (1.54, -.4)], 18, col=(.2, .7, .35))
    m.save(ao=30, reach=5)

def nurse():
    """The one who keeps the house. An apron, a lantern, and two careful arms, each its own group."""
    m = Model('nurse', 9)
    with m.part('house.arm'):
        m.lathe([(.10, -.95), (.62, -.55), (.70, .10), (.52, .50), (.30, .62)], 26, col=(.86, .84, .78), cap=True)
        with m.at(0, -.15, -.10): m.lathe([(.74, -.34), (.76, .02), (.70, .06)], 26, arc=(math.pi * 1.1, math.pi * 1.9), col=(.30, .52, .60), mat='cloth')
        with m.at(0, .86, 0): m.ball(.36, 22, sq=(1.1, .85, 1), col=(.88, .86, .80)); m.torus(.37, .035, 26, 5, col=GOLD, mat='metal')
        for x in (-.13, .13):
            with m.at(x, .90, -.33): m.ball(.055, 10, col=(.5, 1, .85), glow=1, mat='lamp')
        with m.at(0, -1.05, 0): m.disc(.34, 0, -1, 18, col=(.4, .7, 1), glow=.7, mat='lamp')
    for s in (-1, 1):
        with m.spin((1, 0, 0), (s * .62, .15, 0), 0), m.part('house.arm'):
            m.tube([(s * .62, .15, 0), (s * .84, -.05, -.42), (s * .60, .0, -.98)], [.10, .08, .06], 9, col=(.62, .64, .66), mat='metal')
            with m.at(s * .62, .15, 0): m.ball(.14, 12, col=GOLD, mat='metal')
            for k in range(3): m.beam((s * .60, 0, -.98), (s * .60 + (k - 1) * .09, -.02, -1.20), .028, 5, col=BONE, mat='metal')
            if s > 0:
                with m.at(s * .60, -.30, -1.10): m.ball(.15, 14, col=(1, .74, .38), glow=1, mat='lamp'); m.torus(.17, .018, 16, 4, col=GOLD, mat='metal'); m.beam((0, .16, 0), (0, .30, 0), .014, 4, col=GOLD, mat='metal')
    m.save(ao=24, reach=1)

def strata():
    """Home, cut open. A block of the Earth's skin, squeezed until everything worth remembering fits on a table. The sea is y = 0; the cut face looks along +z."""
    m = Model('strata', 12); D = 19.
    F = lambda x, X, Y: float(np.interp(x, X, Y))
    GX = [-62, -56, -48, -38, -34, -28, -16, -9, -8, -2, -1, 6, 7, 14, 15, 24, 33, 36, 48, 51, 62]; GY = [-5, -12, -17, -9, -13, -25, -23, -12, -7.5, -6.5, -1.2, -.4, 3, 3.6, 6.6, 7.4, 7.6, 4.6, 4.4, 7.4, 9]
    wob = lambda x, z: .55 * math.sin(x * .31 + z * .23) + .35 * math.sin(x * .83 - z * .47 + 1)
    top = lambda x, z: F(x, GX, GY) + wob(x, z) * (.35 if abs(z) < D else .35)
    def slab(x0, x1, hi, lo, z0, z1, n, col, mat='salt', glow=0., lid=True):
        """Everything between two heights, closed on all sides."""
        X = lambda u: x0 + (x1 - x0) * u; Z = lambda v: z0 + (z1 - z0) * v; k = dict(col=col, mat=mat, glow=glow)
        m.surface(lambda u, v: np.array([X(u), lo(X(u), z1) + (hi(X(u), z1) - lo(X(u), z1)) * v, z1]), n, 4, **k)
        m.surface(lambda u, v: np.array([X(1 - u), lo(X(1 - u), z0) + (hi(X(1 - u), z0) - lo(X(1 - u), z0)) * v, z0]), n, 4, **k)
        if lid: m.surface(lambda u, v: np.array([X(u), hi(X(u), Z(1 - v)), Z(1 - v)]), n, 10, **k)
        m.surface(lambda u, v: np.array([X(u), lo(X(u), Z(v)), Z(v)]), n, 6, **k)
        for x, s in ((x0, -1), (x1, 1)): m.surface(lambda u, v: np.array([x, lo(x, Z(u if s < 0 else 1 - u)) + (hi(x, Z(u if s < 0 else 1 - u)) - lo(x, Z(u if s < 0 else 1 - u))) * v, Z(u if s < 0 else 1 - u)]), 8, 4, **k)
    C = lambda y: (lambda x, z: y); base = -40.
    old_hi = lambda x, z: -25.5 + 3.2 * math.sin((x - 8) / 54 * math.pi) + .4 * math.sin(x * .4); old_lo = lambda x, z: -30.5 - 2.6 * math.sin((x - 8) / 54 * math.pi)
    dry_hi = lambda x, z: -4.2 + .5 * math.sin(x * .5); dry_lo = lambda x, z: -12.6 + .6 * math.sin(x * .37 + 1); left = lambda x, z: dry_lo(x, z) + .28 + .12 * math.sin(x * .9)
    under = lambda x, z: min(top(x, z), old_hi(x, z)) if 8 < x < 62 else top(x, z)
    with m.part('home.rock'):
        slab(-62, 8, top, C(base), -D, D, 60, (.40, .31, .25))
        slab(8, 62, old_lo, C(base), -D, D, 30, (.36, .28, .24))
        slab(8, 62, lambda x, z: dry_lo(x, z), old_hi, -D, D, 30, (.50, .38, .28))
        slab(8, 28, top, dry_lo, -D, D, 24, (.56, .43, .31)); slab(28, 62, top, dry_hi, -D, D, 36, (.58, .45, .32))
        slab(28, 62, dry_hi, dry_lo, -D, -D + 9, 20, (.34, .26, .21), lid=False)
    with m.part('home.rock'):         # the pages of it, on the cut face
        page = lambda x0, x1, f, w, c: m.surface(lambda u, v: np.array([x0 + (x1 - x0) * u, f(x0 + (x1 - x0) * u) - w * (1 - v) * (.75 + .25 * math.sin(u * 17)), D + .34 + .10 * v]), 44, 1, col=c, mat='salt')
        for k, (d, w, c) in enumerate(((2.6, .9, (.74, .60, .42)), (4.6, .5, (.34, .24, .19)))): page(8.2, 27.8, lambda x, d=d: top(x, D) - d, w, c)
        for k, (y, w, c) in enumerate(((-15, 1.1, (.70, .52, .36)), (-17.6, .6, (.33, .23, .18)), (-19.4, 1.3, (.62, .40, .28)), (-22.0, .5, (.80, .68, .50)))): page(8.2, 61.8, lambda x, y=y, k=k: y + .5 * math.sin(x * .16 + k * .4), w, c)
        for k, (y, w, c) in enumerate(((-28.6, .8, (.58, .44, .34)), (-31.4, 1.5, (.30, .22, .19)), (-34.2, .7, (.60, .46, .36)), (-36.8, 1.2, (.27, .20, .18)))): page(-61.8, 7.8, lambda x, y=y, k=k: y + 1.1 * math.sin(x * .07 + k * .3), w, c)
        for k, (y, w, c) in enumerate(((-34.6, .8, (.55, .42, .33)), (-37.0, 1.1, (.27, .20, .18)))): page(8.2, 61.8, lambda x, y=y, k=k: y + .6 * math.sin(x * .1 + k), w, c)
    with m.part('old.rain'):
        slab(8.02, 61.98, old_hi, old_lo, -D + .1, D - .1, 34, (.16, .42, .62), 'living', .34)
        for k in range(70): 
            x = m.r.uniform(10, 60); y = m.r.uniform(old_lo(x, 0) + .7, old_hi(x, 0) - .7)
            with m.at(x, y, D + .02): m.ball(m.r.uniform(.12, .34), 8, col=(.75, .93, 1), glow=1, mat='lamp')
    with m.part('dry.well'):
        slab(28.1, 61.9, left, dry_lo, -D + 9, D - .4, 20, (.14, .34, .48), 'living', .22)
        for k in range(26): x = m.r.uniform(29, 61); z = m.r.uniform(-D + 10, D - 2); r = m.r.uniform(.35, .9); m.tube([(x, dry_lo(x, z), z), (x + m.r.uniform(-.8, .8), (dry_lo(x, z) + dry_hi(x, z)) / 2, z), (x, dry_hi(x, z), z)], [r, r * .62, r], 8, col=(.62, .50, .36), mat='salt')
        for x, z in ((38, 9), (43, -3), (47, 12), (54, 4)):
            y = top(x, z); m.beam((x, y + 4.2, z), (x, -12.2, z), .30, 8, col=(.72, .74, .76), mat='metal')
            with m.at(x, y + .5, z): m.box(2.2, 1.1, 1.6, col=(.70, .28, .16))
            with m.at(x + 1.6, y + 2.0, z, rz=.35): m.box(4.6, .34, .34, col=(.80, .62, .20))
            with m.at(x, y + 4.3, z): m.ball(.34, 10, col=(1, .35, .2), glow=1, mat='lamp')
        for k in range(16):       # the ground has gone down after the water, and split
            x = m.r.uniform(35, 49); z = m.r.uniform(-14, D - .5); a = m.r.uniform(-.5, .5); P = [(x + q * 1.3 * math.cos(a) + m.r.uniform(-.3, .3), 0, z + q * 1.3 * math.sin(a) + m.r.uniform(-.5, .5)) for q in range(4)]; m.tube([(p[0], top(p[0], p[2]) + .04, p[2]) for p in P], [.05, .20, .17, .04], 5, col=(.10, .07, .05), mat='dark')
    with m.part('low.ice'):
        slab(-61.9, -36, lambda x, z: 11.5 * max(0, 1 - ((x + 53) / 17.5) ** 2) ** .5 + .5 + .6 * wob(x * 2, z * 2), lambda x, z: max(top(x, z) + .05, -20) if x < -39 else max(top(x, z) + .05, -5.5), -D + .3, D - .3, 40, (.70, .84, .92), 'ice')
        for k in range(9): x = -58 + k * 2.4; m.tube([(x + m.r.uniform(-.4, .4), F(x, [-58, -53, -38], [10, 11.5, 6]) - q * 2.6, D - .25) for q in range(4)], [.10, .16, .13, .04], 5, col=(.30, .62, .85), glow=.6, mat='lamp')
    with m.part('sea.mud'):
        for k in range(11):
            stop = k == 7; lo = lambda x, z, k=k: top(x, z) + .05 + k * .62; hi = lambda x, z, k=k: top(x, z) + .05 + (k + 1) * .62
            slab(-33 + k * .35, -10.5 - k * .5, hi, lo, -D + 1, D + .25 + .06 * (k % 3), 18, ((.62, .55, .44), (.48, .43, .36), (.70, .64, .52))[k % 3] if not stop else (.10, .10, .13), 'salt')
        for k in range(46):
            x = m.r.uniform(-32, -13); q = m.r.randrange(11); y = top(x, D) + .36 + q * .62
            if q != 7:
                with m.at(x, y, D + .36): m.torus(.17, .075, 12, 5, col=(.95, .90, .80)); m.ball(.10, 7, col=(1, .95, .85))
    with m.part('reef.step'):
        for n, (x0, y0, live) in enumerate(((-5, -6.9, 1), (2.4, -.5, 0), (10.4, 3.5, 0), (17.5, 6.9, 0))):
            for k in range(30 if n < 3 else 12):
                x = x0 + m.r.uniform(-2.7, 2.9); z = m.r.uniform(-D + 1, D - .6); y = top(x, z); s = m.r.uniform(.45, 1.05); c = m.r.choice([(1, .45, .38), (.95, .62, .30), (.75, .40, .70)]) if live else (.90, .86, .74)
                with m.at(x, y + s * .3, z):
                    if k % 3 == 0: m.ball(s * 1.05, 12, sq=(1.1, .72, 1), warp=lambda d: rock(d, .16, 5, k), col=c, mat='living' if live else 'salt', glow=.35 if live else 0)
                    else:
                        for q in range(5): a = q * 1.256 + k; m.tube([(0, 0, 0), (math.cos(a) * s * .5, s * .8, math.sin(a) * s * .5), (math.cos(a) * s * .75, s * 1.6, math.sin(a) * s * .75)], [.20 * s, .15 * s, .08 * s], 5, col=c, mat='living' if live else 'salt', glow=.35 if live else 0)
    with m.part('storm.rock'):
        for x, z, s in ((20.5, 10, 2.5), (23.5, 3, 1.9), (22, -7, 2.2)):
            with m.at(x, top(x, z) + s * .62, z, ry=x, rz=.2): m.ball(s, 16, sq=(1.2, .82, 1), warp=lambda d: rock(d, .26, 2.4, int(x * 7)), col=(.74, .69, .58), mat='salt')
    with m.part('sea.line'):
        for z in np.linspace(-D, D, 9): m.beam((-36, 0, z), (-1.5, 0, z), .055, 4, col=(.35, .78, 1), glow=.9, mat='lamp')
        for x in np.linspace(-36, -1.5, 13): m.beam((x, 0, -D), (x, 0, D), .055, 4, col=(.35, .78, 1), glow=.9, mat='lamp')
        for k in range(26): x = -36 + k * 2.05; m.beam((x, 7.6, D + .3), (x + 1.25, 7.6, D + .3), .17, 5, col=(1, .72, .30), glow=1, mat='lamp')      # where it stood, a hundred and twenty thousand years ago
    m.save(ao=26, reach=8)

def holder():
    """Someone of the Tidelands, seen across the water: a long coat, a hood, and two arms held out, each its own group. Faces +z."""
    m = Model('holder', 21); COAT = (.20, .10, .09)
    with m.part('tide.coat'):
        with m.at(rx=-math.pi / 2): m.lathe([(.44, -.98), (.40, -.60), (.27, -.05), (.25, .30), (.29, .48), (.13, .62)], 22, col=COAT, mat='cloth', cap=True)
        for k in range(7): a = T * k / 7; m.beam((math.cos(a) * .42, -.95, math.sin(a) * .42), (math.cos(a) * .25, .20, math.sin(a) * .25), .022, 5, col=(.30, .15, .11), mat='cloth')
        with m.at(0, .78, -.02): m.ball(.20, 20, sq=(.95, 1.2, 1.05), col=(.26, .13, .11), mat='cloth')
        with m.at(0, .76, .10): m.ball(.125, 16, sq=(.9, 1.15, .9), col=(.46, .27, .20), mat='skin')
        with m.at(0, .16, 0, rx=math.pi / 2): m.torus(.262, .025, 24, 5, col=(.80, .52, .22), mat='cloth')
    for q in (-1, 1):
        with m.spin((0, 1, 0), (q * .22, .40, 0), 0), m.part('tide.coat'):
            m.tube([(q * .20, .42, 0), (q * .30, .16, .14), (q * .14, .08, .46)], [.095, .085, .060], 10, col=COAT, mat='cloth')
            with m.at(q * .13, .08, .50): m.ball(.055, 10, col=(.46, .27, .20), mat='skin')
    m.save(ao=24, reach=.8)

def traffic():
    """Five sorts of passing ship in one file, each in its own spin group so scenes can draw them alone."""
    m = Model('traffic', 88)
    def lights(r, z):
        for s in (-1, 1): lampat(m, 'ship.light', s * r, 0, z, RED if s < 0 else GRN, .5)
    with m.spin((0, 0, 1), (0, 0, 0), 0):      # 1 container hauler
        with m.part('ship.hull'): m.truss((0, 0, -30), (0, 0, 24), 1.4, 16, .12, col=STEEL, mat='metal')
        with m.at(0, 0, -34), m.part('ship.hull'): m.lathe([(1.5, -5), (4, -2.5), (4.4, 2), (2.5, 4)], 8, col=(.75, .5, .2), cap=True)
        for x in (-2, 0, 2):
            with m.at(x, 2.6, -37.4), m.part('ship.window'): m.box(1.3, .9, 1.4, ch=.05, col=WARM, glow=.9, mat='window')
        for z in range(-26, 16, 7):
            for x, y, a in ring(4, 4.6, T / 8):
                with m.at(x, y, z), m.part('ship.cargo'): m.box(5.4, 5.4, 6.2, col=m.r.choice([(.68, .3, .12), (.18, .38, .5), (.5, .5, .45), (.55, .14, .14), (.62, .56, .3)])); [m.box(5.7, .16, .16, ch=0, col=DARK) for _ in (0,)]
        for x, y, a in ring(3, 3):
            with m.at(x, y, 29), m.part('ship.drive'): m.lathe([(.8, -4), (1.4, -2), (2.6, 4), (2.3, 4), (1, -2)], 16, col=(.3, .27, .26), mat='metal'); m.disc(1.2, -1.5, 1, 14, col=(.4, .7, 1), glow=1, mat='lamp')
        lights(7.6, -20)
    with m.spin((0, 0, 1), (0, 0, 0), 0):      # 2 liner with promenades
        with m.part('ship.hull'): m.lathe([(.8, -46), (5, -40), (8.6, -24), (9.4, 8), (7, 28), (3.5, 38)], 36, col=(.85, .84, .80))
        for ry in range(5):
            for z in np.arange(-32, 24, 2.1):
                for s in (-1, 1):
                    a = -.35 + ry * .28; r = 9.35 - max(0, (-z - 18) * .11) - max(0, (z - 10) * .10)
                    with m.at(s * math.cos(a) * r, math.sin(a) * r, z, rz=(a if s > 0 else math.pi - a)), m.part('ship.window'): m.box(.3, 1.2, 1.35, ch=0, col=(1, .82, .56), glow=.95 if m.r.random() < .85 else .05, mat='window')
        for x, y, a in ring(4, 5, T / 8):
            with m.at(x, y, 38), m.part('ship.drive'): m.lathe([(1, -5), (2, -2), (2.7, 3), (2.4, 3)], 16, col=(.5, .42, .25), mat='metal'); m.disc(1.7, 0, 1, 14, col=(.5, .8, 1), glow=1, mat='lamp')
        lights(9.8, 20)
    with m.spin((0, 0, 1), (0, 0, 0), 0):      # 3 sail pilgrim
        with m.part('ship.sail'):
            for k in range(8):
                a, b = T * k / 8 + .04, T * (k + 1) / 8 - .04; o = [[0, 0, -8], [math.cos(a) * 44, math.sin(a) * 44, 0], [math.cos(b) * 44, math.sin(b) * 44, 0]]; m.raw(o, [[0, 1, 2], [0, 2, 1]], col=(.9, .66, .3), mat='foil')
        with m.part('ship.hull'): m.lathe([(.3, 16), (2.6, 22), (3, 30), (1, 36)], 14, col=(.6, .3, .28)); [m.beam((math.cos(a) * 43, math.sin(a) * 43, 0), (0, 0, 20), .08, 3, col=STEEL, mat='metal') for a in np.arange(0, T, T / 8)]
        with m.part('ship.window'): 
            for x, y, a in ring(9, 3.0): 
                with m.at(x, y, 28): m.ball(.4, 6, col=WARM, glow=1, mat='lamp')
    with m.spin((0, 0, 1), (0, 0, 0), 0):      # 4 grown ship
        with m.part('ship.hull'): m.tube([(0, 0, -30), (0, 4, -18), (0, 2, -2), (0, -3, 14), (0, 1, 30)], [1.5, 6.5, 8, 6, .8], 18, col=(.18, .36, .30), glow=.12, mat='living')
        with m.part('ship.arm'):
            for k in range(6): a = T * k / 6; m.tube([(math.cos(a) * 5, math.sin(a) * 5, -14), (math.cos(a) * 14, math.sin(a) * 14, -22), (math.cos(a) * 11, math.sin(a) * 11, -38)], [1.3, .9, .2], 7, col=(.25, .5, .4), glow=.2, mat='living')
        with m.part('ship.window'):
            for k in range(9):
                with m.at(math.sin(k) * 5.6, 5.2, -16 + k * 3.6): m.ball(.8, 9, col=(.5, 1, .75), glow=1, mat='lamp')
    with m.spin((0, 0, 1), (0, 0, 0), 0):      # 5 skiff, tugs and barge
        with m.part('ship.hull'): m.box(7, 4, 13, col=(.72, .70, .64)); 
        with m.at(0, 1.2, -7.2, rx=-.4), m.part('ship.window'): m.box(5.4, 2.0, 1.6, ch=.1, col=WARM, glow=.8, mat='window')
        with m.part('ship.arm'): 
            for s in (-1, 1): m.tube([(s * 3.4, -1, -4), (s * 6, -1.5, -9), (s * 3, -1.5, -13)], [.4, .35, .2], 7, col=ORANGE)
        for s in (-1, 1):
            with m.at(s * 4.8, 0, 3), m.part('ship.drive'): m.cyl(1.5, 8, 16, col=STEEL, mat='metal'); m.disc(1.1, 4.1, 1, 14, col=(.4, .7, 1), glow=1, mat='lamp')
            with m.at(s * 2.2, 2.6, 2), m.part('ship.cargo'): m.cyl(1, 7, 14, col=(.4, .5, .42))
        lights(3.8, -5)
    with m.spin((0, 0, 1), (0, 0, 0), 0), m.part('ship.beacon'):      # 6 a lamp somebody left in an empty place
        m.ball(2.2, 20, col=(1, .78, .42), glow=1, mat='lamp'); m.cyl(1.1, 9, 14, col=(.62, .60, .55), mat='metal')
        for x, y, a in ring(3, 6.4):
            with m.at(x, y, 0, rz=a): m.box(7.4, .14, 3.4, ch=0, col=(.10, .13, .30), mat='cell'); m.box(7.6, .24, .2, ch=0, col=STEEL, mat='metal')
        with m.at(0, 0, -6): m.lathe([(.2, 1.4), (1.6, .5), (2.6, -.9)], 20, col=(.84, .82, .76)); m.beam((0, 0, 1), (0, 0, -2.2), .1, 5, col=STEEL, mat='metal')
        for z in (-2.6, 2.6):
            with m.at(0, 0, z): m.torus(1.5, .22, 24, 6, col=(.75, .45, .18), mat='metal')
    m.save(ao=20, reach=5)

ALL = [opus, umbra, yard, gate, keeper, plate, wayport, choir, chart, dawn, orchard, house, nurse, holder, strata, traffic]

def skiff():
    """The landing craft, seen from behind for a whole descent. Nose is -z."""
    m = Model('skiff', 71); WHITE_ = (.78, .77, .73); SCORCH = (.10, .095, .09)
    def half(z): k = min(1, max(0, (z + 8) / 7)) ** .55; return (.7 + 3.1 * k, .5 + 1.55 * k)      # half width, half height along the body
    def skin(u, v, g=0.):
        z = -8 + 14 * v; w, h = half(z); a = u * T; c, s = math.cos(a), math.sin(a); e = .62
        return np.array([math.copysign(abs(c) ** e, c) * (w + g), math.copysign(abs(s) ** e, s) * (h * (1 if s > 0 else .72) + g), z])
    with m.part('skiff.hull'):
        m.surface(lambda u, v: skin(u, v), 48, 28, col=WHITE_)
        with m.at(0, .2, 6.0): m.box(7.2, 3.1, .3, col=(.30, .31, .33))
        for x in (-3.55, 3.55):
            with m.at(x, .2, 6.1): m.box(.28, 3.4, .5, col=STEEL, mat='metal')
        for y in (-1.35, 1.8):
            with m.at(0, y, 6.1): m.box(7.3, .24, .5, col=STEEL, mat='metal')
        for z in np.arange(-5, 6, 1.8):
            w, h = half(z)
            with m.at(0, h + .03, z): m.box(w * 1.2, .07, .10, ch=0, col=(.42, .43, .45), mat='metal')
    with m.part('skiff.tile'):                   # belly and nose, laid in courses like roof slates
        for i, z in enumerate(np.arange(-7.6, 5.8, .62)):
            w, h = half(z); n = max(2, int(w * 2 / .62))
            for k in range(n):
                x = -w * .92 + (k + .5 + (i % 2) * .5 - .25) * (2 * w * .92 / n)
                with m.at(x, -h * .72 - .06, z): m.box(2 * w * .92 / n - .05, .14, .57, ch=0, col=tuple(c * m.r.uniform(.7, 1.5) for c in SCORCH), mat='soot')
        for k in range(10):
            a = math.pi * k / 9
            with m.at(math.cos(a) * .72, .02 + math.sin(a) * .3 - .15, -8.05): m.box(.24, .34, .2, col=SCORCH, mat='soot')
    for k, x in enumerate((-1.35, -.45, .45, 1.35)):
        with m.at(x, 1.72, -3.5, rx=-.62, rz=-x * .10), m.part('skiff.canopy'): m.box(.80, .10, 1.7, ch=0, col=(1., .74, .42), glow=.55, mat='window'); m.box(.90, .06, 1.8, ch=0, col=DARK)
    for s in (-1, 1):
        with m.at(s * 5.0, -.75, 3.4, rz=s * .10):
            with m.part('skiff.wing'):
                m.box(3.4, .34, 4.4, col=WHITE_); 
                for q in range(5):
                    with m.at(0, .19, -1.8 + q * .8): m.box(3.2, .05, .06, ch=0, col=(.35, .36, .38), mat='metal')
                with m.at(s * 1.72, .1, .1): m.box(.18, .7, 4.7, col=(.80, .42, .10))
            with m.part('skiff.tile'):
                for q in range(6):
                    with m.at(-1.42 + q * .57, 0, -2.3): m.box(.52, .42, .34, col=SCORCH, mat='soot')
            with m.part('skiff.elevon'):
                for q in (-.8, .8):
                    with m.at(q, 0, 2.7, rx=.12): m.box(1.5, .20, 1.1, col=(.62, .62, .60))
                    with m.at(q, .2, 2.2): m.cyl(.09, 1.1, 8, col=STEEL, mat='metal')
        with m.at(s * 3.2, 2.7, 4.3, rz=-s * .42):
            with m.part('skiff.fin'): m.box(.26, 2.7, 2.6, col=WHITE_); m.box(.30, .5, 2.65, ch=0, col=(.80, .42, .10))
            with m.at(0, -.1, 1.65), m.part('skiff.fin'): m.box(.16, 2.2, .6, col=(.45, .46, .48))
        # main engines, each in a cradle of its own plumbing
        with m.at(s * 2.0, .25, 7.4):
            with m.part('skiff.engine'):
                m.lathe([(.42, -1.2), (.34, -.75), (.50, -.4), (.82, .2), (1.06, .9), (1.14, 1.5), (1.06, 1.5), (.98, .9), (.74, .2), (.42, -.4), (.26, -.75)], 30, col=(.42, .33, .27), mat='metal')
                m.disc(.40, -.40, 1, 20, col=(.55, .80, 1.), glow=1, mat='lamp')
                for q in range(9): 
                    with m.at(0, 0, -.25 + q * .19): m.torus([.60, .70, .80, .88, .95, 1.02, 1.07, 1.11, 1.14][q], .028, 26, 5, col=(.62, .50, .36), mat='metal')
                m.torus(.62, .13, 24, 8, col=(.55, .56, .58), mat='metal')
            with m.part('skiff.gimbal'):
                for a in (.6, 2.2, 3.9, 5.3): m.beam((math.cos(a) * 1.35, math.sin(a) * 1.35, -1.2), (math.cos(a) * .78, math.sin(a) * .78, .1), .075, 7, col=(.85, .86, .88), mat='metal'); m.beam((math.cos(a) * 1.35, math.sin(a) * 1.35, -1.2), (math.cos(a) * 1.08, math.sin(a) * 1.08, -.6), .13, 8, col=(.80, .55, .12))
            with m.part('skiff.pipe'):
                for a in (1.4, 3.0, 4.6): m.tube([(math.cos(a) * 1.5, math.sin(a) * 1.2, -1.2), (math.cos(a) * 1.25, math.sin(a) * 1.15, -.5), (math.cos(a) * .66, math.sin(a) * .66, 0)], [.10, .10, .08], 8, col=(.75, .60, .30), mat='foil')
        with m.at(s * 2.35, 2.25, 2.0), m.part('skiff.tank'):
            m.lathe([(.05, -2.3), (.42, -2.1), (.62, -1.6), (.62, 1.6), (.42, 2.1), (.05, 2.3)], 18, col=(.80, .62, .30), mat='foil')
            for z in (-1.2, 0, 1.2):
                with m.at(0, 0, z): m.torus(.64, .05, 22, 5, col=STEEL, mat='metal')
        with m.part('skiff.pipe'): m.tube([(s * 2.35, 2.2, 4.2), (s * 2.3, 1.9, 5.2), (s * 2.1, 1.5, 6.4)], [.09] * 3, 8, col=(.60, .62, .66), mat='metal')
        for z in (-4.4, 4.6):                    # folded legs with their feet drawn up
            with m.at(s * 3.1, -1.75, z), m.part('skiff.leg'):
                m.beam((0, .4, -.9), (s * .3, -.25, .9), .15, 8, col=(.70, .71, .72), mat='metal'); m.beam((0, .5, .7), (s * .25, -.15, .3), .09, 7, col=(.80, .55, .12))
                with m.at(s * .32, -.32, 1.0, rx=.25): m.cyl(.42, .12, 16, col=(.32, .32, .33), mat='metal')
        for z in (-5.6, 5.2):
            w, h = half(z)
            with m.at(s * (w + .08), .6, z), m.part('skiff.rcs'):
                m.box(.34, .7, .8, col=(.34, .35, .37))
                for dy, dz in ((.42, 0), (-.42, 0), (0, .48), (0, -.48)):
                    with m.at(s * .1, dy, dz, rx=(-math.pi / 2 * math.copysign(1, dy) if dy else (0 if dz > 0 else math.pi))): m.lathe([(.05, -.1), (.14, .14)], 10, col=(.55, .45, .35), mat='metal')
        lampat(m, 'skiff.light', s * 6.8, -.5, 5.5, RED if s < 0 else GRN, .13)
    with m.at(0, .1, 6.25):                      # the ramp, shut, with its frame of working lights
        with m.part('skiff.ramp'):
            m.box(1.55, 2.5, .22, col=(.50, .51, .52))
            for q in range(6):
                with m.at(0, -1.0 + q * .40, .13): m.box(1.4, .08, .08, ch=0, col=(.30, .31, .32), mat='metal')
            for q in range(5):
                with m.at(-.62 + q * .31, 1.12, .15, rz=.5): m.box(.12, .32, .05, ch=0, col=(.9, .62, .08) if q % 2 == 0 else (.05, .05, .05))
            with m.at(0, .55, .14): m.box(.5, .34, .06, ch=0, col=(1, .78, .48), glow=.8, mat='window')
            for x in (-.9, .9):
                with m.at(x, 0, .1): m.box(.08, 2.3, .08, ch=0, col=(1, .62, .22), glow=.55, mat='lamp')
    with m.at(0, 2.35, 4.6), m.part('skiff.chute'): 
        for x in (-.45, .45):
            with m.at(x, .1, .4): m.cyl(.36, 1.7, 16, col=(.80, .42, .10)); m.disc(.30, .88, 1, 16, col=(.75, .73, .68))
    with m.at(0, -.35, -8.3), m.part('skiff.lidar'): m.ball(.34, 14, col=(.06, .07, .09), mat='glass'); m.torus(.36, .05, 18, 6, col=STEEL, mat='metal')
    with m.part('skiff.mast'): m.tube([(0, 2.0, .6), (.02, 3.1, .9), (.05, 4.3, 1.6)], [.05, .035, .015], 6, col=(.75, .76, .78), mat='metal'); m.beam((-.4, 3.0, .87), (.4, 3.0, .87), .025, 5, col=STEEL, mat='metal')
    lampat(m, 'skiff.light', 0, 2.62, 5.6, (1, 1, 1), .10)
    m.save(ao=24, reach=2)
ALL.append(skiff)

def stone():
    """One small falling thing, seen a hundred times. Two spin groups: ice, and torn hull plate."""
    m = Model('stone', 3)
    with m.spin((0, 1, 0), (0, 0, 0), 0), m.part('ice.crust'): m.ball(1, 22, sq=(1.1, .85, .95), warp=lambda d: rock(d, .34, 1.7, 3), col=(.13, .115, .11), mat='soot')
    with m.spin((0, 1, 0), (0, 0, 0), 0):
        with m.part('dawn.hull'):
            m.box(1.8, .10, 1.3, col=(.48, .47, .45)); 
            with m.at(.5, .1, 0, rz=.5): m.box(.9, .06, 1.1, col=(.5, .36, .28))
        with m.part('dawn.wound'): m.beam((-.9, .08, -.5), (.9, .08, -.5), .05, 5, col=STEEL, mat='metal'); m.beam((-.9, .08, .5), (.7, .3, .6), .05, 5, col=STEEL, mat='metal')
    m.save(ao=20, reach=.5)
ALL.append(stone)
