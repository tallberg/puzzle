"""Generates the bundled puzzle pictures and sound effects (no third-party assets needed)."""
import math
import os
import random
import struct
import wave

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
W, H = 1200, 900
S = 2  # supersampling for smooth edges


def canvas(sky):
    img = Image.new("RGB", (W * S, H * S), sky)
    return img, ImageDraw.Draw(img)


def e(d, cx, cy, rx, ry, fill, outline=None, width=0):
    d.ellipse([(cx - rx) * S, (cy - ry) * S, (cx + rx) * S, (cy + ry) * S], fill=fill,
              outline=outline, width=width * S)


def r(d, x0, y0, x1, y1, fill, radius=0):
    d.rounded_rectangle([x0 * S, y0 * S, x1 * S, y1 * S], radius=radius * S, fill=fill)


def poly(d, pts, fill):
    d.polygon([(x * S, y * S) for x, y in pts], fill=fill)


def save(img, name):
    img = img.resize((W, H), Image.LANCZOS)
    img.save(os.path.join(ROOT, "drawable-nodpi", name + ".webp"), "WEBP", quality=88)


def cloud(d, x, y, s=1.0):
    for dx, dy, rr in [(-60, 10, 45), (0, -15, 60), (60, 10, 45), (0, 20, 50)]:
        e(d, x + dx * s, y + dy * s, rr * s, rr * s, "white")


def sun(d, x, y, rad=80):
    for i in range(12):
        a = i * math.pi / 6
        poly(d, [(x + math.cos(a - 0.12) * (rad + 10), y + math.sin(a - 0.12) * (rad + 10)),
                 (x + math.cos(a) * (rad + 55), y + math.sin(a) * (rad + 55)),
                 (x + math.cos(a + 0.12) * (rad + 10), y + math.sin(a + 0.12) * (rad + 10))], "#FFB000")
    e(d, x, y, rad, rad, "#FFD23F")
    face(d, x, y, rad * 0.9)


def face(d, x, y, size, eye="#3B2A20"):
    e(d, x - size * 0.33, y - size * 0.15, size * 0.09, size * 0.12, eye)
    e(d, x + size * 0.33, y - size * 0.15, size * 0.09, size * 0.12, eye)
    d.arc([(x - size * 0.35) * S, (y - size * 0.1) * S, (x + size * 0.35) * S, (y + size * 0.45) * S],
          20, 160, fill=eye, width=int(size * 0.08) * S)
    e(d, x - size * 0.55, y + size * 0.15, size * 0.12, size * 0.08, "#FF8FA3")
    e(d, x + size * 0.55, y + size * 0.15, size * 0.12, size * 0.08, "#FF8FA3")


def house():
    img, d = canvas("#8FD3FF")
    sun(d, 1000, 160)
    cloud(d, 300, 150)
    e(d, 600, 1250, 1100, 500, "#7ED957")
    r(d, 300, 420, 700, 760, "#FF6B6B", 10)
    poly(d, [(260, 440), (500, 220), (740, 440)], "#8B5A3C")
    r(d, 450, 580, 550, 760, "#FFD23F", 40)
    r(d, 340, 480, 420, 560, "#BDE8FF", 8)
    r(d, 580, 480, 660, 560, "#BDE8FF", 8)
    r(d, 900, 520, 950, 780, "#8B5A3C")
    e(d, 925, 470, 120, 130, "#3FAE4A")
    for x in [140, 230, 820, 1080]:
        e(d, x, 800, 22, 22, "#FF5C8A")
        e(d, x, 800, 9, 9, "#FFD23F")
    save(img, "puzzle_house")


def fish():
    img, d = canvas("#2FA6E8")
    for i in range(6):
        e(d, 600, 1100 + i * 4, 1000, 300, "#F2D492")
    for x in [120, 220, 1000, 1100]:
        for k in range(5):
            e(d, x + math.sin(k) * 15, 820 - k * 60, 25, 40, "#3FAE4A")
    poly(d, [(820, 450), (1020, 320), (1020, 580)], "#FF8A3D")
    e(d, 580, 450, 300, 200, "#FF8A3D")
    for x in [480, 600]:
        r(d, x, 270, x + 50, 630, "white")
    e(d, 400, 410, 45, 45, "white")
    e(d, 410, 410, 22, 22, "#222222")
    d.arc([330 * S, 440 * S, 430 * S, 520 * S], 20, 120, fill="#7A3B10", width=8 * S)
    for (x, y, rr) in [(260, 300, 30), (220, 200, 22), (270, 110, 16), (1050, 180, 26), (980, 100, 18)]:
        e(d, x, y, rr, rr, None, outline="white", width=6)
    save(img, "puzzle_fish")


