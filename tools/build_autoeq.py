"""Build Aura's offline AutoEq catalog from pinned upstream data (Python 3.10+)."""
from hashlib import sha256
from io import BytesIO
from math import cos, sin, pi, log10, ceil
from pathlib import Path
import re
import sys
from urllib.parse import unquote
from urllib.request import urlopen
from zipfile import ZipFile

REV = '7ae0f56d53074872b028649617a22bbb4232feb7'
BASE = f'https://raw.githubusercontent.com/jaakkopasanen/AutoEq/{REV}/'
OUT = Path(__file__).resolve().parents[1] / 'app/src/main/assets/autoeq'
CENTERS = [31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000]


def source(path, digest):
    if len(sys.argv) > 1:
        data = (Path(sys.argv[1]) / ('eq-' + Path(path).name)).read_bytes()
    else:
        with urlopen(BASE + path, timeout=60) as response:
            data = response.read(9_000_000)
    if sha256(data).hexdigest() != digest:
        raise ValueError('Unexpected upstream data: ' + path)
    return data


def response(center, gain, rate, hz):
    w = 2 * pi * min(center / rate, .45)
    f = 2 * pi * hz / rate
    x = (cos(f) - cos(w)) ** 2
    y = (sin(w) * sin(f) / (2 * 1.414)) ** 2
    a = 10 ** (gain / 20)
    return 10 * log10((x + y * a) / (x + y / a))


def projection(freqs):
    rows = [[response(c, 1, 48000, hz) for hz in freqs] for c in CENTERS]
    matrix = [[sum(x*y for x, y in zip(a, b)) + (.15 if i == j else 0)
               for j, b in enumerate(rows)] + a for i, a in enumerate(rows)]
    for i, row in enumerate(matrix):
        scale = row[i]
        row[:] = [v / scale for v in row]
        for j, other in enumerate(matrix):
            if i != j:
                other[:] = [a - other[i]*b for a, b in zip(other, row)]
    return [row[len(rows):] for row in matrix]


def main():
    archive = source('results/hesuvi.zip', '96cc6df6cad65523c120cfd263f2c42a32eeb8a14a82dbfda25f23699c50c00b')
    index = source('results/README.md', '3efd4a0876bc9422eea633970ca08cfd3eb222c5f7d85ca1706826b593455ffd').decode()
    license_text = source('LICENSE', 'a6e96e96a51b5bd7df0b926c325f7cef267064bc4b3c013a61a7565521a6a77a').decode()
    names = {m[1]: unquote(m[2]) for m in re.finditer(r'^- \[(.+)\]\(\./([^/]+)/', index, re.M)}
    curves = {}
    with ZipFile(BytesIO(archive)) as z:
        for item in z.infolist():
            name = ' '.join(item.filename[3:-4].split('/')).replace('T+A T+A ', 'T+A ').replace('W+G W+G ', 'W+G ')
            if name not in names or name in curves:
                name = name.replace('NF ACOUS ', 'NF Audio ').replace('KEFINE Klanar', 'Kefine Klanar').replace('KBEAR F1', 'KBEar F1')
            if name not in names or name in curves:
                raise ValueError(name)
            points = [pair.split() for pair in z.read(item).decode().removeprefix('GraphicEQ: ').split(';')]
            freqs = [int(f) for f, _ in points]
            if not curves:
                grid = freqs
                weights = projection(grid)
            if freqs != grid:
                raise ValueError('Unexpected frequency grid')
            db = [float(g) for _, g in points]
            curves[name] = [max(-12, min(12, round(sum(w*g for w, g in zip(row, db))))) for row in weights]
    if curves.keys() != names.keys():
        raise ValueError('Incomplete archive')
    rates = (8000, 11025, 12000, 16000, 22050, 24000, 32000, 44100, 48000, 88200, 96000, 192000)
    samples = [(rate, 20 * 2**(i/24)) for rate in rates for i in range(241) if 20 * 2**(i/24) < rate / 2]
    table = [{g: [response(c, g, r, f) if c <= .45*r else 0.0 for r, f in samples]
              for g in range(-12, 13)} for c in CENTERS]
    lines = []
    for name, gains in sorted(curves.items(), key=lambda pair: pair[0].casefold()):
        while True:
            peak = max(map(sum, zip(*(t[g] for t, g in zip(table, gains)))))
            if peak <= 11.5:
                break
            gains[gains.index(max(gains))] -= 1
        headroom = min(12, max(0, max(gains), ceil(peak + .5)))
        lines.append(f'{name}\t{names[name]}\t{-headroom}\t' + ','.join(map(str, gains)))
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / 'profiles.tsv').write_bytes(('\n'.join(lines) + '\n').encode())
    (OUT / 'NOTICE.txt').write_bytes((f'AutoEq — https://github.com/jaakkopasanen/AutoEq/tree/{REV}/results\n'
        'Recommended HeSuVi GraphicEQ curves adapted to Aura’s ten integer-gain peaking filters. '
        'Measurement sources are credited per model. These are approximations, not official FixedBandEQ exports.\n\n' + license_text).encode())
    print(len(lines), 'profiles')


if __name__ == '__main__':
    main()
