import bpy
import bmesh
import math
import json
import heapq
import os
from mathutils import Vector, Matrix

GROUND_TRUTH_PATH = r"c:\Users\acer\antigravity\Wajehni3D\campus_ground_truth.json"

_CACHE = {"data": None, "adj": None, "rooms_by_id": None}

def load_campus_data():
    if _CACHE["data"] is not None:
        return _CACHE["data"]
    # Try packed text datablock first so .blend works standalone anywhere
    if "campus_ground_truth.json" in bpy.data.texts:
        raw = bpy.data.texts["campus_ground_truth.json"].as_string()
        data = json.loads(raw)
    else:
        with open(GROUND_TRUTH_PATH, "r", encoding="utf-8") as f:
            data = json.load(f)
    _CACHE["data"] = data
    _CACHE["rooms_by_id"] = {r["id"]: r for r in data["rooms"]}
    return data

def build_adj(data, wheelchair_only=False):
    adj = {nid: [] for nid in data["graph"]["nodes"]}
    for e in data["graph"]["edges"]:
        if wheelchair_only and not e.get("wheelchair", True):
            continue
        adj[e["from"]].append((e["to"], e["cost"], e))
        adj[e["to"]].append((e["from"], e["cost"], e))
    return adj

def shortest_path(start_room_id, dest_room_id, wheelchair_only=False):
    data = load_campus_data()
    nodes = data["graph"]["nodes"]
    adj = build_adj(data, wheelchair_only)
    if start_room_id not in nodes or dest_room_id not in nodes:
        return None
    pq = [(0.0, start_room_id)]
    dist = {start_room_id: 0.0}
    prev = {}
    while pq:
        d, u = heapq.heappop(pq)
        if u == dest_room_id:
            break
        if d > dist.get(u, 1e18):
            continue
        for v, cost, edge in adj[u]:
            nd = d + cost
            if nd < dist.get(v, 1e18):
                dist[v] = nd
                prev[v] = (u, edge)
                heapq.heappush(pq, (nd, v))
    if dest_room_id not in dist:
        return None
    path_nodes = []
    path_edges = []
    cur = dest_room_id
    while cur in prev:
        u, edge = prev[cur]
        path_nodes.append(cur)
        path_edges.append(edge)
        cur = u
    path_nodes.append(start_room_id)
    path_nodes.reverse()
    path_edges.reverse()
    total_m = sum(e["distance"] for e in path_edges)
    return {
        "nodes": [nodes[n] for n in path_nodes],
        "edges": path_edges,
        "total_meters": round(total_m, 1),
        "est_seconds": max(10, int(total_m / 1.25)),
        "start_room": _CACHE["rooms_by_id"][start_room_id],
        "dest_room": _CACHE["rooms_by_id"][dest_room_id],
    }

def get_or_make_nav_mat(name, rgba, emit_strength=3.5):
    if name in bpy.data.materials:
        return bpy.data.materials[name]
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    mat.diffuse_color = rgba
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = 0.2
    if "Emission Color" in bsdf.inputs:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit_strength
    return mat

def clear_nav_collection():
    if "Wajehni_Navigation" in bpy.data.collections:
        col = bpy.data.collections["Wajehni_Navigation"]
        for obj in list(col.objects):
            bpy.data.objects.remove(obj, do_unlink=True)
    else:
        col = bpy.data.collections.new("Wajehni_Navigation")
        bpy.context.scene.collection.children.link(col)
    return col

