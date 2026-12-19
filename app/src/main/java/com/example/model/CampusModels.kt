package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.InnovationPurple
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.TacticalGold
import java.util.PriorityQueue
import kotlin.math.roundToInt

/**
 * Metric 3D vector in Filament / glTF Y-Up world space:
 *   x = Blender X (+East)
 *   y = Blender Z (+Up: 0.0m Ground, 4.4m 1st/Upper)
 *   z = -Blender Y (+South, -North)
 */
data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float
)

enum class StepStage(val arabicLabel: String) {
    EXTERIOR("مسار خارجي"),
    VERTICAL("انتقال رأسي"),
    CORRIDOR("ممر داخلي"),
    ARRIVAL("نقطة الوصول")
}

data class NavigationStep(
    val stepIndex: Int,
    val stage: StepStage,
    val title: String,
    val instruction: String,
    val voiceGuidanceArabic: String,
    val distanceMeters: Int,
    val landmarkIconType: String, // "GATE", "ELEVATOR", "CORRIDOR", "ROOM", "BRIDGE"
    val targetTurnAngle: Float = 0f,
    val sideDoorsInSegment: List<String> = emptyList(),
    val waypoints: List<Vec3> = emptyList(),
    val floorNumber: Int = 0
)

enum class HallCategory(val label: String) {
    ALL("الكل"),
    CLASSROOMS("قاعات"),
    LABS("معامل"),
    SERVICES("خدمات")
}

data class CampusBuilding(
    val id: Int,
    val glbMeshName: String,
    val shortTitle: String,
    val officialName: String,
    val floorsCount: Int,
    val entrancesCount: Int,
    val colorName: String,
    val tacticalColor: Color,
    val description: String,
    val gridX: Float,
    val gridZ: Float,
    val widthUnits: Float,
    val depthUnits: Float,
    val radarAngleDeg: Float,
    val radarDistanceRatio: Float,
    val energySavingPercent: Int,
    val crowdLoadPercent: Int
)

data class CampusHall(
    val code: String,
    val rawNumber: String,
    val officialName: String,
    val englishName: String,
    val buildingId: Int,
    val buildingName: String,
    val floorNumber: Int, // 0 = Ground, 2 = 1st-Upper (4.4m)
    val floorLabel: String,
    val capacityLabel: String,
    val category: HallCategory,
    val isAvailableNow: Boolean,
    val liveStatusText: String,
    val currentLecturer: String,
    val currentTopic: String,
    val isWheelchairAccessible: Boolean,
    val radarAzimuthDeg: Float,
    val doorPositionDesc: String,
    val doorTypeLabel: String,
    val graphNodeId: String,
    val worldX: Float, // Blender X
    val worldY: Float, // Blender Y
    val worldZ: Float, // Blender Z (0.0 or 4.4)
    val labelFilamentX: Float,
    val labelFilamentY: Float, // Eye-level: floorY + 1.70f
    val labelFilamentZ: Float,
    val doorNormalX: Float,
    val doorNormalZ: Float,
    val steps: List<NavigationStep>,
    val specialtyKeywords: List<String>
) {
    val totalDistanceMeters: Int
        get() = steps.sumOf { it.distanceMeters }

    val estimatedWalkMinutes: Int
        get() = ((totalDistanceMeters / 75f).roundToInt()).coerceAtLeast(1)

    val doorFilamentPos: Vec3
        get() = Vec3(worldX, worldZ, -worldY)

    val labelFilamentPos: Vec3
        get() = Vec3(labelFilamentX, labelFilamentY, labelFilamentZ)
}

data class WingRenderInfo(
    val buildingId: Int,
    val buildingLabel: String,
    val floorLabel: String,
    val leftRooms: List<String>,
    val rightRooms: List<String>,
    val connectedBridges: List<String>,
    val stairLandmark: String
)

data class FeasibilityMetric(
    val id: String,
    val title: String,
    val subtitle: String,
    val highlightValue: String,
    val description: String,
    val progressRatio: Float,
    val accentColor: Color
)

data class RoadmapMilestone(
    val number: String,
    val title: String,
    val englishSubtitle: String,
    val bulletPoints: List<String>,
    val statusBadge: String,
    val accentColor: Color
)

/**
 * Verified collision-free 3D Dijkstra campus routing graph (416 nodes, 466 edges)
 * generated from scripts/campus_layout.py (0 wall collisions, 0 column collisions, 0 door-column overlaps).
 */
object CampusRouteGraph {

    const val GROUND_Y: Float = 0.0f
    const val UPPER_Y: Float = 4.4f
    const val EYE_HEIGHT_METERS: Float = 1.65f
    const val LABEL_HEIGHT_METERS: Float = 1.70f

    fun blenderToFilament(bx: Float, by: Float, bz: Float): Vec3 = Vec3(bx, bz, -by)

    data class GraphNode(
        val id: String,
        val x: Float,
        val y: Float,
        val z: Float,
        val floor: Int,
        val buildingId: Int,
        val type: String,
        val labelAr: String
    ) {
        fun toFilament(): Vec3 = blenderToFilament(x, y, z)
    }

    data class GraphEdge(
        val from: String,
        val to: String,
        val type: String,
        val labelAr: String,
        val distanceMeters: Float,
        val cost: Float,
        val wheelchair: Boolean
    )