def rainbow():
    img, d = canvas("#BDE8FF")
    colors = ["#FF5C5C", "#FF9F3D", "#FFD23F", "#7ED957", "#4CB6F0", "#7A6CF0", "#B57EDC"]
    for i, c in enumerate(colors):
        rr = 520 - i * 48
        e(d, 600, 760, rr, rr, c)
    e(d, 600, 760, 520 - len(colors) * 48, 520 - len(colors) * 48, "#BDE8FF")
    r(d, 0, 760, 1200, 900, "#7ED957")
    cloud(d, 170, 740, 1.5)
    cloud(d, 1030, 740, 1.5)
    sun(d, 1050, 140, 60)
    save(img, "puzzle_rainbow")


def car():
    img, d = canvas("#A6E3FF")
    cloud(d, 250, 160)
    cloud(d, 900, 120, 0.8)
    r(d, 0, 640, 1200, 900, "#666A73")
    for x in range(40, 1200, 220):
        r(d, x, 760, x + 120, 780, "white", 6)
    r(d, 0, 600, 1200, 640, "#7ED957")
    r(d, 220, 420, 980, 660, "#E8343A", 60)
    poly(d, [(380, 430), (470, 260), (760, 260), (860, 430)], "#E8343A")
    poly(d, [(420, 420), (490, 290), (600, 290), (600, 420)], "#BDE8FF")
    poly(d, [(630, 420), (630, 290), (740, 290), (810, 420)], "#BDE8FF")
    e(d, 950, 500, 30, 25, "#FFD23F")
    r(d, 210, 520, 260, 560, "#FF8A3D", 10)
    for x in [400, 800]:
        e(d, x, 660, 95, 95, "#222222")
        e(d, x, 660, 45, 45, "#CCCCCC")
    save(img, "puzzle_car")


def flowers():
    img, d = canvas("#C9F0FF")
    r(d, 0, 600, 1200, 900, "#7ED957")
    sun(d, 140, 140, 60)
    specs = [(250, 470, "#FF5C8A"), (600, 380, "#FFD23F"), (950, 480, "#B57EDC")]
    for x, y, col in specs:
        r(d, x - 12, y, x + 12, 860, "#3FAE4A")
        e(d, x + 70, y + 230, 70, 30, "#3FAE4A")
        for i in range(8):
            a = i * math.pi / 4
            e(d, x + math.cos(a) * 85, y + math.sin(a) * 85, 60, 60, col)
        e(d, x, y, 65, 65, "#FF9F3D" if col != "#FF9F3D" else "#FFD23F")
    # butterfly
    bx, by = 800, 170
    e(d, bx - 55, by - 30, 55, 50, "#4CB6F0")
    e(d, bx + 55, by - 30, 55, 50, "#4CB6F0")
    e(d, bx - 45, by + 45, 40, 35, "#FF8A3D")
    e(d, bx + 45, by + 45, 40, 35, "#FF8A3D")
    r(d, bx - 10, by - 60, bx + 10, by + 80, "#3B2A20", 10)
    save(img, "puzzle_flowers")


