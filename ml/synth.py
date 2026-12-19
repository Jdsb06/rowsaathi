"""Generated LED-board strips (no real photos are used for training). 32 px high, variable width."""
import numpy as np, random
from PIL import Image, ImageDraw, ImageFont, ImageFilter
CH = "0123456789:AD"            # class 0 is the CTC blank; spaces, cell borders and clutter are blank too
H = 32
F57 = {'0':"01110 10001 10011 10101 11001 10001 01110",'1':"00100 01100 00100 00100 00100 00100 01110",'2':"01110 10001 00001 00110 01000 10000 11111",
'3':"01110 10001 00001 00110 00001 10001 01110",'4':"00010 00110 01010 10010 11111 00010 00010",'5':"11111 10000 11110 00001 00001 10001 01110",
'6':"00110 01000 10000 11110 10001 10001 01110",'7':"11111 00001 00010 00100 00100 00100 00100",'8':"01110 10001 10001 01110 10001 10001 01110",
'9':"01110 10001 10001 01111 00001 00010 01100",'A':"01110 10001 10001 11111 10001 10001 10001",'D':"11110 10001 10001 10001 10001 10001 11110",':':"0 0 1 0 1 0 0"}
TTF = ["/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf","/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf","/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
"/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf","/usr/share/fonts/truetype/liberation/LiberationMono-Bold.ttf","/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
"/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf","/usr/share/fonts/truetype/noto/NotoSansMono-Regular.ttf","/usr/share/fonts/truetype/crosextra/Carlito-Bold.ttf"]
_fc = {}
def font(p, s):
    if (p, s) not in _fc: _fc[(p, s)] = ImageFont.truetype(p, s)
    return _fc[(p, s)]
def slash(g, style):
    """Line through a zero: '\\' or '/'."""
    h, w = g.shape; g = g.copy(); m = random.randint(0, max(1, round(w * .18))); th = random.randint(1, max(1, round(w / 4.5)))
    for y in range(m, h - m):
        t = (y - m) / max(1, h - 2 * m - 1); x = m + t * (w - 2 * m - 1)
        if style == 2: x = w - 1 - x
        x = int(round(x)); x -= th // 2; g[y, max(0, x):min(w, max(0, x) + th)] = 1
    return g