def build_3d_route_visuals(route):
    col = clear_nav_collection()
    mat_path  = get_or_make_nav_mat("Nav_Glow_Cyan",    (0.0, 0.92, 1.0, 1.0), 4.5)
    mat_start = get_or_make_nav_mat("Nav_Glow_Start",   (0.15, 0.55, 1.0, 1.0), 5.0)
    mat_dest  = get_or_make_nav_mat("Nav_Glow_Emerald", (0.05, 1.0, 0.45, 1.0), 6.0)
    mat_arrow = get_or_make_nav_mat("Nav_Glow_Gold",    (1.0, 0.78, 0.08, 1.0), 4.5)

    # Assemble complete 3D polyline starting at exact Start Door -> waypoints -> exact Dest Door
    pts = []
    start_door = route["start_room"]["doorPos"]
    dest_door = route["dest_room"]["doorPos"]
    pts.append(Vector((start_door[0], start_door[1], start_door[2] + 0.55)))
    for nd in route["nodes"]:
        p = Vector((nd["pos"][0], nd["pos"][1], nd["pos"][2] + 0.55))
        if (p - pts[-1]).length > 0.25:
            pts.append(p)
    p_end = Vector((dest_door[0], dest_door[1], dest_door[2] + 0.55))
    if (p_end - pts[-1]).length > 0.25:
        pts.append(p_end)

    # 1. Glowing 3D Beveled Route Curve Tube
    crv = bpy.data.curves.new("Wajehni_Route_Curve", type='CURVE')
    crv.dimensions = '3D'
    crv.bevel_depth = 0.24
    crv.bevel_resolution = 4
    crv.fill_mode = 'FULL'
    spline = crv.splines.new('POLY')
    spline.points.add(len(pts) - 1)
    for i, pt in enumerate(pts):
        spline.points[i].co = (pt.x, pt.y, pt.z, 1.0)
    crv.materials.append(mat_path)
    route_obj = bpy.data.objects.new("Wajehni_Nav_Path", crv)
    route_obj.show_in_front = True
    col.objects.link(route_obj)

    # 2. Directional 3D Chevrons / Arrows along every segment!
    bm = bmesh.new()
    for i in range(len(pts) - 1):
        a, b = pts[i], pts[i + 1]
        seg = b - a
        L = seg.length
        if L < 1.8:
            continue
        n_arrows = max(1, int(L / 6.5))
        fwd = seg.normalized()
        rot = fwd.to_track_quat('Z', 'Y').to_matrix().to_4x4()
        for k in range(1, n_arrows + 1):
            t = k / (n_arrows + 1)
            pos = a.lerp(b, t) + Vector((0, 0, 0.35))
            res = bmesh.ops.create_cone(bm, cap_ends=True, segments=6, radius1=0.45, radius2=0.01, depth=1.15)
            bmesh.ops.transform(bm, matrix=Matrix.Translation(pos) @ rot, verts=res["verts"])
    arr_mesh = bpy.data.meshes.new("Wajehni_Route_Arrows")
    bm.to_mesh(arr_mesh)
    bm.free()
    arr_mesh.materials.append(mat_arrow)
    arr_obj = bpy.data.objects.new("Wajehni_Route_Arrows", arr_mesh)
    arr_obj.show_in_front = True
    col.objects.link(arr_obj)

    # 3. Start Pin (Blue Beacon Pillar + Floating Ring) & Destination Pin (Emerald Beacon + Glowing Door Marker)
    def make_beacon(name, pos, mat, tall=11.5):
        b = bmesh.new()
        res1 = bmesh.ops.create_cone(b, cap_ends=True, segments=18, radius1=1.1, radius2=1.1, depth=0.18)
        bmesh.ops.transform(b, matrix=Matrix.Translation((pos[0], pos[1], pos[2] + 0.14)), verts=res1["verts"])
        res2 = bmesh.ops.create_cone(b, cap_ends=True, segments=12, radius1=0.22, radius2=0.08, depth=tall)
        bmesh.ops.transform(b, matrix=Matrix.Translation((pos[0], pos[1], pos[2] + tall * 0.5)), verts=res2["verts"])
        res3 = bmesh.ops.create_uvsphere(b, u_segments=12, v_segments=8, radius=1.15)
        bmesh.ops.transform(b, matrix=Matrix.Translation((pos[0], pos[1], pos[2] + tall + 0.8)), verts=res3["verts"])
        m = bpy.data.meshes.new(name)
        b.to_mesh(m)
        b.free()
        m.materials.append(mat)
        o = bpy.data.objects.new(name, m)
        o.show_in_front = True
        col.objects.link(o)
        return o

    make_beacon("Wajehni_Start_Pin", start_door, mat_start, tall=11.5 - start_door[2])
    make_beacon("Wajehni_Dest_Pin",  dest_door,  mat_dest,  tall=12.5 - dest_door[2])

    # 4. Animated First-Person Walkthrough Camera along exact 3D route (eye level +1.65m above floor!)
    cam_data = bpy.data.cameras.new("Wajehni_Walkthrough_Cam")
    cam_data.lens = 24.0
    cam_data.clip_start = 0.1
    cam_data.clip_end = 400.0
    cam_obj = bpy.data.objects.new("Wajehni_Walkthrough_Cam", cam_data)
    col.objects.link(cam_obj)

    # Sample cumulative distance along polyline
    cum = [0.0]
    for i in range(1, len(pts)):
        cum.append(cum[-1] + (pts[i] - pts[i - 1]).length)
    total_len = max(cum[-1], 1.0)
    total_frames = max(90, min(360, int(total_len * 2.4)))
    bpy.context.scene.frame_start = 1
    bpy.context.scene.frame_end = total_frames
    bpy.context.scene.frame_current = 1

    def sample_at(s_dist):
        s_dist = max(0.0, min(total_len, s_dist))
        for i in range(len(cum) - 1):
            if cum[i] <= s_dist <= cum[i + 1]:
                seg_l = max(cum[i + 1] - cum[i], 1e-5)
                t = (s_dist - cum[i]) / seg_l
                return pts[i].lerp(pts[i + 1], t)
        return pts[-1]

    n_keys = max(12, min(60, len(pts) * 3))
    for ki in range(n_keys + 1):
        frac = ki / n_keys
        frame = int(1 + frac * (total_frames - 1))
        pos = sample_at(frac * total_len)
        look = sample_at(min(total_len, frac * total_len + 3.5))
        if (look - pos).length < 0.2:
            look = Vector((dest_door[0], dest_door[1], dest_door[2] + 1.5))
        cam_pos = Vector((pos.x, pos.y, pos.z + 1.15))  # 0.55 + 1.15 = 1.70m eye level
        look_pos = Vector((look.x, look.y, look.z + 1.05))
        cam_obj.location = cam_pos
        cam_obj.rotation_euler = (look_pos - cam_pos).to_track_quat('-Z', 'Y').to_euler()
        cam_obj.keyframe_insert(data_path="location", frame=frame)
        cam_obj.keyframe_insert(data_path="rotation_euler", frame=frame)

    return route_obj, cam_obj

