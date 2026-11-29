"""Draws the dock/train layout sheets from the same numbers the mod uses.

Run:  python tools/draw_layout.py
Out:  output/stage3/preview/layout_top.png | layout_side.png | layout_door.png

Every coordinate below is dock-local block space, i.e. blueprint coordinates plus the dock origin,
which is what TrainRig.anchorFor() feeds into the entity position. Nothing here is measured off a
screenshot: the boxes come from model.bin (hull/door) and dock.json (floor strip only since v4).
"""
from PIL import Image, ImageDraw, ImageFont
import os

OUT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "..", "..",
                                   "output", "stage3", "preview"))
os.makedirs(OUT, exist_ok=True)


class Box:
    def __init__(self, x0, y0, z0, x1, y1, z1):
        self.x0, self.y0, self.z0, self.x1, self.y1, self.z1 = x0, y0, z0, x1, y1, z1

    def xz(self):
        """Footprint for the top view: (a0, b0, a1, b1) with a = X, b = Z."""
        return (self.x0, self.z0, self.x1, self.z1)

    def zy(self):
        """Elevation for the side view: a = Z, b = Y."""
        return (self.z0, self.y0, self.z1, self.y1)


# ---- geometry (dock local, blocks) -------------------------------------------------------------
HULL = Box(12.975, 0.504, 1.974, 17.250, 6.213, 50.942)
DOOR = Box(13.656, 2.000, 3.043, 13.884, 4.000, 3.957)
FLOOR = Box(2.0, 1.0, 0.0, 13.0, 2.0, 7.0)             # iron_block strip, top face at y = 2
# What blueprint v3 used to build and v4 removed; kept here only to mark the empty area.
CLEARED_TOP = Box(2.0, 2.0, 0.0, 13.0, 6.0, 7.0)
SAFE = (10.5, 3.5)                                     # x, z of safe_point

# ---- palette -----------------------------------------------------------------------------------
BG = (18, 20, 24)
GRID = (40, 44, 52)
TEXT = (228, 232, 240)
DIMT = (146, 154, 168)
HULL_C = (232, 178, 76)
DOOR_C = (86, 214, 140)
PLAT_C = (96, 132, 190)
GONE_C = (104, 104, 118)
SAFE_C = (240, 110, 110)

FONT_PATH = "C:/Windows/Fonts/msyh.ttc"
if not os.path.exists(FONT_PATH):
    FONT_PATH = "C:/Windows/Fonts/simhei.ttf"


def font(size):
    try:
        return ImageFont.truetype(FONT_PATH, size)
    except OSError:
        return ImageFont.load_default()