def cat():
    img, d = canvas("#FFE3EC")
    for x in range(0, 1300, 150):
        for y in range(0, 1000, 150):
            e(d, x + (75 if (y // 150) % 2 else 0), y, 14, 14, "#FFC2D4")
    poly(d, [(330, 330), (380, 80), (560, 250)], "#FF9F3D")
    poly(d, [(870, 330), (820, 80), (640, 250)], "#FF9F3D")
    poly(d, [(380, 280), (400, 150), (500, 250)], "#FFC2D4")
    poly(d, [(820, 280), (800, 150), (700, 250)], "#FFC2D4")
    e(d, 600, 480, 340, 300, "#FF9F3D")
    e(d, 600, 600, 170, 120, "#FFE0B8")
    for x in [470, 730]:
        e(d, x, 420, 55, 65, "white")
        e(d, x + 8, 430, 30, 40, "#2E7D32")
        e(d, x + 18, 412, 10, 10, "white")
    poly(d, [(570, 540), (630, 540), (600, 575)], "#FF5C8A")
    d.arc([520 * S, 540 * S, 600 * S, 620 * S], 10, 150, fill="#7A3B10", width=7 * S)
    d.arc([600 * S, 540 * S, 680 * S, 620 * S], 30, 170, fill="#7A3B10", width=7 * S)
    for dy in [-20, 20]:
        d.line([(480 * S, (580 + dy) * S), (300 * S, (560 + dy * 2) * S)], fill="#7A3B10", width=5 * S)
        d.line([(720 * S, (580 + dy) * S), (900 * S, (560 + dy * 2) * S)], fill="#7A3B10", width=5 * S)
    for x in [440, 520, 680, 760]:
        r(d, x - 20, 230, x + 20, 300, "#E0751A", 15)
    save(img, "puzzle_cat")


def rocket():
    img, d = canvas("#1B1F4B")
    rnd = random.Random(3)
    for _ in range(90):
        x, y, s = rnd.randint(0, 1200), rnd.randint(0, 900), rnd.randint(3, 8)
        e(d, x, y, s, s, "#FFF6C0")
    e(d, 1000, 720, 160, 160, "#B57EDC")
    d.arc([780 * S, 660 * S, 1220 * S, 790 * S], 160, 380, fill="#FFD23F", width=14 * S)
    e(d, 170, 150, 80, 80, "#F2F2F2")
    e(d, 140, 130, 18, 18, "#D0D0D0")
    e(d, 200, 180, 12, 12, "#D0D0D0")
    poly(d, [(520, 600), (470, 760), (560, 660)], "#E8343A")
    poly(d, [(680, 600), (730, 760), (640, 660)], "#E8343A")
    poly(d, [(540, 690), (600, 850), (660, 690)], "#FF9F3D")
    poly(d, [(565, 690), (600, 800), (635, 690)], "#FFD23F")
    e(d, 600, 430, 110, 280, "#F2F2F2")
    poly(d, [(510, 290), (600, 120), (690, 290)], "#E8343A")
    r(d, 500, 280, 700, 300, "#E8343A")
    e(d, 600, 400, 55, 55, "#4CB6F0", outline="#9AA0A6", width=12)
    r(d, 530, 640, 670, 700, "#9AA0A6", 10)
    save(img, "puzzle_rocket")


def duck():
    img, d = canvas("#A6E3FF")
    cloud(d, 950, 150)
    r(d, 0, 560, 1200, 900, "#7ED957")
    e(d, 600, 760, 520, 150, "#4CB6F0")
    for x in [200, 330, 900, 1030]:
        e(d, x, 760, 40, 8, "#8ED3FF")
    for x in [90, 130, 1100, 1140]:
        r(d, x - 8, 380, x + 8, 640, "#3FAE4A", 6)
        e(d, x, 400, 18, 50, "#8B5A3C")
    e(d, 600, 640, 230, 140, "#FFD23F")
    poly(d, [(800, 600), (900, 540), (860, 650)], "#FFD23F")
    e(d, 470, 430, 130, 130, "#FFD23F")
    e(d, 640, 610, 120, 70, "#FFC400")
    e(d, 440, 400, 22, 26, "#222222")
    e(d, 446, 392, 8, 8, "white")
    poly(d, [(360, 440), (260, 465), (360, 490)], "#FF8A3D")
    e(d, 450, 470, 26, 14, "#FF8FA3")
    save(img, "puzzle_duck")


SW = 400  # sticker size


def sticker(name, draw):
    """Single object on a transparent background, used by the shadow-matching game."""
    img = Image.new("RGBA", (SW * S, SW * S), (0, 0, 0, 0))
    draw(ImageDraw.Draw(img))
    img = img.resize((SW, SW), Image.LANCZOS)
    img.save(os.path.join(ROOT, "drawable-nodpi", "sticker_" + name + ".webp"), "WEBP", quality=90)


def st_cat(d):
    poly(d, [(90, 150), (110, 35), (195, 105)], "#FF9F3D")
    poly(d, [(310, 150), (290, 35), (205, 105)], "#FF9F3D")
    poly(d, [(112, 125), (120, 70), (165, 112)], "#FFC2D4")
    poly(d, [(288, 125), (280, 70), (235, 112)], "#FFC2D4")
    e(d, 200, 225, 150, 135, "#FF9F3D")
    e(d, 200, 280, 75, 55, "#FFE0B8")
    for x in [145, 255]:
        e(d, x, 200, 26, 30, "white")
        e(d, x + 4, 205, 14, 19, "#2E7D32")
    poly(d, [(185, 255), (215, 255), (200, 272)], "#FF5C8A")


def st_duck(d):
    poly(d, [(330, 250), (390, 195), (370, 295)], "#FFD23F")
    e(d, 225, 275, 145, 85, "#FFD23F")
    e(d, 140, 150, 78, 78, "#FFD23F")
    e(d, 245, 270, 75, 42, "#FFC400")
    e(d, 120, 135, 12, 14, "#222222")
    poly(d, [(72, 152), (15, 172), (72, 192)], "#FF8A3D")


def st_fish(d):
    poly(d, [(290, 200), (390, 115), (390, 285)], "#FF8A3D")
    e(d, 185, 200, 150, 105, "#FF8A3D")
    e(d, 150, 200, 15, 96, "white")
    e(d, 220, 200, 15, 98, "white")
    e(d, 90, 180, 22, 22, "white")
    e(d, 95, 180, 11, 11, "#222222")


def st_car(d):
    r(d, 100, 105, 290, 200, "#E8343A", 30)
    r(d, 25, 175, 375, 285, "#E8343A", 30)
    r(d, 122, 125, 188, 185, "#BDE8FF", 8)
    r(d, 202, 125, 270, 185, "#BDE8FF", 8)
    for x in [105, 295]:
        e(d, x, 290, 48, 48, "#333333")
        e(d, x, 290, 18, 18, "#CCCCCC")
    e(d, 360, 210, 12, 10, "#FFD23F")


def st_rocket(d):
    poly(d, [(145, 255), (100, 365), (175, 305)], "#E8343A")
    poly(d, [(255, 255), (300, 365), (225, 305)], "#E8343A")
    poly(d, [(165, 320), (200, 398), (235, 320)], "#FF9F3D")
    e(d, 200, 215, 70, 160, "#DDE3EA")
    poly(d, [(140, 125), (200, 25), (260, 125)], "#E8343A")
    e(d, 200, 195, 32, 32, "#4CB6F0", outline="#9AA0A6", width=8)


def st_house(d):
    r(d, 255, 70, 295, 160, "#8B5A3C")
    r(d, 80, 180, 320, 375, "#FF6B6B", 8)
    poly(d, [(45, 200), (200, 45), (355, 200)], "#8B5A3C")
    r(d, 170, 275, 230, 375, "#FFD23F", 25)
    r(d, 102, 220, 152, 270, "#BDE8FF", 6)
    r(d, 248, 220, 298, 270, "#BDE8FF", 6)


def st_tree(d):
    r(d, 178, 230, 222, 385, "#8B5A3C", 8)
    e(d, 135, 195, 80, 72, "#3FAE4A")
    e(d, 265, 195, 80, 72, "#3FAE4A")
    e(d, 200, 140, 110, 105, "#3FAE4A")
    for x, y in [(150, 170), (240, 120), (265, 215), (180, 240)]:
        e(d, x, y, 16, 16, "#E8343A")


def st_sun(d):
    sun(d, 200, 200, rad=110)


STICKERS = {"cat": st_cat, "duck": st_duck, "fish": st_fish, "car": st_car,
            "rocket": st_rocket, "house": st_house, "tree": st_tree, "sun": st_sun}


def tone_file(name, notes, rate=22050):
    """notes: list of (freq_start, freq_end, seconds, volume)."""
    frames = bytearray()
    for f0, f1, dur, vol in notes:
        n = int(rate * dur)
        phase = 0.0
        for i in range(n):
            t = i / n
            f = f0 + (f1 - f0) * t
            phase += 2 * math.pi * f / rate
            env = min(1.0, i / (rate * 0.005)) * (1 - t) ** 1.5
            s = (math.sin(phase) + 0.3 * math.sin(2 * phase)) / 1.3
            frames += struct.pack("<h", int(32767 * vol * env * s))
    with wave.open(os.path.join(ROOT, "raw", name + ".wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(bytes(frames))


if __name__ == "__main__":
    os.makedirs(os.path.join(ROOT, "drawable-nodpi"), exist_ok=True)
    os.makedirs(os.path.join(ROOT, "raw"), exist_ok=True)
    for fn in [house, fish, rainbow, car, flowers, cat, rocket, duck]:
        fn()
    for name, draw in STICKERS.items():
        sticker(name, draw)
    tone_file("pick", [(500, 700, 0.07, 0.4)])
    tone_file("snap", [(660, 990, 0.09, 0.7), (990, 1320, 0.12, 0.6)])
    tone_file("wrong", [(330, 250, 0.16, 0.45)])
    tone_file("win", [(523, 523, 0.14, 0.6), (659, 659, 0.14, 0.6), (784, 784, 0.14, 0.6),
                      (1047, 1047, 0.45, 0.7)])
