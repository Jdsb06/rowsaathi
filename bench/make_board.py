#!/usr/bin/env python3
"""Render original, fictional departure boards as PNG (for printing, monitor display and the emulator poster).

Usage: python3 bench/make_board.py OUT.png [--cover-pf 12627] [--rows "12672,HILL ROAD,16:20,4;..."]
"""
import argparse
from PIL import Image, ImageDraw, ImageFont

DEFAULT = "12672,HILL ROAD,16:20,4;12627,LAKE END,16:25,6;12677,WEST PARK,16:30,9"
BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
MONO = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf"

def render(rows, cover=None, w=1600, h=900):
    img = Image.new("RGB", (w, h), (12, 18, 30))
    d = ImageDraw.Draw(img)
    size = int(h * 0.075)
    head, body = ImageFont.truetype(BOLD, size), ImageFont.truetype(MONO, size)
    cols = [0.05, 0.25, 0.64, 0.84]
    top, gap = h * 0.12, size * 2.0
    for i, t in enumerate(["TRAIN", "DESTINATION", "TIME", "PF"]):
        d.text((cols[i] * w, top), t, font=head, fill=(255, 210, 102))
    for r, (train, dest, time, pf) in enumerate(rows):
        y = top + gap * (r + 1)
        for i, v in enumerate([train, dest, time, pf]):
            if v:
                d.text((cols[i] * w, y), v, font=body, fill=(250, 249, 244))
        if cover and train == cover:  # a matte paper mask over the platform cell
            d.rectangle([cols[3] * w - 10, y - 8, w - 20, y + size + 14], fill=(120, 110, 95))
    return img

if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("out"); ap.add_argument("--rows", default=DEFAULT); ap.add_argument("--cover-pf")
    a = ap.parse_args()
    rows = [tuple(x.split(",")) for x in a.rows.split(";")]
    render(rows, a.cover_pf).save(a.out)
    print("wrote", a.out)
