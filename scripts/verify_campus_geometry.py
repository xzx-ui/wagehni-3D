"""
Independent strict geometric collision, doorway-clearance, eye-level label,
and connectivity auditor for Wajehni3D.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import campus_layout as cl

GT_PATH = r"c:\Users\acer\antigravity\Wajehni3D\campus_ground_truth.json"


def solid_wall_aabbs(wall):
    """Subtracts real doorway openings from a wall dict and returns list of solid (label, x0, x1, y0, y1)."""
    s0, e0 = wall["start"], wall["end"]
    if s0 > e0:
        s0, e0 = e0, s0
    ops = sorted(
        [(oc - ow * 0.5, oc + ow * 0.5) for (oc, ow, *_rest) in wall.get("openings", [])],
        key=lambda t: t[0],
    )
    segs = []
    cur = s0
    for a, b in ops:
        if a > cur + 0.05:
            segs.append((cur, min(a, e0)))
        cur = max(cur, b)
    if e0 > cur + 0.05:
        segs.append((cur, e0))

    half_t = wall["thick"] * 0.5
    boxes = []
    for idx, (a, b) in enumerate(segs):
        lbl = f"{wall['name']}[{idx}]"
        if wall["axis"] == "Y":
            x = wall["fixed"]
            boxes.append((lbl, x - half_t, x + half_t, a, b))
        else:
            y = wall["fixed"]
            boxes.append((lbl, a, b, y - half_t, y + half_t))
    return boxes


def seg_hits_box(x1, y1, x2, y2, bx0, bx1, by0, by1, eps=0.02):
    bx0 += eps; bx1 -= eps; by0 += eps; by1 -= eps
    if bx0 >= bx1 or by0 >= by1:
        return False
    dx, dy = x2 - x1, y2 - y1
    tmin, tmax = 0.001, 0.999
    for p, q in [(-dx, x1 - bx0), (dx, bx1 - x1), (-dy, y1 - by0), (dy, by1 - y1)]:
        if abs(p) < 1e-9:
            if q < 0:
                return False
        else:
            r = q / p
            if p < 0:
                if r > tmax: return False
                if r > tmin: tmin = r
            else:
                if r < tmin: return False
                if r < tmax: tmax = r
    return tmin <= tmax


def connected_components(nodes, edges, wheelchair_only=False):
    adj = {n: [] for n in nodes}
    for e in edges:
        if wheelchair_only and not e.get("wheelchair", True):
            continue
        adj[e["from"]].append(e["to"])
        adj[e["to"]].append(e["from"])
    vis = set()
    comps = []
    for n in nodes:
        if n not in vis:
            q = [n]; vis.add(n); comp = []
            while q:
                u = q.pop()
                comp.append(u)
                for v in adj[u]:
                    if v not in vis:
                        vis.add(v); q.append(v)
            comps.append(comp)
    return comps


def main():
    data = json.load(open(GT_PATH, encoding="utf-8"))
    rooms = data["rooms"]
    nodes = data["graph"]["nodes"]
    edges = data["graph"]["edges"]

    wf0, wf1, cf0, cf1 = cl.get_all_walls_and_columns(rooms)
    solid_f0 = [b for w in wf0 for b in solid_wall_aabbs(w)]
    solid_f1 = [b for w in wf1 for b in solid_wall_aabbs(w)]
    col_f0 = [(lbl, cx - sx * 0.5, cx + sx * 0.5, cy - sy * 0.5, cy + sy * 0.5) for (lbl, cx, cy, sx, sy) in cf0]
    col_f1 = [(lbl, cx - sx * 0.5, cx + sx * 0.5, cy - sy * 0.5, cy + sy * 0.5) for (lbl, cx, cy, sx, sy) in cf1]

    wall_hits, col_hits = [], []
    horiz = 0
    for e in edges:
        n1, n2 = nodes[e["from"]], nodes[e["to"]]
        z1, z2 = n1["pos"][2], n2["pos"][2]
        if abs(z1 - z2) > 0.5:
            continue
        horiz += 1
        fl = 0 if z1 < 2.0 else 1
        wboxes = solid_f0 if fl == 0 else solid_f1
        cboxes = col_f0 if fl == 0 else col_f1
        x1, y1 = n1["pos"][0], n1["pos"][1]
        x2, y2 = n2["pos"][0], n2["pos"][1]
        wh = [lbl for (lbl, a, b, c, d) in wboxes if seg_hits_box(x1, y1, x2, y2, a, b, c, d)]
        ch = [lbl for (lbl, a, b, c, d) in cboxes if seg_hits_box(x1, y1, x2, y2, a, b, c, d)]
        if wh:
            wall_hits.append((e["from"], e["to"], fl, e["type"], wh))
        if ch:
            col_hits.append((e["from"], e["to"], fl, e["type"], ch))

    # Door vs Column overlap check (across ALL walls with openings!)
    door_col_overlaps = []
    for wlist, cboxes in ((wf0, col_f0), (wf1, col_f1)):
        for w in wlist:
            ht = w["thick"] * 0.5
            for oc, ow, oh, *_r in w.get("openings", []):
                if w["axis"] == "Y":
                    dx0, dx1 = w["fixed"] - ht, w["fixed"] + ht
                    dy0, dy1 = oc - ow * 0.5, oc + ow * 0.5
                else:
                    dx0, dx1 = oc - ow * 0.5, oc + ow * 0.5
                    dy0, dy1 = w["fixed"] - ht, w["fixed"] + ht
                for clbl, cx0, cx1, cy0, cy1 in cboxes:
                    ox = min(dx1, cx1) - max(dx0, cx0)
                    oy = min(dy1, cy1) - max(dy0, cy0)
                    if ox > 0.01 and oy > 0.01:
                        door_col_overlaps.append((w["name"], round(oc, 2), clbl, round(ox, 2), round(oy, 2)))

    # Label height check
    bad_labels = []
    for r in rooms:
        base_z = 0.0 if r["floor"] == 0 else 4.4
        if abs(r["labelPos"][2] - (base_z + cl.LABEL_EYE_HEIGHT)) > 0.02:
            bad_labels.append((r["rawNumber"], r["labelPos"][2]))
        if abs(r["filamentLabelPos"][1] - (base_z + cl.LABEL_EYE_HEIGHT)) > 0.02:
            bad_labels.append((r["rawNumber"], "filamentY", r["filamentLabelPos"][1]))

    # Duplicate doorPos check
    seen = {}
    dups = []
    for r in rooms:
        k = tuple(round(v, 2) for v in r["doorPos"])
        if k in seen:
            dups.append((seen[k], r["rawNumber"], k))
        seen[k] = r["rawNumber"]

    c_all = connected_components(nodes, edges, False)
    c_wc = connected_components(nodes, edges, True)

    print(f"Horizontal edges checked: {horiz} / {len(edges)}")
    print(f"Wall collisions:          {len(wall_hits)}")
    for h in wall_hits[:25]:
        print("  WALL HIT:", h)
    print(f"Column collisions:        {len(col_hits)}")
    for h in col_hits[:25]:
        print("  COL HIT: ", h)
    print(f"Door-column overlaps:     {len(door_col_overlaps)}")
    for d in door_col_overlaps[:25]:
        print("  DOOR-COL:", d)
    print(f"Bad label heights:        {len(bad_labels)} -> {bad_labels[:10]}")
    print(f"Duplicate doorPos:        {len(dups)} -> {dups[:10]}")
    print(f"Connected components (All):        {len(c_all)} sizes={[len(c) for c in c_all]}")
    print(f"Connected components (Wheelchair): {len(c_wc)} sizes={[len(c) for c in c_wc]}")

    if wall_hits or col_hits or door_col_overlaps or bad_labels or dups or len(c_all) != 1 or len(c_wc) != 1:
        sys.exit(1)
    print("ALL GEOMETRY & GRAPH CHECKS PASSED WITH ZERO COLLISIONS!")


if __name__ == "__main__":
    main()
