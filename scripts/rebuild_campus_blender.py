"""
Wajehni3D Architectural Rebuild Script (ROOFLESS Ground & 1st Floor + Real Door Cutouts).
Reads exact walls, openings, columns, rooms, and per-building overrides from
scripts/campus_layout.py (Single Source of Truth) so Blender geometry matches
campus_ground_truth.json to the millimeter (0 collisions, 0 door overlaps).
"""
import bpy
import bmesh
import math
import json
import os
import sys
from mathutils import Vector, Matrix

SCRIPTS_DIR = r"c:\Users\acer\antigravity\Wajehni3D\scripts"
if SCRIPTS_DIR not in sys.path:
    sys.path.insert(0, SCRIPTS_DIR)

import importlib
import campus_layout as cl
importlib.reload(cl)

GROUND_TRUTH_PATH = r"c:\Users\acer\antigravity\Wajehni3D\campus_ground_truth.json"
with open(GROUND_TRUTH_PATH, "r", encoding="utf-8") as f:
    DATA = json.load(f)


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


MAT_SPECS = {
    "Brick_Pink":             ((0.76, 0.43, 0.37, 1.0), 0.78, 0.0, None),
    "Concrete_Beige":         ((0.78, 0.72, 0.61, 1.0), 0.85, 0.0, None),
    "Concrete_Dark":          ((0.55, 0.51, 0.45, 1.0), 0.88, 0.0, None),
    "Plinth_White":           ((0.91, 0.89, 0.85, 1.0), 0.75, 0.0, None),
    "Stucco_Cream":           ((0.88, 0.84, 0.74, 1.0), 0.80, 0.0, None),
    "Pavilion_BlueGrey":      ((0.66, 0.75, 0.82, 1.0), 0.75, 0.0, None),
    "Mashrabiya_White":       ((0.94, 0.93, 0.90, 1.0), 0.78, 0.0, None),
    "Glass_Dark_Tinted":      ((0.12, 0.22, 0.28, 1.0), 0.14, 0.15, None),
    "Glass_Entrance_Lit":     ((0.36, 0.66, 0.79, 1.0), 0.10, 0.10, (0.12, 0.28, 0.36, 1.0)),
    "Alum_Silver":            ((0.72, 0.75, 0.78, 1.0), 0.32, 0.75, None),
    "Railing_White":          ((0.93, 0.94, 0.95, 1.0), 0.38, 0.35, None),
    "Metal_Dark":             ((0.16, 0.18, 0.20, 1.0), 0.42, 0.65, None),
    "Stair_Yellow_Tread":     ((0.88, 0.72, 0.14, 1.0), 0.65, 0.0, None),
    "Skybridge_Red_Tile":     ((0.68, 0.28, 0.22, 1.0), 0.55, 0.0, None),
    "Door_White":             ((0.93, 0.94, 0.95, 1.0), 0.40, 0.0, None),
    "Door_LightBlue":         ((0.46, 0.68, 0.82, 1.0), 0.40, 0.0, None),
    "Door_Wood_Oak":          ((0.44, 0.24, 0.12, 1.0), 0.52, 0.0, None),
    "Door_Blue_FabLab":       ((0.10, 0.32, 0.76, 1.0), 0.32, 0.35, None),
    "Door_Bridge_Office":     ((0.84, 0.86, 0.88, 1.0), 0.38, 0.05, None),
    "Wall_Cream":             ((0.92, 0.90, 0.85, 1.0), 0.72, 0.0, None),
    "Wall_Cisco_Teal":        ((0.08, 0.35, 0.46, 1.0), 0.58, 0.0, None),
    "Wall_B02_LightBlue":     ((0.66, 0.80, 0.88, 1.0), 0.55, 0.0, None),
    "Wall_B10_Maroon":        ((0.44, 0.12, 0.16, 1.0), 0.60, 0.0, None),
    "Wall_B12_HexWhite":      ((0.88, 0.90, 0.94, 1.0), 0.50, 0.0, None),
    "Wainscot_CreamTile":     ((0.91, 0.89, 0.82, 1.0), 0.25, 0.0, None),
    "ChairRail_Brown":        ((0.28, 0.16, 0.09, 1.0), 0.45, 0.0, None),
    "Floor_Interior_Tile":    ((0.86, 0.85, 0.81, 1.0), 0.30, 0.0, None),
    "Floor_Tile_GlossCream":  ((0.92, 0.90, 0.84, 1.0), 0.18, 0.0, None),
    "Floor_Stripe_Dark":      ((0.22, 0.23, 0.25, 1.0), 0.35, 0.0, None),
    "Floor_Terrazzo":         ((0.76, 0.75, 0.72, 1.0), 0.48, 0.0, None),
    "Paver_Grey":             ((0.58, 0.58, 0.60, 1.0), 0.82, 0.0, None),
    "Paver_Tan":              ((0.74, 0.66, 0.56, 1.0), 0.80, 0.0, None),
    "Turf_Green":             ((0.18, 0.52, 0.20, 1.0), 0.92, 0.0, None),
    "Foliage_Green":          ((0.14, 0.42, 0.15, 1.0), 0.85, 0.0, None),
    "Palm_Trunk":             ((0.40, 0.30, 0.20, 1.0), 0.90, 0.0, None),
    "Asphalt_Road":           ((0.20, 0.21, 0.23, 1.0), 0.88, 0.0, None),
    "Curb_Yellow":            ((0.88, 0.72, 0.12, 1.0), 0.75, 0.0, None),
    "AC_Unit_White":          ((0.89, 0.90, 0.91, 1.0), 0.45, 0.15, None),
    "Blue_Auditorium":        ((0.10, 0.28, 0.72, 1.0), 0.42, 0.10, None),
    "Mosque_Turquoise":       ((0.14, 0.56, 0.54, 1.0), 0.35, 0.20, None),
    "Carport_Fabric":         ((0.85, 0.80, 0.70, 1.0), 0.85, 0.0, None),
    "Sign_Samsung_Blue":      ((0.06, 0.26, 0.68, 1.0), 0.30, 0.0, (0.04, 0.16, 0.42, 1.0)),
    "Sign_Red_Stationery":    ((0.76, 0.14, 0.14, 1.0), 0.35, 0.0, (0.28, 0.05, 0.05, 1.0)),
    "Sign_White_Board":       ((0.95, 0.96, 0.97, 1.0), 0.35, 0.0, None),
    "Portal_LightBlue":       ((0.30, 0.58, 0.82, 1.0), 0.45, 0.0, None),
    "Elevator_Steel":         ((0.64, 0.68, 0.72, 1.0), 0.28, 0.80, None),
    "Building_Num_DarkBlue":  ((0.08, 0.14, 0.26, 1.0), 0.35, 0.45, None),
    "Tower_Steel_Yellow":     ((0.76, 0.68, 0.36, 1.0), 0.45, 0.55, None),
    "Plaque_Silver":          ((0.74, 0.78, 0.82, 1.0), 0.28, 0.65, None),
    "Plaque_Glow_Cyan":       ((0.0, 0.85, 1.0, 1.0), 0.20, 0.0, (0.0, 0.75, 0.95, 1.0)),
    "Water_Fountain":         ((0.16, 0.54, 0.72, 1.0), 0.08, 0.0, None),
    "Fire_Red":               ((0.82, 0.10, 0.10, 1.0), 0.32, 0.25, None),
    "TopCap_Dark":            ((0.38, 0.35, 0.32, 1.0), 0.75, 0.0, None),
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
        if emit is not None and "Emission Color" in bsdf.inputs:
            bsdf.inputs["Emission Color"].default_value = emit
            bsdf.inputs["Emission Strength"].default_value = 0.55
        MATS[name] = mat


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
        if sx <= 1e-4 or sy <= 1e-4 or sz <= 1e-4:
            return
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
        res = bmesh.ops.create_cone(self.bm, cap_ends=True, cap_tris=False, segments=segs, radius1=radius, radius2=radius, depth=height)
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
        for bi in range(1, bars + 1):
            zh = height * (bi / bars)
            self.ramp_box((v0.x, v0.y, v0.z + zh), (v1.x, v1.y, v1.z + zh), 0.05, 0.05, mat_name)
        n_posts = max(2, int(length / 1.8) + 1)
        for i in range(n_posts):
            t = i / (n_posts - 1)
            px = v0.x + (v1.x - v0.x) * t
            py = v0.y + (v1.y - v0.y) * t
            pz = v0.z + (v1.z - v0.z) * t
            self.box(px, py, pz + height * 0.5, 0.055, 0.055, height, mat_name)

    def stair_flight(self, p0, p1, width=1.5, steps=10, tread_mat="Concrete_Dark", rail_mat="Alum_Silver", rail_left=True, rail_right=True):
        v0, v1 = Vector(p0), Vector(p1)
        diff = v1 - v0
        yaw = math.atan2(diff.y, diff.x)
        horiz = math.hypot(diff.x, diff.y)
        step_d = max(0.28, horiz / steps)
        self.ramp_box((v0.x, v0.y, v0.z - 0.12), (v1.x, v1.y, v1.z - 0.12), width * 0.92, 0.22, "Concrete_Beige")
        for i in range(steps):
            t = (i + 0.5) / steps
            self.box(v0.x + diff.x * t, v0.y + diff.y * t, v0.z + diff.z * t, step_d * 0.95, width, 0.09, tread_mat, rot_z=yaw)
        perp = Vector((-math.sin(yaw), math.cos(yaw), 0.0)) * (width * 0.5 - 0.05)
        if rail_left:
            self.railing(v0 + perp, v1 + perp, 1.0, rail_mat)
        if rail_right:
            self.railing(v0 - perp, v1 - perp, 1.0, rail_mat)

    def wall_from_spec(self, spec, add_wainscot=False, wainscot_mat="Wainscot_CreamTile"):
        """
        Builds a REAL wall split around every doorway cutout, with header lintels above openings,
        clean top coping cap (ROOFLESS!), optional lower cream wainscot dado + wood chair-rail,
        and door frames / swung-open leaves inside every opening.
        """
        axis = spec["axis"]
        fixed = spec["fixed"]
        s0, e0 = spec["start"], spec["end"]
        if s0 > e0:
            s0, e0 = e0, s0
        zb = spec["z_base"]
        h = spec["height"]
        t = spec["thick"]
        mat = spec["mat"]
        ops = sorted(spec.get("openings", []), key=lambda o: o[0])

        def emit_seg(a, b, z_lo, z_hi, seg_mat, cap=False):
            length = b - a
            sh = z_hi - z_lo
            if length <= 0.04 or sh <= 0.04:
                return
            mid_c = (a + b) * 0.5
            cz = (z_lo + z_hi) * 0.5
            if axis == "Y":
                self.box(fixed, mid_c, cz, t, length, sh, seg_mat)
                if add_wainscot and z_lo <= zb + 0.05 and sh >= 1.25:
                    self.box(fixed, mid_c, zb + 0.58, t + 0.03, length, 1.16, wainscot_mat)
                    self.box(fixed, mid_c, zb + 1.18, t + 0.05, length, 0.05, "ChairRail_Brown")
                if cap:
                    self.box(fixed, mid_c, z_hi + 0.04, t + 0.06, length, 0.08, "TopCap_Dark")
            else:
                self.box(mid_c, fixed, cz, length, t, sh, seg_mat)
                if add_wainscot and z_lo <= zb + 0.05 and sh >= 1.25:
                    self.box(mid_c, fixed, zb + 0.58, length, t + 0.03, 1.16, wainscot_mat)
                    self.box(mid_c, fixed, zb + 1.18, length, t + 0.05, 0.05, "ChairRail_Brown")
                if cap:
                    self.box(mid_c, fixed, z_hi + 0.04, length, t + 0.06, 0.08, "TopCap_Dark")

        cur = s0
        for (oc, ow, oh, dmat, is_open, is_glass, is_double) in ops:
            a, b = oc - ow * 0.5, oc + ow * 0.5
            if a > cur + 0.04:
                emit_seg(cur, min(a, e0), zb, zb + h, mat, cap=True)
            # Header lintel directly above the opening
            if oh < h - 0.05:
                emit_seg(max(a, s0), min(b, e0), zb + oh, zb + h, mat, cap=True)
            # Door assembly inside the cutout!
            frame_mat = "Alum_Silver" if is_glass else "Concrete_Dark"
            if axis == "Y":
                # Frame jambs & head
                self.box(fixed, a + 0.04, zb + oh * 0.5, t + 0.06, 0.08, oh, frame_mat)
                self.box(fixed, b - 0.04, zb + oh * 0.5, t + 0.06, 0.08, oh, frame_mat)
                self.box(fixed, oc, zb + oh - 0.04, t + 0.06, ow, 0.08, frame_mat)
                if is_open:
                    # Swung-open glass door leaf(s) so camera walks cleanly through the doorway!
                    leaf_w = (ow - 0.16) * (0.5 if is_double else 0.92)
                    hinge_y = a + 0.08
                    self.box(fixed + leaf_w * 0.45, hinge_y + leaf_w * 0.14, zb + (oh - 0.10) * 0.5, leaf_w, 0.06, oh - 0.10, dmat, rot_z=math.radians(15))
                    if is_double:
                        self.box(fixed + leaf_w * 0.45, (b - 0.08) - leaf_w * 0.14, zb + (oh - 0.10) * 0.5, leaf_w, 0.06, oh - 0.10, dmat, rot_z=math.radians(-15))
                else:
                    # Closed room door with vision window + side eye-level silver plaque!
                    self.box(fixed, oc, zb + (oh - 0.08) * 0.5, 0.06, ow - 0.12, oh - 0.08, dmat)
                    self.box(fixed, oc, zb + 1.48, 0.09, 0.34 if not is_double else 0.72, 0.52, "Glass_Dark_Tinted")
                    # Eye-level plaque mounted beside door at z + 1.70m!
                    self.box(fixed + (t * 0.5 + 0.03), b + 0.28, zb + cl.LABEL_EYE_HEIGHT, 0.03, 0.34, 0.22, "Plaque_Silver")
            else:
                self.box(a + 0.04, fixed, zb + oh * 0.5, 0.08, t + 0.06, oh, frame_mat)
                self.box(b - 0.04, fixed, zb + oh * 0.5, 0.08, t + 0.06, oh, frame_mat)
                self.box(oc, fixed, zb + oh - 0.04, ow, t + 0.06, 0.08, frame_mat)
                if is_open:
                    leaf_w = (ow - 0.16) * (0.5 if is_double else 0.92)
                    hinge_x = a + 0.08
                    self.box(hinge_x + leaf_w * 0.14, fixed + leaf_w * 0.45, zb + (oh - 0.10) * 0.5, 0.06, leaf_w, oh - 0.10, dmat, rot_z=math.radians(-15))
                    if is_double:
                        self.box((b - 0.08) - leaf_w * 0.14, fixed + leaf_w * 0.45, zb + (oh - 0.10) * 0.5, 0.06, leaf_w, oh - 0.10, dmat, rot_z=math.radians(15))
                else:
                    self.box(oc, fixed, zb + (oh - 0.08) * 0.5, ow - 0.12, 0.06, oh - 0.08, dmat)
                    self.box(oc, fixed, zb + 1.48, 0.34 if not is_double else 0.72, 0.09, 0.52, "Glass_Dark_Tinted")
                    self.box(b + 0.28, fixed + (t * 0.5 + 0.03), zb + cl.LABEL_EYE_HEIGHT, 0.34, 0.03, 0.22, "Plaque_Silver")
            cur = max(cur, b)
        if e0 > cur + 0.04:
            emit_seg(cur, e0, zb, zb + h, mat, cap=True)

    def palm_tree(self, cx, cy, cz, height=8.5):
        self.box(cx, cy, cz + 0.3, 1.8, 1.8, 0.6, "Concrete_Beige")
        segs = 5
        for i in range(segs):
            z0 = cz + 0.5 + (height - 1.2) * (i / segs)
            z1 = cz + 0.5 + (height - 1.2) * ((i + 1) / segs)
            self.cyl(cx, cy, (z0 + z1) * 0.5, 0.24 - 0.025 * i, (z1 - z0) + 0.08, "Palm_Trunk", segs=8)
        top_z = cz + height - 0.4
        for a in range(8):
            ang = a * (math.pi / 4.0)
            dx, dy = math.cos(ang) * 1.4, math.sin(ang) * 1.4
            self.ramp_box((cx, cy, top_z), (cx + dx, cy + dy, top_z - 0.35), 0.55, 0.14, "Foliage_Green")
            self.ramp_box((cx + dx, cy + dy, top_z - 0.35), (cx + dx * 1.65, cy + dy * 1.65, top_z - 1.35), 0.38, 0.10, "Foliage_Green")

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


def add_ac_unit(mb, x, y, z, rot_z=0.0):
    mb.box(x, y, z, 0.85, 0.35, 0.62, "AC_Unit_White", rot_z=rot_z)
    mb.box(x, y, z, 0.45, 0.37, 0.45, "Metal_Dark", rot_z=rot_z)


def add_building_num_mesh(col, parent_obj, text_str, pos, rot_euler, size=1.05, mat_name="Building_Num_DarkBlue"):
    """Creates a 3D numeral and converts to a mesh with applied transforms so it exports cleanly to GLB."""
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
    # Convert font curve to real mesh & apply transforms for GLB export compatibility
    bpy.ops.object.select_all(action='DESELECT')
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    bpy.ops.object.convert(target='MESH')
    bpy.ops.object.transform_apply(location=False, rotation=True, scale=True)
    return obj


def build_academic_block(binfo, rooms_in_bldg, col_buildings):
    bid = binfo["id"]
    bx, by = binfo["x"], binfo["y"]
    bw, bd = binfo["w"], binfo["d"]
    s = 1.0 if binfo["side"] == "W" else -1.0
    hw, hd = cl.HW, cl.HD
    ov = cl.BUILDING_OVERRIDES.get(bid, {})
    cx_face = bx + s * (hw - 0.15)
    ox_face = bx - s * (hw - 0.15)

    wf0, wf1, cf0, cf1 = cl.get_academic_walls_and_columns(binfo, rooms_in_bldg)

    parent = bpy.data.objects.new(binfo["mesh"], None)
    parent.location = (0.0, 0.0, 0.0)
    col_buildings.objects.link(parent)

    # ==================== FLOOR 0 (ROOFLESS GROUND FLOOR: Z = 0.0 .. 3.85) ====================
    f0 = MeshBuilder(f"{binfo['mesh']}_Floor0")
    tile_g = "Floor_Tile_GlossCream" if ov.get("striped_ground_floor") else "Floor_Interior_Tile"
    f0.box(bx, by, 0.06, bw, bd, 0.12, tile_g)

    if ov.get("striped_ground_floor"):
        for sy_str in (-3.2, 3.2):
            f0.box(bx + s * 0.5, by + sy_str, 0.125, bw - 2.0, 0.22, 0.02, "Floor_Stripe_Dark")

    # Columns (from shared campus_layout.py — ZERO door overlap!)
    for _, cx, cy, sx, sy in cf0:
        f0.box(cx, cy, cl.WALL_H_F0 * 0.5, sx * 0.88, sy * 0.88, cl.WALL_H_F0, "Concrete_Beige")
        f0.box(cx, cy, 0.20, sx, sy, 0.40, "Plinth_White")

    # Perimeter & interior walls with REAL doorway cutouts!
    for w in wf0:
        is_int = "Int" in w["name"] or "Wing" in w["name"]
        f0.wall_from_spec(w, add_wainscot=(is_int and ov.get("ground_wainscot", False)))

    # Courtyard facade details: windows, AC units, notice board, per-building signs
    f0.box(cx_face + s * 0.16, by, 1.75, 0.04, 1.1, 0.95, "Stucco_Cream")
    for sy_sign in (-1, 1):
        f0.box(cx_face + s * 0.03, by + sy_sign * 5.2, 2.25, 0.18, 0.95, 2.15, "Glass_Dark_Tinted")
        add_ac_unit(f0, cx_face + s * 0.30, by + sy_sign * 5.8, 1.55, rot_z=math.pi * 0.5)
    # Outer windows + AC units
    for wy in (-4.4, -1.5, 1.5, 4.4):
        f0.box(ox_face - s * 0.04, by + wy, 2.15, 0.22, 1.15, 2.3, "Glass_Dark_Tinted")
    for ay in (-1.0, 0.0, 1.0):
        add_ac_unit(f0, ox_face - s * 0.28, by + ay, 1.50, rot_z=math.pi * 0.5)

    # Elevator frame alcove tucked neatly inside the lobby center bay (wheelchair landmark!)
    el_x = bx + s * 6.4
    f0.box(el_x, by, 1.30, 0.85, 1.65, 2.60, "Elevator_Steel")
    f0.box(el_x - s * 0.44, by, 1.15, 0.05, 1.15, 2.20, "Alum_Silver")

    # Waiting bench (silver 3-seater metal) in lobby
    f0.box(bx + s * 5.0, by - 4.8, 0.42, 0.55, 1.9, 0.12, "Alum_Silver")

    # Per-building verified video overrides (Ground Floor)
    if ov.get("safety_plaque"):  # B02 Health & Occupational Safety
        f0.box(cx_face + s * 0.18, by + 2.0, 1.70, 0.04, 0.65, 0.45, "Plaque_Silver")
    if ov.get("sbc_storefront"):  # B03 SBC signage
        f0.box(cx_face + s * 0.18, by - 4.8, 2.65, 0.06, 2.0, 0.50, "Sign_White_Board")
    if ov.get("blue_portal_frame"):  # B06 blue portal frame before 603
        f0.box(bx - s * 1.4, by - 2.0, 1.35, 0.25, 0.25, 2.70, "Portal_LightBlue")
        f0.box(bx - s * 1.4, by + 2.0, 1.35, 0.25, 0.25, 2.70, "Portal_LightBlue")
        f0.box(bx - s * 1.4, by, 2.65, 0.25, 4.25, 0.25, "Portal_LightBlue")
    if ov.get("stationery_sign"):  # B07 Thikra Stationery red projecting sign
        f0.box(cx_face + s * 0.72, by + 5.8, 2.85, 1.15, 0.18, 0.55, "Sign_Red_Stationery")
    if ov.get("career_plaque"):  # B10 Career Coordination silver plaque
        f0.box(cx_face + s * 0.18, by - 1.95, 1.65, 0.05, 0.75, 0.55, "Plaque_Silver")
    if ov.get("curved_reception"):  # B10 reception desk & fire extinguisher
        f0.cyl(bx + s * 1.2, by - 4.8, 0.55, 0.95, 1.10, "Door_Wood_Oak", segs=12)
    if ov.get("medical_clinic"):  # B10 Medical Clinic sign above north doorway
        f0.box(bx + 2.5, by + hd + 0.15, 2.85, 1.65, 0.14, 0.45, "Sign_White_Board")
        f0.box(bx + 3.8, by + hd + 0.10, 1.70, 0.72, 0.05, 0.48, "Metal_Dark")
    if ov.get("reg_coop_plaques"):  # B12 Admission & Reg + Coop Training plaques
        f0.box(cx_face + s * 0.18, by - 4.5, 1.70, 0.05, 0.85, 0.65, "Plaque_Silver")
        f0.box(cx_face + s * 0.18, by + 1.95, 1.70, 0.05, 0.85, 0.55, "Plaque_Silver")

    # Small red fire extinguisher mounted beside lobby entrance
    f0.cyl(bx + s * 7.2, by - 1.5, 0.55, 0.09, 0.58, "Fire_Red", segs=8)

    f0.finalize(col_buildings, parent)

    # ==================== FLOOR 1 (100% ROOFLESS UPPER FLOOR: Z = 4.40 .. 8.00) ====================
    f1 = MeshBuilder(f"{binfo['mesh']}_Floor1")
    z1 = cl.FLOOR_Z[2]
    tile_u = ov.get("upper_tile_mat", "Floor_Interior_Tile")
    f1.box(bx, by, z1 - 0.10, bw, bd, 0.20, tile_u)

    # Structural pilasters on Floor 1
    for _, cx, cy, sx, sy in cf1:
        f1.box(cx, cy, z1 + cl.WALL_H_F1 * 0.5, sx, sy, cl.WALL_H_F1, "Concrete_Beige")

    # All Floor 1 walls with REAL cutouts + optional wainscot & dark chair-rail (NO ROOF SLAB, NO CANOPY!)
    u_wain_mat = ov.get("upper_wainscot_mat", "Wainscot_CreamTile")
    for w in wf1:
        is_int = "Int" in w["name"]
        f1.wall_from_spec(w, add_wainscot=(is_int and ov.get("upper_wainscot", False)), wainscot_mat=u_wain_mat)

    # Tall windows along exterior faces
    for wy in (-4.4, -1.6, 1.6, 4.4):
        f1.box(cx_face + s * 0.04, by + wy, z1 + 1.95, 0.20, 1.10, 2.20, "Glass_Dark_Tinted")
        f1.box(ox_face - s * 0.04, by + wy, z1 + 1.95, 0.20, 1.10, 2.20, "Glass_Dark_Tinted")

    # Upper Elevator door landing aligned vertically with Ground Elevator
    f1.box(el_x, by, z1 + 1.30, 0.85, 1.65, 2.60, "Elevator_Steel")
    f1.box(el_x - s * 0.44, by, z1 + 1.15, 0.05, 1.15, 2.20, "Alum_Silver")

    # B10 red fire-hose cabinet inside upper lobby (verified in b10_1028_plaque.jpg)
    if bid == 10:
        f1.box(bx - s * 5.02, by + 3.4, z1 + 1.35, 0.16, 0.65, 0.85, "Fire_Red")

    # B01 Cisco blue "1" graphic poster in upper lobby (verified in zoom b01_127_num.jpg!)
    if ov.get("cisco_graphic"):
        f1.box(bx - s * 5.05, by + 3.6, z1 + 1.90, 0.05, 1.15, 1.15, "Sign_Samsung_Blue")

    # Department plaques on upper exterior portal walls (B05-B10)
    if ov.get("dept_plaque"):
        f1.box(bx + s * 4.5, by + hd + 0.08, z1 + 1.75, 0.80, 0.05, 0.55, "Plaque_Silver")

    f1.finalize(col_buildings, parent)

    # 3D Raised Dark-Blue Building Numerals (courtyard & outer facade — converted to Mesh!)
    num_str = str(bid)
    rot_court = (math.pi * 0.5, 0.0, math.pi * 0.5 if s > 0 else -math.pi * 0.5)
    add_building_num_mesh(col_buildings, parent, num_str, (bx + s * (hw + 0.24), by, 3.35), rot_court, size=1.05)
    rot_outer = (math.pi * 0.5, 0.0, -math.pi * 0.5 if s > 0 else math.pi * 0.5)
    add_building_num_mesh(col_buildings, parent, num_str, (bx - s * (hw + 0.24), by, 2.95), rot_outer, size=1.10)

    return parent


def build_pavilions_and_env(col_buildings, col_env):
    pw0, pw1, pc0, pc1 = cl.get_pavilion_walls_and_columns()
    z1 = cl.FLOOR_Z[2]

    def by_prefix(lst, prefix):
        return [w for w in lst if w["name"].startswith(prefix)]

    # --- Cafeteria (A1) & Talent Club — HOLLOW + ROOFLESS ---
    p_caf = bpy.data.objects.new("Cafeteria", None)
    col_buildings.objects.link(p_caf)
    cf0 = MeshBuilder("Cafeteria_Floor0")
    cf0.box(0.0, -22.0, 0.06, 13.6, 10.2, 0.12, "Floor_Terrazzo")
    for w in by_prefix(pw0, "Caf_F0_"):
        cf0.wall_from_spec(w)
    for sx in (-8.2, 8.2):
        for sy in (-26.4, -17.6):
            cf0.box(sx, sy, 1.92, 0.52, 0.52, cl.WALL_H_F0, "Concrete_Beige")
    cf0.finalize(col_buildings, p_caf)

    cf1 = MeshBuilder("Cafeteria_Floor1")
    cf1.box(0.0, -22.0, z1 - 0.10, 21.4, 13.6, 0.20, "Floor_Terrazzo")
    for w in by_prefix(pw1, "Caf_F1_"):
        cf1.wall_from_spec(w)
    cf1.railing((-10.4, -28.6, z1), (10.4, -28.6, z1), 1.05, "Alum_Silver")
    cf1.railing((-10.4, -15.4, z1), (10.4, -15.4, z1), 1.05, "Alum_Silver")
    cf1.finalize(col_buildings, p_caf)

    # --- Knowledge Hall & Counseling — HOLLOW + ROOFLESS ---
    p_kn = bpy.data.objects.new("Knowledge_Hall", None)
    col_buildings.objects.link(p_kn)
    kf0 = MeshBuilder("Knowledge_Hall_Floor0")
    kf0.box(0.0, 22.0, 0.06, 13.6, 10.2, 0.12, "Floor_Terrazzo")
    for w in by_prefix(pw0, "Know_F0_"):
        kf0.wall_from_spec(w)
    kf0.box(-6.8, 16.4, 1.15, 0.85, 0.18, 2.10, "Sign_White_Board")  # Freestanding directory stand
    kf0.box(-6.8, 16.4, 0.12, 1.00, 0.45, 0.24, "Concrete_Dark")
    for sx in (-8.2, 8.2):
        for sy in (17.6, 26.4):
            kf0.box(sx, sy, 1.92, 0.52, 0.52, cl.WALL_H_F0, "Concrete_Beige")
    kf0.finalize(col_buildings, p_kn)

    kf1 = MeshBuilder("Knowledge_Hall_Floor1")
    kf1.box(0.0, 22.0, z1 - 0.10, 21.4, 13.6, 0.20, "Floor_Terrazzo")
    for w in by_prefix(pw1, "Know_F1_"):
        kf1.wall_from_spec(w)
    kf1.railing((-10.4, 15.4, z1), (10.4, 15.4, z1), 1.05, "Alum_Silver")
    kf1.railing((-10.4, 28.6, z1), (10.4, 28.6, z1), 1.05, "Alum_Silver")
    kf1.finalize(col_buildings, p_kn)

    # --- Library (C1 / Red-Tile C2) — HOLLOW + ROOFLESS (Mashrabiya front balustrade only!) ---
    p_lib = bpy.data.objects.new("Library", None)
    col_buildings.objects.link(p_lib)
    lf0 = MeshBuilder("Library_Floor0")
    lf0.box(0.0, 58.6, 0.06, 15.2, 8.2, 0.12, "Floor_Terrazzo")
    for w in by_prefix(pw0, "Lib_F0_"):
        lf0.wall_from_spec(w)
    for lbl, cx, cy, sx, sy in pc0:
        if lbl.startswith("LibCol"):
            lf0.box(cx, cy, cl.WALL_H_F0 * 0.5, sx, sy, cl.WALL_H_F0, "Concrete_Beige")
    lf0.finalize(col_buildings, p_lib)

    lf1 = MeshBuilder("Library_Floor1")
    # Iconic Red/Terracotta tiled skybridge walkway (Y = 53.0..56.0, X = -10.5..+10.5)
    lf1.box(0.0, 54.4, z1 - 0.10, 21.4, 3.4, 0.20, "Skybridge_Red_Tile")
    lf1.box(0.0, 58.6, z1 - 0.10, 15.2, 6.8, 0.20, "Floor_Interior_Tile")
    for w in by_prefix(pw1, "Lib_F1_"):
        lf1.wall_from_spec(w)
    lf1.box(-1.0, 55.60, z1 + 1.70, 1.25, 0.06, 0.60, "Plaque_Silver")  # C2 silver plaque
    lf1.railing((-10.4, 52.8, z1), (-2.2, 52.8, z1), 1.05, "Railing_White")
    lf1.railing((  2.2, 52.8, z1), (10.4, 52.8, z1), 1.05, "Railing_White")
    lf1.finalize(col_buildings, p_lib)

    # ==================== CAMPUS ENVIRONMENT (STAIRS, COURTYARDS, SKYBRIDGES — ROOFLESS!) ====================
    p_env = bpy.data.objects.new("Campus_Environment", None)
    col_env.objects.link(p_env)
    e0 = MeshBuilder("Campus_Environment_Floor0")

    e0.box(0.0, 0.0, -0.20, 128.0, 176.0, 0.24, "Asphalt_Road")
    e0.box(0.0, 0.0, -0.04, 76.0, 146.0, 0.12, "Paver_Grey")
    e0.box(-9.2, 0.0, 0.03, 3.0, 128.0, 0.05, "Floor_Terrazzo")
    e0.box( 9.2, 0.0, 0.03, 3.0, 128.0, 0.05, "Floor_Terrazzo")
    e0.box(-31.0, 0.0, 0.02, 7.0, 136.0, 0.04, "Paver_Tan")
    e0.box( 31.0, 0.0, 0.02, 8.0, 136.0, 0.04, "Paver_Tan")

    # Colonnade columns (CLEAR of walkways!)
    for lbl, cx, cy, sx, sy in pc0:
        if lbl.startswith("InnerCol"):
            e0.box(cx, cy, cl.WALL_H_F0 * 0.5, sx * 0.85, sy * 0.85, cl.WALL_H_F0, "Concrete_Beige")
            e0.box(cx, cy, 0.20, sx, sy, 0.40, "Plinth_White")
        elif lbl.startswith("OuterCol"):
            e0.box(cx, cy, cl.WALL_H_F0 * 0.5, sx * 0.80, sy * 0.80, cl.WALL_H_F0, "Concrete_Beige")
            e0.box(cx, cy, 0.25, sx, sy, 0.50, "Plinth_White")

    # Mid-link modules (FAB LAB + symmetrical link, HOLLOW with open door!)
    for w in by_prefix(pw0, "MidLink_"):
        e0.wall_from_spec(w)
    e0.box(10.70, 0.95, 1.70, 0.06, 1.15, 1.15, "Sign_White_Board")  # FAB LAB logo board

    # Courtyard A (South Palm Plaza + 3-level Yellow Tower Stair)
    for tx in (-4.5, 4.5):
        for ty in (-52.5, -56.5):
            e0.box(tx, ty, 0.04, 3.2, 3.0, 0.06, "Turf_Green")
    e0.palm_tree(-4.5, -54.0, 0.0, 9.5)
    e0.palm_tree( 4.5, -54.0, 0.0, 9.5)
    build_tower_stair_2lvl(e0, 0.0, -58.8, face_dir=1, yellow_mid=True, rail_mat="Railing_White")

    # Courtyard B (Palm Courtyard 02 <-> 11)
    e0.box(0.0, -33.5, 0.04, 13.8, 11.5, 0.06, "Turf_Green")
    e0.palm_tree(-2.8, -32.5, 0.0, 10.0)

    # Courtyard C (Central Lawn 03/04 <-> 10/09)
    e0.box(0.0, -7.5, 0.04, 13.8, 12.0, 0.06, "Turf_Green")
    e0.box(0.0,  7.5, 0.04, 13.8, 12.0, 0.06, "Turf_Green")
    e0.box(0.0,  0.0, 0.06, 15.2, 3.2, 0.08, "Paver_Tan")
    e0.box(0.0, -1.65, 0.12, 14.5, 0.22, 0.18, "Curb_Yellow")
    e0.box(0.0,  1.65, 0.12, 14.5, 0.22, 0.18, "Curb_Yellow")

    # Comms Lattice Tower in B09-B10 East pocket
    tx, ty = 23.0, 0.0
    e0.box(tx, ty, 0.25, 2.0, 2.0, 0.50, "Concrete_Beige")
    for lvl in range(6):
        lz = 0.5 + lvl * 2.2
        col_m = "Metal_Dark" if lvl % 2 == 0 else "Tower_Steel_Yellow"
        for ox in (-0.65, 0.65):
            for oy in (-0.65, 0.65):
                e0.box(tx + ox, ty + oy, lz + 1.1, 0.10, 0.10, 2.2, col_m)
        e0.box(tx, ty, lz + 2.15, 1.4, 1.4, 0.08, col_m)
    e0.tree(19.6, 1.5, 0.0, height=6.8, crown_r=2.5)

    # Courtyard D (Fountain Patio 05 <-> 08)
    e0.box(0.0, 33.0, 0.04, 13.8, 13.0, 0.06, "Turf_Green")
    e0.box(0.0, 31.5, 0.45, 3.2, 3.2, 0.90, "Concrete_Dark")
    e0.box(0.0, 31.5, 0.88, 2.7, 2.7, 0.12, "Water_Fountain")
    e0.palm_tree(0.0, 36.2, 0.0, 9.8)

    # Courtyard E (North Library Courtyard 06 <-> 07 + White Tower Stair)
    e0.palm_tree(-4.5, 49.5, 0.0, 9.5)
    build_tower_stair_2lvl(e0, 0.0, 53.6, face_dir=-1, yellow_mid=False, rail_mat="Railing_White")

    # 4 X-Shaped Butterfly Stairs + 2 Dog-leg Stairs + 2 Pavilion Switchback Stairs
    for bx_s, by_s in ((-18.5, -22.0), (-18.5, 22.0), (18.5, 22.0), (18.5, -22.0)):
        build_butterfly_x_stair(e0, bx_s, by_s)
    build_dogleg_stair(e0, -21.5, 44.0, dir_x=1.0)
    build_dogleg_stair(e0,  21.5, 44.0, dir_x=-1.0)
    # Cafeteria & Knowledge Hall switchback stairs
    e0.box(8.3, -23.0, 2.12, 3.0, 1.5, 0.18, "Concrete_Beige")
    e0.stair_flight((7.6, -27.5, 0.0), (7.6, -23.5, 2.2), width=1.35, steps=8)
    e0.stair_flight((9.0, -23.5, 2.2), (9.0, -27.5, 4.4), width=1.35, steps=8)
    e0.box(8.3,  21.0, 2.12, 3.0, 1.5, 0.18, "Concrete_Beige")
    e0.stair_flight((7.6,  16.5, 0.0), (7.6,  20.5, 2.2), width=1.35, steps=8)
    e0.stair_flight((9.0,  20.5, 2.2), (9.0,  16.5, 4.4), width=1.35, steps=8)

    # Mosque (East Side) & Blue Main Auditorium (West Side)
    mx, my = 45.0, 22.0
    e0.box(mx, my, 3.2, 13.0, 15.0, 6.4, "Brick_Pink")
    e0.box(mx - 5.5, my - 6.0, 8.8, 2.5, 2.5, 17.6, "Stucco_Cream")
    e0.sphere(mx - 5.5, my - 6.0, 18.2, 1.25, "Mosque_Turquoise", segs=12, rings=8)
    e0.cyl(mx - 5.5, my - 6.0, 19.8, 0.08, 1.2, "Alum_Silver", segs=8)

    ax, ay = -48.0, -44.0
    e0.box(ax, ay, 4.4, 15.0, 24.0, 8.8, "Blue_Auditorium")
    e0.box(ax + 7.6, ay, 2.5, 0.30, 7.5, 4.6, "Glass_Entrance_Lit")

    for py in (-58, -42, -26, -10, 6, 22, 38, 54):
        e0.palm_tree(-34.5, py, 0.0, 9.2)

    e0.finalize(col_env, p_env)

    # ==================== FLOOR 1 SKYBRIDGES (100% ROOFLESS!) ====================
    e1 = MeshBuilder("Campus_Environment_Floor1")
    for lbl, cx, cy, sx, sy in pc1:
        if lbl.startswith("OuterCol"):
            e1.box(cx, cy, z1 + cl.WALL_H_F1 * 0.5, sx, sy, cl.WALL_H_F1, "Concrete_Beige")

    # South twin cross-promenade bridges (01-02 w/ Samsung Banner & 11-12)
    for sx_b, samsung in ((-15.5, True), (15.5, False)):
        e1.box(sx_b, -44.0, z1 - 0.10, 9.2, 8.4, 0.20, "Floor_Terrazzo")
        e1.railing((sx_b - 4.5, -48.0, z1), (sx_b - 4.5, -40.0, z1), 1.05, "Alum_Silver")
        e1.railing((sx_b + 4.5, -48.0, z1), (sx_b + 4.5, -40.0, z1), 1.05, "Alum_Silver")
        if samsung:
            e1.box(sx_b - 4.62, -44.0, z1 + 0.60, 0.08, 6.2, 1.15, "Sign_Samsung_Blue")

    # South open gallery bridge (01 <-> 12, Room 1229!)
    e1.box(0.0, -59.5, z1 - 0.10, 21.4, 4.4, 0.20, "Floor_Terrazzo")
    e1.railing((-10.4, -57.4, z1), (-2.2, -57.4, z1), 1.05, "Alum_Silver")
    e1.railing((  2.2, -57.4, z1), (10.4, -57.4, z1), 1.05, "Alum_Silver")
    for w in by_prefix(pw1, "SouthGallery_"):
        e1.wall_from_spec(w)

    # 4 open stair-bridge decks above Butterfly X-Stairs
    for bx_s, by_s in ((-15.5, -22.0), (-15.5, 22.0), (15.5, 22.0), (15.5, -22.0)):
        e1.box(bx_s, by_s, z1 - 0.10, 11.4, 8.4, 0.20, "Floor_Terrazzo")
        e1.railing((bx_s - 5.6, by_s - 4.0, z1), (bx_s - 5.6, by_s + 4.0, z1), 1.05, "Alum_Silver")
        e1.railing((bx_s + 5.6, by_s - 4.0, z1), (bx_s + 5.6, by_s + 4.0, z1), 1.05, "Alum_Silver")

    # Mid-wing open balconies (03-04 and 09-10 above FAB LAB)
    for bx_m, s_m in ((-13.8, 1.0), (13.8, -1.0)):
        e1.box(bx_m, 0.0, z1 - 0.10, 6.8, 8.4, 0.20, "Floor_Terrazzo")
        e1.railing((bx_m + s_m * 3.25, -4.0, z1), (bx_m + s_m * 3.25, 4.0, z1), 1.05, "Alum_Silver")

    # Enclosed Glass-Walled Office Skybridges (05-06 and 07-08, ROOFLESS + real open portals!)
    for sx_b in (-15.5, 15.5):
        e1.box(sx_b, 44.0, z1 - 0.10, 7.6, 8.4, 0.20, "Floor_Interior_Tile")
    for w in by_prefix(pw1, "BridgeOffice_"):
        e1.wall_from_spec(w)

    # Twin parallel courtyard skybridges (Y = 42.3 & 45.7) + N-S balcony deck connecting to C2 Red Bridge
    for by_twin in (42.3, 45.7):
        e1.box(0.0, by_twin, z1 - 0.10, 23.6, 2.4, 0.20, "Floor_Terrazzo")
        e1.railing((-11.6, by_twin - 1.15, z1), (11.6, by_twin - 1.15, z1), 1.05, "Alum_Silver")
        e1.railing((-11.6, by_twin + 1.15, z1), (11.6, by_twin + 1.15, z1), 1.05, "Alum_Silver")
    for sx_l in (-9.5, 9.5):
        e1.box(sx_l, 49.2, z1 - 0.10, 2.6, 10.6, 0.20, "Floor_Terrazzo")

    e1.finalize(col_env, p_env)


def build_butterfly_x_stair(mb, cx, cy, z0=0.0, z1=4.4):
    zm = (z0 + z1) * 0.5
    mb.box(cx, cy, zm - 0.08, 3.6, 2.4, 0.18, "Concrete_Beige")
    mb.cyl(cx - 1.3, cy, (z0 + zm) * 0.5, 0.14, zm - z0, "Plinth_White", segs=10)
    mb.cyl(cx + 1.3, cy, (z0 + zm) * 0.5, 0.14, zm - z0, "Plinth_White", segs=10)
    mb.stair_flight((cx - 4.4, cy - 0.65, z0), (cx - 1.6, cy - 0.65, zm), width=1.25, steps=8)
    mb.stair_flight((cx + 4.4, cy + 0.65, z0), (cx + 1.6, cy + 0.65, zm), width=1.25, steps=8)
    mb.stair_flight((cx - 1.6, cy + 0.65, zm), (cx - 4.4, cy + 0.65, z1), width=1.25, steps=8)
    mb.stair_flight((cx + 1.6, cy - 0.65, zm), (cx + 4.4, cy - 0.65, z1), width=1.25, steps=8)


def build_tower_stair_2lvl(mb, cx, cy, face_dir=-1, yellow_mid=False, rail_mat="Railing_White"):
    z0, zm1, z1 = 0.0, 2.2, 4.4
    d = face_dir
    for sx in (-1.85, 1.85):
        for sy in (0.2, 3.2):
            mb.cyl(cx + sx, cy + d * sy, z1 * 0.5, 0.14, z1, "Plinth_White", segs=10)
    mb.box(cx, cy + d * 3.1, zm1 - 0.08, 3.8, 1.5, 0.18, "Concrete_Beige")
    mb.railing((cx - 1.85, cy + d * 3.8, zm1), (cx + 1.85, cy + d * 3.8, zm1), 1.0, rail_mat)
    mb.stair_flight((cx - 0.95, cy, z0), (cx - 0.95, cy + d * 2.5, zm1), width=1.45, steps=8, rail_mat=rail_mat)
    mb.stair_flight((cx + 0.95, cy + d * 2.5, zm1), (cx + 0.95, cy, z1), width=1.45, steps=8,
                    tread_mat="Stair_Yellow_Tread" if yellow_mid else "Concrete_Dark", rail_mat=rail_mat)


def build_dogleg_stair(mb, cx, cy, dir_x=1.0):
    z0, zm, z1 = 0.0, 2.2, 4.4
    mb.box(cx, cy, zm - 0.08, 2.4, 3.2, 0.18, "Concrete_Beige")
    mb.stair_flight((cx - dir_x * 3.4, cy - 0.8, z0), (cx - dir_x * 0.8, cy - 0.8, zm), width=1.35, steps=8)
    mb.stair_flight((cx - dir_x * 0.8, cy + 0.8, zm), (cx - dir_x * 3.4, cy + 0.8, z1), width=1.35, steps=8)


def build_editor_eye_level_labels(col_root):
    """Blender-only vertical eye-level labels (z + 1.70m) excluded from GLB export."""
    col_f0 = get_or_create_collection("Room_Labels_Editor_F0", col_root)
    col_f1 = get_or_create_collection("Room_Labels_Editor_F1", col_root)
    for r in DATA["rooms"]:
        lx, ly, lz = r["labelPos"]
        nx, ny = r["doorNormal"]
        yaw = math.atan2(ny, nx) + math.pi * 0.5
        curve = bpy.data.curves.new(type="FONT", name=f"Lbl_{r['rawNumber']}")
        curve.body = r["rawNumber"]
        curve.size = 0.36
        curve.extrude = 0.015
        curve.align_x = 'CENTER'
        curve.align_y = 'CENTER'
        obj = bpy.data.objects.new(f"Room_{r['rawNumber']}", curve)
        obj.location = (lx, ly, lz)
        obj.rotation_euler = (math.pi * 0.5, 0.0, yaw)
        obj.data.materials.append(MATS["Plaque_Glow_Cyan"])
        (col_f0 if r["floor"] == 0 else col_f1).objects.link(obj)


def setup_lighting_and_camera(col_env):
    sun_data = bpy.data.lights.new(name="Jeddah_Sun", type='SUN')
    sun_data.energy = 4.2
    sun_data.color = (1.0, 0.96, 0.88)
    sun_obj = bpy.data.objects.new(name="Jeddah_Sun", object_data=sun_data)
    sun_obj.rotation_euler = (math.radians(48), math.radians(18), math.radians(32))
    col_env.objects.link(sun_obj)

    if bpy.context.scene.world is None:
        bpy.context.scene.world = bpy.data.worlds.new("Campus_World")
    w = bpy.context.scene.world
    w.use_nodes = True
    bg = next((n for n in w.node_tree.nodes if n.type == "BACKGROUND"), None)
    if bg:
        bg.inputs["Color"].default_value = (0.58, 0.76, 0.95, 1.0)
        bg.inputs["Strength"].default_value = 0.85

    cam_data = bpy.data.cameras.new("Campus_Camera")
    cam_data.lens = 32.0
    cam_data.clip_end = 500.0
    cam_obj = bpy.data.objects.new("Campus_Camera", cam_data)
    cam_obj.location = (65.0, -95.0, 58.0)
    direction = Vector((0.0, 0.0, 4.0)) - cam_obj.location
    cam_obj.rotation_euler = direction.to_track_quat('-Z', 'Y').to_euler()
    col_env.objects.link(cam_obj)
    bpy.context.scene.camera = cam_obj


def main():
    clear_scene()
    build_materials()

    col_buildings = get_or_create_collection("Campus_Buildings")
    col_env = get_or_create_collection("Campus_Environment")
    col_labels = get_or_create_collection("Room_Labels_Editor")

    rooms_by_bldg = {}
    for r in DATA["rooms"]:
        rooms_by_bldg.setdefault(r["buildingId"], []).append(r)

    for b in DATA["buildings"]:
        if b["id"] <= 12:
            build_academic_block(b, rooms_by_bldg.get(b["id"], []), col_buildings)
    build_pavilions_and_env(col_buildings, col_env)
    build_editor_eye_level_labels(col_labels)
    setup_lighting_and_camera(col_env)

    # Apply transforms on every exported mesh so Scale=1, Rot=0
    export_objs = [o for o in bpy.data.objects if o.type == 'MESH' and not o.name.startswith("Room_")]
    bpy.ops.object.select_all(action='DESELECT')
    for o in export_objs:
        o.select_set(True)
    if export_objs:
        bpy.context.view_layer.objects.active = export_objs[0]
        bpy.ops.object.transform_apply(location=False, rotation=True, scale=True)

    meshes = [o for o in bpy.data.objects if o.type == 'MESH']
    total_verts = sum(len(o.data.vertices) for o in meshes)
    total_faces = sum(len(o.data.polygons) for o in meshes)
    print(f"ROOFLESS REBUILD COMPLETE! Meshes={len(meshes)}, Verts={total_verts}, Faces={total_faces}")


main()
