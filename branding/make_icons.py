"""Tattletale icon options, in the house style of the androidmonitor/Dragonite icons."""
import math, os, sys

OUT = sys.argv[1]
O = "#E87722"
DEFS = """<defs>
  <radialGradient id="bg" cx="50%" cy="42%" r="75%">
    <stop offset="0" stop-color="#1D2024"/><stop offset="0.55" stop-color="#121417"/><stop offset="1" stop-color="#08090A"/>
  </radialGradient>
  <radialGradient id="halo" cx="50%" cy="50%" r="50%">
    <stop offset="0" stop-color="#E87722" stop-opacity="0.26"/><stop offset="1" stop-color="#E87722" stop-opacity="0"/>
  </radialGradient>
  <linearGradient id="metal" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="#22252A"/><stop offset="1" stop-color="#15171A"/>
  </linearGradient>
  <linearGradient id="orangeV" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="#F7A055"/><stop offset="1" stop-color="#B85E17"/>
  </linearGradient>
  <filter id="glow" x="-30%" y="-30%" width="160%" height="160%">
    <feGaussianBlur stdDeviation="8" result="b"/>
    <feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge>
  </filter>
  <filter id="softglow" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="22"/></filter>
  <pattern id="grid" width="32" height="32" patternUnits="userSpaceOnUse">
    <path d="M32 0H0V32" fill="none" stroke="#E87722" stroke-opacity="0.05" stroke-width="2"/>
  </pattern>
</defs>"""

MONO = 'font-family="Menlo, Consolas, monospace"'


def svg(body):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">{DEFS}'
            f'<rect width="1024" height="1024" fill="url(#bg)"/><rect width="1024" height="1024" fill="url(#grid)"/>'
            f'<circle cx="512" cy="500" r="460" fill="url(#halo)"/>{body}</svg>')