# ==============================================================================
# BLENDER N-PANEL UI (Sidebar -> "Wajehni 3D" Tab)
# ==============================================================================
def _building_enum_items(self, context):
    data = load_campus_data()
    items = [("ALL", "الكل - جميع المباني (146 موقع)", "عرض كل القاعات والمرافق")]
    for b in data["buildings"]:
        items.append((str(b["id"]), f"{b['shortAr']} | {b['deptEn']}", b["nameAr"]))
    return items

def _room_enum_items(bldg_filter):
    data = load_campus_data()
    items = []
    for r in data["rooms"]:
        if bldg_filter != "ALL" and str(r["buildingId"]) != bldg_filter:
            continue
        flr_tag = "G" if r["floor"] == 0 else "F1"
        lbl = f"[{r['rawNumber']}] {r['nameEn']} ({flr_tag})"
        items.append((r["id"], lbl, f"{r['nameAr']} - {r['buildingNameAr']} - {r['floorLabelAr']}"))
    if not items:
        r0 = data["rooms"][0]
        items.append((r0["id"], r0["nameEn"], r0["nameAr"]))
    return items

def _start_room_items(self, context):
    return _room_enum_items(self.start_building_filter)

def _dest_room_items(self, context):
    return _room_enum_items(self.dest_building_filter)

