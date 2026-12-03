#!/usr/bin/env python3
"""試作用の「部屋」3Dモデル (room.glb) を作るスクリプト。

箱を組み合わせただけのシンプルな部屋です。外部ライブラリは不要です。
使い方:  python3 tools/make_room.py
出力先:  app/src/main/assets/models/room.glb

あとで本物の部屋モデル（GLB）に差し替えるときは、このスクリプトは不要です。
config.json の "room" → "file" を新しいファイル名に変えるだけで切り替わります。
"""
import json
import os
import struct

# (名前, 中心xyz, サイズxyz, 色rgb, 粗さ)
BOXES = [
    # 床・壁
    ("floor",      (0.0, -0.05, 1.0),  (5.0, 0.1, 6.0),   (0.62, 0.45, 0.30), 0.8),
    ("wall_back",  (0.0, 1.5, -2.0),   (5.0, 3.0, 0.1),   (0.93, 0.89, 0.80), 0.95),
    ("wall_left",  (-2.5, 1.5, 1.0),   (0.1, 3.0, 6.0),   (0.90, 0.86, 0.78), 0.95),
    ("wall_right", (2.5, 1.5, 1.0),    (0.1, 3.0, 6.0),   (0.90, 0.86, 0.78), 0.95),
    ("baseboard",  (0.0, 0.05, -1.94), (5.0, 0.1, 0.03),  (0.45, 0.32, 0.22), 0.7),
    # 窓（奥の壁）
    ("window_frame", (0.9, 1.75, -1.93), (1.5, 1.2, 0.04), (0.98, 0.98, 0.96), 0.6),
    ("window_glass", (0.9, 1.75, -1.90), (1.3, 1.0, 0.02), (0.62, 0.80, 0.95), 0.2),
    ("window_bar_v", (0.9, 1.75, -1.88), (0.04, 1.0, 0.02), (0.98, 0.98, 0.96), 0.6),
    ("window_bar_h", (0.9, 1.75, -1.88), (1.3, 0.04, 0.02), (0.98, 0.98, 0.96), 0.6),
    # ラグ
    ("rug", (-0.2, 0.005, 0.6), (2.2, 0.01, 1.6), (0.72, 0.30, 0.28), 1.0),
    # 本棚（左奥）
    ("shelf_body",  (-1.75, 0.9, -1.7), (0.9, 1.8, 0.4), (0.50, 0.34, 0.22), 0.7),
    ("book_1", (-2.0, 1.33, -1.62), (0.08, 0.30, 0.25), (0.20, 0.35, 0.60), 0.8),
    ("book_2", (-1.9, 1.33, -1.62), (0.07, 0.28, 0.25), (0.80, 0.70, 0.25), 0.8),
    ("book_3", (-1.8, 1.33, -1.62), (0.09, 0.32, 0.25), (0.30, 0.55, 0.35), 0.8),
    ("book_4", (-1.55, 0.83, -1.62), (0.10, 0.30, 0.25), (0.65, 0.25, 0.25), 0.8),
    ("book_5", (-1.44, 0.83, -1.62), (0.08, 0.26, 0.25), (0.95, 0.95, 0.90), 0.8),
    # テーブル（右）
    ("table_top",   (1.3, 0.72, 0.0),  (1.0, 0.06, 0.7), (0.70, 0.52, 0.34), 0.6),
    ("table_leg_1", (0.86, 0.35, -0.29), (0.06, 0.7, 0.06), (0.55, 0.40, 0.26), 0.6),
    ("table_leg_2", (1.74, 0.35, -0.29), (0.06, 0.7, 0.06), (0.55, 0.40, 0.26), 0.6),
    ("table_leg_3", (0.86, 0.35, 0.29),  (0.06, 0.7, 0.06), (0.55, 0.40, 0.26), 0.6),
    ("table_leg_4", (1.74, 0.35, 0.29),  (0.06, 0.7, 0.06), (0.55, 0.40, 0.26), 0.6),
    ("cup",         (1.1, 0.80, 0.1),  (0.08, 0.10, 0.08), (0.95, 0.95, 0.95), 0.3),
    ("teapot",      (1.45, 0.82, -0.1), (0.16, 0.14, 0.16), (0.35, 0.55, 0.50), 0.3),
    # 観葉植物（左手前）
    ("pot",   (-1.9, 0.18, 1.0), (0.35, 0.36, 0.35), (0.75, 0.45, 0.30), 0.8),
    ("plant", (-1.9, 0.65, 1.0), (0.50, 0.60, 0.50), (0.30, 0.55, 0.30), 0.9),
]

