import bpy
import bmesh
import math
import json
import os
from mathutils import Vector, Matrix

GROUND_TRUTH_PATH = r"c:\Users\acer\antigravity\Wajehni3D\campus_ground_truth.json"

with open(GROUND_TRUTH_PATH, "r", encoding="utf-8") as f:
    DATA = json.load(f)

# ==============================================================================
# 1. CLEAN SCENE & SETUP COLLECTIONS
# ==============================================================================
def clear_scene():
    bpy.ops.object.select_all(action='SELECT')
    bpy.ops.object.delete(use_global=False)
    for col in list(bpy.data.collections):
        bpy.data.collections.remove(col)
    for mesh in list(bpy.data.meshes):
        if mesh.users == 0:
            bpy.data.meshes.remove(mesh)
    for mat in list(bpy.data.materials):
        if mat.users == 0:
            bpy.data.materials.remove(mat)
    for curve in list(bpy.data.curves):
        if curve.users == 0:
            bpy.data.curves.remove(curve)

def get_or_create_collection(name, parent=None):
    if name in bpy.data.collections:
        return bpy.data.collections[name]
    col = bpy.data.collections.new(name)
    if parent is None:
        bpy.context.scene.collection.children.link(col)
    else:
        parent.children.link(col)
    return col

# ==============================================================================
# 2. MATERIALS (Principled BSDF looked up strictly by node.type)
# ==============================================================================
MAT_SPECS = {
    "Brick_Pink":          ((0.76, 0.43, 0.37, 1.0), 0.78, 0.0, None),
    "Concrete_Beige":      ((0.78, 0.72, 0.61, 1.0), 0.85, 0.0, None),
    "Concrete_Dark":       ((0.55, 0.51, 0.45, 1.0), 0.88, 0.0, None),
    "Plinth_White":        ((0.91, 0.89, 0.85, 1.0), 0.75, 0.0, None),
    "Stucco_Cream":        ((0.88, 0.84, 0.74, 1.0), 0.80, 0.0, None),
    "Pavilion_BlueGrey":   ((0.68, 0.76, 0.82, 1.0), 0.75, 0.0, None),
    "Mashrabiya_White":    ((0.94, 0.93, 0.90, 1.0), 0.78, 0.0, None),
    "Glass_Dark_Tinted":   ((0.12, 0.22, 0.28, 1.0), 0.12, 0.15, None),
    "Glass_Entrance_Lit":  ((0.35, 0.65, 0.78, 1.0), 0.10, 0.10, (0.18, 0.38, 0.48, 1.0)),
    "Alum_Silver":         ((0.72, 0.75, 0.78, 1.0), 0.32, 0.75, None),
    "Railing_White":       ((0.93, 0.94, 0.95, 1.0), 0.38, 0.35, None),
    "Metal_Dark":          ((0.16, 0.18, 0.20, 1.0), 0.42, 0.65, None),
    "Stair_Yellow_Tread":  ((0.88, 0.72, 0.14, 1.0), 0.65, 0.0, None),
    "Skybridge_Red_Tile":  ((0.68, 0.28, 0.22, 1.0), 0.55, 0.0, None),
    "Door_White":          ((0.92, 0.93, 0.94, 1.0), 0.42, 0.0, None),
    "Door_LightBlue":      ((0.46, 0.68, 0.82, 1.0), 0.40, 0.0, None),
    "Door_Wood_Oak":       ((0.44, 0.24, 0.12, 1.0), 0.52, 0.0, None),
    "Door_Blue_FabLab":    ((0.10, 0.32, 0.76, 1.0), 0.32, 0.35, None),
    "Door_Bridge_Office":  ((0.84, 0.86, 0.88, 1.0), 0.38, 0.05, None),
    "Wall_Cream":          ((0.92, 0.90, 0.85, 1.0), 0.72, 0.0, None),
    "Wall_Cisco_Teal":     ((0.08, 0.34, 0.40, 1.0), 0.62, 0.0, None),
    "Wall_B02_LightBlue":  ((0.66, 0.80, 0.88, 1.0), 0.55, 0.0, None),
    "Wall_B10_Maroon":     ((0.44, 0.12, 0.16, 1.0), 0.60, 0.0, None),
    "Wall_B12_HexWhite":   ((0.88, 0.90, 0.94, 1.0), 0.50, 0.0, None),
    "Floor_Interior_Tile": ((0.86, 0.85, 0.81, 1.0), 0.30, 0.0, None),
    "Floor_Terrazzo":      ((0.76, 0.75, 0.72, 1.0), 0.48, 0.0, None),
    "Paver_Grey":          ((0.58, 0.58, 0.60, 1.0), 0.82, 0.0, None),
    "Paver_Tan":           ((0.74, 0.66, 0.56, 1.0), 0.80, 0.0, None),
    "Turf_Green":          ((0.18, 0.52, 0.20, 1.0), 0.92, 0.0, None),
    "Foliage_Green":       ((0.14, 0.42, 0.15, 1.0), 0.85, 0.0, None),
    "Palm_Trunk":          ((0.40, 0.30, 0.20, 1.0), 0.90, 0.0, None),
    "Asphalt_Road":        ((0.20, 0.21, 0.23, 1.0), 0.88, 0.0, None),
    "Curb_Yellow":         ((0.88, 0.72, 0.12, 1.0), 0.75, 0.0, None),
    "AC_Unit_White":       ((0.89, 0.90, 0.91, 1.0), 0.45, 0.15, None),
    "Blue_Auditorium":     ((0.10, 0.28, 0.72, 1.0), 0.42, 0.10, None),
    "Mosque_Turquoise":    ((0.14, 0.56, 0.54, 1.0), 0.35, 0.20, None),
    "Carport_Fabric":      ((0.85, 0.80, 0.70, 1.0), 0.85, 0.0, None),
    "Sign_Samsung_Blue":   ((0.06, 0.26, 0.68, 1.0), 0.30, 0.0, (0.04, 0.16, 0.42, 1.0)),
    "Sign_Red_Stationery": ((0.76, 0.14, 0.14, 1.0), 0.35, 0.0, (0.28, 0.05, 0.05, 1.0)),
    "Sign_White_Board":    ((0.95, 0.96, 0.97, 1.0), 0.35, 0.0, None),
    "Building_Num_DarkBlue": ((0.08, 0.14, 0.26, 1.0), 0.35, 0.45, None),
    "Tower_Steel_Yellow":  ((0.76, 0.68, 0.36, 1.0), 0.45, 0.55, None),
    "Plaque_Silver":       ((0.74, 0.78, 0.82, 1.0), 0.28, 0.65, None),
    "Plaque_Glow_Cyan":    ((0.0, 0.85, 1.0, 1.0), 0.20, 0.0, (0.0, 0.75, 0.95, 1.0)),
    "Water_Fountain":      ((0.16, 0.54, 0.72, 1.0), 0.08, 0.0, None),
}

MATS = {}

def build_materials():
    MATS.clear()
    for name, (rgba, rough, metal, emit) in MAT_SPECS.items():
        mat = bpy.data.materials.new(name=name)
        mat.use_nodes = True
        mat.diffuse_color = rgba
        bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
        bsdf.inputs["Base Color"].default_value = rgba
        bsdf.inputs["Roughness"].default_value = rough
        bsdf.inputs["Metallic"].default_value = metal
        if emit is not None:
            if "Emission Color" in bsdf.inputs:
                bsdf.inputs["Emission Color"].default_value = emit
                bsdf.inputs["Emission Strength"].default_value = 0.6
        MATS[name] = mat