class WajehniNavProps(bpy.types.PropertyGroup):
    start_building_filter: bpy.props.EnumProperty(name="مبنى الانطلاق", items=_building_enum_items)
    start_room_id: bpy.props.EnumProperty(name="موقعي الحالي", items=_start_room_items)
    dest_building_filter: bpy.props.EnumProperty(name="مبنى الوجهة", items=_building_enum_items)
    dest_room_id: bpy.props.EnumProperty(name="الوجهة", items=_dest_room_items)
    wheelchair_only: bpy.props.BoolProperty(name="مسار ذوي الإعاقة (المصاعد فقط)", default=False)
    active_summary: bpy.props.StringProperty(name="Summary", default="اختر موقعك الحالي والوجهة ثم اضغط بدء التوجيه")
    active_steps_json: bpy.props.StringProperty(name="Steps", default="[]")

class WAJEHNI_OT_StartNavigation(bpy.types.Operator):
    bl_idname = "wajehni.start_navigation"
    bl_label = "بدء التوجيه (Start Navigation)"
    bl_description = "حساب أقصر مسار ثلاثي الأبعاد من موقعك الحالي إلى القاعة الوجهة ورسم المسار المضيء"

    def execute(self, context):
        props = context.scene.wajehni_nav
        if props.start_room_id == props.dest_room_id:
            self.report({'WARNING'}, "موقعك الحالي والوجهة متطابقان! اختر وجهة مختلفة.")
            return {'CANCELLED'}
        route = shortest_path(props.start_room_id, props.dest_room_id, props.wheelchair_only)
        if route is None:
            self.report({'ERROR'}, "تعذر إيجاد مسار بين النقطتين.")
            return {'CANCELLED'}
        build_3d_route_visuals(route)
        s_r = route["start_room"]
        d_r = route["dest_room"]
        mins = max(1, round(route["est_seconds"] / 60.0))
        props.active_summary = f"{s_r['rawNumber']} -> {d_r['rawNumber']} | {route['total_meters']}m (~{mins} min)"
        steps_list = [f"1. Start: {s_r['nameEn']} ({s_r['buildingNameAr']})"]
        idx = 2
        last_lbl = ""
        for e in route["edges"]:
            if e["labelAr"] != last_lbl:
                steps_list.append(f"{idx}. {e['labelAr']} ({e['distance']}m)")
                last_lbl = e["labelAr"]
                idx += 1
        steps_list.append(f"{idx}. Arrived: {d_r['nameEn']} ({d_r['positionDescAr']})")
        props.active_steps_json = json.dumps(steps_list, ensure_ascii=False)
        self.report({'INFO'}, f"Route ready: {props.active_summary}")
        return {'FINISHED'}

class WAJEHNI_OT_PlayWalkthrough(bpy.types.Operator):
    bl_idname = "wajehni.play_walkthrough"
    bl_label = "تشغيل جولة الكاميرا (Play 3D Walk)"
    def execute(self, context):
        cam = bpy.data.objects.get("Wajehni_Walkthrough_Cam")
        if cam is None:
            self.report({'WARNING'}, "اضغط 'بدء التوجيه' أولاً لإنشاء المسار.")
            return {'CANCELLED'}
        context.scene.camera = cam
        context.scene.frame_current = 1
        for area in context.screen.areas:
            if area.type == 'VIEW_3D':
                area.spaces.active.region_3d.view_perspective = 'CAMERA'
        bpy.ops.screen.animation_play()
        return {'FINISHED'}

class WAJEHNI_OT_OverviewCam(bpy.types.Operator):
    bl_idname = "wajehni.overview_cam"
    bl_label = "النظرة الشاملة (Campus Overview)"
    def execute(self, context):
        if bpy.context.screen.is_animation_playing:
            bpy.ops.screen.animation_play()
        cam = bpy.data.objects.get("Campus_Camera")
        if cam:
            context.scene.camera = cam
        return {'FINISHED'}

class WAJEHNI_OT_ClearRoute(bpy.types.Operator):
    bl_idname = "wajehni.clear_route"
    bl_label = "مسح المسار (Clear Route)"
    def execute(self, context):
        clear_nav_collection()
        context.scene.wajehni_nav.active_summary = "تم مسح المسار"
        context.scene.wajehni_nav.active_steps_json = "[]"
        return {'FINISHED'}

