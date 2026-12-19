"""
Generates campus_ground_truth.json (and copies to app/src/main/assets/campus_ground_truth.json)
from the Single Source of Truth scripts/campus_layout.py.
"""
import json
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import campus_layout as cl

ROOT = r"c:\Users\acer\antigravity\Wajehni3D"
OUT_ROOT = os.path.join(ROOT, "campus_ground_truth.json")
OUT_ASSETS = os.path.join(ROOT, "app", "src", "main", "assets", "campus_ground_truth.json")


def main():
    rooms = cl.build_rooms()
    graph = cl.build_collision_free_graph(rooms)

    data = {
        "campusNameAr": "كلية الاتصالات والإلكترونيات بجدة",
        "campusNameEn": "College of Telecom & Electronics, Jeddah (CTE)",
        "coordinateSystem": {
            "up": "+Z",
            "north": "+Y",
            "east": "+X",
            "groundZ": cl.FLOOR_Z[0],
            "upperZ": cl.FLOOR_Z[2],
            "filamentMapping": "(x, y, z)_blender -> (x, z, -y)_filament",
            "labelEyeHeightMeters": cl.LABEL_EYE_HEIGHT,
        },
        "buildings": cl.BUILDINGS,
        "staircases": cl.STAIRCASES,
        "skybridges": cl.SKYBRIDGES,
        "rooms": rooms,
        "graph": graph,
    }

    with open(OUT_ROOT, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
    os.makedirs(os.path.dirname(OUT_ASSETS), exist_ok=True)
    shutil.copy2(OUT_ROOT, OUT_ASSETS)

    print(
        f"BUILT campus_ground_truth.json: Buildings={len(cl.BUILDINGS)}, Rooms={len(rooms)}, "
        f"Stairs={len(cl.STAIRCASES)}, Skybridges={len(cl.SKYBRIDGES)}, "
        f"Nodes={len(graph['nodes'])}, Edges={len(graph['edges'])}"
    )


if __name__ == "__main__":
    main()