# ==============================================================================
# 3. FAST MULTI-MATERIAL BMESH BUILDER
# ==============================================================================
class MeshBuilder:
    def __init__(self, name):
        self.name = name
        self.bm = bmesh.new()
        self.mat_list = []
        self.mat_index = {}

    def _mid(self, mat_name):
        if mat_name not in self.mat_index:
            self.mat_index[mat_name] = len(self.mat_list)
            self.mat_list.append(MATS[mat_name])
        return self.mat_index[mat_name]

    def box(self, cx, cy, cz, sx, sy, sz, mat_name, rot_z=0.0):
        mid = self._mid(mat_name)
        res = bmesh.ops.create_cube(self.bm, size=1.0)
        verts = res["verts"]
        m = Matrix.Translation((cx, cy, cz)) @ Matrix.Rotation(rot_z, 4, 'Z') @ Matrix.Diagonal((sx, sy, sz, 1.0))
        bmesh.ops.transform(self.bm, matrix=m, verts=verts)
        vset = set(verts)
        for f in self.bm.faces:
            if all(v in vset for v in f.verts):
                f.material_index = mid

    def cyl(self, cx, cy, cz, radius, height, mat_name, segs=10):
        mid = self._mid(mat_name)
        res = bmesh.ops.create_cone(
            self.bm, cap_ends=True, cap_tris=False,
            segments=segs, radius1=radius, radius2=radius, depth=height
        )
        verts = res["verts"]
        bmesh.ops.transform(self.bm, matrix=Matrix.Translation((cx, cy, cz)), verts=verts)
        vset = set(verts)
        for f in self.bm.faces:
            if all(v in vset for v in f.verts):
                f.material_index = mid

    def cone(self, cx, cy, cz, r1, r2, height, mat_name, segs=10):
        mid = self._mid(mat_name)
        res = bmesh.ops.create_cone(
            self.bm, cap_ends=True, cap_tris=False,
            segments=segs, radius1=r1, radius2=r2, depth=height
        )
        verts = res["verts"]
        bmesh.ops.transform(self.bm, matrix=Matrix.Translation((cx, cy, cz)), verts=verts)
        vset = set(verts)
        for f in self.bm.faces:
            if all(v in vset for v in f.verts):
                f.material_index = mid

    def sphere(self, cx, cy, cz, radius, mat_name, segs=10, rings=7, scale_z=1.0):
        mid = self._mid(mat_name)
        res = bmesh.ops.create_uvsphere(self.bm, u_segments=segs, v_segments=rings, radius=radius)
        verts = res["verts"]
        m = Matrix.Translation((cx, cy, cz)) @ Matrix.Diagonal((1.0, 1.0, scale_z, 1.0))
        bmesh.ops.transform(self.bm, matrix=m, verts=verts)
        vset = set(verts)
        for f in self.bm.faces:
            if all(v in vset for v in f.verts):
                f.material_index = mid

    def ramp_box(self, p0, p1, width, thickness, mat_name):
        """Creates an angled slab / stair stringer from p0 to p1."""
        v0, v1 = Vector(p0), Vector(p1)
        diff = v1 - v0
        length = diff.length
        if length < 1e-4:
            return
        mid_pt = (v0 + v1) * 0.5
        horiz = math.hypot(diff.x, diff.y)
        yaw = math.atan2(diff.y, diff.x)
        pitch = -math.atan2(diff.z, horiz)
        mid = self._mid(mat_name)
        res = bmesh.ops.create_cube(self.bm, size=1.0)
        verts = res["verts"]
        rot = Matrix.Rotation(yaw, 4, 'Z') @ Matrix.Rotation(pitch, 4, 'Y')
        m = Matrix.Translation(mid_pt) @ rot @ Matrix.Diagonal((length, width, thickness, 1.0))
        bmesh.ops.transform(self.bm, matrix=m, verts=verts)
        vset = set(verts)
        for f in self.bm.faces:
            if all(v in vset for v in f.verts):
                f.material_index = mid

    def railing(self, p0, p1, height=1.05, mat_name="Alum_Silver", bars=3):
        v0, v1 = Vector(p0), Vector(p1)
        length = (v1 - v0).length
        if length < 0.2:
            return
        # Horizontal rails
        for bi in range(1, bars + 1):
            zh = height * (bi / bars)
            self.ramp_box(
                (v0.x, v0.y, v0.z + zh),
                (v1.x, v1.y, v1.z + zh),
                0.05, 0.05, mat_name
            )
        # Vertical posts every ~1.8m
        n_posts = max(2, int(length / 1.8) + 1)
        for i in range(n_posts):
            t = i / (n_posts - 1)
            px = v0.x + (v1.x - v0.x) * t
            py = v0.y + (v1.y - v0.y) * t
            pz = v0.z + (v1.z - v0.z) * t
            self.box(px, py, pz + height * 0.5, 0.055, 0.055, height, mat_name)

    def stair_flight(self, p0, p1, width=1.6, steps=10, tread_mat="Concrete_Dark", rail_mat="Alum_Silver", rail_left=True, rail_right=True):
        v0, v1 = Vector(p0), Vector(p1)
        diff = v1 - v0
        yaw = math.atan2(diff.y, diff.x)
        horiz = math.hypot(diff.x, diff.y)
        step_d = max(0.28, horiz / steps)
        # Stringer beam underneath
        self.ramp_box(
            (v0.x, v0.y, v0.z - 0.12),
            (v1.x, v1.y, v1.z - 0.12),
            width * 0.92, 0.22, "Concrete_Beige"
        )
        # Individual treads
        for i in range(steps):
            t = (i + 0.5) / steps
            tx = v0.x + diff.x * t
            ty = v0.y + diff.y * t
            tz = v0.z + diff.z * t
            self.box(tx, ty, tz, step_d * 0.95, width, 0.09, tread_mat, rot_z=yaw)
        # Side handrails
        perp = Vector((-math.sin(yaw), math.cos(yaw), 0.0)) * (width * 0.5 - 0.05)
        if rail_left:
            self.railing(v0 + perp, v1 + perp, 1.0, rail_mat)
        if rail_right:
            self.railing(v0 - perp, v1 - perp, 1.0, rail_mat)

    def palm_tree(self, cx, cy, cz, height=8.5):
        # Planter box
        self.box(cx, cy, cz + 0.3, 1.8, 1.8, 0.6, "Concrete_Beige")
        # Trunk segments
        segs = 5
        for i in range(segs):
            z0 = cz + 0.5 + (height - 1.2) * (i / segs)
            z1 = cz + 0.5 + (height - 1.2) * ((i + 1) / segs)
            r = 0.24 - 0.025 * i
            self.cyl(cx, cy, (z0 + z1) * 0.5, r, (z1 - z0) + 0.08, "Palm_Trunk", segs=8)
        # Crown fronds (8 arching blades)
        top_z = cz + height - 0.4
        for a in range(8):
            ang = a * (math.pi / 4.0)
            dx = math.cos(ang) * 1.4
            dy = math.sin(ang) * 1.4
            self.ramp_box(
                (cx, cy, top_z),
                (cx + dx, cy + dy, top_z - 0.35),
                0.55, 0.14, "Foliage_Green"
            )
            self.ramp_box(
                (cx + dx, cy + dy, top_z - 0.35),
                (cx + dx * 1.65, cy + dy * 1.65, top_z - 1.35),
                0.38, 0.10, "Foliage_Green"
            )

    def tree(self, cx, cy, cz, height=6.5, crown_r=2.6):
        self.cyl(cx, cy, cz + height * 0.32, 0.28, height * 0.64, "Palm_Trunk", segs=8)
        self.sphere(cx, cy, cz + height * 0.72, crown_r, "Foliage_Green", segs=10, rings=7, scale_z=0.78)

    def finalize(self, collection, parent_obj=None):
        mesh = bpy.data.meshes.new(self.name)
        bmesh.ops.recalc_face_normals(self.bm, faces=self.bm.faces)
        self.bm.to_mesh(mesh)
        self.bm.free()
        for m in self.mat_list:
            mesh.materials.append(m)
        obj = bpy.data.objects.new(self.name, mesh)
        collection.objects.link(obj)
        if parent_obj is not None:
            obj.parent = parent_obj
        return obj

# ==============================================================================
# 4. BUILDING ARCHITECTURAL GENERATOR (WITH REAL FLOOR0 & FLOOR1 INTERIORS + DOORS!)
# ==============================================================================
def add_door_assembly(mb, x, y, z, facing_axis, door_mat, is_double=False, is_glass=False, add_plaque=True):
    """Places a realistic recessed door frame + leaf + vision window + silver header plaque."""
    w = 1.95 if is_double else 1.05
    h = 2.25
    t = 0.14
    frame_mat = "Alum_Silver" if is_glass else "Concrete_Dark"
    rot_z = 0.0 if facing_axis in ('Y', '+Y', '-Y') else math.pi * 0.5
    # Frame posts & header
    if facing_axis in ('Y', '+Y', '-Y'):
        mb.box(x - w * 0.5, y, z + h * 0.5, 0.10, t + 0.06, h, frame_mat)
        mb.box(x + w * 0.5, y, z + h * 0.5, 0.10, t + 0.06, h, frame_mat)
        mb.box(x, y, z + h + 0.05, w + 0.12, t + 0.06, 0.10, frame_mat)
        # Transom glass above exterior doors
        if is_glass:
            mb.box(x, y, z + h + 0.45, w, 0.08, 0.70, "Glass_Entrance_Lit")
            mb.box(x, y, z + h + 0.82, w + 0.12, t + 0.06, 0.08, frame_mat)
        # Leaf
        mb.box(x, y, z + h * 0.5, w - 0.10, 0.07, h - 0.06, "Glass_Entrance_Lit" if is_glass else door_mat)
        if not is_glass:
            # Small rectangular vision window
            mb.box(x, y, z + 1.48, (0.32 if not is_double else 0.90), 0.10, 0.55, "Glass_Dark_Tinted")
        if add_plaque:
            off_y = 0.14 if facing_axis != '-Y' else -0.14
            mb.box(x, y + off_y, z + h + 0.22, 0.48, 0.04, 0.18, "Plaque_Silver")
    else:
        mb.box(x, y - w * 0.5, z + h * 0.5, t + 0.06, 0.10, h, frame_mat)
        mb.box(x, y + w * 0.5, z + h * 0.5, t + 0.06, 0.10, h, frame_mat)
        mb.box(x, y, z + h + 0.05, t + 0.06, w + 0.12, 0.10, frame_mat)
        if is_glass:
            mb.box(x, y, z + h + 0.45, 0.08, w, 0.70, "Glass_Entrance_Lit")
            mb.box(x, y, z + h + 0.82, t + 0.06, w + 0.12, 0.08, frame_mat)
        mb.box(x, y, z + h * 0.5, 0.07, w - 0.10, h - 0.06, "Glass_Entrance_Lit" if is_glass else door_mat)
        if not is_glass:
            mb.box(x, y, z + 1.48, 0.10, (0.32 if not is_double else 0.90), 0.55, "Glass_Dark_Tinted")
        if add_plaque:
            off_x = 0.14 if facing_axis != '-X' else -0.14
            mb.box(x + off_x, y, z + h + 0.22, 0.04, 0.48, 0.18, "Plaque_Silver")

def add_ac_unit(mb, x, y, z, rot_z=0.0):
    mb.box(x, y, z, 0.85, 0.35, 0.62, "AC_Unit_White", rot_z=rot_z)
    mb.box(x, y, z, 0.45, 0.37, 0.45, "Metal_Dark", rot_z=rot_z)

def add_building_num_3d(col, parent_obj, text_str, pos, rot_euler, size=1.15, mat_name="Building_Num_DarkBlue"):
    curve = bpy.data.curves.new(type="FONT", name=f"Num_{text_str}")
    curve.body = text_str
    curve.size = size
    curve.extrude = 0.06
    curve.align_x = 'CENTER'
    curve.align_y = 'CENTER'
    obj = bpy.data.objects.new(f"BldgNum_{text_str}", curve)
    obj.location = pos
    obj.rotation_euler = rot_euler
    obj.data.materials.append(MATS[mat_name])
    col.objects.link(obj)
    obj.parent = parent_obj
    return obj