class Sheet:
    """Uniform px-per-block drawing with numbered callouts and a key column on the right."""

    def __init__(self, title, subtitle, ar, br, px, keyw=470, bdown=False, pad=44):
        self.ar, self.br, self.px, self.bdown = ar, br, px, bdown
        w = (ar[1] - ar[0]) * px
        h = (br[1] - br[0]) * px
        self.ox, self.oy = pad + 96, pad + 116
        self.w = int(self.ox + w + keyw)
        self.h = int(self.oy + h + pad + 58)
        self.img = Image.new("RGB", (self.w, self.h), BG)
        self.d = ImageDraw.Draw(self.img)
        self.d.text((pad, pad - 16), title, font=font(30), fill=TEXT)
        self.d.text((pad, pad + 30), subtitle, font=font(17), fill=DIMT)
        self.keyx = self.ox + w + 34
        self.keyy = self.oy
        self.callouts = []

    def p(self, a, b):
        x = self.ox + (a - self.ar[0]) * self.px
        y = self.oy + ((b - self.br[0]) if self.bdown else (self.br[1] - b)) * self.px
        return (x, y)

    def grid(self, step):
        for g in range(int(self.ar[0]) - 1, int(self.ar[1]) + 2):
            if g % step == 0 and self.ar[0] <= g <= self.ar[1]:
                self.d.line([self.p(g, self.br[0]), self.p(g, self.br[1])], fill=GRID)
        for g in range(int(self.br[0]) - 1, int(self.br[1]) + 2):
            if g % step == 0 and self.br[0] <= g <= self.br[1]:
                self.d.line([self.p(self.ar[0], g), self.p(self.ar[1], g)], fill=GRID)

    def box(self, rect, color, width=2, fill=None):
        """rect = (a0, b0, a1, b1) in the view's two axes, already clipped to the view range."""
        a0 = max(rect[0], self.ar[0]); a1 = min(rect[2], self.ar[1])
        b0 = max(rect[1], self.br[0]); b1 = min(rect[3], self.br[1])
        if a0 > a1 or b0 > b1:
            return
        p0, p1 = self.p(a0, b0), self.p(a1, b1)
        r = [min(p0[0], p1[0]), min(p0[1], p1[1]), max(p0[0], p1[0]), max(p0[1], p1[1])]
        if fill:
            self.d.rectangle(r, fill=fill)
        if width:
            self.d.rectangle(r, outline=color, width=width)

    def dashed(self, rect, color, dash=7, width=2):
        """Outline only, so it reads as 'this is empty now'."""
        a0 = max(rect[0], self.ar[0]); a1 = min(rect[2], self.ar[1])
        b0 = max(rect[1], self.br[0]); b1 = min(rect[3], self.br[1])
        if a0 > a1 or b0 > b1:
            return
        p0, p1 = self.p(a0, b0), self.p(a1, b1)
        x0, x1 = min(p0[0], p1[0]), max(p0[0], p1[0])
        y0, y1 = min(p0[1], p1[1]), max(p0[1], p1[1])
        for x in range(int(x0), int(x1), dash * 2):
            self.d.line([(x, y0), (min(x + dash, x1), y0)], fill=color, width=width)
            self.d.line([(x, y1), (min(x + dash, x1), y1)], fill=color, width=width)
        for y in range(int(y0), int(y1), dash * 2):
            self.d.line([(x0, y), (x0, min(y + dash, y1))], fill=color, width=width)
            self.d.line([(x1, y), (x1, min(y + dash, y1))], fill=color, width=width)

    def dot(self, at, color, r=5):
        c = self.p(*at)
        self.d.ellipse([c[0] - r, c[1] - r, c[0] + r, c[1] + r], fill=color)

    def dim(self, a, b, text, color, off=30, vertical=False):
        """Horizontal dim runs left-right above/below the geometry by `off` px.
        Vertical dim runs up-down beside it. Negative `off` flips the side."""
        pa, pb = self.p(*a), self.p(*b)
        f = font(16)
        if vertical:
            x = pa[0] + off
            self.d.line([(x, pa[1]), (x, pb[1])], fill=color)
            for y in (pa[1], pb[1]):
                self.d.line([(x - 7, y), (x + 7, y)], fill=color)
            mid = (pa[1] + pb[1]) / 2
            tx = x + 9 if off > 0 else x - 9 - self.d.textlength(text, font=f)
            self.d.text((tx, mid - 9), text, font=f, fill=color)
        else:
            y = pa[1] + off
            self.d.line([(pa[0], y), (pb[0], y)], fill=color)
            for x in (pa[0], pb[0]):
                self.d.line([(x, y - 7), (x, y + 7)], fill=color)
            tw = self.d.textlength(text, font=f)
            self.d.text(((pa[0] + pb[0]) / 2 - tw / 2, y - 26 if off < 0 else y + 9),
                        text, font=f, fill=color)

    def callout(self, n, at, text, color, note=""):
        self.callouts.append((n, at, text, color, note))

    def key(self, legend):
        y = self.keyy
        for n, at, text, color, note in self.callouts:
            cx, cy = self.p(*at)
            r = 13
            self.d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=BG, outline=color, width=2)
            f = font(16)
            label = str(n)
            self.d.text((cx - self.d.textlength(label, font=f) / 2, cy - 9), label, font=f, fill=color)

            self.d.text((self.keyx, y), str(n), font=font(17), fill=color)
            self.d.text((self.keyx + 30, y), text, font=font(17), fill=TEXT)
            if note:
                self.d.text((self.keyx + 30, y + 22), note, font=font(15), fill=DIMT)
                y += 26
            y += 30

        x, ly = self.ox - 96, self.h - 30
        for color, label in legend:
            self.d.rectangle([x, ly + 3, x + 18, ly + 17], outline=color, width=2)
            f = font(16)
            self.d.text((x + 26, ly), label, font=f, fill=TEXT)
            x += 26 + self.d.textlength(label, font=f) + 28

    def save(self, name):
        path = os.path.join(OUT, name)
        self.img.save(path)
        print("wrote", path, self.img.size)


def top():
    s = Sheet("俯视图（dock 局部坐标，单位 = 格，15 px/格）",
              "X 向右 = 车宽，Z 向下 = 车长；站台已清空（顶棚/栏杆/舱壁/顶灯/台阶均移除），只剩 y=1 地板条带",
              (-1.0, 21.0), (-1.0, 52.5), 15, keyw=470, bdown=True)
    s.grid(5)
    s.box(FLOOR.xz(), PLAT_C, 2, fill=(26, 34, 50))
    s.box(HULL.xz(), HULL_C, 3, fill=(46, 38, 22))
    s.box(DOOR.xz(), DOOR_C, 3, fill=(22, 60, 40))
    s.dot(SAFE, SAFE_C, 5)

    s.dim((HULL.x0, HULL.z0), (HULL.x1, HULL.z0), f"{HULL.x1-HULL.x0:.3f}", HULL_C, off=-56)
    s.dim((HULL.x1, HULL.z0), (HULL.x1, HULL.z1), f"{HULL.z1-HULL.z0:.3f} 格", HULL_C, off=48, vertical=True)

    s.callout(1, (19.2, 44.0), f"列车碰撞箱（单一 AABB）{HULL.x1-HULL.x0:.3f} × {HULL.z1-HULL.z0:.3f} 格",
              HULL_C, f"x {HULL.x0:.3f} … {HULL.x1:.3f}   z {HULL.z0:.3f} … {HULL.z1:.3f}")
    s.callout(2, (19.2, 3.5), f"车门交互区 {DOOR.z1-DOOR.z0:.3f} 宽 × {DOOR.x1-DOOR.x0:.3f} 厚",
              DOOR_C, f"x {DOOR.x0:.3f} … {DOOR.x1:.3f}   z {DOOR.z0:.3f} … {DOOR.z1:.3f}")
    s.callout(3, (3.0, 3.5), "站台地板 x 2…13 / z 0…7", PLAT_C, "v4 唯一保留的方块：iron_block，顶面 y=2")
    s.callout(4, SAFE, "safe_point (10.5, 3.5)", SAFE_C, "进站落点，距碰撞箱 2.2 格")
    s.key([(PLAT_C, "地板条带"), (HULL_C, "碰撞箱"),
           (DOOR_C, "车门交互区"), (SAFE_C, "安全点")])
    s.save("layout_top.png")