    val graphNodes: Map<String, GraphNode> = buildMap {

        put("B01_G_WALK_S", GraphNode("B01_G_WALK_S", -9.2f, -58.15f, 0.0f, 0, 1, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 01"))
        put("B01_G_WALK_N", GraphNode("B01_G_WALK_N", -9.2f, -51.85f, 0.0f, 0, 1, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 01"))
        put("B01_G_LOB_S", GraphNode("B01_G_LOB_S", -15.5f, -58.15f, 0.0f, 0, 1, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 01"))
        put("B01_G_LOB_N", GraphNode("B01_G_LOB_N", -15.5f, -51.85f, 0.0f, 0, 1, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 01"))
        put("B01_G_INT", GraphNode("B01_G_INT", -15.5f, -55.0f, 0.0f, 0, 1, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 01"))
        put("B01_G_BACK_C", GraphNode("B01_G_BACK_C", -21.0f, -55.0f, 0.0f, 0, 1, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 01"))
        put("B01_G_BACK_S", GraphNode("B01_G_BACK_S", -21.0f, -58.4f, 0.0f, 0, 1, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 01"))
        put("B01_G_BACK_N", GraphNode("B01_G_BACK_N", -21.0f, -51.6f, 0.0f, 0, 1, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 01"))
        put("B01_G_WING_S", GraphNode("B01_G_WING_S", -19.7f, -60.6f, 0.0f, 0, 1, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 01"))
        put("B01_G_WING_N", GraphNode("B01_G_WING_N", -19.7f, -49.4f, 0.0f, 0, 1, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 01"))
        put("B01_U_EXT_S", GraphNode("B01_U_EXT_S", -15.5f, -63.6f, 4.4f, 2, 1, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 01"))
        put("B01_U_EXT_N", GraphNode("B01_U_EXT_N", -15.5f, -46.4f, 4.4f, 2, 1, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 01"))
        put("B01_U_COR_S", GraphNode("B01_U_COR_S", -15.5f, -60.4f, 4.4f, 2, 1, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 01"))
        put("B01_U_COR", GraphNode("B01_U_COR", -15.5f, -55.0f, 4.4f, 2, 1, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 01"))
        put("B01_U_COR_N", GraphNode("B01_U_COR_N", -15.5f, -49.6f, 4.4f, 2, 1, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 01"))
        put("B01_U_LOB", GraphNode("B01_U_LOB", -20.3f, -55.0f, 4.4f, 2, 1, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 01"))
        put("B02_G_WALK_S", GraphNode("B02_G_WALK_S", -9.2f, -36.15f, 0.0f, 0, 2, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 02"))
        put("B02_G_WALK_N", GraphNode("B02_G_WALK_N", -9.2f, -29.85f, 0.0f, 0, 2, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 02"))
        put("B02_G_LOB_S", GraphNode("B02_G_LOB_S", -15.5f, -36.15f, 0.0f, 0, 2, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 02"))
        put("B02_G_LOB_N", GraphNode("B02_G_LOB_N", -15.5f, -29.85f, 0.0f, 0, 2, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 02"))
        put("B02_G_INT", GraphNode("B02_G_INT", -15.5f, -33.0f, 0.0f, 0, 2, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 02"))
        put("B02_G_BACK_C", GraphNode("B02_G_BACK_C", -21.0f, -33.0f, 0.0f, 0, 2, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 02"))
        put("B02_G_BACK_S", GraphNode("B02_G_BACK_S", -21.0f, -36.4f, 0.0f, 0, 2, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 02"))
        put("B02_G_BACK_N", GraphNode("B02_G_BACK_N", -21.0f, -29.6f, 0.0f, 0, 2, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 02"))
        put("B02_G_WING_S", GraphNode("B02_G_WING_S", -19.7f, -38.6f, 0.0f, 0, 2, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 02"))
        put("B02_G_WING_N", GraphNode("B02_G_WING_N", -19.7f, -27.4f, 0.0f, 0, 2, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 02"))
        put("B02_G_SIDE_N", GraphNode("B02_G_SIDE_N", -14.7f, -24.5f, 0.0f, 0, 2, "COURTYARD_WALK", "المدخل الجانبي الشمالي لـ مبنى 02"))
        put("B02_G_SIDE_S", GraphNode("B02_G_SIDE_S", -14.7f, -41.5f, 0.0f, 0, 2, "COURTYARD_WALK", "المدخل الجانبي الجنوبي لـ مبنى 02"))
        put("B02_U_EXT_S", GraphNode("B02_U_EXT_S", -15.5f, -41.6f, 4.4f, 2, 2, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 02"))
        put("B02_U_EXT_N", GraphNode("B02_U_EXT_N", -15.5f, -24.4f, 4.4f, 2, 2, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 02"))
        put("B02_U_COR_S", GraphNode("B02_U_COR_S", -15.5f, -38.4f, 4.4f, 2, 2, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 02"))
        put("B02_U_COR", GraphNode("B02_U_COR", -15.5f, -33.0f, 4.4f, 2, 2, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 02"))
        put("B02_U_COR_N", GraphNode("B02_U_COR_N", -15.5f, -27.6f, 4.4f, 2, 2, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 02"))
        put("B02_U_LOB", GraphNode("B02_U_LOB", -20.3f, -33.0f, 4.4f, 2, 2, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 02"))
        put("B03_G_WALK_S", GraphNode("B03_G_WALK_S", -9.2f, -14.15f, 0.0f, 0, 3, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 03"))
        put("B03_G_WALK_N", GraphNode("B03_G_WALK_N", -9.2f, -7.85f, 0.0f, 0, 3, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 03"))
        put("B03_G_LOB_S", GraphNode("B03_G_LOB_S", -15.5f, -14.15f, 0.0f, 0, 3, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 03"))
        put("B03_G_LOB_N", GraphNode("B03_G_LOB_N", -15.5f, -7.85f, 0.0f, 0, 3, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 03"))
        put("B03_G_INT", GraphNode("B03_G_INT", -15.5f, -11.0f, 0.0f, 0, 3, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 03"))
        put("B03_G_BACK_C", GraphNode("B03_G_BACK_C", -21.0f, -11.0f, 0.0f, 0, 3, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 03"))
        put("B03_G_BACK_S", GraphNode("B03_G_BACK_S", -21.0f, -14.4f, 0.0f, 0, 3, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 03"))
        put("B03_G_BACK_N", GraphNode("B03_G_BACK_N", -21.0f, -7.6f, 0.0f, 0, 3, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 03"))
        put("B03_G_WING_S", GraphNode("B03_G_WING_S", -19.7f, -16.6f, 0.0f, 0, 3, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 03"))
        put("B03_G_WING_N", GraphNode("B03_G_WING_N", -19.7f, -5.4f, 0.0f, 0, 3, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 03"))
        put("B03_G_SIDE_N", GraphNode("B03_G_SIDE_N", -14.7f, -2.5f, 0.0f, 0, 3, "COURTYARD_WALK", "المدخل الجانبي الشمالي لـ مبنى 03"))
        put("B03_G_SIDE_S", GraphNode("B03_G_SIDE_S", -14.7f, -19.5f, 0.0f, 0, 3, "COURTYARD_WALK", "المدخل الجانبي الجنوبي لـ مبنى 03"))
        put("B03_U_EXT_S", GraphNode("B03_U_EXT_S", -15.5f, -19.6f, 4.4f, 2, 3, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 03"))
        put("B03_U_EXT_N", GraphNode("B03_U_EXT_N", -15.5f, -2.4f, 4.4f, 2, 3, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 03"))
        put("B03_U_COR_S", GraphNode("B03_U_COR_S", -15.5f, -16.4f, 4.4f, 2, 3, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 03"))
        put("B03_U_COR", GraphNode("B03_U_COR", -15.5f, -11.0f, 4.4f, 2, 3, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 03"))
        put("B03_U_COR_N", GraphNode("B03_U_COR_N", -15.5f, -5.6f, 4.4f, 2, 3, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 03"))
        put("B03_U_LOB", GraphNode("B03_U_LOB", -20.3f, -11.0f, 4.4f, 2, 3, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 03"))
        put("B04_G_WALK_S", GraphNode("B04_G_WALK_S", -9.2f, 7.85f, 0.0f, 0, 4, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 04"))
        put("B04_G_WALK_N", GraphNode("B04_G_WALK_N", -9.2f, 14.15f, 0.0f, 0, 4, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 04"))
        put("B04_G_LOB_S", GraphNode("B04_G_LOB_S", -15.5f, 7.85f, 0.0f, 0, 4, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 04"))
        put("B04_G_LOB_N", GraphNode("B04_G_LOB_N", -15.5f, 14.15f, 0.0f, 0, 4, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 04"))
        put("B04_G_INT", GraphNode("B04_G_INT", -15.5f, 11.0f, 0.0f, 0, 4, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 04"))
        put("B04_G_BACK_C", GraphNode("B04_G_BACK_C", -21.0f, 11.0f, 0.0f, 0, 4, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 04"))
        put("B04_G_BACK_S", GraphNode("B04_G_BACK_S", -21.0f, 7.6f, 0.0f, 0, 4, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 04"))
        put("B04_G_BACK_N", GraphNode("B04_G_BACK_N", -21.0f, 14.4f, 0.0f, 0, 4, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 04"))
        put("B04_G_WING_S", GraphNode("B04_G_WING_S", -19.7f, 5.4f, 0.0f, 0, 4, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 04"))
        put("B04_G_WING_N", GraphNode("B04_G_WING_N", -19.7f, 16.6f, 0.0f, 0, 4, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 04"))
        put("B04_G_SIDE_N", GraphNode("B04_G_SIDE_N", -14.7f, 19.5f, 0.0f, 0, 4, "COURTYARD_WALK", "المدخل الجانبي الشمالي لـ مبنى 04"))
        put("B04_G_SIDE_S", GraphNode("B04_G_SIDE_S", -14.7f, 2.5f, 0.0f, 0, 4, "COURTYARD_WALK", "المدخل الجانبي الجنوبي لـ مبنى 04"))
        put("B04_U_EXT_S", GraphNode("B04_U_EXT_S", -15.5f, 2.4f, 4.4f, 2, 4, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 04"))
        put("B04_U_EXT_N", GraphNode("B04_U_EXT_N", -15.5f, 19.6f, 4.4f, 2, 4, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 04"))
        put("B04_U_COR_S", GraphNode("B04_U_COR_S", -15.5f, 5.6f, 4.4f, 2, 4, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 04"))
        put("B04_U_COR", GraphNode("B04_U_COR", -15.5f, 11.0f, 4.4f, 2, 4, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 04"))
        put("B04_U_COR_N", GraphNode("B04_U_COR_N", -15.5f, 16.4f, 4.4f, 2, 4, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 04"))
        put("B04_U_LOB", GraphNode("B04_U_LOB", -20.3f, 11.0f, 4.4f, 2, 4, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 04"))
        put("B05_G_WALK_S", GraphNode("B05_G_WALK_S", -9.2f, 29.85f, 0.0f, 0, 5, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 05"))
        put("B05_G_WALK_N", GraphNode("B05_G_WALK_N", -9.2f, 36.15f, 0.0f, 0, 5, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 05"))
        put("B05_G_LOB_S", GraphNode("B05_G_LOB_S", -15.5f, 29.85f, 0.0f, 0, 5, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 05"))
        put("B05_G_LOB_N", GraphNode("B05_G_LOB_N", -15.5f, 36.15f, 0.0f, 0, 5, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 05"))
        put("B05_G_INT", GraphNode("B05_G_INT", -15.5f, 33.0f, 0.0f, 0, 5, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 05"))
        put("B05_G_BACK_C", GraphNode("B05_G_BACK_C", -21.0f, 33.0f, 0.0f, 0, 5, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 05"))
        put("B05_G_BACK_S", GraphNode("B05_G_BACK_S", -21.0f, 29.6f, 0.0f, 0, 5, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 05"))
        put("B05_G_BACK_N", GraphNode("B05_G_BACK_N", -21.0f, 36.4f, 0.0f, 0, 5, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 05"))
        put("B05_G_WING_S", GraphNode("B05_G_WING_S", -19.7f, 27.4f, 0.0f, 0, 5, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 05"))
        put("B05_G_WING_N", GraphNode("B05_G_WING_N", -19.7f, 38.6f, 0.0f, 0, 5, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 05"))
        put("B05_G_SIDE_N", GraphNode("B05_G_SIDE_N", -14.7f, 41.5f, 0.0f, 0, 5, "COURTYARD_WALK", "المدخل الجانبي الشمالي لـ مبنى 05"))
        put("B05_G_SIDE_S", GraphNode("B05_G_SIDE_S", -14.7f, 24.5f, 0.0f, 0, 5, "COURTYARD_WALK", "المدخل الجانبي الجنوبي لـ مبنى 05"))
        put("B05_U_EXT_S", GraphNode("B05_U_EXT_S", -15.5f, 24.4f, 4.4f, 2, 5, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 05"))
        put("B05_U_EXT_N", GraphNode("B05_U_EXT_N", -15.5f, 41.6f, 4.4f, 2, 5, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 05"))
        put("B05_U_COR_S", GraphNode("B05_U_COR_S", -15.5f, 27.6f, 4.4f, 2, 5, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 05"))
        put("B05_U_COR", GraphNode("B05_U_COR", -15.5f, 33.0f, 4.4f, 2, 5, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 05"))
        put("B05_U_COR_N", GraphNode("B05_U_COR_N", -15.5f, 38.4f, 4.4f, 2, 5, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 05"))
        put("B05_U_LOB", GraphNode("B05_U_LOB", -20.3f, 33.0f, 4.4f, 2, 5, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 05"))
        put("B06_G_WALK_S", GraphNode("B06_G_WALK_S", -9.2f, 51.85f, 0.0f, 0, 6, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 06"))
        put("B06_G_WALK_N", GraphNode("B06_G_WALK_N", -9.2f, 58.15f, 0.0f, 0, 6, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 06"))
        put("B06_G_LOB_S", GraphNode("B06_G_LOB_S", -15.5f, 51.85f, 0.0f, 0, 6, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 06"))
        put("B06_G_LOB_N", GraphNode("B06_G_LOB_N", -15.5f, 58.15f, 0.0f, 0, 6, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 06"))
        put("B06_G_INT", GraphNode("B06_G_INT", -15.5f, 55.0f, 0.0f, 0, 6, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 06"))
        put("B06_G_BACK_C", GraphNode("B06_G_BACK_C", -21.0f, 55.0f, 0.0f, 0, 6, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 06"))
        put("B06_G_BACK_S", GraphNode("B06_G_BACK_S", -21.0f, 51.6f, 0.0f, 0, 6, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 06"))
        put("B06_G_BACK_N", GraphNode("B06_G_BACK_N", -21.0f, 58.4f, 0.0f, 0, 6, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 06"))
        put("B06_G_WING_S", GraphNode("B06_G_WING_S", -19.7f, 49.4f, 0.0f, 0, 6, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 06"))
        put("B06_G_WING_N", GraphNode("B06_G_WING_N", -19.7f, 60.6f, 0.0f, 0, 6, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 06"))
        put("B06_U_EXT_S", GraphNode("B06_U_EXT_S", -15.5f, 46.4f, 4.4f, 2, 6, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 06"))
        put("B06_U_EXT_N", GraphNode("B06_U_EXT_N", -15.5f, 63.6f, 4.4f, 2, 6, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 06"))
        put("B06_U_COR_S", GraphNode("B06_U_COR_S", -15.5f, 49.6f, 4.4f, 2, 6, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 06"))
        put("B06_U_COR", GraphNode("B06_U_COR", -15.5f, 55.0f, 4.4f, 2, 6, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 06"))
        put("B06_U_COR_N", GraphNode("B06_U_COR_N", -15.5f, 60.4f, 4.4f, 2, 6, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 06"))
        put("B06_U_LOB", GraphNode("B06_U_LOB", -20.3f, 55.0f, 4.4f, 2, 6, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 06"))
        put("B07_G_WALK_S", GraphNode("B07_G_WALK_S", 9.2f, 51.85f, 0.0f, 0, 7, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 07"))
        put("B07_G_WALK_N", GraphNode("B07_G_WALK_N", 9.2f, 58.15f, 0.0f, 0, 7, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 07"))
        put("B07_G_LOB_S", GraphNode("B07_G_LOB_S", 15.5f, 51.85f, 0.0f, 0, 7, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 07"))
        put("B07_G_LOB_N", GraphNode("B07_G_LOB_N", 15.5f, 58.15f, 0.0f, 0, 7, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 07"))
        put("B07_G_INT", GraphNode("B07_G_INT", 15.5f, 55.0f, 0.0f, 0, 7, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 07"))
        put("B07_G_BACK_C", GraphNode("B07_G_BACK_C", 21.0f, 55.0f, 0.0f, 0, 7, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 07"))
        put("B07_G_BACK_S", GraphNode("B07_G_BACK_S", 21.0f, 51.6f, 0.0f, 0, 7, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 07"))
        put("B07_G_BACK_N", GraphNode("B07_G_BACK_N", 21.0f, 58.4f, 0.0f, 0, 7, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 07"))
        put("B07_G_WING_S", GraphNode("B07_G_WING_S", 19.7f, 49.4f, 0.0f, 0, 7, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 07"))
        put("B07_G_WING_N", GraphNode("B07_G_WING_N", 19.7f, 60.6f, 0.0f, 0, 7, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 07"))
        put("B07_U_EXT_S", GraphNode("B07_U_EXT_S", 15.5f, 46.4f, 4.4f, 2, 7, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 07"))
        put("B07_U_EXT_N", GraphNode("B07_U_EXT_N", 15.5f, 63.6f, 4.4f, 2, 7, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 07"))
        put("B07_U_COR_S", GraphNode("B07_U_COR_S", 15.5f, 49.6f, 4.4f, 2, 7, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 07"))
        put("B07_U_COR", GraphNode("B07_U_COR", 15.5f, 55.0f, 4.4f, 2, 7, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 07"))
        put("B07_U_COR_N", GraphNode("B07_U_COR_N", 15.5f, 60.4f, 4.4f, 2, 7, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 07"))
        put("B07_U_LOB", GraphNode("B07_U_LOB", 20.3f, 55.0f, 4.4f, 2, 7, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 07"))
        put("B08_G_WALK_S", GraphNode("B08_G_WALK_S", 9.2f, 29.85f, 0.0f, 0, 8, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 08"))
        put("B08_G_WALK_N", GraphNode("B08_G_WALK_N", 9.2f, 36.15f, 0.0f, 0, 8, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 08"))
        put("B08_G_LOB_S", GraphNode("B08_G_LOB_S", 15.5f, 29.85f, 0.0f, 0, 8, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 08"))
        put("B08_G_LOB_N", GraphNode("B08_G_LOB_N", 15.5f, 36.15f, 0.0f, 0, 8, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 08"))
        put("B08_G_INT", GraphNode("B08_G_INT", 15.5f, 33.0f, 0.0f, 0, 8, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 08"))
        put("B08_G_BACK_C", GraphNode("B08_G_BACK_C", 21.0f, 33.0f, 0.0f, 0, 8, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 08"))
        put("B08_G_BACK_S", GraphNode("B08_G_BACK_S", 21.0f, 29.6f, 0.0f, 0, 8, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 08"))
        put("B08_G_BACK_N", GraphNode("B08_G_BACK_N", 21.0f, 36.4f, 0.0f, 0, 8, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 08"))
        put("B08_G_WING_S", GraphNode("B08_G_WING_S", 19.7f, 27.4f, 0.0f, 0, 8, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 08"))
        put("B08_G_WING_N", GraphNode("B08_G_WING_N", 19.7f, 38.6f, 0.0f, 0, 8, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 08"))
        put("B08_G_SIDE_N", GraphNode("B08_G_SIDE_N", 14.7f, 41.5f, 0.0f, 0, 8, "COURTYARD_WALK", "المدخل الجانبي الشمالي لـ مبنى 08"))
        put("B08_G_SIDE_S", GraphNode("B08_G_SIDE_S", 14.7f, 24.5f, 0.0f, 0, 8, "COURTYARD_WALK", "المدخل الجانبي الجنوبي لـ مبنى 08"))
        put("B08_U_EXT_S", GraphNode("B08_U_EXT_S", 15.5f, 24.4f, 4.4f, 2, 8, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 08"))
        put("B08_U_EXT_N", GraphNode("B08_U_EXT_N", 15.5f, 41.6f, 4.4f, 2, 8, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 08"))
        put("B08_U_COR_S", GraphNode("B08_U_COR_S", 15.5f, 27.6f, 4.4f, 2, 8, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 08"))
        put("B08_U_COR", GraphNode("B08_U_COR", 15.5f, 33.0f, 4.4f, 2, 8, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 08"))
        put("B08_U_COR_N", GraphNode("B08_U_COR_N", 15.5f, 38.4f, 4.4f, 2, 8, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 08"))
        put("B08_U_LOB", GraphNode("B08_U_LOB", 20.3f, 33.0f, 4.4f, 2, 8, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 08"))
        put("B09_G_WALK_S", GraphNode("B09_G_WALK_S", 9.2f, 7.85f, 0.0f, 0, 9, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 09"))
        put("B09_G_WALK_N", GraphNode("B09_G_WALK_N", 9.2f, 14.15f, 0.0f, 0, 9, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 09"))
        put("B09_G_LOB_S", GraphNode("B09_G_LOB_S", 15.5f, 7.85f, 0.0f, 0, 9, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 09"))
        put("B09_G_LOB_N", GraphNode("B09_G_LOB_N", 15.5f, 14.15f, 0.0f, 0, 9, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 09"))
        put("B09_G_INT", GraphNode("B09_G_INT", 15.5f, 11.0f, 0.0f, 0, 9, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 09"))
        put("B09_G_BACK_C", GraphNode("B09_G_BACK_C", 21.0f, 11.0f, 0.0f, 0, 9, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 09"))
        put("B09_G_BACK_S", GraphNode("B09_G_BACK_S", 21.0f, 7.6f, 0.0f, 0, 9, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 09"))
        put("B09_G_BACK_N", GraphNode("B09_G_BACK_N", 21.0f, 14.4f, 0.0f, 0, 9, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 09"))
        put("B09_G_WING_S", GraphNode("B09_G_WING_S", 19.7f, 5.4f, 0.0f, 0, 9, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 09"))
        put("B09_G_WING_N", GraphNode("B09_G_WING_N", 19.7f, 16.6f, 0.0f, 0, 9, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 09"))
        put("B09_G_SIDE_N", GraphNode("B09_G_SIDE_N", 14.7f, 19.5f, 0.0f, 0, 9, "COURTYARD_WALK", "المدخل الجانبي الشمالي لـ مبنى 09"))
        put("B09_G_SIDE_S", GraphNode("B09_G_SIDE_S", 14.7f, 2.5f, 0.0f, 0, 9, "COURTYARD_WALK", "المدخل الجانبي الجنوبي لـ مبنى 09"))
        put("B09_U_EXT_S", GraphNode("B09_U_EXT_S", 15.5f, 2.4f, 4.4f, 2, 9, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 09"))
        put("B09_U_EXT_N", GraphNode("B09_U_EXT_N", 15.5f, 19.6f, 4.4f, 2, 9, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 09"))
        put("B09_U_COR_S", GraphNode("B09_U_COR_S", 15.5f, 5.6f, 4.4f, 2, 9, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 09"))
        put("B09_U_COR", GraphNode("B09_U_COR", 15.5f, 11.0f, 4.4f, 2, 9, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 09"))
        put("B09_U_COR_N", GraphNode("B09_U_COR_N", 15.5f, 16.4f, 4.4f, 2, 9, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 09"))
        put("B09_U_LOB", GraphNode("B09_U_LOB", 20.3f, 11.0f, 4.4f, 2, 9, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 09"))
        put("B10_G_WALK_S", GraphNode("B10_G_WALK_S", 9.2f, -14.15f, 0.0f, 0, 10, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 10"))
        put("B10_G_WALK_N", GraphNode("B10_G_WALK_N", 9.2f, -7.85f, 0.0f, 0, 10, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 10"))
        put("B10_G_LOB_S", GraphNode("B10_G_LOB_S", 15.5f, -14.15f, 0.0f, 0, 10, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 10"))
        put("B10_G_LOB_N", GraphNode("B10_G_LOB_N", 15.5f, -7.85f, 0.0f, 0, 10, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 10"))
        put("B10_G_INT", GraphNode("B10_G_INT", 15.5f, -11.0f, 0.0f, 0, 10, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 10"))
        put("B10_G_BACK_C", GraphNode("B10_G_BACK_C", 21.0f, -11.0f, 0.0f, 0, 10, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 10"))
        put("B10_G_BACK_S", GraphNode("B10_G_BACK_S", 21.0f, -14.4f, 0.0f, 0, 10, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 10"))
        put("B10_G_BACK_N", GraphNode("B10_G_BACK_N", 21.0f, -7.6f, 0.0f, 0, 10, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 10"))
        put("B10_G_WING_S", GraphNode("B10_G_WING_S", 19.7f, -16.6f, 0.0f, 0, 10, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 10"))
        put("B10_G_WING_N", GraphNode("B10_G_WING_N", 19.7f, -5.4f, 0.0f, 0, 10, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 10"))
        put("B10_G_SIDE_S", GraphNode("B10_G_SIDE_S", 14.7f, -19.5f, 0.0f, 0, 10, "COURTYARD_WALK", "المدخل الجانبي الجنوبي لـ مبنى 10"))
        put("B10_U_EXT_S", GraphNode("B10_U_EXT_S", 15.5f, -19.6f, 4.4f, 2, 10, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 10"))
        put("B10_U_EXT_N", GraphNode("B10_U_EXT_N", 15.5f, -2.4f, 4.4f, 2, 10, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 10"))
        put("B10_U_COR_S", GraphNode("B10_U_COR_S", 15.5f, -16.4f, 4.4f, 2, 10, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 10"))
        put("B10_U_COR", GraphNode("B10_U_COR", 15.5f, -11.0f, 4.4f, 2, 10, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 10"))
        put("B10_U_COR_N", GraphNode("B10_U_COR_N", 15.5f, -5.6f, 4.4f, 2, 10, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 10"))
        put("B10_U_LOB", GraphNode("B10_U_LOB", 20.3f, -11.0f, 4.4f, 2, 10, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 10"))
        put("B11_G_WALK_S", GraphNode("B11_G_WALK_S", 9.2f, -36.15f, 0.0f, 0, 11, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 11"))
        put("B11_G_WALK_N", GraphNode("B11_G_WALK_N", 9.2f, -29.85f, 0.0f, 0, 11, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 11"))
        put("B11_G_LOB_S", GraphNode("B11_G_LOB_S", 15.5f, -36.15f, 0.0f, 0, 11, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 11"))
        put("B11_G_LOB_N", GraphNode("B11_G_LOB_N", 15.5f, -29.85f, 0.0f, 0, 11, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 11"))
        put("B11_G_INT", GraphNode("B11_G_INT", 15.5f, -33.0f, 0.0f, 0, 11, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 11"))
        put("B11_G_BACK_C", GraphNode("B11_G_BACK_C", 21.0f, -33.0f, 0.0f, 0, 11, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 11"))
        put("B11_G_BACK_S", GraphNode("B11_G_BACK_S", 21.0f, -36.4f, 0.0f, 0, 11, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 11"))
        put("B11_G_BACK_N", GraphNode("B11_G_BACK_N", 21.0f, -29.6f, 0.0f, 0, 11, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 11"))
        put("B11_G_WING_S", GraphNode("B11_G_WING_S", 19.7f, -38.6f, 0.0f, 0, 11, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 11"))
        put("B11_G_WING_N", GraphNode("B11_G_WING_N", 19.7f, -27.4f, 0.0f, 0, 11, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 11"))
        put("B11_G_SIDE_N", GraphNode("B11_G_SIDE_N", 14.7f, -24.5f, 0.0f, 0, 11, "COURTYARD_WALK", "المدخل الجانبي الشمالي لـ مبنى 11"))
        put("B11_G_SIDE_S", GraphNode("B11_G_SIDE_S", 14.7f, -41.5f, 0.0f, 0, 11, "COURTYARD_WALK", "المدخل الجانبي الجنوبي لـ مبنى 11"))
        put("B11_U_EXT_S", GraphNode("B11_U_EXT_S", 15.5f, -41.6f, 4.4f, 2, 11, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 11"))
        put("B11_U_EXT_N", GraphNode("B11_U_EXT_N", 15.5f, -24.4f, 4.4f, 2, 11, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 11"))
        put("B11_U_COR_S", GraphNode("B11_U_COR_S", 15.5f, -38.4f, 4.4f, 2, 11, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 11"))
        put("B11_U_COR", GraphNode("B11_U_COR", 15.5f, -33.0f, 4.4f, 2, 11, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 11"))
        put("B11_U_COR_N", GraphNode("B11_U_COR_N", 15.5f, -27.6f, 4.4f, 2, 11, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 11"))
        put("B11_U_LOB", GraphNode("B11_U_LOB", 20.3f, -33.0f, 4.4f, 2, 11, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 11"))
        put("B12_G_WALK_S", GraphNode("B12_G_WALK_S", 9.2f, -58.15f, 0.0f, 0, 12, "COURTYARD_WALK", "الرواق الأرضي جنوب مبنى 12"))
        put("B12_G_WALK_N", GraphNode("B12_G_WALK_N", 9.2f, -51.85f, 0.0f, 0, 12, "COURTYARD_WALK", "الرواق الأرضي شمال مبنى 12"))
        put("B12_G_LOB_S", GraphNode("B12_G_LOB_S", 15.5f, -58.15f, 0.0f, 0, 12, "GROUND_LOBBY", "مدخل البهو الجنوبي في مبنى 12"))
        put("B12_G_LOB_N", GraphNode("B12_G_LOB_N", 15.5f, -51.85f, 0.0f, 0, 12, "GROUND_LOBBY", "مدخل البهو الشمالي في مبنى 12"))
        put("B12_G_INT", GraphNode("B12_G_INT", 15.5f, -55.0f, 0.0f, 0, 12, "GROUND_LOBBY", "وسط البهو الأرضي في مبنى 12"))
        put("B12_G_BACK_C", GraphNode("B12_G_BACK_C", 21.0f, -55.0f, 0.0f, 0, 12, "GROUND_LOBBY", "أمام القاعة المركزية في مبنى 12"))
        put("B12_G_BACK_S", GraphNode("B12_G_BACK_S", 21.0f, -58.4f, 0.0f, 0, 12, "GROUND_LOBBY", "بهو القاعات الجنوبي في مبنى 12"))
        put("B12_G_BACK_N", GraphNode("B12_G_BACK_N", 21.0f, -51.6f, 0.0f, 0, 12, "GROUND_LOBBY", "بهو القاعات الشمالي في مبنى 12"))
        put("B12_G_WING_S", GraphNode("B12_G_WING_S", 19.7f, -60.6f, 0.0f, 0, 12, "GROUND_LOBBY", "جناح الممر الجنوبي في مبنى 12"))
        put("B12_G_WING_N", GraphNode("B12_G_WING_N", 19.7f, -49.4f, 0.0f, 0, 12, "GROUND_LOBBY", "جناح الممر الشمالي في مبنى 12"))
        put("B12_U_EXT_S", GraphNode("B12_U_EXT_S", 15.5f, -63.6f, 4.4f, 2, 12, "UPPER_BRIDGE", "الشرفة العلوية جنوب مبنى 12"))
        put("B12_U_EXT_N", GraphNode("B12_U_EXT_N", 15.5f, -46.4f, 4.4f, 2, 12, "UPPER_BRIDGE", "الشرفة العلوية شمال مبنى 12"))
        put("B12_U_COR_S", GraphNode("B12_U_COR_S", 15.5f, -60.4f, 4.4f, 2, 12, "UPPER_CORRIDOR", "بداية الممر العلوي جنوب مبنى 12"))
        put("B12_U_COR", GraphNode("B12_U_COR", 15.5f, -55.0f, 4.4f, 2, 12, "UPPER_CORRIDOR", "وسط الممر العلوي في مبنى 12"))
        put("B12_U_COR_N", GraphNode("B12_U_COR_N", 15.5f, -49.6f, 4.4f, 2, 12, "UPPER_CORRIDOR", "نهاية الممر العلوي شمال مبنى 12"))
        put("B12_U_LOB", GraphNode("B12_U_LOB", 20.3f, -55.0f, 4.4f, 2, 12, "UPPER_LOBBY", "البهو العلوي الوسطي في مبنى 12"))
        put("J_G_W_01_02", GraphNode("J_G_W_01_02", -9.2f, -44.0f, 0.0f, 0, 1, "COURTYARD_WALK", "ممر الفناء بين مبنى 01 ومبنى 02"))
        put("J_G_W_02_03", GraphNode("J_G_W_02_03", -9.2f, -22.0f, 0.0f, 0, 2, "COURTYARD_WALK", "ممر الفناء بين مبنى 02 ومبنى 03"))
        put("J_G_W_03_04", GraphNode("J_G_W_03_04", -9.2f, 0.0f, 0.0f, 0, 3, "COURTYARD_WALK", "ممر الفناء بين مبنى 03 ومبنى 04"))
        put("J_G_W_04_05", GraphNode("J_G_W_04_05", -9.2f, 22.0f, 0.0f, 0, 4, "COURTYARD_WALK", "ممر الفناء بين مبنى 04 ومبنى 05"))
        put("J_G_W_05_06", GraphNode("J_G_W_05_06", -9.2f, 44.0f, 0.0f, 0, 5, "COURTYARD_WALK", "ممر الفناء بين مبنى 05 ومبنى 06"))
        put("J_G_E_12_11", GraphNode("J_G_E_12_11", 9.2f, -44.0f, 0.0f, 0, 12, "COURTYARD_WALK", "ممر الفناء بين مبنى 12 ومبنى 11"))
        put("J_G_E_11_10", GraphNode("J_G_E_11_10", 9.2f, -22.0f, 0.0f, 0, 11, "COURTYARD_WALK", "ممر الفناء بين مبنى 11 ومبنى 10"))
        put("J_G_E_10_09", GraphNode("J_G_E_10_09", 9.2f, 0.0f, 0.0f, 0, 10, "COURTYARD_WALK", "ممر الفناء بين مبنى 10 ومبنى 09"))
        put("J_G_E_09_08", GraphNode("J_G_E_09_08", 9.2f, 22.0f, 0.0f, 0, 9, "COURTYARD_WALK", "ممر الفناء بين مبنى 09 ومبنى 08"))
        put("J_G_E_08_07", GraphNode("J_G_E_08_07", 9.2f, 44.0f, 0.0f, 0, 8, "COURTYARD_WALK", "ممر الفناء بين مبنى 08 ومبنى 07"))
        put("B13_G_EXT_S", GraphNode("B13_G_EXT_S", 3.2f, -29.0f, 0.0f, 0, 13, "COURTYARD_WALK", "الساحة الجنوبية أمام الكافتيريا (A1)"))
        put("B13_G_INT", GraphNode("B13_G_INT", 3.2f, -22.0f, 0.0f, 0, 13, "GROUND_LOBBY", "داخل الكافتيريا (A1)"))
        put("B13_G_EXT_N", GraphNode("B13_G_EXT_N", 3.2f, -15.0f, 0.0f, 0, 13, "COURTYARD_WALK", "الساحة الشمالية أمام الكافتيريا (A1)"))
        put("B13_U_CORN_W", GraphNode("B13_U_CORN_W", -9.5f, -22.0f, 4.4f, 2, 13, "UPPER_BRIDGE", "منعطف شرفة الكافتيريا الغربية"))
        put("B13_U_CORN_E", GraphNode("B13_U_CORN_E", 9.5f, -22.0f, 4.4f, 2, 13, "UPPER_BRIDGE", "منعطف شرفة الكافتيريا الشرقية"))
        put("B13_U_TERRACE_W", GraphNode("B13_U_TERRACE_W", -9.5f, -28.0f, 4.4f, 2, 13, "UPPER_BRIDGE", "الشرفة الغربية لنادي الموهبة (نحو 02)"))
        put("B13_U_COR", GraphNode("B13_U_COR", 0.0f, -28.0f, 4.4f, 2, 13, "UPPER_BRIDGE", "الشرفة العلوية لنادي الموهبة والإبداع (فوق الكافتيريا)"))
        put("B13_U_TERRACE_E", GraphNode("B13_U_TERRACE_E", 9.5f, -28.0f, 4.4f, 2, 13, "UPPER_BRIDGE", "الشرفة الشرقية لنادي الموهبة (نحو 11)"))
        put("B15_G_EXT", GraphNode("B15_G_EXT", 1.6f, 14.5f, 0.0f, 0, 15, "COURTYARD_WALK", "الساحة الوسطى أمام قاعة المعرفة"))
        put("B15_G_INT", GraphNode("B15_G_INT", 1.6f, 20.5f, 0.0f, 0, 15, "GROUND_LOBBY", "داخل قاعة المعرفة"))
        put("B15_U_CORN_W", GraphNode("B15_U_CORN_W", -9.5f, 22.0f, 4.4f, 2, 15, "UPPER_BRIDGE", "منعطف شرفة قاعة المعرفة الغربية"))
        put("B15_U_CORN_E", GraphNode("B15_U_CORN_E", 9.5f, 22.0f, 4.4f, 2, 15, "UPPER_BRIDGE", "منعطف شرفة قاعة المعرفة الشرقية"))
        put("B15_U_TERRACE_W", GraphNode("B15_U_TERRACE_W", -9.5f, 16.0f, 4.4f, 2, 15, "UPPER_BRIDGE", "الشرفة الغربية لخدمات الإرشاد (نحو 04)"))
        put("B15_U_COR", GraphNode("B15_U_COR", 0.0f, 16.0f, 4.4f, 2, 15, "UPPER_BRIDGE", "الشرفة العلوية لخدمات الإرشاد (فوق قاعة المعرفة)"))
        put("B15_U_TERRACE_E", GraphNode("B15_U_TERRACE_E", 9.5f, 16.0f, 4.4f, 2, 15, "UPPER_BRIDGE", "الشرفة الشرقية لخدمات الإرشاد (نحو 09)"))
        put("B14_G_EXT", GraphNode("B14_G_EXT", 1.2f, 51.0f, 0.0f, 0, 14, "COURTYARD_WALK", "الساحة الشمالية أمام المكتبة الرئيسية (C1)"))
        put("B14_G_INT", GraphNode("B14_G_INT", 1.2f, 58.0f, 0.0f, 0, 14, "GROUND_LOBBY", "داخل المكتبة الرئيسية (C1)"))
        put("B14_U_COR", GraphNode("B14_U_COR", 0.5f, 54.4f, 4.4f, 2, 14, "UPPER_BRIDGE", "الجسر العلوي الشمالي ذو البلاط الأحمر (C2)"))
        put("B14_U_W", GraphNode("B14_U_W", -9.5f, 54.4f, 4.4f, 2, 14, "UPPER_BRIDGE", "طرف الجسر الأحمر الغربي (نحو 06)"))
        put("B14_U_E", GraphNode("B14_U_E", 9.5f, 54.4f, 4.4f, 2, 14, "UPPER_BRIDGE", "طرف الجسر الأحمر الشرقي (نحو 07)"))
        put("BR_C2_B06_S", GraphNode("BR_C2_B06_S", -9.5f, 44.0f, 4.4f, 2, 6, "UPPER_BRIDGE", "شرفة الاتصال بين الجسر الأحمر ومبنى 06"))
        put("BR_C2_B07_S", GraphNode("BR_C2_B07_S", 9.5f, 44.0f, 4.4f, 2, 7, "UPPER_BRIDGE", "شرفة الاتصال بين الجسر الأحمر ومبنى 07"))
        put("ST_01_12_BOT", GraphNode("ST_01_12_BOT", 0.0f, -56.0f, 0.0f, 0, 1, "STAIR_BOT", "أسفل درج البرج الجنوبي ثلاثي المستويات"))
        put("ST_01_12_TOP", GraphNode("ST_01_12_TOP", 0.0f, -59.2f, 4.4f, 2, 1, "STAIR_TOP", "أعلى درج البرج الجنوبي (الشرفة الجنوبية)"))
        put("BR_01_12_MID", GraphNode("BR_01_12_MID", 2.5f, -59.2f, 4.4f, 2, 12, "UPPER_GALLERY", "الشرفة العلوية الجنوبية أمام معمل 1229"))
        put("BR_01_12_W", GraphNode("BR_01_12_W", -9.5f, -59.2f, 4.4f, 2, 1, "UPPER_GALLERY", "طرف الشرفة الجنوبية الغربي (مبنى 01)"))
        put("BR_01_12_W_S", GraphNode("BR_01_12_W_S", -9.5f, -63.6f, 4.4f, 2, 1, "UPPER_GALLERY", "منعطف الشرفة الجنوبية إلى مدخل 01 العلوي"))
        put("BR_01_12_E", GraphNode("BR_01_12_E", 9.5f, -59.2f, 4.4f, 2, 12, "UPPER_GALLERY", "طرف الشرفة الجنوبية الشرقي (مبنى 12)"))
        put("BR_01_12_E_S", GraphNode("BR_01_12_E_S", 9.5f, -63.6f, 4.4f, 2, 12, "UPPER_GALLERY", "منعطف الشرفة الجنوبية إلى مدخل 12 العلوي"))
        put("ST_02_03_BOT", GraphNode("ST_02_03_BOT", -18.5f, -22.0f, 0.0f, 0, 2, "STAIR_BOT", "أسفل درج X (02 ↔ 03)"))
        put("ST_02_03_TOP", GraphNode("ST_02_03_TOP", -15.5f, -22.0f, 4.4f, 2, 2, "STAIR_TOP", "أعلى درج X (02 ↔ 03)"))
        put("ST_04_05_BOT", GraphNode("ST_04_05_BOT", -18.5f, 22.0f, 0.0f, 0, 4, "STAIR_BOT", "أسفل درج X (04 ↔ 05)"))
        put("ST_04_05_TOP", GraphNode("ST_04_05_TOP", -15.5f, 22.0f, 4.4f, 2, 4, "STAIR_TOP", "أعلى درج X (04 ↔ 05)"))
        put("ST_08_09_BOT", GraphNode("ST_08_09_BOT", 18.5f, 22.0f, 0.0f, 0, 9, "STAIR_BOT", "أسفل درج X (09 ↔ 08)"))
        put("ST_08_09_TOP", GraphNode("ST_08_09_TOP", 15.5f, 22.0f, 4.4f, 2, 9, "STAIR_TOP", "أعلى درج X (09 ↔ 08)"))
        put("ST_10_11_BOT", GraphNode("ST_10_11_BOT", 18.5f, -22.0f, 0.0f, 0, 11, "STAIR_BOT", "أسفل درج X (11 ↔ 10)"))
        put("ST_10_11_TOP", GraphNode("ST_10_11_TOP", 15.5f, -22.0f, 4.4f, 2, 11, "STAIR_TOP", "أعلى درج X (11 ↔ 10)"))
        put("ST_05_06_BOT", GraphNode("ST_05_06_BOT", -22.0f, 44.0f, 0.0f, 0, 5, "STAIR_BOT", "أسفل درج الممر الملتف (05 ↔ 06)"))
        put("ST_05_06_TOP", GraphNode("ST_05_06_TOP", -15.5f, 44.0f, 4.4f, 2, 5, "STAIR_TOP", "أعلى درج الممر الملتف (05 ↔ 06)"))
        put("BR_05_06_MID", GraphNode("BR_05_06_MID", -15.5f, 44.0f, 4.4f, 2, 5, "OFFICE_BRIDGE", "داخل جسر المكاتب الزجاجي المغلق (05 ↔ 06)"))
        put("ST_07_08_BOT", GraphNode("ST_07_08_BOT", 22.0f, 44.0f, 0.0f, 0, 8, "STAIR_BOT", "أسفل درج الممر الملتف (08 ↔ 07)"))
        put("ST_07_08_TOP", GraphNode("ST_07_08_TOP", 15.5f, 44.0f, 4.4f, 2, 8, "STAIR_TOP", "أعلى درج الممر الملتف (08 ↔ 07)"))
        put("BR_07_08_MID", GraphNode("BR_07_08_MID", 15.5f, 44.0f, 4.4f, 2, 8, "OFFICE_BRIDGE", "داخل جسر المكاتب الزجاجي المغلق (08 ↔ 07)"))
        put("ST_06_07_BOT", GraphNode("ST_06_07_BOT", 0.0f, 52.5f, 0.0f, 0, 6, "STAIR_BOT", "أسفل درج البرج الشمالي الأبيض أمام المكتبة"))
        put("ST_06_07_TOP", GraphNode("ST_06_07_TOP", 0.5f, 54.4f, 4.4f, 2, 6, "STAIR_TOP", "أعلى درج البرج الشمالي (الجسر الأحمر C2)"))
        put("ST_CAF_BOT", GraphNode("ST_CAF_BOT", 8.5f, -26.0f, 0.0f, 0, 13, "STAIR_BOT", "أسفل درج الكافتيريا الصاعد لنادي الموهبة"))
        put("ST_CAF_TOP", GraphNode("ST_CAF_TOP", 8.5f, -28.0f, 4.4f, 2, 13, "STAIR_TOP", "أعلى درج الكافتيريا (شرفة نادي الموهبة)"))
        put("ST_KNOW_BOT", GraphNode("ST_KNOW_BOT", 8.5f, 18.0f, 0.0f, 0, 15, "STAIR_BOT", "أسفل درج قاعة المعرفة الصاعد لخدمات الإرشاد"))
        put("ST_KNOW_TOP", GraphNode("ST_KNOW_TOP", 8.5f, 16.0f, 4.4f, 2, 15, "STAIR_TOP", "أعلى درج قاعة المعرفة (شرفة خدمات الإرشاد)"))
        put("J_G_E_FAB_N", GraphNode("J_G_E_FAB_N", 9.2f, 3.1f, 0.0f, 0, 10, "COURTYARD_WALK", "ممر بجانب معمل FAB LAB"))
        put("J_G_E_MED_N", GraphNode("J_G_E_MED_N", 21.0f, 3.1f, 0.0f, 0, 10, "COURTYARD_WALK", "الممر الجانبي المغطى نحو العيادة الطبية"))
        put("J_G_E_MED_E", GraphNode("J_G_E_MED_E", 21.0f, 0.0f, 0.0f, 0, 10, "COURTYARD_WALK", "فناء برج الاتصالات أمام العيادة الطبية"))
        put("J_G_E_MOSQ_J", GraphNode("J_G_E_MOSQ_J", 32.0f, 22.0f, 0.0f, 0, 8, "COURTYARD_WALK", "الممشى الشرقي الخارجي أمام المسجد"))
        put("RM_GATE_S", GraphNode("RM_GATE_S", -9.3f, -58.15f, 0.0f, 0, 1, "ROOM", "البوابة الجنوبية - البوابة الرئيسية الجنوبية (ساحة النخلتين 01/12)"))
        put("RM_GATE_E", GraphNode("RM_GATE_E", 9.2f, -44.0f, 0.0f, 0, 12, "ROOM", "المدخل الشرقي - المدخل الشرقي (المواقف والممر بين 11 و12)"))
        put("RM_GATE_W", GraphNode("RM_GATE_W", -9.3f, -36.15f, 0.0f, 0, 2, "ROOM", "المدخل الغربي - المدخل الغربي (ممر أكاديمية سامسونج بين 01 و02)"))
        put("RM_124", GraphNode("RM_124", -21.5f, -58.2f, 4.4f, 2, 1, "ROOM", "قاعة 124 - معمل سيسكو (124)"))
        put("RM_125", GraphNode("RM_125", -21.5f, -56.8f, 4.4f, 2, 1, "ROOM", "قاعة 125 - قاعة ومعمل سيسكو 125"))
        put("RM_126", GraphNode("RM_126", -21.5f, -53.2f, 4.4f, 2, 1, "ROOM", "قاعة 126 - معمل الوسائط المتعددة (126)"))
        put("RM_127", GraphNode("RM_127", -21.5f, -51.8f, 4.4f, 2, 1, "ROOM", "قاعة 127 - معمل شبكات (127)"))
        put("RM_128", GraphNode("RM_128", -19.9f, -51.8f, 4.4f, 2, 1, "ROOM", "قاعة 128 - قاعة ومعمل 128"))
        put("RM_200", GraphNode("RM_200", -9.3f, -29.85f, 0.0f, 0, 2, "ROOM", "السلامة المهنية - الصحة والسلامة المهنية"))
        put("RM_221", GraphNode("RM_221", -15.5f, -27.6f, 4.4f, 2, 2, "ROOM", "قاعة 221 - مكتب وقاعة 221"))
        put("RM_222", GraphNode("RM_222", -15.5f, -31.8f, 4.4f, 2, 2, "ROOM", "قاعة 222 - قسم تقنية المعلومات (222)"))
        put("RM_223", GraphNode("RM_223", -15.5f, -34.0f, 4.4f, 2, 2, "ROOM", "قاعة 223 - مكتب وقاعة 223"))
        put("RM_224", GraphNode("RM_224", -15.5f, -38.4f, 4.4f, 2, 2, "ROOM", "قاعة 224 - مكتب وقاعة 224 (عند جسر 01↔02)"))
        put("RM_227", GraphNode("RM_227", -21.5f, -36.2f, 4.4f, 2, 2, "ROOM", "قاعة 227 - قاعة ومعمل 227"))
        put("RM_228", GraphNode("RM_228", -21.5f, -34.8f, 4.4f, 2, 2, "ROOM", "قاعة 228 - قاعة تدريبية 228"))
        put("RM_229", GraphNode("RM_229", -21.5f, -31.2f, 4.4f, 2, 2, "ROOM", "قاعة 229 - قاعة ومكتب 229"))
        put("RM_230", GraphNode("RM_230", -21.5f, -29.8f, 4.4f, 2, 2, "ROOM", "قاعة 230 - معمل وقاعة 230"))
        put("RM_SBC", GraphNode("RM_SBC", -9.3f, -14.15f, 0.0f, 0, 3, "ROOM", "SBC - المركز السعودي البريطاني للغات والحاسب (SBC)"))
        put("RM_301", GraphNode("RM_301", -19.7f, -16.6f, 0.0f, 0, 3, "ROOM", "قاعة 301 - معمل الشبكات (301)"))
        put("RM_302", GraphNode("RM_302", -21.0f, -14.4f, 0.0f, 0, 3, "ROOM", "قاعة 302 - معمل حاسب (302)"))
        put("RM_303", GraphNode("RM_303", -21.0f, -11.0f, 0.0f, 0, 3, "ROOM", "قاعة 303 - قاعة ومعمل 303 (الباب المزدوج المركزي)"))
        put("RM_304", GraphNode("RM_304", -21.0f, -7.6f, 0.0f, 0, 3, "ROOM", "قاعة 304 - معمل أنظمة التشغيل (304)"))
        put("RM_322", GraphNode("RM_322", -15.5f, -7.6f, 4.4f, 2, 3, "ROOM", "قاعة 322 - مكتب وقاعة 322"))
        put("RM_323", GraphNode("RM_323", -15.5f, -9.8f, 4.4f, 2, 3, "ROOM", "قاعة 323 - مكتب وقاعة 323"))
        put("RM_324", GraphNode("RM_324", -15.5f, -12.0f, 4.4f, 2, 3, "ROOM", "قاعة 324 - مكتب وقاعة 324"))
        put("RM_325", GraphNode("RM_325", -15.5f, -14.2f, 4.4f, 2, 3, "ROOM", "قاعة 325 - مكتب وقاعة 325"))
        put("RM_327", GraphNode("RM_327", -21.5f, -14.2f, 4.4f, 2, 3, "ROOM", "قاعة 327 - قاعة ومعمل 327"))
        put("RM_328", GraphNode("RM_328", -21.5f, -12.8f, 4.4f, 2, 3, "ROOM", "قاعة 328 - قاعة 328 (الباب الخشبي)"))
        put("RM_329", GraphNode("RM_329", -21.5f, -9.2f, 4.4f, 2, 3, "ROOM", "قاعة 329 - قاعة 329 (الباب الخشبي الداكن)"))
        put("RM_330", GraphNode("RM_330", -21.5f, -7.8f, 4.4f, 2, 3, "ROOM", "قاعة 330 - قاعة ومعمل 330"))
        put("RM_401", GraphNode("RM_401", -19.7f, 5.4f, 0.0f, 0, 4, "ROOM", "قاعة 401 - معمل مشروع (401)"))
        put("RM_402", GraphNode("RM_402", -21.0f, 7.6f, 0.0f, 0, 4, "ROOM", "قاعة 402 - ورشة إلكترونية (402)"))
        put("RM_403", GraphNode("RM_403", -21.0f, 11.0f, 0.0f, 0, 4, "ROOM", "قاعة 403 - القاعة المركزية 403 (الباب المزدوج)"))
        put("RM_404", GraphNode("RM_404", -21.0f, 14.4f, 0.0f, 0, 4, "ROOM", "قاعة 404 - معمل أنظمة تشغيل الحاسب (404)"))
        put("RM_405", GraphNode("RM_405", -19.7f, 16.6f, 0.0f, 0, 4, "ROOM", "قاعة 405 - معمل الدوائر المنطقية (405)"))
        put("RM_421", GraphNode("RM_421", -15.5f, 16.4f, 4.4f, 2, 4, "ROOM", "قاعة 421 - مكتب وقاعة 421 (عند مخرج 04↔05)"))
        put("RM_422", GraphNode("RM_422", -15.5f, 14.4f, 4.4f, 2, 4, "ROOM", "قاعة 422 - مكتب وقاعة 422"))
        put("RM_423", GraphNode("RM_423", -15.5f, 12.2f, 4.4f, 2, 4, "ROOM", "قاعة 423 - مكتب وقاعة 423"))
        put("RM_424", GraphNode("RM_424", -15.5f, 10.0f, 4.4f, 2, 4, "ROOM", "قاعة 424 - مكتب وقاعة 424"))
        put("RM_425", GraphNode("RM_425", -15.5f, 7.8f, 4.4f, 2, 4, "ROOM", "قاعة 425 - مكتب وقاعة 425"))
        put("RM_426", GraphNode("RM_426", -15.5f, 5.6f, 4.4f, 2, 4, "ROOM", "قاعة 426 - مكتب مدربين 426 (عند مدخل 03↔04)"))
        put("RM_427", GraphNode("RM_427", -21.5f, 9.2f, 4.4f, 2, 4, "ROOM", "قاعة 427 - معمل وقاعة 427"))
        put("RM_430", GraphNode("RM_430", -21.5f, 14.2f, 4.4f, 2, 4, "ROOM", "قاعة 430 - قاعة ومعمل 430"))
        put("RM_501", GraphNode("RM_501", -19.7f, 27.4f, 0.0f, 0, 5, "ROOM", "قاعة 501 - معمل المشاريع (501)"))
        put("RM_502", GraphNode("RM_502", -21.0f, 29.6f, 0.0f, 0, 5, "ROOM", "قاعة 502 - قاعة ومعمل اتصالات 502"))
        put("RM_503", GraphNode("RM_503", -21.0f, 33.0f, 0.0f, 0, 5, "ROOM", "قاعة 503 - معمل أساسيات الاتصالات الرقمية (503)"))
        put("RM_504", GraphNode("RM_504", -21.0f, 36.4f, 0.0f, 0, 5, "ROOM", "قاعة 504 - معمل الألياف البصرية (504)"))
        put("RM_505", GraphNode("RM_505", -19.7f, 38.6f, 0.0f, 0, 5, "ROOM", "قاعة 505 - معمل وقاعة 505 (بجوار دورات المياه)"))
        put("RM_522", GraphNode("RM_522", -15.5f, 42.6f, 4.4f, 2, 5, "ROOM", "قاعة 522 - مكتب 522 (جسر المكاتب المغلق 05↔06)"))
        put("RM_523", GraphNode("RM_523", -15.5f, 41.0f, 4.4f, 2, 5, "ROOM", "قاعة 523 - مكتب 523 (جسر المكاتب المغلق 05↔06)"))
        put("RM_524", GraphNode("RM_524", -15.5f, 38.4f, 4.4f, 2, 5, "ROOM", "قاعة 524 - مكتب وقاعة 524"))
        put("RM_525", GraphNode("RM_525", -15.5f, 36.4f, 4.4f, 2, 5, "ROOM", "قاعة 525 - مكتب وقاعة 525"))
        put("RM_526", GraphNode("RM_526", -15.5f, 34.2f, 4.4f, 2, 5, "ROOM", "قاعة 526 - مكتب وقاعة 526"))
        put("RM_527", GraphNode("RM_527", -15.5f, 29.8f, 4.4f, 2, 5, "ROOM", "قاعة 527 - مكتب وقاعة 527"))
        put("RM_531", GraphNode("RM_531", -21.5f, 31.2f, 4.4f, 2, 5, "ROOM", "قاعة 531 - قاعة ومعمل اتصالات 531"))
        put("RM_532", GraphNode("RM_532", -21.5f, 34.8f, 4.4f, 2, 5, "ROOM", "قاعة 532 - قاعة ومعمل اتصالات 532"))
        put("RM_601", GraphNode("RM_601", -19.7f, 49.4f, 0.0f, 0, 6, "ROOM", "قاعة 601 - معمل الهوائيات وانتشار الموجات (601)"))
        put("RM_602", GraphNode("RM_602", -21.0f, 51.6f, 0.0f, 0, 6, "ROOM", "قاعة 602 - معمل أساسيات الهواتف والتحويل (602)"))
        put("RM_603", GraphNode("RM_603", -21.0f, 55.0f, 0.0f, 0, 6, "ROOM", "قاعة 603 - معمل دوائر إلكترونية (603)"))
        put("RM_604", GraphNode("RM_604", -21.0f, 58.4f, 0.0f, 0, 6, "ROOM", "قاعة 604 - معمل الميكروويف والأقمار الصناعية (604)"))
        put("RM_605", GraphNode("RM_605", -19.7f, 60.6f, 0.0f, 0, 6, "ROOM", "قاعة 605 - معمل الإلكترونيات (605)"))
        put("RM_621", GraphNode("RM_621", -15.5f, 54.0f, 4.4f, 2, 6, "ROOM", "قاعة 621 - مكتب وقاعة 621"))
        put("RM_622", GraphNode("RM_622", -15.5f, 51.8f, 4.4f, 2, 6, "ROOM", "قاعة 622 - مكتب وقاعة 622"))
        put("RM_624", GraphNode("RM_624", -15.5f, 47.0f, 4.4f, 2, 6, "ROOM", "قاعة 624 - مكتب 624 (جسر المكاتب المغلق 05↔06)"))
        put("RM_625", GraphNode("RM_625", -15.5f, 45.4f, 4.4f, 2, 6, "ROOM", "قاعة 625 - مكتب 625 (جسر المكاتب المغلق 05↔06)"))
        put("RM_627", GraphNode("RM_627", -21.5f, 51.8f, 4.4f, 2, 6, "ROOM", "قاعة 627 - قاعة تدريبية (627)"))
        put("RM_628", GraphNode("RM_628", -21.5f, 53.2f, 4.4f, 2, 6, "ROOM", "قاعة 628 - النادي العلمي والتقني (628)"))
        put("RM_629", GraphNode("RM_629", -21.5f, 56.8f, 4.4f, 2, 6, "ROOM", "قاعة 629 - معمل تدريبي (629)"))
        put("RM_630", GraphNode("RM_630", -21.5f, 58.2f, 4.4f, 2, 6, "ROOM", "قاعة 630 - قاعة ومعمل 630"))
        put("RM_631", GraphNode("RM_631", -19.9f, 58.2f, 4.4f, 2, 6, "ROOM", "قاعة 631 - معمل التدرب الإلكتروني (631)"))
        put("RM_C1", GraphNode("RM_C1", 1.2f, 51.0f, 0.0f, 0, 14, "ROOM", "المكتبة (C1) - المكتبة الرئيسية (C1) - الجناح الشمالي بين 06 و07"))
        put("RM_C2", GraphNode("RM_C2", 0.5f, 54.4f, 4.4f, 2, 14, "ROOM", "مصادر التدريب (C2) - التدريب الإلكتروني ومصادر التدريب (C2 - الجسر الأحمر)"))
        put("RM_701", GraphNode("RM_701", 19.7f, 60.6f, 0.0f, 0, 7, "ROOM", "قرطاسية ذكرى (701) - قرطاسية ذكرى - خدمات طلابية وطباعة (701)"))
        put("RM_702", GraphNode("RM_702", 21.0f, 58.4f, 0.0f, 0, 7, "ROOM", "قاعة 702 - ورشة الإلكترونيات الأساسية (702)"))
        put("RM_703", GraphNode("RM_703", 21.0f, 55.0f, 0.0f, 0, 7, "ROOM", "قاعة 703 - ورشة تأسيسية (703 - الباب المزدوج)"))
        put("RM_704", GraphNode("RM_704", 21.0f, 51.6f, 0.0f, 0, 7, "ROOM", "قاعة 704 - معمل وقاعة 704"))
        put("RM_705", GraphNode("RM_705", 19.7f, 49.4f, 0.0f, 0, 7, "ROOM", "قاعة 705 - معمل وقاعة الحاسب التدريبي (705)"))
        put("RM_721", GraphNode("RM_721", 15.5f, 54.0f, 4.4f, 2, 7, "ROOM", "قاعة 721 - مكتب 721"))
        put("RM_722", GraphNode("RM_722", 15.5f, 51.8f, 4.4f, 2, 7, "ROOM", "قاعة 722 - مكتب 722"))
        put("RM_723", GraphNode("RM_723", 15.5f, 49.6f, 4.4f, 2, 7, "ROOM", "قاعة 723 - مكتب 723 (عند بوابة 07 لجسر 07↔08)"))
        put("RM_724", GraphNode("RM_724", 15.5f, 47.4f, 4.4f, 2, 7, "ROOM", "قاعة 724 - مكتب 724 (جسر المكاتب المغلق 07↔08)"))
        put("RM_725", GraphNode("RM_725", 15.5f, 46.1f, 4.4f, 2, 7, "ROOM", "قاعة 725 - مكتب 725 (جسر المكاتب المغلق 07↔08)"))
        put("RM_726", GraphNode("RM_726", 15.5f, 44.8f, 4.4f, 2, 7, "ROOM", "قاعة 726 - مكتب 726 (جسر المكاتب المغلق 07↔08)"))
        put("RM_727", GraphNode("RM_727", 21.5f, 51.8f, 4.4f, 2, 7, "ROOM", "قاعة 727 - قاعة ومعمل 727"))
        put("RM_728", GraphNode("RM_728", 21.5f, 53.2f, 4.4f, 2, 7, "ROOM", "قاعة 728 - معمل عناصر إلكترونية (728)"))
        put("RM_729", GraphNode("RM_729", 21.5f, 56.8f, 4.4f, 2, 7, "ROOM", "قاعة 729 - قاعة ومعمل 729"))
        put("RM_730", GraphNode("RM_730", 21.5f, 58.2f, 4.4f, 2, 7, "ROOM", "قاعة 730 - ورشة صيانة إلكترونية ومعمل محاكاة (1) (730)"))
        put("RM_802", GraphNode("RM_802", 21.0f, 36.4f, 0.0f, 0, 8, "ROOM", "قاعة 802 - معمل 802 (الباب الأزرق الفاتح)"))
        put("RM_803", GraphNode("RM_803", 21.0f, 33.0f, 0.0f, 0, 8, "ROOM", "قاعة 803 - معمل تحكم آلي - MATLAB (803 - الباب المزدوج)"))
        put("RM_804", GraphNode("RM_804", 21.0f, 29.6f, 0.0f, 0, 8, "ROOM", "قاعة 804 - معمل وقاعة 804"))
        put("RM_805", GraphNode("RM_805", 19.7f, 27.4f, 0.0f, 0, 8, "ROOM", "قاعة 805 - معمل وقاعة 805 (بجوار دورات المياه)"))
        put("RM_821", GraphNode("RM_821", 15.5f, 43.4f, 4.4f, 2, 8, "ROOM", "قاعة 821 - مكتب 821 (جسر المكاتب المغلق 07↔08)"))
        put("RM_822", GraphNode("RM_822", 15.5f, 42.1f, 4.4f, 2, 8, "ROOM", "قاعة 822 - مكتب 822 (جسر المكاتب المغلق 07↔08)"))
        put("RM_823", GraphNode("RM_823", 15.5f, 40.8f, 4.4f, 2, 8, "ROOM", "قاعة 823 - مكتب 823 (جسر المكاتب المغلق 07↔08)"))
        put("RM_824", GraphNode("RM_824", 15.5f, 38.4f, 4.4f, 2, 8, "ROOM", "قاعة 824 - مكتب 824 (عند بوابة 80/08 لجسر 07↔08)"))
        put("RM_825", GraphNode("RM_825", 15.5f, 36.4f, 4.4f, 2, 8, "ROOM", "قاعة 825 - مكتب وقاعة 825"))
        put("RM_826", GraphNode("RM_826", 15.5f, 34.2f, 4.4f, 2, 8, "ROOM", "قاعة 826 - مكتب وقاعة 826"))
        put("RM_827", GraphNode("RM_827", 15.5f, 32.0f, 4.4f, 2, 8, "ROOM", "قاعة 827 - مكتب وقاعة 827"))
        put("RM_828", GraphNode("RM_828", 15.5f, 29.8f, 4.4f, 2, 8, "ROOM", "قاعة 828 - مكتب وقاعة 828"))
        put("RM_829", GraphNode("RM_829", 15.5f, 27.6f, 4.4f, 2, 8, "ROOM", "قاعة 829 - مكتب وقاعة 829 (عند مدخل 08↔09)"))
        put("RM_830", GraphNode("RM_830", 21.5f, 31.2f, 4.4f, 2, 8, "ROOM", "قاعة 830 - معمل معالجات ومتحكمات دقيقة (830)"))
        put("RM_831", GraphNode("RM_831", 21.5f, 34.8f, 4.4f, 2, 8, "ROOM", "قاعة 831 - معمل هندسة كهربائية (1) (831)"))
        put("RM_832", GraphNode("RM_832", 21.5f, 36.2f, 4.4f, 2, 8, "ROOM", "قاعة 832 - معمل هندسة كهربائية (2) (832)"))
        put("RM_904", GraphNode("RM_904", 21.0f, 7.6f, 0.0f, 0, 9, "ROOM", "قاعة 904 - معمل وقاعة 904"))
        put("RM_905", GraphNode("RM_905", 19.7f, 5.4f, 0.0f, 0, 9, "ROOM", "قاعة 905 - معمل وقاعة 905"))
        put("RM_921", GraphNode("RM_921", 15.5f, 16.4f, 4.4f, 2, 9, "ROOM", "قاعة 921 - مكتب 921 (عند مخرج درج X 08↔09)"))
        put("RM_922", GraphNode("RM_922", 15.5f, 14.4f, 4.4f, 2, 9, "ROOM", "قاعة 922 - مكتب 922"))
        put("RM_923", GraphNode("RM_923", 21.5f, 14.2f, 4.4f, 2, 9, "ROOM", "قاعة 923 - قاعة تدريبية (923)"))
        put("RM_924", GraphNode("RM_924", 15.5f, 10.0f, 4.4f, 2, 9, "ROOM", "قاعة 924 - مكتب 924"))
        put("RM_925", GraphNode("RM_925", 15.5f, 7.8f, 4.4f, 2, 9, "ROOM", "قاعة 925 - مكتب 925"))
        put("RM_926", GraphNode("RM_926", 15.5f, 5.6f, 4.4f, 2, 9, "ROOM", "قاعة 926 - مكتب 926 (عند مدخل شرفة 09↔10)"))
        put("RM_927", GraphNode("RM_927", 21.5f, 12.8f, 4.4f, 2, 9, "ROOM", "قاعة 927 - قاعة تدريبية (927)"))
        put("RM_928", GraphNode("RM_928", 21.5f, 9.2f, 4.4f, 2, 9, "ROOM", "قاعة 928 - رئيس قسم التقنية الإلكترونية (928)"))
        put("RM_MED", GraphNode("RM_MED", 21.0f, 0.0f, 0.0f, 0, 10, "ROOM", "العيادة الطبية - العيادة الطبية (الواجهة الشمالية/الشرقية لمبنى 10)"))
        put("RM_CAR", GraphNode("RM_CAR", 9.3f, -14.15f, 0.0f, 0, 10, "ROOM", "التنسيق الوظيفي - التنسيق الوظيفي (الواجهة الداخلية لمبنى 10)"))
        put("RM_FAB", GraphNode("RM_FAB", 9.2f, 0.0f, 0.0f, 0, 10, "ROOM", "FAB LAB - معمل التصنيع الرقمي (FAB LAB CTE Jeddah)"))
        put("RM_1001", GraphNode("RM_1001", 19.7f, -5.4f, 0.0f, 0, 10, "ROOM", "قاعة 1001 - مكتب وقاعة 1001 (بهو مبنى 10)"))
        put("RM_1002", GraphNode("RM_1002", 21.0f, -7.6f, 0.0f, 0, 10, "ROOM", "قاعة 1002 - مكتب وقاعة 1002"))
        put("RM_1003", GraphNode("RM_1003", 21.0f, -11.0f, 0.0f, 0, 10, "ROOM", "قاعة 1003 - قاعة ومكتب 1003 (الباب الخشبي المزدوج - الجدار العنابي)"))
        put("RM_1004", GraphNode("RM_1004", 21.0f, -14.4f, 0.0f, 0, 10, "ROOM", "قاعة 1004 - مكتب 1004 (بجوار الاستقبال)"))
        put("RM_1005", GraphNode("RM_1005", 19.7f, -16.6f, 0.0f, 0, 10, "ROOM", "قاعة 1005 - مكتب وقاعة 1005"))
        put("RM_1021", GraphNode("RM_1021", 15.5f, -5.6f, 4.4f, 2, 10, "ROOM", "قاعة 1021 - مكتب 1021 (عند مخرج شرفة 09↔10)"))
        put("RM_1022", GraphNode("RM_1022", 15.5f, -7.6f, 4.4f, 2, 10, "ROOM", "قاعة 1022 - مكتب 1022"))
        put("RM_1023", GraphNode("RM_1023", 15.5f, -9.8f, 4.4f, 2, 10, "ROOM", "قاعة 1023 - مكتب 1023"))
        put("RM_1024", GraphNode("RM_1024", 15.5f, -12.0f, 4.4f, 2, 10, "ROOM", "قاعة 1024 - مكتب 1024"))
        put("RM_1025", GraphNode("RM_1025", 15.5f, -16.4f, 4.4f, 2, 10, "ROOM", "قاعة 1025 - مكتب 1025 (عند مدخل درج X 10↔11)"))
        put("RM_1027", GraphNode("RM_1027", 21.5f, -12.8f, 4.4f, 2, 10, "ROOM", "قاعة 1027 - قاعة ومعمل 1027"))
        put("RM_1028", GraphNode("RM_1028", 21.5f, -9.2f, 4.4f, 2, 10, "ROOM", "قاعة 1028 - معمل المشاريع (1028)"))
        put("RM_1029", GraphNode("RM_1029", 21.5f, -7.8f, 4.4f, 2, 10, "ROOM", "قاعة 1029 - قاعة ومعمل 1029"))
        put("RM_1101", GraphNode("RM_1101", 19.7f, -27.4f, 0.0f, 0, 11, "ROOM", "قاعة 1101 - قاعة تدريبية 1101"))
        put("RM_1102", GraphNode("RM_1102", 21.0f, -29.6f, 0.0f, 0, 11, "ROOM", "قاعة 1102 - قاعة دراسية (1102)"))
        put("RM_1104", GraphNode("RM_1104", 21.0f, -36.4f, 0.0f, 0, 11, "ROOM", "قاعة 1104 - قاعة تدريبية 1104"))
        put("RM_1105", GraphNode("RM_1105", 19.7f, -38.6f, 0.0f, 0, 11, "ROOM", "قاعة 1105 - قاعة تدريبية 1105"))
        put("RM_1127", GraphNode("RM_1127", 21.5f, -34.8f, 4.4f, 2, 11, "ROOM", "قاعة 1127 - قاعة 1127"))
        put("RM_1128", GraphNode("RM_1128", 21.5f, -31.2f, 4.4f, 2, 11, "ROOM", "قاعة 1128 - قاعة 1128"))
        put("RM_1129", GraphNode("RM_1129", 21.5f, -29.8f, 4.4f, 2, 11, "ROOM", "قاعة 1129 - قاعة تدريبية (1129)"))
        put("RM_REG", GraphNode("RM_REG", 9.3f, -58.15f, 0.0f, 0, 12, "ROOM", "القبول والتسجيل - القبول والتسجيل (مبنى 12 - الأرضي)"))
        put("RM_COOP", GraphNode("RM_COOP", 9.3f, -51.85f, 0.0f, 0, 12, "ROOM", "التدريب التعاوني - التدريب التعاوني (مبنى 12 - الأرضي)"))
        put("RM_1223", GraphNode("RM_1223", 21.5f, -56.8f, 4.4f, 2, 12, "ROOM", "قاعة 1223 - قاعة ومكتب 1223"))
        put("RM_1224", GraphNode("RM_1224", 21.5f, -53.2f, 4.4f, 2, 12, "ROOM", "قاعة 1224 - قاعة ومكتب 1224 (رئاسة قسم تقنية الحاسب)"))
        put("RM_1229", GraphNode("RM_1229", 2.5f, -59.2f, 4.4f, 2, 12, "ROOM", "قاعة 1229 - معمل إدارة أنظمة الشبكات (1229 - الشرفة الجنوبية 01↔12)"))
        put("RM_A1", GraphNode("RM_A1", 3.2f, -29.0f, 0.0f, 0, 13, "ROOM", "الكافتيريا (A1) - الكافتيريا المركزية (A1 - الساحة الجنوبية)"))
        put("RM_CLUB", GraphNode("RM_CLUB", 0.0f, -28.0f, 4.4f, 2, 13, "ROOM", "نادي الموهبة - نادي الموهبة والإبداع / الخيال (علوي الكافتيريا)"))
        put("RM_KNOW", GraphNode("RM_KNOW", 1.6f, 14.5f, 0.0f, 0, 15, "ROOM", "قاعة المعرفة - قاعة المعرفة (الساحة الوسطى بين 04 و09)"))
        put("RM_COUN", GraphNode("RM_COUN", 0.0f, 16.0f, 4.4f, 2, 15, "ROOM", "خدمات الإرشاد - خدمات الإرشاد الطلابي (علوي قاعة المعرفة)"))
        put("RM_MOSQ", GraphNode("RM_MOSQ", 32.0f, 22.0f, 0.0f, 0, 8, "ROOM", "المسجد - المسجد الجامعي (الواجهة الشرقية)"))
    }

    val graphEdges: List<GraphEdge> = listOf(

        GraphEdge("B01_G_WALK_S", "B01_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 01", 6.3f, 6.3f, true),
        GraphEdge("B01_G_WALK_S", "B01_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 01", 6.3f, 6.3f, true),
        GraphEdge("B01_G_WALK_N", "B01_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 01", 6.3f, 6.3f, true),
        GraphEdge("B01_G_LOB_S", "B01_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 01", 3.1f, 3.1f, true),
        GraphEdge("B01_G_LOB_N", "B01_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 01", 3.1f, 3.1f, true),
        GraphEdge("B01_G_INT", "B01_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 01", 5.5f, 5.5f, true),
        GraphEdge("B01_G_BACK_C", "B01_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 01", 3.4f, 3.4f, true),
        GraphEdge("B01_G_BACK_C", "B01_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 01", 3.4f, 3.4f, true),
        GraphEdge("B01_G_LOB_S", "B01_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 01", 4.9f, 4.9f, true),
        GraphEdge("B01_G_LOB_N", "B01_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 01", 4.9f, 4.9f, true),
        GraphEdge("B01_U_EXT_S", "B01_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 01", 3.2f, 3.2f, true),
        GraphEdge("B01_U_EXT_N", "B01_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 01", 3.2f, 3.2f, true),
        GraphEdge("B01_U_COR_S", "B01_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 01", 5.4f, 5.4f, true),
        GraphEdge("B01_U_COR", "B01_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 01", 5.4f, 5.4f, true),
        GraphEdge("B01_U_COR", "B01_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 01", 4.8f, 4.8f, true),
        GraphEdge("B01_G_INT", "B01_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 01", 4.4f, 16.4f, true),
        GraphEdge("B02_G_WALK_S", "B02_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 02", 6.3f, 6.3f, true),
        GraphEdge("B02_G_WALK_S", "B02_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 02", 6.3f, 6.3f, true),
        GraphEdge("B02_G_WALK_N", "B02_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 02", 6.3f, 6.3f, true),
        GraphEdge("B02_G_LOB_S", "B02_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 02", 3.1f, 3.1f, true),
        GraphEdge("B02_G_LOB_N", "B02_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 02", 3.1f, 3.1f, true),
        GraphEdge("B02_G_INT", "B02_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 02", 5.5f, 5.5f, true),
        GraphEdge("B02_G_BACK_C", "B02_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 02", 3.4f, 3.4f, true),
        GraphEdge("B02_G_BACK_C", "B02_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 02", 3.4f, 3.4f, true),
        GraphEdge("B02_G_LOB_S", "B02_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 02", 4.9f, 4.9f, true),
        GraphEdge("B02_G_LOB_N", "B02_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 02", 4.9f, 4.9f, true),
        GraphEdge("B02_G_SIDE_N", "B02_G_LOB_N", "DOOR", "ادخل من الباب الجانبي الشمالي لـ مبنى 02", 5.4f, 5.4f, true),
        GraphEdge("B02_G_SIDE_S", "B02_G_LOB_S", "DOOR", "ادخل من الباب الجانبي الجنوبي لـ مبنى 02", 5.4f, 5.4f, true),
        GraphEdge("B02_U_EXT_S", "B02_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 02", 3.2f, 3.2f, true),
        GraphEdge("B02_U_EXT_N", "B02_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 02", 3.2f, 3.2f, true),
        GraphEdge("B02_U_COR_S", "B02_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 02", 5.4f, 5.4f, true),
        GraphEdge("B02_U_COR", "B02_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 02", 5.4f, 5.4f, true),
        GraphEdge("B02_U_COR", "B02_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 02", 4.8f, 4.8f, true),
        GraphEdge("B02_G_INT", "B02_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 02", 4.4f, 16.4f, true),
        GraphEdge("B03_G_WALK_S", "B03_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 03", 6.3f, 6.3f, true),
        GraphEdge("B03_G_WALK_S", "B03_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 03", 6.3f, 6.3f, true),
        GraphEdge("B03_G_WALK_N", "B03_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 03", 6.3f, 6.3f, true),
        GraphEdge("B03_G_LOB_S", "B03_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 03", 3.2f, 3.2f, true),
        GraphEdge("B03_G_LOB_N", "B03_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 03", 3.2f, 3.2f, true),
        GraphEdge("B03_G_INT", "B03_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 03", 5.5f, 5.5f, true),
        GraphEdge("B03_G_BACK_C", "B03_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 03", 3.4f, 3.4f, true),
        GraphEdge("B03_G_BACK_C", "B03_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 03", 3.4f, 3.4f, true),
        GraphEdge("B03_G_LOB_S", "B03_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 03", 4.9f, 4.9f, true),
        GraphEdge("B03_G_LOB_N", "B03_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 03", 4.9f, 4.9f, true),
        GraphEdge("B03_G_SIDE_N", "B03_G_LOB_N", "DOOR", "ادخل من الباب الجانبي الشمالي لـ مبنى 03", 5.4f, 5.4f, true),
        GraphEdge("B03_G_SIDE_S", "B03_G_LOB_S", "DOOR", "ادخل من الباب الجانبي الجنوبي لـ مبنى 03", 5.4f, 5.4f, true),
        GraphEdge("B03_U_EXT_S", "B03_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 03", 3.2f, 3.2f, true),
        GraphEdge("B03_U_EXT_N", "B03_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 03", 3.2f, 3.2f, true),
        GraphEdge("B03_U_COR_S", "B03_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 03", 5.4f, 5.4f, true),
        GraphEdge("B03_U_COR", "B03_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 03", 5.4f, 5.4f, true),
        GraphEdge("B03_U_COR", "B03_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 03", 4.8f, 4.8f, true),
        GraphEdge("B03_G_INT", "B03_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 03", 4.4f, 16.4f, true),
        GraphEdge("B04_G_WALK_S", "B04_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 04", 6.3f, 6.3f, true),
        GraphEdge("B04_G_WALK_S", "B04_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 04", 6.3f, 6.3f, true),
        GraphEdge("B04_G_WALK_N", "B04_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 04", 6.3f, 6.3f, true),
        GraphEdge("B04_G_LOB_S", "B04_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 04", 3.2f, 3.2f, true),
        GraphEdge("B04_G_LOB_N", "B04_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 04", 3.2f, 3.2f, true),
        GraphEdge("B04_G_INT", "B04_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 04", 5.5f, 5.5f, true),
        GraphEdge("B04_G_BACK_C", "B04_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 04", 3.4f, 3.4f, true),
        GraphEdge("B04_G_BACK_C", "B04_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 04", 3.4f, 3.4f, true),
        GraphEdge("B04_G_LOB_S", "B04_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 04", 4.9f, 4.9f, true),
        GraphEdge("B04_G_LOB_N", "B04_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 04", 4.9f, 4.9f, true),
        GraphEdge("B04_G_SIDE_N", "B04_G_LOB_N", "DOOR", "ادخل من الباب الجانبي الشمالي لـ مبنى 04", 5.4f, 5.4f, true),
        GraphEdge("B04_G_SIDE_S", "B04_G_LOB_S", "DOOR", "ادخل من الباب الجانبي الجنوبي لـ مبنى 04", 5.4f, 5.4f, true),
        GraphEdge("B04_U_EXT_S", "B04_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 04", 3.2f, 3.2f, true),
        GraphEdge("B04_U_EXT_N", "B04_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 04", 3.2f, 3.2f, true),
        GraphEdge("B04_U_COR_S", "B04_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 04", 5.4f, 5.4f, true),
        GraphEdge("B04_U_COR", "B04_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 04", 5.4f, 5.4f, true),
        GraphEdge("B04_U_COR", "B04_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 04", 4.8f, 4.8f, true),
        GraphEdge("B04_G_INT", "B04_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 04", 4.4f, 16.4f, true),
        GraphEdge("B05_G_WALK_S", "B05_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 05", 6.3f, 6.3f, true),
        GraphEdge("B05_G_WALK_S", "B05_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 05", 6.3f, 6.3f, true),
        GraphEdge("B05_G_WALK_N", "B05_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 05", 6.3f, 6.3f, true),
        GraphEdge("B05_G_LOB_S", "B05_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 05", 3.1f, 3.1f, true),
        GraphEdge("B05_G_LOB_N", "B05_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 05", 3.1f, 3.1f, true),
        GraphEdge("B05_G_INT", "B05_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 05", 5.5f, 5.5f, true),
        GraphEdge("B05_G_BACK_C", "B05_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 05", 3.4f, 3.4f, true),
        GraphEdge("B05_G_BACK_C", "B05_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 05", 3.4f, 3.4f, true),
        GraphEdge("B05_G_LOB_S", "B05_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 05", 4.9f, 4.9f, true),
        GraphEdge("B05_G_LOB_N", "B05_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 05", 4.9f, 4.9f, true),
        GraphEdge("B05_G_SIDE_N", "B05_G_LOB_N", "DOOR", "ادخل من الباب الجانبي الشمالي لـ مبنى 05", 5.4f, 5.4f, true),
        GraphEdge("B05_G_SIDE_S", "B05_G_LOB_S", "DOOR", "ادخل من الباب الجانبي الجنوبي لـ مبنى 05", 5.4f, 5.4f, true),
        GraphEdge("B05_U_EXT_S", "B05_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 05", 3.2f, 3.2f, true),
        GraphEdge("B05_U_EXT_N", "B05_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 05", 3.2f, 3.2f, true),
        GraphEdge("B05_U_COR_S", "B05_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 05", 5.4f, 5.4f, true),
        GraphEdge("B05_U_COR", "B05_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 05", 5.4f, 5.4f, true),
        GraphEdge("B05_U_COR", "B05_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 05", 4.8f, 4.8f, true),
        GraphEdge("B05_G_INT", "B05_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 05", 4.4f, 16.4f, true),
        GraphEdge("B06_G_WALK_S", "B06_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 06", 6.3f, 6.3f, true),
        GraphEdge("B06_G_WALK_S", "B06_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 06", 6.3f, 6.3f, true),
        GraphEdge("B06_G_WALK_N", "B06_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 06", 6.3f, 6.3f, true),
        GraphEdge("B06_G_LOB_S", "B06_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 06", 3.1f, 3.1f, true),
        GraphEdge("B06_G_LOB_N", "B06_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 06", 3.1f, 3.1f, true),
        GraphEdge("B06_G_INT", "B06_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 06", 5.5f, 5.5f, true),
        GraphEdge("B06_G_BACK_C", "B06_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 06", 3.4f, 3.4f, true),
        GraphEdge("B06_G_BACK_C", "B06_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 06", 3.4f, 3.4f, true),
        GraphEdge("B06_G_LOB_S", "B06_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 06", 4.9f, 4.9f, true),
        GraphEdge("B06_G_LOB_N", "B06_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 06", 4.9f, 4.9f, true),
        GraphEdge("B06_U_EXT_S", "B06_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 06", 3.2f, 3.2f, true),
        GraphEdge("B06_U_EXT_N", "B06_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 06", 3.2f, 3.2f, true),
        GraphEdge("B06_U_COR_S", "B06_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 06", 5.4f, 5.4f, true),
        GraphEdge("B06_U_COR", "B06_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 06", 5.4f, 5.4f, true),
        GraphEdge("B06_U_COR", "B06_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 06", 4.8f, 4.8f, true),
        GraphEdge("B06_G_INT", "B06_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 06", 4.4f, 16.4f, true),
        GraphEdge("B07_G_WALK_S", "B07_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 07", 6.3f, 6.3f, true),
        GraphEdge("B07_G_WALK_S", "B07_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 07", 6.3f, 6.3f, true),
        GraphEdge("B07_G_WALK_N", "B07_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 07", 6.3f, 6.3f, true),
        GraphEdge("B07_G_LOB_S", "B07_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 07", 3.1f, 3.1f, true),
        GraphEdge("B07_G_LOB_N", "B07_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 07", 3.1f, 3.1f, true),
        GraphEdge("B07_G_INT", "B07_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 07", 5.5f, 5.5f, true),
        GraphEdge("B07_G_BACK_C", "B07_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 07", 3.4f, 3.4f, true),
        GraphEdge("B07_G_BACK_C", "B07_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 07", 3.4f, 3.4f, true),
        GraphEdge("B07_G_LOB_S", "B07_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 07", 4.9f, 4.9f, true),
        GraphEdge("B07_G_LOB_N", "B07_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 07", 4.9f, 4.9f, true),
        GraphEdge("B07_U_EXT_S", "B07_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 07", 3.2f, 3.2f, true),
        GraphEdge("B07_U_EXT_N", "B07_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 07", 3.2f, 3.2f, true),
        GraphEdge("B07_U_COR_S", "B07_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 07", 5.4f, 5.4f, true),
        GraphEdge("B07_U_COR", "B07_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 07", 5.4f, 5.4f, true),
        GraphEdge("B07_U_COR", "B07_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 07", 4.8f, 4.8f, true),
        GraphEdge("B07_G_INT", "B07_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 07", 4.4f, 16.4f, true),
        GraphEdge("B08_G_WALK_S", "B08_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 08", 6.3f, 6.3f, true),
        GraphEdge("B08_G_WALK_S", "B08_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 08", 6.3f, 6.3f, true),
        GraphEdge("B08_G_WALK_N", "B08_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 08", 6.3f, 6.3f, true),
        GraphEdge("B08_G_LOB_S", "B08_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 08", 3.1f, 3.1f, true),
        GraphEdge("B08_G_LOB_N", "B08_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 08", 3.1f, 3.1f, true),
        GraphEdge("B08_G_INT", "B08_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 08", 5.5f, 5.5f, true),
        GraphEdge("B08_G_BACK_C", "B08_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 08", 3.4f, 3.4f, true),
        GraphEdge("B08_G_BACK_C", "B08_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 08", 3.4f, 3.4f, true),
        GraphEdge("B08_G_LOB_S", "B08_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 08", 4.9f, 4.9f, true),
        GraphEdge("B08_G_LOB_N", "B08_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 08", 4.9f, 4.9f, true),
        GraphEdge("B08_G_SIDE_N", "B08_G_LOB_N", "DOOR", "ادخل من الباب الجانبي الشمالي لـ مبنى 08", 5.4f, 5.4f, true),
        GraphEdge("B08_G_SIDE_S", "B08_G_LOB_S", "DOOR", "ادخل من الباب الجانبي الجنوبي لـ مبنى 08", 5.4f, 5.4f, true),
        GraphEdge("B08_U_EXT_S", "B08_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 08", 3.2f, 3.2f, true),
        GraphEdge("B08_U_EXT_N", "B08_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 08", 3.2f, 3.2f, true),
        GraphEdge("B08_U_COR_S", "B08_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 08", 5.4f, 5.4f, true),
        GraphEdge("B08_U_COR", "B08_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 08", 5.4f, 5.4f, true),
        GraphEdge("B08_U_COR", "B08_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 08", 4.8f, 4.8f, true),
        GraphEdge("B08_G_INT", "B08_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 08", 4.4f, 16.4f, true),
        GraphEdge("B09_G_WALK_S", "B09_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 09", 6.3f, 6.3f, true),
        GraphEdge("B09_G_WALK_S", "B09_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 09", 6.3f, 6.3f, true),
        GraphEdge("B09_G_WALK_N", "B09_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 09", 6.3f, 6.3f, true),
        GraphEdge("B09_G_LOB_S", "B09_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 09", 3.2f, 3.2f, true),
        GraphEdge("B09_G_LOB_N", "B09_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 09", 3.2f, 3.2f, true),
        GraphEdge("B09_G_INT", "B09_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 09", 5.5f, 5.5f, true),
        GraphEdge("B09_G_BACK_C", "B09_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 09", 3.4f, 3.4f, true),
        GraphEdge("B09_G_BACK_C", "B09_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 09", 3.4f, 3.4f, true),
        GraphEdge("B09_G_LOB_S", "B09_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 09", 4.9f, 4.9f, true),
        GraphEdge("B09_G_LOB_N", "B09_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 09", 4.9f, 4.9f, true),
        GraphEdge("B09_G_SIDE_N", "B09_G_LOB_N", "DOOR", "ادخل من الباب الجانبي الشمالي لـ مبنى 09", 5.4f, 5.4f, true),
        GraphEdge("B09_G_SIDE_S", "B09_G_LOB_S", "DOOR", "ادخل من الباب الجانبي الجنوبي لـ مبنى 09", 5.4f, 5.4f, true),
        GraphEdge("B09_U_EXT_S", "B09_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 09", 3.2f, 3.2f, true),
        GraphEdge("B09_U_EXT_N", "B09_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 09", 3.2f, 3.2f, true),
        GraphEdge("B09_U_COR_S", "B09_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 09", 5.4f, 5.4f, true),
        GraphEdge("B09_U_COR", "B09_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 09", 5.4f, 5.4f, true),
        GraphEdge("B09_U_COR", "B09_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 09", 4.8f, 4.8f, true),
        GraphEdge("B09_G_INT", "B09_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 09", 4.4f, 16.4f, true),
        GraphEdge("B10_G_WALK_S", "B10_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 10", 6.3f, 6.3f, true),
        GraphEdge("B10_G_WALK_S", "B10_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 10", 6.3f, 6.3f, true),
        GraphEdge("B10_G_WALK_N", "B10_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 10", 6.3f, 6.3f, true),
        GraphEdge("B10_G_LOB_S", "B10_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 10", 3.2f, 3.2f, true),
        GraphEdge("B10_G_LOB_N", "B10_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 10", 3.2f, 3.2f, true),
        GraphEdge("B10_G_INT", "B10_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 10", 5.5f, 5.5f, true),
        GraphEdge("B10_G_BACK_C", "B10_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 10", 3.4f, 3.4f, true),
        GraphEdge("B10_G_BACK_C", "B10_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 10", 3.4f, 3.4f, true),
        GraphEdge("B10_G_LOB_S", "B10_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 10", 4.9f, 4.9f, true),
        GraphEdge("B10_G_LOB_N", "B10_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 10", 4.9f, 4.9f, true),
        GraphEdge("B10_G_SIDE_S", "B10_G_LOB_S", "DOOR", "ادخل من الباب الجانبي الجنوبي لـ مبنى 10", 5.4f, 5.4f, true),
        GraphEdge("B10_U_EXT_S", "B10_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 10", 3.2f, 3.2f, true),
        GraphEdge("B10_U_EXT_N", "B10_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 10", 3.2f, 3.2f, true),
        GraphEdge("B10_U_COR_S", "B10_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 10", 5.4f, 5.4f, true),
        GraphEdge("B10_U_COR", "B10_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 10", 5.4f, 5.4f, true),
        GraphEdge("B10_U_COR", "B10_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 10", 4.8f, 4.8f, true),
        GraphEdge("B10_G_INT", "B10_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 10", 4.4f, 16.4f, true),
        GraphEdge("B11_G_WALK_S", "B11_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 11", 6.3f, 6.3f, true),
        GraphEdge("B11_G_WALK_S", "B11_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 11", 6.3f, 6.3f, true),
        GraphEdge("B11_G_WALK_N", "B11_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 11", 6.3f, 6.3f, true),
        GraphEdge("B11_G_LOB_S", "B11_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 11", 3.1f, 3.1f, true),
        GraphEdge("B11_G_LOB_N", "B11_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 11", 3.1f, 3.1f, true),
        GraphEdge("B11_G_INT", "B11_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 11", 5.5f, 5.5f, true),
        GraphEdge("B11_G_BACK_C", "B11_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 11", 3.4f, 3.4f, true),
        GraphEdge("B11_G_BACK_C", "B11_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 11", 3.4f, 3.4f, true),
        GraphEdge("B11_G_LOB_S", "B11_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 11", 4.9f, 4.9f, true),
        GraphEdge("B11_G_LOB_N", "B11_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 11", 4.9f, 4.9f, true),
        GraphEdge("B11_G_SIDE_N", "B11_G_LOB_N", "DOOR", "ادخل من الباب الجانبي الشمالي لـ مبنى 11", 5.4f, 5.4f, true),
        GraphEdge("B11_G_SIDE_S", "B11_G_LOB_S", "DOOR", "ادخل من الباب الجانبي الجنوبي لـ مبنى 11", 5.4f, 5.4f, true),
        GraphEdge("B11_U_EXT_S", "B11_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 11", 3.2f, 3.2f, true),
        GraphEdge("B11_U_EXT_N", "B11_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 11", 3.2f, 3.2f, true),
        GraphEdge("B11_U_COR_S", "B11_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 11", 5.4f, 5.4f, true),
        GraphEdge("B11_U_COR", "B11_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 11", 5.4f, 5.4f, true),
        GraphEdge("B11_U_COR", "B11_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 11", 4.8f, 4.8f, true),
        GraphEdge("B11_G_INT", "B11_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 11", 4.4f, 16.4f, true),
        GraphEdge("B12_G_WALK_S", "B12_G_WALK_N", "WALKWAY", "سر على الرواق الأرضي أمام مبنى 12", 6.3f, 6.3f, true),
        GraphEdge("B12_G_WALK_S", "B12_G_LOB_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي لـ مبنى 12", 6.3f, 6.3f, true),
        GraphEdge("B12_G_WALK_N", "B12_G_LOB_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي لـ مبنى 12", 6.3f, 6.3f, true),
        GraphEdge("B12_G_LOB_S", "B12_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 12", 3.1f, 3.1f, true),
        GraphEdge("B12_G_LOB_N", "B12_G_INT", "CORRIDOR", "تابع داخل البهو الأرضي لـ مبنى 12", 3.1f, 3.1f, true),
        GraphEdge("B12_G_INT", "B12_G_BACK_C", "CORRIDOR", "تقدّم نحو القاعة المركزية في مبنى 12", 5.5f, 5.5f, true),
        GraphEdge("B12_G_BACK_C", "B12_G_BACK_S", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 12", 3.4f, 3.4f, true),
        GraphEdge("B12_G_BACK_C", "B12_G_BACK_N", "CORRIDOR", "اتجه إلى جناح القاعات داخل مبنى 12", 3.4f, 3.4f, true),
        GraphEdge("B12_G_LOB_S", "B12_G_WING_S", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 12", 4.9f, 4.9f, true),
        GraphEdge("B12_G_LOB_N", "B12_G_WING_N", "CORRIDOR", "اتجه للجناح الجانبي في مبنى 12", 4.9f, 4.9f, true),
        GraphEdge("B12_U_EXT_S", "B12_U_COR_S", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للدور العلوي في مبنى 12", 3.2f, 3.2f, true),
        GraphEdge("B12_U_EXT_N", "B12_U_COR_N", "DOOR", "ادخل عبر الباب الزجاجي الشمالي للدور العلوي في مبنى 12", 3.2f, 3.2f, true),
        GraphEdge("B12_U_COR_S", "B12_U_COR", "CORRIDOR", "سر داخل الممر العلوي في مبنى 12", 5.4f, 5.4f, true),
        GraphEdge("B12_U_COR", "B12_U_COR_N", "CORRIDOR", "سر داخل الممر العلوي في مبنى 12", 5.4f, 5.4f, true),
        GraphEdge("B12_U_COR", "B12_U_LOB", "CORRIDOR", "ادخل إلى البهو العلوي الوسطي في مبنى 12", 4.8f, 4.8f, true),
        GraphEdge("B12_G_INT", "B12_U_COR", "ELEVATOR", "استخدم المصعد الكهربائي المجهز للكراسي المتحركة في مبنى 12", 4.4f, 16.4f, true),
        GraphEdge("B01_G_WALK_N", "J_G_W_01_02", "WALKWAY", "سر على الرواق الأرضي نحو فناء 01–02", 7.9f, 7.9f, true),
        GraphEdge("J_G_W_01_02", "B02_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 02", 7.9f, 7.9f, true),
        GraphEdge("B02_G_WALK_N", "J_G_W_02_03", "WALKWAY", "سر على الرواق الأرضي نحو فناء 02–03", 7.9f, 7.9f, true),
        GraphEdge("J_G_W_02_03", "B03_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 03", 7.8f, 7.8f, true),
        GraphEdge("B03_G_WALK_N", "J_G_W_03_04", "WALKWAY", "سر على الرواق الأرضي نحو فناء 03–04", 7.8f, 7.8f, true),
        GraphEdge("J_G_W_03_04", "B04_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 04", 7.8f, 7.8f, true),
        GraphEdge("B04_G_WALK_N", "J_G_W_04_05", "WALKWAY", "سر على الرواق الأرضي نحو فناء 04–05", 7.8f, 7.8f, true),
        GraphEdge("J_G_W_04_05", "B05_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 05", 7.9f, 7.9f, true),
        GraphEdge("B05_G_WALK_N", "J_G_W_05_06", "WALKWAY", "سر على الرواق الأرضي نحو فناء 05–06", 7.9f, 7.9f, true),
        GraphEdge("J_G_W_05_06", "B06_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 06", 7.9f, 7.9f, true),
        GraphEdge("B12_G_WALK_N", "J_G_E_12_11", "WALKWAY", "سر على الرواق الأرضي نحو فناء 12–11", 7.9f, 7.9f, true),
        GraphEdge("J_G_E_12_11", "B11_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 11", 7.9f, 7.9f, true),
        GraphEdge("B11_G_WALK_N", "J_G_E_11_10", "WALKWAY", "سر على الرواق الأرضي نحو فناء 11–10", 7.9f, 7.9f, true),
        GraphEdge("J_G_E_11_10", "B10_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 10", 7.8f, 7.8f, true),
        GraphEdge("B10_G_WALK_N", "J_G_E_10_09", "WALKWAY", "سر على الرواق الأرضي نحو فناء 10–09", 7.8f, 7.8f, true),
        GraphEdge("J_G_E_10_09", "B09_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 09", 7.8f, 7.8f, true),
        GraphEdge("B09_G_WALK_N", "J_G_E_09_08", "WALKWAY", "سر على الرواق الأرضي نحو فناء 09–08", 7.8f, 7.8f, true),
        GraphEdge("J_G_E_09_08", "B08_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 08", 7.9f, 7.9f, true),
        GraphEdge("B08_G_WALK_N", "J_G_E_08_07", "WALKWAY", "سر على الرواق الأرضي نحو فناء 08–07", 7.9f, 7.9f, true),
        GraphEdge("J_G_E_08_07", "B07_G_WALK_S", "WALKWAY", "تابع على الرواق الأرضي نحو مبنى 07", 7.9f, 7.9f, true),
        GraphEdge("B01_G_WALK_S", "B12_G_WALK_S", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 01 ومبنى 12", 18.4f, 18.4f, true),
        GraphEdge("B01_G_WALK_N", "B12_G_WALK_N", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 01 ومبنى 12", 18.4f, 18.4f, true),
        GraphEdge("B02_G_WALK_S", "B11_G_WALK_S", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 02 ومبنى 11", 18.4f, 18.4f, true),
        GraphEdge("B02_G_WALK_N", "B11_G_WALK_N", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 02 ومبنى 11", 18.4f, 18.4f, true),
        GraphEdge("B03_G_WALK_S", "B10_G_WALK_S", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 03 ومبنى 10", 18.4f, 18.4f, true),
        GraphEdge("B03_G_WALK_N", "B10_G_WALK_N", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 03 ومبنى 10", 18.4f, 18.4f, true),
        GraphEdge("B04_G_WALK_S", "B09_G_WALK_S", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 04 ومبنى 09", 18.4f, 18.4f, true),
        GraphEdge("B04_G_WALK_N", "B09_G_WALK_N", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 04 ومبنى 09", 18.4f, 18.4f, true),
        GraphEdge("B05_G_WALK_S", "B08_G_WALK_S", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 05 ومبنى 08", 18.4f, 18.4f, true),
        GraphEdge("B05_G_WALK_N", "B08_G_WALK_N", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 05 ومبنى 08", 18.4f, 18.4f, true),
        GraphEdge("B06_G_WALK_S", "B07_G_WALK_S", "COURTYARD", "اعبر الساحة الوسطى بين مبنى 06 ومبنى 07", 18.4f, 18.4f, true),
        GraphEdge("B13_G_EXT_S", "B13_G_INT", "DOOR", "ادخل عبر الباب الزجاجي الجنوبي للكافتيريا (A1)", 7.0f, 7.0f, true),
        GraphEdge("B13_G_INT", "B13_G_EXT_N", "DOOR", "اخرج من الباب الزجاجي الشمالي للكافتيريا (A1)", 7.0f, 7.0f, true),
        GraphEdge("B13_G_EXT_S", "B11_G_WALK_N", "COURTYARD", "توجّه بين مبنى 11 والكافتيريا (A1)", 6.1f, 6.1f, true),
        GraphEdge("B13_G_EXT_N", "B10_G_WALK_S", "COURTYARD", "توجّه بين مبنى 10 والكافتيريا (A1)", 6.1f, 6.1f, true),
        GraphEdge("B13_U_CORN_W", "B13_U_TERRACE_W", "BRIDGE", "سر على شرفة نادي الموهبة العلوية", 6.0f, 6.0f, true),
        GraphEdge("B13_U_TERRACE_W", "B13_U_COR", "BRIDGE", "سر على شرفة نادي الموهبة العلوية", 9.5f, 9.5f, true),
        GraphEdge("B13_U_COR", "B13_U_TERRACE_E", "BRIDGE", "سر على شرفة نادي الموهبة العلوية", 9.5f, 9.5f, true),
        GraphEdge("B13_U_TERRACE_E", "B13_U_CORN_E", "BRIDGE", "سر على شرفة نادي الموهبة العلوية", 6.0f, 6.0f, true),
        GraphEdge("B15_G_EXT", "B15_G_INT", "DOOR", "ادخل عبر الباب الزجاجي المزدوج لقاعة المعرفة", 6.0f, 6.0f, true),
        GraphEdge("B04_G_WALK_N", "B15_G_EXT", "COURTYARD", "توجّه عبر الساحة الوسطى نحو قاعة المعرفة", 10.8f, 10.8f, true),
        GraphEdge("B09_G_WALK_N", "B15_G_EXT", "COURTYARD", "توجّه عبر الساحة الوسطى نحو قاعة المعرفة", 7.6f, 7.6f, true),
        GraphEdge("B15_U_CORN_W", "B15_U_TERRACE_W", "BRIDGE", "سر على شرفة خدمات الإرشاد العلوية", 6.0f, 6.0f, true),
        GraphEdge("B15_U_TERRACE_W", "B15_U_COR", "BRIDGE", "سر على شرفة خدمات الإرشاد العلوية", 9.5f, 9.5f, true),
        GraphEdge("B15_U_COR", "B15_U_TERRACE_E", "BRIDGE", "سر على شرفة خدمات الإرشاد العلوية", 9.5f, 9.5f, true),
        GraphEdge("B15_U_TERRACE_E", "B15_U_CORN_E", "BRIDGE", "سر على شرفة خدمات الإرشاد العلوية", 6.0f, 6.0f, true),
        GraphEdge("B14_G_EXT", "B14_G_INT", "DOOR", "ادخل عبر الباب الزجاجي للمكتبة الرئيسية (C1)", 7.0f, 7.0f, true),
        GraphEdge("B06_G_WALK_S", "B14_G_EXT", "COURTYARD", "توجّه عبر الساحة الشمالية نحو المكتبة (C1)", 10.4f, 10.4f, true),
        GraphEdge("B07_G_WALK_S", "B14_G_EXT", "COURTYARD", "توجّه عبر الساحة الشمالية نحو المكتبة (C1)", 8.0f, 8.0f, true),
        GraphEdge("B14_U_W", "B14_U_COR", "BRIDGE", "سر على الجسر الأحمر نحو مصادر التدريب (C2)", 10.0f, 10.0f, true),
        GraphEdge("B14_U_COR", "B14_U_E", "BRIDGE", "سر على الجسر الأحمر نحو مبنى 07", 9.0f, 9.0f, true),
        GraphEdge("BR_C2_B06_S", "B14_U_W", "BRIDGE", "اتجه شمالاً نحو الجسر الأحمر (C2)", 10.4f, 10.4f, true),
        GraphEdge("BR_C2_B07_S", "B14_U_E", "BRIDGE", "اتجه شمالاً نحو الجسر الأحمر (C2)", 10.4f, 10.4f, true),
        GraphEdge("ST_01_12_BOT", "ST_01_12_TOP", "STAIR", "اصعد / انزل عبر درج البرج الجنوبي ثلاثي المستويات (01 ↔ 12)", 5.4f, 8.4f, false),
        GraphEdge("B01_G_WALK_S", "ST_01_12_BOT", "COURTYARD", "توجّه نحو درج البرج الجنوبي", 9.4f, 9.4f, true),
        GraphEdge("B12_G_WALK_S", "ST_01_12_BOT", "COURTYARD", "توجّه نحو درج البرج الجنوبي", 9.4f, 9.4f, true),
        GraphEdge("ST_01_12_TOP", "BR_01_12_MID", "BRIDGE", "سر على الشرفة العلوية الجنوبية نحو معمل 1229", 2.5f, 2.5f, true),
        GraphEdge("ST_01_12_TOP", "BR_01_12_W", "BRIDGE", "سر على الشرفة العلوية الجنوبية نحو مبنى 01", 9.5f, 9.5f, true),
        GraphEdge("BR_01_12_MID", "BR_01_12_E", "BRIDGE", "سر على الشرفة العلوية الجنوبية نحو مبنى 12", 7.0f, 7.0f, true),
        GraphEdge("BR_01_12_W", "BR_01_12_W_S", "BRIDGE", "انعطف نحو المدخل الجنوبي العلوي لمبنى 01", 4.4f, 4.4f, true),
        GraphEdge("BR_01_12_W_S", "B01_U_EXT_S", "BRIDGE", "توجّه إلى باب مبنى 01 العلوي", 6.0f, 6.0f, true),
        GraphEdge("BR_01_12_E", "BR_01_12_E_S", "BRIDGE", "انعطف نحو المدخل الجنوبي العلوي لمبنى 12", 4.4f, 4.4f, true),
        GraphEdge("BR_01_12_E_S", "B12_U_EXT_S", "BRIDGE", "توجّه إلى باب مبنى 12 العلوي", 6.0f, 6.0f, true),
        GraphEdge("ST_02_03_BOT", "ST_02_03_TOP", "STAIR", "اصعد / انزل عبر درج X المزدوج (02 ↔ 03)", 5.3f, 8.3f, false),
        GraphEdge("J_G_W_02_03", "ST_02_03_BOT", "WALKWAY", "اتجه عبر الممر الفاصل نحو درج X (02 ↔ 03)", 9.3f, 9.3f, true),
        GraphEdge("ST_02_03_TOP", "B02_U_EXT_N", "BRIDGE", "توجّه إلى باب الدور العلوي في مبنى 02", 2.4f, 2.4f, true),
        GraphEdge("ST_02_03_TOP", "B03_U_EXT_S", "BRIDGE", "توجّه إلى باب الدور العلوي في مبنى 03", 2.4f, 2.4f, true),
        GraphEdge("ST_04_05_BOT", "ST_04_05_TOP", "STAIR", "اصعد / انزل عبر درج X المزدوج (04 ↔ 05)", 5.3f, 8.3f, false),
        GraphEdge("J_G_W_04_05", "ST_04_05_BOT", "WALKWAY", "اتجه عبر الممر الفاصل نحو درج X (04 ↔ 05)", 9.3f, 9.3f, true),
        GraphEdge("ST_04_05_TOP", "B04_U_EXT_N", "BRIDGE", "توجّه إلى باب الدور العلوي في مبنى 04", 2.4f, 2.4f, true),
        GraphEdge("ST_04_05_TOP", "B05_U_EXT_S", "BRIDGE", "توجّه إلى باب الدور العلوي في مبنى 05", 2.4f, 2.4f, true),
        GraphEdge("ST_08_09_BOT", "ST_08_09_TOP", "STAIR", "اصعد / انزل عبر درج X المزدوج (09 ↔ 08)", 5.3f, 8.3f, false),
        GraphEdge("J_G_E_09_08", "ST_08_09_BOT", "WALKWAY", "اتجه عبر الممر الفاصل نحو درج X (09 ↔ 08)", 9.3f, 9.3f, true),
        GraphEdge("ST_08_09_TOP", "B09_U_EXT_N", "BRIDGE", "توجّه إلى باب الدور العلوي في مبنى 09", 2.4f, 2.4f, true),
        GraphEdge("ST_08_09_TOP", "B08_U_EXT_S", "BRIDGE", "توجّه إلى باب الدور العلوي في مبنى 08", 2.4f, 2.4f, true),
        GraphEdge("ST_10_11_BOT", "ST_10_11_TOP", "STAIR", "اصعد / انزل عبر درج X المزدوج (11 ↔ 10)", 5.3f, 8.3f, false),
        GraphEdge("J_G_E_11_10", "ST_10_11_BOT", "WALKWAY", "اتجه عبر الممر الفاصل نحو درج X (11 ↔ 10)", 9.3f, 9.3f, true),
        GraphEdge("ST_10_11_TOP", "B11_U_EXT_N", "BRIDGE", "توجّه إلى باب الدور العلوي في مبنى 11", 2.4f, 2.4f, true),
        GraphEdge("ST_10_11_TOP", "B10_U_EXT_S", "BRIDGE", "توجّه إلى باب الدور العلوي في مبنى 10", 2.4f, 2.4f, true),
        GraphEdge("ST_05_06_BOT", "ST_05_06_TOP", "STAIR", "اصعد / انزل عبر درج الممر الملتف (05 ↔ 06)", 7.8f, 10.8f, false),
        GraphEdge("J_G_W_05_06", "ST_05_06_BOT", "WALKWAY", "اتجه عبر الممر الفاصل نحو درج (05 ↔ 06)", 12.8f, 12.8f, true),
        GraphEdge("ST_05_06_TOP", "BR_05_06_MID", "ENCLOSED_BRIDGE", "ادخل إلى جسر المكاتب الزجاجي المغلق (05 ↔ 06)", 0.8f, 0.8f, true),
        GraphEdge("B05_U_EXT_N", "BR_05_06_MID", "ENCLOSED_BRIDGE", "اعبر البوابة الزجاجية إلى جسر المكاتب المغلق (05 ↔ 06)", 2.4f, 2.4f, true),
        GraphEdge("BR_05_06_MID", "B06_U_EXT_S", "ENCLOSED_BRIDGE", "تابع داخل جسر المكاتب المغلق إلى مبنى 06", 2.4f, 2.4f, true),
        GraphEdge("ST_07_08_BOT", "ST_07_08_TOP", "STAIR", "اصعد / انزل عبر درج الممر الملتف (08 ↔ 07)", 7.8f, 10.8f, false),
        GraphEdge("J_G_E_08_07", "ST_07_08_BOT", "WALKWAY", "اتجه عبر الممر الفاصل نحو درج (08 ↔ 07)", 12.8f, 12.8f, true),
        GraphEdge("ST_07_08_TOP", "BR_07_08_MID", "ENCLOSED_BRIDGE", "ادخل إلى جسر المكاتب الزجاجي المغلق (08 ↔ 07)", 0.8f, 0.8f, true),
        GraphEdge("B08_U_EXT_N", "BR_07_08_MID", "ENCLOSED_BRIDGE", "اعبر البوابة الزجاجية إلى جسر المكاتب المغلق (08 ↔ 07)", 2.4f, 2.4f, true),
        GraphEdge("BR_07_08_MID", "B07_U_EXT_S", "ENCLOSED_BRIDGE", "تابع داخل جسر المكاتب المغلق إلى مبنى 07", 2.4f, 2.4f, true),
        GraphEdge("ST_06_07_BOT", "ST_06_07_TOP", "STAIR", "اصعد / انزل عبر درج البرج الشمالي أمام المكتبة (06 ↔ 07)", 4.8f, 7.8f, false),
        GraphEdge("B14_G_EXT", "ST_06_07_BOT", "COURTYARD", "توجّه نحو درج البرج الشمالي الأبيض", 1.9f, 1.9f, true),
        GraphEdge("ST_06_07_TOP", "B14_U_COR", "BRIDGE", "اخرج إلى الجسر العلوي ذي البلاط الأحمر (C2)", 0.8f, 0.8f, true),
        GraphEdge("ST_CAF_BOT", "ST_CAF_TOP", "STAIR", "اصعد / انزل عبر درج جناح الكافتيريا", 4.8f, 7.8f, false),
        GraphEdge("B13_G_EXT_S", "ST_CAF_BOT", "COURTYARD", "توجّه نحو درج جناح الكافتيريا", 6.1f, 6.1f, true),
        GraphEdge("ST_CAF_TOP", "B13_U_TERRACE_E", "BRIDGE", "ادخل شرفة نادي الموهبة", 1.0f, 1.0f, true),
        GraphEdge("ST_KNOW_BOT", "ST_KNOW_TOP", "STAIR", "اصعد / انزل عبر درج جناح قاعة المعرفة", 4.8f, 7.8f, false),
        GraphEdge("B15_G_EXT", "ST_KNOW_BOT", "COURTYARD", "توجّه نحو درج جناح قاعة المعرفة", 7.7f, 7.7f, true),
        GraphEdge("ST_KNOW_TOP", "B15_U_TERRACE_E", "BRIDGE", "ادخل شرفة خدمات الإرشاد", 1.0f, 1.0f, true),
        GraphEdge("B01_U_EXT_N", "B02_U_EXT_S", "BRIDGE", "اعبر جسر أكاديمية سامسونج للتقنية الذكية (01 ↔ 02)", 4.8f, 4.8f, true),
        GraphEdge("B12_U_EXT_N", "B11_U_EXT_S", "BRIDGE", "اعبر الجسر العلوي الجنوبي الشرقي (12 ↔ 11)", 4.8f, 4.8f, true),
        GraphEdge("B03_U_EXT_N", "B04_U_EXT_S", "BRIDGE", "اعبر الممر العلوي المكشوف (03 ↔ 04)", 4.8f, 4.8f, true),
        GraphEdge("B10_U_EXT_N", "B09_U_EXT_S", "BRIDGE", "اعبر الشرفة العلوية فوق FAB LAB (10 ↔ 09)", 4.8f, 4.8f, true),
        GraphEdge("ST_02_03_TOP", "B13_U_CORN_W", "BRIDGE", "اعبر نحو شرفة الكافتيريا (نادي الموهبة)", 6.0f, 6.0f, true),
        GraphEdge("ST_10_11_TOP", "B13_U_CORN_E", "BRIDGE", "اعبر نحو شرفة الكافتيريا (نادي الموهبة)", 6.0f, 6.0f, true),
        GraphEdge("ST_04_05_TOP", "B15_U_CORN_W", "BRIDGE", "اعبر نحو شرفة قاعة المعرفة (خدمات الإرشاد)", 6.0f, 6.0f, true),
        GraphEdge("ST_08_09_TOP", "B15_U_CORN_E", "BRIDGE", "اعبر نحو شرفة قاعة المعرفة (خدمات الإرشاد)", 6.0f, 6.0f, true),
        GraphEdge("ST_05_06_TOP", "BR_C2_B06_S", "BRIDGE", "اخرج من بوابة الجسر المغلق نحو الجسرين المتوازيين", 6.0f, 6.0f, true),
        GraphEdge("BR_C2_B06_S", "BR_C2_B07_S", "BRIDGE", "اعبر الجسرين العلويين المتوازيين بين 05/06 و08/07", 19.0f, 19.0f, true),
        GraphEdge("BR_C2_B07_S", "ST_07_08_TOP", "BRIDGE", "ادخل بوابة الجسر المغلق (07 ↔ 08)", 6.0f, 6.0f, true),
        GraphEdge("J_G_E_10_09", "J_G_E_FAB_N", "WALKWAY", "انعطف شمالاً بجوار باب FAB LAB", 3.1f, 3.1f, true),
        GraphEdge("J_G_E_FAB_N", "J_G_E_MED_N", "WALKWAY", "اعبر الممر الجانبي بين مبنى 09 ومبنى 10 نحو العيادة الطبية", 11.8f, 11.8f, true),
        GraphEdge("J_G_E_MED_N", "J_G_E_MED_E", "WALKWAY", "توجّه إلى فناء العيادة الطبية", 3.1f, 3.1f, true),
        GraphEdge("J_G_E_09_08", "J_G_E_MOSQ_J", "WALKWAY", "اعبر الممر الجانبي بين مبنى 08 ومبنى 09 نحو المسجد الجامعي", 22.8f, 22.8f, true),
        GraphEdge("RM_GATE_S", "B01_G_WALK_S", "ROOM_DOOR", "توجّه إلى مدخل البوابة الرئيسية الجنوبية (ساحة النخلتين 01/12)", 0.8f, 0.8f, true),
        GraphEdge("RM_GATE_E", "J_G_E_12_11", "ROOM_DOOR", "توجّه إلى المدخل الشرقي (المواقف والممر بين 11 و12)", 0.8f, 0.8f, true),
        GraphEdge("RM_GATE_W", "B02_G_WALK_S", "ROOM_DOOR", "توجّه إلى مدخل المدخل الغربي (ممر أكاديمية سامسونج بين 01 و02)", 0.8f, 0.8f, true),
        GraphEdge("RM_124", "B01_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 01 عند باب معمل سيسكو (124)", 3.4f, 3.4f, true),
        GraphEdge("RM_125", "B01_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 01 عند باب قاعة ومعمل سيسكو 125", 2.2f, 2.2f, true),
        GraphEdge("RM_126", "B01_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 01 عند باب معمل الوسائط المتعددة (126)", 2.2f, 2.2f, true),
        GraphEdge("RM_127", "B01_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 01 عند باب معمل شبكات (127)", 3.4f, 3.4f, true),
        GraphEdge("RM_128", "B01_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 01 عند باب قاعة ومعمل 128", 3.2f, 3.2f, true),
        GraphEdge("RM_200", "B02_G_WALK_N", "ROOM_DOOR", "توجّه إلى مدخل الصحة والسلامة المهنية", 0.8f, 0.8f, true),
        GraphEdge("RM_221", "B02_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 02 عند باب مكتب وقاعة 221", 0.8f, 0.8f, true),
        GraphEdge("RM_222", "B02_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 02 عند باب قسم تقنية المعلومات (222)", 1.2f, 1.2f, true),
        GraphEdge("RM_223", "B02_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 02 عند باب مكتب وقاعة 223", 1.0f, 1.0f, true),
        GraphEdge("RM_224", "B02_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 02 عند باب مكتب وقاعة 224 (عند جسر 01↔02)", 0.8f, 0.8f, true),
        GraphEdge("RM_227", "B02_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 02 عند باب قاعة ومعمل 227", 3.4f, 3.4f, true),
        GraphEdge("RM_228", "B02_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 02 عند باب قاعة تدريبية 228", 2.2f, 2.2f, true),
        GraphEdge("RM_229", "B02_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 02 عند باب قاعة ومكتب 229", 2.2f, 2.2f, true),
        GraphEdge("RM_230", "B02_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 02 عند باب معمل وقاعة 230", 3.4f, 3.4f, true),
        GraphEdge("RM_SBC", "B03_G_WALK_S", "ROOM_DOOR", "توجّه إلى مدخل المركز السعودي البريطاني للغات والحاسب (SBC)", 0.8f, 0.8f, true),
        GraphEdge("RM_301", "B03_G_WING_S", "ROOM_DOOR", "توجّه إلى باب معمل الشبكات (301)", 0.8f, 0.8f, true),
        GraphEdge("RM_302", "B03_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب معمل حاسب (302)", 0.8f, 0.8f, true),
        GraphEdge("RM_303", "B03_G_BACK_C", "ROOM_DOOR", "توجّه إلى باب قاعة ومعمل 303 (الباب المزدوج المركزي)", 0.8f, 0.8f, true),
        GraphEdge("RM_304", "B03_G_BACK_N", "ROOM_DOOR", "توجّه إلى باب معمل أنظمة التشغيل (304)", 0.8f, 0.8f, true),
        GraphEdge("RM_322", "B03_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 03 عند باب مكتب وقاعة 322", 2.0f, 2.0f, true),
        GraphEdge("RM_323", "B03_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 03 عند باب مكتب وقاعة 323", 1.2f, 1.2f, true),
        GraphEdge("RM_324", "B03_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 03 عند باب مكتب وقاعة 324", 1.0f, 1.0f, true),
        GraphEdge("RM_325", "B03_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 03 عند باب مكتب وقاعة 325", 2.2f, 2.2f, true),
        GraphEdge("RM_327", "B03_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 03 عند باب قاعة ومعمل 327", 3.4f, 3.4f, true),
        GraphEdge("RM_328", "B03_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 03 عند باب قاعة 328 (الباب الخشبي)", 2.2f, 2.2f, true),
        GraphEdge("RM_329", "B03_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 03 عند باب قاعة 329 (الباب الخشبي الداكن)", 2.2f, 2.2f, true),
        GraphEdge("RM_330", "B03_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 03 عند باب قاعة ومعمل 330", 3.4f, 3.4f, true),
        GraphEdge("RM_401", "B04_G_WING_S", "ROOM_DOOR", "توجّه إلى باب معمل مشروع (401)", 0.8f, 0.8f, true),
        GraphEdge("RM_402", "B04_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب ورشة إلكترونية (402)", 0.8f, 0.8f, true),
        GraphEdge("RM_403", "B04_G_BACK_C", "ROOM_DOOR", "توجّه إلى باب القاعة المركزية 403 (الباب المزدوج)", 0.8f, 0.8f, true),
        GraphEdge("RM_404", "B04_G_BACK_N", "ROOM_DOOR", "توجّه إلى باب معمل أنظمة تشغيل الحاسب (404)", 0.8f, 0.8f, true),
        GraphEdge("RM_405", "B04_G_WING_N", "ROOM_DOOR", "توجّه إلى باب معمل الدوائر المنطقية (405)", 0.8f, 0.8f, true),
        GraphEdge("RM_421", "B04_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 04 عند باب مكتب وقاعة 421 (عند مخرج 04↔05)", 0.8f, 0.8f, true),
        GraphEdge("RM_422", "B04_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 04 عند باب مكتب وقاعة 422", 2.0f, 2.0f, true),
        GraphEdge("RM_423", "B04_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 04 عند باب مكتب وقاعة 423", 1.2f, 1.2f, true),
        GraphEdge("RM_424", "B04_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 04 عند باب مكتب وقاعة 424", 1.0f, 1.0f, true),
        GraphEdge("RM_425", "B04_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 04 عند باب مكتب وقاعة 425", 2.2f, 2.2f, true),
        GraphEdge("RM_426", "B04_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 04 عند باب مكتب مدربين 426 (عند مدخل 03↔04)", 0.8f, 0.8f, true),
        GraphEdge("RM_427", "B04_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 04 عند باب معمل وقاعة 427", 2.2f, 2.2f, true),
        GraphEdge("RM_430", "B04_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 04 عند باب قاعة ومعمل 430", 3.4f, 3.4f, true),
        GraphEdge("RM_501", "B05_G_WING_S", "ROOM_DOOR", "توجّه إلى باب معمل المشاريع (501)", 0.8f, 0.8f, true),
        GraphEdge("RM_502", "B05_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب قاعة ومعمل اتصالات 502", 0.8f, 0.8f, true),
        GraphEdge("RM_503", "B05_G_BACK_C", "ROOM_DOOR", "توجّه إلى باب معمل أساسيات الاتصالات الرقمية (503)", 0.8f, 0.8f, true),
        GraphEdge("RM_504", "B05_G_BACK_N", "ROOM_DOOR", "توجّه إلى باب معمل الألياف البصرية (504)", 0.8f, 0.8f, true),
        GraphEdge("RM_505", "B05_G_WING_N", "ROOM_DOOR", "توجّه إلى باب معمل وقاعة 505 (بجوار دورات المياه)", 0.8f, 0.8f, true),
        GraphEdge("RM_522", "BR_05_06_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (05↔06) عند باب مكتب 522 (جسر المكاتب المغلق 05↔06)", 1.4f, 1.4f, true),
        GraphEdge("RM_523", "BR_05_06_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (05↔06) عند باب مكتب 523 (جسر المكاتب المغلق 05↔06)", 3.0f, 3.0f, true),
        GraphEdge("RM_524", "B05_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 05 عند باب مكتب وقاعة 524", 0.8f, 0.8f, true),
        GraphEdge("RM_525", "B05_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 05 عند باب مكتب وقاعة 525", 2.0f, 2.0f, true),
        GraphEdge("RM_526", "B05_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 05 عند باب مكتب وقاعة 526", 1.2f, 1.2f, true),
        GraphEdge("RM_527", "B05_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 05 عند باب مكتب وقاعة 527", 2.2f, 2.2f, true),
        GraphEdge("RM_531", "B05_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 05 عند باب قاعة ومعمل اتصالات 531", 2.2f, 2.2f, true),
        GraphEdge("RM_532", "B05_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 05 عند باب قاعة ومعمل اتصالات 532", 2.2f, 2.2f, true),
        GraphEdge("RM_601", "B06_G_WING_S", "ROOM_DOOR", "توجّه إلى باب معمل الهوائيات وانتشار الموجات (601)", 0.8f, 0.8f, true),
        GraphEdge("RM_602", "B06_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب معمل أساسيات الهواتف والتحويل (602)", 0.8f, 0.8f, true),
        GraphEdge("RM_603", "B06_G_BACK_C", "ROOM_DOOR", "توجّه إلى باب معمل دوائر إلكترونية (603)", 0.8f, 0.8f, true),
        GraphEdge("RM_604", "B06_G_BACK_N", "ROOM_DOOR", "توجّه إلى باب معمل الميكروويف والأقمار الصناعية (604)", 0.8f, 0.8f, true),
        GraphEdge("RM_605", "B06_G_WING_N", "ROOM_DOOR", "توجّه إلى باب معمل الإلكترونيات (605)", 0.8f, 0.8f, true),
        GraphEdge("RM_621", "B06_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 06 عند باب مكتب وقاعة 621", 1.0f, 1.0f, true),
        GraphEdge("RM_622", "B06_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 06 عند باب مكتب وقاعة 622", 2.2f, 2.2f, true),
        GraphEdge("RM_624", "BR_05_06_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (05↔06) عند باب مكتب 624 (جسر المكاتب المغلق 05↔06)", 3.0f, 3.0f, true),
        GraphEdge("RM_625", "BR_05_06_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (05↔06) عند باب مكتب 625 (جسر المكاتب المغلق 05↔06)", 1.4f, 1.4f, true),
        GraphEdge("RM_627", "B06_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 06 عند باب قاعة تدريبية (627)", 3.4f, 3.4f, true),
        GraphEdge("RM_628", "B06_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 06 عند باب النادي العلمي والتقني (628)", 2.2f, 2.2f, true),
        GraphEdge("RM_629", "B06_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 06 عند باب معمل تدريبي (629)", 2.2f, 2.2f, true),
        GraphEdge("RM_630", "B06_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 06 عند باب قاعة ومعمل 630", 3.4f, 3.4f, true),
        GraphEdge("RM_631", "B06_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 06 عند باب معمل التدرب الإلكتروني (631)", 3.2f, 3.2f, true),
        GraphEdge("RM_C1", "B14_G_EXT", "ROOM_DOOR", "توجّه إلى باب المكتبة الرئيسية (C1) - الجناح الشمالي بين 06 و07", 0.8f, 0.8f, true),
        GraphEdge("RM_C2", "B14_U_COR", "ROOM_DOOR", "مباشرة على الشرفة العلوية عند باب التدريب الإلكتروني ومصادر التدريب (C2 - الجسر الأحمر)", 0.8f, 0.8f, true),
        GraphEdge("RM_701", "B07_G_WING_N", "ROOM_DOOR", "توجّه إلى باب قرطاسية ذكرى - خدمات طلابية وطباعة (701)", 0.8f, 0.8f, true),
        GraphEdge("RM_702", "B07_G_BACK_N", "ROOM_DOOR", "توجّه إلى باب ورشة الإلكترونيات الأساسية (702)", 0.8f, 0.8f, true),
        GraphEdge("RM_703", "B07_G_BACK_C", "ROOM_DOOR", "توجّه إلى باب ورشة تأسيسية (703 - الباب المزدوج)", 0.8f, 0.8f, true),
        GraphEdge("RM_704", "B07_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب معمل وقاعة 704", 0.8f, 0.8f, true),
        GraphEdge("RM_705", "B07_G_WING_S", "ROOM_DOOR", "توجّه إلى باب معمل وقاعة الحاسب التدريبي (705)", 0.8f, 0.8f, true),
        GraphEdge("RM_721", "B07_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 07 عند باب مكتب 721", 1.0f, 1.0f, true),
        GraphEdge("RM_722", "B07_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 07 عند باب مكتب 722", 2.2f, 2.2f, true),
        GraphEdge("RM_723", "B07_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 07 عند باب مكتب 723 (عند بوابة 07 لجسر 07↔08)", 0.8f, 0.8f, true),
        GraphEdge("RM_724", "BR_07_08_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (07↔08) عند باب مكتب 724 (جسر المكاتب المغلق 07↔08)", 3.4f, 3.4f, true),
        GraphEdge("RM_725", "BR_07_08_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (07↔08) عند باب مكتب 725 (جسر المكاتب المغلق 07↔08)", 2.1f, 2.1f, true),
        GraphEdge("RM_726", "BR_07_08_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (07↔08) عند باب مكتب 726 (جسر المكاتب المغلق 07↔08)", 0.8f, 0.8f, true),
        GraphEdge("RM_727", "B07_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 07 عند باب قاعة ومعمل 727", 3.4f, 3.4f, true),
        GraphEdge("RM_728", "B07_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 07 عند باب معمل عناصر إلكترونية (728)", 2.2f, 2.2f, true),
        GraphEdge("RM_729", "B07_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 07 عند باب قاعة ومعمل 729", 2.2f, 2.2f, true),
        GraphEdge("RM_730", "B07_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 07 عند باب ورشة صيانة إلكترونية ومعمل محاكاة (1) (730)", 3.4f, 3.4f, true),
        GraphEdge("RM_802", "B08_G_BACK_N", "ROOM_DOOR", "توجّه إلى باب معمل 802 (الباب الأزرق الفاتح)", 0.8f, 0.8f, true),
        GraphEdge("RM_803", "B08_G_BACK_C", "ROOM_DOOR", "توجّه إلى باب معمل تحكم آلي - MATLAB (803 - الباب المزدوج)", 0.8f, 0.8f, true),
        GraphEdge("RM_804", "B08_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب معمل وقاعة 804", 0.8f, 0.8f, true),
        GraphEdge("RM_805", "B08_G_WING_S", "ROOM_DOOR", "توجّه إلى باب معمل وقاعة 805 (بجوار دورات المياه)", 0.8f, 0.8f, true),
        GraphEdge("RM_821", "BR_07_08_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (07↔08) عند باب مكتب 821 (جسر المكاتب المغلق 07↔08)", 0.8f, 0.8f, true),
        GraphEdge("RM_822", "BR_07_08_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (07↔08) عند باب مكتب 822 (جسر المكاتب المغلق 07↔08)", 1.9f, 1.9f, true),
        GraphEdge("RM_823", "BR_07_08_MID", "ROOM_DOOR", "داخل جسر المكاتب المغلق (07↔08) عند باب مكتب 823 (جسر المكاتب المغلق 07↔08)", 3.2f, 3.2f, true),
        GraphEdge("RM_824", "B08_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 08 عند باب مكتب 824 (عند بوابة 80/08 لجسر 07↔08)", 0.8f, 0.8f, true),
        GraphEdge("RM_825", "B08_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 08 عند باب مكتب وقاعة 825", 2.0f, 2.0f, true),
        GraphEdge("RM_826", "B08_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 08 عند باب مكتب وقاعة 826", 1.2f, 1.2f, true),
        GraphEdge("RM_827", "B08_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 08 عند باب مكتب وقاعة 827", 1.0f, 1.0f, true),
        GraphEdge("RM_828", "B08_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 08 عند باب مكتب وقاعة 828", 2.2f, 2.2f, true),
        GraphEdge("RM_829", "B08_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 08 عند باب مكتب وقاعة 829 (عند مدخل 08↔09)", 0.8f, 0.8f, true),
        GraphEdge("RM_830", "B08_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 08 عند باب معمل معالجات ومتحكمات دقيقة (830)", 2.2f, 2.2f, true),
        GraphEdge("RM_831", "B08_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 08 عند باب معمل هندسة كهربائية (1) (831)", 2.2f, 2.2f, true),
        GraphEdge("RM_832", "B08_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 08 عند باب معمل هندسة كهربائية (2) (832)", 3.4f, 3.4f, true),
        GraphEdge("RM_904", "B09_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب معمل وقاعة 904", 0.8f, 0.8f, true),
        GraphEdge("RM_905", "B09_G_WING_S", "ROOM_DOOR", "توجّه إلى باب معمل وقاعة 905", 0.8f, 0.8f, true),
        GraphEdge("RM_921", "B09_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 09 عند باب مكتب 921 (عند مخرج درج X 08↔09)", 0.8f, 0.8f, true),
        GraphEdge("RM_922", "B09_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 09 عند باب مكتب 922", 2.0f, 2.0f, true),
        GraphEdge("RM_923", "B09_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 09 عند باب قاعة تدريبية (923)", 3.4f, 3.4f, true),
        GraphEdge("RM_924", "B09_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 09 عند باب مكتب 924", 1.0f, 1.0f, true),
        GraphEdge("RM_925", "B09_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 09 عند باب مكتب 925", 2.2f, 2.2f, true),
        GraphEdge("RM_926", "B09_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 09 عند باب مكتب 926 (عند مدخل شرفة 09↔10)", 0.8f, 0.8f, true),
        GraphEdge("RM_927", "B09_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 09 عند باب قاعة تدريبية (927)", 2.2f, 2.2f, true),
        GraphEdge("RM_928", "B09_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 09 عند باب رئيس قسم التقنية الإلكترونية (928)", 2.2f, 2.2f, true),
        GraphEdge("RM_MED", "J_G_E_MED_E", "ROOM_DOOR", "توجّه إلى باب العيادة الطبية (الواجهة الشمالية/الشرقية لمبنى 10)", 0.8f, 0.8f, true),
        GraphEdge("RM_CAR", "B10_G_WALK_S", "ROOM_DOOR", "توجّه إلى مدخل التنسيق الوظيفي (الواجهة الداخلية لمبنى 10)", 0.8f, 0.8f, true),
        GraphEdge("RM_FAB", "J_G_E_10_09", "ROOM_DOOR", "توجّه إلى باب معمل التصنيع الرقمي (FAB LAB CTE Jeddah)", 0.8f, 0.8f, true),
        GraphEdge("RM_1001", "B10_G_WING_N", "ROOM_DOOR", "توجّه إلى باب مكتب وقاعة 1001 (بهو مبنى 10)", 0.8f, 0.8f, true),
        GraphEdge("RM_1002", "B10_G_BACK_N", "ROOM_DOOR", "توجّه إلى باب مكتب وقاعة 1002", 0.8f, 0.8f, true),
        GraphEdge("RM_1003", "B10_G_BACK_C", "ROOM_DOOR", "توجّه إلى باب قاعة ومكتب 1003 (الباب الخشبي المزدوج - الجدار العنابي)", 0.8f, 0.8f, true),
        GraphEdge("RM_1004", "B10_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب مكتب 1004 (بجوار الاستقبال)", 0.8f, 0.8f, true),
        GraphEdge("RM_1005", "B10_G_WING_S", "ROOM_DOOR", "توجّه إلى باب مكتب وقاعة 1005", 0.8f, 0.8f, true),
        GraphEdge("RM_1021", "B10_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 10 عند باب مكتب 1021 (عند مخرج شرفة 09↔10)", 0.8f, 0.8f, true),
        GraphEdge("RM_1022", "B10_U_COR_N", "ROOM_DOOR", "على طول الممر العلوي في مبنى 10 عند باب مكتب 1022", 2.0f, 2.0f, true),
        GraphEdge("RM_1023", "B10_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 10 عند باب مكتب 1023", 1.2f, 1.2f, true),
        GraphEdge("RM_1024", "B10_U_COR", "ROOM_DOOR", "على طول الممر العلوي في مبنى 10 عند باب مكتب 1024", 1.0f, 1.0f, true),
        GraphEdge("RM_1025", "B10_U_COR_S", "ROOM_DOOR", "على طول الممر العلوي في مبنى 10 عند باب مكتب 1025 (عند مدخل درج X 10↔11)", 0.8f, 0.8f, true),
        GraphEdge("RM_1027", "B10_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 10 عند باب قاعة ومعمل 1027", 2.2f, 2.2f, true),
        GraphEdge("RM_1028", "B10_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 10 عند باب معمل المشاريع (1028)", 2.2f, 2.2f, true),
        GraphEdge("RM_1029", "B10_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 10 عند باب قاعة ومعمل 1029", 3.4f, 3.4f, true),
        GraphEdge("RM_1101", "B11_G_WING_N", "ROOM_DOOR", "توجّه إلى باب قاعة تدريبية 1101", 0.8f, 0.8f, true),
        GraphEdge("RM_1102", "B11_G_BACK_N", "ROOM_DOOR", "توجّه إلى باب قاعة دراسية (1102)", 0.8f, 0.8f, true),
        GraphEdge("RM_1104", "B11_G_BACK_S", "ROOM_DOOR", "توجّه إلى باب قاعة تدريبية 1104", 0.8f, 0.8f, true),
        GraphEdge("RM_1105", "B11_G_WING_S", "ROOM_DOOR", "توجّه إلى باب قاعة تدريبية 1105", 0.8f, 0.8f, true),
        GraphEdge("RM_1127", "B11_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 11 عند باب قاعة 1127", 2.2f, 2.2f, true),
        GraphEdge("RM_1128", "B11_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 11 عند باب قاعة 1128", 2.2f, 2.2f, true),
        GraphEdge("RM_1129", "B11_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 11 عند باب قاعة تدريبية (1129)", 3.4f, 3.4f, true),
        GraphEdge("RM_REG", "B12_G_WALK_S", "ROOM_DOOR", "توجّه إلى القبول والتسجيل (مبنى 12 - الأرضي)", 0.8f, 0.8f, true),
        GraphEdge("RM_COOP", "B12_G_WALK_N", "ROOM_DOOR", "توجّه إلى التدريب التعاوني (مبنى 12 - الأرضي)", 0.8f, 0.8f, true),
        GraphEdge("RM_1223", "B12_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 12 عند باب قاعة ومكتب 1223", 2.2f, 2.2f, true),
        GraphEdge("RM_1224", "B12_U_LOB", "ROOM_DOOR", "داخل البهو العلوي الوسطي في مبنى 12 عند باب قاعة ومكتب 1224 (رئاسة قسم تقنية الحاسب)", 2.2f, 2.2f, true),
        GraphEdge("RM_1229", "BR_01_12_MID", "ROOM_DOOR", "على الشرفة العلوية الجنوبية عند باب معمل إدارة أنظمة الشبكات (1229 - الشرفة الجنوبية 01↔12)", 0.8f, 0.8f, true),
        GraphEdge("RM_A1", "B13_G_EXT_S", "ROOM_DOOR", "توجّه إلى باب الكافتيريا المركزية (A1 - الساحة الجنوبية)", 0.8f, 0.8f, true),
        GraphEdge("RM_CLUB", "B13_U_COR", "ROOM_DOOR", "مباشرة على الشرفة العلوية عند باب نادي الموهبة والإبداع / الخيال (علوي الكافتيريا)", 0.8f, 0.8f, true),
        GraphEdge("RM_KNOW", "B15_G_EXT", "ROOM_DOOR", "توجّه إلى باب قاعة المعرفة (الساحة الوسطى بين 04 و09)", 0.8f, 0.8f, true),
        GraphEdge("RM_COUN", "B15_U_COR", "ROOM_DOOR", "مباشرة على الشرفة العلوية عند باب خدمات الإرشاد الطلابي (علوي قاعة المعرفة)", 0.8f, 0.8f, true),
        GraphEdge("RM_MOSQ", "J_G_E_MOSQ_J", "ROOM_DOOR", "توجّه إلى المسجد الجامعي (الواجهة الشرقية)", 0.8f, 0.8f, true)
    )

    private val adjacency: Map<String, List<Pair<String, GraphEdge>>> by lazy {
        val map = HashMap<String, MutableList<Pair<String, GraphEdge>>>(graphNodes.size)
        for (nid in graphNodes.keys) map[nid] = ArrayList()
        for (edge in graphEdges) {
            map[edge.from]?.add(edge.to to edge)
            map[edge.to]?.add(edge.from to edge)
        }
        map
    }

    private fun dijkstra(startNodeId: String, destNodeId: String, wheelchairOnly: Boolean): List<Pair<GraphNode, GraphEdge>> {
        if (startNodeId !in graphNodes || destNodeId !in graphNodes) return emptyList()
        if (startNodeId == destNodeId) return emptyList()

        val dist = HashMap<String, Float>()
        val prev = HashMap<String, Pair<String, GraphEdge>>()
        val pq = PriorityQueue<Pair<String, Float>>(compareBy { it.second })

        dist[startNodeId] = 0f
        pq.add(startNodeId to 0f)

        while (pq.isNotEmpty()) {
            val (u, d) = pq.poll() ?: break
            if (u == destNodeId) break
            if (d > (dist[u] ?: Float.POSITIVE_INFINITY)) continue
            val neighbors = adjacency[u] ?: continue
            for ((v, edge) in neighbors) {
                if (wheelchairOnly && !edge.wheelchair) continue
                val nd = d + edge.cost
                if (nd < (dist[v] ?: Float.POSITIVE_INFINITY)) {
                    dist[v] = nd
                    prev[v] = u to edge
                    pq.add(v to nd)
                }
            }
        }

        if (destNodeId !in prev) return emptyList()
        val result = ArrayList<Pair<GraphNode, GraphEdge>>()
        var cur = destNodeId
        while (cur in prev) {
            val (u, edge) = prev[cur]!!
            val toNode = graphNodes[cur]!!
            result.add(toNode to edge)
            cur = u
        }
        result.reverse()
        return result
    }

    /**
     * Full collision-free 3D polyline in Filament Y-Up coordinates from exact start door to destination door.
     */
    fun buildFullRoutePolyline(
        fromHall: CampusHall,
        toHall: CampusHall,
        wheelchairOnly: Boolean = false
    ): List<Vec3> {
        val pts = ArrayList<Vec3>()
        fun pushUnique(v: Vec3) {
            val last = pts.lastOrNull()
            if (last == null) {
                pts.add(v)
            } else {
                val dx = v.x - last.x
                val dy = v.y - last.y
                val dz = v.z - last.z
                if (dx * dx + dy * dy + dz * dz > 0.04f) pts.add(v)
            }
        }
        val startNode = graphNodes[fromHall.graphNodeId]
        if (startNode != null) {
            pushUnique(startNode.toFilament())
        } else {
            pushUnique(fromHall.doorFilamentPos)
        }
        val rawPath = dijkstra(fromHall.graphNodeId, toHall.graphNodeId, wheelchairOnly)
        for ((toNode, _) in rawPath) {
            pushUnique(toNode.toFilament())
        }
        pushUnique(toHall.doorFilamentPos)
        return pts
    }

    fun buildHallToHallRoute(
        fromHall: CampusHall,
        toHall: CampusHall,
        wheelchairOnly: Boolean = false
    ): List<NavigationStep> {
        val sideDoors = CampusRepository.getNeighborDoorCodes(toHall)
        val startWp = graphNodes[fromHall.graphNodeId]?.toFilament() ?: fromHall.doorFilamentPos
        val destWp = graphNodes[toHall.graphNodeId]?.toFilament() ?: toHall.doorFilamentPos
        if (fromHall.graphNodeId == toHall.graphNodeId) {
            return listOf(
                NavigationStep(
                    stepIndex = 1,
                    stage = StepStage.ARRIVAL,
                    title = "أنت بالفعل عند ${toHall.code}",
                    instruction = "موقعك الحالي هو نفسه وجهتك: ${toHall.officialName} (${toHall.buildingName} - ${toHall.floorLabel}).",
                    voiceGuidanceArabic = "أنت بالفعل موجود عند ${toHall.officialName}.",
                    distanceMeters = 0,
                    landmarkIconType = "ROOM",
                    sideDoorsInSegment = sideDoors,
                    waypoints = listOf(destWp, toHall.doorFilamentPos),
                    floorNumber = toHall.floorNumber
                )
            )
        }

        val rawPath = dijkstra(fromHall.graphNodeId, toHall.graphNodeId, wheelchairOnly)
        val steps = ArrayList<NavigationStep>()
        var idx = 1

        // 1. Origin Departure Step (starts at real origin waypoint!)
        steps.add(
            NavigationStep(
                stepIndex = idx++,
                stage = if (fromHall.floorNumber == 0 && fromHall.doorTypeLabel.contains("خارجي")) StepStage.EXTERIOR else StepStage.CORRIDOR,
                title = "الانطلاق من ${fromHall.code}",
                instruction = "انطلق من ${fromHall.officialName} (${fromHall.buildingName} - ${fromHall.floorLabel}) متجهاً نحو ${toHall.officialName}.",
                voiceGuidanceArabic = "ابدأ التوجه من ${fromHall.officialName} نحو ${toHall.officialName} في ${toHall.buildingName}.",
                distanceMeters = 2,
                landmarkIconType = "GATE",
                targetTurnAngle = 0f,
                sideDoorsInSegment = CampusRepository.getNeighborDoorCodes(fromHall),
                waypoints = listOf(startWp),
                floorNumber = fromHall.floorNumber
            )
        )

        var prevNodePt: Vec3 = startWp
        var accDist = 0f
        var accStage: StepStage? = null
        var accIcon = "CORRIDOR"
        var accFloor = fromHall.floorNumber
        val accLabels = ArrayList<String>()
        val accPts = ArrayList<Vec3>()

        fun flushAccumulated() {
            if (accLabels.isEmpty() || accStage == null) return
            val distinctLabels = accLabels.distinct()
            val mergedInstruction = distinctLabels.joinToString(" ثم ") + "."
            val stepTitle = when (accStage) {
                StepStage.VERTICAL -> if (wheelchairOnly) "الانتقال بالمصعد الكهربائي" else if (accFloor > (rawPath.firstOrNull()?.first?.floor ?: fromHall.floorNumber)) "الصعود عبر الدرج" else if (toHall.floorNumber > fromHall.floorNumber) "الصعود عبر الدرج" else "النزول عبر الدرج"
                StepStage.EXTERIOR -> "المسار عبر الساحة والرواق المظلل"
                StepStage.CORRIDOR -> if (accIcon == "BRIDGE") "عبور الجسر العلوي" else "السير في الممر الداخلي"
                else -> "متابعة المسار"
            }
            steps.add(
                NavigationStep(
                    stepIndex = idx++,
                    stage = accStage!!,
                    title = stepTitle,
                    instruction = mergedInstruction,
                    voiceGuidanceArabic = distinctLabels.first(),
                    distanceMeters = accDist.roundToInt().coerceAtLeast(3),
                    landmarkIconType = accIcon,
                    targetTurnAngle = if (accIcon == "BRIDGE") 20f else 0f,
                    sideDoorsInSegment = if (accStage == StepStage.CORRIDOR) sideDoors else emptyList(),
                    waypoints = accPts.toList(),
                    floorNumber = accFloor
                )
            )
            accDist = 0f
            accStage = null
            accLabels.clear()
            accPts.clear()
        }

        for ((toNode, edge) in rawPath) {
            val (edgeStage, edgeIcon) = when (edge.type) {
                "STAIR", "ELEVATOR" -> StepStage.VERTICAL to "ELEVATOR"
                "BRIDGE", "ENCLOSED_BRIDGE" -> StepStage.CORRIDOR to "BRIDGE"
                "WALKWAY", "COURTYARD" -> StepStage.EXTERIOR to "GATE"
                else -> StepStage.CORRIDOR to "CORRIDOR"
            }

            val refinedLabel = when (edge.type) {
                "STAIR" -> {
                    val dirWord = if (toNode.floor == 2) "اصعد" else "انزل"
                    edge.labelAr.replace("اصعد / انزل", dirWord)
                }
                "ELEVATOR" -> {
                    val flrTarget = if (toNode.floor == 2) "للدور الأول (العلوي)" else "للدور الأرضي"
                    "${edge.labelAr} $flrTarget"
                }
                else -> edge.labelAr
            }

            val isNewBucket = accStage != edgeStage || accIcon != edgeIcon ||
                edgeStage == StepStage.VERTICAL || edge.type == "ENCLOSED_BRIDGE"
            if (isNewBucket && accLabels.isNotEmpty()) {
                flushAccumulated()
            }
            if (accPts.isEmpty()) accPts.add(prevNodePt)
            val nextPt = toNode.toFilament()
            accPts.add(nextPt)
            prevNodePt = nextPt

            accStage = edgeStage
            accIcon = edgeIcon
            accFloor = toNode.floor
            accDist += edge.distanceMeters
            accLabels.add(refinedLabel)
        }
        flushAccumulated()

        // Final Arrival Step ending at destination door anchor!
        steps.add(
            NavigationStep(
                stepIndex = idx,
                stage = StepStage.ARRIVAL,
                title = "الوصول إلى ${toHall.code}",
                instruction = "وصلت إلى وجهتك: ${toHall.officialName} (${toHall.buildingName} - ${toHall.floorLabel}). موقع الباب: ${toHall.doorPositionDesc} — ${toHall.doorTypeLabel}.",
                voiceGuidanceArabic = "لقد وصلت إلى ${toHall.officialName}. ${toHall.doorPositionDesc}.",
                distanceMeters = 2,
                landmarkIconType = "ROOM",
                targetTurnAngle = 0f,
                sideDoorsInSegment = sideDoors,
                waypoints = listOf(destWp, toHall.doorFilamentPos),
                floorNumber = toHall.floorNumber
            )
        )

        return steps
    }

    fun buildRouteSteps(
        targetBuildingId: Int,
        targetFloor: Int,
        targetCode: String,
        targetName: String,
        sideDoors: List<String>,
        fromBuildingId: Int = 1,
        fromFloor: Int = 0,
        wheelchairOnly: Boolean = false
    ): List<NavigationStep> {
        val fromNode = CampusRepository.findDefaultNodeId(fromBuildingId, fromFloor)
        val toHall = CampusRepository.halls.firstOrNull {
            it.buildingId == targetBuildingId && it.floorNumber == targetFloor &&
                (it.code == targetCode || it.officialName == targetName)
        }
        if (toHall != null) {
            val fromHall = CampusRepository.halls.firstOrNull { it.graphNodeId == fromNode }
                ?: CampusRepository.defaultStartHall
            return buildHallToHallRoute(fromHall, toHall, wheelchairOnly)
        }
        return listOf(
            NavigationStep(
                stepIndex = 1,
                stage = StepStage.ARRIVAL,
                title = "الوصول إلى $targetCode",
                instruction = "وصلت إلى $targetName.",
                voiceGuidanceArabic = "لقد وصلت إلى $targetName.",
                distanceMeters = 5,
                landmarkIconType = "ROOM",
                sideDoorsInSegment = sideDoors
            )
        )
    }
}

object CampusRepository {

    val buildings: List<CampusBuilding> = listOf(

        CampusBuilding(1, "Building_01", "مبنى 01", "مبنى 01 - أكاديمية سيسكو والشبكات", 2, 4, "فيروزي", NeonCyan, "أكاديمية سيسكو ومعامل الشبكات والوسائط", -0.53f, 0.83f, 0.34f, 0.22f, 198.6f, 0.85f, 31, 38),
        CampusBuilding(2, "Building_02", "مبنى 02", "مبنى 02 - تقنية المعلومات والسلامة المهنية", 2, 4, "زمردي", NeonEmerald, "قسم تقنية المعلومات والصحة والسلامة المهنية", -0.53f, 0.5f, 0.34f, 0.22f, 209.3f, 0.56f, 32, 41),
        CampusBuilding(3, "Building_03", "مبنى 03", "مبنى 03 - الشبكات وأنظمة التشغيل وSBC", 2, 4, "أزرق", OceanBlue, "معامل الحاسب والشبكات وأنظمة التشغيل والمركز السعودي البريطاني", -0.53f, 0.17f, 0.34f, 0.22f, 239.3f, 0.32f, 33, 44),
        CampusBuilding(4, "Building_04", "مبنى 04", "مبنى 04 - ورش الإلكترونيات والحاسب والدوائر", 2, 4, "ذهبي", TacticalGold, "ورشة الإلكترونيات ومعامل المشاريع وأنظمة تشغيل الحاسب والدوائر المنطقية", -0.53f, -0.17f, 0.34f, 0.22f, 300.7f, 0.32f, 34, 47),
        CampusBuilding(5, "Building_05", "مبنى 05", "مبنى 05 - قسم تقنية الاتصالات", 2, 4, "بنفسجي", InnovationPurple, "قسم تقنية الاتصالات والألياف البصرية والاتصالات الرقمية", -0.53f, -0.5f, 0.34f, 0.22f, 330.7f, 0.56f, 35, 50),
        CampusBuilding(6, "Building_06", "مبنى 06", "مبنى 06 - الاتصالات والهوائيات والنادي العلمي", 2, 4, "فيروزي", NeonCyan, "قسم تقنية الاتصالات: الهوائيات والميكروويف والنادي العلمي والتدرب الإلكتروني", -0.53f, -0.83f, 0.34f, 0.22f, 341.4f, 0.85f, 36, 53),
        CampusBuilding(7, "Building_07", "مبنى 07", "مبنى 07 - ورش الإلكترونيات والمحاكاة وقرطاسية ذكرى", 2, 4, "زمردي", NeonEmerald, "قرطاسية ذكرى وورش الإلكترونيات التأسيسية والصيانة ومعمل المحاكاة", 0.53f, -0.83f, 0.34f, 0.22f, 18.6f, 0.85f, 37, 56),
        CampusBuilding(8, "Building_08", "مبنى 08", "مبنى 08 - قسم التقنية الإلكترونية والتحكم الآلي", 2, 4, "أزرق", OceanBlue, "قسم التقنية الإلكترونية ومعامل التحكم الآلي والهندسة الكهربائية والمعالجات", 0.53f, -0.5f, 0.34f, 0.22f, 29.3f, 0.56f, 38, 59),
        CampusBuilding(9, "Building_09", "مبنى 09", "مبنى 09 - رئاسة قسم التقنية الإلكترونية", 2, 4, "ذهبي", TacticalGold, "رئاسة قسم التقنية الإلكترونية والقاعات التدريبية ومكاتب المدربين", 0.53f, -0.17f, 0.34f, 0.22f, 59.3f, 0.32f, 39, 62),
        CampusBuilding(10, "Building_10", "مبنى 10", "مبنى 10 - العيادة والتنسيق الوظيفي وFAB LAB", 2, 4, "بنفسجي", InnovationPurple, "العيادة الطبية والتنسيق الوظيفي ومعمل التصنيع الرقمي FAB LAB وقسم الإلكترونية", 0.53f, 0.17f, 0.34f, 0.22f, 120.7f, 0.32f, 40, 65),
        CampusBuilding(11, "Building_11", "مبنى 11", "مبنى 11 - القاعات التدريبية العامة", 2, 4, "فيروزي", NeonCyan, "القاعات التدريبية العامة ومكاتب المدربين", 0.53f, 0.5f, 0.34f, 0.22f, 150.7f, 0.56f, 41, 68),
        CampusBuilding(12, "Building_12", "مبنى 12", "مبنى 12 - القبول والتسجيل والتدريب التعاوني", 2, 4, "زمردي", NeonEmerald, "القبول والتسجيل والتدريب التعاوني ومعمل إدارة أنظمة الشبكات 1229", 0.53f, 0.83f, 0.34f, 0.22f, 161.4f, 0.85f, 30, 36),
        CampusBuilding(13, "Cafeteria", "الكافتيريا (A1)", "جناح الكافتيريا (A1) ونادي الموهبة والإبداع", 2, 2, "ذهبي", TacticalGold, "الكافتيريا المركزية بالدور الأرضي ونادي الموهبة والإبداع (الخيال) بالدور العلوي", 0.0f, 0.33f, 0.34f, 0.22f, 180.0f, 0.32f, 31, 39),
        CampusBuilding(14, "Library", "المكتبة (C1/C2)", "الجناح الشمالي - المكتبة (C1) ومصادر التدريب (C2)", 2, 2, "أزرق", OceanBlue, "المكتبة الرئيسية C1 بالدور الأرضي والتدريب الإلكتروني ومصادر التدريب C2 بالجسر العلوي الأحمر", 0.0f, -0.88f, 0.34f, 0.22f, 0.0f, 0.85f, 32, 42),
        CampusBuilding(15, "Knowledge_Hall", "قاعة المعرفة", "جناح قاعة المعرفة وخدمات الإرشاد", 2, 2, "بنفسجي", InnovationPurple, "قاعة المعرفة بالدور الأرضي وخدمات الإرشاد (Counseling Services) بالدور العلوي", 0.0f, -0.33f, 0.34f, 0.22f, 0.0f, 0.32f, 33, 45)
    )

    private fun makeHall(
        rawNumber: String,
        code: String,
        officialName: String,
        englishName: String,
        buildingId: Int,
        floorNumber: Int,
        category: HallCategory,
        doorPositionDesc: String,
        doorTypeLabel: String,
        graphNodeId: String,
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        labelFx: Float,
        labelFy: Float,
        labelFz: Float,
        normalFx: Float,
        normalFz: Float,
        keywords: List<String>
    ): CampusHall {
        val bld = buildings.first { it.id == buildingId }
        val floorLabel = if (floorNumber == 0) "الدور الأرضي" else "الدور الأول (العلوي)"
        val capacity = when (category) {
            HallCategory.LABS -> "24 محطة تدريبية"
            HallCategory.SERVICES -> "مركز خدمات / مكتب"
            else -> "30 متدرباً"
        }
        return CampusHall(
            code = code,
            rawNumber = rawNumber,
            officialName = officialName,
            englishName = englishName,
            buildingId = buildingId,
            buildingName = bld.shortTitle,
            floorNumber = floorNumber,
            floorLabel = floorLabel,
            capacityLabel = capacity,
            category = category,
            isAvailableNow = true,
            liveStatusText = "مفتوح وموثّق ميدانياً",
            currentLecturer = "هيئة التدريب - كلية الاتصالات",
            currentTopic = englishName,
            isWheelchairAccessible = true,
            radarAzimuthDeg = bld.radarAngleDeg,
            doorPositionDesc = doorPositionDesc,
            doorTypeLabel = doorTypeLabel,
            graphNodeId = graphNodeId,
            worldX = worldX,
            worldY = worldY,
            worldZ = worldZ,
            labelFilamentX = labelFx,
            labelFilamentY = labelFy,
            labelFilamentZ = labelFz,
            doorNormalX = normalFx,
            doorNormalZ = normalFz,
            steps = emptyList(),
            specialtyKeywords = keywords
        )
    }

    private val rawHalls: List<CampusHall> = listOf(

        makeHall("GATE_S", "البوابة الجنوبية", "البوابة الرئيسية الجنوبية (ساحة النخلتين 01/12)", "Main South Gate (01/12 Plaza)", 1, 0, HallCategory.SERVICES, "الواجهة الداخلية المطلة على الساحة الوسطى", "مدخل خارجي رئيسي", "RM_GATE_S", -10.65f, -58.15f, 0.0f, -10.43f, 1.7f, 57.3f, 1.0f, -0.0f, listOf("بوابة", "مدخل", "رئيسي", "Gate", "موقعي", "GATE_S", "البوابة الجنوبية", "البوابة الرئيسية الجنوبية (ساحة النخلتين 01/12)")),
        makeHall("GATE_E", "المدخل الشرقي", "المدخل الشرقي (المواقف والممر بين 11 و12)", "East Promenade Gate (11/12)", 12, 0, HallCategory.SERVICES, "المدخل الشرقي (المواقف والممر بين 11 و12)", "مدخل خارجي رئيسي", "RM_GATE_E", 10.5f, -44.0f, 0.0f, 10.65f, 1.7f, 44.0f, -1.0f, -0.0f, listOf("مواقف", "شرق", "بوابة", "East", "GATE_E", "المدخل الشرقي", "المدخل الشرقي (المواقف والممر بين 11 و12)", "East Promenade Gate (11/12)")),
        makeHall("GATE_W", "المدخل الغربي", "المدخل الغربي (ممر أكاديمية سامسونج بين 01 و02)", "West Gate (Samsung Bridge 01/02)", 2, 0, HallCategory.SERVICES, "الواجهة الداخلية المطلة على الساحة الوسطى", "مدخل خارجي رئيسي", "RM_GATE_W", -10.65f, -36.15f, 0.0f, -10.43f, 1.7f, 35.3f, 1.0f, -0.0f, listOf("سامسونج", "غرب", "بوابة", "Samsung", "GATE_W", "المدخل الغربي", "المدخل الغربي (ممر أكاديمية سامسونج بين 01 و02)", "West Gate (Samsung Bridge 01/02)")),
        makeHall("124", "قاعة 124", "معمل سيسكو (124)", "Cisco Networking Academy Lab 124", 1, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجهة الجنوبية)", "باب أبيض منفرد بنافذة رؤية", "RM_124", -21.5f, -59.8f, 4.4f, -20.65f, 6.1f, 59.6f, 0.0f, -1.0f, listOf("سيسكو", "Cisco", "شبكات", "124", "قاعة 124", "معمل سيسكو (124)", "Cisco Networking Academy Lab 124", "مبنى 01")),
        makeHall("125", "قاعة 125", "قاعة ومعمل سيسكو 125", "Cisco Lab / Room 125", 1, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_125", -23.7f, -56.8f, 4.4f, -23.5f, 6.1f, 55.95f, 1.0f, -0.0f, listOf("سيسكو", "Cisco", "125", "قاعة 125", "قاعة ومعمل سيسكو 125", "Cisco Lab / Room 125", "مبنى 01")),
        makeHall("126", "قاعة 126", "معمل الوسائط المتعددة (126)", "Multimedia Lab 126", 1, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_126", -23.7f, -53.2f, 4.4f, -23.5f, 6.1f, 52.35f, 1.0f, -0.0f, listOf("وسائط", "Multimedia", "ملتميديا", "126", "قاعة 126", "معمل الوسائط المتعددة (126)", "Multimedia Lab 126", "مبنى 01")),
        makeHall("127", "قاعة 127", "معمل شبكات (127)", "Networks Lab 127", 1, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_127", -21.5f, -50.2f, 4.4f, -20.65f, 6.1f, 50.4f, 0.0f, 1.0f, listOf("شبكات", "Networks", "سيسكو", "127", "قاعة 127", "معمل شبكات (127)", "Networks Lab 127", "مبنى 01")),
        makeHall("128", "قاعة 128", "قاعة ومعمل 128", "Lab / Classroom 128", 1, 2, HallCategory.LABS, "مدخل البهو العلوي الشمالي", "باب أبيض منفرد بنافذة رؤية", "RM_128", -19.9f, -50.2f, 4.4f, -19.05f, 6.1f, 50.4f, 0.0f, 1.0f, listOf("معمل", "شبكات", "128", "قاعة 128", "قاعة ومعمل 128", "Lab / Classroom 128", "مبنى 01")),
        makeHall("200", "السلامة المهنية", "الصحة والسلامة المهنية", "Health and Occupational Safety", 2, 0, HallCategory.SERVICES, "الواجهة الداخلية المطلة على الساحة الوسطى", "باب زجاجي بإطار ألمنيوم", "RM_200", -10.65f, -29.85f, 0.0f, -10.43f, 1.7f, 30.7f, 1.0f, -0.0f, listOf("صحة", "سلامة", "طوارئ", "Safety", "200", "السلامة المهنية", "الصحة والسلامة المهنية", "Health and Occupational Safety")),
        makeHall("221", "قاعة 221", "مكتب وقاعة 221", "Office / Room 221", 2, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_221", -14.1f, -27.6f, 4.4f, -14.28f, 6.1f, 26.82f, -1.0f, -0.0f, listOf("مبنى 02", "تقنية المعلومات", "221", "قاعة 221", "مكتب وقاعة 221", "Office / Room 221")),
        makeHall("222", "قاعة 222", "قسم تقنية المعلومات (222)", "Information Technology Department 222", 2, 2, HallCategory.SERVICES, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_222", -14.1f, -31.8f, 4.4f, -14.28f, 6.1f, 31.02f, -1.0f, -0.0f, listOf("تقنية المعلومات", "IT", "قسم", "222", "قاعة 222", "قسم تقنية المعلومات (222)", "Information Technology Department 222", "مبنى 02")),
        makeHall("223", "قاعة 223", "مكتب وقاعة 223", "Office / Room 223", 2, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أزرق فاتح منفرد", "RM_223", -14.1f, -34.0f, 4.4f, -14.28f, 6.1f, 33.22f, -1.0f, -0.0f, listOf("مبنى 02", "223", "قاعة 223", "مكتب وقاعة 223", "Office / Room 223")),
        makeHall("224", "قاعة 224", "مكتب وقاعة 224 (عند جسر 01↔02)", "Office / Room 224 (Bridge 01-02)", 2, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_224", -14.1f, -38.4f, 4.4f, -14.28f, 6.1f, 37.62f, -1.0f, -0.0f, listOf("جسر", "مبنى 02", "224", "قاعة 224", "مكتب وقاعة 224 (عند جسر 01↔02)", "Office / Room 224 (Bridge 01-02)")),
        makeHall("227", "قاعة 227", "قاعة ومعمل 227", "Classroom / Lab 227", 2, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الجنوبية)", "باب أبيض منفرد بنافذة رؤية", "RM_227", -21.5f, -37.8f, 4.4f, -20.65f, 6.1f, 37.6f, 0.0f, -1.0f, listOf("قاعة", "مبنى 02", "227", "قاعة 227", "قاعة ومعمل 227", "Classroom / Lab 227")),
        makeHall("228", "قاعة 228", "قاعة تدريبية 228", "Classroom 228", 2, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_228", -23.7f, -34.8f, 4.4f, -23.5f, 6.1f, 33.95f, 1.0f, -0.0f, listOf("قاعة", "مبنى 02", "228", "قاعة 228", "قاعة تدريبية 228", "Classroom 228")),
        makeHall("229", "قاعة 229", "قاعة ومكتب 229", "Room 229", 2, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_229", -23.7f, -31.2f, 4.4f, -23.5f, 6.1f, 30.35f, 1.0f, -0.0f, listOf("مبنى 02", "229", "قاعة 229", "قاعة ومكتب 229", "Room 229")),
        makeHall("230", "قاعة 230", "معمل وقاعة 230", "Lab / Room 230", 2, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_230", -21.5f, -28.2f, 4.4f, -20.65f, 6.1f, 28.4f, 0.0f, 1.0f, listOf("معمل", "مبنى 02", "230", "قاعة 230", "معمل وقاعة 230", "Lab / Room 230")),
        makeHall("SBC", "SBC", "المركز السعودي البريطاني للغات والحاسب (SBC)", "Saudi British Center (SBC)", 3, 0, HallCategory.SERVICES, "الواجهة الداخلية المطلة على الساحة الوسطى", "باب زجاجي بإطار ألمنيوم", "RM_SBC", -10.65f, -14.15f, 0.0f, -10.43f, 1.7f, 13.3f, 1.0f, -0.0f, listOf("SBC", "انجليزي", "لغات", "البريطاني", "المركز السعودي البريطاني للغات والحاسب (SBC)", "Saudi British Center (SBC)", "مبنى 03")),
        makeHall("301", "قاعة 301", "معمل الشبكات (301)", "Networks Lab 301", 3, 0, HallCategory.LABS, "الجناح الأيسر من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_301", -21.3f, -16.6f, 0.0f, -21.12f, 1.7f, 15.75f, 1.0f, -0.0f, listOf("شبكات", "Networks", "301", "قاعة 301", "معمل الشبكات (301)", "Networks Lab 301", "مبنى 03")),
        makeHall("302", "قاعة 302", "معمل حاسب (302)", "Computer Lab 302", 3, 0, HallCategory.LABS, "يسار القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_302", -23.0f, -14.4f, 0.0f, -22.82f, 1.7f, 15.25f, 1.0f, -0.0f, listOf("حاسب", "Computer", "302", "قاعة 302", "معمل حاسب (302)", "Computer Lab 302", "مبنى 03")),
        makeHall("303", "قاعة 303", "قاعة ومعمل 303 (الباب المزدوج المركزي)", "Central Double-Door Lab 303", 3, 0, HallCategory.LABS, "منتصف البهو مباشرة أمام المدخل (باب مزدوج)", "باب أبيض مزدوج مركزي", "RM_303", -23.0f, -11.0f, 0.0f, -22.82f, 1.7f, 9.85f, 1.0f, -0.0f, listOf("حاسب", "باب مزدوج", "303", "قاعة 303", "قاعة ومعمل 303 (الباب المزدوج المركزي)", "Central Double-Door Lab 303", "مبنى 03")),
        makeHall("304", "قاعة 304", "معمل أنظمة التشغيل (304)", "Operating Systems Lab 304", 3, 0, HallCategory.LABS, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_304", -23.0f, -7.6f, 0.0f, -22.82f, 1.7f, 6.75f, 1.0f, -0.0f, listOf("أنظمة التشغيل", "OS", "Operating Systems", "304", "قاعة 304", "معمل أنظمة التشغيل (304)", "Operating Systems Lab 304", "مبنى 03")),
        makeHall("322", "قاعة 322", "مكتب وقاعة 322", "Room 322", 3, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_322", -14.1f, -7.6f, 4.4f, -14.28f, 6.1f, 6.82f, -1.0f, -0.0f, listOf("مبنى 03", "322", "قاعة 322", "مكتب وقاعة 322", "Room 322")),
        makeHall("323", "قاعة 323", "مكتب وقاعة 323", "Room 323", 3, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_323", -14.1f, -9.8f, 4.4f, -14.28f, 6.1f, 9.02f, -1.0f, -0.0f, listOf("مبنى 03", "323", "قاعة 323", "مكتب وقاعة 323", "Room 323")),
        makeHall("324", "قاعة 324", "مكتب وقاعة 324", "Room 324", 3, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_324", -14.1f, -12.0f, 4.4f, -14.28f, 6.1f, 11.22f, -1.0f, -0.0f, listOf("مبنى 03", "324", "قاعة 324", "مكتب وقاعة 324", "Room 324")),
        makeHall("325", "قاعة 325", "مكتب وقاعة 325", "Room 325", 3, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_325", -14.1f, -14.2f, 4.4f, -14.28f, 6.1f, 13.42f, -1.0f, -0.0f, listOf("مبنى 03", "325", "قاعة 325", "مكتب وقاعة 325", "Room 325")),
        makeHall("327", "قاعة 327", "قاعة ومعمل 327", "Lab / Classroom 327", 3, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجهة الجنوبية)", "باب أبيض منفرد بنافذة رؤية", "RM_327", -21.5f, -15.8f, 4.4f, -20.65f, 6.1f, 15.6f, 0.0f, -1.0f, listOf("مبنى 03", "327", "قاعة 327", "قاعة ومعمل 327", "Lab / Classroom 327")),
        makeHall("328", "قاعة 328", "قاعة 328 (الباب الخشبي)", "Room 328", 3, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب خشبي منفرد", "RM_328", -23.7f, -12.8f, 4.4f, -23.5f, 6.1f, 11.95f, 1.0f, -0.0f, listOf("مبنى 03", "328", "قاعة 328", "قاعة 328 (الباب الخشبي)", "Room 328")),
        makeHall("329", "قاعة 329", "قاعة 329 (الباب الخشبي الداكن)", "Room 329", 3, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب خشبي منفرد", "RM_329", -23.7f, -9.2f, 4.4f, -23.5f, 6.1f, 8.35f, 1.0f, -0.0f, listOf("مبنى 03", "329", "قاعة 329", "قاعة 329 (الباب الخشبي الداكن)", "Room 329")),
        makeHall("330", "قاعة 330", "قاعة ومعمل 330", "Classroom / Lab 330", 3, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_330", -21.5f, -6.2f, 4.4f, -20.65f, 6.1f, 6.4f, 0.0f, 1.0f, listOf("مبنى 03", "330", "قاعة 330", "قاعة ومعمل 330", "Classroom / Lab 330")),
        makeHall("401", "قاعة 401", "معمل مشروع (401)", "Project Lab 401", 4, 0, HallCategory.LABS, "الجناح الأيسر من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_401", -21.3f, 5.4f, 0.0f, -21.12f, 1.7f, -6.25f, 1.0f, -0.0f, listOf("مشروع", "Project", "401", "قاعة 401", "معمل مشروع (401)", "Project Lab 401", "مبنى 04")),
        makeHall("402", "قاعة 402", "ورشة إلكترونية (402)", "Electronics Workshop 402", 4, 0, HallCategory.LABS, "يسار القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_402", -23.0f, 7.6f, 0.0f, -22.82f, 1.7f, -6.75f, 1.0f, -0.0f, listOf("ورشة", "إلكترونية", "Workshop", "402", "قاعة 402", "ورشة إلكترونية (402)", "Electronics Workshop 402", "مبنى 04")),
        makeHall("403", "قاعة 403", "القاعة المركزية 403 (الباب المزدوج)", "Central Double-Door Hall 403", 4, 0, HallCategory.LABS, "منتصف البهو مباشرة أمام المدخل (باب مزدوج)", "باب أبيض مزدوج مركزي", "RM_403", -23.0f, 11.0f, 0.0f, -22.82f, 1.7f, -12.15f, 1.0f, -0.0f, listOf("باب مزدوج", "مبنى 04", "403", "قاعة 403", "القاعة المركزية 403 (الباب المزدوج)", "Central Double-Door Hall 403")),
        makeHall("404", "قاعة 404", "معمل أنظمة تشغيل الحاسب (404)", "PC Operating Systems Lab 404", 4, 0, HallCategory.LABS, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_404", -23.0f, 14.4f, 0.0f, -22.82f, 1.7f, -15.25f, 1.0f, -0.0f, listOf("أنظمة تشغيل", "حاسب", "OS", "404", "قاعة 404", "معمل أنظمة تشغيل الحاسب (404)", "PC Operating Systems Lab 404", "مبنى 04")),
        makeHall("405", "قاعة 405", "معمل الدوائر المنطقية (405)", "Logic Circuits Lab 405", 4, 0, HallCategory.LABS, "الجناح الأيمن من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_405", -21.3f, 16.6f, 0.0f, -21.12f, 1.7f, -15.75f, 1.0f, -0.0f, listOf("دوائر منطقية", "Logic", "405", "قاعة 405", "معمل الدوائر المنطقية (405)", "Logic Circuits Lab 405", "مبنى 04")),
        makeHall("421", "قاعة 421", "مكتب وقاعة 421 (عند مخرج 04↔05)", "Room 421", 4, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_421", -14.1f, 16.4f, 4.4f, -14.28f, 6.1f, -17.18f, -1.0f, -0.0f, listOf("مبنى 04", "421", "قاعة 421", "مكتب وقاعة 421 (عند مخرج 04↔05)", "Room 421")),
        makeHall("422", "قاعة 422", "مكتب وقاعة 422", "Room 422", 4, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_422", -14.1f, 14.4f, 4.4f, -14.28f, 6.1f, -15.18f, -1.0f, -0.0f, listOf("مبنى 04", "422", "قاعة 422", "مكتب وقاعة 422", "Room 422")),
        makeHall("423", "قاعة 423", "مكتب وقاعة 423", "Room 423", 4, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_423", -14.1f, 12.2f, 4.4f, -14.28f, 6.1f, -12.98f, -1.0f, -0.0f, listOf("مبنى 04", "423", "قاعة 423", "مكتب وقاعة 423", "Room 423")),
        makeHall("424", "قاعة 424", "مكتب وقاعة 424", "Room 424", 4, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_424", -14.1f, 10.0f, 4.4f, -14.28f, 6.1f, -10.78f, -1.0f, -0.0f, listOf("مبنى 04", "424", "قاعة 424", "مكتب وقاعة 424", "Room 424")),
        makeHall("425", "قاعة 425", "مكتب وقاعة 425", "Room 425", 4, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_425", -14.1f, 7.8f, 4.4f, -14.28f, 6.1f, -8.58f, -1.0f, -0.0f, listOf("مبنى 04", "425", "قاعة 425", "مكتب وقاعة 425", "Room 425")),
        makeHall("426", "قاعة 426", "مكتب مدربين 426 (عند مدخل 03↔04)", "Instructors Office 426", 4, 2, HallCategory.SERVICES, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_426", -14.1f, 5.6f, 4.4f, -14.28f, 6.1f, -6.38f, -1.0f, -0.0f, listOf("مكتب", "مدربين", "426", "قاعة 426", "مكتب مدربين 426 (عند مدخل 03↔04)", "Instructors Office 426", "مبنى 04")),
        makeHall("427", "قاعة 427", "معمل وقاعة 427", "Lab / Classroom 427", 4, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_427", -23.7f, 9.2f, 4.4f, -23.5f, 6.1f, -10.05f, 1.0f, -0.0f, listOf("تجميع", "معمل", "427", "قاعة 427", "معمل وقاعة 427", "Lab / Classroom 427", "مبنى 04")),
        makeHall("430", "قاعة 430", "قاعة ومعمل 430", "Classroom / Lab 430", 4, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_430", -21.5f, 15.8f, 4.4f, -20.65f, 6.1f, -15.6f, 0.0f, 1.0f, listOf("قاعة", "مبنى 04", "430", "قاعة 430", "قاعة ومعمل 430", "Classroom / Lab 430")),
        makeHall("501", "قاعة 501", "معمل المشاريع (501)", "Projects Lab 501", 5, 0, HallCategory.LABS, "الجناح الأيسر من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_501", -21.3f, 27.4f, 0.0f, -21.12f, 1.7f, -28.25f, 1.0f, -0.0f, listOf("مشاريع", "Projects", "501", "قاعة 501", "معمل المشاريع (501)", "Projects Lab 501", "مبنى 05")),
        makeHall("502", "قاعة 502", "قاعة ومعمل اتصالات 502", "Communications Room 502", 5, 0, HallCategory.LABS, "يسار القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_502", -23.0f, 29.6f, 0.0f, -22.82f, 1.7f, -28.75f, 1.0f, -0.0f, listOf("اتصالات", "502", "قاعة 502", "قاعة ومعمل اتصالات 502", "Communications Room 502", "مبنى 05")),
        makeHall("503", "قاعة 503", "معمل أساسيات الاتصالات الرقمية (503)", "Digital Communications Lab 503", 5, 0, HallCategory.LABS, "منتصف البهو مباشرة أمام المدخل (باب مزدوج)", "باب أبيض مزدوج مركزي", "RM_503", -23.0f, 33.0f, 0.0f, -22.82f, 1.7f, -34.15f, 1.0f, -0.0f, listOf("اتصالات رقمية", "Digital", "باب مزدوج", "503", "قاعة 503", "معمل أساسيات الاتصالات الرقمية (503)", "Digital Communications Lab 503", "مبنى 05")),
        makeHall("504", "قاعة 504", "معمل الألياف البصرية (504)", "Optical Fibers Lab 504", 5, 0, HallCategory.LABS, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_504", -23.0f, 36.4f, 0.0f, -22.82f, 1.7f, -37.25f, 1.0f, -0.0f, listOf("ألياف بصرية", "Optical", "Fiber", "504", "قاعة 504", "معمل الألياف البصرية (504)", "Optical Fibers Lab 504", "مبنى 05")),
        makeHall("505", "قاعة 505", "معمل وقاعة 505 (بجوار دورات المياه)", "Lab / Room 505", 5, 0, HallCategory.LABS, "الجناح الأيمن من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_505", -21.3f, 38.6f, 0.0f, -21.12f, 1.7f, -37.75f, 1.0f, -0.0f, listOf("معالجات", "اتصالات", "505", "قاعة 505", "معمل وقاعة 505 (بجوار دورات المياه)", "Lab / Room 505", "مبنى 05")),
        makeHall("522", "قاعة 522", "مكتب 522 (جسر المكاتب المغلق 05↔06)", "Bridge Office 522 (05-06)", 5, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 05 ومبنى 06)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_522", -17.2f, 42.6f, 4.4f, -17.02f, 6.1f, -43.22f, 1.0f, -0.0f, listOf("جسر", "مكتب", "اتصالات", "522", "قاعة 522", "مكتب 522 (جسر المكاتب المغلق 05↔06)", "Bridge Office 522 (05-06)", "مبنى 05")),
        makeHall("523", "قاعة 523", "مكتب 523 (جسر المكاتب المغلق 05↔06)", "Bridge Office 523 (05-06)", 5, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 05 ومبنى 06)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_523", -17.2f, 41.0f, 4.4f, -17.02f, 6.1f, -41.62f, 1.0f, -0.0f, listOf("جسر", "مكتب", "اتصالات", "523", "قاعة 523", "مكتب 523 (جسر المكاتب المغلق 05↔06)", "Bridge Office 523 (05-06)", "مبنى 05")),
        makeHall("524", "قاعة 524", "مكتب وقاعة 524", "Office / Room 524", 5, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_524", -14.1f, 38.4f, 4.4f, -14.28f, 6.1f, -39.18f, -1.0f, -0.0f, listOf("اتصالات", "524", "قاعة 524", "مكتب وقاعة 524", "Office / Room 524", "مبنى 05")),
        makeHall("525", "قاعة 525", "مكتب وقاعة 525", "Office / Room 525", 5, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_525", -14.1f, 36.4f, 4.4f, -14.28f, 6.1f, -37.18f, -1.0f, -0.0f, listOf("اتصالات", "525", "قاعة 525", "مكتب وقاعة 525", "Office / Room 525", "مبنى 05")),
        makeHall("526", "قاعة 526", "مكتب وقاعة 526", "Office / Room 526", 5, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_526", -14.1f, 34.2f, 4.4f, -14.28f, 6.1f, -34.98f, -1.0f, -0.0f, listOf("اتصالات", "526", "قاعة 526", "مكتب وقاعة 526", "Office / Room 526", "مبنى 05")),
        makeHall("527", "قاعة 527", "مكتب وقاعة 527", "Office / Room 527", 5, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_527", -14.1f, 29.8f, 4.4f, -14.28f, 6.1f, -30.58f, -1.0f, -0.0f, listOf("اتصالات", "527", "قاعة 527", "مكتب وقاعة 527", "Office / Room 527", "مبنى 05")),
        makeHall("531", "قاعة 531", "قاعة ومعمل اتصالات 531", "Communications Lab 531", 5, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_531", -23.7f, 31.2f, 4.4f, -23.5f, 6.1f, -32.05f, 1.0f, -0.0f, listOf("اتصالات", "معمل", "531", "قاعة 531", "قاعة ومعمل اتصالات 531", "Communications Lab 531", "مبنى 05")),
        makeHall("532", "قاعة 532", "قاعة ومعمل اتصالات 532", "Communications Lab 532", 5, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_532", -23.7f, 34.8f, 4.4f, -23.5f, 6.1f, -35.65f, 1.0f, -0.0f, listOf("اتصالات", "معمل", "532", "قاعة 532", "قاعة ومعمل اتصالات 532", "Communications Lab 532", "مبنى 05")),
        makeHall("601", "قاعة 601", "معمل الهوائيات وانتشار الموجات (601)", "Antenna & Wave Propagation Lab 601", 6, 0, HallCategory.LABS, "الجناح الأيسر من الدور الأرضي", "باب أزرق فاتح منفرد", "RM_601", -21.3f, 49.4f, 0.0f, -21.12f, 1.7f, -50.25f, 1.0f, -0.0f, listOf("هوائيات", "موجات", "Antenna", "601", "قاعة 601", "معمل الهوائيات وانتشار الموجات (601)", "Antenna & Wave Propagation Lab 601", "مبنى 06")),
        makeHall("602", "قاعة 602", "معمل أساسيات الهواتف والتحويل (602)", "Basic Telephony & Switching Lab 602", 6, 0, HallCategory.LABS, "يسار القاعة المركزية في البهو الأرضي", "مدخل بإطار خشبي داكن", "RM_602", -23.0f, 51.6f, 0.0f, -22.82f, 1.7f, -50.75f, 1.0f, -0.0f, listOf("هواتف", "مقاسم", "تحويل", "Telephony", "602", "قاعة 602", "معمل أساسيات الهواتف والتحويل (602)", "Basic Telephony & Switching Lab 602")),
        makeHall("603", "قاعة 603", "معمل دوائر إلكترونية (603)", "Electronic Circuits Lab 603", 6, 0, HallCategory.LABS, "منتصف البهو مباشرة أمام المدخل (باب مزدوج)", "باب أبيض منفرد بنافذة رؤية", "RM_603", -23.0f, 55.0f, 0.0f, -22.82f, 1.7f, -56.15f, 1.0f, -0.0f, listOf("دوائر إلكترونية", "Circuits", "603", "قاعة 603", "معمل دوائر إلكترونية (603)", "Electronic Circuits Lab 603", "مبنى 06")),
        makeHall("604", "قاعة 604", "معمل الميكروويف والأقمار الصناعية (604)", "Microwave and Satellite Lab 604", 6, 0, HallCategory.LABS, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_604", -23.0f, 58.4f, 0.0f, -22.82f, 1.7f, -59.25f, 1.0f, -0.0f, listOf("ميكروويف", "أقمار صناعية", "Microwave", "Satellite", "604", "قاعة 604", "معمل الميكروويف والأقمار الصناعية (604)", "Microwave and Satellite Lab 604")),
        makeHall("605", "قاعة 605", "معمل الإلكترونيات (605)", "Electronics Lab 605", 6, 0, HallCategory.LABS, "الجناح الأيمن من الدور الأرضي", "باب أزرق فاتح منفرد", "RM_605", -21.3f, 60.6f, 0.0f, -21.12f, 1.7f, -59.75f, 1.0f, -0.0f, listOf("إلكترونيات", "Electronics", "605", "قاعة 605", "معمل الإلكترونيات (605)", "Electronics Lab 605", "مبنى 06")),
        makeHall("621", "قاعة 621", "مكتب وقاعة 621", "Office / Room 621", 6, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_621", -14.1f, 54.0f, 4.4f, -14.28f, 6.1f, -54.78f, -1.0f, -0.0f, listOf("مبنى 06", "621", "قاعة 621", "مكتب وقاعة 621", "Office / Room 621")),
        makeHall("622", "قاعة 622", "مكتب وقاعة 622", "Office / Room 622", 6, 2, HallCategory.CLASSROOMS, "يمين الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_622", -14.1f, 51.8f, 4.4f, -14.28f, 6.1f, -52.58f, -1.0f, -0.0f, listOf("مبنى 06", "622", "قاعة 622", "مكتب وقاعة 622", "Office / Room 622")),
        makeHall("624", "قاعة 624", "مكتب 624 (جسر المكاتب المغلق 05↔06)", "Bridge Office 624 (05-06)", 6, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 05 ومبنى 06)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_624", -17.2f, 47.0f, 4.4f, -17.02f, 6.1f, -47.62f, 1.0f, -0.0f, listOf("جسر", "مكتب", "624", "قاعة 624", "مكتب 624 (جسر المكاتب المغلق 05↔06)", "Bridge Office 624 (05-06)", "مبنى 06")),
        makeHall("625", "قاعة 625", "مكتب 625 (جسر المكاتب المغلق 05↔06)", "Bridge Office 625 (05-06)", 6, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 05 ومبنى 06)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_625", -17.2f, 45.4f, 4.4f, -17.02f, 6.1f, -46.02f, 1.0f, -0.0f, listOf("جسر", "مكتب", "625", "قاعة 625", "مكتب 625 (جسر المكاتب المغلق 05↔06)", "Bridge Office 625 (05-06)", "مبنى 06")),
        makeHall("627", "قاعة 627", "قاعة تدريبية (627)", "Classroom 627", 6, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الجنوبية)", "باب أبيض منفرد بنافذة رؤية", "RM_627", -21.5f, 50.2f, 4.4f, -20.65f, 6.1f, -50.4f, 0.0f, -1.0f, listOf("قاعة", "تدريبية", "627", "قاعة 627", "قاعة تدريبية (627)", "Classroom 627", "مبنى 06")),
        makeHall("628", "قاعة 628", "النادي العلمي والتقني (628)", "Science and Technology Club 628", 6, 2, HallCategory.SERVICES, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_628", -23.7f, 53.2f, 4.4f, -23.5f, 6.1f, -54.05f, 1.0f, -0.0f, listOf("نادي", "علمي", "تقني", "Club", "628", "قاعة 628", "النادي العلمي والتقني (628)", "Science and Technology Club 628")),
        makeHall("629", "قاعة 629", "معمل تدريبي (629)", "Training Lab 629", 6, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_629", -23.7f, 56.8f, 4.4f, -23.5f, 6.1f, -57.65f, 1.0f, -0.0f, listOf("معمل", "تدريبي", "629", "قاعة 629", "معمل تدريبي (629)", "Training Lab 629", "مبنى 06")),
        makeHall("630", "قاعة 630", "قاعة ومعمل 630", "Room 630", 6, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_630", -21.5f, 59.8f, 4.4f, -20.65f, 6.1f, -59.6f, 0.0f, 1.0f, listOf("مبنى 06", "630", "قاعة 630", "قاعة ومعمل 630", "Room 630")),
        makeHall("631", "قاعة 631", "معمل التدرب الإلكتروني (631)", "E-Training Lab 631", 6, 2, HallCategory.LABS, "مدخل البهو العلوي الشمالي", "باب أبيض منفرد بنافذة رؤية", "RM_631", -19.9f, 59.8f, 4.4f, -19.05f, 6.1f, -59.6f, 0.0f, 1.0f, listOf("تدرب إلكتروني", "E-Training", "631", "قاعة 631", "معمل التدرب الإلكتروني (631)", "E-Training Lab 631", "مبنى 06")),
        makeHall("C1", "المكتبة (C1)", "المكتبة الرئيسية (C1) - الجناح الشمالي بين 06 و07", "Main Library (C1)", 14, 0, HallCategory.SERVICES, "المدخل الزجاجي للمكتبة الرئيسية (C1) خلف برج الدرج الشمالي بين 06 و07", "باب زجاجي بإطار ألمنيوم", "RM_C1", 1.2f, 55.15f, 0.0f, 2.2f, 1.7f, -54.92f, 0.0f, 1.0f, listOf("مكتبة", "كتب", "C1", "Library", "المكتبة (C1)", "المكتبة الرئيسية (C1) - الجناح الشمالي بين 06 و07", "Main Library (C1)", "المكتبة (C1/C2)")),
        makeHall("C2", "مصادر التدريب (C2)", "التدريب الإلكتروني ومصادر التدريب (C2 - الجسر الأحمر)", "E-Learning & Training Resources (C2)", 14, 2, HallCategory.SERVICES, "مباشرة على الجسر العلوي الشمالي ذي البلاط الأحمر بين مبنى 06 ومبنى 07", "باب زجاجي بإطار ألمنيوم", "RM_C2", 0.5f, 55.68f, 4.4f, 1.4f, 6.1f, -55.48f, 0.0f, 1.0f, listOf("C2", "تدريب إلكتروني", "مصادر التدريب", "جسر أحمر", "مصادر التدريب (C2)", "التدريب الإلكتروني ومصادر التدريب (C2 - الجسر الأحمر)", "E-Learning & Training Resources (C2)", "المكتبة (C1/C2)")),
        makeHall("701", "قرطاسية ذكرى (701)", "قرطاسية ذكرى - خدمات طلابية وطباعة (701)", "Thikra Stationery & Student Services 701", 7, 0, HallCategory.SERVICES, "الجناح الأيسر من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_701", 21.3f, 60.6f, 0.0f, 21.12f, 1.7f, -59.75f, -1.0f, -0.0f, listOf("قرطاسية", "ذكرى", "طباعة", "تصوير", "Stationery", "701", "قرطاسية ذكرى (701)", "قرطاسية ذكرى - خدمات طلابية وطباعة (701)")),
        makeHall("702", "قاعة 702", "ورشة الإلكترونيات الأساسية (702)", "Basic Electronics Workshop 702", 7, 0, HallCategory.LABS, "يسار القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_702", 23.0f, 58.4f, 0.0f, 22.82f, 1.7f, -59.25f, -1.0f, -0.0f, listOf("ورشة", "إلكترونيات أساسية", "702", "قاعة 702", "ورشة الإلكترونيات الأساسية (702)", "Basic Electronics Workshop 702", "مبنى 07")),
        makeHall("703", "قاعة 703", "ورشة تأسيسية (703 - الباب المزدوج)", "Fundamental Workshop 703", 7, 0, HallCategory.LABS, "منتصف البهو مباشرة أمام المدخل (باب مزدوج)", "باب أبيض مزدوج مركزي", "RM_703", 23.0f, 55.0f, 0.0f, 22.82f, 1.7f, -56.15f, -1.0f, -0.0f, listOf("ورشة تأسيسية", "Fundamental", "باب مزدوج", "703", "قاعة 703", "ورشة تأسيسية (703 - الباب المزدوج)", "Fundamental Workshop 703", "مبنى 07")),
        makeHall("704", "قاعة 704", "معمل وقاعة 704", "Lab / Classroom 704", 7, 0, HallCategory.LABS, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_704", 23.0f, 51.6f, 0.0f, 22.82f, 1.7f, -50.75f, -1.0f, -0.0f, listOf("معمل", "PLC", "مبنى 07", "704", "قاعة 704", "معمل وقاعة 704", "Lab / Classroom 704")),
        makeHall("705", "قاعة 705", "معمل وقاعة الحاسب التدريبي (705)", "Computer Training Lab 705", 7, 0, HallCategory.LABS, "الجناح الأيمن من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_705", 21.3f, 49.4f, 0.0f, 21.12f, 1.7f, -50.25f, -1.0f, -0.0f, listOf("حاسب", "قاعة", "705", "قاعة 705", "معمل وقاعة الحاسب التدريبي (705)", "Computer Training Lab 705", "مبنى 07")),
        makeHall("721", "قاعة 721", "مكتب 721", "Office 721", 7, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_721", 14.1f, 54.0f, 4.4f, 14.28f, 6.1f, -54.78f, 1.0f, -0.0f, listOf("مبنى 07", "721", "قاعة 721", "مكتب 721", "Office 721")),
        makeHall("722", "قاعة 722", "مكتب 722", "Office 722", 7, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_722", 14.1f, 51.8f, 4.4f, 14.28f, 6.1f, -52.58f, 1.0f, -0.0f, listOf("مبنى 07", "722", "قاعة 722", "مكتب 722", "Office 722")),
        makeHall("723", "قاعة 723", "مكتب 723 (عند بوابة 07 لجسر 07↔08)", "Office 723", 7, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_723", 14.1f, 49.6f, 4.4f, 14.28f, 6.1f, -50.38f, 1.0f, -0.0f, listOf("مبنى 07", "جسر", "723", "قاعة 723", "مكتب 723 (عند بوابة 07 لجسر 07↔08)", "Office 723")),
        makeHall("724", "قاعة 724", "مكتب 724 (جسر المكاتب المغلق 07↔08)", "Bridge Office 724 (07-08)", 7, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 08 ومبنى 07)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_724", 17.2f, 47.4f, 4.4f, 17.02f, 6.1f, -48.0f, -1.0f, -0.0f, listOf("جسر", "مكتب", "724", "قاعة 724", "مكتب 724 (جسر المكاتب المغلق 07↔08)", "Bridge Office 724 (07-08)", "مبنى 07")),
        makeHall("725", "قاعة 725", "مكتب 725 (جسر المكاتب المغلق 07↔08)", "Bridge Office 725 (07-08)", 7, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 08 ومبنى 07)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_725", 17.2f, 46.1f, 4.4f, 17.02f, 6.1f, -46.7f, -1.0f, -0.0f, listOf("جسر", "مكتب", "725", "قاعة 725", "مكتب 725 (جسر المكاتب المغلق 07↔08)", "Bridge Office 725 (07-08)", "مبنى 07")),
        makeHall("726", "قاعة 726", "مكتب 726 (جسر المكاتب المغلق 07↔08)", "Bridge Office 726 (07-08)", 7, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 08 ومبنى 07)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_726", 17.2f, 44.8f, 4.4f, 17.02f, 6.1f, -45.4f, -1.0f, -0.0f, listOf("جسر", "مكتب", "726", "قاعة 726", "مكتب 726 (جسر المكاتب المغلق 07↔08)", "Bridge Office 726 (07-08)", "مبنى 07")),
        makeHall("727", "قاعة 727", "قاعة ومعمل 727", "Room / Lab 727", 7, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الجنوبية)", "باب أبيض منفرد بنافذة رؤية", "RM_727", 21.5f, 50.2f, 4.4f, 20.65f, 6.1f, -50.4f, -0.0f, -1.0f, listOf("مبنى 07", "727", "قاعة 727", "قاعة ومعمل 727", "Room / Lab 727")),
        makeHall("728", "قاعة 728", "معمل عناصر إلكترونية (728)", "Electronics Devices Lab 728", 7, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_728", 23.7f, 53.2f, 4.4f, 23.5f, 6.1f, -54.05f, -1.0f, -0.0f, listOf("عناصر إلكترونية", "Devices", "728", "قاعة 728", "معمل عناصر إلكترونية (728)", "Electronics Devices Lab 728", "مبنى 07")),
        makeHall("729", "قاعة 729", "قاعة ومعمل 729", "Room / Lab 729", 7, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_729", 23.7f, 56.8f, 4.4f, 23.5f, 6.1f, -57.65f, -1.0f, -0.0f, listOf("مبنى 07", "729", "قاعة 729", "قاعة ومعمل 729", "Room / Lab 729")),
        makeHall("730", "قاعة 730", "ورشة صيانة إلكترونية ومعمل محاكاة (1) (730)", "Electronics Maintenance & Simulation Lab (1) 730", 7, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_730", 21.5f, 59.8f, 4.4f, 20.65f, 6.1f, -59.6f, -0.0f, 1.0f, listOf("صيانة إلكترونية", "محاكاة", "Multisim", "MATLAB", "Simulation", "730", "قاعة 730", "ورشة صيانة إلكترونية ومعمل محاكاة (1) (730)")),
        makeHall("802", "قاعة 802", "معمل 802 (الباب الأزرق الفاتح)", "Lab 802", 8, 0, HallCategory.LABS, "يسار القاعة المركزية في البهو الأرضي", "باب أزرق فاتح منفرد", "RM_802", 23.0f, 36.4f, 0.0f, 22.82f, 1.7f, -37.25f, -1.0f, -0.0f, listOf("مبنى 08", "معمل", "802", "قاعة 802", "معمل 802 (الباب الأزرق الفاتح)", "Lab 802")),
        makeHall("803", "قاعة 803", "معمل تحكم آلي - MATLAB (803 - الباب المزدوج)", "Automatic Control Lab 803 (MATLAB)", 8, 0, HallCategory.LABS, "منتصف البهو مباشرة أمام المدخل (باب مزدوج)", "باب أبيض مزدوج مركزي", "RM_803", 23.0f, 33.0f, 0.0f, 22.82f, 1.7f, -34.15f, -1.0f, -0.0f, listOf("تحكم آلي", "Control", "MATLAB", "باب مزدوج", "803", "قاعة 803", "معمل تحكم آلي - MATLAB (803 - الباب المزدوج)", "Automatic Control Lab 803 (MATLAB)")),
        makeHall("804", "قاعة 804", "معمل وقاعة 804", "Lab / Room 804", 8, 0, HallCategory.LABS, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_804", 23.0f, 29.6f, 0.0f, 22.82f, 1.7f, -28.75f, -1.0f, -0.0f, listOf("إلكترونيات صناعية", "مبنى 08", "804", "قاعة 804", "معمل وقاعة 804", "Lab / Room 804")),
        makeHall("805", "قاعة 805", "معمل وقاعة 805 (بجوار دورات المياه)", "Lab / Room 805", 8, 0, HallCategory.LABS, "الجناح الأيمن من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_805", 21.3f, 27.4f, 0.0f, 21.12f, 1.7f, -28.25f, -1.0f, -0.0f, listOf("مبنى 08", "805", "قاعة 805", "معمل وقاعة 805 (بجوار دورات المياه)", "Lab / Room 805")),
        makeHall("821", "قاعة 821", "مكتب 821 (جسر المكاتب المغلق 07↔08)", "Bridge Office 821 (07-08)", 8, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 08 ومبنى 07)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_821", 17.2f, 43.4f, 4.4f, 17.02f, 6.1f, -44.0f, -1.0f, -0.0f, listOf("جسر", "مكتب", "821", "قاعة 821", "مكتب 821 (جسر المكاتب المغلق 07↔08)", "Bridge Office 821 (07-08)", "مبنى 08")),
        makeHall("822", "قاعة 822", "مكتب 822 (جسر المكاتب المغلق 07↔08)", "Bridge Office 822 (07-08)", 8, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 08 ومبنى 07)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_822", 17.2f, 42.1f, 4.4f, 17.02f, 6.1f, -42.7f, -1.0f, -0.0f, listOf("جسر", "مكتب", "822", "قاعة 822", "مكتب 822 (جسر المكاتب المغلق 07↔08)", "Bridge Office 822 (07-08)", "مبنى 08")),
        makeHall("823", "قاعة 823", "مكتب 823 (جسر المكاتب المغلق 07↔08)", "Bridge Office 823 (07-08)", 8, 2, HallCategory.SERVICES, "داخل جسر المكاتب الزجاجي المغلق (بين مبنى 08 ومبنى 07)", "باب مكتب داخل الجسر الزجاجي المغلق", "RM_823", 17.2f, 40.8f, 4.4f, 17.02f, 6.1f, -41.4f, -1.0f, -0.0f, listOf("جسر", "مكتب", "823", "قاعة 823", "مكتب 823 (جسر المكاتب المغلق 07↔08)", "Bridge Office 823 (07-08)", "مبنى 08")),
        makeHall("824", "قاعة 824", "مكتب 824 (عند بوابة 80/08 لجسر 07↔08)", "Office 824", 8, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_824", 14.1f, 38.4f, 4.4f, 14.28f, 6.1f, -39.18f, 1.0f, -0.0f, listOf("بوابة 80", "مبنى 08", "824", "قاعة 824", "مكتب 824 (عند بوابة 80/08 لجسر 07↔08)", "Office 824")),
        makeHall("825", "قاعة 825", "مكتب وقاعة 825", "Office / Room 825", 8, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_825", 14.1f, 36.4f, 4.4f, 14.28f, 6.1f, -37.18f, 1.0f, -0.0f, listOf("مبنى 08", "825", "قاعة 825", "مكتب وقاعة 825", "Office / Room 825")),
        makeHall("826", "قاعة 826", "مكتب وقاعة 826", "Office / Room 826", 8, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_826", 14.1f, 34.2f, 4.4f, 14.28f, 6.1f, -34.98f, 1.0f, -0.0f, listOf("مبنى 08", "826", "قاعة 826", "مكتب وقاعة 826", "Office / Room 826")),
        makeHall("827", "قاعة 827", "مكتب وقاعة 827", "Office / Room 827", 8, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_827", 14.1f, 32.0f, 4.4f, 14.28f, 6.1f, -32.78f, 1.0f, -0.0f, listOf("مبنى 08", "827", "قاعة 827", "مكتب وقاعة 827", "Office / Room 827")),
        makeHall("828", "قاعة 828", "مكتب وقاعة 828", "Office / Room 828", 8, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_828", 14.1f, 29.8f, 4.4f, 14.28f, 6.1f, -30.58f, 1.0f, -0.0f, listOf("مبنى 08", "828", "قاعة 828", "مكتب وقاعة 828", "Office / Room 828")),
        makeHall("829", "قاعة 829", "مكتب وقاعة 829 (عند مدخل 08↔09)", "Office / Room 829", 8, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_829", 14.1f, 27.6f, 4.4f, 14.28f, 6.1f, -28.38f, 1.0f, -0.0f, listOf("مبنى 08", "829", "قاعة 829", "مكتب وقاعة 829 (عند مدخل 08↔09)", "Office / Room 829")),
        makeHall("830", "قاعة 830", "معمل معالجات ومتحكمات دقيقة (830)", "Microprocessor & Microcontroller Lab 830", 8, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_830", 23.7f, 31.2f, 4.4f, 23.5f, 6.1f, -32.05f, -1.0f, -0.0f, listOf("معالجات", "متحكمات", "Microprocessor", "Multisim", "MATLAB", "830", "قاعة 830", "معمل معالجات ومتحكمات دقيقة (830)")),
        makeHall("831", "قاعة 831", "معمل هندسة كهربائية (1) (831)", "Electric Engineering (1) Lab 831", 8, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_831", 23.7f, 34.8f, 4.4f, 23.5f, 6.1f, -35.65f, -1.0f, -0.0f, listOf("هندسة كهربائية", "Electric Engineering", "831", "قاعة 831", "معمل هندسة كهربائية (1) (831)", "Electric Engineering (1) Lab 831", "مبنى 08")),
        makeHall("832", "قاعة 832", "معمل هندسة كهربائية (2) (832)", "Electric Engineering (2) Lab 832", 8, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_832", 21.5f, 37.8f, 4.4f, 20.65f, 6.1f, -37.6f, -0.0f, 1.0f, listOf("هندسة كهربائية", "Electric Engineering", "832", "قاعة 832", "معمل هندسة كهربائية (2) (832)", "Electric Engineering (2) Lab 832", "مبنى 08")),
        makeHall("904", "قاعة 904", "معمل وقاعة 904", "Lab / Room 904", 9, 0, HallCategory.LABS, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_904", 23.0f, 7.6f, 0.0f, 22.82f, 1.7f, -6.75f, -1.0f, -0.0f, listOf("مبنى 09", "904", "قاعة 904", "معمل وقاعة 904", "Lab / Room 904")),
        makeHall("905", "قاعة 905", "معمل وقاعة 905", "Lab / Room 905", 9, 0, HallCategory.LABS, "الجناح الأيمن من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_905", 21.3f, 5.4f, 0.0f, 21.12f, 1.7f, -6.25f, -1.0f, -0.0f, listOf("مبنى 09", "905", "قاعة 905", "معمل وقاعة 905", "Lab / Room 905")),
        makeHall("921", "قاعة 921", "مكتب 921 (عند مخرج درج X 08↔09)", "Office 921", 9, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_921", 14.1f, 16.4f, 4.4f, 14.28f, 6.1f, -17.18f, 1.0f, -0.0f, listOf("مبنى 09", "921", "قاعة 921", "مكتب 921 (عند مخرج درج X 08↔09)", "Office 921")),
        makeHall("922", "قاعة 922", "مكتب 922", "Office 922", 9, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_922", 14.1f, 14.4f, 4.4f, 14.28f, 6.1f, -15.18f, 1.0f, -0.0f, listOf("مبنى 09", "922", "قاعة 922", "مكتب 922", "Office 922")),
        makeHall("923", "قاعة 923", "قاعة تدريبية (923)", "Classroom 923", 9, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_923", 21.5f, 15.8f, 4.4f, 20.65f, 6.1f, -15.6f, -0.0f, 1.0f, listOf("قاعة", "تدريبية", "923", "قاعة 923", "قاعة تدريبية (923)", "Classroom 923", "مبنى 09")),
        makeHall("924", "قاعة 924", "مكتب 924", "Office 924", 9, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_924", 14.1f, 10.0f, 4.4f, 14.28f, 6.1f, -10.78f, 1.0f, -0.0f, listOf("مبنى 09", "924", "قاعة 924", "مكتب 924", "Office 924")),
        makeHall("925", "قاعة 925", "مكتب 925", "Office 925", 9, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_925", 14.1f, 7.8f, 4.4f, 14.28f, 6.1f, -8.58f, 1.0f, -0.0f, listOf("مبنى 09", "925", "قاعة 925", "مكتب 925", "Office 925")),
        makeHall("926", "قاعة 926", "مكتب 926 (عند مدخل شرفة 09↔10)", "Office 926", 9, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_926", 14.1f, 5.6f, 4.4f, 14.28f, 6.1f, -6.38f, 1.0f, -0.0f, listOf("مبنى 09", "926", "قاعة 926", "مكتب 926 (عند مدخل شرفة 09↔10)", "Office 926")),
        makeHall("927", "قاعة 927", "قاعة تدريبية (927)", "Classroom 927", 9, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_927", 23.7f, 12.8f, 4.4f, 23.5f, 6.1f, -13.65f, -1.0f, -0.0f, listOf("قاعة", "تدريبية", "927", "قاعة 927", "قاعة تدريبية (927)", "Classroom 927", "مبنى 09")),
        makeHall("928", "قاعة 928", "رئيس قسم التقنية الإلكترونية (928)", "Head of Electronics Technology Dept 928", 9, 2, HallCategory.SERVICES, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_928", 23.7f, 9.2f, 4.4f, 23.5f, 6.1f, -10.05f, -1.0f, -0.0f, listOf("رئيس قسم", "إلكترونية", "Head", "928", "قاعة 928", "رئيس قسم التقنية الإلكترونية (928)", "Head of Electronics Technology Dept 928", "مبنى 09")),
        makeHall("MED", "العيادة الطبية", "العيادة الطبية (الواجهة الشمالية/الشرقية لمبنى 10)", "Medical Clinic", 10, 0, HallCategory.SERVICES, "الواجهة الشمالية/الشرقية الخارجية (فناء برج الاتصالات بين 09 و10)", "باب زجاجي بإطار ألمنيوم", "RM_MED", 21.0f, -4.15f, 0.0f, 21.9f, 1.7f, 3.93f, 0.0f, -1.0f, listOf("عيادة", "طبية", "إسعاف", "Medical", "Clinic", "MED", "العيادة الطبية", "العيادة الطبية (الواجهة الشمالية/الشرقية لمبنى 10)")),
        makeHall("CAR", "التنسيق الوظيفي", "التنسيق الوظيفي (الواجهة الداخلية لمبنى 10)", "Career Coordination", 10, 0, HallCategory.SERVICES, "الواجهة الداخلية المطلة على الساحة الوسطى", "باب زجاجي بإطار ألمنيوم", "RM_CAR", 10.65f, -14.15f, 0.0f, 10.43f, 1.7f, 13.3f, -1.0f, -0.0f, listOf("تنسيق وظيفي", "وظائف", "Career", "CAR", "التنسيق الوظيفي", "التنسيق الوظيفي (الواجهة الداخلية لمبنى 10)", "Career Coordination", "مبنى 10")),
        makeHall("FAB", "FAB LAB", "معمل التصنيع الرقمي (FAB LAB CTE Jeddah)", "FAB LAB CTE Jeddah", 10, 0, HallCategory.LABS, "الوصلة الوسطى بين مبنى 09 و10 (الباب الأزرق الزجاجي على الساحة)", "باب زجاجي بإطار أزرق مميز", "RM_FAB", 10.8f, 0.0f, 0.0f, 10.6f, 1.7f, -0.95f, -1.0f, -0.0f, listOf("FAB LAB", "تصنيع رقمي", "3D", "فاب لاب", "FAB", "معمل التصنيع الرقمي (FAB LAB CTE Jeddah)", "FAB LAB CTE Jeddah", "مبنى 10")),
        makeHall("1001", "قاعة 1001", "مكتب وقاعة 1001 (بهو مبنى 10)", "Office / Room 1001", 10, 0, HallCategory.CLASSROOMS, "الجناح الأيسر من الدور الأرضي", "باب خشبي منفرد", "RM_1001", 21.3f, -5.4f, 0.0f, 21.12f, 1.7f, 6.25f, -1.0f, -0.0f, listOf("مبنى 10", "1001", "قاعة 1001", "مكتب وقاعة 1001 (بهو مبنى 10)", "Office / Room 1001")),
        makeHall("1002", "قاعة 1002", "مكتب وقاعة 1002", "Office / Room 1002", 10, 0, HallCategory.CLASSROOMS, "يسار القاعة المركزية في البهو الأرضي", "باب خشبي منفرد", "RM_1002", 23.0f, -7.6f, 0.0f, 22.82f, 1.7f, 6.75f, -1.0f, -0.0f, listOf("مبنى 10", "1002", "قاعة 1002", "مكتب وقاعة 1002", "Office / Room 1002")),
        makeHall("1003", "قاعة 1003", "قاعة ومكتب 1003 (الباب الخشبي المزدوج - الجدار العنابي)", "Oak Double-Door Hall 1003", 10, 0, HallCategory.CLASSROOMS, "منتصف البهو مباشرة أمام المدخل (باب مزدوج)", "باب خشبي بلوطي مزدوج", "RM_1003", 23.0f, -11.0f, 0.0f, 22.82f, 1.7f, 9.85f, -1.0f, -0.0f, listOf("باب مزدوج", "عنابي", "مبنى 10", "1003", "قاعة 1003", "قاعة ومكتب 1003 (الباب الخشبي المزدوج - الجدار العنابي)", "Oak Double-Door Hall 1003")),
        makeHall("1004", "قاعة 1004", "مكتب 1004 (بجوار الاستقبال)", "Office 1004", 10, 0, HallCategory.SERVICES, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_1004", 23.0f, -14.4f, 0.0f, 22.82f, 1.7f, 15.25f, -1.0f, -0.0f, listOf("استقبال", "مبنى 10", "1004", "قاعة 1004", "مكتب 1004 (بجوار الاستقبال)", "Office 1004")),
        makeHall("1005", "قاعة 1005", "مكتب وقاعة 1005", "Office / Room 1005", 10, 0, HallCategory.CLASSROOMS, "الجناح الأيمن من الدور الأرضي", "باب خشبي منفرد", "RM_1005", 21.3f, -16.6f, 0.0f, 21.12f, 1.7f, 15.75f, -1.0f, -0.0f, listOf("مبنى 10", "1005", "قاعة 1005", "مكتب وقاعة 1005", "Office / Room 1005")),
        makeHall("1021", "قاعة 1021", "مكتب 1021 (عند مخرج شرفة 09↔10)", "Office 1021", 10, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_1021", 14.1f, -5.6f, 4.4f, 14.28f, 6.1f, 4.82f, 1.0f, -0.0f, listOf("مبنى 10", "1021", "قاعة 1021", "مكتب 1021 (عند مخرج شرفة 09↔10)", "Office 1021")),
        makeHall("1022", "قاعة 1022", "مكتب 1022", "Office 1022", 10, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_1022", 14.1f, -7.6f, 4.4f, 14.28f, 6.1f, 6.82f, 1.0f, -0.0f, listOf("مبنى 10", "1022", "قاعة 1022", "مكتب 1022", "Office 1022")),
        makeHall("1023", "قاعة 1023", "مكتب 1023", "Office 1023", 10, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_1023", 14.1f, -9.8f, 4.4f, 14.28f, 6.1f, 9.02f, 1.0f, -0.0f, listOf("مبنى 10", "1023", "قاعة 1023", "مكتب 1023", "Office 1023")),
        makeHall("1024", "قاعة 1024", "مكتب 1024", "Office 1024", 10, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_1024", 14.1f, -12.0f, 4.4f, 14.28f, 6.1f, 11.22f, 1.0f, -0.0f, listOf("مبنى 10", "1024", "قاعة 1024", "مكتب 1024", "Office 1024")),
        makeHall("1025", "قاعة 1025", "مكتب 1025 (عند مدخل درج X 10↔11)", "Office 1025", 10, 2, HallCategory.CLASSROOMS, "يسار الممر العلوي", "باب أبيض منفرد بنافذة رؤية", "RM_1025", 14.1f, -16.4f, 4.4f, 14.28f, 6.1f, 15.62f, 1.0f, -0.0f, listOf("مبنى 10", "1025", "قاعة 1025", "مكتب 1025 (عند مدخل درج X 10↔11)", "Office 1025")),
        makeHall("1027", "قاعة 1027", "قاعة ومعمل 1027", "Classroom / Lab 1027", 10, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_1027", 23.7f, -12.8f, 4.4f, 23.5f, 6.1f, 11.95f, -1.0f, -0.0f, listOf("مبنى 10", "1027", "قاعة 1027", "قاعة ومعمل 1027", "Classroom / Lab 1027")),
        makeHall("1028", "قاعة 1028", "معمل المشاريع (1028)", "Projects Lab 1028", 10, 2, HallCategory.LABS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_1028", 23.7f, -9.2f, 4.4f, 23.5f, 6.1f, 8.35f, -1.0f, -0.0f, listOf("مشاريع", "معمل", "1028", "قاعة 1028", "معمل المشاريع (1028)", "Projects Lab 1028", "مبنى 10")),
        makeHall("1029", "قاعة 1029", "قاعة ومعمل 1029", "Classroom / Lab 1029", 10, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_1029", 21.5f, -6.2f, 4.4f, 20.65f, 6.1f, 6.4f, -0.0f, 1.0f, listOf("مبنى 10", "1029", "قاعة 1029", "قاعة ومعمل 1029", "Classroom / Lab 1029")),
        makeHall("1101", "قاعة 1101", "قاعة تدريبية 1101", "Classroom 1101", 11, 0, HallCategory.CLASSROOMS, "الجناح الأيسر من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_1101", 21.3f, -27.4f, 0.0f, 21.12f, 1.7f, 28.25f, -1.0f, -0.0f, listOf("قاعة", "مبنى 11", "1101", "قاعة 1101", "قاعة تدريبية 1101", "Classroom 1101")),
        makeHall("1102", "قاعة 1102", "قاعة دراسية (1102)", "Classroom 1102", 11, 0, HallCategory.CLASSROOMS, "يسار القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_1102", 23.0f, -29.6f, 0.0f, 22.82f, 1.7f, 28.75f, -1.0f, -0.0f, listOf("قاعة دراسية", "Classroom", "1102", "قاعة 1102", "قاعة دراسية (1102)", "Classroom 1102", "مبنى 11")),
        makeHall("1104", "قاعة 1104", "قاعة تدريبية 1104", "Classroom 1104", 11, 0, HallCategory.CLASSROOMS, "يمين القاعة المركزية في البهو الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_1104", 23.0f, -36.4f, 0.0f, 22.82f, 1.7f, 37.25f, -1.0f, -0.0f, listOf("قاعة", "مبنى 11", "1104", "قاعة 1104", "قاعة تدريبية 1104", "Classroom 1104")),
        makeHall("1105", "قاعة 1105", "قاعة تدريبية 1105", "Classroom 1105", 11, 0, HallCategory.CLASSROOMS, "الجناح الأيمن من الدور الأرضي", "باب أبيض منفرد بنافذة رؤية", "RM_1105", 21.3f, -38.6f, 0.0f, 21.12f, 1.7f, 37.75f, -1.0f, -0.0f, listOf("قاعة", "مبنى 11", "1105", "قاعة 1105", "قاعة تدريبية 1105", "Classroom 1105")),
        makeHall("1127", "قاعة 1127", "قاعة 1127", "Classroom 1127", 11, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_1127", 23.7f, -34.8f, 4.4f, 23.5f, 6.1f, 33.95f, -1.0f, -0.0f, listOf("مبنى 11", "1127", "قاعة 1127", "Classroom 1127")),
        makeHall("1128", "قاعة 1128", "قاعة 1128", "Classroom 1128", 11, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_1128", 23.7f, -31.2f, 4.4f, 23.5f, 6.1f, 30.35f, -1.0f, -0.0f, listOf("مبنى 11", "1128", "قاعة 1128", "Classroom 1128")),
        makeHall("1129", "قاعة 1129", "قاعة تدريبية (1129)", "Classroom 1129", 11, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجهة الشمالية)", "باب أبيض منفرد بنافذة رؤية", "RM_1129", 21.5f, -28.2f, 4.4f, 20.65f, 6.1f, 28.4f, -0.0f, 1.0f, listOf("قاعة تدريبية", "Classroom", "1129", "قاعة 1129", "قاعة تدريبية (1129)", "Classroom 1129", "مبنى 11")),
        makeHall("REG", "القبول والتسجيل", "القبول والتسجيل (مبنى 12 - الأرضي)", "Admission & Registration", 12, 0, HallCategory.SERVICES, "مدخل القبول والتسجيل الرئيسي في مبنى 12 بجوار الرقم 12", "باب زجاجي بإطار ألمنيوم", "RM_REG", 10.65f, -58.15f, 0.0f, 10.43f, 1.7f, 57.3f, -1.0f, -0.0f, listOf("قبول", "تسجيل", "جداول", "بطاقة", "Registration", "REG", "القبول والتسجيل", "القبول والتسجيل (مبنى 12 - الأرضي)")),
        makeHall("COOP", "التدريب التعاوني", "التدريب التعاوني (مبنى 12 - الأرضي)", "Cooperative Training", 12, 0, HallCategory.SERVICES, "المدخل الزجاجي المزدوج الغائر لمبنى 12 على رواق الساحة الجنوبية", "باب زجاجي بإطار ألمنيوم", "RM_COOP", 10.65f, -51.85f, 0.0f, 10.43f, 1.7f, 53.0f, -1.0f, -0.0f, listOf("تدريب تعاوني", "تخرج", "Cooperative", "COOP", "التدريب التعاوني", "التدريب التعاوني (مبنى 12 - الأرضي)", "Cooperative Training", "مبنى 12")),
        makeHall("1223", "قاعة 1223", "قاعة ومكتب 1223", "Room 1223", 12, 2, HallCategory.CLASSROOMS, "البهو العلوي الوسطي (الجدار الغربي/الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_1223", 23.7f, -56.8f, 4.4f, 23.5f, 6.1f, 55.95f, -1.0f, -0.0f, listOf("حاسب", "مبنى 12", "1223", "قاعة 1223", "قاعة ومكتب 1223", "Room 1223")),
        makeHall("1224", "قاعة 1224", "قاعة ومكتب 1224 (رئاسة قسم تقنية الحاسب)", "Room / CS Dept 1224", 12, 2, HallCategory.SERVICES, "البهو العلوي الوسطي (الجدار الخارجي)", "باب أبيض منفرد بنافذة رؤية", "RM_1224", 23.7f, -53.2f, 4.4f, 23.5f, 6.1f, 52.35f, -1.0f, -0.0f, listOf("رئيس قسم", "حاسب", "1224", "قاعة 1224", "قاعة ومكتب 1224 (رئاسة قسم تقنية الحاسب)", "Room / CS Dept 1224", "مبنى 12")),
        makeHall("1229", "قاعة 1229", "معمل إدارة أنظمة الشبكات (1229 - الشرفة الجنوبية 01↔12)", "Network Systems Administration Lab 1229", 12, 2, HallCategory.LABS, "مباشرة على الشرفة العلوية الجنوبية الرابطة بين مبنى 12 ومبنى 01", "باب زجاجي بإطار ألمنيوم", "RM_1229", 2.5f, -61.35f, 4.4f, 3.35f, 6.1f, 61.15f, 0.0f, -1.0f, listOf("إدارة أنظمة الشبكات", "الشرفة الجنوبية", "1229", "Networks", "قاعة 1229", "معمل إدارة أنظمة الشبكات (1229 - الشرفة الجنوبية 01↔12)", "Network Systems Administration Lab 1229", "مبنى 12")),
        makeHall("A1", "الكافتيريا (A1)", "الكافتيريا المركزية (A1 - الساحة الجنوبية)", "Cafeteria (A1)", 13, 0, HallCategory.SERVICES, "الواجهة الزجاجية للكافتيريا (A1) وسط الساحة الجنوبية", "باب زجاجي بإطار ألمنيوم", "RM_A1", 3.2f, -26.72f, 0.0f, 4.15f, 1.7f, 26.92f, 0.0f, 1.0f, listOf("كافتيريا", "مطعم", "A1", "Cafeteria", "الكافتيريا (A1)", "الكافتيريا المركزية (A1 - الساحة الجنوبية)", "Cafeteria (A1)")),
        makeHall("CLUB", "نادي الموهبة", "نادي الموهبة والإبداع / الخيال (علوي الكافتيريا)", "Talent & Innovation Club", 13, 2, HallCategory.SERVICES, "الدور العلوي لجناح الكافتيريا (الجسر العلوي بين مبنى 02 و11)", "باب زجاجي بإطار ألمنيوم", "RM_CLUB", 0.0f, -26.5f, 4.4f, 1.05f, 6.1f, 26.7f, 0.0f, 1.0f, listOf("نادي", "موهبة", "إبداع", "خيال", "Club", "CLUB", "نادي الموهبة", "نادي الموهبة والإبداع / الخيال (علوي الكافتيريا)")),
        makeHall("KNOW", "قاعة المعرفة", "قاعة المعرفة (الساحة الوسطى بين 04 و09)", "Knowledge Hall", 15, 0, HallCategory.SERVICES, "الباب الزجاجي المزدوج لقاعة المعرفة وسط الساحة الشمالية", "باب زجاجي بإطار ألمنيوم", "RM_KNOW", 1.6f, 17.28f, 0.0f, 2.85f, 1.7f, -17.08f, 0.0f, 1.0f, listOf("قاعة المعرفة", "المعرفة", "Knowledge Hall", "KNOW", "قاعة المعرفة (الساحة الوسطى بين 04 و09)")),
        makeHall("COUN", "خدمات الإرشاد", "خدمات الإرشاد الطلابي (علوي قاعة المعرفة)", "Counseling Services", 15, 2, HallCategory.SERVICES, "الدور العلوي لجناح قاعة المعرفة (الجسر العلوي بين مبنى 04 و09)", "باب زجاجي بإطار ألمنيوم", "RM_COUN", 0.0f, 17.5f, 4.4f, 1.05f, 6.1f, -17.3f, 0.0f, 1.0f, listOf("إرشاد", "توجيه", "Counseling", "COUN", "خدمات الإرشاد", "خدمات الإرشاد الطلابي (علوي قاعة المعرفة)", "Counseling Services", "قاعة المعرفة")),
        makeHall("MOSQ", "المسجد", "المسجد الجامعي (الواجهة الشرقية)", "Campus Mosque", 8, 0, HallCategory.SERVICES, "المدخل الرئيسي للمسجد الجامعي شرق الممر الخارجي", "مدخل خارجي رئيسي", "RM_MOSQ", 38.5f, 22.0f, 0.0f, 38.25f, 1.7f, -23.15f, -1.0f, -0.0f, listOf("مسجد", "صلاة", "Mosque", "MOSQ", "المسجد", "المسجد الجامعي (الواجهة الشرقية)", "Campus Mosque", "مبنى 08"))
    )

    val defaultStartHall: CampusHall
        get() = rawHalls.first { it.rawNumber == "GATE_S" }

    val halls: List<CampusHall> by lazy {
        val start = defaultStartHall
        rawHalls.map { h ->
            h.copy(steps = CampusRouteGraph.buildHallToHallRoute(start, h, wheelchairOnly = false))
        }
    }

    fun findDefaultNodeId(buildingId: Int, floor: Int): String {
        if (buildingId == 1 && floor == 0) return "RM_GATE_S"
        return rawHalls.firstOrNull { it.buildingId == buildingId && it.floorNumber == floor }?.graphNodeId
            ?: rawHalls.firstOrNull { it.buildingId == buildingId }?.graphNodeId
            ?: "RM_GATE_S"
    }

    fun getNeighborDoorCodes(hall: CampusHall): List<String> {
        return rawHalls
            .filter { it.buildingId == hall.buildingId && it.floorNumber == hall.floorNumber && it.rawNumber != hall.rawNumber }
            .sortedBy { kotlin.math.hypot((it.worldX - hall.worldX).toDouble(), (it.worldY - hall.worldY).toDouble()) }
            .take(4)
            .map { if (it.rawNumber.all { ch -> ch.isDigit() }) it.rawNumber else it.code }
    }

    fun getWingRenderInfo(hall: CampusHall): WingRenderInfo {
        val sameWing = rawHalls
            .filter { it.buildingId == hall.buildingId && it.floorNumber == hall.floorNumber }
            .map { if (it.rawNumber.all { ch -> ch.isDigit() }) it.rawNumber else it.code }
        val mid = (sameWing.size + 1) / 2
        val bridges = when (hall.buildingId) {
            1 -> listOf("جسر سامسونج 01 ↔ 02", "الشرفة الجنوبية 01 ↔ 12")
            2 -> listOf("جسر سامسونج 01 ↔ 02", "شرفة الكافتيريا 02 ↔ 11", "جسر درج X 02 ↔ 03")
            3 -> listOf("جسر درج X 02 ↔ 03", "الممر العلوي المكشوف 03 ↔ 04")
            4 -> listOf("الممر العلوي المكشوف 03 ↔ 04", "جسر درج X 04 ↔ 05", "شرفة قاعة المعرفة 04 ↔ 09")
            5 -> listOf("جسر درج X 04 ↔ 05", "جسر المكاتب المغلق 05 ↔ 06")
            6 -> listOf("جسر المكاتب المغلق 05 ↔ 06", "الجسر الأحمر C2 06 ↔ 07")
            7 -> listOf("الجسر الأحمر C2 06 ↔ 07", "جسر المكاتب المغلق 07 ↔ 08")
            8 -> listOf("جسر المكاتب المغلق 07 ↔ 08", "جسر درج X 08 ↔ 09")
            9 -> listOf("جسر درج X 08 ↔ 09", "شرفة قاعة المعرفة 04 ↔ 09", "شرفة FAB LAB 09 ↔ 10")
            10 -> listOf("شرفة FAB LAB 09 ↔ 10", "جسر درج X 10 ↔ 11")
            11 -> listOf("جسر درج X 10 ↔ 11", "شرفة الكافتيريا 02 ↔ 11", "جسر 11 ↔ 12")
            12 -> listOf("جسر 11 ↔ 12", "الشرفة الجنوبية 01 ↔ 12 (معمل 1229)")
            13 -> listOf("شرفة الكافتيريا ونادي الموهبة 02 ↔ 11")
            14 -> listOf("الجسر الشمالي ذو البلاط الأحمر C2 (06 ↔ 07)")
            15 -> listOf("شرفة قاعة المعرفة وخدمات الإرشاد (04 ↔ 09)")
            else -> listOf("ممر ${hall.buildingName}")
        }
        val stair = when (hall.buildingId) {
            1, 12 -> "درج البرج الجنوبي ثلاثي المستويات (ساحة 01↔12)"
            2, 3 -> "درج X المزدوج الجنوبي الغربي (فناء 02↔03)"
            4, 5 -> "درج X المزدوج الشمالي الغربي (فناء 04↔05)"
            6, 7, 14 -> "درج البرج الشمالي الأبيض أمام المكتبة (06↔07)"
            8, 9 -> "درج X المزدوج الشمالي الشرقي (فناء 08↔09)"
            10, 11 -> "درج X المزدوج الجنوبي الشرقي (فناء 10↔11)"
            13 -> "درج جناح الكافتيريا الصاعد لنادي الموهبة"
            15 -> "درج جناح قاعة المعرفة الصاعد لخدمات الإرشاد"
            else -> "درج ومصعد المبنى"
        }
        return WingRenderInfo(
            buildingId = hall.buildingId,
            buildingLabel = hall.buildingName,
            floorLabel = hall.floorLabel,
            leftRooms = sameWing.take(mid),
            rightRooms = sameWing.drop(mid),
            connectedBridges = bridges,
            stairLandmark = stair
        )
    }

    val feasibilityMetrics: List<FeasibilityMetric> = listOf(
        FeasibilityMetric("transit_time", "تحسين زمن العبور", "تقليص وقت الوصول للقاعات والمعامل", "-65%", "تقليص زمن البحث والوصول عبر التوجيه المباشر من أي قاعة إلى أي قاعة.", 0.88f, NeonCyan),
        FeasibilityMetric("crowd_flow", "كفاءة تدفق الحشود", "توزيع ذكي عبر الجسور المغلقة والأدراج", "+78%", "توجيه المتدربين عبر أقصر مسار متاح بين الجسور الـ 15 والأدراج الـ 10.", 0.78f, NeonEmerald),
        FeasibilityMetric("accessibility", "مسارات ذوي الإعاقة", "تغطية شاملة بالمصاعد والممرات الأرضية", "100%", "تبديل فوري للمسار ليعتمد على المصاعد والمداخل المجهزة بالكامل.", 1.0f, TacticalGold),
        FeasibilityMetric("green_campus", "كفاءة التوأم الرقمي 3D", "مطابقة ميدانية 100% للمباني والغرف", "146 قاعة", "تغطية كاملة لـ 15 مبنىً وجناحاً و146 قاعة ومعملاً ومرفقاً موثّقاً.", 0.96f, OceanBlue)
    )

    val roadmapMilestones: List<RoadmapMilestone> = listOf(
        RoadmapMilestone("7.1", "التوجيه المباشر من أي قاعة لأي قاعة", "Per-Hall Dijkstra 3D Wayfinding", listOf("تحديد موقعك الحالي من بين 146 قاعة ومعمل وبوابة وتحديد الوجهة ثم بدء التوجيه الفوري.", "حساب أقصر مسار حقيقي بدون اختراق الجدران عبر الأدراج العشرة والجسور المغلقة."), "مُفعّل بالكامل", NeonCyan),
        RoadmapMilestone("7.2", "عرض نفس مجسم الحرم الحقيقي في التوجيه", "Unified Real-GLB Walkthrough", listOf("استخدام college_campus.glb الحقيقي بدون سقف مع فتحات أبواب فعلية.", "لوحات القاعات على مستوى العين 1.70م بجانب كل باب."), "مُحدّث بالكامل", NeonEmerald),
        RoadmapMilestone("7.3", "حساسات الدوران المدمجة والخريطة الحقيقية", "Rotation Vector & Real Dijkstra Mini-Map", listOf("دعم مستشعر TYPE_ROTATION_VECTOR وإعادة ضبط المحاور للوضع العمودي.", "خريطة مصغرة ترسم مسار Dijkstra الحقيقي وموقع المستخدم الحي."), "مُفعّل بالكامل", TacticalGold),
        RoadmapMilestone("7.4", "التوجيه الصوتي التكتيكي باللغة العربية", "Arabic Turn-by-Turn Voice Guidance", listOf("توجيه صوتي ناطق باللغة العربية ينبه بالمسافات والأدراج والجسور وأبواب القاعات.", "دعم فوري لوضع الكراسي المتحركة والمصاعد."), "مُدمج بالكامل", InnovationPurple)
    )
}
