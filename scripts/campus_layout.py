"""
Single Source of Truth architectural layout, wall-with-openings definitions,
column positions, verified rooms (all 146), eye-level label anchors (z + 1.70m),
and collision-free 3D waypoint graph for Wajehni3D (CTE Jeddah).

Shared identically by:
  - scripts/build_ground_truth.py
  - scripts/rebuild_campus_blender.py
  - scripts/verify_campus_geometry.py

Coordinate system (meters, Blender Z-Up):
  +Y = North (B06/B07, Library C1/C2)
  -Y = South (B01/B12, South Palm Plaza)
  -X = West Spine (B01 -> B06)
  +X = East Spine (B12 -> B07)
  Z = 0.0m -> Ground Floor slab (Floor0 walls: 0.0..3.85m, ROOFLESS)
  Z = 4.4m -> 1st-Upper Floor slab (Floor1 walls: 4.4..8.00m, ROOFLESS)
Filament Y-Up mapping: (x_b, y_b, z_b) -> (x_b, z_b, -y_b)
"""

import math

FLOOR_Z = {0: 0.0, 2: 4.4}
WALL_H_F0 = 3.85
WALL_H_F1 = 3.60
LABEL_EYE_HEIGHT = 1.70
DOOR_OPEN_H = 2.55

ROW_Y = {
    0: -55.0,  # B01 (W), South Courtyard (C), B12 (E)
    1: -33.0,  # B02 (W), Palm Courtyard (C), B11 (E)
    2: -11.0,  # B03 (W), Central Lawn South (C), B10 (E)
    3:  11.0,  # B04 (W), Central Lawn North (C), B09 (E)
    4:  33.0,  # B05 (W), Fountain Patio Courtyard (C), B08 (E)
    5:  55.0,  # B06 (W), North Library Courtyard (C), B07 (E)
}

WEST_X = -18.5
EAST_X =  18.5
BLDG_W = 16.0  # inner edge +/-10.5, outer edge +/-26.5
BLDG_D = 14.0  # gap between consecutive blocks = 8.0m
HW = BLDG_W * 0.5  # 8.0
HD = BLDG_D * 0.5  # 7.0

# Courtyard entrance door offsets (centered clear of pilasters at dy = +/-1.75)
COURT_DOOR_DY = 3.15
COURT_PILASTER_DY = 1.75
SINGLE_DOOR_W = 1.30
DOUBLE_DOOR_W = 1.90
PORTAL_DOOR_W = 2.00

# Inner courtyard colonnade placed OUTSIDE the +/-9.2 terrazzo walkway lane!
INNER_COLONNADE_X = (-7.70, 7.70)
INNER_COLONNADE_YS = (-58.5, -51.5, -40.5, -36.5, -25.5, -7.5, -4.0, 4.0, 7.5, 25.5, 36.5, 40.5, 48.0, 58.5)
OUTER_COLONNADE_X = (-29.0, 29.0)
OUTER_COLONNADE_YS = tuple(range(-62, 66, 8))

BUILDINGS = [
    {"id": 1,  "mesh": "Building_01", "shortAr": "مبنى 01", "nameAr": "مبنى 01 - أكاديمية سيسكو والشبكات", "deptAr": "أكاديمية سيسكو ومعامل الشبكات والوسائط", "deptEn": "Cisco Networking Academy", "x": WEST_X, "y": ROW_Y[0], "w": BLDG_W, "d": BLDG_D, "side": "W", "row": 0, "upperWallColor": "cisco_teal", "colorHex": "#00F0FF"},
    {"id": 2,  "mesh": "Building_02", "shortAr": "مبنى 02", "nameAr": "مبنى 02 - تقنية المعلومات والسلامة المهنية", "deptAr": "قسم تقنية المعلومات والصحة والسلامة المهنية", "deptEn": "Information Technology & Safety", "x": WEST_X, "y": ROW_Y[1], "w": BLDG_W, "d": BLDG_D, "side": "W", "row": 1, "upperWallColor": "light_blue", "colorHex": "#00FF85"},
    {"id": 3,  "mesh": "Building_03", "shortAr": "مبنى 03", "nameAr": "مبنى 03 - الشبكات وأنظمة التشغيل وSBC", "deptAr": "معامل الحاسب والشبكات وأنظمة التشغيل والمركز السعودي البريطاني", "deptEn": "Computer & Operating Systems / SBC", "x": WEST_X, "y": ROW_Y[2], "w": BLDG_W, "d": BLDG_D, "side": "W", "row": 2, "upperWallColor": "cream", "colorHex": "#3B82F6"},
    {"id": 4,  "mesh": "Building_04", "shortAr": "مبنى 04", "nameAr": "مبنى 04 - ورش الإلكترونيات والحاسب والدوائر", "deptAr": "ورشة الإلكترونيات ومعامل المشاريع وأنظمة تشغيل الحاسب والدوائر المنطقية", "deptEn": "Electronics Workshop & Logic Labs", "x": WEST_X, "y": ROW_Y[3], "w": BLDG_W, "d": BLDG_D, "side": "W", "row": 3, "upperWallColor": "cream", "colorHex": "#FFB800"},
    {"id": 5,  "mesh": "Building_05", "shortAr": "مبنى 05", "nameAr": "مبنى 05 - قسم تقنية الاتصالات", "deptAr": "قسم تقنية الاتصالات والألياف البصرية والاتصالات الرقمية", "deptEn": "Telecommunications Technology Department", "x": WEST_X, "y": ROW_Y[4], "w": BLDG_W, "d": BLDG_D, "side": "W", "row": 4, "upperWallColor": "cream", "colorHex": "#A855F7"},
    {"id": 6,  "mesh": "Building_06", "shortAr": "مبنى 06", "nameAr": "مبنى 06 - الاتصالات والهوائيات والنادي العلمي", "deptAr": "قسم تقنية الاتصالات: الهوائيات والميكروويف والنادي العلمي والتدرب الإلكتروني", "deptEn": "Telecommunications, Antennas & E-Training", "x": WEST_X, "y": ROW_Y[5], "w": BLDG_W, "d": BLDG_D, "side": "W", "row": 5, "upperWallColor": "peach_cream", "colorHex": "#00F0FF"},
    {"id": 7,  "mesh": "Building_07", "shortAr": "مبنى 07", "nameAr": "مبنى 07 - ورش الإلكترونيات والمحاكاة وقرطاسية ذكرى", "deptAr": "قرطاسية ذكرى وورش الإلكترونيات التأسيسية والصيانة ومعمل المحاكاة", "deptEn": "Electronics Workshops, Simulation & Stationery", "x": EAST_X, "y": ROW_Y[5], "w": BLDG_W, "d": BLDG_D, "side": "E", "row": 5, "upperWallColor": "cream", "colorHex": "#00FF85"},
    {"id": 8,  "mesh": "Building_08", "shortAr": "مبنى 08", "nameAr": "مبنى 08 - قسم التقنية الإلكترونية والتحكم الآلي", "deptAr": "قسم التقنية الإلكترونية ومعامل التحكم الآلي والهندسة الكهربائية والمعالجات", "deptEn": "Electronics Technology & Control Labs", "x": EAST_X, "y": ROW_Y[4], "w": BLDG_W, "d": BLDG_D, "side": "E", "row": 4, "upperWallColor": "cream", "colorHex": "#3B82F6"},
    {"id": 9,  "mesh": "Building_09", "shortAr": "مبنى 09", "nameAr": "مبنى 09 - رئاسة قسم التقنية الإلكترونية", "deptAr": "رئاسة قسم التقنية الإلكترونية والقاعات التدريبية ومكاتب المدربين", "deptEn": "Head of Electronics Technology Dept", "x": EAST_X, "y": ROW_Y[3], "w": BLDG_W, "d": BLDG_D, "side": "E", "row": 3, "upperWallColor": "cream", "colorHex": "#FFB800"},
    {"id": 10, "mesh": "Building_10", "shortAr": "مبنى 10", "nameAr": "مبنى 10 - العيادة والتنسيق الوظيفي وFAB LAB", "deptAr": "العيادة الطبية والتنسيق الوظيفي ومعمل التصنيع الرقمي FAB LAB وقسم الإلكترونية", "deptEn": "Clinic, Career Coordination & FAB LAB", "x": EAST_X, "y": ROW_Y[2], "w": BLDG_W, "d": BLDG_D, "side": "E", "row": 2, "upperWallColor": "maroon_ground_cream_upper", "colorHex": "#A855F7"},
    {"id": 11, "mesh": "Building_11", "shortAr": "مبنى 11", "nameAr": "مبنى 11 - القاعات التدريبية العامة", "deptAr": "القاعات التدريبية العامة ومكاتب المدربين", "deptEn": "General Training Classrooms", "x": EAST_X, "y": ROW_Y[1], "w": BLDG_W, "d": BLDG_D, "side": "E", "row": 1, "upperWallColor": "diamond_cream", "colorHex": "#00F0FF"},
    {"id": 12, "mesh": "Building_12", "shortAr": "مبنى 12", "nameAr": "مبنى 12 - القبول والتسجيل والتدريب التعاوني", "deptAr": "القبول والتسجيل والتدريب التعاوني ومعمل إدارة أنظمة الشبكات 1229", "deptEn": "Admission, Cooperative Training & Networks", "x": EAST_X, "y": ROW_Y[0], "w": BLDG_W, "d": BLDG_D, "side": "E", "row": 0, "upperWallColor": "hexagon_white", "colorHex": "#00FF85"},
    {"id": 13, "mesh": "Cafeteria",   "shortAr": "الكافتيريا (A1)", "nameAr": "جناح الكافتيريا (A1) ونادي الموهبة والإبداع", "deptAr": "الكافتيريا المركزية بالدور الأرضي ونادي الموهبة والإبداع (الخيال) بالدور العلوي", "deptEn": "Cafeteria A1 & Talent Innovation Club", "x": 0.0, "y": -22.0, "w": 15.0, "d": 10.5, "side": "C", "row": 1.5, "upperWallColor": "blue_grey", "colorHex": "#FFB800"},
    {"id": 14, "mesh": "Library",     "shortAr": "المكتبة (C1/C2)", "nameAr": "الجناح الشمالي - المكتبة (C1) ومصادر التدريب (C2)", "deptAr": "المكتبة الرئيسية C1 بالدور الأرضي والتدريب الإلكتروني ومصادر التدريب C2 بالجسر العلوي الأحمر", "deptEn": "Library C1 & E-Learning Resources C2", "x": 0.0, "y": 58.0, "w": 20.0, "d": 8.0, "side": "C", "row": 5, "upperWallColor": "mashrabiya_white", "colorHex": "#3B82F6"},
    {"id": 15, "mesh": "Knowledge_Hall", "shortAr": "قاعة المعرفة", "nameAr": "جناح قاعة المعرفة وخدمات الإرشاد", "deptAr": "قاعة المعرفة بالدور الأرضي وخدمات الإرشاد (Counseling Services) بالدور العلوي", "deptEn": "Knowledge Hall & Counseling Services", "x": 0.0, "y": 22.0, "w": 15.0, "d": 10.5, "side": "C", "row": 3.5, "upperWallColor": "cream_stucco", "colorHex": "#A855F7"},
]

BLDG_MAP = {b["id"]: b for b in BUILDINGS}

# Verified per-building architectural theme overrides (from videos & zoom frames)
BUILDING_OVERRIDES = {
    1:  {"ground_wainscot": False, "upper_wainscot": True, "upper_wall_mat": "Wall_Cisco_Teal", "upper_tile_mat": "Floor_Tile_GlossCream", "cisco_graphic": True, "double_court_north": False},
    2:  {"ground_wainscot": False, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "upper_wainscot_mat": "Wall_B02_LightBlue", "upper_tile_mat": "Floor_Interior_Tile", "safety_plaque": True, "double_court_north": False},
    3:  {"ground_wainscot": True, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "sbc_storefront": True, "double_court_north": False},
    4:  {"ground_wainscot": True, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "floor_dir_marker": True, "double_court_north": False},
    5:  {"ground_wainscot": True, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "dept_plaque": "05", "double_court_north": False},
    6:  {"ground_wainscot": True, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "blue_portal_frame": True, "wood_alcove_602": True, "dept_plaque": "06", "double_court_north": True},
    7:  {"ground_wainscot": True, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "stationery_sign": True, "iron_gate_east": True, "dept_plaque": "07", "double_court_north": True},
    8:  {"ground_wainscot": True, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "dept_plaque": "08", "double_court_north": False},
    9:  {"ground_wainscot": True, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "striped_ground_floor": True, "dept_plaque": "09", "double_court_north": False},
    10: {"ground_wainscot": True, "upper_wainscot": True, "ground_wall_mat": "Wall_B10_Maroon", "upper_wall_mat": "Wall_Cream", "curved_reception": True, "career_plaque": True, "medical_clinic": True, "dept_plaque": "10", "double_court_north": False},
    11: {"ground_wainscot": True, "upper_wainscot": True, "upper_wall_mat": "Wall_Cream", "patterned_side_door": True, "double_court_north": False},
    12: {"ground_wainscot": False, "upper_wainscot": True, "upper_wall_mat": "Wall_B12_HexWhite", "reg_coop_plaques": True, "double_court_north": True},
}

# Verified staircases (10)
STAIRCASES = [
    {"id": "ST_01_12", "nameAr": "درج البرج الجنوبي ثلاثي المستويات (ساحة 01 ↔ 12)", "type": "TOWER_3LVL_YELLOW", "orangeDot": 1, "x": 0.0,   "y": -56.0, "connects": [(1, 0), (12, 0), (1, 2), (12, 2)]},
    {"id": "ST_02_03", "nameAr": "درج X المزدوج الجنوبي الغربي (فناء 02 ↔ 03)",       "type": "BUTTERFLY_X",       "orangeDot": 2, "x": -18.5, "y": -22.0, "connects": [(2, 0), (3, 0), (2, 2), (3, 2)]},
    {"id": "ST_04_05", "nameAr": "درج X المزدوج الشمالي الغربي (فناء 04 ↔ 05)",       "type": "BUTTERFLY_X",       "orangeDot": 3, "x": -18.5, "y":  22.0, "connects": [(4, 0), (5, 0), (4, 2), (5, 2)]},
    {"id": "ST_08_09", "nameAr": "درج X المزدوج الشمالي الشرقي (فناء 08 ↔ 09)",       "type": "BUTTERFLY_X",       "orangeDot": 4, "x":  18.5, "y":  22.0, "connects": [(8, 0), (9, 0), (8, 2), (9, 2)]},
    {"id": "ST_10_11", "nameAr": "درج X المزدوج الجنوبي الشرقي (فناء 10 ↔ 11)",       "type": "BUTTERFLY_X",       "orangeDot": 5, "x":  18.5, "y": -22.0, "connects": [(10, 0), (11, 0), (10, 2), (11, 2)]},
    {"id": "ST_06_07", "nameAr": "درج البرج الشمالي الأبيض أمام المكتبة (06 ↔ 07)",    "type": "TOWER_3LVL_WHITE",  "orangeDot": 6, "x": 0.0,   "y":  52.5, "connects": [(6, 0), (7, 0), (14, 0), (6, 2), (7, 2), (14, 2)]},
    {"id": "ST_05_06", "nameAr": "درج الممر الملتف أسفل جسر المكاتب (05 ↔ 06)",       "type": "DOGLEG_BREEZEWAY",  "orangeDot": 0, "x": -22.0, "y":  44.0, "connects": [(5, 0), (6, 0), (5, 2), (6, 2)]},
    {"id": "ST_07_08", "nameAr": "درج الممر الملتف أسفل جسر المكاتب (07 ↔ 08)",       "type": "DOGLEG_BREEZEWAY",  "orangeDot": 0, "x":  22.0, "y":  44.0, "connects": [(7, 0), (8, 0), (7, 2), (8, 2)]},
    {"id": "ST_CAF",   "nameAr": "درج جناح الكافتيريا الصاعد لنادي الموهبة (A1)",     "type": "SWITCHBACK_PAV",    "orangeDot": 0, "x":   8.5, "y": -22.0, "connects": [(13, 0), (13, 2)]},
    {"id": "ST_KNOW",  "nameAr": "درج جناح قاعة المعرفة الصاعد لخدمات الإرشاد",       "type": "SWITCHBACK_PAV",    "orangeDot": 0, "x":   8.5, "y":  22.0, "connects": [(15, 0), (15, 2)]},
]