def phone(x, y, w, h, r=58, screen=True):
    s = (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="url(#metal)" stroke="{O}" stroke-width="14" filter="url(#glow)"/>')
    if screen:
        s += f'<rect x="{x+28}" y="{y+70}" width="{w-56}" height="{h-130}" rx="18" fill="#0E1012" stroke="{O}" stroke-opacity="0.45" stroke-width="4"/>'
    s += f'<rect x="{x+w/2-40}" y="{y+26}" width="80" height="12" rx="6" fill="{O}" opacity="0.8"/>'
    s += f'<circle cx="{x+w/2}" cy="{y+h-32}" r="11" fill="none" stroke="{O}" stroke-width="5" opacity="0.8"/>'
    return s


def eye(cx, cy, w, iris, stroke=12):
    h = w * 0.42
    path = f"M{cx-w/2},{cy} Q{cx},{cy-h*1.25} {cx+w/2},{cy} Q{cx},{cy+h*1.25} {cx-w/2},{cy} Z"
    s = f'<path d="{path}" fill="#0E1012" stroke="{O}" stroke-width="{stroke}" stroke-linejoin="round" filter="url(#glow)"/>'
    # Iris as a fingerprint: concentric broken arcs.
    for i, rr in enumerate(range(int(iris), 8, -int(iris / 5))):
        gap = 25 + i * 17
        a0, a1 = math.radians(gap), math.radians(360 - gap / 2)
        x0, y0 = cx + rr * math.cos(a0), cy + rr * math.sin(a0)
        x1, y1 = cx + rr * math.cos(a1), cy + rr * math.sin(a1)
        s += f'<path d="M{x0:.1f},{y0:.1f} A{rr},{rr} 0 1 1 {x1:.1f},{y1:.1f}" fill="none" stroke="{O}" stroke-width="7" stroke-linecap="round" opacity="{0.95 - i*0.08:.2f}"/>'
    s += f'<circle cx="{cx}" cy="{cy}" r="{iris*0.22:.0f}" fill="url(#orangeV)" filter="url(#glow)"/>'
    return s


def label(x, y, text, size=26, anchor="start", op=0.85):
    return f'<text x="{x}" y="{y}" {MONO} font-size="{size}" fill="{O}" fill-opacity="{op}" text-anchor="{anchor}">{text}</text>'


def pin(cx, cy, s=1.0):
    return (f'<g transform="translate({cx},{cy}) scale({s})"><path d="M0,40 C-28,6 -30,-8 -30,-14 A30,30 0 0 1 30,-14 C30,-8 28,6 0,40 Z" '
            f'fill="none" stroke="{O}" stroke-width="8" stroke-linejoin="round"/><circle cx="0" cy="-14" r="10" fill="{O}"/></g>')


def wifi(cx, cy, s=1.0):
    g = f'<g transform="translate({cx},{cy}) scale({s})" fill="none" stroke="{O}" stroke-width="8" stroke-linecap="round">'
    for r in (16, 32, 48):
        g += f'<path d="M{-r*0.8:.1f},{-r*0.6:.1f} A{r},{r} 0 0 1 {r*0.8:.1f},{-r*0.6:.1f}"/>'
    return g + f'</g><circle cx="{cx}" cy="{cy+2*s}" r="{7*s}" fill="{O}"/>'


def person(cx, cy, s=1.0):
    return (f'<g transform="translate({cx},{cy}) scale({s})" fill="none" stroke="{O}" stroke-width="8"><circle cx="0" cy="-18" r="14"/>'
            f'<path d="M-26,26 C-26,6 26,6 26,26" stroke-linecap="round"/></g>')


def mic(cx, cy, s=1.0):
    return (f'<g transform="translate({cx},{cy}) scale({s})" fill="none" stroke="{O}" stroke-width="8" stroke-linecap="round">'
            f'<rect x="-12" y="-36" width="24" height="44" rx="12"/><path d="M-24,0 A24,24 0 0 0 24,0"/><path d="M0,24 V36"/></g>')


def cam(cx, cy, s=1.0):
    return (f'<g transform="translate({cx},{cy}) scale({s})" fill="none" stroke="{O}" stroke-width="8" stroke-linejoin="round">'
            f'<path d="M-34,-18 H-14 L-6,-30 H6 L14,-18 H34 V26 H-34 Z"/><circle cx="0" cy="4" r="13"/></g>')


def finger(cx, cy, s=1.0):
    g = f'<g transform="translate({cx},{cy}) scale({s})" fill="none" stroke="{O}" stroke-width="6" stroke-linecap="round">'
    for i, r in enumerate((10, 20, 30)):
        g += f'<path d="M{-r},{8} A{r},{r+4} 0 1 1 {r},{8 - i*3}"/>'
    return g + '</g>'


def node(cx, cy, inner, r=58):
    return (f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="#0E1012" stroke="{O}" stroke-width="7" stroke-opacity="0.9" filter="url(#glow)"/>' + inner)


# ---- A: the phone that tells -------------------------------------------------
def a():
    b = phone(150, 290, 330, 600)
    b += eye(315, 560, 220, 52, stroke=10)
    for i, (t, w) in enumerate([("SSAID", 140), ("", 170), ("", 120)]):
        b += f'<rect x="{208}" y="{690 + i*44}" width="{w}" height="14" rx="7" fill="{O}" opacity="{0.6 - i*0.15:.2f}"/>'
    # Speech bubble from the phone's top-right.
    bub = "M440,120 H870 A40,40 0 0 1 910,160 V440 A40,40 0 0 1 870,480 H560 L470,560 L490,480 H440 A40,40 0 0 1 400,440 V160 A40,40 0 0 1 440,120 Z"
    b += f'<path d="{bub}" fill="#101215" stroke="{O}" stroke-width="14" stroke-linejoin="round" filter="url(#glow)"/>'
    lines = ["ANDROID_ID 0000…", "AD_ID 0000-0000…", "GPS 42.360,-71.058", "BSSID 6c:4f:…", "IMEI ████████"]
    for i, t in enumerate(lines):
        b += label(450, 200 + i * 56, t, 34, op=0.95 - i * 0.1)
    b += label(860, 455, "TELLING", 22, "end", 0.6)
    return svg(b)


# ---- B: the watching eye, with what it sees ----------------------------------
def b():
    s = ""
    for r, op in ((300, 0.25), (380, 0.15)):
        s += f'<circle cx="512" cy="512" r="{r}" fill="none" stroke="{O}" stroke-opacity="{op}" stroke-width="4" stroke-dasharray="10 14"/>'
    s += eye(512, 512, 560, 140, stroke=18)
    tags = [(512, 150, "SSAID"), (835, 330, "AD_ID"), (835, 700, "BSSID"), (512, 880, "BOOT"), (189, 700, "DRM_ID"), (189, 330, "GPS")]
    for x, y, t in tags:
        s += f'<rect x="{x-78}" y="{y-28}" width="156" height="56" rx="14" fill="#0E1012" stroke="{O}" stroke-width="5" filter="url(#glow)"/>'
        s += label(x, y + 10, t, 28, "middle", 0.95)
    return svg(s)


# ---- C: a loupe over the permission list -------------------------------------
def c():
    s = phone(190, 150, 420, 740)
    rows = ["LOCATION", "CAMERA", "CONTACTS", "MIC", "NEARBY", "SMS"]
    for i, t in enumerate(rows):
        y = 260 + i * 90
        s += f'<rect x="240" y="{y}" width="52" height="52" rx="12" fill="{O}" fill-opacity="0.18" stroke="{O}" stroke-width="4"/>'
        s += f'<rect x="310" y="{y+10}" width="{150 - (i % 3) * 25}" height="12" rx="6" fill="{O}" opacity="0.7"/>'
        s += f'<rect x="310" y="{y+32}" width="{100 + (i % 2) * 30}" height="10" rx="5" fill="{O}" opacity="0.35"/>'
        s += f'<circle cx="540" cy="{y+26}" r="11" fill="{O}" opacity="{0.9 if i in (0, 2) else 0.35}"/>'
    # The loupe.
    s += f'<circle cx="640" cy="560" r="190" fill="#0B0C0E" fill-opacity="0.82" stroke="{O}" stroke-width="22" filter="url(#glow)"/>'
    s += f'<path d="M775,695 L905,825" stroke="url(#orangeV)" stroke-width="58" stroke-linecap="round" filter="url(#glow)"/>'
    s += label(640, 520, "ACCESS_FINE", 34, "middle", 1)
    s += label(640, 562, "_LOCATION", 34, "middle", 1)
    s += f'<rect x="530" y="590" width="220" height="44" rx="22" fill="{O}" fill-opacity="0.2" stroke="{O}" stroke-width="4"/>'
    s += label(640, 622, "68 APPS", 28, "middle", 1)
    return svg(s)


# ---- D: everything flowing out of the phone ----------------------------------
def d():
    s = ""
    nodes = []
    for i, f in enumerate([pin, person, mic, cam, wifi, finger]):
        a = math.radians(-90 + i * 60)
        x, y = 512 + 340 * math.cos(a), 512 + 340 * math.sin(a)
        nodes.append((x, y, f))
        s += (f'<path d="M512,512 L{x:.0f},{y:.0f}" stroke="{O}" stroke-width="6" stroke-dasharray="4 18" '
              f'stroke-linecap="round" opacity="0.75"/>')
    for r in (150, 230):
        s += f'<circle cx="512" cy="512" r="{r}" fill="none" stroke="{O}" stroke-opacity="0.18" stroke-width="4"/>'
    s += phone(412, 330, 200, 364, r=40)
    s += eye(512, 495, 120, 30, stroke=7)
    for x, y, f in nodes:
        s += node(x, y, f(x, y + (4 if f in (pin,) else 0), 1.0))
    return svg(s)


os.makedirs(OUT, exist_ok=True)
for name, f in (("A", a), ("B", b), ("C", c), ("D", d)):
    open(os.path.join(OUT, f"tattletale-{name}.svg"), "w").write(f())
print("ok")
