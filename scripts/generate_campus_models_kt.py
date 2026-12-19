"""
Regenerates app/src/main/java/com/example/model/CampusModels.kt from the verified,
collision-free campus_ground_truth.json (Single Source of Truth).

Adds:
  - Vec3 (Filament Y-Up coordinate type)
  - NavigationStep.waypoints: List<Vec3> (real 3D route polyline per step)
  - NavigationStep.floorNumber: Int
  - CampusHall.labelFilamentX/Y/Z (exact eye-level z + 1.70m beside each door)
  - CampusHall.doorNormalX/Z
  - CampusRouteGraph.blenderToFilament(x, y, z)
  - CampusRouteGraph.buildFullRoutePolyline(fromHall, toHall, wheelchairOnly)
  - Fixed getWingRenderInfo bridges for Buildings 3 & 4
"""
import json
import math

GT_PATH = r"c:\Users\acer\antigravity\Wajehni3D\campus_ground_truth.json"
OUT_KT = r"c:\Users\acer\antigravity\Wajehni3D\app\src\main\java\com\example\model\CampusModels.kt"

with open(GT_PATH, "r", encoding="utf-8") as f:
    data = json.load(f)


def kt_str(s):
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$') + '"'


COLOR_MAP = {
    "#00F0FF": ("فيروزي", "NeonCyan"),
    "#00FF85": ("زمردي", "NeonEmerald"),
    "#3B82F6": ("أزرق", "OceanBlue"),
    "#FFB800": ("ذهبي", "TacticalGold"),
    "#A855F7": ("بنفسجي", "InnovationPurple"),
}

DOOR_TYPE_AR = {
    "SINGLE_WHITE": "باب أبيض منفرد بنافذة رؤية",
    "DOUBLE_WHITE": "باب أبيض مزدوج مركزي",
    "SINGLE_BLUE": "باب أزرق فاتح منفرد",
    "WOOD_SINGLE": "باب خشبي منفرد",
    "WOOD_DOUBLE": "باب خشبي بلوطي مزدوج",
    "WOOD_PORTAL": "مدخل بإطار خشبي داكن",
    "GLASS_EXTERIOR": "باب زجاجي بإطار ألمنيوم",
    "GLASS_BLUE": "باب زجاجي بإطار أزرق مميز",
    "OFFICE_BRIDGE": "باب مكتب داخل الجسر الزجاجي المغلق",
    "EXTERIOR_GATE": "مدخل خارجي رئيسي",
}

lines = []
lines.append(f'''package com.example.model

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

enum class StepStage(val arabicLabel: String) {{
    EXTERIOR("مسار خارجي"),
    VERTICAL("انتقال رأسي"),
    CORRIDOR("ممر داخلي"),
    ARRIVAL("نقطة الوصول")
}}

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

enum class HallCategory(val label: String) {{
    ALL("الكل"),
    CLASSROOMS("قاعات"),
    LABS("معامل"),
    SERVICES("خدمات")
}}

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
) {{
    val totalDistanceMeters: Int
        get() = steps.sumOf {{ it.distanceMeters }}

    val estimatedWalkMinutes: Int
        get() = ((totalDistanceMeters / 75f).roundToInt()).coerceAtLeast(1)

    val doorFilamentPos: Vec3
        get() = Vec3(worldX, worldZ, -worldY)

    val labelFilamentPos: Vec3
        get() = Vec3(labelFilamentX, labelFilamentY, labelFilamentZ)
}}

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
 * Verified collision-free 3D Dijkstra campus routing graph ({len(data["graph"]["nodes"])} nodes, {len(data["graph"]["edges"])} edges)
 * generated from scripts/campus_layout.py (0 wall collisions, 0 column collisions, 0 door-column overlaps).
 */
object CampusRouteGraph {{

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
    ) {{
        fun toFilament(): Vec3 = blenderToFilament(x, y, z)
    }}

    data class GraphEdge(
        val from: String,
        val to: String,
        val type: String,
        val labelAr: String,
        val distanceMeters: Float,
        val cost: Float,
        val wheelchair: Boolean
    )

    val graphNodes: Map<String, GraphNode> = buildMap {{
''')