# Verified skybridges (15)
SKYBRIDGES = [
    {"id": "BR_01_02", "fromB": 1,  "toB": 2,  "nameAr": "الجسر العلوي (01 ↔ 02) - لافتة أكاديمية سامسونج للتقنية الذكية", "style": "OPEN_COVERED_SAMSUNG", "x1": -15.5, "y1": -48.0, "x2": -15.5, "y2": -40.0},
    {"id": "BR_01_12", "fromB": 1,  "toB": 12, "nameAr": "الشرفة العلوية الجنوبية لساحة النخلتين (01 ↔ 12 / معمل 1229)",   "style": "OPEN_GALLERY_SOUTH",   "x1": -10.5, "y1": -59.5, "x2":  10.5, "y2": -59.5},
    {"id": "BR_11_12", "fromB": 11, "toB": 12, "nameAr": "الجسر العلوي الجنوبي الشرقي (11 ↔ 12)",                           "style": "OPEN_COVERED",         "x1":  15.5, "y1": -40.0, "x2":  15.5, "y2": -48.0},
    {"id": "BR_02_11", "fromB": 2,  "toB": 11, "nameAr": "جسر وشرفة الكافتيريا ونادي الموهبة العلوية (02 ↔ 11)",            "style": "PAVILION_BALCONY",     "x1": -10.5, "y1": -22.0, "x2":  10.5, "y2": -22.0},
    {"id": "BR_02_03", "fromB": 2,  "toB": 3,  "nameAr": "الجسر العلوي فوق درج X (02 ↔ 03)",                                "style": "OPEN_STAIR_BRIDGE",    "x1": -15.5, "y1": -26.0, "x2": -15.5, "y2": -18.0},
    {"id": "BR_03_04", "fromB": 3,  "toB": 4,  "nameAr": "الممر العلوي المكشوف (03 ↔ 04)",                                  "style": "OPEN_BALCONY",         "x1": -13.5, "y1":  -4.0, "x2": -13.5, "y2":   4.0},
    {"id": "BR_04_05", "fromB": 4,  "toB": 5,  "nameAr": "الجسر العلوي فوق درج X (04 ↔ 05)",                                "style": "OPEN_STAIR_BRIDGE",    "x1": -15.5, "y1":  18.0, "x2": -15.5, "y2":  26.0},
    {"id": "BR_04_09", "fromB": 4,  "toB": 9,  "nameAr": "جسر وشرفة قاعة المعرفة وخدمات الإرشاد العلوية (04 ↔ 09)",         "style": "PAVILION_BALCONY",     "x1": -10.5, "y1":  22.0, "x2":  10.5, "y2":  22.0},
    {"id": "BR_05_06", "fromB": 5,  "toB": 6,  "nameAr": "جسر المكاتب الزجاجي المغلق (05 ↔ 06: مكاتب 522–625)",             "style": "ENCLOSED_OFFICE_BRIDGE","x1": -15.5, "y1":  40.0, "x2": -15.5, "y2":  48.0},
    {"id": "BR_05_08", "fromB": 5,  "toB": 8,  "nameAr": "الجسران العلويان المتوازيان بين فناء النافورة وساحة المكتبة",      "style": "TWIN_PARALLEL_BRIDGE", "x1": -10.5, "y1":  44.0, "x2":  10.5, "y2":  44.0},
    {"id": "BR_06_07", "fromB": 6,  "toB": 7,  "nameAr": "الجسر الشمالي ذو البلاط الأحمر/التيراكوتا (06 ↔ C2 ↔ 07)",        "style": "RED_TILE_C2_BRIDGE",   "x1": -10.5, "y1":  55.5, "x2":  10.5, "y2":  55.5},
    {"id": "BR_07_08", "fromB": 7,  "toB": 8,  "nameAr": "جسر المكاتب الزجاجي المغلق (07 ↔ 08: بوابة 80/07 ومكاتب 724–823)","style": "ENCLOSED_OFFICE_BRIDGE","x1":  15.5, "y1":  48.0, "x2":  15.5, "y2":  40.0},
    {"id": "BR_08_09", "fromB": 8,  "toB": 9,  "nameAr": "الجسر العلوي فوق درج X (08 ↔ 09)",                                "style": "OPEN_STAIR_BRIDGE",    "x1":  15.5, "y1":  26.0, "x2":  15.5, "y2":  18.0},
    {"id": "BR_09_10", "fromB": 9,  "toB": 10, "nameAr": "الشرفة العلوية المغطاة فوق FAB LAB (09 ↔ 10)",                    "style": "OPEN_BALCONY",         "x1":  13.5, "y1":   4.0, "x2":  13.5, "y2":  -4.0},
    {"id": "BR_10_11", "fromB": 10, "toB": 11, "nameAr": "الجسر العلوي فوق درج X (10 ↔ 11)",                                "style": "OPEN_STAIR_BRIDGE",    "x1":  15.5, "y1": -18.0, "x2":  15.5, "y2": -26.0},
]

# ==============================================================================
# DOOR, WAYPOINT & EYE-LEVEL LABEL ANCHOR COMPUTATION (1.70m beside each door!)
# ==============================================================================
def compute_room_anchors(bid, floor, slot_type, slot_idx=0):
    """Returns dict with doorPos, waypointPos, labelPos (z+1.70m), normal (nx,ny), descAr, axis, is_double, is_open."""
    b = BLDG_MAP[bid]
    bx, by = b["x"], b["y"]
    z = FLOOR_Z[floor]
    s = 1.0 if b["side"] == "W" else -1.0  # +1 points inward toward courtyard

    def pack(dx, dy, wx, wy, lx, ly, nx, ny, desc, axis, is_double=False, is_open=False):
        return {
            "doorPos": [round(dx, 2), round(dy, 2), z],
            "waypointPos": [round(wx, 2), round(wy, 2), z],
            "labelPos": [round(lx, 2), round(ly, 2), round(z + LABEL_EYE_HEIGHT, 2)],
            "doorNormal": [round(nx, 2), round(ny, 2)],
            "filamentLabelPos": [round(lx, 2), round(z + LABEL_EYE_HEIGHT, 2), round(-ly, 2)],
            "descAr": desc,
            "axis": axis,
            "is_double": is_double,
            "is_open": is_open,
        }

    if floor == 0:
        if slot_type == "G_CENTER_DOUBLE":
            dx, dy = bx - s * 4.5, by
            return pack(dx, dy, bx - s * 2.5, dy, dx + s * 0.18, dy + 1.15, s, 0.0,
                        "منتصف البهو مباشرة أمام المدخل (باب مزدوج)", "+X" if s > 0 else "-X", True, False)
        elif slot_type == "G_LEFT_FLANK":
            dx, dy = bx - s * 4.5, by - s * 3.4
            return pack(dx, dy, bx - s * 2.5, dy, dx + s * 0.18, dy - s * 0.85, s, 0.0,
                        "يسار القاعة المركزية في البهو الأرضي", "+X" if s > 0 else "-X", False, False)
        elif slot_type == "G_RIGHT_FLANK":
            dx, dy = bx - s * 4.5, by + s * 3.4
            return pack(dx, dy, bx - s * 2.5, dy, dx + s * 0.18, dy + s * 0.85, s, 0.0,
                        "يمين القاعة المركزية في البهو الأرضي", "+X" if s > 0 else "-X", False, False)
        elif slot_type == "G_WING_LEFT":
            dx, dy = bx - s * 2.8, by - s * 5.6
            return pack(dx, dy, bx - s * 1.2, dy, dx + s * 0.18, dy + s * 0.85, s, 0.0,
                        "الجناح الأيسر من الدور الأرضي", "+X" if s > 0 else "-X", False, False)
        elif slot_type == "G_WING_RIGHT":
            dx, dy = bx - s * 2.8, by + s * 5.6
            return pack(dx, dy, bx - s * 1.2, dy, dx + s * 0.18, dy - s * 0.85, s, 0.0,
                        "الجناح الأيمن من الدور الأرضي", "+X" if s > 0 else "-X", False, False)
        elif slot_type == "G_COURTYARD_EXT":
            dy_off = (-COURT_DOOR_DY if slot_idx == 0 else COURT_DOOR_DY)
            dx, dy = bx + s * (HW - 0.15), by + dy_off
            return pack(dx, dy, bx + s * 9.2, dy, dx + s * 0.22, dy + (0.85 if slot_idx == 0 else -0.85), s, 0.0,
                        "الواجهة الداخلية المطلة على الساحة الوسطى", "+X" if s > 0 else "-X", False, True)
        elif slot_type == "G_GATE_E":
            # Separated from REG onto East Promenade breezeway between B11 and B12!
            return pack(10.5, -44.0, 9.2, -44.0, 10.65, -44.0, -1.0, 0.0,
                        "المدخل الشرقي (المواقف والممر بين 11 و12)", "-X", False, True)
        elif slot_type == "G_OUTER_EAST":
            # Medical Clinic on Building 10 North Wall facing breezeway Y = 0
            dx, dy = bx + 2.5, by + (HD - 0.15)
            return pack(dx, dy, dx, by + 11.0, dx + 0.90, dy + 0.22, 0.0, 1.0,
                        "الواجهة الشمالية/الشرقية الخارجية (فناء برج الاتصالات بين 09 و10)", "+Y", False, True)
        elif slot_type == "G_FABLAB":
            return pack(10.8, 0.0, 9.2, 0.0, 10.60, 0.95, -1.0, 0.0,
                        "الوصلة الوسطى بين مبنى 09 و10 (الباب الأزرق الزجاجي على الساحة)", "-X", False, True)
        elif slot_type == "G_B12_COOP":
            # Building 12 north courtyard double entrance (Y = -55 + 3.15 = -51.85)
            dx, dy = bx + s * (HW - 0.15), by + COURT_DOOR_DY
            return pack(dx, dy, bx + s * 9.2, dy, dx + s * 0.22, dy - 1.15, s, 0.0,
                        "المدخل الزجاجي المزدوج الغائر لمبنى 12 على رواق الساحة الجنوبية", "-X", True, True)
        elif slot_type == "G_B12_REG":
            # Building 12 south courtyard entrance (Y = -55 - 3.15 = -58.15)
            dx, dy = bx + s * (HW - 0.15), by - COURT_DOOR_DY
            return pack(dx, dy, bx + s * 9.2, dy, dx + s * 0.22, dy + 0.85, s, 0.0,
                        "مدخل القبول والتسجيل الرئيسي في مبنى 12 بجوار الرقم 12", "-X", False, True)
        elif slot_type == "G_PAV_SOUTH":
            return pack(3.2, -26.72, 3.2, -29.0, 4.15, -26.92, 0.0, -1.0,
                        "الواجهة الزجاجية للكافتيريا (A1) وسط الساحة الجنوبية", "-Y", False, True)
        elif slot_type == "G_PAV_KNOW":
            return pack(1.6, 17.28, 1.6, 14.5, 2.85, 17.08, 0.0, -1.0,
                        "الباب الزجاجي المزدوج لقاعة المعرفة وسط الساحة الشمالية", "-Y", True, True)
        elif slot_type == "G_LIB_C1":
            return pack(1.2, 55.15, 1.2, 51.0, 2.20, 54.92, 0.0, -1.0,
                        "المدخل الزجاجي للمكتبة الرئيسية (C1) خلف برج الدرج الشمالي بين 06 و07", "-Y", False, True)
        elif slot_type == "G_MOSQUE":
            return pack(38.5, 22.0, 32.0, 22.0, 38.25, 23.15, -1.0, 0.0,
                        "المدخل الرئيسي للمسجد الجامعي شرق الممر الخارجي", "-X", True, True)

    else:
        if slot_type == "U_CORRIDOR":
            ys = [-5.4, -3.2, -1.0, 1.2, 3.4, 5.4]
            dy = ys[slot_idx % len(ys)]
            cx = bx + s * 3.0
            dx = bx + s * 4.4
            return pack(dx, by + dy, cx, by + dy, dx - s * 0.18, by + dy + 0.78, -s, 0.0,
                        "يمين الممر العلوي" if s > 0 else "يسار الممر العلوي", "-X" if s > 0 else "+X", False, False)
        elif slot_type == "U_LOBBY":
            # Positioned accurately on the Lobby walls: South (by-4.8), Back (bx-s*5.2), North (by+4.8)
            offsets = [
                (-3.0, -4.8, -3.0, -3.2, -2.15, -4.60, 0.0,  1.0, "البهو العلوي الوسطي (الجهة الجنوبية)", "+Y"),
                (-5.2, -1.8, -3.0, -1.8, -5.00, -0.95, 1.0,  0.0, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "+X"),
                (-5.2,  1.8, -3.0,  1.8, -5.00,  2.65, 1.0,  0.0, "البهو العلوي الوسطي (الجدار الخارجي)", "+X"),
                (-3.0,  4.8, -3.0,  3.2, -2.15,  4.60, 0.0, -1.0, "البهو العلوي الوسطي (الجهة الشمالية)", "-Y"),
                (-1.4,  4.8, -1.4,  3.2, -0.55,  4.60, 0.0, -1.0, "مدخل البهو العلوي الشمالي", "-Y"),
            ]
            ox, oy, wox, woy, lox, loy, nx_l, ny_l, label, axis = offsets[slot_idx % len(offsets)]
            # Flip X normal when on East side (s = -1)
            nx = nx_l * s
            ny = ny_l
            ax = axis
            if axis == "+X" and s < 0: ax = "-X"
            return pack(bx + s * ox, by + oy, bx + s * wox, by + woy,
                        bx + s * lox, by + loy, nx, ny, label, ax, False, False)
        elif slot_type == "U_BRIDGE_5_6":
            ys = [41.0, 42.6, 45.4, 47.0]
            y = ys[slot_idx % len(ys)]
            return pack(-17.2, y, -15.5, y, -17.02, y + 0.62, 1.0, 0.0,
                        "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 05 ومبنى 06)", "+X", False, False)
        elif slot_type == "U_BRIDGE_7_8":
            ys = [40.8, 42.1, 43.4, 44.8, 46.1, 47.4]
            y = ys[slot_idx % len(ys)]
            return pack(17.2, y, 15.5, y, 17.02, y + 0.60, -1.0, 0.0,
                        "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 08 ومبنى 07)", "-X", False, False)
        elif slot_type == "U_SOUTH_GALLERY_1229":
            return pack(2.5, -61.35, 2.5, -59.2, 3.35, -61.15, 0.0, 1.0,
                        "مباشرة على الشرفة العلوية الجنوبية الرابطة بين مبنى 12 ومبنى 01", "+Y", False, True)
        elif slot_type == "U_C2_BRIDGE":
            return pack(0.5, 55.68, 0.5, 54.4, 1.40, 55.48, 0.0, -1.0,
                        "مباشرة على الجسر العلوي الشمالي ذي البلاط الأحمر بين مبنى 06 ومبنى 07", "-Y", False, True)
        elif slot_type == "U_CLUB":
            return pack(0.0, -26.5, 0.0, -28.0, 1.05, -26.70, 0.0, -1.0,
                        "الدور العلوي لجناح الكافتيريا (الجسر العلوي بين مبنى 02 و11)", "-Y", False, True)
        elif slot_type == "U_COUN":
            return pack(0.0, 17.5, 0.0, 16.0, 1.05, 17.30, 0.0, -1.0,
                        "الدور العلوي لجناح قاعة المعرفة (الجسر العلوي بين مبنى 04 و09)", "-Y", False, True)

    return pack(bx, by, bx, by, bx, by, 1.0, 0.0, "داخل المبنى", "+X", False, False)