def side():
    s = Sheet("侧视图（dock 局部坐标，单位 = 格，15 px/格）",
              "Z 向右 = 车长，Y 向上 = 高度；与俯视图同比例，车门在列车尾端，站台只剩 y=2 的行走面",
              (-1.0, 52.5), (-1.5, 8.0), 15, keyw=470)
    s.grid(5)
    s.box((FLOOR.z0, FLOOR.y1, FLOOR.z1, FLOOR.y1), PLAT_C, 3)
    s.dashed((CLEARED_TOP.z0, CLEARED_TOP.y0, CLEARED_TOP.z1, CLEARED_TOP.y1), GONE_C, 7, 1)
    s.box(HULL.zy(), HULL_C, 3)
    s.box(DOOR.zy(), DOOR_C, 3, fill=(22, 60, 40))

    s.dim((HULL.z0, HULL.y0), (HULL.z1, HULL.y0), f"{HULL.z1-HULL.z0:.3f} 格", HULL_C, off=44)
    s.dim((HULL.z0, HULL.y0), (HULL.z0, HULL.y1), f"{HULL.y1-HULL.y0:.3f}", HULL_C, off=-36, vertical=True)

    s.callout(1, (26.0, HULL.y1), f"车顶 y {HULL.y1:.3f}", HULL_C)
    s.callout(2, (26.0, HULL.y0), f"车底 y {HULL.y0:.3f}", DIMT, "低于站台面，含走行部")
    s.callout(3, (DOOR.z1, (DOOR.y0 + DOOR.y1) / 2), "车门交互区 2.000 格高", DOOR_C, "y 2 → 4")
    s.callout(4, (6.5, FLOOR.y1), "站台面 y = 2，z 0…7", PLAT_C)
    s.callout(5, (4.5, 5.2), "已清空：顶棚 y=6", GONE_C, "原 red_concrete 层")

    s.key([(PLAT_C, "站台面"), (GONE_C, "已清空范围"),
           (HULL_C, "碰撞箱"), (DOOR_C, "车门交互区")])
    s.save("layout_side.png")


def door():
    s = Sheet("车门正视放大（Z–Y 平面，120 px/格）",
              "站台侧直接面对列车侧壁：绿色是 2 格高的交互代理，宽度 0.914 由门板模型比例换算",
              (2.0, 5.2), (1.6, 6.4), 120, keyw=470)
    s.grid(1)
    s.box((HULL.z0, HULL.y0, HULL.z1, HULL.y1), HULL_C, 2, fill=(46, 38, 22))
    s.box((DOOR.z0, DOOR.y0, DOOR.z1, DOOR.y1), DOOR_C, 3, fill=(24, 62, 42))
    s.box((FLOOR.z0, FLOOR.y1, FLOOR.z1, FLOOR.y1), PLAT_C, 4)

    s.dim((DOOR.z0, DOOR.y1), (DOOR.z1, DOOR.y1), f"{DOOR.z1-DOOR.z0:.3f}", DOOR_C, off=-70)
    s.dim((DOOR.z1, DOOR.y0), (DOOR.z1, DOOR.y1), "2.000", DOOR_C, off=64, vertical=True)
    s.dim((FLOOR.z0, FLOOR.y1), (FLOOR.z1, FLOOR.y1), "站台面 7 格深", PLAT_C, off=44)

    s.callout(1, (DOOR.z0, DOOR.y1), "上沿 y = 4", DOOR_C)
    s.callout(2, (DOOR.z0, DOOR.y0), "下沿 y = 2，与站台面齐平", DOOR_C)
    s.callout(3, (4.4, 3.5), f"z {DOOR.z0:.3f} … {DOOR.z1:.3f}", DIMT)
    s.callout(4, (2.7, 4.6), "列车侧壁（模型渲染）", HULL_C)
    s.callout(5, (4.6, 2.05), "站台面", PLAT_C)

    s.key([(HULL_C, "列车侧壁"), (DOOR_C, "车门交互区"), (PLAT_C, "站台面")])
    s.save("layout_door.png")


if __name__ == "__main__":
    top()
    side()
    door()
