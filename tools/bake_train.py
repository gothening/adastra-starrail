#!/usr/bin/env python3
"""Bake the Stage-2 Blockbench train into the runtime mesh + textures the mod renders.

Input : output/stage2/Astral_Express_Stage2.bbmodel   (Stage-2 delivery, 10 meshes / 28,478 faces)
Output: src/main/resources/assets/adastra_starrail/train/model.bin
        src/main/resources/assets/adastra_starrail/textures/train/*.png

Coordinates: the .bbmodel keeps X = train length (+X = locomotive), Y = up, Z = width
(symmetry plane z = 11.6). The game berths the train sideways on the platform, so the bake
applies one fixed transform and stores BLOCK-space offsets relative to the hull entity:

    rx = -(z - doorZc) * SCALE      (model +Z, the painted face, becomes world -X)
    ry =  (y - doorYc) * SCALE
    rz =  (x - doorXc) * SCALE      (model +X, the locomotive, becomes world +Z)

SCALE is pinned by one rule from the stage-3 brief: the carriage door is exactly 2 blocks tall.
Shortcut: one scale for everything, no per-part tuning; rerun this script if the door box constant
below is re-measured.
"""
import json, os, struct, sys
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
# workspace root that holds the Stage-1/2 deliveries (four levels above the mod project)
WS = os.path.abspath(os.path.join(ROOT, "..", "..", ".."))
SRC = os.environ.get("TRAIN_BBMODEL",
    os.path.join(WS, "output", "stage2", "Astral_Express_Stage2.bbmodel"))
TEXDIR = os.path.join(ROOT, "src", "main", "resources", "assets", "adastra_starrail", "textures", "train")
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "adastra_starrail", "train", "model.bin")

# Measured on geo_Carriage_01_Trim / Plates at the rear carriage door (model units).
DOOR = (-126.3, -116.7, 27.5, 48.5)          # x0, x1, y0, y1
DOOR_DEPTH = (24.5, 26.9)                    # z0, z1 of the door leaf
DOOR_HEIGHT_BLOCKS = 2.0                     # fixed by the stage-3 brief
SCALE = DOOR_HEIGHT_BLOCKS / (DOOR[3] - DOOR[2])

# Dock-local point the hull entity is spawned at; the door centre must land on
# (12.5+1.27, 3.0, 3.5) = the platform door opening of data/adastra_starrail/blueprints/dock.json.
ANCHOR_LOCAL = (12.5, 2.0, 3.5)
DOOR_WORLD_X = 13.77                         # 0.77 blocks clear of the x=12..13 platform wall
DOOR_WORLD_Y = 3.0
DOOR_WORLD_Z = 3.5

SHORT = {"mat_8": "plates2k", "mat_4": "trim_a", "mat_5": "trim_b", "mat_6": "trim_c", "mat_7": "trim_d"}


def main():
    model = json.load(open(SRC, encoding="utf-8"))
    textures = model["textures"]
    names, sizes = [], []
    for t in textures:
        stem = t["name"].split("_")[0] + "_" + t["name"].split("_")[1]
        short = SHORT.get(stem)
        if short is None:
            print("unmapped texture", t["name"]); sys.exit(1)
        names.append(short)
        sizes.append((t["width"], t["height"]))

    dcx = (DOOR[0] + DOOR[1]) / 2.0
    dcy = (DOOR[2] + DOOR[3]) / 2.0
    dcz = (DOOR_DEPTH[0] + DOOR_DEPTH[1]) / 2.0

    def to_world(p):
        x, y, z = p
        return (-(z - dcz) * SCALE + (DOOR_WORLD_X - ANCHOR_LOCAL[0]),
                (y - dcy) * SCALE + (DOOR_WORLD_Y - ANCHOR_LOCAL[1]),
                (x - dcx) * SCALE + (DOOR_WORLD_Z - ANCHOR_LOCAL[2]))

    tris = []
    mn = [1e9] * 3; mx = [-1e9] * 3
    for e in model["elements"]:
        verts = e["vertices"]
        for face in e["faces"].values():
            keys = face["vertices"]
            uvs = face["uv"]
            pts = []
            for k in keys:
                w = to_world(verts[k])
                uv = uvs[k]
                tw, th = sizes[face["texture"]]
                pts.append((w, (uv[0] / tw, uv[1] / th)))
                for i in range(3):
                    mn[i] = min(mn[i], w[i]); mx[i] = max(mx[i], w[i])
            tris.append((face["texture"], pts))

    # one pass per texture keeps the render loop free of buffer switches
    tris.sort(key=lambda t: t[0])

    os.makedirs(TEXDIR, exist_ok=True)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    for t, short in zip(textures, names):
        src_png = os.path.join(WS, "output", "textures", t["name"] if t["name"].endswith(".png") else t["name"] + ".png")
        Image.open(src_png).save(os.path.join(TEXDIR, short + ".png"))

    door_rel = (to_world((DOOR[0], DOOR[2], DOOR_DEPTH[1])), to_world((DOOR[1], DOOR[3], DOOR_DEPTH[0])))
    dmin = [min(door_rel[0][i], door_rel[1][i]) for i in range(3)]
    dmax = [max(door_rel[0][i], door_rel[1][i]) for i in range(3)]

    with open(OUT, "wb") as f:
        f.write(b"AETR")
        f.write(struct.pack(">HHI", 1, len(names), len(tris)))
        f.write(struct.pack(">3f", *mn)); f.write(struct.pack(">3f", *mx))
        f.write(struct.pack(">3f", *dmin)); f.write(struct.pack(">3f", *dmax))
        for n in names:
            b = n.encode("utf-8"); f.write(struct.pack(">H", len(b))); f.write(b)
        for tex, pts in tris:
            f.write(struct.pack(">B", tex))
            for w, uv in pts:
                f.write(struct.pack(">5f", w[0], w[1], w[2], uv[0], uv[1]))

    print("scale        %.6f blocks/model-unit" % SCALE)
    print("triangles    %d" % len(tris))
    print("bounds rel   min %s max %s" % ([round(v, 3) for v in mn], [round(v, 3) for v in mx]))
    print("size blocks  %s" % [round(mx[i] - mn[i], 3) for i in range(3)])
    print("door rel     min %s max %s" % ([round(v, 3) for v in dmin], [round(v, 3) for v in dmax]))
    print("door blocks  %.3f deep x %.3f tall x %.3f wide" % (dmax[0]-dmin[0], dmax[1]-dmin[1], dmax[2]-dmin[2]))
    print("file         %.2f MB" % (os.path.getsize(OUT) / 1048576))


if __name__ == "__main__":
    main()