# Verified rooms list (146 total, matched to videos & zoom plaques)
RAW_ROOMS = [
    # --- Main Entrances / Landmarks ---
    ("GATE_S", "البوابة الجنوبية", "البوابة الرئيسية الجنوبية (ساحة النخلتين 01/12)", "Main South Gate (01/12 Plaza)", 1, 0, "SERVICES", "EXTERIOR_GATE", "G_COURTYARD_EXT", 0, ["بوابة", "مدخل", "رئيسي", "Gate", "موقعي"]),
    ("GATE_E", "المدخل الشرقي", "المدخل الشرقي (المواقف والممر بين 11 و12)", "East Promenade Gate (11/12)", 12, 0, "SERVICES", "EXTERIOR_GATE", "G_GATE_E", 0, ["مواقف", "شرق", "بوابة", "East"]),
    ("GATE_W", "المدخل الغربي", "المدخل الغربي (ممر أكاديمية سامسونج بين 01 و02)", "West Gate (Samsung Bridge 01/02)", 2, 0, "SERVICES", "EXTERIOR_GATE", "G_COURTYARD_EXT", 0, ["سامسونج", "غرب", "بوابة", "Samsung"]),

    # --- Building 01 (Upper: Cisco Networking Academy - verified v04 & zoom b01_127/129; Ground: exterior v49 only) ---
    ("124", None, "معمل سيسكو (124)", "Cisco Networking Academy Lab 124", 1, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 0, ["سيسكو", "Cisco", "شبكات"]),
    ("125", None, "قاعة ومعمل سيسكو 125", "Cisco Lab / Room 125", 1, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 1, ["سيسكو", "Cisco"]),
    ("126", None, "معمل الوسائط المتعددة (126)", "Multimedia Lab 126", 1, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 2, ["وسائط", "Multimedia", "ملتميديا"]),
    ("127", None, "معمل شبكات (127)", "Networks Lab 127", 1, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 3, ["شبكات", "Networks", "سيسكو"]),
    ("128", None, "قاعة ومعمل 128", "Lab / Classroom 128", 1, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 4, ["معمل", "شبكات"]),

    # --- Building 02 (Ground: Health & Safety verified v55/zoom; Upper: IT Dept verified v04) ---
    ("200", "السلامة المهنية", "الصحة والسلامة المهنية", "Health and Occupational Safety", 2, 0, "SERVICES", "GLASS_EXTERIOR", "G_COURTYARD_EXT", 1, ["صحة", "سلامة", "طوارئ", "Safety"]),
    ("221", None, "مكتب وقاعة 221", "Office / Room 221", 2, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 5, ["مبنى 02", "تقنية المعلومات"]),
    ("222", None, "قسم تقنية المعلومات (222)", "Information Technology Department 222", 2, 2, "SERVICES", "SINGLE_WHITE", "U_CORRIDOR", 3, ["تقنية المعلومات", "IT", "قسم"]),
    ("223", None, "مكتب وقاعة 223", "Office / Room 223", 2, 2, "CLASSROOMS", "SINGLE_BLUE", "U_CORRIDOR", 2, ["مبنى 02"]),
    ("224", None, "مكتب وقاعة 224 (عند جسر 01↔02)", "Office / Room 224 (Bridge 01-02)", 2, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 0, ["جسر", "مبنى 02"]),
    ("227", None, "قاعة ومعمل 227", "Classroom / Lab 227", 2, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 0, ["قاعة", "مبنى 02"]),
    ("228", None, "قاعة تدريبية 228", "Classroom 228", 2, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 1, ["قاعة", "مبنى 02"]),
    ("229", None, "قاعة ومكتب 229", "Room 229", 2, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 2, ["مبنى 02"]),
    ("230", None, "معمل وقاعة 230", "Lab / Room 230", 2, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 3, ["معمل", "مبنى 02"]),

    # --- Building 03 (Ground: v02, v25, v26, v52; Upper: v39, v40) ---
    ("SBC", "SBC", "المركز السعودي البريطاني للغات والحاسب (SBC)", "Saudi British Center (SBC)", 3, 0, "SERVICES", "GLASS_EXTERIOR", "G_COURTYARD_EXT", 0, ["SBC", "انجليزي", "لغات", "البريطاني"]),
    ("301", None, "معمل الشبكات (301)", "Networks Lab 301", 3, 0, "LABS", "SINGLE_WHITE", "G_WING_LEFT", 0, ["شبكات", "Networks"]),
    ("302", None, "معمل حاسب (302)", "Computer Lab 302", 3, 0, "LABS", "SINGLE_WHITE", "G_LEFT_FLANK", 0, ["حاسب", "Computer"]),
    ("303", None, "قاعة ومعمل 303 (الباب المزدوج المركزي)", "Central Double-Door Lab 303", 3, 0, "LABS", "DOUBLE_WHITE", "G_CENTER_DOUBLE", 0, ["حاسب", "باب مزدوج"]),
    ("304", None, "معمل أنظمة التشغيل (304)", "Operating Systems Lab 304", 3, 0, "LABS", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["أنظمة التشغيل", "OS", "Operating Systems"]),
    ("322", None, "مكتب وقاعة 322", "Room 322", 3, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 4, ["مبنى 03"]),
    ("323", None, "مكتب وقاعة 323", "Room 323", 3, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 3, ["مبنى 03"]),
    ("324", None, "مكتب وقاعة 324", "Room 324", 3, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 2, ["مبنى 03"]),
    ("325", None, "مكتب وقاعة 325", "Room 325", 3, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 1, ["مبنى 03"]),
    ("327", None, "قاعة ومعمل 327", "Lab / Classroom 327", 3, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 0, ["مبنى 03"]),
    ("328", None, "قاعة 328 (الباب الخشبي)", "Room 328", 3, 2, "CLASSROOMS", "WOOD_SINGLE", "U_LOBBY", 1, ["مبنى 03"]),
    ("329", None, "قاعة 329 (الباب الخشبي الداكن)", "Room 329", 3, 2, "CLASSROOMS", "WOOD_SINGLE", "U_LOBBY", 2, ["مبنى 03"]),
    ("330", None, "قاعة ومعمل 330", "Classroom / Lab 330", 3, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 3, ["مبنى 03"]),

    # --- Building 04 (Ground: v02, v28, v52; Upper: v39, v40) ---
    ("401", None, "معمل مشروع (401)", "Project Lab 401", 4, 0, "LABS", "SINGLE_WHITE", "G_WING_LEFT", 0, ["مشروع", "Project"]),
    ("402", None, "ورشة إلكترونية (402)", "Electronics Workshop 402", 4, 0, "LABS", "SINGLE_WHITE", "G_LEFT_FLANK", 0, ["ورشة", "إلكترونية", "Workshop"]),
    ("403", None, "القاعة المركزية 403 (الباب المزدوج)", "Central Double-Door Hall 403", 4, 0, "LABS", "DOUBLE_WHITE", "G_CENTER_DOUBLE", 0, ["باب مزدوج", "مبنى 04"]),
    ("404", None, "معمل أنظمة تشغيل الحاسب (404)", "PC Operating Systems Lab 404", 4, 0, "LABS", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["أنظمة تشغيل", "حاسب", "OS"]),
    ("405", None, "معمل الدوائر المنطقية (405)", "Logic Circuits Lab 405", 4, 0, "LABS", "SINGLE_WHITE", "G_WING_RIGHT", 0, ["دوائر منطقية", "Logic"]),
    ("421", None, "مكتب وقاعة 421 (عند مخرج 04↔05)", "Room 421", 4, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 5, ["مبنى 04"]),
    ("422", None, "مكتب وقاعة 422", "Room 422", 4, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 4, ["مبنى 04"]),
    ("423", None, "مكتب وقاعة 423", "Room 423", 4, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 3, ["مبنى 04"]),
    ("424", None, "مكتب وقاعة 424", "Room 424", 4, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 2, ["مبنى 04"]),
    ("425", None, "مكتب وقاعة 425", "Room 425", 4, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 1, ["مبنى 04"]),
    ("426", None, "مكتب مدربين 426 (عند مدخل 03↔04)", "Instructors Office 426", 4, 2, "SERVICES", "SINGLE_WHITE", "U_CORRIDOR", 0, ["مكتب", "مدربين"]),
    ("427", None, "معمل وقاعة 427", "Lab / Classroom 427", 4, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 1, ["تجميع", "معمل"]),
    ("430", None, "قاعة ومعمل 430", "Classroom / Lab 430", 4, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 3, ["قاعة", "مبنى 04"]),

    # --- Building 05 (Ground: v01, v24, v27; Upper + Bridge 05-06: v35, v40) ---
    ("501", None, "معمل المشاريع (501)", "Projects Lab 501", 5, 0, "LABS", "SINGLE_WHITE", "G_WING_LEFT", 0, ["مشاريع", "Projects"]),
    ("502", None, "قاعة ومعمل اتصالات 502", "Communications Room 502", 5, 0, "LABS", "SINGLE_WHITE", "G_LEFT_FLANK", 0, ["اتصالات"]),
    ("503", None, "معمل أساسيات الاتصالات الرقمية (503)", "Digital Communications Lab 503", 5, 0, "LABS", "DOUBLE_WHITE", "G_CENTER_DOUBLE", 0, ["اتصالات رقمية", "Digital", "باب مزدوج"]),
    ("504", None, "معمل الألياف البصرية (504)", "Optical Fibers Lab 504", 5, 0, "LABS", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["ألياف بصرية", "Optical", "Fiber"]),
    ("505", None, "معمل وقاعة 505 (بجوار دورات المياه)", "Lab / Room 505", 5, 0, "LABS", "SINGLE_WHITE", "G_WING_RIGHT", 0, ["معالجات", "اتصالات"]),
    ("522", None, "مكتب 522 (جسر المكاتب المغلق 05↔06)", "Bridge Office 522 (05-06)", 5, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_5_6", 1, ["جسر", "مكتب", "اتصالات"]),
    ("523", None, "مكتب 523 (جسر المكاتب المغلق 05↔06)", "Bridge Office 523 (05-06)", 5, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_5_6", 0, ["جسر", "مكتب", "اتصالات"]),
    ("524", None, "مكتب وقاعة 524", "Office / Room 524", 5, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 5, ["اتصالات"]),
    ("525", None, "مكتب وقاعة 525", "Office / Room 525", 5, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 4, ["اتصالات"]),
    ("526", None, "مكتب وقاعة 526", "Office / Room 526", 5, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 3, ["اتصالات"]),
    ("527", None, "مكتب وقاعة 527", "Office / Room 527", 5, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 1, ["اتصالات"]),
    ("531", None, "قاعة ومعمل اتصالات 531", "Communications Lab 531", 5, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 1, ["اتصالات", "معمل"]),
    ("532", None, "قاعة ومعمل اتصالات 532", "Communications Lab 532", 5, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 2, ["اتصالات", "معمل"]),

    # --- Building 06 (Ground: v01, v11; Upper + Bridge 05-06: v31, v35, v40) ---
    ("601", None, "معمل الهوائيات وانتشار الموجات (601)", "Antenna & Wave Propagation Lab 601", 6, 0, "LABS", "SINGLE_BLUE", "G_WING_LEFT", 0, ["هوائيات", "موجات", "Antenna"]),
    ("602", None, "معمل أساسيات الهواتف والتحويل (602)", "Basic Telephony & Switching Lab 602", 6, 0, "LABS", "WOOD_PORTAL", "G_LEFT_FLANK", 0, ["هواتف", "مقاسم", "تحويل", "Telephony"]),
    ("603", None, "معمل دوائر إلكترونية (603)", "Electronic Circuits Lab 603", 6, 0, "LABS", "SINGLE_WHITE", "G_CENTER_DOUBLE", 0, ["دوائر إلكترونية", "Circuits"]),
    ("604", None, "معمل الميكروويف والأقمار الصناعية (604)", "Microwave and Satellite Lab 604", 6, 0, "LABS", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["ميكروويف", "أقمار صناعية", "Microwave", "Satellite"]),
    ("605", None, "معمل الإلكترونيات (605)", "Electronics Lab 605", 6, 0, "LABS", "SINGLE_BLUE", "G_WING_RIGHT", 0, ["إلكترونيات", "Electronics"]),
    ("621", None, "مكتب وقاعة 621", "Office / Room 621", 6, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 2, ["مبنى 06"]),
    ("622", None, "مكتب وقاعة 622", "Office / Room 622", 6, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 1, ["مبنى 06"]),
    ("624", None, "مكتب 624 (جسر المكاتب المغلق 05↔06)", "Bridge Office 624 (05-06)", 6, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_5_6", 3, ["جسر", "مكتب"]),
    ("625", None, "مكتب 625 (جسر المكاتب المغلق 05↔06)", "Bridge Office 625 (05-06)", 6, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_5_6", 2, ["جسر", "مكتب"]),
    ("627", None, "قاعة تدريبية (627)", "Classroom 627", 6, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 0, ["قاعة", "تدريبية"]),
    ("628", None, "النادي العلمي والتقني (628)", "Science and Technology Club 628", 6, 2, "SERVICES", "SINGLE_WHITE", "U_LOBBY", 1, ["نادي", "علمي", "تقني", "Club"]),
    ("629", None, "معمل تدريبي (629)", "Training Lab 629", 6, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 2, ["معمل", "تدريبي"]),
    ("630", None, "قاعة ومعمل 630", "Room 630", 6, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 3, ["مبنى 06"]),
    ("631", None, "معمل التدرب الإلكتروني (631)", "E-Training Lab 631", 6, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 4, ["تدرب إلكتروني", "E-Training"]),

    # --- North Wing: Library C1 (Ground) & E-Learning C2 (Upper) ---
    ("C1", "المكتبة (C1)", "المكتبة الرئيسية (C1) - الجناح الشمالي بين 06 و07", "Main Library (C1)", 14, 0, "SERVICES", "GLASS_EXTERIOR", "G_LIB_C1", 0, ["مكتبة", "كتب", "C1", "Library"]),
    ("C2", "مصادر التدريب (C2)", "التدريب الإلكتروني ومصادر التدريب (C2 - الجسر الأحمر)", "E-Learning & Training Resources (C2)", 14, 2, "SERVICES", "GLASS_EXTERIOR", "U_C2_BRIDGE", 0, ["C2", "تدريب إلكتروني", "مصادر التدريب", "جسر أحمر"]),

    # --- Building 07 (Ground: v02, v12-v17, v53; Upper + Bridge 07-08: v34, v37, v41/v47, v44) ---
    ("701", "قرطاسية ذكرى (701)", "قرطاسية ذكرى - خدمات طلابية وطباعة (701)", "Thikra Stationery & Student Services 701", 7, 0, "SERVICES", "SINGLE_WHITE", "G_WING_LEFT", 0, ["قرطاسية", "ذكرى", "طباعة", "تصوير", "Stationery"]),
    ("702", None, "ورشة الإلكترونيات الأساسية (702)", "Basic Electronics Workshop 702", 7, 0, "LABS", "SINGLE_WHITE", "G_LEFT_FLANK", 0, ["ورشة", "إلكترونيات أساسية"]),
    ("703", None, "ورشة تأسيسية (703 - الباب المزدوج)", "Fundamental Workshop 703", 7, 0, "LABS", "DOUBLE_WHITE", "G_CENTER_DOUBLE", 0, ["ورشة تأسيسية", "Fundamental", "باب مزدوج"]),
    ("704", None, "معمل وقاعة 704", "Lab / Classroom 704", 7, 0, "LABS", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["معمل", "PLC", "مبنى 07"]),
    ("705", None, "معمل وقاعة الحاسب التدريبي (705)", "Computer Training Lab 705", 7, 0, "LABS", "SINGLE_WHITE", "G_WING_RIGHT", 0, ["حاسب", "قاعة", "705"]),
    ("721", None, "مكتب 721", "Office 721", 7, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 2, ["مبنى 07"]),
    ("722", None, "مكتب 722", "Office 722", 7, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 1, ["مبنى 07"]),
    ("723", None, "مكتب 723 (عند بوابة 07 لجسر 07↔08)", "Office 723", 7, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 0, ["مبنى 07", "جسر"]),
    ("724", None, "مكتب 724 (جسر المكاتب المغلق 07↔08)", "Bridge Office 724 (07-08)", 7, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_7_8", 5, ["جسر", "مكتب"]),
    ("725", None, "مكتب 725 (جسر المكاتب المغلق 07↔08)", "Bridge Office 725 (07-08)", 7, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_7_8", 4, ["جسر", "مكتب"]),
    ("726", None, "مكتب 726 (جسر المكاتب المغلق 07↔08)", "Bridge Office 726 (07-08)", 7, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_7_8", 3, ["جسر", "مكتب"]),
    ("727", None, "قاعة ومعمل 727", "Room / Lab 727", 7, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 0, ["مبنى 07"]),
    ("728", None, "معمل عناصر إلكترونية (728)", "Electronics Devices Lab 728", 7, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 1, ["عناصر إلكترونية", "Devices"]),
    ("729", None, "قاعة ومعمل 729", "Room / Lab 729", 7, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 2, ["مبنى 07"]),
    ("730", None, "ورشة صيانة إلكترونية ومعمل محاكاة (1) (730)", "Electronics Maintenance & Simulation Lab (1) 730", 7, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 3, ["صيانة إلكترونية", "محاكاة", "Multisim", "MATLAB", "Simulation"]),

    # --- Building 08 (Ground: v01, v18, v20, v21; Upper + Bridge 07-08: v37, v44) ---
    ("802", None, "معمل 802 (الباب الأزرق الفاتح)", "Lab 802", 8, 0, "LABS", "SINGLE_BLUE", "G_LEFT_FLANK", 0, ["مبنى 08", "معمل"]),
    ("803", None, "معمل تحكم آلي - MATLAB (803 - الباب المزدوج)", "Automatic Control Lab 803 (MATLAB)", 8, 0, "LABS", "DOUBLE_WHITE", "G_CENTER_DOUBLE", 0, ["تحكم آلي", "Control", "MATLAB", "باب مزدوج"]),
    ("804", None, "معمل وقاعة 804", "Lab / Room 804", 8, 0, "LABS", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["إلكترونيات صناعية", "مبنى 08"]),
    ("805", None, "معمل وقاعة 805 (بجوار دورات المياه)", "Lab / Room 805", 8, 0, "LABS", "SINGLE_WHITE", "G_WING_RIGHT", 0, ["مبنى 08"]),
    ("821", None, "مكتب 821 (جسر المكاتب المغلق 07↔08)", "Bridge Office 821 (07-08)", 8, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_7_8", 2, ["جسر", "مكتب"]),
    ("822", None, "مكتب 822 (جسر المكاتب المغلق 07↔08)", "Bridge Office 822 (07-08)", 8, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_7_8", 1, ["جسر", "مكتب"]),
    ("823", None, "مكتب 823 (جسر المكاتب المغلق 07↔08)", "Bridge Office 823 (07-08)", 8, 2, "SERVICES", "OFFICE_BRIDGE", "U_BRIDGE_7_8", 0, ["جسر", "مكتب"]),
    ("824", None, "مكتب 824 (عند بوابة 80/08 لجسر 07↔08)", "Office 824", 8, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 5, ["بوابة 80", "مبنى 08"]),
    ("825", None, "مكتب وقاعة 825", "Office / Room 825", 8, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 4, ["مبنى 08"]),
    ("826", None, "مكتب وقاعة 826", "Office / Room 826", 8, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 3, ["مبنى 08"]),
    ("827", None, "مكتب وقاعة 827", "Office / Room 827", 8, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 2, ["مبنى 08"]),
    ("828", None, "مكتب وقاعة 828", "Office / Room 828", 8, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 1, ["مبنى 08"]),
    ("829", None, "مكتب وقاعة 829 (عند مدخل 08↔09)", "Office / Room 829", 8, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 0, ["مبنى 08"]),
    ("830", None, "معمل معالجات ومتحكمات دقيقة (830)", "Microprocessor & Microcontroller Lab 830", 8, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 1, ["معالجات", "متحكمات", "Microprocessor", "Multisim", "MATLAB"]),
    ("831", None, "معمل هندسة كهربائية (1) (831)", "Electric Engineering (1) Lab 831", 8, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 2, ["هندسة كهربائية", "Electric Engineering"]),
    ("832", None, "معمل هندسة كهربائية (2) (832)", "Electric Engineering (2) Lab 832", 8, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 3, ["هندسة كهربائية", "Electric Engineering"]),

    # --- Building 09 (Ground: v01 — 904 & 905 confirmed; Upper: v08, v30, v43) ---
    ("904", None, "معمل وقاعة 904", "Lab / Room 904", 9, 0, "LABS", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["مبنى 09"]),
    ("905", None, "معمل وقاعة 905", "Lab / Room 905", 9, 0, "LABS", "SINGLE_WHITE", "G_WING_RIGHT", 0, ["مبنى 09"]),
    ("921", None, "مكتب 921 (عند مخرج درج X 08↔09)", "Office 921", 9, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 5, ["مبنى 09"]),
    ("922", None, "مكتب 922", "Office 922", 9, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 4, ["مبنى 09"]),
    ("923", None, "قاعة تدريبية (923)", "Classroom 923", 9, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 3, ["قاعة", "تدريبية"]),
    ("924", None, "مكتب 924", "Office 924", 9, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 2, ["مبنى 09"]),
    ("925", None, "مكتب 925", "Office 925", 9, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 1, ["مبنى 09"]),
    ("926", None, "مكتب 926 (عند مدخل شرفة 09↔10)", "Office 926", 9, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 0, ["مبنى 09"]),
    ("927", None, "قاعة تدريبية (927)", "Classroom 927", 9, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 2, ["قاعة", "تدريبية"]),
    ("928", None, "رئيس قسم التقنية الإلكترونية (928)", "Head of Electronics Technology Dept 928", 9, 2, "SERVICES", "SINGLE_WHITE", "U_LOBBY", 1, ["رئيس قسم", "إلكترونية", "Head"]),

    # --- Building 10 (Ground: v01, v05, v36; Upper: v09, v43, v45) ---
    ("MED", "العيادة الطبية", "العيادة الطبية (الواجهة الشمالية/الشرقية لمبنى 10)", "Medical Clinic", 10, 0, "SERVICES", "GLASS_EXTERIOR", "G_OUTER_EAST", 0, ["عيادة", "طبية", "إسعاف", "Medical", "Clinic"]),
    ("CAR", "التنسيق الوظيفي", "التنسيق الوظيفي (الواجهة الداخلية لمبنى 10)", "Career Coordination", 10, 0, "SERVICES", "GLASS_EXTERIOR", "G_COURTYARD_EXT", 0, ["تنسيق وظيفي", "وظائف", "Career"]),
    ("FAB", "FAB LAB", "معمل التصنيع الرقمي (FAB LAB CTE Jeddah)", "FAB LAB CTE Jeddah", 10, 0, "LABS", "GLASS_BLUE", "G_FABLAB", 0, ["FAB LAB", "تصنيع رقمي", "3D", "فاب لاب"]),
    ("1001", None, "مكتب وقاعة 1001 (بهو مبنى 10)", "Office / Room 1001", 10, 0, "CLASSROOMS", "WOOD_SINGLE", "G_WING_LEFT", 0, ["مبنى 10"]),
    ("1002", None, "مكتب وقاعة 1002", "Office / Room 1002", 10, 0, "CLASSROOMS", "WOOD_SINGLE", "G_LEFT_FLANK", 0, ["مبنى 10"]),
    ("1003", None, "قاعة ومكتب 1003 (الباب الخشبي المزدوج - الجدار العنابي)", "Oak Double-Door Hall 1003", 10, 0, "CLASSROOMS", "WOOD_DOUBLE", "G_CENTER_DOUBLE", 0, ["باب مزدوج", "عنابي", "مبنى 10"]),
    ("1004", None, "مكتب 1004 (بجوار الاستقبال)", "Office 1004", 10, 0, "SERVICES", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["استقبال", "مبنى 10"]),
    ("1005", None, "مكتب وقاعة 1005", "Office / Room 1005", 10, 0, "CLASSROOMS", "WOOD_SINGLE", "G_WING_RIGHT", 0, ["مبنى 10"]),
    ("1021", None, "مكتب 1021 (عند مخرج شرفة 09↔10)", "Office 1021", 10, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 5, ["مبنى 10"]),
    ("1022", None, "مكتب 1022", "Office 1022", 10, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 4, ["مبنى 10"]),
    ("1023", None, "مكتب 1023", "Office 1023", 10, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 3, ["مبنى 10"]),
    ("1024", None, "مكتب 1024", "Office 1024", 10, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 2, ["مبنى 10"]),
    ("1025", None, "مكتب 1025 (عند مدخل درج X 10↔11)", "Office 1025", 10, 2, "CLASSROOMS", "SINGLE_WHITE", "U_CORRIDOR", 0, ["مبنى 10"]),
    ("1027", None, "قاعة ومعمل 1027", "Classroom / Lab 1027", 10, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 1, ["مبنى 10"]),
    ("1028", None, "معمل المشاريع (1028)", "Projects Lab 1028", 10, 2, "LABS", "SINGLE_WHITE", "U_LOBBY", 2, ["مشاريع", "معمل", "1028"]),
    ("1029", None, "قاعة ومعمل 1029", "Classroom / Lab 1029", 10, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 3, ["مبنى 10"]),

    # --- Building 11 (Ground: v38; Upper: v04) ---
    ("1101", None, "قاعة تدريبية 1101", "Classroom 1101", 11, 0, "CLASSROOMS", "SINGLE_WHITE", "G_WING_LEFT", 0, ["قاعة", "مبنى 11"]),
    ("1102", None, "قاعة دراسية (1102)", "Classroom 1102", 11, 0, "CLASSROOMS", "SINGLE_WHITE", "G_LEFT_FLANK", 0, ["قاعة دراسية", "Classroom"]),
    ("1104", None, "قاعة تدريبية 1104", "Classroom 1104", 11, 0, "CLASSROOMS", "SINGLE_WHITE", "G_RIGHT_FLANK", 0, ["قاعة", "مبنى 11"]),
    ("1105", None, "قاعة تدريبية 1105", "Classroom 1105", 11, 0, "CLASSROOMS", "SINGLE_WHITE", "G_WING_RIGHT", 0, ["قاعة", "مبنى 11"]),
    ("1127", None, "قاعة 1127", "Classroom 1127", 11, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 1, ["مبنى 11"]),
    ("1128", None, "قاعة 1128", "Classroom 1128", 11, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 2, ["مبنى 11"]),
    ("1129", None, "قاعة تدريبية (1129)", "Classroom 1129", 11, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 3, ["قاعة تدريبية", "Classroom"]),

    # --- Building 12 (Ground: v32; Upper: v04) ---
    ("REG",  "القبول والتسجيل", "القبول والتسجيل (مبنى 12 - الأرضي)", "Admission & Registration", 12, 0, "SERVICES", "GLASS_EXTERIOR", "G_B12_REG", 0, ["قبول", "تسجيل", "جداول", "بطاقة", "Registration"]),
    ("COOP", "التدريب التعاوني", "التدريب التعاوني (مبنى 12 - الأرضي)", "Cooperative Training", 12, 0, "SERVICES", "GLASS_EXTERIOR", "G_B12_COOP", 0, ["تدريب تعاوني", "تخرج", "Cooperative"]),
    ("1223", None, "قاعة ومكتب 1223", "Room 1223", 12, 2, "CLASSROOMS", "SINGLE_WHITE", "U_LOBBY", 1, ["حاسب", "مبنى 12"]),
    ("1224", None, "قاعة ومكتب 1224 (رئاسة قسم تقنية الحاسب)", "Room / CS Dept 1224", 12, 2, "SERVICES", "SINGLE_WHITE", "U_LOBBY", 2, ["رئيس قسم", "حاسب", "1224"]),
    ("1229", None, "معمل إدارة أنظمة الشبكات (1229 - الشرفة الجنوبية 01↔12)", "Network Systems Administration Lab 1229", 12, 2, "LABS", "GLASS_EXTERIOR", "U_SOUTH_GALLERY_1229", 0, ["إدارة أنظمة الشبكات", "الشرفة الجنوبية", "1229", "Networks"]),

    # --- Central Courtyard Pavilions & Mosque ---
    ("A1",   "الكافتيريا (A1)", "الكافتيريا المركزية (A1 - الساحة الجنوبية)", "Cafeteria (A1)", 13, 0, "SERVICES", "GLASS_EXTERIOR", "G_PAV_SOUTH", 0, ["كافتيريا", "مطعم", "A1", "Cafeteria"]),
    ("CLUB", "نادي الموهبة", "نادي الموهبة والإبداع / الخيال (علوي الكافتيريا)", "Talent & Innovation Club", 13, 2, "SERVICES", "GLASS_EXTERIOR", "U_CLUB", 0, ["نادي", "موهبة", "إبداع", "خيال", "Club"]),
    ("KNOW", "قاعة المعرفة", "قاعة المعرفة (الساحة الوسطى بين 04 و09)", "Knowledge Hall", 15, 0, "SERVICES", "GLASS_EXTERIOR", "G_PAV_KNOW", 0, ["قاعة المعرفة", "المعرفة", "Knowledge Hall"]),
    ("COUN", "خدمات الإرشاد", "خدمات الإرشاد الطلابي (علوي قاعة المعرفة)", "Counseling Services", 15, 2, "SERVICES", "GLASS_EXTERIOR", "U_COUN", 0, ["إرشاد", "توجيه", "Counseling"]),
    ("MOSQ", "المسجد", "المسجد الجامعي (الواجهة الشرقية)", "Campus Mosque", 8, 0, "SERVICES", "EXTERIOR_GATE", "G_MOSQUE", 0, ["مسجد", "صلاة", "Mosque"]),
]


def build_rooms():
    rooms = []
    for raw, code_ov, name_ar, name_en, bid, flr, cat, dtype, stype, sidx, kws in RAW_ROOMS:
        anc = compute_room_anchors(bid, flr, stype, sidx)
        code = code_ov if code_ov else f"قاعة {raw}"
        rooms.append({
            "id": f"RM_{raw}",
            "rawNumber": raw,
            "code": code,
            "nameAr": name_ar,
            "nameEn": name_en,
            "buildingId": bid,
            "buildingNameAr": BLDG_MAP[bid]["shortAr"],
            "floor": flr,
            "floorLabelAr": "الدور الأرضي" if flr == 0 else "الدور الأول (العلوي)",
            "category": cat,
            "doorType": dtype,
            "slotType": stype,
            "positionDescAr": anc["descAr"],
            "doorPos": anc["doorPos"],
            "waypointPos": anc["waypointPos"],
            "labelPos": anc["labelPos"],
            "doorNormal": anc["doorNormal"],
            "filamentLabelPos": anc["filamentLabelPos"],
            "axis": anc["axis"],
            "isDouble": anc["is_double"],
            "isOpen": anc["is_open"],
            "keywords": list(dict.fromkeys(kws + [raw, code, name_ar, name_en, BLDG_MAP[bid]["shortAr"]])),
        })
    return rooms


# ==============================================================================
# SHARED WALL & COLUMN SPECS (IDENTICAL BETWEEN BLENDER & COLLISION VALIDATOR!)
# Wall dict: {name, floor (0/1), axis ('Y' or 'X'), fixed, start, end, z_base, height, thick, mat, openings: [(center, width, open_h, mat, is_open, is_glass, is_double)]}
# ==============================================================================
def get_academic_walls_and_columns(binfo, rooms_in_bldg):
    bid = binfo["id"]
    bx, by = binfo["x"], binfo["y"]
    s = 1.0 if binfo["side"] == "W" else -1.0
    ov = BUILDING_OVERRIDES.get(bid, {})
    cx_face = bx + s * (HW - 0.15)
    ox_face = bx - s * (HW - 0.15)
    upper_wall_mat = ov.get("upper_wall_mat", "Wall_Cream")
    ground_wall_mat = ov.get("ground_wall_mat", "Wall_Cream")
    dbl_north = ov.get("double_court_north", False)

    walls_f0, walls_f1 = [], []
    cols_f0, cols_f1 = [], []

    # --- Structural Columns (ZERO overlap with doors at dy = +/-3.15!) ---
    for dx in (-HW, HW):
        for dy in (-HD, HD):
            cols_f0.append((f"B{bid:02d}_F0_Corner({dx},{dy})", bx + dx, by + dy, 0.56, 0.56))
            cols_f1.append((f"B{bid:02d}_F1_Corner({dx},{dy})", bx + dx, by + dy, 0.52, 0.52))
    # Courtyard mid-pilasters at dy = +/-1.75 (plinth 0.58 -> [1.46, 2.04], door starts at 2.20 even for DOUBLE!)
    for dy in (-COURT_PILASTER_DY, COURT_PILASTER_DY):
        cols_f0.append((f"B{bid:02d}_F0_CourtPilaster({dy})", bx + s * HW, by + dy, 0.54, 0.54))
        cols_f1.append((f"B{bid:02d}_F1_CourtPilaster({dy})", bx + s * HW, by + dy, 0.50, 0.50))
    # Outer facade mid-pilasters at dy = +/-2.30
    for dy in (-2.30, 2.30):
        cols_f0.append((f"B{bid:02d}_F0_OuterPilaster({dy})", bx - s * HW, by + dy, 0.54, 0.54))
        cols_f1.append((f"B{bid:02d}_F1_OuterPilaster({dy})", bx - s * HW, by + dy, 0.50, 0.50))

    # --- Floor 0 Walls with REAL Cutouts ---
    w_south = SINGLE_DOOR_W
    w_north = DOUBLE_DOOR_W if dbl_north else SINGLE_DOOR_W
    walls_f0.append({
        "name": f"B{bid:02d}_F0_CourtWall", "floor": 0, "axis": "Y", "fixed": cx_face,
        "start": by - HD + 0.15, "end": by + HD - 0.15, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.28, "mat": "Brick_Pink",
        "openings": [
            (by - COURT_DOOR_DY, w_south, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False),
            (by + COURT_DOOR_DY, w_north, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, dbl_north),
        ]
    })
    walls_f0.append({
        "name": f"B{bid:02d}_F0_OuterWall", "floor": 0, "axis": "Y", "fixed": ox_face,
        "start": by - HD + 0.15, "end": by + HD - 0.15, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.28, "mat": "Brick_Pink",
        "openings": []
    })
    # South & North end walls (with side doors + B10 Medical Clinic cutout!)
    for sy_sign in (-1, 1):
        ey = by + sy_sign * (HD - 0.15)
        ops = []
        if bid in (2, 3, 4, 5, 8, 9, 10, 11) and not (bid == 10 and sy_sign == 1):
            ops.append((bx + s * 3.8, SINGLE_DOOR_W, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False))
        if bid == 10 and sy_sign == 1:
            ops.append((bx + 2.5, SINGLE_DOOR_W, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False))
        walls_f0.append({
            "name": f"B{bid:02d}_F0_{'North' if sy_sign > 0 else 'South'}Wall", "floor": 0, "axis": "X", "fixed": ey,
            "start": bx - HW + 0.15, "end": bx + HW - 0.15, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.28, "mat": "Brick_Pink",
            "openings": ops
        })

    # Ground interior central back wall (X = bx - s*4.5) with cutouts for X02/X03/X04
    g_back_ops = []
    g_wing_s_ops, g_wing_n_ops = [], []
    for r in rooms_in_bldg:
        if r["floor"] != 0:
            continue
        st = r["slotType"]
        dmat = "Door_LightBlue" if r["doorType"] == "SINGLE_BLUE" else ("Door_Wood_Oak" if "WOOD" in r["doorType"] else "Door_White")
        is_dbl = r["doorType"] in ("DOUBLE_WHITE", "WOOD_DOUBLE")
        dw = DOUBLE_DOOR_W if is_dbl else 1.15
        if st in ("G_CENTER_DOUBLE", "G_LEFT_FLANK", "G_RIGHT_FLANK"):
            g_back_ops.append((r["doorPos"][1], dw, DOOR_OPEN_H, dmat, False, False, is_dbl))
        elif st == "G_WING_LEFT":
            if s > 0: g_wing_s_ops.append((r["doorPos"][1], dw, DOOR_OPEN_H, dmat, False, False, is_dbl))
            else:     g_wing_n_ops.append((r["doorPos"][1], dw, DOOR_OPEN_H, dmat, False, False, is_dbl))
        elif st == "G_WING_RIGHT":
            if s > 0: g_wing_n_ops.append((r["doorPos"][1], dw, DOOR_OPEN_H, dmat, False, False, is_dbl))
            else:     g_wing_s_ops.append((r["doorPos"][1], dw, DOOR_OPEN_H, dmat, False, False, is_dbl))

    walls_f0.append({
        "name": f"B{bid:02d}_F0_IntBackWall", "floor": 0, "axis": "Y", "fixed": bx - s * 4.5,
        "start": by - 6.7, "end": by + 6.7, "z_base": 0.0, "height": WALL_H_F0 - 0.15, "thick": 0.20, "mat": ground_wall_mat,
        "openings": g_back_ops
    })
    # Short wing partition walls on South & North flanks (leaving center lobby completely open!)
    walls_f0.append({
        "name": f"B{bid:02d}_F0_WingSouthWall", "floor": 0, "axis": "Y", "fixed": bx - s * 2.8,
        "start": by - 6.7, "end": by - 4.4, "z_base": 0.0, "height": WALL_H_F0 - 0.15, "thick": 0.18, "mat": "Wall_Cream",
        "openings": g_wing_s_ops
    })
    walls_f0.append({
        "name": f"B{bid:02d}_F0_WingNorthWall", "floor": 0, "axis": "Y", "fixed": bx - s * 2.8,
        "start": by + 4.4, "end": by + 6.7, "z_base": 0.0, "height": WALL_H_F0 - 0.15, "thick": 0.18, "mat": "Wall_Cream",
        "openings": g_wing_n_ops
    })

    # --- Floor 1 Walls with REAL Cutouts (NO ROOF!) ---
    z1 = FLOOR_Z[2]
    walls_f1.append({
        "name": f"B{bid:02d}_F1_CourtWall", "floor": 1, "axis": "Y", "fixed": cx_face,
        "start": by - HD + 0.15, "end": by + HD - 0.15, "z_base": z1, "height": WALL_H_F1, "thick": 0.28, "mat": "Brick_Pink",
        "openings": []
    })
    walls_f1.append({
        "name": f"B{bid:02d}_F1_OuterWall", "floor": 1, "axis": "Y", "fixed": ox_face,
        "start": by - HD + 0.15, "end": by + HD - 0.15, "z_base": z1, "height": WALL_H_F1, "thick": 0.28, "mat": "Brick_Pink",
        "openings": []
    })
    for sy_sign in (-1, 1):
        ey = by + sy_sign * (HD - 0.15)
        is_dbl_u = (bid in (6, 7) and sy_sign == 1) or (bid in (1, 12) and sy_sign == -1)
        walls_f1.append({
            "name": f"B{bid:02d}_F1_{'North' if sy_sign > 0 else 'South'}Wall", "floor": 1, "axis": "X", "fixed": ey,
            "start": bx - HW + 0.15, "end": bx + HW - 0.15, "z_base": z1, "height": WALL_H_F1, "thick": 0.28, "mat": "Brick_Pink",
            "openings": [(bx + s * 3.0, PORTAL_DOOR_W, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, is_dbl_u)]
        })

    # Upper interior corridor & lobby walls with real door cutouts
    u_corr_ops, u_back_ops, u_south_ops, u_north_ops = [], [], [], []
    for r in rooms_in_bldg:
        if r["floor"] != 2:
            continue
        st = r["slotType"]
        if st in ("U_BRIDGE_5_6", "U_BRIDGE_7_8", "U_SOUTH_GALLERY_1229"):
            continue
        dmat = "Door_LightBlue" if r["doorType"] == "SINGLE_BLUE" else ("Door_Wood_Oak" if "WOOD" in r["doorType"] else "Door_White")
        dx, dy, _ = r["doorPos"]
        if st == "U_CORRIDOR":
            u_corr_ops.append((dy, 1.10, DOOR_OPEN_H, dmat, False, False, False))
        elif st == "U_LOBBY":
            if abs(dx - (bx - s * 5.2)) < 0.4:
                u_back_ops.append((dy, 1.10, DOOR_OPEN_H, dmat, False, False, False))
            elif dy < by:
                u_south_ops.append((dx, 1.10, DOOR_OPEN_H, dmat, False, False, False))
            else:
                u_north_ops.append((dx, 1.10, DOOR_OPEN_H, dmat, False, False, False))

    walls_f1.append({
        "name": f"B{bid:02d}_F1_IntCorrWall", "floor": 1, "axis": "Y", "fixed": bx + s * 4.4,
        "start": by - 6.7, "end": by + 6.7, "z_base": z1, "height": WALL_H_F1 - 0.10, "thick": 0.20, "mat": upper_wall_mat,
        "openings": u_corr_ops
    })
    walls_f1.append({
        "name": f"B{bid:02d}_F1_IntBackWall", "floor": 1, "axis": "Y", "fixed": bx - s * 5.2,
        "start": by - 4.9, "end": by + 4.9, "z_base": z1, "height": WALL_H_F1 - 0.10, "thick": 0.20, "mat": upper_wall_mat,
        "openings": u_back_ops
    })
    x_lo = min(bx - s * 5.2, bx - s * 0.4)
    x_hi = max(bx - s * 5.2, bx - s * 0.4)
    walls_f1.append({
        "name": f"B{bid:02d}_F1_IntLobbySouth", "floor": 1, "axis": "X", "fixed": by - 4.8,
        "start": x_lo, "end": x_hi, "z_base": z1, "height": WALL_H_F1 - 0.10, "thick": 0.20, "mat": upper_wall_mat,
        "openings": u_south_ops
    })
    walls_f1.append({
        "name": f"B{bid:02d}_F1_IntLobbyNorth", "floor": 1, "axis": "X", "fixed": by + 4.8,
        "start": x_lo, "end": x_hi, "z_base": z1, "height": WALL_H_F1 - 0.10, "thick": 0.20, "mat": upper_wall_mat,
        "openings": u_north_ops
    })

    return walls_f0, walls_f1, cols_f0, cols_f1


def get_pavilion_walls_and_columns():
    """Hollow walkable pavilions (Cafeteria, Knowledge Hall, Library) with real open door cutouts!"""
    walls_f0, walls_f1, cols_f0, cols_f1 = [], [], [], []
    z1 = FLOOR_Z[2]

    # --- Cafeteria (A1) at (0, -22.0), hollow walls (12.8 x 9.4) ---
    cx, cy = 0.0, -22.0
    for sy_s, tag in ((-1, "S"), (1, "N")):
        walls_f0.append({
            "name": f"Caf_F0_{tag}", "floor": 0, "axis": "X", "fixed": cy + sy_s * 4.72,
            "start": cx - 6.4, "end": cx + 6.4, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Stucco_Cream",
            "openings": [(3.2, 1.50, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False)]
        })
        walls_f1.append({
            "name": f"Caf_F1_{tag}", "floor": 1, "axis": "X", "fixed": cy + sy_s * 4.50,
            "start": cx - 6.3, "end": cx + 6.3, "z_base": z1, "height": WALL_H_F1, "thick": 0.24, "mat": "Pavilion_BlueGrey",
            "openings": [(0.0, 1.70, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False)]
        })
    for sx_s, tag in ((-1, "W"), (1, "E")):
        walls_f0.append({
            "name": f"Caf_F0_{tag}", "floor": 0, "axis": "Y", "fixed": cx + sx_s * 6.4,
            "start": cy - 4.72, "end": cy + 4.72, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Stucco_Cream",
            "openings": []
        })
        walls_f1.append({
            "name": f"Caf_F1_{tag}", "floor": 1, "axis": "Y", "fixed": cx + sx_s * 6.3,
            "start": cy - 4.50, "end": cy + 4.50, "z_base": z1, "height": WALL_H_F1, "thick": 0.24, "mat": "Pavilion_BlueGrey",
            "openings": []
        })

    # --- Knowledge Hall at (0, +22.0), hollow walls (12.8 x 9.4) ---
    cx, cy = 0.0, 22.0
    walls_f0.append({
        "name": "Know_F0_S", "floor": 0, "axis": "X", "fixed": cy - 4.72,
        "start": cx - 6.4, "end": cx + 6.4, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Stucco_Cream",
        "openings": [(1.6, 2.00, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, True)]
    })
    walls_f0.append({
        "name": "Know_F0_N", "floor": 0, "axis": "X", "fixed": cy + 4.72,
        "start": cx - 6.4, "end": cx + 6.4, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Stucco_Cream",
        "openings": []
    })
    for sy_s, tag in ((-1, "S"), (1, "N")):
        walls_f1.append({
            "name": f"Know_F1_{tag}", "floor": 1, "axis": "X", "fixed": cy + sy_s * 4.50,
            "start": cx - 6.3, "end": cx + 6.3, "z_base": z1, "height": WALL_H_F1, "thick": 0.24, "mat": "Stucco_Cream",
            "openings": [(0.0, 1.70, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False)]
        })
    for sx_s, tag in ((-1, "W"), (1, "E")):
        walls_f0.append({
            "name": f"Know_F0_{tag}", "floor": 0, "axis": "Y", "fixed": cx + sx_s * 6.4,
            "start": cy - 4.72, "end": cy + 4.72, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Stucco_Cream",
            "openings": []
        })
        walls_f1.append({
            "name": f"Know_F1_{tag}", "floor": 1, "axis": "Y", "fixed": cx + sx_s * 6.3,
            "start": cy - 4.50, "end": cy + 4.50, "z_base": z1, "height": WALL_H_F1, "thick": 0.24, "mat": "Stucco_Cream",
            "openings": []
        })

    # --- Library C1 (Floor 0) & C2 (Floor 1) at (0, 58.2), X in [-7.4, +7.4] so ±9.2 walkways & B06/B07 doors stay 100% open! ---
    cx, cy = 0.0, 58.2
    walls_f0.append({
        "name": "Lib_F0_S", "floor": 0, "axis": "X", "fixed": cy - 3.05,
        "start": -7.4, "end": 7.4, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Brick_Pink",
        "openings": [
            (-5.8, 1.80, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, True),
            ( 1.2, 1.40, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False),
            ( 5.8, 1.80, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, True),
        ]
    })
    walls_f0.append({
        "name": "Lib_F0_N", "floor": 0, "axis": "X", "fixed": cy + 4.2,
        "start": -7.4, "end": 7.4, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Stucco_Cream",
        "openings": []
    })
    walls_f1.append({
        "name": "Lib_F1_S", "floor": 1, "axis": "X", "fixed": cy - 2.52,
        "start": -7.4, "end": 7.4, "z_base": z1, "height": WALL_H_F1, "thick": 0.24, "mat": "Stucco_Cream",
        "openings": [(0.5, 1.50, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False)]
    })
    walls_f1.append({
        "name": "Lib_F1_N", "floor": 1, "axis": "X", "fixed": cy + 3.7,
        "start": -7.4, "end": 7.4, "z_base": z1, "height": WALL_H_F1, "thick": 0.24, "mat": "Stucco_Cream",
        "openings": []
    })
    for sx_s, tag in ((-1, "W"), (1, "E")):
        walls_f0.append({
            "name": f"Lib_F0_{tag}", "floor": 0, "axis": "Y", "fixed": sx_s * 7.4,
            "start": cy - 3.05, "end": cy + 4.2, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Stucco_Cream",
            "openings": []
        })
        walls_f1.append({
            "name": f"Lib_F1_{tag}", "floor": 1, "axis": "Y", "fixed": sx_s * 7.4,
            "start": cy - 2.52, "end": cy + 3.7, "z_base": z1, "height": WALL_H_F1, "thick": 0.24, "mat": "Stucco_Cream",
            "openings": []
        })

    # Mid-link modules (FAB LAB at X=+13.8, Y=0.0; Symmetrical link at X=-13.8, Y=0.0)
    # Note: placed between X=10.8..16.8, Y=-2.4..+2.4 so breezeway Y=+3.2..+4.0 is clean if needed — wait:
    # Actually place FAB LAB hollow facing West courtyard, and leave Y = +3.3..+4.0 clear north of it? No, better place at Y=-1.0..+2.6 -> keep north walkway at Y=+3.2?
    # Cleanest: make mid-link module narrower (X=11.0..16.4, Y=-2.6..+2.6) -> clear 1.4m walkways on BOTH sides (Y=-3.3 and Y=+3.3)!
    for sx_m, tag in ((-1, "W"), (1, "E")):
        mx = sx_m * 13.8
        # Front courtyard face of mid-link module (with door cutout)
        front_x = sx_m * 10.8
        door_mat = "Door_Blue_FabLab" if sx_m > 0 else "Glass_Entrance_Lit"
        walls_f0.append({
            "name": f"MidLink_{tag}_Front", "floor": 0, "axis": "Y", "fixed": front_x,
            "start": -2.2, "end": 2.2, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Brick_Pink",
            "openings": [(0.0, 1.40, DOOR_OPEN_H, door_mat, True, True, False)]
        })
        walls_f0.append({
            "name": f"MidLink_{tag}_Back", "floor": 0, "axis": "Y", "fixed": sx_m * 16.4,
            "start": -2.2, "end": 2.2, "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Brick_Pink",
            "openings": []
        })
        for sy_s, stag in ((-1, "S"), (1, "N")):
            walls_f0.append({
                "name": f"MidLink_{tag}_{stag}", "floor": 0, "axis": "X", "fixed": sy_s * 2.2,
                "start": min(front_x, sx_m * 16.4), "end": max(front_x, sx_m * 16.4),
                "z_base": 0.0, "height": WALL_H_F0, "thick": 0.24, "mat": "Brick_Pink",
                "openings": []
            })

    # Colonnade columns (OUTSIDE walkway lanes!)
    for sx in INNER_COLONNADE_X:
        for y in INNER_COLONNADE_YS:
            cols_f0.append((f"InnerCol({sx},{y})", sx, y, 0.56, 0.56))
    for sx in OUTER_COLONNADE_X:
        for y in OUTER_COLONNADE_YS:
            cols_f0.append((f"OuterCol({sx},{y})", sx, y, 0.80, 0.80))
            cols_f1.append((f"OuterCol({sx},{y})", sx, y, 0.56, 0.56))

    # Library colonnade columns (clear of doors at -9.0, 1.2, +9.0)
    for px in (-6.0, -2.5, 4.5, 6.8):
        cols_f0.append((f"LibCol({px},53.8)", px, 53.8, 0.50, 0.50))

    # Enclosed office bridge partition walls (Floor 1, B05<->B06 and B07<->B08)
    for sx_b, tag, ys in ((-1, "W", (41.0, 42.6, 45.4, 47.0)), (1, "E", (40.8, 42.1, 43.4, 44.8, 46.1, 47.4))):
        walls_f1.append({
            "name": f"BridgeOffice_{tag}_Partition", "floor": 1, "axis": "Y", "fixed": sx_b * 17.2,
            "start": 40.0, "end": 48.0, "z_base": z1, "height": WALL_H_F1 - 0.15, "thick": 0.18, "mat": "Wall_Cream",
            "openings": [(oy, 0.95, DOOR_OPEN_H, "Door_Bridge_Office", False, False, False) for oy in ys]
        })
        walls_f1.append({
            "name": f"BridgeOffice_{tag}_Glass", "floor": 1, "axis": "Y", "fixed": sx_b * 11.8,
            "start": 40.0, "end": 48.0, "z_base": z1, "height": WALL_H_F1 - 0.15, "thick": 0.16, "mat": "Glass_Entrance_Lit",
            "openings": [(44.0, 2.20, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, True)]
        })
        walls_f1.append({
            "name": f"BridgeOffice_{tag}_Back", "floor": 1, "axis": "Y", "fixed": sx_b * 19.2,
            "start": 40.0, "end": 48.0, "z_base": z1, "height": WALL_H_F1 - 0.15, "thick": 0.28, "mat": "Brick_Pink",
            "openings": []
        })

    # South gallery back wall (01 <-> 12, Room 1229) — open at ends x = +/-9.5 toward B01/B12!
    walls_f1.append({
        "name": "SouthGallery_Back", "floor": 1, "axis": "X", "fixed": -61.5,
        "start": -8.2, "end": 8.2, "z_base": z1, "height": WALL_H_F1, "thick": 0.28, "mat": "Stucco_Cream",
        "openings": [
            (-4.5, 1.10, DOOR_OPEN_H, "Door_White", False, False, False),
            ( 2.5, 1.30, DOOR_OPEN_H, "Glass_Entrance_Lit", True, True, False),
            ( 6.5, 1.10, DOOR_OPEN_H, "Door_White", False, False, False),
        ]
    })

    return walls_f0, walls_f1, cols_f0, cols_f1


def get_all_walls_and_columns(rooms):
    by_b = {}
    for r in rooms:
        by_b.setdefault(r["buildingId"], []).append(r)
    wf0, wf1, cf0, cf1 = [], [], [], []
    for b in BUILDINGS:
        if b["id"] <= 12:
            a, c, d, e = get_academic_walls_and_columns(b, by_b.get(b["id"], []))
            wf0.extend(a); wf1.extend(c); cf0.extend(d); cf1.extend(e)
    pw0, pw1, pc0, pc1 = get_pavilion_walls_and_columns()
    wf0.extend(pw0); wf1.extend(pw1); cf0.extend(pc0); cf1.extend(pc1)
    return wf0, wf1, cf0, cf1


# ==============================================================================
# COLLISION-FREE 3D NAVIGATION GRAPH (THRESHOLD + CORNER WAYPOINTS!)
# ==============================================================================
def build_collision_free_graph(rooms):
    nodes = {}
    edges = []

    def add_node(nid, pos, floor, bid, ntype, label_ar):
        nodes[nid] = {
            "id": nid,
            "pos": [round(pos[0], 2), round(pos[1], 2), round(pos[2], 2)],
            "floor": floor,
            "buildingId": bid,
            "type": ntype,
            "labelAr": label_ar,
        }

    def add_edge(a, b, etype, label_ar, wheelchair=True, extra_cost=0.0):
        pa, pb = nodes[a]["pos"], nodes[b]["pos"]
        dist = math.sqrt((pa[0] - pb[0]) ** 2 + (pa[1] - pb[1]) ** 2 + (pa[2] - pb[2]) ** 2)
        edges.append({
            "from": a, "to": b, "type": etype, "labelAr": label_ar,
            "distance": round(max(dist, 0.8), 1),
            "cost": round(max(dist, 0.8) + extra_cost, 1),
            "wheelchair": wheelchair,
        })

    # 1. Academic Buildings 01..12: Orthogonal Walkway -> Door Threshold -> Lobby Spine -> Elevator
    for b in BUILDINGS:
        bid = b["id"]
        if bid > 12:
            continue
        bx, by = b["x"], b["y"]
        s = 1.0 if b["side"] == "W" else -1.0
        wx = bx + s * 9.3   # exact centerline of unobstructed terrazzo walkway (+/-9.2)
        dx_door = bx + s * (HW - 0.15)  # doorway centerline (+/-10.65)
        lx_in = bx + s * 3.0            # open ground-floor lobby corridor X
        lx_deep = bx - s * 2.5          # right in front of back wall X02/X03/X04

        # Ground floor nodes
        add_node(f"B{bid:02d}_G_WALK_S", [wx, by - COURT_DOOR_DY, 0.0], 0, bid, "COURTYARD_WALK", f"الرواق الأرضي جنوب {b['shortAr']}")
        add_node(f"B{bid:02d}_G_WALK_N", [wx, by + COURT_DOOR_DY, 0.0], 0, bid, "COURTYARD_WALK", f"الرواق الأرضي شمال {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_WALK_S", f"B{bid:02d}_G_WALK_N", "WALKWAY", f"سر على الرواق الأرضي أمام {b['shortAr']}")

        # South & North doorway thresholds (pass straight through REAL openings!)
        add_node(f"B{bid:02d}_G_LOB_S", [lx_in, by - COURT_DOOR_DY, 0.0], 0, bid, "GROUND_LOBBY", f"مدخل البهو الجنوبي في {b['shortAr']}")
        add_node(f"B{bid:02d}_G_LOB_N", [lx_in, by + COURT_DOOR_DY, 0.0], 0, bid, "GROUND_LOBBY", f"مدخل البهو الشمالي في {b['shortAr']}")
        add_node(f"B{bid:02d}_G_INT",   [lx_in, by, 0.0], 0, bid, "GROUND_LOBBY", f"وسط البهو الأرضي في {b['shortAr']}")
        add_node(f"B{bid:02d}_G_BACK_C",[lx_deep, by, 0.0], 0, bid, "GROUND_LOBBY", f"أمام القاعة المركزية في {b['shortAr']}")
        add_node(f"B{bid:02d}_G_BACK_S",[lx_deep, by - 3.4, 0.0], 0, bid, "GROUND_LOBBY", f"بهو القاعات الجنوبي في {b['shortAr']}")
        add_node(f"B{bid:02d}_G_BACK_N",[lx_deep, by + 3.4, 0.0], 0, bid, "GROUND_LOBBY", f"بهو القاعات الشمالي في {b['shortAr']}")

        add_edge(f"B{bid:02d}_G_WALK_S", f"B{bid:02d}_G_LOB_S", "DOOR", f"ادخل عبر الباب الزجاجي الجنوبي لـ {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_WALK_N", f"B{bid:02d}_G_LOB_N", "DOOR", f"ادخل عبر الباب الزجاجي الشمالي لـ {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_LOB_S", f"B{bid:02d}_G_INT", "CORRIDOR", f"تابع داخل البهو الأرضي لـ {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_LOB_N", f"B{bid:02d}_G_INT", "CORRIDOR", f"تابع داخل البهو الأرضي لـ {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_INT", f"B{bid:02d}_G_BACK_C", "CORRIDOR", f"تقدّم نحو القاعة المركزية في {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_BACK_C", f"B{bid:02d}_G_BACK_S", "CORRIDOR", f"اتجه إلى جناح القاعات داخل {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_BACK_C", f"B{bid:02d}_G_BACK_N", "CORRIDOR", f"اتجه إلى جناح القاعات داخل {b['shortAr']}")

        # Wing corridor junctions for X01 / X05 (completely inside open lobby area!)
        add_node(f"B{bid:02d}_G_WING_S", [bx - s * 1.2, by - 5.6, 0.0], 0, bid, "GROUND_LOBBY", f"جناح الممر الجنوبي في {b['shortAr']}")
        add_node(f"B{bid:02d}_G_WING_N", [bx - s * 1.2, by + 5.6, 0.0], 0, bid, "GROUND_LOBBY", f"جناح الممر الشمالي في {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_LOB_S", f"B{bid:02d}_G_WING_S", "CORRIDOR", f"اتجه للجناح الجانبي في {b['shortAr']}")
        add_edge(f"B{bid:02d}_G_LOB_N", f"B{bid:02d}_G_WING_N", "CORRIDOR", f"اتجه للجناح الجانبي في {b['shortAr']}")

        # Side ground entrance threshold nodes (where applicable)
        if bid in (2, 3, 4, 5, 8, 9, 10, 11):
            if not (bid == 10):
                add_node(f"B{bid:02d}_G_SIDE_N", [bx + s * 3.8, by + 8.5, 0.0], 0, bid, "COURTYARD_WALK", f"المدخل الجانبي الشمالي لـ {b['shortAr']}")
                add_edge(f"B{bid:02d}_G_SIDE_N", f"B{bid:02d}_G_LOB_N", "DOOR", f"ادخل من الباب الجانبي الشمالي لـ {b['shortAr']}")
            add_node(f"B{bid:02d}_G_SIDE_S", [bx + s * 3.8, by - 8.5, 0.0], 0, bid, "COURTYARD_WALK", f"المدخل الجانبي الجنوبي لـ {b['shortAr']}")
            add_edge(f"B{bid:02d}_G_SIDE_S", f"B{bid:02d}_G_LOB_S", "DOOR", f"ادخل من الباب الجانبي الجنوبي لـ {b['shortAr']}")

        # Upper floor nodes (orthogonal along X = bx + s*3.0 corridor spine!)
        ux = bx + s * 3.0
        add_node(f"B{bid:02d}_U_EXT_S", [ux, by - 8.6, 4.4], 2, bid, "UPPER_BRIDGE", f"الشرفة العلوية جنوب {b['shortAr']}")
        add_node(f"B{bid:02d}_U_EXT_N", [ux, by + 8.6, 4.4], 2, bid, "UPPER_BRIDGE", f"الشرفة العلوية شمال {b['shortAr']}")
        add_node(f"B{bid:02d}_U_COR_S", [ux, by - 5.4, 4.4], 2, bid, "UPPER_CORRIDOR", f"بداية الممر العلوي جنوب {b['shortAr']}")
        add_node(f"B{bid:02d}_U_COR",   [ux, by, 4.4], 2, bid, "UPPER_CORRIDOR", f"وسط الممر العلوي في {b['shortAr']}")
        add_node(f"B{bid:02d}_U_COR_N", [ux, by + 5.4, 4.4], 2, bid, "UPPER_CORRIDOR", f"نهاية الممر العلوي شمال {b['shortAr']}")
        add_node(f"B{bid:02d}_U_LOB",   [bx - s * 1.8, by, 4.4], 2, bid, "UPPER_LOBBY", f"البهو العلوي الوسطي في {b['shortAr']}")

        add_edge(f"B{bid:02d}_U_EXT_S", f"B{bid:02d}_U_COR_S", "DOOR", f"ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في {b['shortAr']}")
        add_edge(f"B{bid:02d}_U_EXT_N", f"B{bid:02d}_U_COR_N", "DOOR", f"ادخل عبر الباب الزجاجي الشمالي للدور العلوي في {b['shortAr']}")
        add_edge(f"B{bid:02d}_U_COR_S", f"B{bid:02d}_U_COR", "CORRIDOR", f"سر داخل الممر العلوي في {b['shortAr']}")
        add_edge(f"B{bid:02d}_U_COR", f"B{bid:02d}_U_COR_N", "CORRIDOR", f"سر داخل الممر العلوي في {b['shortAr']}")
        add_edge(f"B{bid:02d}_U_COR", f"B{bid:02d}_U_LOB", "CORRIDOR", f"ادخل إلى البهو العلوي الوسطي في {b['shortAr']}")

        # Vertical Wheelchair Elevator straight up inside the open lobby spine!
        add_edge(f"B{bid:02d}_G_INT", f"B{bid:02d}_U_COR", "ELEVATOR",
                 f"استخدم المصعد الكهربائي المجهز للكراسي المتحركة في {b['shortAr']}", wheelchair=True, extra_cost=12.0)

    # 2. Ground Longitudinal Walkway Spine (X = +/-9.2, 100% column-free!) + Breezeway Junctions
    for side_x, seq, tag in ((-9.2, [1, 2, 3, 4, 5, 6], "W"), (9.2, [12, 11, 10, 9, 8, 7], "E")):
        for a, b in zip(seq, seq[1:]):
            # Walkway between north door of South building and south door of North building via breezeway midpoint
            ya, yb = BLDG_MAP[a]["y"], BLDG_MAP[b]["y"]
            ymid = round((ya + yb) * 0.5, 1)
            j_id = f"J_G_{tag}_{a:02d}_{b:02d}"
            add_node(j_id, [side_x, ymid, 0.0], 0, a, "COURTYARD_WALK", f"ممر الفناء بين مبنى {a:02d} ومبنى {b:02d}")
            add_edge(f"B{a:02d}_G_WALK_N", j_id, "WALKWAY", f"سر على الرواق الأرضي نحو فناء {a:02d}–{b:02d}")
            add_edge(j_id, f"B{b:02d}_G_WALK_S", "WALKWAY", f"تابع على الرواق الأرضي نحو مبنى {b:02d}")

    # Cross-courtyard ground paths at clear row centerlines (avoiding pavilions at Y=-22, +22, +58!)
    for w_id, e_id in ((1, 12), (2, 11), (3, 10), (4, 9), (5, 8), (6, 7)):
        add_edge(f"B{w_id:02d}_G_WALK_S", f"B{e_id:02d}_G_WALK_S", "COURTYARD", f"اعبر الساحة الوسطى بين مبنى {w_id:02d} ومبنى {e_id:02d}")
        if (w_id, e_id) != (6, 7):  # Library C1 occupies Y=55.15..62.4 between B06 & B07 north doors!
            add_edge(f"B{w_id:02d}_G_WALK_N", f"B{e_id:02d}_G_WALK_N", "COURTYARD", f"اعبر الساحة الوسطى بين مبنى {w_id:02d} ومبنى {e_id:02d}")

    # 3. Central Pavilions (Ground & Upper) connected ONLY through real open doors!
    # Cafeteria A1 (Y = -22, doors at X=3.2, Y=-26.72 and Y=-17.28)
    add_node("B13_G_EXT_S", [3.2, -29.0, 0.0], 0, 13, "COURTYARD_WALK", "الساحة الجنوبية أمام الكافتيريا (A1)")
    add_node("B13_G_INT",   [3.2, -22.0, 0.0], 0, 13, "GROUND_LOBBY", "داخل الكافتيريا (A1)")
    add_node("B13_G_EXT_N", [3.2, -15.0, 0.0], 0, 13, "COURTYARD_WALK", "الساحة الشمالية أمام الكافتيريا (A1)")
    add_edge("B13_G_EXT_S", "B13_G_INT", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للكافتيريا (A1)")
    add_edge("B13_G_INT", "B13_G_EXT_N", "DOOR", "اخرج من الباب الزجاجي الشمالي للكافتيريا (A1)")
    # Walk cleanly around Cafeteria on East side (X=+9.2)
    add_edge("B13_G_EXT_S", "B11_G_WALK_N", "COURTYARD", "توجّه بين مبنى 11 والكافتيريا (A1)")
    add_edge("B13_G_EXT_N", "B10_G_WALK_S", "COURTYARD", "توجّه بين مبنى 10 والكافتيريا (A1)")
    # Cafeteria Upper Balcony (02 <-> Club <-> 11) routed orthogonally via Y=-22 (clear of B02/B11 corners!)
    add_node("B13_U_CORN_W",    [-9.5, -22.0, 4.4], 2, 13, "UPPER_BRIDGE", "منعطف شرفة الكافتيريا الغربية")
    add_node("B13_U_CORN_E",    [ 9.5, -22.0, 4.4], 2, 13, "UPPER_BRIDGE", "منعطف شرفة الكافتيريا الشرقية")
    add_node("B13_U_TERRACE_W", [-9.5, -28.0, 4.4], 2, 13, "UPPER_BRIDGE", "الشرفة الغربية لنادي الموهبة (نحو 02)")
    add_node("B13_U_COR",       [ 0.0, -28.0, 4.4], 2, 13, "UPPER_BRIDGE", "الشرفة العلوية لنادي الموهبة والإبداع (فوق الكافتيريا)")
    add_node("B13_U_TERRACE_E", [ 9.5, -28.0, 4.4], 2, 13, "UPPER_BRIDGE", "الشرفة الشرقية لنادي الموهبة (نحو 11)")
    add_edge("B13_U_CORN_W", "B13_U_TERRACE_W", "BRIDGE", "سر على شرفة نادي الموهبة العلوية")
    add_edge("B13_U_TERRACE_W", "B13_U_COR", "BRIDGE", "سر على شرفة نادي الموهبة العلوية")
    add_edge("B13_U_COR", "B13_U_TERRACE_E", "BRIDGE", "سر على شرفة نادي الموهبة العلوية")
    add_edge("B13_U_TERRACE_E", "B13_U_CORN_E", "BRIDGE", "سر على شرفة نادي الموهبة العلوية")

    # Knowledge Hall (Y = +22, South door at X=1.6, Y=17.28)
    add_node("B15_G_EXT", [1.6, 14.5, 0.0], 0, 15, "COURTYARD_WALK", "الساحة الوسطى أمام قاعة المعرفة")
    add_node("B15_G_INT", [1.6, 20.5, 0.0], 0, 15, "GROUND_LOBBY", "داخل قاعة المعرفة")
    add_edge("B15_G_EXT", "B15_G_INT", "DOOR", "ادخل عبر الباب الزجاجي المزدوج لقاعة المعرفة")
    add_edge("B04_G_WALK_N", "B15_G_EXT", "COURTYARD", "توجّه عبر الساحة الوسطى نحو قاعة المعرفة")
    add_edge("B09_G_WALK_N", "B15_G_EXT", "COURTYARD", "توجّه عبر الساحة الوسطى نحو قاعة المعرفة")
    # Knowledge Hall Upper Balcony (04 <-> Counseling <-> 09) routed orthogonally via Y=+22 (clear of B04/B09 corners!)
    add_node("B15_U_CORN_W",    [-9.5, 22.0, 4.4], 2, 15, "UPPER_BRIDGE", "منعطف شرفة قاعة المعرفة الغربية")
    add_node("B15_U_CORN_E",    [ 9.5, 22.0, 4.4], 2, 15, "UPPER_BRIDGE", "منعطف شرفة قاعة المعرفة الشرقية")
    add_node("B15_U_TERRACE_W", [-9.5, 16.0, 4.4], 2, 15, "UPPER_BRIDGE", "الشرفة الغربية لخدمات الإرشاد (نحو 04)")
    add_node("B15_U_COR",       [ 0.0, 16.0, 4.4], 2, 15, "UPPER_BRIDGE", "الشرفة العلوية لخدمات الإرشاد (فوق قاعة المعرفة)")
    add_node("B15_U_TERRACE_E", [ 9.5, 16.0, 4.4], 2, 15, "UPPER_BRIDGE", "الشرفة الشرقية لخدمات الإرشاد (نحو 09)")
    add_edge("B15_U_CORN_W", "B15_U_TERRACE_W", "BRIDGE", "سر على شرفة خدمات الإرشاد العلوية")
    add_edge("B15_U_TERRACE_W", "B15_U_COR", "BRIDGE", "سر على شرفة خدمات الإرشاد العلوية")
    add_edge("B15_U_COR", "B15_U_TERRACE_E", "BRIDGE", "سر على شرفة خدمات الإرشاد العلوية")
    add_edge("B15_U_TERRACE_E", "B15_U_CORN_E", "BRIDGE", "سر على شرفة خدمات الإرشاد العلوية")

    # Library C1 (Ground, door at X=1.2, Y=55.15) & C2 (Upper red-tile bridge Y=54.4)
    add_node("B14_G_EXT", [1.2, 51.0, 0.0], 0, 14, "COURTYARD_WALK", "الساحة الشمالية أمام المكتبة الرئيسية (C1)")
    add_node("B14_G_INT", [1.2, 58.0, 0.0], 0, 14, "GROUND_LOBBY", "داخل المكتبة الرئيسية (C1)")
    add_edge("B14_G_EXT", "B14_G_INT", "DOOR", "ادخل عبر الباب الزجاجي للمكتبة الرئيسية (C1)")
    add_edge("B06_G_WALK_S", "B14_G_EXT", "COURTYARD", "توجّه عبر الساحة الشمالية نحو المكتبة (C1)")
    add_edge("B07_G_WALK_S", "B14_G_EXT", "COURTYARD", "توجّه عبر الساحة الشمالية نحو المكتبة (C1)")
    add_node("B14_U_COR",   [ 0.5, 54.4, 4.4], 2, 14, "UPPER_BRIDGE", "الجسر العلوي الشمالي ذو البلاط الأحمر (C2)")
    add_node("B14_U_W",     [-9.5, 54.4, 4.4], 2, 14, "UPPER_BRIDGE", "طرف الجسر الأحمر الغربي (نحو 06)")
    add_node("B14_U_E",     [ 9.5, 54.4, 4.4], 2, 14, "UPPER_BRIDGE", "طرف الجسر الأحمر الشرقي (نحو 07)")
    add_node("BR_C2_B06_S", [-9.5, 44.0, 4.4], 2, 6,  "UPPER_BRIDGE", "شرفة الاتصال بين الجسر الأحمر ومبنى 06")
    add_node("BR_C2_B07_S", [ 9.5, 44.0, 4.4], 2, 7,  "UPPER_BRIDGE", "شرفة الاتصال بين الجسر الأحمر ومبنى 07")
    add_edge("B14_U_W", "B14_U_COR", "BRIDGE", "سر على الجسر الأحمر نحو مصادر التدريب (C2)")
    add_edge("B14_U_COR", "B14_U_E", "BRIDGE", "سر على الجسر الأحمر نحو مبنى 07")
    add_edge("BR_C2_B06_S", "B14_U_W", "BRIDGE", "اتجه شمالاً نحو الجسر الأحمر (C2)")
    add_edge("BR_C2_B07_S", "B14_U_E", "BRIDGE", "اتجه شمالاً نحو الجسر الأحمر (C2)")

    # 4. Orthogonal Staircase Connections (ZERO diagonal wall cuts!)
    # South 3-Level Tower Stair (01 <-> 12) at (0, -56.0)
    add_node("ST_01_12_BOT", [0.0, -56.0, 0.0], 0, 1, "STAIR_BOT", "أسفل درج البرج الجنوبي ثلاثي المستويات")
    add_node("ST_01_12_TOP", [0.0, -59.2, 4.4], 2, 1, "STAIR_TOP", "أعلى درج البرج الجنوبي (الشرفة الجنوبية)")
    add_edge("ST_01_12_BOT", "ST_01_12_TOP", "STAIR", "اصعد / انزل عبر درج البرج الجنوبي ثلاثي المستويات (01 ↔ 12)", wheelchair=False, extra_cost=3.0)
    add_edge("B01_G_WALK_S", "ST_01_12_BOT", "COURTYARD", "توجّه نحو درج البرج الجنوبي")
    add_edge("B12_G_WALK_S", "ST_01_12_BOT", "COURTYARD", "توجّه نحو درج البرج الجنوبي")

    # South Gallery Upper Bridge (01 <-> 12) at Y = -63.6 (Wait: gallery back wall is Y=-61.5, so gallery walkway is at Y = -59.2!
    # B01_U_EXT_S is at (-15.5, -63.6) -> connect via corner nodes (-15.5, -63.6) -> (-9.5, -63.6) -> (-9.5, -59.2) -> (0, -59.2) -> (9.5, -59.2) -> (9.5, -63.6) -> (15.5, -63.6)!)
    add_node("BR_01_12_MID", [ 2.5, -59.2, 4.4], 2, 12, "UPPER_GALLERY", "الشرفة العلوية الجنوبية أمام معمل 1229")
    add_node("BR_01_12_W",   [-9.5, -59.2, 4.4], 2, 1,  "UPPER_GALLERY", "طرف الشرفة الجنوبية الغربي (مبنى 01)")
    add_node("BR_01_12_W_S", [-9.5, -63.6, 4.4], 2, 1,  "UPPER_GALLERY", "منعطف الشرفة الجنوبية إلى مدخل 01 العلوي")
    add_node("BR_01_12_E",   [ 9.5, -59.2, 4.4], 2, 12, "UPPER_GALLERY", "طرف الشرفة الجنوبية الشرقي (مبنى 12)")
    add_node("BR_01_12_E_S", [ 9.5, -63.6, 4.4], 2, 12, "UPPER_GALLERY", "منعطف الشرفة الجنوبية إلى مدخل 12 العلوي")
    add_edge("ST_01_12_TOP", "BR_01_12_MID", "BRIDGE", "سر على الشرفة العلوية الجنوبية نحو معمل 1229")
    add_edge("ST_01_12_TOP", "BR_01_12_W", "BRIDGE", "سر على الشرفة العلوية الجنوبية نحو مبنى 01")
    add_edge("BR_01_12_MID", "BR_01_12_E", "BRIDGE", "سر على الشرفة العلوية الجنوبية نحو مبنى 12")
    add_edge("BR_01_12_W", "BR_01_12_W_S", "BRIDGE", "انعطف نحو المدخل الجنوبي العلوي لمبنى 01")
    add_edge("BR_01_12_W_S", "B01_U_EXT_S", "BRIDGE", "توجّه إلى باب مبنى 01 العلوي")
    add_edge("BR_01_12_E", "BR_01_12_E_S", "BRIDGE", "انعطف نحو المدخل الجنوبي العلوي لمبنى 12")
    add_edge("BR_01_12_E_S", "B12_U_EXT_S", "BRIDGE", "توجّه إلى باب مبنى 12 العلوي")

    # 4 Butterfly X-Stairs in breezeways (Y = -22, +22, X = +/-18.5) — orthogonal approach via Y = +/-22!
    x_stairs = [
        ("ST_02_03", -18.5, -22.0, 2, 3, "W", "J_G_W_02_03"),
        ("ST_04_05", -18.5,  22.0, 4, 5, "W", "J_G_W_04_05"),
        ("ST_08_09",  18.5,  22.0, 9, 8, "E", "J_G_E_09_08"),
        ("ST_10_11",  18.5, -22.0, 11, 10, "E", "J_G_E_11_10"),
    ]
    for sid, sx, sy, bs, bn, tag, j_ground in x_stairs:
        s_val = 1.0 if tag == "W" else -1.0
        ux = BLDG_MAP[bs]["x"] + s_val * 3.0  # -15.5 or +15.5
        add_node(f"{sid}_BOT", [sx, sy, 0.0], 0, bs, "STAIR_BOT", f"أسفل درج X ({bs:02d} ↔ {bn:02d})")
        add_node(f"{sid}_TOP", [ux, sy, 4.4], 2, bs, "STAIR_TOP", f"أعلى درج X ({bs:02d} ↔ {bn:02d})")
        add_edge(f"{sid}_BOT", f"{sid}_TOP", "STAIR", f"اصعد / انزل عبر درج X المزدوج ({bs:02d} ↔ {bn:02d})", wheelchair=False, extra_cost=3.0)
        add_edge(j_ground, f"{sid}_BOT", "WALKWAY", f"اتجه عبر الممر الفاصل نحو درج X ({bs:02d} ↔ {bn:02d})")
        add_edge(f"{sid}_TOP", f"B{bs:02d}_U_EXT_N", "BRIDGE", f"توجّه إلى باب الدور العلوي في مبنى {bs:02d}")
        add_edge(f"{sid}_TOP", f"B{bn:02d}_U_EXT_S", "BRIDGE", f"توجّه إلى باب الدور العلوي في مبنى {bn:02d}")

    # 2 Dog-leg breezeway stairs (05-06 and 07-08, Y = 44.0) + Enclosed Office Bridges!
    for sid, sx, bs, bn, tag, j_ground in (
        ("ST_05_06", -22.0, 5, 6, "W", "J_G_W_05_06"),
        ("ST_07_08",  22.0, 8, 7, "E", "J_G_E_08_07"),
    ):
        s_val = 1.0 if tag == "W" else -1.0
        ux = BLDG_MAP[bs]["x"] + s_val * 3.0  # -15.5 or +15.5
        br_id = "BR_05_06_MID" if tag == "W" else "BR_07_08_MID"
        add_node(f"{sid}_BOT", [sx, 44.0, 0.0], 0, bs, "STAIR_BOT", f"أسفل درج الممر الملتف ({bs:02d} ↔ {bn:02d})")
        add_node(f"{sid}_TOP", [ux, 44.0, 4.4], 2, bs, "STAIR_TOP", f"أعلى درج الممر الملتف ({bs:02d} ↔ {bn:02d})")
        add_edge(f"{sid}_BOT", f"{sid}_TOP", "STAIR", f"اصعد / انزل عبر درج الممر الملتف ({bs:02d} ↔ {bn:02d})", wheelchair=False, extra_cost=3.0)
        add_edge(j_ground, f"{sid}_BOT", "WALKWAY", f"اتجه عبر الممر الفاصل نحو درج ({bs:02d} ↔ {bn:02d})")
        # Enclosed office bridge hub (right next to ST_TOP, completely clear of partition wall at +/-17.2!)
        add_node(br_id, [ux, 44.0, 4.4], 2, bs, "OFFICE_BRIDGE", f"داخل جسر المكاتب الزجاجي المغلق ({bs:02d} ↔ {bn:02d})")
        add_edge(f"{sid}_TOP", br_id, "ENCLOSED_BRIDGE", f"ادخل إلى جسر المكاتب الزجاجي المغلق ({bs:02d} ↔ {bn:02d})")
        add_edge(f"B{bs:02d}_U_EXT_N", br_id, "ENCLOSED_BRIDGE", f"اعبر البوابة الزجاجية إلى جسر المكاتب المغلق ({bs:02d} ↔ {bn:02d})")
        add_edge(br_id, f"B{bn:02d}_U_EXT_S", "ENCLOSED_BRIDGE", f"تابع داخل جسر المكاتب المغلق إلى مبنى {bn:02d}")

    # North Library 3-Level White Tower Stair (06 <-> 07) at (0, 52.5)
    add_node("ST_06_07_BOT", [0.0, 52.5, 0.0], 0, 6, "STAIR_BOT", "أسفل درج البرج الشمالي الأبيض أمام المكتبة")
    add_node("ST_06_07_TOP", [0.5, 54.4, 4.4], 2, 6, "STAIR_TOP", "أعلى درج البرج الشمالي (الجسر الأحمر C2)")
    add_edge("ST_06_07_BOT", "ST_06_07_TOP", "STAIR", "اصعد / انزل عبر درج البرج الشمالي أمام المكتبة (06 ↔ 07)", wheelchair=False, extra_cost=3.0)
    add_edge("B14_G_EXT", "ST_06_07_BOT", "COURTYARD", "توجّه نحو درج البرج الشمالي الأبيض")
    add_edge("ST_06_07_TOP", "B14_U_COR", "BRIDGE", "اخرج إلى الجسر العلوي ذي البلاط الأحمر (C2)")

    # Pavilion switchback stairs (Cafeteria & Knowledge Hall)
    add_node("ST_CAF_BOT", [8.5, -26.0, 0.0], 0, 13, "STAIR_BOT", "أسفل درج الكافتيريا الصاعد لنادي الموهبة")
    add_node("ST_CAF_TOP", [8.5, -28.0, 4.4], 2, 13, "STAIR_TOP", "أعلى درج الكافتيريا (شرفة نادي الموهبة)")
    add_edge("ST_CAF_BOT", "ST_CAF_TOP", "STAIR", "اصعد / انزل عبر درج جناح الكافتيريا", wheelchair=False, extra_cost=3.0)
    add_edge("B13_G_EXT_S", "ST_CAF_BOT", "COURTYARD", "توجّه نحو درج جناح الكافتيريا")
    add_edge("ST_CAF_TOP", "B13_U_TERRACE_E", "BRIDGE", "ادخل شرفة نادي الموهبة")

    add_node("ST_KNOW_BOT", [8.5, 18.0, 0.0], 0, 15, "STAIR_BOT", "أسفل درج قاعة المعرفة الصاعد لخدمات الإرشاد")
    add_node("ST_KNOW_TOP", [8.5, 16.0, 4.4], 2, 15, "STAIR_TOP", "أعلى درج قاعة المعرفة (شرفة خدمات الإرشاد)")
    add_edge("ST_KNOW_BOT", "ST_KNOW_TOP", "STAIR", "اصعد / انزل عبر درج جناح قاعة المعرفة", wheelchair=False, extra_cost=3.0)
    add_edge("B15_G_EXT", "ST_KNOW_BOT", "COURTYARD", "توجّه نحو درج جناح قاعة المعرفة")
    add_edge("ST_KNOW_TOP", "B15_U_TERRACE_E", "BRIDGE", "ادخل شرفة خدمات الإرشاد")

    # Remaining straight skybridges along corridor axis X = +/-15.5 (01-02, 11-12, 03-04, 09-10)
    add_edge("B01_U_EXT_N", "B02_U_EXT_S", "BRIDGE", "اعبر جسر أكاديمية سامسونج للتقنية الذكية (01 ↔ 02)")
    add_edge("B12_U_EXT_N", "B11_U_EXT_S", "BRIDGE", "اعبر الجسر العلوي الجنوبي الشرقي (12 ↔ 11)")
    add_edge("B03_U_EXT_N", "B04_U_EXT_S", "BRIDGE", "اعبر الممر العلوي المكشوف (03 ↔ 04)")
    add_edge("B10_U_EXT_N", "B09_U_EXT_S", "BRIDGE", "اعبر الشرفة العلوية فوق FAB LAB (10 ↔ 09)")
    # Connect X-Stair tops cleanly onto Pavilion balconies (orthogonal along Y=-22 & Y=+22!)
    add_edge("ST_02_03_TOP", "B13_U_CORN_W", "BRIDGE", "اعبر نحو شرفة الكافتيريا (نادي الموهبة)")
    add_edge("ST_10_11_TOP", "B13_U_CORN_E", "BRIDGE", "اعبر نحو شرفة الكافتيريا (نادي الموهبة)")
    add_edge("ST_04_05_TOP", "B15_U_CORN_W", "BRIDGE", "اعبر نحو شرفة قاعة المعرفة (خدمات الإرشاد)")
    add_edge("ST_08_09_TOP", "B15_U_CORN_E", "BRIDGE", "اعبر نحو شرفة قاعة المعرفة (خدمات الإرشاد)")

    # Twin parallel bridges pass through the real glass portal openings at Y = 44.0!
    add_edge("ST_05_06_TOP", "BR_C2_B06_S", "BRIDGE", "اخرج من بوابة الجسر المغلق نحو الجسرين المتوازيين")
    add_edge("BR_C2_B06_S", "BR_C2_B07_S", "BRIDGE", "اعبر الجسرين العلويين المتوازيين بين 05/06 و08/07")
    add_edge("BR_C2_B07_S", "ST_07_08_TOP", "BRIDGE", "ادخل بوابة الجسر المغلق (07 ↔ 08)")

    # Special outdoor junction nodes for Medical Clinic (routed cleanly NORTH of FAB LAB!) & Mosque (East Promenade)
    add_node("J_G_E_FAB_N", [ 9.2, 3.1, 0.0], 0, 10, "COURTYARD_WALK", "ممر بجانب معمل FAB LAB")
    add_node("J_G_E_MED_N", [21.0, 3.1, 0.0], 0, 10, "COURTYARD_WALK", "الممر الجانبي المغطى نحو العيادة الطبية")
    add_node("J_G_E_MED_E", [21.0, 0.0, 0.0], 0, 10, "COURTYARD_WALK", "فناء برج الاتصالات أمام العيادة الطبية")
    add_edge("J_G_E_10_09", "J_G_E_FAB_N", "WALKWAY", "انعطف شمالاً بجوار باب FAB LAB")
    add_edge("J_G_E_FAB_N", "J_G_E_MED_N", "WALKWAY", "اعبر الممر الجانبي بين مبنى 09 ومبنى 10 نحو العيادة الطبية")
    add_edge("J_G_E_MED_N", "J_G_E_MED_E", "WALKWAY", "توجّه إلى فناء العيادة الطبية")

    add_node("J_G_E_MOSQ_J", [32.0, 22.0, 0.0], 0, 8, "COURTYARD_WALK", "الممشى الشرقي الخارجي أمام المسجد")
    add_edge("J_G_E_09_08", "J_G_E_MOSQ_J", "WALKWAY", "اعبر الممر الجانبي بين مبنى 08 ومبنى 09 نحو المسجد الجامعي")

    # 5. Connect EVERY SINGLE Room Waypoint Node orthogonally (ZERO wall cuts!)
    for r in rooms:
        rid = r["id"]
        bid = r["buildingId"]
        flr = r["floor"]
        st = r["slotType"]
        add_node(rid, r["waypointPos"], flr, bid, "ROOM", f"{r['code']} - {r['nameAr']}")

        if st == "G_COURTYARD_EXT":
            suffix = "S" if r["waypointPos"][1] < BLDG_MAP[bid]["y"] else "N"
            add_edge(rid, f"B{bid:02d}_G_WALK_{suffix}", "ROOM_DOOR", f"توجّه إلى مدخل {r['nameAr']}")
        elif st == "G_GATE_E":
            add_edge(rid, "J_G_E_12_11", "ROOM_DOOR", f"توجّه إلى {r['nameAr']}")
        elif st == "G_B12_REG":
            add_edge(rid, "B12_G_WALK_S", "ROOM_DOOR", f"توجّه إلى {r['nameAr']}")
        elif st == "G_B12_COOP":
            add_edge(rid, "B12_G_WALK_N", "ROOM_DOOR", f"توجّه إلى {r['nameAr']}")
        elif st == "G_FABLAB":
            add_edge(rid, "J_G_E_10_09", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_OUTER_EAST":  # Medical Clinic
            add_edge(rid, "J_G_E_MED_E", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_MOSQUE":
            add_edge(rid, "J_G_E_MOSQ_J", "ROOM_DOOR", f"توجّه إلى {r['nameAr']}")
        elif st == "G_PAV_SOUTH":
            add_edge(rid, "B13_G_EXT_S", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_PAV_KNOW":
            add_edge(rid, "B15_G_EXT", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_LIB_C1":
            add_edge(rid, "B14_G_EXT", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_CENTER_DOUBLE":
            add_edge(rid, f"B{bid:02d}_G_BACK_C", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_LEFT_FLANK":
            s_val = 1.0 if BLDG_MAP[bid]["side"] == "W" else -1.0
            add_edge(rid, f"B{bid:02d}_G_BACK_{'S' if s_val > 0 else 'N'}", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_RIGHT_FLANK":
            s_val = 1.0 if BLDG_MAP[bid]["side"] == "W" else -1.0
            add_edge(rid, f"B{bid:02d}_G_BACK_{'N' if s_val > 0 else 'S'}", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_WING_LEFT":
            s_val = 1.0 if BLDG_MAP[bid]["side"] == "W" else -1.0
            add_edge(rid, f"B{bid:02d}_G_WING_{'S' if s_val > 0 else 'N'}", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "G_WING_RIGHT":
            s_val = 1.0 if BLDG_MAP[bid]["side"] == "W" else -1.0
            add_edge(rid, f"B{bid:02d}_G_WING_{'N' if s_val > 0 else 'S'}", "ROOM_DOOR", f"توجّه إلى باب {r['nameAr']}")
        elif st == "U_BRIDGE_5_6":
            add_edge(rid, "BR_05_06_MID", "ROOM_DOOR", f"داخل جسر المكاتب المغلق (05↔06) عند باب {r['nameAr']}")
        elif st == "U_BRIDGE_7_8":
            add_edge(rid, "BR_07_08_MID", "ROOM_DOOR", f"داخل جسر المكاتب المغلق (07↔08) عند باب {r['nameAr']}")
        elif st == "U_SOUTH_GALLERY_1229":
            add_edge(rid, "BR_01_12_MID", "ROOM_DOOR", f"على الشرفة العلوية الجنوبية عند باب {r['nameAr']}")
        elif st in ("U_C2_BRIDGE", "U_CLUB", "U_COUN"):
            add_edge(rid, f"B{bid:02d}_U_COR", "ROOM_DOOR", f"مباشرة على الشرفة العلوية عند باب {r['nameAr']}")
        elif st == "U_CORRIDOR":
            wy = r["waypointPos"][1]
            by = BLDG_MAP[bid]["y"]
            target_hub = f"B{bid:02d}_U_COR_S" if wy < by - 2.2 else (f"B{bid:02d}_U_COR_N" if wy > by + 2.2 else f"B{bid:02d}_U_COR")
            add_edge(rid, target_hub, "ROOM_DOOR", f"على طول الممر العلوي في {BLDG_MAP[bid]['shortAr']} عند باب {r['nameAr']}")
        elif st == "U_LOBBY":
            add_edge(rid, f"B{bid:02d}_U_LOB", "ROOM_DOOR", f"داخل البهو العلوي الوسطي في {BLDG_MAP[bid]['shortAr']} عند باب {r['nameAr']}")

    return {"nodes": nodes, "edges": edges}