class WAJEHNI_OT_IsolateFloor(bpy.types.Operator):
    bl_idname = "wajehni.isolate_floor"
    bl_label = "عزل الطابق"
    floor_mode: bpy.props.StringProperty(default="ALL")
    def execute(self, context):
        for obj in bpy.data.objects:
            if obj.name.endswith("_Floor0"):
                obj.hide_viewport = (self.floor_mode == "F1")
            elif obj.name.endswith("_Floor1"):
                obj.hide_viewport = (self.floor_mode == "F0")
        for cname, hide_flag in [("Room_Labels_Editor_F0", self.floor_mode == "F1"),
                                 ("Room_Labels_Editor_F1", self.floor_mode == "F0")]:
            if cname in bpy.data.collections:
                bpy.data.collections[cname].hide_viewport = hide_flag
        return {'FINISHED'}

class WAJEHNI_PT_NavigationPanel(bpy.types.Panel):
    bl_label = "Wajehni 3D - نظام التوجيه"
    bl_idname = "WAJEHNI_PT_navigation"
    bl_space_type = 'VIEW_3D'
    bl_region_type = 'UI'
    bl_category = 'Wajehni 3D'

    def draw(self, context):
        layout = self.layout
        props = context.scene.wajehni_nav

        # Current Location Box
        box1 = layout.box()
        box1.label(text="1. Current Location (موقعي الحالي):", icon='TRACKING')
        box1.prop(props, "start_building_filter", text="Building")
        box1.prop(props, "start_room_id", text="Room")

        # Destination Box
        box2 = layout.box()
        box2.label(text="2. Destination (الوجهة):", icon='PINNED')
        box2.prop(props, "dest_building_filter", text="Building")
        box2.prop(props, "dest_room_id", text="Room")

        layout.prop(props, "wheelchair_only")

        row = layout.row(align=True)
        row.scale_y = 1.4
        row.operator("wajehni.start_navigation", icon='PLAY')

        row2 = layout.row(align=True)
        row2.operator("wajehni.play_walkthrough", icon='CAMERA_DATA')
        row2.operator("wajehni.clear_route", icon='TRASH')

        layout.operator("wajehni.overview_cam", icon='VIEW3D')

        # Floor Isolation Controls
        fbox = layout.box()
        fbox.label(text="Floor View (عزل الطوابق):", icon='MOD_ARRAY')
        frow = fbox.row(align=True)
        op_all = frow.operator("wajehni.isolate_floor", text="All")
        op_all.floor_mode = "ALL"
        op_f0 = frow.operator("wajehni.isolate_floor", text="Ground (0)")
        op_f0.floor_mode = "F0"
        op_f1 = frow.operator("wajehni.isolate_floor", text="Upper (1)")
        op_f1.floor_mode = "F1"

        # Active Route Summary & Steps
        sbox = layout.box()
        sbox.label(text=props.active_summary, icon='INFO')
        try:
            steps = json.loads(props.active_steps_json)
            for st in steps[:10]:
                sbox.label(text=st)
        except Exception:
            pass

CLASSES = (
    WajehniNavProps,
    WAJEHNI_OT_StartNavigation,
    WAJEHNI_OT_PlayWalkthrough,
    WAJEHNI_OT_OverviewCam,
    WAJEHNI_OT_ClearRoute,
    WAJEHNI_OT_IsolateFloor,
    WAJEHNI_PT_NavigationPanel,
)

def register():
    for cls in CLASSES:
        try:
            bpy.utils.unregister_class(cls)
        except Exception:
            pass
        bpy.utils.register_class(cls)
    bpy.types.Scene.wajehni_nav = bpy.props.PointerProperty(type=WajehniNavProps)

def unregister():
    if hasattr(bpy.types.Scene, "wajehni_nav"):
        del bpy.types.Scene.wajehni_nav
    for cls in reversed(CLASSES):
        try:
            bpy.utils.unregister_class(cls)
        except Exception:
            pass

if __name__ == "__main__":
    register()
    print("Wajehni 3D Blender Navigation Panel registered! Open Sidebar (N) -> 'Wajehni 3D'.")