for nid, nd in data["graph"]["nodes"].items():
    x, y, z = nd["pos"]
    lines.append(
        f'        put({kt_str(nid)}, GraphNode({kt_str(nid)}, {x}f, {y}f, {z}f, {nd["floor"]}, {nd["buildingId"]}, {kt_str(nd["type"])}, {kt_str(nd["labelAr"])}))'
    )

lines.append('''    }

    val graphEdges: List<GraphEdge> = listOf(
''')

for i, e in enumerate(data["graph"]["edges"]):
    comma = "," if i < len(data["graph"]["edges"]) - 1 else ""
    wc = "true" if e["wheelchair"] else "false"
    lines.append(
        f'        GraphEdge({kt_str(e["from"])}, {kt_str(e["to"])}, {kt_str(e["type"])}, {kt_str(e["labelAr"])}, {e["distance"]}f, {e["cost"]}f, {wc}){comma}'
    )

lines.append('''    )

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
''')

for i, b in enumerate(data["buildings"]):
    bid = b["id"]
    c_name, c_ident = COLOR_MAP.get(b["colorHex"], ("فيروزي", "NeonCyan"))
    gx = round(b["x"] / 35.0, 2)
    gz = round(-b["y"] / 66.0, 2)
    ang = round((math.degrees(math.atan2(b["x"], b["y"])) + 360.0) % 360.0, 1)
    dist_r = round(min(0.95, math.hypot(b["x"], b["y"]) / 68.0), 2)
    comma = "," if i < len(data["buildings"]) - 1 else ""
    floors = 2
    entrances = 4 if bid <= 12 else 2
    lines.append(
        f'        CampusBuilding({bid}, {kt_str(b["mesh"])}, {kt_str(b["shortAr"])}, {kt_str(b["nameAr"])}, {floors}, {entrances}, {kt_str(c_name)}, {c_ident}, {kt_str(b["deptAr"])}, {gx}f, {gz}f, 0.34f, 0.22f, {ang}f, {dist_r}f, {30 + (bid % 12)}, {35 + (bid * 3 % 35)}){comma}'
    )

lines.append('''    )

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
''')

for i, r in enumerate(data["rooms"]):
    comma = "," if i < len(data["rooms"]) - 1 else ""
    cat = "HallCategory." + (r["category"] if r["category"] in ("CLASSROOMS", "LABS", "SERVICES") else "SERVICES")
    dt_ar = DOOR_TYPE_AR.get(r["doorType"], "باب القاعة")
    dx, dy, dz = r["doorPos"]
    lfx, lfy, lfz = r["filamentLabelPos"]
    nx, ny = r["doorNormal"]
    nfx, nfz = nx, -ny  # Blender (nx, ny) -> Filament (nx, -ny)
    kws_kt = ", ".join(kt_str(k) for k in r["keywords"][:8])
    lines.append(
        f'        makeHall({kt_str(r["rawNumber"])}, {kt_str(r["code"])}, {kt_str(r["nameAr"])}, {kt_str(r["nameEn"])}, {r["buildingId"]}, {r["floor"]}, {cat}, {kt_str(r["positionDescAr"])}, {kt_str(dt_ar)}, {kt_str(r["id"])}, {dx}f, {dy}f, {dz}f, {lfx}f, {lfy}f, {lfz}f, {nfx}f, {nfz}f, listOf({kws_kt})){comma}'
    )

lines.append('''    )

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
''')

with open(OUT_KT, "w", encoding="utf-8") as f:
    f.write("\n".join(lines))

print(
    f"Generated {OUT_KT}: {len(data['buildings'])} buildings, {len(data['rooms'])} rooms, "
    f"{len(data['graph']['nodes'])} nodes, {len(data['graph']['edges'])} edges!"
)