def build_academic_block(binfo, rooms_in_bldg, col_buildings):
    bid = binfo["id"]
    bx, by = binfo["x"], binfo["y"]
    bw, bd = binfo["w"], binfo["d"]
    s = 1.0 if binfo["side"] == "W" else -1.0  # +1 points inward toward courtyard
    hw, hd = bw * 0.5, bd * 0.5

    parent = bpy.data.objects.new(binfo["mesh"], None)
    parent.location = (0.0, 0.0, 0.0)
    col_buildings.objects.link(parent)

    # Interior wall theme verified from videos
    upper_wall_mat = {
        "cisco_teal": "Wall_Cisco_Teal",
        "light_blue": "Wall_B02_LightBlue",
        "hexagon_white": "Wall_B12_HexWhite",
    }.get(binfo["upperWallColor"], "Wall_Cream")
    ground_wall_mat = "Wall_B10_Maroon" if bid == 10 else "Wall_Cream"

    # ==================== FLOOR 0 (GROUND FLOOR: Z = 0.0 .. 4.35) ====================
    f0 = MeshBuilder(f"{binfo['mesh']}_Floor0")
    z0, fh = 0.0, 4.25

    # Ground floor interior tile slab
    f0.box(bx, by, 0.06, bw, bd, 0.12, "Floor_Interior_Tile")

    # 4 Structural Concrete Corner Columns & Mid Pilasters (beige concrete + white plinths)
    for dx in (-hw, 0.0, hw):
        for dy in (-hd, -hd * 0.33, hd * 0.33, hd):
            if dx == 0.0 and abs(dy) < hd - 0.1:
                continue
            f0.box(bx + dx, by + dy, fh * 0.5, 0.55, 0.55, fh, "Concrete_Beige")
            f0.box(bx + dx, by + dy, 0.22, 0.72, 0.72, 0.44, "Plinth_White")

    # Ground-Floor Spandrel Concrete Beam all around top of Ground Floor (Z = 3.85..4.35)
    f0.box(bx + s * hw, by, 4.10, 0.42, bd + 0.3, 0.56, "Concrete_Beige")  # Courtyard face
    f0.box(bx - s * hw, by, 4.10, 0.42, bd + 0.3, 0.56, "Concrete_Beige")  # Outer face
    f0.box(bx, by - hd, 4.10, bw + 0.3, 0.42, 0.56, "Concrete_Beige")      # South face
    f0.box(bx, by + hd, 4.10, bw + 0.3, 0.42, 0.56, "Concrete_Beige")      # North face

    # --- COURTYARD-FACING FACADE (facing X=0) ---
    # Real pattern: Pink brick bays + TWO single aluminum glass entrance doors flanking central brick bay under building numeral!
    # (Exceptions: B06, B07, B12 have recessed double glass entrances on courtyard side!)
    cx_face = bx + s * (hw - 0.15)
    # Central pink brick bay (where building number & notice board sit)
    f0.box(cx_face, by, 1.95, 0.28, 4.4, 3.7, "Brick_Pink")
    # Blank notice board on central brick bay
    f0.box(cx_face + s * 0.16, by, 1.75, 0.04, 1.1, 1.0, "Stucco_Cream")
    # Outer left/right brick bays on courtyard face + vertical windows
    for sy_sign in (-1, 1):
        f0.box(cx_face, by + sy_sign * 5.3, 1.95, 0.28, 3.2, 3.7, "Brick_Pink")
        # Tall narrow vertical window with blinds
        f0.box(cx_face, by + sy_sign * 4.0, 2.25, 0.18, 0.85, 2.5, "Glass_Dark_Tinted")
        # Entrance Door flanking the central brick bay!
        is_dbl = bid in (6, 7, 12) and sy_sign == 1
        add_door_assembly(f0, cx_face, by + sy_sign * 2.85, 0.0, '+X' if s > 0 else '-X', "Glass_Entrance_Lit", is_double=is_dbl, is_glass=True, add_plaque=False)
        # AC units along ground-floor courtyard wall
        add_ac_unit(f0, cx_face + s * 0.28, by + sy_sign * 5.6, 1.55, rot_z=math.pi * 0.5)

    # Extra AC units between doors for B10 (Career Coordination)
    if bid == 10:
        for ay in (-1.2, 0.0, 1.2):
            add_ac_unit(f0, cx_face + s * 0.28, by + ay, 2.35, rot_z=math.pi * 0.5)
        # Silver plaque for Career Coordination right next to door
        f0.box(cx_face + s * 0.17, by - 1.55, 1.60, 0.05, 0.85, 0.65, "Plaque_Silver")

    # Stationery red/yellow projecting sign on Building 07 north-courtyard corner
    if bid == 7:
        f0.box(cx_face + s * 0.70, by + 5.8, 2.85, 1.15, 0.18, 0.55, "Sign_Red_Stationery")

    # --- OUTER PERIMETER FACADE (facing East/West road) ---
    ox_face = bx - s * (hw - 0.15)
    f0.box(ox_face, by, 1.95, 0.28, bd - 0.4, 3.7, "Brick_Pink")
    # Vertical tall frosted/grilled windows + 3 AC units under outer building number
    for wy in (-4.4, -1.6, 1.6, 4.4):
        f0.box(ox_face - s * 0.05, by + wy, 2.15, 0.22, 1.15, 2.6, "Glass_Dark_Tinted")
    for ay in (-1.0, 0.0, 1.0):
        add_ac_unit(f0, ox_face - s * 0.28, by + ay, 1.50, rot_z=math.pi * 0.5)

    # --- NORTH & SOUTH END FACADES (pink brick + clerestory horizontal ribbon windows + side doors) ---
    for sy_sign in (-1, 1):
        ey = by + sy_sign * (hd - 0.15)
        f0.box(bx, ey, 1.35, bw - 0.4, 0.28, 2.5, "Brick_Pink")
        # Horizontal clerestory strip window above pink brick (Z = 2.6..3.5)
        f0.box(bx, ey, 3.05, bw - 1.0, 0.20, 0.90, "Glass_Dark_Tinted")
        # Side courtyard glass door (near stairwell pockets)
        if (bid in (2, 3, 4, 5, 8, 9, 10, 11)):
            add_door_assembly(f0, bx + s * 3.8, ey, 0.0, '+Y' if sy_sign > 0 else '-Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=False)

    # Building 10 North Side Exterior Door = Medical Clinic (verified Photos 48-51, v01, v05, v36)
    if bid == 10:
        add_door_assembly(f0, bx + 2.5, by + hd - 0.12, 0.0, '+Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=False)
        f0.box(bx + 2.5, by + hd + 0.12, 2.75, 1.55, 0.14, 0.42, "Sign_White_Board")
        f0.box(bx + 3.65, by + hd + 0.10, 1.65, 0.72, 0.05, 0.48, "Metal_Dark")

    # --- REAL INTERIOR GROUND FLOOR PARTITIONS & EVERY ROOM DOOR ---
    # Interior central lobby wall (X = bx - s * 4.5) holding X02, X03 (double!), X04
    ix_back = bx - s * 4.5
    f0.box(ix_back, by, 1.95, 0.22, bd - 2.4, 3.7, ground_wall_mat)
    # Interior classroom divider partitions behind X02/X03/X04 (forming real separate rooms!)
    f0.box(bx - s * 6.2, by - 2.0, 1.95, 3.4, 0.18, 3.7, "Wall_Cream")
    f0.box(bx - s * 6.2, by + 2.0, 1.95, 3.4, 0.18, 3.7, "Wall_Cream")
    # Interior flanking corridor wing dividers (forming X01 and X05 corridors + W.C.)
    f0.box(bx + s * 2.5, by - 4.6, 1.95, 0.22, 2.6, 3.7, "Wall_Cream")
    f0.box(bx + s * 2.5, by + 4.6, 1.95, 0.22, 2.6, 3.7, "Wall_Cream")
    # Lobby waiting bench (3-seat silver metal bench)
    f0.box(bx + s * 6.2, by, 0.42, 0.55, 2.1, 0.12, "Alum_Silver")

    # Place EVERY VERIFIED GROUND-FLOOR ROOM DOOR inside this building!
    for r in rooms_in_bldg:
        if r["floor"] != 0:
            continue
        if r["slotType"] in ("G_COURTYARD_EXT", "G_OUTER_EAST", "G_FABLAB", "G_B12_COOP", "G_B12_REG", "G_MOSQUE"):
            continue
        dx, dy, dz = r["doorPos"]
        dtype = r["doorType"]
        dmat = "Door_White"
        if dtype == "SINGLE_BLUE": dmat = "Door_LightBlue"
        elif dtype in ("WOOD_DOUBLE", "WOOD_SINGLE", "WOOD_PORTAL"): dmat = "Door_Wood_Oak"
        is_dbl = dtype in ("DOUBLE_WHITE", "WOOD_DOUBLE")
        add_door_assembly(f0, dx, dy, dz, '+X' if s > 0 else '-X', dmat, is_double=is_dbl, is_glass=False, add_plaque=True)

    f0.finalize(col_buildings, parent)

    # ==================== FLOOR 1 (UPPER FLOOR: Z = 4.4 .. 10.4) ====================
    f1 = MeshBuilder(f"{binfo['mesh']}_Floor1")
    z1 = 4.40

    # Upper floor slab
    f1.box(bx, by, z1 - 0.12, bw, bd, 0.24, "Floor_Interior_Tile")

    # Structural concrete pilasters on upper floor
    for dx in (-hw, 0.0, hw):
        for dy in (-hd, -hd * 0.33, hd * 0.33, hd):
            if dx == 0.0 and abs(dy) < hd - 0.1:
                continue
            f1.box(bx + dx, by + dy, z1 + 2.15, 0.55, 0.55, 4.30, "Concrete_Beige")

    # Upper floor perimeter walls (Pink brick + tall vertical windows on courtyard/outer faces, clerestory ribbons on N/S)
    f1.box(cx_face, by, z1 + 2.05, 0.28, bd - 0.4, 4.10, "Brick_Pink")
    f1.box(ox_face, by, z1 + 2.05, 0.28, bd - 0.4, 4.10, "Brick_Pink")
    for wy in (-4.4, -1.6, 1.6, 4.4):
        f1.box(cx_face + s * 0.06, by + wy, z1 + 2.15, 0.20, 1.10, 2.6, "Glass_Dark_Tinted")
        f1.box(ox_face - s * 0.06, by + wy, z1 + 2.15, 0.20, 1.10, 2.6, "Glass_Dark_Tinted")

    # North & South Upper End Walls (with skybridge glass entrance doors!)
    for sy_sign in (-1, 1):
        ey = by + sy_sign * (hd - 0.15)
        f1.box(bx, ey, z1 + 1.30, bw - 0.4, 0.28, 2.6, "Brick_Pink")
        f1.box(bx, ey, z1 + 3.10, bw - 1.0, 0.20, 0.90, "Glass_Dark_Tinted")
        # Upper entrance glass door opening onto adjacent skybridge / balcony!
        is_dbl_u = (bid in (6, 7) and sy_sign == 1) or (bid in (1, 12) and sy_sign == -1)
        add_door_assembly(f1, bx + s * 3.0, ey, z1, '+Y' if sy_sign > 0 else '-Y', "Glass_Entrance_Lit", is_double=is_dbl_u, is_glass=True, add_plaque=True)

    # Interior Upper Corridor Wall (along X = bx + s * 4.4) + Central Lobby Partition
    f1.box(bx + s * 4.4, by, z1 + 1.95, 0.20, bd - 1.6, 3.9, upper_wall_mat)
    # Lobby outer back wall (X = bx - s * 5.2)
    f1.box(bx - s * 5.2, by, z1 + 1.95, 0.20, 9.6, 3.9, upper_wall_mat)
    # Lobby side partitions
    f1.box(bx - s * 3.0, by - 4.8, z1 + 1.95, 4.4, 0.20, 3.9, upper_wall_mat)
    f1.box(bx - s * 3.0, by + 4.8, z1 + 1.95, 4.4, 0.20, 3.9, upper_wall_mat)

    # Place EVERY VERIFIED UPPER-FLOOR ROOM DOOR inside this building!
    for r in rooms_in_bldg:
        if r["floor"] != 2:
            continue
        if r["slotType"] in ("U_BRIDGE_5_6", "U_BRIDGE_7_8", "U_SOUTH_GALLERY_1229"):
            continue
        dx, dy, dz = r["doorPos"]
        dmat = "Door_White"
        if r["doorType"] == "SINGLE_BLUE": dmat = "Door_LightBlue"
        elif r["doorType"] in ("WOOD_SINGLE", "WOOD_DOUBLE"): dmat = "Door_Wood_Oak"
        axis = '+X' if abs(dx - (bx + s * 4.4)) < 1.5 or abs(dx - (bx - s * 5.2)) < 1.5 else '+Y'
        add_door_assembly(f1, dx, dy, dz, axis, dmat, is_double=False, is_glass=False, add_plaque=True)

    # Upper Roof Slab (Z = 8.65) + Perforated Screen Parapet + Iconic Curved Concrete Umbrella Canopy (Z = 9.7..10.45)!
    f1.box(bx, by, 8.70, bw + 0.4, bd + 0.4, 0.28, "Concrete_Beige")
    # Rooftop attic ventilation AC units tucked beneath umbrella canopy
    for ay in (-4.0, 0.0, 4.0):
        add_ac_unit(f1, cx_face - s * 0.4, by + ay, 9.15, rot_z=math.pi * 0.5)
    # Perforated white screen blocks strip along attic gap
    f1.box(bx, by, 9.20, bw - 0.6, bd - 0.6, 0.55, "Mashrabiya_White")
    # Soaring Concrete Umbrella Roof Canopy (slightly overhanging outer & courtyard walkways!)
    # Ribbed canopy deck with curved/stepped vault profile
    canopy_w = bw + 4.6  # overhangs outer colonnade & inner courtyard colonnade
    canopy_d = bd + 2.4
    f1.box(bx, by, 9.95, canopy_w, canopy_d, 0.26, "Concrete_Beige")
    # 3 distinct ribbed umbrella-vault shells along Y (matching photos 16, 21, 31!)
    for vy in (-4.6, 0.0, 4.6):
        f1.box(bx, by + vy, 10.22, canopy_w - 0.4, 3.8, 0.28, "Concrete_Beige")
        f1.box(bx, by + vy, 10.42, canopy_w - 1.2, 2.4, 0.16, "Stucco_Cream")

    f1.finalize(col_buildings, parent)

    # 3D Raised Dark-Blue Building Numerals on Courtyard Spandrel Beam AND Outer Facade!
    num_str = str(bid)
    # Courtyard spandrel numeral
    rot_court = (math.pi * 0.5, 0.0, math.pi * 0.5 if s > 0 else -math.pi * 0.5)
    add_building_num_3d(col_buildings, parent, num_str, (bx + s * (hw + 0.24), by, 4.10), rot_court, size=1.05)
    # Outer facade pink-brick numeral
    rot_outer = (math.pi * 0.5, 0.0, -math.pi * 0.5 if s > 0 else math.pi * 0.5)
    add_building_num_3d(col_buildings, parent, num_str, (bx - s * (hw + 0.24), by, 3.05), rot_outer, size=1.15)

    return parent

# ==============================================================================
# 5. CENTRAL PAVILIONS: CAFETERIA (A1/CLUB), KNOWLEDGE HALL, LIBRARY (C1/C2)
# ==============================================================================
def build_cafeteria_pavilion(col_buildings):
    parent = bpy.data.objects.new("Cafeteria", None)
    col_buildings.objects.link(parent)
    cx, cy = 0.0, -22.0

    # Floor 0: Cream stucco ground pavilion, rounded corners, 4-bay glass storefront + A1 entrance door
    f0 = MeshBuilder("Cafeteria_Floor0")
    f0.box(cx, cy, 0.08, 13.6, 10.2, 0.16, "Floor_Terrazzo")
    f0.box(cx, cy, 2.10, 12.8, 9.4, 4.20, "Stucco_Cream")
    # Rounded end columns/corners
    for sx in (-6.4, 6.4):
        for sy in (-4.7, 4.7):
            f0.cyl(cx + sx, cy + sy, 2.10, 0.55, 4.20, "Stucco_Cream", segs=10)
    # South & North 4-bay glass storefront + entrance doors (Photos 14, 22)
    for sy_dir in (-1, 1):
        fy = cy + sy_dir * 4.72
        f0.box(cx - 1.2, fy, 1.95, 7.6, 0.14, 2.4, "Glass_Entrance_Lit")
        f0.box(cx - 1.2, fy, 0.50, 7.8, 0.20, 0.90, "Plinth_White")
        add_door_assembly(f0, cx + 3.2, fy, 0.0, '+Y' if sy_dir > 0 else '-Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)
        # Cafeteria sign plaque
        f0.box(cx + 4.5, fy + sy_dir * 0.12, 2.15, 1.15, 0.06, 0.55, "Plaque_Silver")
    # Ground-floor pass-through colonnade columns
    for sx in (-8.2, 8.2):
        for sy in (-4.4, 4.4):
            f0.box(cx + sx, cy + sy, 2.15, 0.55, 0.55, 4.30, "Concrete_Beige")
    f0.finalize(col_buildings, parent)

    # Floor 1: Light cool blue-grey upper Talent & Innovation Club + wrap-around 2nd-floor balcony connecting B02 <-> B11 + Mashrabiya rooftop penthouse!
    f1 = MeshBuilder("Cafeteria_Floor1")
    z1 = 4.40
    # Continuous balcony bridge slab connecting B02 (-10.5) to B11 (+10.5)
    f1.box(cx, cy, z1 - 0.12, 21.4, 12.2, 0.26, "Floor_Terrazzo")
    # Upper club volume (blue-grey plaster)
    f1.box(cx, cy, z1 + 2.05, 12.6, 9.0, 4.10, "Pavilion_BlueGrey")
    # Windows & graphic poster panels on North/South faces
    for sy_dir in (-1, 1):
        fy = cy + sy_dir * 4.56
        f1.box(cx, fy, z1 + 2.25, 4.8, 0.12, 1.50, "Glass_Dark_Tinted")
        f1.box(cx - 4.0, fy, z1 + 2.25, 2.2, 0.10, 1.80, "Sign_White_Board")
        f1.box(cx + 4.0, fy, z1 + 2.25, 2.2, 0.10, 1.80, "Sign_White_Board")
        # Silver horizontal metal pipe balcony railings
        f1.railing((cx - 10.4, cy + sy_dir * 5.95, z1), (cx + 10.4, cy + sy_dir * 5.95, z1), 1.05, "Alum_Silver")
    # Overhanging ribbed concrete roof slab
    f1.box(cx, cy, 8.75, 21.4, 12.6, 0.35, "Concrete_Beige")
    # Perforated concrete mashrabiya rooftop mechanical penthouse (Photos 14, 22, 26)
    f1.box(cx, cy, 9.65, 8.0, 5.4, 1.55, "Mashrabiya_White")
    f1.finalize(col_buildings, parent)

def build_knowledge_hall_pavilion(col_buildings):
    parent = bpy.data.objects.new("Knowledge_Hall", None)
    col_buildings.objects.link(parent)
    cx, cy = 0.0, 22.0

    # Floor 0: Knowledge Hall (قاعة المعرفة) — Cream stucco, rounded corners, double glass entrance door, Directory stand on SW corner!
    f0 = MeshBuilder("Knowledge_Hall_Floor0")
    f0.box(cx, cy, 0.08, 13.6, 10.2, 0.16, "Floor_Terrazzo")
    f0.box(cx, cy, 2.10, 12.8, 9.4, 4.20, "Stucco_Cream")
    for sx in (-6.4, 6.4):
        for sy in (-4.7, 4.7):
            f0.cyl(cx + sx, cy + sy, 2.10, 0.55, 4.20, "Stucco_Cream", segs=10)
    # South facade (facing B04/B09 central lawn, Photos 23, 25, 27)
    fy_s = cy - 4.72
    f0.box(cx - 2.6, fy_s, 2.10, 5.2, 0.14, 1.85, "Glass_Dark_Tinted")
    add_door_assembly(f0, cx + 1.6, fy_s, 0.0, '-Y', "Glass_Entrance_Lit", is_double=True, is_glass=True, add_plaque=True)
    f0.box(cx + 3.4, fy_s - 0.12, 1.95, 1.20, 0.06, 0.55, "Plaque_Silver")
    # Freestanding White Vertical Directory Stand at SW rounded corner (Photo 27: المكتبة ↑ / قاعة المعرفة → / الاتصالات ←)
    f0.box(cx - 6.8, fy_s - 0.85, 1.15, 0.85, 0.18, 2.10, "Sign_White_Board")
    f0.box(cx - 6.8, fy_s - 0.85, 0.12, 1.00, 0.45, 0.24, "Concrete_Dark")
    # North facade (facing B05/B08 fountain courtyard)
    fy_n = cy + 4.72
    f0.box(cx, fy_n, 2.10, 8.2, 0.14, 1.85, "Glass_Dark_Tinted")
    for sx in (-8.2, 8.2):
        for sy in (-4.4, 4.4):
            f0.box(cx + sx, cy + sy, 2.15, 0.55, 0.55, 4.30, "Concrete_Beige")
    f0.finalize(col_buildings, parent)

    # Floor 1: Counseling Services (خدمات الإرشاد) + wrap-around 2nd-floor balcony connecting B04 <-> B09 + Mashrabiya rooftop penthouse!
    f1 = MeshBuilder("Knowledge_Hall_Floor1")
    z1 = 4.40
    f1.box(cx, cy, z1 - 0.12, 21.4, 12.2, 0.26, "Floor_Terrazzo")
    f1.box(cx, cy, z1 + 2.05, 12.6, 9.0, 4.10, "Stucco_Cream")
    for sy_dir in (-1, 1):
        fy = cy + sy_dir * 4.56
        add_door_assembly(f1, cx, fy, z1, '+Y' if sy_dir > 0 else '-Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)
        for wx in (-3.6, 3.6):
            f1.box(cx + wx, fy, z1 + 2.15, 2.6, 0.14, 1.85, "Glass_Dark_Tinted")
        f1.railing((cx - 10.4, cy + sy_dir * 5.95, z1), (cx + 10.4, cy + sy_dir * 5.95, z1), 1.05, "Alum_Silver")
        # White vertical ribbed sign panel centered on railing (Photos 23, 25)
        f1.box(cx, cy + sy_dir * 6.02, z1 + 0.65, 6.5, 0.08, 1.10, "Sign_White_Board")
    f1.box(cx, cy, 8.75, 21.4, 12.6, 0.35, "Concrete_Beige")
    f1.box(cx, cy, 9.65, 8.0, 5.4, 1.55, "Mashrabiya_White")
    f1.finalize(col_buildings, parent)

def build_library_north_wing(col_buildings):
    """Real North End Wing between Building 06 & Building 07 (Photos 34-37, v01, v02, v42/v46, v53):
       - Floor 0: Library (C1) continuous dark-glass storefront over low pink-brick knee wall + single entrance door behind white stair tower
       - Floor 1: Red/Terracotta-tiled C2 Skybridge + C2 E-Learning & Training Resources glass door + White geometric Mashrabiya 2nd-floor parapet!
    """
    parent = bpy.data.objects.new("Library", None)
    col_buildings.objects.link(parent)
    cx, cy = 0.0, 58.2

    # Floor 0: Library (C1)
    f0 = MeshBuilder("Library_Floor0")
    f0.box(cx, cy, 0.08, 21.0, 8.6, 0.16, "Floor_Terrazzo")
    f0.box(cx, cy + 0.6, 2.10, 20.6, 7.2, 4.20, "Stucco_Cream")
    # South-facing continuous dark-glass Library storefront over low pink-brick knee wall
    fy_s = cy - 3.05
    f0.box(cx, fy_s, 0.55, 20.4, 0.24, 1.10, "Brick_Pink")
    f0.box(cx, fy_s, 2.45, 19.6, 0.14, 2.70, "Glass_Entrance_Lit")
    # Library C1 Single Glass Entrance Door (center, right behind white tower stair)
    add_door_assembly(f0, cx + 1.2, fy_s - 0.06, 0.0, '-Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)
    # Corner Double Glass Doors joining Building 06 (left) & Building 07 / Stationery (right)
    add_door_assembly(f0, -9.2, fy_s - 0.06, 0.0, '-Y', "Glass_Entrance_Lit", is_double=True, is_glass=True, add_plaque=False)
    add_door_assembly(f0,  9.2, fy_s - 0.06, 0.0, '-Y', "Glass_Entrance_Lit", is_double=True, is_glass=True, add_plaque=False)
    # Colonnade columns supporting upper terracotta bridge
    for px in (-8.0, -3.5, 3.5, 8.0):
        f0.box(px, cy - 4.4, 2.15, 0.55, 0.55, 4.30, "Concrete_Beige")
    f0.finalize(col_buildings, parent)

    # Floor 1: Red/Terracotta Skybridge + C2 (E-Learning & Training Resources) + White Mashrabiya Parapet!
    f1 = MeshBuilder("Library_Floor1")
    z1 = 4.40
    # Red/Terracotta tiled skybridge walkway deck spanning B06 (-10.5) <-> B07 (+10.5)
    f1.box(cx, cy - 3.6, z1 - 0.10, 21.4, 3.4, 0.24, "Skybridge_Red_Tile")
    # Main upper C2 building volume (peach/cream plaster)
    f1.box(cx, cy + 0.6, z1 + 2.05, 20.6, 6.2, 4.10, "Stucco_Cream")
    # C2 Single Glass Door directly on terracotta skybridge wall (Photos 36, v01, v42/v46)
    add_door_assembly(f1, cx + 0.5, cy - 2.52, z1, '-Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)
    # Large silver C2 plaque left of door
    f1.box(cx - 1.0, cy - 2.58, z1 + 1.85, 1.35, 0.06, 0.65, "Plaque_Silver")
    # White metal pipe railings along South edge of terracotta skybridge (leaving central gap for White Stair Tower!)
    f1.railing((-10.4, cy - 5.2, z1), (-2.4, cy - 5.2, z1), 1.05, "Railing_White")
    f1.railing(( 2.4, cy - 5.2, z1), (10.4, cy - 5.2, z1), 1.05, "Railing_White")
    # Roof slab + Iconic Continuous White Geometric Mashrabiya Breeze-Block 2nd-Level Parapet (Photos 34-36)!
    f1.box(cx, cy - 0.6, 8.70, 21.4, 9.6, 0.30, "Concrete_Beige")
    f1.box(cx, cy - 4.8, 9.85, 21.0, 0.35, 2.05, "Mashrabiya_White")
    # Vertical exposed-aggregate concrete louver fins along C2 upper balcony (v01 t=05:01-05:19)
    for fx in range(-9, 10, 2):
        if abs(fx) < 2:
            continue
        f1.box(fx, cy - 5.2, z1 + 2.1, 0.16, 0.55, 4.1, "Concrete_Beige")
    f1.finalize(col_buildings, parent)

# ==============================================================================
# 6. CAMPUS ENVIRONMENT (ALL 10 STAIRS, 15 SKYBRIDGES, 5 COURTYARDS, MOSQUE, AUDITORIUM!)
# ==============================================================================
def build_butterfly_x_stair(mb, cx, cy, z0=0.0, z1=4.4, axis='Y'):
    """Builds the iconic symmetrical X-shaped (butterfly / scissor) open concrete staircase
       verified in Photos 2, 4, 28, 29, 45, 47, 54, 55, 56 (between 2-3, 4-5, 8-9, 10-11)!"""
    zm = (z0 + z1) * 0.5
    # Central mid-landing supported on twin slender round white columns
    mb.box(cx, cy, zm - 0.08, 3.6, 2.4, 0.18, "Concrete_Beige")
    mb.cyl(cx - 1.3, cy, (z0 + zm) * 0.5, 0.14, zm - z0, "Plinth_White", segs=10)
    mb.cyl(cx + 1.3, cy, (z0 + zm) * 0.5, 0.14, zm - z0, "Plinth_White", segs=10)
    mb.railing((cx - 1.8, cy - 1.15, zm), (cx + 1.8, cy - 1.15, zm), 1.0, "Alum_Silver")
    mb.railing((cx - 1.8, cy + 1.15, zm), (cx + 1.8, cy + 1.15, zm), 1.0, "Alum_Silver")
    # 2 lower flights climbing inward from outer X-left/right to mid-landing
    mb.stair_flight((cx - 4.4, cy - 0.65, z0), (cx - 1.6, cy - 0.65, zm), width=1.25, steps=8)
    mb.stair_flight((cx + 4.4, cy + 0.65, z0), (cx + 1.6, cy + 0.65, zm), width=1.25, steps=8)
    # 2 upper flights climbing outward from mid-landing to 2nd-floor bridge galleries (forming crisp X!)
    mb.stair_flight((cx - 1.6, cy + 0.65, zm), (cx - 4.4, cy + 0.65, z1), width=1.25, steps=8)
    mb.stair_flight((cx + 1.6, cy - 0.65, zm), (cx + 4.4, cy - 0.65, z1), width=1.25, steps=8)

def build_tower_stair_3lvl(mb, cx, cy, face_dir=-1, yellow_mid=False, rail_mat="Railing_White"):
    """Builds the iconic projecting 3-level freestanding courtyard staircase tower:
       - South Courtyard (01<->12): yellow middle flight treads, cantilevered T-roof slab (Photos 8-10)
       - North Library Courtyard (06<->07): 4 slender white cylindrical columns, white railings (Photos 34-36)"""
    z0, zm1, z1, zm2, z2 = 0.0, 2.2, 4.4, 6.6, 8.8
    d = face_dir  # +1 projects toward +Y, -1 projects toward -Y
    # Central spine wall
    mb.box(cx, cy + d * 1.4, 4.4, 0.30, 3.6, 8.8, "Concrete_Beige")
    # 4 slender white cylindrical front/back columns
    for sx in (-1.85, 1.85):
        for sy in (0.2, 3.2):
            mb.cyl(cx + sx, cy + d * sy, 4.4, 0.14, 8.8, "Plinth_White", segs=10)
    # Mid-landing 1 (Ground -> 1st)
    mb.box(cx, cy + d * 3.1, zm1 - 0.08, 3.8, 1.5, 0.18, "Concrete_Beige")
    mb.railing((cx - 1.85, cy + d * 3.8, zm1), (cx + 1.85, cy + d * 3.8, zm1), 1.0, rail_mat)
    # Flight 1 (left side, ground -> mid1)
    mb.stair_flight((cx - 0.95, cy, z0), (cx - 0.95, cy + d * 2.5, zm1), width=1.45, steps=8, rail_mat=rail_mat)
    # Flight 2 (right side, mid1 -> 1st floor gallery) — YELLOW treads on South Tower!
    mb.stair_flight((cx + 0.95, cy + d * 2.5, zm1), (cx + 0.95, cy, z1), width=1.45, steps=8,
                    tread_mat="Stair_Yellow_Tread" if yellow_mid else "Concrete_Dark", rail_mat=rail_mat)
    # Mid-landing 2 (1st -> Roof)
    mb.box(cx, cy + d * 3.1, zm2 - 0.08, 3.8, 1.5, 0.18, "Concrete_Beige")
    mb.railing((cx - 1.85, cy + d * 3.8, zm2), (cx + 1.85, cy + d * 3.8, zm2), 1.0, rail_mat)
    # Flight 3 (left side, 1st -> mid2)
    mb.stair_flight((cx - 0.95, cy, z1), (cx - 0.95, cy + d * 2.5, zm2), width=1.45, steps=8, rail_mat=rail_mat)
    # Flight 4 (right side, mid2 -> Roof)
    mb.stair_flight((cx + 0.95, cy + d * 2.5, zm2), (cx + 0.95, cy, z2), width=1.45, steps=8, rail_mat=rail_mat)
    # Cantilevered flat T-shaped concrete top roof slab
    mb.box(cx, cy + d * 1.8, z2 + 0.25, 4.4, 4.6, 0.28, "Concrete_Beige")

def build_dogleg_stair(mb, cx, cy, dir_x=1.0):
    """Builds open-riser dog-leg breezeway staircase (5-6 and 7-8 breezeways, Photos 38 & 39)."""
    z0, zm, z1 = 0.0, 2.2, 4.4
    mb.box(cx, cy, zm - 0.08, 2.4, 3.2, 0.18, "Concrete_Beige")
    mb.cyl(cx - 1.0, cy - 1.4, 1.1, 0.12, 2.2, "Plinth_White", segs=8)
    mb.cyl(cx + 1.0, cy + 1.4, 1.1, 0.12, 2.2, "Plinth_White", segs=8)
    mb.stair_flight((cx - dir_x * 3.4, cy - 0.8, z0), (cx - dir_x * 0.8, cy - 0.8, zm), width=1.35, steps=8)
    mb.stair_flight((cx - dir_x * 0.8, cy + 0.8, zm), (cx - dir_x * 3.4, cy + 0.8, z1), width=1.35, steps=8)

def build_campus_environment(col_env):
    parent = bpy.data.objects.new("Campus_Environment", None)
    col_env.objects.link(parent)

    # ==================== CAMPUS ENVIRONMENT FLOOR 0 (GROUND) ====================
    e0 = MeshBuilder("Campus_Environment_Floor0")

    # 1. Master Ground Plane (Asphalt perimeter + Paver campus pad + Terrazzo inner colonnades)
    e0.box(0.0, 0.0, -0.20, 128.0, 176.0, 0.24, "Asphalt_Road")
    e0.box(0.0, 0.0, -0.04,  76.0, 146.0, 0.12, "Paver_Grey")
    # Inner courtyard speckled terrazzo longitudinal walkways (along West X=-9.2 and East X=+9.2)
    e0.box(-9.2, 0.0, 0.03, 3.0, 128.0, 0.05, "Floor_Terrazzo")
    e0.box( 9.2, 0.0, 0.03, 3.0, 128.0, 0.05, "Floor_Terrazzo")
    # Outer perimeter interlocking-paver promenades (West X=-31, East X=+31)
    e0.box(-31.0, 0.0, 0.02, 7.0, 136.0, 0.04, "Paver_Tan")
    e0.box( 31.0, 0.0, 0.02, 8.0, 136.0, 0.04, "Paver_Tan")

    # 2. Outer Perimeter Vaulted Colonnade Columns (West X=-29.0, East X=+29.0)
    for sx in (-29.0, 29.0):
        for y in range(-62, 66, 8):
            e0.box(sx, y, 4.90, 0.62, 0.62, 9.80, "Concrete_Beige")
            e0.box(sx, y, 0.28, 0.92, 0.92, 0.56, "Plinth_White")
    # Inner Courtyard Colonnade Columns (West X=-9.2, East X=+9.2)
    for sx in (-9.2, 9.2):
        for y in range(-60, 62, 11):
            e0.box(sx, y, 2.20, 0.52, 0.52, 4.40, "Concrete_Beige")
            e0.box(sx, y, 0.22, 0.72, 0.72, 0.44, "Plinth_White")

    # 3. FIVE VERIFIED CENTRAL COURTYARDS!
    # Courtyard A (South End 01<->12, Y=-54): Checkerboard green turf + 2 Date Palms + South 3-Level Tower Staircase!
    for tx in (-4.5, 4.5):
        for ty in (-52.5, -56.5):
            e0.box(tx, ty, 0.04, 3.2, 3.0, 0.06, "Turf_Green")
    e0.palm_tree(-4.5, -54.0, 0.0, 9.5)
    e0.palm_tree( 4.5, -54.0, 0.0, 9.5)
    build_tower_stair_3lvl(e0, 0.0, -59.0, face_dir=1, yellow_mid=True, rail_mat="Railing_White")

    # Grand East-West Promenade Hedges (Y=-44, between 11-12 & 01-02, Photos 6, 57, 59)
    for hy in (-46.2, -41.8):
        for hx in (-30.0, -24.0, -16.0, 16.0, 24.0, 30.0):
            e0.box(hx, hy, 0.55, 4.8, 1.3, 0.95, "Foliage_Green")
        e0.box(0.0, hy, 0.04, 15.0, 0.4, 0.08, "Curb_Yellow")

    # Courtyard B (South-Inner Palm Courtyard 02<->11, Y=-33): Green turf + circular stone seating pads + 1 Tall Date Palm!
    e0.box(0.0, -33.5, 0.04, 13.8, 11.5, 0.06, "Turf_Green")
    for py in (-36.5, -31.0):
        e0.cyl(0.0, py, 0.07, 2.1, 0.08, "Floor_Terrazzo", segs=16)
        e0.cyl(0.0, py, 0.78, 0.65, 0.06, "Metal_Dark", segs=12)  # Patio table
    e0.palm_tree(-2.8, -32.5, 0.0, 10.0)

    # Courtyard C (Central Lawn 03/04 <-> 10/09, Y=0): Long green lawn + cross-paths + circular concrete pad w/ yellow curb!
    e0.box(0.0, -7.5, 0.04, 13.8, 12.0, 0.06, "Turf_Green")
    e0.box(0.0,  7.5, 0.04, 13.8, 12.0, 0.06, "Turf_Green")
    e0.box(0.0,  0.0, 0.06, 15.2, 3.2, 0.08, "Paver_Tan")
    e0.cyl(0.0, -5.5, 0.08, 2.6, 0.10, "Floor_Terrazzo", segs=18)
    e0.cyl(0.0,  5.5, 0.08, 2.6, 0.10, "Floor_Terrazzo", segs=18)
    # Yellow curbs bordering cross walkway
    e0.box(0.0, -1.65, 0.12, 14.5, 0.22, 0.18, "Curb_Yellow")
    e0.box(0.0,  1.65, 0.12, 14.5, 0.22, 0.18, "Curb_Yellow")

    # FAB LAB CTE Jeddah Mid-Link Module (between B09 & B10 facing central courtyard, Photo 24!)
    e0.box(13.8, 0.0, 2.10, 6.0, 5.2, 4.20, "Brick_Pink")
    add_door_assembly(e0, 10.75, -0.6, 0.0, '-X', "Door_Blue_FabLab", is_double=False, is_glass=True, add_plaque=False)
    e0.box(10.70, 0.9, 1.85, 0.08, 1.35, 1.35, "Sign_White_Board")  # FAB LAB square white logo board!
    # Symmetrical Mid-Link Module between B03 & B04 (Photo 26)
    e0.box(-13.8, 0.0, 2.10, 6.0, 5.2, 4.20, "Brick_Pink")
    add_door_assembly(e0, -10.75, 0.0, 0.0, '+X', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=False)

    # Courtyard 09-10 East Pocket: Lattice Communications Tower + Giant Broadleaf Evergreen Tree (Photos 48-51)!
    tx, ty = 22.0, 0.0
    e0.box(tx, ty, 0.25, 2.0, 2.0, 0.50, "Concrete_Beige")
    for lvl in range(6):
        lz = 0.5 + lvl * 2.2
        col_m = "Metal_Dark" if lvl % 2 == 0 else "Tower_Steel_Yellow"
        for ox in (-0.65, 0.65):
            for oy in (-0.65, 0.65):
                e0.box(tx + ox, ty + oy, lz + 1.1, 0.10, 0.10, 2.2, col_m)
        e0.box(tx, ty, lz + 2.15, 1.4, 1.4, 0.08, col_m)
    e0.tree(19.2, 1.5, 0.0, height=7.2, crown_r=2.8)

    # Courtyard D (North-Inner Fountain Patio 05<->08, Y=+33, Photos 30-33): Green patio + square mosaic stone fountain + palm + large tree!
    e0.box(0.0, 33.0, 0.04, 13.8, 13.0, 0.06, "Turf_Green")
    # Raised square stone fountain basin
    e0.box(0.0, 31.5, 0.45, 3.2, 3.2, 0.90, "Concrete_Dark")
    e0.box(0.0, 31.5, 0.88, 2.7, 2.7, 0.12, "Water_Fountain")
    e0.palm_tree(0.0, 36.2, 0.0, 9.8)
    e0.tree(4.2, 30.2, 0.0, height=6.4, crown_r=2.7)

    # Courtyard E (North Library Courtyard 06<->07, Y=+51, Photos 34-36): Date palm + shrubs + North 3-Level White Staircase Tower!
    e0.palm_tree(-4.5, 51.0, 0.0, 9.5)
    for sx in (-6.5, -3.5, 3.5, 6.5):
        e0.sphere(sx, 48.2, 0.55, 0.75, "Foliage_Green", segs=8, rings=6)
    build_tower_stair_3lvl(e0, 0.0, 53.6, face_dir=-1, yellow_mid=False, rail_mat="Railing_White")

    # 4. ALL FOUR X-SHAPED BUTTERFLY STAIRCASES (Orange Dots #2, #3, #4, #5!)
    build_butterfly_x_stair(e0, -18.5, -22.0)  # B02 <-> B03
    build_butterfly_x_stair(e0, -18.5,  22.0)  # B04 <-> B05
    build_butterfly_x_stair(e0,  18.5,  22.0)  # B08 <-> B09
    build_butterfly_x_stair(e0,  18.5, -22.0)  # B10 <-> B11

    # 5. BOTH DOG-LEG BREEZEWAY STAIRCASES (5-6 and 7-8, Photos 38 & 39) + PAVILION SWITCHBACK STAIRS
    build_dogleg_stair(e0, -21.5, 44.0, dir_x=1.0)
    build_dogleg_stair(e0,  21.5, 44.0, dir_x=-1.0)
    # Cafeteria & Knowledge Hall side switchback stairs with proper mid-landing slabs!
    e0.box(8.3, -21.0, 2.12, 3.0, 1.5, 0.18, "Concrete_Beige")
    e0.cyl(7.0, -20.5, 1.05, 0.12, 2.1, "Plinth_White", segs=8)
    e0.cyl(9.6, -20.5, 1.05, 0.12, 2.1, "Plinth_White", segs=8)
    e0.stair_flight((7.6, -25.5, 0.0), (7.6, -21.5, 2.2), width=1.35, steps=8)
    e0.stair_flight((9.0, -21.5, 2.2), (9.0, -25.5, 4.4), width=1.35, steps=8)

    e0.box(8.3,  23.0, 2.12, 3.0, 1.5, 0.18, "Concrete_Beige")
    e0.cyl(7.0,  23.5, 1.05, 0.12, 2.1, "Plinth_White", segs=8)
    e0.cyl(9.6,  23.5, 1.05, 0.12, 2.1, "Plinth_White", segs=8)
    e0.stair_flight((7.6,  18.5, 0.0), (7.6,  22.5, 2.2), width=1.35, steps=8)
    e0.stair_flight((9.0,  22.5, 2.2), (9.0,  18.5, 4.4), width=1.35, steps=8)

    # 6. SITE LANDMARKS (EXACT VERIFIED LOCATIONS!)
    # A) Campus Mosque on East Side (X = +44, Y = +22, Photo 44) with Square Minaret & Turquoise Dome!
    mx, my = 45.0, 22.0
    e0.box(mx, my, 3.2, 13.0, 15.0, 6.4, "Brick_Pink")
    e0.box(mx, my, 6.6, 13.6, 15.6, 0.45, "Concrete_Beige")
    # Tall square white/beige minaret + turquoise dome
    e0.box(mx - 5.5, my - 6.0, 8.8, 2.5, 2.5, 17.6, "Stucco_Cream")
    e0.sphere(mx - 5.5, my - 6.0, 18.2, 1.25, "Mosque_Turquoise", segs=12, rings=8)
    e0.cyl(mx - 5.5, my - 6.0, 19.8, 0.08, 1.2, "Alum_Silver", segs=8)
    # Beige Fabric Carport Sunshades along East Promenade (Photo 44)
    for cy_shade in (-48, -32, -16, 0, 38, 52):
        e0.box(38.0, cy_shade, 3.0, 5.4, 9.5, 0.14, "Carport_Fabric")
        for sx in (35.6, 40.4):
            for sy in (-4.2, 4.2):
                e0.cyl(sx, cy_shade + sy, 1.5, 0.10, 3.0, "Concrete_Beige", segs=8)

    # B) Cobalt-Blue Main Auditorium / Theater Building on FAR WEST SIDE aligned with 01-02 / 11-12 Grand Axis (Photo 59!)
    ax, ay = -48.0, -44.0
    e0.box(ax, ay, 4.4, 15.0, 24.0, 8.8, "Blue_Auditorium")
    e0.box(ax + 7.6, ay, 2.5, 0.30, 7.5, 4.6, "Glass_Entrance_Lit")
    # Wide exterior raised steps leading up to cobalt-blue auditorium entrance
    for si in range(5):
        e0.box(ax + 8.2 + si * 0.45, ay, 0.12 + (4 - si) * 0.16, 0.50, 9.5, 0.24, "Concrete_Beige")

    # West Perimeter Palm Trees lining the West Promenade (Photos 1, 3, 5)
    for py in (-58, -42, -26, -10, 6, 22, 38, 54):
        e0.palm_tree(-34.5, py, 0.0, 9.2)

    e0.finalize(col_env, parent)

    # ==================== CAMPUS ENVIRONMENT FLOOR 1 (ALL 15 SKYBRIDGES & CANOPY) ====================
    e1 = MeshBuilder("Campus_Environment_Floor1")
    z1 = 4.40

    # 1. South Twin Cross-Promenade Skybridges: B01<->B02 (Samsung Smart Academy Banner!) & B11<->B12
    # B01 <-> B02 Skybridge (X=-15.5, Y=-48..-40)
    e1.box(-15.5, -44.0, z1 - 0.12, 9.2, 8.4, 0.26, "Floor_Terrazzo")
    e1.railing((-20.0, -48.0, z1), (-20.0, -40.0, z1), 1.05, "Alum_Silver")
    e1.railing((-11.0, -48.0, z1), (-11.0, -40.0, z1), 1.05, "Alum_Silver")
    # Iconic Samsung Smart Academy Banner hung on West side of 01-02 bridge (Photo 6!)
    e1.box(-20.12, -44.0, z1 + 0.60, 0.08, 6.2, 1.15, "Sign_Samsung_Blue")
    # Roof over 01-02 bridge + central crossroads waffle ceiling
    e1.box(-15.5, -44.0, 8.75, 10.5, 8.6, 0.35, "Concrete_Beige")
    e1.box(  0.0, -44.0, 8.75, 21.0, 8.6, 0.35, "Concrete_Beige")

    # B11 <-> B12 Skybridge (X=+15.5, Y=-48..-40, Photos 11-13, 57-59)
    e1.box(15.5, -44.0, z1 - 0.12, 9.2, 8.4, 0.26, "Floor_Terrazzo")
    e1.railing((11.0, -48.0, z1), (11.0, -40.0, z1), 1.05, "Alum_Silver")
    e1.railing((20.0, -48.0, z1), (20.0, -40.0, z1), 1.05, "Alum_Silver")
    e1.box(15.5, -44.0, 8.75, 10.5, 8.6, 0.35, "Concrete_Beige")

    # 2. South End Open Gallery Bridge (B01 <-> B12, Y=-59.5, Photos 8-10, v04 — includes Room 1229!)
    e1.box(0.0, -59.5, z1 - 0.12, 21.4, 4.2, 0.26, "Floor_Terrazzo")
    e1.box(0.0, -61.6, z1 + 2.05, 21.4, 0.32, 4.10, "Stucco_Cream")  # Back gallery wall
    e1.box(0.0, -59.5, 8.75, 21.4, 4.8, 0.35, "Concrete_Beige")
    e1.railing((-10.4, -57.5, z1), (-2.2, -57.5, z1), 1.05, "Alum_Silver")
    e1.railing((  2.2, -57.5, z1), (10.4, -57.5, z1), 1.05, "Alum_Silver")
    # Room 1229 glass door directly on the South Gallery wall (v04 t=03:25!)
    add_door_assembly(e1, 2.5, -61.35, z1, '+Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)
    # 2 additional gallery doors flanking tower stair (Photos 8-10)
    add_door_assembly(e1, -4.5, -61.35, z1, '+Y', "Door_White", is_double=False, is_glass=False, add_plaque=True)
    add_door_assembly(e1,  6.5, -61.35, z1, '+Y', "Door_White", is_double=False, is_glass=False, add_plaque=True)

    # 3. Four Open Stair-Bridge Galleries above the 4 Butterfly X-Stairs (02-03, 04-05, 08-09, 10-11)
    for bx_s, by_s in ((-15.5, -22.0), (-15.5, 22.0), (15.5, 22.0), (15.5, -22.0)):
        e1.box(bx_s, by_s, z1 - 0.12, 9.6, 8.4, 0.26, "Floor_Terrazzo")
        e1.railing((bx_s - 4.7, by_s - 4.0, z1), (bx_s - 4.7, by_s + 4.0, z1), 1.05, "Alum_Silver")
        e1.railing((bx_s + 4.7, by_s - 4.0, z1), (bx_s + 4.7, by_s + 4.0, z1), 1.05, "Alum_Silver")
        e1.box(bx_s, by_s, 8.75, 11.2, 8.6, 0.35, "Concrete_Beige")

    # 4. Mid-Wing Open Covered Balconies (03<->04 and 09<->10 above FabLab, Photos 20, 24, 26, v08, v30, v43)
    for bx_m, s_m in ((-13.8, 1.0), (13.8, -1.0)):
        e1.box(bx_m, 0.0, z1 - 0.12, 6.8, 8.4, 0.26, "Floor_Terrazzo")
        e1.box(bx_m - s_m * 1.4, 0.0, z1 + 2.05, 3.6, 5.0, 4.10, "Brick_Pink")
        e1.railing((bx_m + s_m * 3.25, -4.0, z1), (bx_m + s_m * 3.25, 4.0, z1), 1.05, "Alum_Silver")
        e1.box(bx_m, 0.0, 8.75, 7.6, 8.6, 0.35, "Concrete_Beige")

    # 5. TWO ENCLOSED GLASS-WALLED OFFICE SKYBRIDGES: 05<->06 (rooms 522-625) AND 07<->08 (rooms 724-823)!!
    # Verified in v34, v35, v37, v40, v44!
    # West Enclosed Office Bridge (05 <-> 06, X=-18.5..-12.5, Y=40..48)
    e1.box(-15.5, 44.0, z1 - 0.12, 7.6, 8.4, 0.26, "Floor_Interior_Tile")
    e1.box(-15.5, 44.0, 8.65, 8.0, 8.6, 0.30, "Concrete_Beige")
    # Courtyard-facing full glass window wall (X=-11.8) + Outer pink-brick office back wall (X=-19.2)
    e1.box(-11.8, 44.0, z1 + 2.05, 0.16, 8.0, 4.00, "Glass_Entrance_Lit")
    e1.box(-19.2, 44.0, z1 + 2.05, 0.28, 8.0, 4.10, "Brick_Pink")
    # Interior office partition wall (X=-17.2) with the 4 verified bridge office doors (523, 522, 625, 624)!
    e1.box(-17.2, 44.0, z1 + 1.95, 0.18, 8.0, 3.90, "Wall_Cream")
    for oy in (41.0, 42.6, 45.4, 47.0):
        add_door_assembly(e1, -17.15, oy, z1, '+X', "Door_Bridge_Office", is_double=False, is_glass=False, add_plaque=True)
    # Glass portal partitions at ends (Y=40.1 & Y=47.9)
    add_door_assembly(e1, -15.5, 40.1, z1, '-Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)
    add_door_assembly(e1, -15.5, 47.9, z1, '+Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)

    # East Enclosed Office Bridge (07 <-> 08, X=+12.5..+18.5, Y=40..48)
    e1.box(15.5, 44.0, z1 - 0.12, 7.6, 8.4, 0.26, "Floor_Interior_Tile")
    e1.box(15.5, 44.0, 8.65, 8.0, 8.6, 0.30, "Concrete_Beige")
    e1.box(11.8, 44.0, z1 + 2.05, 0.16, 8.0, 4.00, "Glass_Entrance_Lit")
    e1.box(19.2, 44.0, z1 + 2.05, 0.28, 8.0, 4.10, "Brick_Pink")
    e1.box(17.2, 44.0, z1 + 1.95, 0.18, 8.0, 3.90, "Wall_Cream")
    # 6 verified bridge office doors (823, 822, 821, 726, 725, 724)
    for oy in (40.8, 42.1, 43.4, 44.8, 46.1, 47.4):
        add_door_assembly(e1, 17.15, oy, z1, '-X', "Door_Bridge_Office", is_double=False, is_glass=False, add_plaque=True)
    # Portals 80/08 and 07
    add_door_assembly(e1, 15.5, 40.1, z1, '-Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)
    add_door_assembly(e1, 15.5, 47.9, z1, '+Y', "Glass_Entrance_Lit", is_double=False, is_glass=True, add_plaque=True)

    # 6. Twin Parallel Concrete Skybridges spanning Courtyard between 05/06 and 08/07 (Y=44, Photos 33 & 39!)
    for by_twin in (42.3, 45.7):
        e1.box(0.0, by_twin, z1 - 0.12, 23.6, 2.4, 0.26, "Floor_Terrazzo")
        e1.railing((-11.6, by_twin - 1.15, z1), (11.6, by_twin - 1.15, z1), 1.05, "Alum_Silver")
        e1.railing((-11.6, by_twin + 1.15, z1), (11.6, by_twin + 1.15, z1), 1.05, "Alum_Silver")
        e1.box(0.0, by_twin, 8.75, 23.6, 2.8, 0.30, "Concrete_Beige")

    # 7. Continuous Outer Colonnade Umbrella Roof Overhang linking all 6 rows on West & East!
    for sx in (-28.6, 28.6):
        e1.box(sx, 0.0, 9.95, 4.2, 126.0, 0.28, "Concrete_Beige")

    e1.finalize(col_env, parent)

# ==============================================================================
# 7. ROOM DOOR MARKERS & 3D SIGNAGE COLLECTION (FOR BLENDER NAVIGATION CLARITY)
# ==============================================================================
def build_room_markers(col_labels_root):
    col_f0 = get_or_create_collection("Room_Labels_Floor0", col_labels_root)
    col_f1 = get_or_create_collection("Room_Labels_Floor1", col_labels_root)
    for r in DATA["rooms"]:
        dx, dy, dz = r["doorPos"]
        curve = bpy.data.curves.new(type="FONT", name=f"Lbl_{r['rawNumber']}")
        curve.body = r["rawNumber"]
        curve.size = 0.62
        curve.extrude = 0.03
        curve.align_x = 'CENTER'
        curve.align_y = 'CENTER'
        obj = bpy.data.objects.new(f"Room_{r['rawNumber']}", curve)
        obj.location = (dx, dy, dz + 3.45)
        obj.rotation_euler = (0.0, 0.0, 0.0)
        obj.data.materials.append(MATS["Plaque_Glow_Cyan"])
        (col_f0 if r["floor"] == 0 else col_f1).objects.link(obj)

# ==============================================================================
# 8. LIGHTING & CAMERA SETUP
# ==============================================================================
def setup_lighting_and_camera(col_env):
    # Warm Jeddah sunlight
    sun_data = bpy.data.lights.new(name="Jeddah_Sun", type='SUN')
    sun_data.energy = 4.2
    sun_data.color = (1.0, 0.96, 0.88)
    sun_obj = bpy.data.objects.new(name="Jeddah_Sun", object_data=sun_data)
    sun_obj.rotation_euler = (math.radians(48), math.radians(18), math.radians(32))
    col_env.objects.link(sun_obj)

    # Sky world
    if bpy.context.scene.world is None:
        bpy.context.scene.world = bpy.data.worlds.new("Campus_World")
    w = bpy.context.scene.world
    w.use_nodes = True
    bg = next((n for n in w.node_tree.nodes if n.type == "BACKGROUND"), None)
    if bg:
        bg.inputs["Color"].default_value = (0.52, 0.72, 0.92, 1.0)
        bg.inputs["Strength"].default_value = 0.8

    # Main overview camera
    cam_data = bpy.data.cameras.new("Campus_Camera")
    cam_data.lens = 32.0
    cam_data.clip_end = 500.0
    cam_obj = bpy.data.objects.new("Campus_Camera", cam_data)
    cam_obj.location = (65.0, -95.0, 58.0)
    direction = Vector((0.0, 0.0, 4.0)) - cam_obj.location
    cam_obj.rotation_euler = direction.to_track_quat('-Z', 'Y').to_euler()
    col_env.objects.link(cam_obj)
    bpy.context.scene.camera = cam_obj

# ==============================================================================
# MAIN EXECUTION
# ==============================================================================
def main():
    clear_scene()
    build_materials()

    col_buildings = get_or_create_collection("Campus_Buildings")
    col_env = get_or_create_collection("Campus_Environment")
    col_labels = get_or_create_collection("Room_Labels")

    rooms_by_bldg = {}
    for r in DATA["rooms"]:
        rooms_by_bldg.setdefault(r["buildingId"], []).append(r)

    for b in DATA["buildings"]:
        if b["id"] <= 12:
            build_academic_block(b, rooms_by_bldg.get(b["id"], []), col_buildings)
    build_cafeteria_pavilion(col_buildings)
    build_knowledge_hall_pavilion(col_buildings)
    build_library_north_wing(col_buildings)
    build_campus_environment(col_env)
    build_room_markers(col_labels)
    setup_lighting_and_camera(col_env)

    # Summary
    meshes = [o for o in bpy.data.objects if o.type == 'MESH']
    total_verts = sum(len(o.data.vertices) for o in meshes)
    total_faces = sum(len(o.data.polygons) for o in meshes)
    print(f"REBUILD COMPLETE! Meshes={len(meshes)}, Total Verts={total_verts}, Total Faces={total_faces}, Room Labels={len(col_labels.objects)}")

main()