FACES = [  # 法線, 面の4頂点（単位立方体の角）
    ((1, 0, 0),  [(1, -1, -1), (1, 1, -1), (1, 1, 1), (1, -1, 1)]),
    ((-1, 0, 0), [(-1, -1, 1), (-1, 1, 1), (-1, 1, -1), (-1, -1, -1)]),
    ((0, 1, 0),  [(-1, 1, -1), (-1, 1, 1), (1, 1, 1), (1, 1, -1)]),
    ((0, -1, 0), [(-1, -1, 1), (-1, -1, -1), (1, -1, -1), (1, -1, 1)]),
    ((0, 0, 1),  [(-1, -1, 1), (1, -1, 1), (1, 1, 1), (-1, 1, 1)]),
    ((0, 0, -1), [(1, -1, -1), (-1, -1, -1), (-1, 1, -1), (1, 1, -1)]),
]


def box(center, size):
    pos, nrm, idx = [], [], []
    for n, corners in FACES:
        base = len(pos)
        for c in corners:
            pos.append(tuple(center[i] + c[i] * size[i] / 2 for i in range(3)))
            nrm.append(n)
        # 外向きになる巻き順
        idx += [base, base + 1, base + 2, base, base + 2, base + 3]
    return pos, nrm, idx


def main():
    buf = bytearray()
    views, accessors, meshes, nodes, materials = [], [], [], [], []

    def add_view(data, target):
        while len(buf) % 4:
            buf.append(0)
        views.append({"buffer": 0, "byteOffset": len(buf), "byteLength": len(data), "target": target})
        buf.extend(data)
        return len(views) - 1

    for name, center, size, color, rough in BOXES:
        pos, nrm, idx = box(center, size)
        pv = add_view(b"".join(struct.pack("<3f", *p) for p in pos), 34962)
        nv = add_view(b"".join(struct.pack("<3f", *n) for n in nrm), 34962)
        iv = add_view(b"".join(struct.pack("<H", i) for i in idx), 34963)
        lo = [min(p[i] for p in pos) for i in range(3)]
        hi = [max(p[i] for p in pos) for i in range(3)]
        accessors.append({"bufferView": pv, "componentType": 5126, "count": len(pos), "type": "VEC3", "min": lo, "max": hi})
        accessors.append({"bufferView": nv, "componentType": 5126, "count": len(nrm), "type": "VEC3"})
        accessors.append({"bufferView": iv, "componentType": 5123, "count": len(idx), "type": "SCALAR"})
        materials.append({"name": name, "pbrMetallicRoughness": {
            "baseColorFactor": list(color) + [1.0], "metallicFactor": 0.0, "roughnessFactor": rough}})
        a = len(accessors) - 3
        meshes.append({"name": name, "primitives": [{
            "attributes": {"POSITION": a, "NORMAL": a + 1}, "indices": a + 2, "material": len(materials) - 1}]})
        nodes.append({"name": name, "mesh": len(meshes) - 1})

    while len(buf) % 4:
        buf.append(0)
    gltf = {
        "asset": {"version": "2.0", "generator": "make_room.py"},
        "scene": 0,
        "scenes": [{"name": "Room", "nodes": list(range(len(nodes)))}],
        "nodes": nodes, "meshes": meshes, "materials": materials,
        "accessors": accessors, "bufferViews": views,
        "buffers": [{"byteLength": len(buf)}],
    }
    js = json.dumps(gltf, separators=(",", ":")).encode()
    while len(js) % 4:
        js += b" "
    total = 12 + 8 + len(js) + 8 + len(buf)
    out = struct.pack("<4sII", b"glTF", 2, total)
    out += struct.pack("<I4s", len(js), b"JSON") + js
    out += struct.pack("<I4s", len(buf), b"BIN\0") + bytes(buf)

    path = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "models", "room.glb")
    with open(path, "wb") as f:
        f.write(out)
    print("wrote", os.path.normpath(path), len(out), "bytes")


if __name__ == "__main__":
    main()