def octa(c, w, h, t):
    """Wide rounded LED digits with t-dot strokes, as on multi-line boards."""
    im = Image.new('L', (w, h)); d = ImageDraw.Draw(im); m = h // 2; x1, y1 = w - 1, h - 1; k = min(2, w // 4)
    def ln(*p): d.line(p, fill=1, width=t)
    o = t // 2; l, r, u, b = o, x1 - (t - 1 - o), o, y1 - (t - 1 - o)
    def ring(a, z): d.line([(l + k, a), (r - k, a), (r, a + k), (r, z - k), (r - k, z), (l + k, z), (l, z - k), (l, a + k), (l + k, a)], fill=1, width=t)
    if c == '0': ring(u, b)
    elif c == '1': im = Image.new('L', (max(3, w // 2), h)); d = ImageDraw.Draw(im); x = im.width - t; d.rectangle((x, 0, x + t - 1, y1), fill=1); d.line((0, k + 1, x, 1), fill=1, width=t); (random.random() < .4) and d.rectangle((0, y1 - t + 1, im.width, y1), fill=1)
    elif c == '2': d.line([(l, u + k), (l + k, u), (r - k, u), (r, u + k), (r, m - k), (l, b - k), (l, b), (r, b)], fill=1, width=t)
    elif c == '3': d.line([(l, u + k), (l + k, u), (r - k, u), (r, u + k), (r, m - k), (r - k, m), (l + k, m)], fill=1, width=t); d.line([(r - k, m), (r, m + k), (r, b - k), (r - k, b), (l + k, b), (l, b - k)], fill=1, width=t)
    elif c == '4':
        q = random.choice((w // 3, w // 2, w * 2 // 3)); d.line([(random.choice((l, q)), u), (l, h * 2 // 3), (r, h * 2 // 3)], fill=1, width=t); d.line([(max(q, r - k), random.choice((u, m // 2))), (max(q, r - k), b)], fill=1, width=t)
    elif c == '5': d.line([(r, u), (l, u), (l, m), (r - k, m), (r, m + k), (r, b - k), (r - k, b), (l + k, b), (l, b - k)], fill=1, width=t)
    elif c == '6': ring(m, b); d.line([(l, b - k), (l, u + k), (l + k, u), (r - k, u), (r, u + k)], fill=1, width=t)
    elif c == '7': d.line([(l, u), (r, u), (r, u + k), (w // 2, m), (w // 2, b)], fill=1, width=t)
    elif c == '8': ring(u, m); ring(m, b)
    elif c == '9': ring(u, m); d.line([(r, u + k), (r, b - k), (r - k, b), (l + k, b), (l, b - k)], fill=1, width=t)
    elif c == 'A': d.line([(l, b), (l, u + k), (l + k, u), (r - k, u), (r, u + k), (r, b)], fill=1, width=t); ln(l, m, r, m)
    elif c == 'D': d.line([(l, u), (r - k, u), (r, u + k), (r, b - k), (r - k, b), (l, b), (l, u)], fill=1, width=t)
    elif c == ':': return np.pad(np.array([[1] * t if i in (h // 3, h // 3 + t - 1, h * 2 // 3, h * 2 // 3 + t - 1) else [0] * t for i in range(h)], np.float32), ((0, 0), (0, 0)))
    return np.asarray(im, np.float32)
def glyphs():
    """Returns a function char -> dot bitmap (all same height) for one randomly chosen board font."""
    kind = random.random(); z = random.choice((0, 1, 1, 1, 2)) if kind < .65 else 0
    if kind < .15:
        G = {c: np.array([[int(v) for v in r] for r in s.split()], np.float32) for c, s in F57.items()}
        G['0'] = slash(np.array([[int(v) for v in r] for r in "01110 10001 10001 10001 10001 10001 01110".split()], np.float32), z) if z else G['0'] * 0 + np.array([[int(v) for v in r] for r in "01110 10001 10001 10001 10001 10001 01110".split()], np.float32)
        if random.random() < .4: G = {c: np.kron(g, np.ones((2, 2), np.float32)) for c, g in G.items()}
    elif kind < .65:
        h = random.randint(10, 17); w = max(6, round(h * random.uniform(.5, .78))); t = random.choice((1, 2, 2, 3)) if h > 12 else random.choice((1, 2))
        G = {c: octa(c, w, h, t) for c in CH}
        if z: G['0'] = slash(G['0'], z)
    else:
        f = font(random.choice(TTF), random.randint(14, 30)); G = {}; box = f.getbbox("0123456789AD")
        for c in CH:
            w = max(2, round(f.getlength(c))); im = Image.new('L', (w, box[3] - box[1])); ImageDraw.Draw(im).text((0, -box[1]), c, font=f, fill=255)
            G[c] = (np.asarray(im, np.float32) > 110).astype(np.float32)
        z = random.choice((0, 0, 0, 1, 2))
        if z: G['0'] = slash(G['0'], z)
    return G
def label():
    r = random.random(); d = lambda n: ''.join(random.choice("01234567890005568") for _ in range(n)); t = f"{random.randint(0,23):02d}:{random.randint(0,59):02d}"
    pf = random.choice([str(random.randint(1, 23)), f"{random.randint(1,23):02d}", f"{random.randint(1,23):02d}"])
    if r < .40: return random.choice("0012") + d(4)
    if r < .80: return t + random.choice([' ', '  ', '', '   ']) + random.choice("AD") + random.choice([' ', '', '  ', '   ']) + pf
    if r < .86: return t + random.choice(['  ', '   ']) + pf
    if r < .90: return t
    if r < .96: return pf
    return ''
def sample():
    s = label(); G = glyphs(); h = G['0'].shape[0]; gap = random.choice((1, 1, 2, 2, 3)) if h > 8 else 1
    parts = [np.zeros((h, random.randint(0, 3 * gap + 4)), np.float32)]
    grid = random.random() < .3; borders = []                              # table lines between cells
    def add(p): parts.append(p)
    def edge(): borders.append(sum(p.shape[1] for p in parts)); add(np.zeros((h, random.randint(2, max(3, h // 2)))))
    if grid and random.random() < .6: edge()
    for i, c in enumerate(s):
        if grid and c in 'AD' and (not s[i - 1] == ' '): add(np.zeros((h, random.randint(1, 3)))); edge()
        if c == ' ':
            add(np.zeros((h, random.randint(2, max(3, h // 2)))))
            if grid and s[i - 1] != ' ': edge()
        else: add(G[c]); add(np.zeros((h, gap)))
    if grid and random.random() < .6: add(np.zeros((h, random.randint(1, h // 3)))); edge()
    parts.append(np.zeros((h, random.randint(0, 3 * gap + 4)))); g = np.concatenate(parts, 1)
    if g.shape[1] < h: g = np.pad(g, ((0, 0), (0, h - g.shape[1])))
    g = np.pad(g, ((random.randint(0, max(1, h // 3)), random.randint(0, max(1, h // 3))), (0, 0)))
    # clutter at the edges: neighbouring name letters or rows, cell borders
    W = g.shape[1]
    if random.random() < .2: g[0 if random.random() < .5 else -1, :] = np.maximum(g[0 if random.random() < .5 else -1, :], (np.random.rand(W) < .5))
    k = random.randint(5, 8); big = np.kron(g, np.ones((k, k), np.float32))
    if random.random() < .65:                                              # visible separate dots
        yy, xx = np.mgrid[0:k, 0:k] - (k - 1) / 2; r = random.uniform(.32, .62) * k
        big *= np.tile(1 / (1 + np.exp((np.hypot(yy, xx) - r) * 2.5)), g.shape).astype(np.float32)
    im = Image.fromarray((np.clip(big, 0, 1) * 255).astype(np.uint8))
    if borders:
        a = np.asarray(im).copy(); lw = random.randint(max(1, k // 3), k + 3); v = random.randint(140, 255)
        for x in borders: a[:, x * k:x * k + lw] = v
        for y in (0, a.shape[0] - lw):
            if random.random() < .6: a[y:y + lw, :] = v
        im = Image.fromarray(a)
    if random.random() < .25:                                              # LED refresh: some lines dimmer
        a = np.asarray(im, np.float32).copy(); per = random.choice((2, 3, 4, 8)); ph = random.randint(0, per - 1)
        for y in range(g.shape[0]):
            if y % per == ph: a[y * k:(y + 1) * k] *= random.uniform(.15, .7)
        im = Image.fromarray(a.astype(np.uint8))
    if random.random() < .25:                                              # cell borders
        d = ImageDraw.Draw(im); w = random.randint(2, k + 2)
        for y in random.sample((1, im.height - 2), random.randint(1, 2)): d.line((0, y, im.width, y + random.randint(-k, k)), fill=random.randint(120, 255), width=w)
        if random.random() < .6: x = random.choice((1, im.width - 2)); d.line((x, 0, x, im.height), fill=random.randint(120, 255), width=w)
    if random.random() < .22:                                              # wall, frame or reflections beside the last cell
        d = ImageDraw.Draw(im); x = im.width; w = random.randint(k, int(im.height * .7)); n = Image.new('L', (w, im.height), random.randint(20, 255))
        if random.random() < .5:
            e = ImageDraw.Draw(n); e.rectangle((0, 0, w, im.height), fill=20)
            for _ in range(random.randint(2, 6)): e.arc((random.randint(-w, w // 2), random.randint(-9, im.height), random.randint(w // 2, 2 * w) + w, im.height + random.randint(0, 60)), random.randint(0, 180), random.randint(181, 360), fill=random.randint(80, 220), width=random.randint(2, k))
        c = Image.new('L', (x + w + k, im.height)); c.paste(im, (0, 0)); c.paste(n, (x + k, 0)); im = c
    sh = random.uniform(-.22, .22); rot = random.uniform(-.035, .035)      # slant, residual tilt
    im = im.transform(im.size, Image.AFFINE, (1, sh, -sh * im.height / 2, rot, 1, -rot * im.width / 2), Image.BILINEAR)
    im = im.filter(ImageFilter.GaussianBlur(random.uniform(.25, 1.1) * k))
    sc = H / im.height; mid = random.uniform(.45, 1.2)                     # camera resolution
    im = im.resize((max(8, int(im.width * sc * random.uniform(.72, 1.3))), H), Image.BILINEAR)
    if mid < 1: im = im.resize((max(8, int(im.width * mid)), max(10, int(H * mid))), Image.BILINEAR).resize(im.size, Image.BILINEAR)
    a = np.asarray(im, np.float32) / 255; a = np.clip(a * random.uniform(1., 2.6), 0, 1)
    bg = random.uniform(0, .45); a = bg + (1 - bg) * a
    if random.random() < .3: a += random.uniform(0, .3) * np.linspace(0, 1, a.shape[1])[None] * random.choice((-1, 1))
    a += np.random.randn(*a.shape).astype(np.float32) * random.uniform(0, .07)
    return norm(a), [CH.index(c) + 1 for c in s if c != ' ']
def norm(a): return ((a - a.mean()) / (a.std() + 1e-3)).astype(np.float32)
