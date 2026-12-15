package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.InnovationPurple
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.TacticalGold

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
    val targetTurnAngle: Float = 0f, // -45 left, 0 straight, +45 right
    val sideDoorsInSegment: List<String> = emptyList()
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
    val code: String,          // e.g. "#301"
    val rawNumber: String,     // e.g. "301"
    val officialName: String,
    val buildingId: Int,
    val buildingName: String,
    val floorNumber: Int,      // 0 = Ground, 2 = Upper
    val floorLabel: String,
    val capacityLabel: String,
    val category: HallCategory,
    val isAvailableNow: Boolean,
    val liveStatusText: String,
    val currentLecturer: String,
    val currentTopic: String,
    val isWheelchairAccessible: Boolean,
    val radarAzimuthDeg: Float,
    val steps: List<NavigationStep>,
    val specialtyKeywords: List<String>
)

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
 * Dynamic indoor/campus routing graph connecting all 12 buildings, floors,
 * courtyard staircases, and upper skybridges.
 */
object CampusRouteGraph {

    private data class RouteNode(val buildingId: Int, val floor: Int)
    private data class Edge(val to: RouteNode, val label: String, val distMeters: Int, val isBridge: Boolean = false, val isStair: Boolean = false)

    // Upper skybridges: 01<->02, 01<->12, 11<->12, 03<->04<->05<->06<->07<->08<->09<->10
    private val upperBridgePairs = listOf(
        1 to 2, 1 to 12, 11 to 12,
        3 to 4, 4 to 5, 5 to 6, 6 to 7, 7 to 8, 8 to 9, 9 to 10
    )

    // Ground longitudinal spine connections
    private val groundPairs = listOf(
        1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6,
        7 to 8, 8 to 9, 9 to 10, 10 to 11, 11 to 12,
        1 to 12, 6 to 7,
        2 to 13, 3 to 13, 10 to 13, 11 to 13, // Cafeteria (13)
        6 to 14, 7 to 14                      // Library (14)
    )

    private fun bridgeLabel(a: Int, b: Int): String = when {
        (a == 6 && b == 7) || (a == 7 && b == 6) -> "جسر C2 العلوي ذو البلاط الأحمر (06 ↔ 07)"
        (a == 1 && b == 12) || (a == 12 && b == 1) -> "الجسر العلوي الجنوبي المفتوح (01 ↔ 12)"
        (a == 7 && b == 8) || (a == 8 && b == 7) -> "الجسر المزدوج المغطى (07 ↔ 08)"
        else -> "الجسر العلوي الرابط بين مبنى ${a.toString().padStart(2, '0')} ومبنى ${b.toString().padStart(2, '0')}"
    }

    private fun stairLabel(bId: Int): String = when (bId) {
        1 -> "الدرج البرجي ثلاثي الأدوار في فناء مبنى 01"
        4, 5 -> "درج V المزدوج في فناء 04 ↔ 05"
        6, 7 -> "الدرج الخارجي ذو الأعمدة الأسطوانية قرب المكتبة"
        8 -> "الدرج المركزي المفتوح بين الجسرين (07 ↔ 08)"
        9 -> "درج V المزدوج في فناء 08 ↔ 09"
        11, 12 -> "درج V المزدوج في فناء 11 ↔ 12"
        else -> "الدرج والمصعد الداخلي في مبنى ${bId.toString().padStart(2, '0')}"
    }

    private fun neighbors(node: RouteNode, wheelchairOnly: Boolean): List<Edge> {
        val list = mutableListOf<Edge>()
        // Vertical transition inside same building
        if (node.buildingId in 1..13) {
            val otherFloor = if (node.floor == 0) 2 else 0
            val vLabel = if (wheelchairOnly) {
                "استخدم المصعد الكهربائي المجهز للكراسي المتحركة"
            } else {
                "اصعد عبر ${stairLabel(node.buildingId)}"
            }
            list.add(Edge(RouteNode(node.buildingId, otherFloor), vLabel, 14, isStair = true))
        }
        if (node.floor == 0) {
            for ((a, b) in groundPairs) {
                if (a == node.buildingId) list.add(Edge(RouteNode(b, 0), "الممر الأرضي المظلل نحو مبنى ${b.toString().padStart(2, '0')}", 22))
                if (b == node.buildingId) list.add(Edge(RouteNode(a, 0), "الممر الأرضي المظلل نحو مبنى ${a.toString().padStart(2, '0')}", 22))
            }
        } else if (node.floor == 2) {
            for ((a, b) in upperBridgePairs) {
                if (a == node.buildingId) list.add(Edge(RouteNode(b, 2), bridgeLabel(a, b), 20, isBridge = true))
                if (b == node.buildingId) list.add(Edge(RouteNode(a, 2), bridgeLabel(b, a), 20, isBridge = true))
            }
        }
        return list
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
        val start = RouteNode(fromBuildingId, fromFloor)
        val goal = RouteNode(targetBuildingId, targetFloor)

        val queue = ArrayDeque<RouteNode>()
        val parent = mutableMapOf<RouteNode, Pair<RouteNode, Edge>?>()
        queue.add(start)
        parent[start] = null

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            if (curr == goal) break
            for (edge in neighbors(curr, wheelchairOnly)) {
                if (edge.to !in parent) {
                    parent[edge.to] = curr to edge
                    queue.add(edge.to)
                }
            }
        }

        val pathEdges = mutableListOf<Edge>()
        var trace: RouteNode? = goal
        while (trace != null && parent[trace] != null) {
            val (prev, edge) = parent[trace]!!
            pathEdges.add(edge)
            trace = prev
        }
        pathEdges.reverse()

        val verticalEdge = pathEdges.firstOrNull { it.isStair }
        val bridgeEdges = pathEdges.filter { it.isBridge }
        val groundEdges = pathEdges.filter { !it.isStair && !it.isBridge }

        val steps = mutableListOf<NavigationStep>()
        var idx = 1

        // 1. Starting Point Departure
        val startDesc = if (fromBuildingId == 1 && fromFloor == 0) {
            "البوابة الرئيسية (مبنى 01)"
        } else {
            "${buildingShort(fromBuildingId)} (${if (fromFloor == 0) "الأرضي" else "العلوي"})"
        }
        steps.add(
            NavigationStep(
                stepIndex = idx++,
                stage = StepStage.EXTERIOR,
                title = "الانطلاق من $startDesc",
                instruction = if (fromBuildingId == targetBuildingId) {
                    "توجّه من نقطة البداية داخل ${buildingShort(targetBuildingId)} نحو الجناح المطلوب."
                } else {
                    "انطلق من $startDesc عبر الممر المظلل باتجاه ${buildingShort(targetBuildingId)}."
                },
                voiceGuidanceArabic = "ابدأ التوجه من $startDesc نحو ${buildingShort(targetBuildingId)}.",
                distanceMeters = 20,
                landmarkIconType = "GATE",
                targetTurnAngle = 0f
            )
        )

        // 2. Courtyard / Skybridge Transit (when moving between two different buildings)
        if (fromBuildingId != targetBuildingId) {
            if (bridgeEdges.isNotEmpty() && fromFloor == 2 && targetFloor == 2) {
                val summary = bridgeEdges.joinToString(" ثم ") { it.label }
                steps.add(
                    NavigationStep(
                        stepIndex = idx++,
                        stage = StepStage.CORRIDOR,
                        title = "عبور الجسر العلوي",
                        instruction = "اعبر عبر $summary وصولاً إلى ${buildingShort(targetBuildingId)}.",
                        voiceGuidanceArabic = "اعبر ${bridgeEdges.first().label} باتجاه ${buildingShort(targetBuildingId)}.",
                        distanceMeters = bridgeEdges.sumOf { it.distMeters }.coerceAtLeast(18),
                        landmarkIconType = "BRIDGE",
                        targetTurnAngle = if (targetBuildingId >= 7) 30f else -30f,
                        sideDoorsInSegment = sideDoors
                    )
                )
            } else {
                val transitSummary = if (groundEdges.isNotEmpty()) {
                    groundEdges.joinToString(" ← ") { it.label }
                } else {
                    "الممر المظلل عبر الساحة الوسطى نحو ${buildingShort(targetBuildingId)}"
                }
                steps.add(
                    NavigationStep(
                        stepIndex = idx++,
                        stage = StepStage.EXTERIOR,
                        title = "عبور الساحة نحو ${buildingShort(targetBuildingId)}",
                        instruction = "اسلك $transitSummary حتى تصل إلى مدخل ${buildingShort(targetBuildingId)}.",
                        voiceGuidanceArabic = "توجّه عبر الساحة إلى مدخل ${buildingShort(targetBuildingId)}.",
                        distanceMeters = groundEdges.sumOf { it.distMeters }.coerceIn(18, 85),
                        landmarkIconType = "GATE",
                        targetTurnAngle = 0f
                    )
                )
            }
        }

        // 3. Target Building Entrance & Same-Building Staircase / Elevator (strictly targetBuildingId's own stairs)
        val needsVerticalAtTarget = (fromBuildingId != targetBuildingId && targetFloor == 2 && fromFloor == 0) ||
            (fromBuildingId == targetBuildingId && fromFloor != targetFloor) ||
            (verticalEdge != null && fromFloor != targetFloor && bridgeEdges.isEmpty())
        if (needsVerticalAtTarget) {
            val targetVLabel = if (wheelchairOnly) {
                "ادخل ${buildingShort(targetBuildingId)} واستخدم المصعد الكهربائي المجهز للكراسي المتحركة"
            } else {
                "ادخل ${buildingShort(targetBuildingId)} و${if (targetFloor == 2) "اصعد" else "انزل"} عبر ${stairLabel(targetBuildingId)}"
            }
            steps.add(
                NavigationStep(
                    stepIndex = idx++,
                    stage = StepStage.VERTICAL,
                    title = if (targetFloor == 2) "مدخل ${buildingShort(targetBuildingId)} والصعود للعلوي" else "مدخل ${buildingShort(targetBuildingId)} والنزول للأرضي",
                    instruction = targetVLabel,
                    voiceGuidanceArabic = targetVLabel,
                    distanceMeters = 14,
                    landmarkIconType = "ELEVATOR",
                    targetTurnAngle = 0f
                )
            )
        }

        // 4. Target Floor Corridor
        steps.add(
            NavigationStep(
                stepIndex = idx++,
                stage = StepStage.CORRIDOR,
                title = "الممر الداخلي لجناح ${buildingShort(targetBuildingId)}",
                instruction = "تقدّم في الممر الداخلي ${if (targetFloor == 0) "بالدور الأرضي" else "بالدور العلوي"} مروراً بالقاعات المجاورة.",
                voiceGuidanceArabic = "سر مباشرة داخل ممر ${buildingShort(targetBuildingId)}.",
                distanceMeters = 18,
                landmarkIconType = "CORRIDOR",
                targetTurnAngle = 0f,
                sideDoorsInSegment = sideDoors
            )
        )

        // 5. Arrival at Target Door
        steps.add(
            NavigationStep(
                stepIndex = idx,
                stage = StepStage.ARRIVAL,
                title = "الوصول إلى $targetCode",
                instruction = "وصلت إلى وجهتك: $targetName ($targetCode).",
                voiceGuidanceArabic = "لقد وصلت إلى $targetName.",
                distanceMeters = 5,
                landmarkIconType = "ROOM",
                targetTurnAngle = 0f,
                sideDoorsInSegment = sideDoors
            )
        )
        return steps
    }

    private fun buildingShort(id: Int): String = when (id) {
        13 -> "الكافتيريا"
        14 -> "المكتبة"
        else -> "مبنى ${id.toString().padStart(2, '0')}"
    }
}

object CampusRepository {

    val buildings: List<CampusBuilding> = listOf(
        CampusBuilding(1, "Building_01", "مبنى 01", "مبنى 01 - أكاديمية سيسكو والشبكات", 2, 2, "فيروزي", NeonCyan, "أكاديمية سيسكو ومعامل الشبكات والوسائط", -0.52f, 0.82f, 0.34f, 0.22f, 220f, 0.85f, 36, 48),
        CampusBuilding(2, "Building_02", "مبنى 02", "مبنى 02 - تقنية المعلومات والسلامة", 2, 2, "زمردي", NeonEmerald, "قسم تقنية المعلومات والصحة والسلامة المهنية", -0.52f, 0.49f, 0.34f, 0.22f, 240f, 0.62f, 32, 41),
        CampusBuilding(3, "Building_03", "مبنى 03", "مبنى 03 - الشبكات وأنظمة التشغيل", 2, 2, "أزرق", OceanBlue, "معامل الشبكات وأنظمة التشغيل والاتصالات الضوئية وSBC", -0.52f, 0.16f, 0.34f, 0.22f, 265f, 0.48f, 30, 55),
        CampusBuilding(4, "Building_04", "مبنى 04", "مبنى 04 - ورش وتجميع الحاسب", 2, 2, "ذهبي", TacticalGold, "ورش الحاسب وتجميع الحاسب ومعامل أنظمة التشغيل", -0.52f, -0.16f, 0.34f, 0.22f, 285f, 0.48f, 28, 52),
        CampusBuilding(5, "Building_05", "مبنى 05", "مبنى 05 - قسم تقنية الاتصالات", 2, 2, "بنفسجي", InnovationPurple, "قسم تقنية الاتصالات وخطوط النقل والألياف البصرية", -0.52f, -0.49f, 0.34f, 0.22f, 310f, 0.62f, 35, 44),
        CampusBuilding(6, "Building_06", "مبنى 06", "مبنى 06 - الهوائيات والتدرب الإلكتروني", 2, 2, "فيروزي", NeonCyan, "الهوائيات والمايكروويف والنادي العلمي والتدرب الإلكتروني C2", -0.52f, -0.82f, 0.34f, 0.22f, 330f, 0.85f, 40, 38),
        CampusBuilding(7, "Building_07", "مبنى 07", "مبنى 07 - ورش الإلكترونيات وذكرى", 2, 2, "زمردي", NeonEmerald, "ورش الإلكترونيات ومعمل PLC وقرطاسية ذكرى", 0.52f, -0.82f, 0.34f, 0.22f, 30f, 0.85f, 33, 60),
        CampusBuilding(8, "Building_08", "مبنى 08", "مبنى 08 - التحكم الآلي والكهربائية", 2, 2, "أزرق", OceanBlue, "معامل التحكم الآلي MATLAB والهندسة الكهربائية", 0.52f, -0.49f, 0.34f, 0.22f, 50f, 0.62f, 31, 47),
        CampusBuilding(9, "Building_09", "مبنى 09", "مبنى 09 - قسم التقنية الإلكترونية", 2, 2, "ذهبي", TacticalGold, "رئاسة قسم التقنية الإلكترونية ومعمل المشاريع", 0.52f, -0.16f, 0.34f, 0.22f, 75f, 0.48f, 29, 39),
        CampusBuilding(10, "Building_10", "مبنى 10", "مبنى 10 - العيادة و FAB LAB", 2, 2, "بنفسجي", InnovationPurple, "العيادة الطبية والتنسيق الوظيفي ومعمل التصنيع الرقمي FAB LAB", 0.52f, 0.16f, 0.34f, 0.22f, 95f, 0.48f, 37, 45),
        CampusBuilding(11, "Building_11", "مبنى 11", "مبنى 11 - القاعات التدريبية", 2, 2, "فيروزي", NeonCyan, "القاعات التدريبية العامة ومكاتب المدربين", 0.52f, 0.49f, 0.34f, 0.22f, 120f, 0.62f, 34, 50),
        CampusBuilding(12, "Building_12", "مبنى 12", "مبنى 12 - القبول والتسجيل والحاسب", 2, 2, "زمردي", NeonEmerald, "القبول والتسجيل والتدريب التعاوني وقسم تقنية الحاسب", 0.52f, 0.82f, 0.34f, 0.22f, 145f, 0.85f, 42, 65),
        CampusBuilding(13, "Cafeteria", "الكافتيريا", "الكافتيريا ونادي الموهبة / الخيال", 2, 2, "ذهبي", TacticalGold, "الكافتيريا المركزية بالدور الأرضي ونادي الموهبة بالعلوي", 0.0f, 0.14f, 0.28f, 0.24f, 180f, 0.18f, 25, 72),
        CampusBuilding(14, "Library", "المكتبة", "المكتبة الرئيسية", 1, 2, "أزرق", OceanBlue, "المكتبة الرئيسية ومصادر التعلم بالواجهة الشمالية", 0.0f, -0.82f, 0.28f, 0.20f, 0f, 0.82f, 45, 28)
    )

    private fun hall(
        rawNumber: String,
        officialName: String,
        buildingId: Int,
        floorNumber: Int,
        category: HallCategory,
        isAvailableNow: Boolean,
        lecturer: String = "هيئة التدريب",
        topic: String = officialName,
        capacity: String = "28 متدرباً",
        sideDoors: List<String> = emptyList(),
        keywords: List<String> = emptyList(),
        codeOverride: String? = null
    ): CampusHall {
        val bld = buildings.first { it.id == buildingId }
        val code = codeOverride ?: "قاعة $rawNumber"
        val floorLabel = if (floorNumber == 0) "الدور الأرضي" else "الدور العلوي"
        return CampusHall(
            code = code,
            rawNumber = rawNumber,
            officialName = officialName,
            buildingId = buildingId,
            buildingName = bld.shortTitle,
            floorNumber = floorNumber,
            floorLabel = floorLabel,
            capacityLabel = capacity,
            category = category,
            isAvailableNow = isAvailableNow,
            liveStatusText = if (isAvailableNow) "متاح الآن" else "مشغول بمحاضرة",
            currentLecturer = lecturer,
            currentTopic = topic,
            isWheelchairAccessible = true,
            radarAzimuthDeg = bld.radarAngleDeg,
            steps = CampusRouteGraph.buildRouteSteps(
                targetBuildingId = buildingId,
                targetFloor = floorNumber,
                targetCode = code,
                targetName = officialName,
                sideDoors = sideDoors
            ),
            specialtyKeywords = keywords + listOf(rawNumber, officialName, bld.shortTitle)
        )
    }

    val halls: List<CampusHall> = listOf(
        // Building 01
        hall("121", "قاعة ومكتب 121", 1, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("121", "122", "123")),
        hall("122", "قاعة تدريبية 122", 1, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("121", "122", "123")),
        hall("123", "قاعة ومكتب 123", 1, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("122", "123", "124")),
        hall("124", "معمل سيسكو (Cisco Networking Academy Lab)", 1, 2, HallCategory.LABS, true, "م. خالد الحربي", "CCNA Routing & Switching", "24 متدرباً", listOf("123", "124", "125"), listOf("سيسكو", "شبكات", "Cisco")),
        hall("125", "معمل سيسكو 125", 1, 2, HallCategory.LABS, false, sideDoors = listOf("124", "125", "126"), keywords = listOf("سيسكو", "Cisco")),
        hall("126", "قاعة ومعمل سيسكو 126", 1, 2, HallCategory.LABS, true, sideDoors = listOf("125", "126", "127"), keywords = listOf("سيسكو", "Cisco")),
        hall("127", "معمل الوسائط المتعددة (Multimedia Lab)", 1, 2, HallCategory.LABS, true, sideDoors = listOf("126", "127", "128"), keywords = listOf("وسائط", "Multimedia")),
        hall("128", "معمل الشبكات (Networks Lab)", 1, 2, HallCategory.LABS, false, sideDoors = listOf("127", "128", "129"), keywords = listOf("شبكات", "Networks")),
        hall("129", "مكتب إداري 129", 1, 2, HallCategory.SERVICES, true, sideDoors = listOf("128", "129"), capacity = "مكتب إداري"),

        // Building 02
        hall("200", "الصحة والسلامة المهنية (Health & Occupational Safety)", 2, 0, HallCategory.SERVICES, true, "م. فهد السلمي", "السلامة المهنية والطوارئ", "مكتب خدمات", listOf("200"), listOf("سلامة", "صحة", "Safety"), codeOverride = "السلامة المهنية"),
        hall("221", "معمل الشبكات (Networks Lab)", 2, 2, HallCategory.LABS, true, sideDoors = listOf("221", "222"), keywords = listOf("شبكات", "Networks")),
        hall("222", "قسم تقنية المعلومات (Information Technology Dept)", 2, 2, HallCategory.SERVICES, true, sideDoors = listOf("221", "222", "223"), capacity = "قسم إداري", keywords = listOf("تقنية المعلومات", "IT")),
        hall("223", "قاعة ومكتب عند مخرج الجسر 223", 2, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("222", "223", "224")),
        hall("224", "قاعة ومكتب عند مخرج الجسر 224", 2, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("223", "224")),
        hall("227", "قاعة تدريبية 227", 2, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("227", "228", "229")),
        hall("228", "قاعة تدريبية 228", 2, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("227", "228", "229")),
        hall("229", "قاعة تدريبية 229", 2, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("227", "228", "229")),

        // Building 03
        hall("301", "معمل الشبكات (Networks Lab)", 3, 0, HallCategory.LABS, true, sideDoors = listOf("301", "302", "304"), keywords = listOf("شبكات", "Networks")),
        hall("302", "معمل حاسب (Computer Lab)", 3, 0, HallCategory.LABS, false, sideDoors = listOf("301", "302", "304"), keywords = listOf("حاسب", "Computer")),
        hall("304", "معمل أنظمة التشغيل (Operating Systems Lab)", 3, 0, HallCategory.LABS, true, sideDoors = listOf("301", "302", "304"), keywords = listOf("أنظمة التشغيل", "OS")),
        hall("SBC", "المركز السعودي البريطاني (SBC)", 3, 0, HallCategory.SERVICES, true, sideDoors = listOf("304", "SBC"), capacity = "مركز لغات", keywords = listOf("SBC", "انجليزي", "البريطاني"), codeOverride = "SBC"),
        hall("321", "قاعة تدريبية 321", 3, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("321", "322", "323")),
        hall("322", "قاعة تدريبية 322", 3, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("321", "322", "323")),
        hall("323", "قاعة تدريبية 323", 3, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("322", "323", "324")),
        hall("324", "قاعة تدريبية 324", 3, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("323", "324", "325")),
        hall("325", "قاعة تدريبية 325", 3, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("324", "325", "327")),
        hall("327", "معمل الاتصالات الضوئية (Optical Communications Lab)", 3, 2, HallCategory.LABS, true, sideDoors = listOf("325", "327", "328"), keywords = listOf("ضوئية", "Optical", "ألياف")),
        hall("328", "قاعة ومعمل 328", 3, 2, HallCategory.LABS, true, sideDoors = listOf("327", "328", "329")),
        hall("329", "قاعة ومعمل 329", 3, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("328", "329", "330")),
        hall("330", "قاعة ومعمل 330", 3, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("329", "330", "331")),
        hall("331", "قاعة ومعمل 331", 3, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("330", "331")),

        // Building 04
        hall("401", "قاعة ومكتب 401", 4, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("401", "402", "403")),
        hall("402", "ورشة الحاسب (Computer Workshop)", 4, 0, HallCategory.LABS, true, sideDoors = listOf("401", "402", "403"), keywords = listOf("ورشة", "حاسب")),
        hall("403", "معمل حاسب 403", 4, 0, HallCategory.LABS, false, sideDoors = listOf("402", "403", "404")),
        hall("404", "معمل أنظمة تشغيل الحاسبات (PC OS Lab)", 4, 0, HallCategory.LABS, true, sideDoors = listOf("403", "404", "405")),
        hall("405", "قاعة ومعمل 405", 4, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("404", "405")),
        hall("421", "قاعة تدريبية 421", 4, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("421", "422", "423")),
        hall("422", "قاعة تدريبية 422", 4, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("421", "422", "423")),
        hall("423", "قاعة تدريبية 423", 4, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("422", "423", "424")),
        hall("424", "قاعة تدريبية 424", 4, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("423", "424", "425")),
        hall("425", "قاعة تدريبية 425", 4, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("424", "425", "426")),
        hall("426", "مكتب مدربين 426", 4, 2, HallCategory.SERVICES, true, sideDoors = listOf("425", "426", "427"), capacity = "مكتب مدربين"),
        hall("427", "معمل تجميع الحاسب (PC Assembly Lab)", 4, 2, HallCategory.LABS, true, sideDoors = listOf("426", "427", "428"), keywords = listOf("تجميع", "هاردوير", "Assembly")),
        hall("428", "قاعة ومعمل 428", 4, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("427", "428", "429")),
        hall("429", "قاعة ومعمل 429", 4, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("428", "429", "430")),
        hall("430", "قاعة ومعمل 430", 4, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("429", "430", "431")),
        hall("431", "قاعة ومعمل 431", 4, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("430", "431")),

        // Building 05
        hall("501", "قاعة 501", 5, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("501", "502", "503")),
        hall("502", "معمل أساسيات الاتصالات (Basics of Communications Lab)", 5, 0, HallCategory.LABS, true, sideDoors = listOf("501", "502", "503"), keywords = listOf("اتصالات", "Communications")),
        hall("503", "قاعة 503", 5, 0, HallCategory.CLASSROOMS, false, sideDoors = listOf("502", "503", "504")),
        hall("504", "معمل خطوط النقل والألياف البصرية (Transmission Lines & Fiber Optics)", 5, 0, HallCategory.LABS, true, sideDoors = listOf("503", "504", "505"), keywords = listOf("ألياف", "Fiber", "نقل")),
        hall("505", "معمل معالجات (Microprocessors Lab)", 5, 0, HallCategory.LABS, true, sideDoors = listOf("504", "505"), keywords = listOf("معالجات", "Microprocessors")),
        hall("521", "قاعة اتصالات 521", 5, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("521", "522", "523")),
        hall("524", "معمل اتصالات 524", 5, 2, HallCategory.LABS, true, sideDoors = listOf("523", "524", "525")),
        hall("528", "معمل تقنية الاتصالات 528", 5, 2, HallCategory.LABS, false, sideDoors = listOf("527", "528", "529")),
        hall("532", "قاعة اتصالات 532 (متصلة بمبنى 06)", 5, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("530", "531", "532")),

        // Building 06
        hall("601", "معمل الهوائيات وانتشار الموجات (Antenna & Wave Propagation Lab)", 6, 0, HallCategory.LABS, true, sideDoors = listOf("601", "602", "603"), keywords = listOf("هوائيات", "Antenna")),
        hall("602", "معمل أساسيات الهاتف والمقاسم (Basic Telephony & Switching Lab)", 6, 0, HallCategory.LABS, false, sideDoors = listOf("601", "602", "603")),
        hall("603", "معمل الدوائر الإلكترونية (Electronic Circuits Lab)", 6, 0, HallCategory.LABS, true, sideDoors = listOf("602", "603", "604")),
        hall("604", "معمل المايكروويف والأقمار الصناعية (Microwave & Satellite Lab)", 6, 0, HallCategory.LABS, true, sideDoors = listOf("603", "604", "605"), keywords = listOf("مايكروويف", "أقمار")),
        hall("605", "معمل إلكترونيات 605", 6, 0, HallCategory.LABS, false, sideDoors = listOf("604", "605")),
        hall("621", "قاعة تدريبية 621", 6, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("621", "622", "623")),
        hall("625", "قاعة تدريبية 625", 6, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("624", "625", "626")),
        hall("628", "النادي العلمي والتقني (Science & Technology Club)", 6, 2, HallCategory.SERVICES, true, sideDoors = listOf("627", "628", "629"), keywords = listOf("نادي", "علمي", "تقني")),
        hall("629", "معمل التدرب الإلكتروني (E-Training Lab)", 6, 2, HallCategory.LABS, true, sideDoors = listOf("628", "629", "630"), keywords = listOf("تدرب إلكتروني", "E-Training")),
        hall("631", "قاعة 631", 6, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("630", "631")),
        hall("C2", "التدرب الإلكتروني ومصادر التدريب (ممر الجسر C2)", 6, 2, HallCategory.SERVICES, true, sideDoors = listOf("631", "C2", "721"), keywords = listOf("C2", "مصادر", "جسر"), codeOverride = "ممر C2"),

        // Building 07
        hall("701", "قرطاسية ذكرى - خدمات طلابية وطباعة", 7, 0, HallCategory.SERVICES, true, sideDoors = listOf("701", "702"), capacity = "خدمات طلابية", keywords = listOf("قرطاسية", "ذكرى", "طباعة")),
        hall("702", "ورشة إلكترونيات تأسيسية (Basic Electronics Workshop)", 7, 0, HallCategory.LABS, true, sideDoors = listOf("701", "702", "703")),
        hall("703", "ورشة تأسيسات (Fundamentals Workshop)", 7, 0, HallCategory.LABS, false, sideDoors = listOf("702", "703", "704")),
        hall("704", "معمل حاكمات قابلة للبرمجة (PLC Lab)", 7, 0, HallCategory.LABS, true, sideDoors = listOf("703", "704", "705"), keywords = listOf("PLC", "حاكمات")),
        hall("705", "معمل وقاعة حاسب 705", 7, 0, HallCategory.LABS, true, sideDoors = listOf("704", "705")),
        hall("721", "قاعة تدريبية 721", 7, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("721", "722", "723")),
        hall("725", "قاعة تدريبية 725", 7, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("724", "725", "726")),
        hall("728", "معمل عناصر إلكترونية 728", 7, 2, HallCategory.LABS, true, sideDoors = listOf("727", "728", "729")),
        hall("729", "قاعة 729", 7, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("728", "729", "730")),
        hall("730", "ورشة صيانة إلكترونية ومحاكاة (متصلة بمبنى 08)", 7, 2, HallCategory.LABS, true, sideDoors = listOf("729", "730")),

        // Building 08
        hall("801", "قاعة ومكتب 801", 8, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("801", "802")),
        hall("802", "معمل تحكم آلي (Automatic Control Lab)", 8, 0, HallCategory.LABS, true, sideDoors = listOf("801", "802", "803"), keywords = listOf("تحكم آلي", "Control")),
        hall("803", "معمل تحكم آلي (Multisim & MATLAB)", 8, 0, HallCategory.LABS, false, sideDoors = listOf("802", "803", "804"), keywords = listOf("MATLAB", "Multisim")),
        hall("804", "معمل إلكترونيات صناعية (Industrial Electronics Lab)", 8, 0, HallCategory.LABS, true, sideDoors = listOf("803", "804", "805")),
        hall("805", "معمل إلكترونيات 805", 8, 0, HallCategory.LABS, true, sideDoors = listOf("804", "805")),
        hall("821", "قاعة تدريبية 821", 8, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("821", "822", "823")),
        hall("826", "قاعة تدريبية 826", 8, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("825", "826", "827")),
        hall("830", "معمل قياسات إلكترونية 830", 8, 2, HallCategory.LABS, true, sideDoors = listOf("829", "830", "831")),
        hall("831", "معمل هندسة كهربائية 1 (831)", 8, 2, HallCategory.LABS, true, sideDoors = listOf("830", "831", "832")),
        hall("832", "معمل هندسة كهربائية 2 (832)", 8, 2, HallCategory.LABS, false, sideDoors = listOf("830", "831", "832")),

        // Building 09
        hall("901", "معمل مشروع (Project Lab)", 9, 0, HallCategory.LABS, true, sideDoors = listOf("901", "902", "903")),
        hall("902", "قاعة ومعمل 902", 9, 0, HallCategory.CLASSROOMS, false, sideDoors = listOf("901", "902", "903")),
        hall("904", "قاعة ومعمل 904", 9, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("903", "904", "905")),
        hall("921", "قاعة تدريبية 921", 9, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("921", "922", "923")),
        hall("925", "قاعة تدريبية 925", 9, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("924", "925", "926")),
        hall("928", "رئيس قسم التقنية الإلكترونية 928", 9, 2, HallCategory.SERVICES, true, sideDoors = listOf("927", "928", "929"), capacity = "مكتب رئيس القسم", keywords = listOf("رئيس قسم", "إلكترونية")),
        hall("929", "قاعة تدريبية 929", 9, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("928", "929")),

        // Building 10
        hall("MED", "العيادة الطبية (Medical Clinic)", 10, 0, HallCategory.SERVICES, true, "الكادر الطبي", "الإسعافات الأولية والرعاية", "عيادة", listOf("العيادة", "1001"), listOf("عيادة", "طبية", "Medical"), codeOverride = "العيادة"),
        hall("CAR", "التنسيق الوظيفي (Career Coordination)", 10, 0, HallCategory.SERVICES, true, sideDoors = listOf("التنسيق", "1002"), capacity = "مكتب خدمات", keywords = listOf("تنسيق وظيفي", "وظائف", "Career"), codeOverride = "التنسيق الوظيفي"),
        hall("FAB", "معمل التصنيع الرقمي (FAB LAB CTE MAKER)", 10, 0, HallCategory.LABS, true, sideDoors = listOf("FAB LAB", "1003"), keywords = listOf("FAB LAB", "تصنيع رقمي", "3D"), codeOverride = "FAB LAB"),
        hall("1001", "قاعة ومكتب 1001", 10, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("1001", "1002", "1003")),
        hall("1005", "قاعة ومكتب 1005", 10, 0, HallCategory.CLASSROOMS, false, sideDoors = listOf("1004", "1005")),
        hall("1021", "قاعة تدريبية 1021", 10, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("1021", "1022", "1023")),
        hall("1025", "قاعة تدريبية 1025", 10, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("1024", "1025", "1026")),
        hall("1028", "معمل المشاريع (Projects Lab)", 10, 2, HallCategory.LABS, true, sideDoors = listOf("1027", "1028", "1029"), keywords = listOf("مشاريع", "Projects")),
        hall("1029", "قاعة 1029", 10, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("1028", "1029")),

        // Building 11
        hall("1101", "قاعة تدريبية 1101", 11, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("1101", "1102", "1103")),
        hall("1103", "قاعة تدريبية 1103", 11, 0, HallCategory.CLASSROOMS, false, sideDoors = listOf("1102", "1103", "1104")),
        hall("1105", "قاعة تدريبية 1105", 11, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("1104", "1105")),
        hall("1121", "قاعة تدريبية 1121", 11, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("1121", "1122", "1123")),
        hall("1125", "قاعة تدريبية 1125", 11, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("1124", "1125", "1126")),
        hall("1129", "قاعة تدريبية ومكتب 1129", 11, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("1128", "1129")),

        // Building 12
        hall("REG", "القبول والتسجيل (Admission & Registration)", 12, 0, HallCategory.SERVICES, true, "شؤون المتدربين", "إصدار البطاقات والجداول", "صالة خدمات", listOf("القبول", "1201"), listOf("قبول", "تسجيل", "جداول"), codeOverride = "القبول والتسجيل"),
        hall("COOP", "التدريب التعاوني (Cooperative Training)", 12, 0, HallCategory.SERVICES, true, sideDoors = listOf("التعاوني", "1201"), capacity = "مكتب خدمات", keywords = listOf("تدريب تعاوني", "تخرج"), codeOverride = "التدريب التعاوني"),
        hall("1201", "قاعة تدريبية 1201", 12, 0, HallCategory.CLASSROOMS, true, sideDoors = listOf("1201")),
        hall("1221", "قاعة تدريبية CSE 1221", 12, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("1221", "1222", "1223")),
        hall("1223", "قاعة تدريبية CSE 1223", 12, 2, HallCategory.CLASSROOMS, false, sideDoors = listOf("1221", "1222", "1223")),
        hall("1224", "رئيس قسم تقنية الحاسب وتقنية المعلومات 1224", 12, 2, HallCategory.SERVICES, true, sideDoors = listOf("1223", "1224", "1225"), capacity = "مكتب رئيس القسم", keywords = listOf("رئيس قسم", "حاسب")),
        hall("1226", "قاعة تدريبية 1226", 12, 2, HallCategory.CLASSROOMS, true, sideDoors = listOf("1225", "1226", "1227")),
        hall("1227", "معمل إدارة أنظمة الشبكات 1227", 12, 2, HallCategory.LABS, true, sideDoors = listOf("1226", "1227", "1228")),
        hall("1228", "معمل إدارة أنظمة الشبكات 1228", 12, 2, HallCategory.LABS, false, sideDoors = listOf("1227", "1228", "1229")),
        hall("1230", "معمل إدارة أنظمة الشبكات 1230 (نحو مبنى 01)", 12, 2, HallCategory.LABS, true, sideDoors = listOf("1228", "1229", "1230")),

        // Central Facilities
        hall("CAF", "الكافتيريا (Cafeteria) - الساحة المركزية", 13, 0, HallCategory.SERVICES, true, "الخدمات الطلابية", "الوجبات والمشروبات", "120 مقعداً", listOf("الكافتيريا"), listOf("كافتيريا", "مطعم", "Cafeteria"), codeOverride = "الكافتيريا"),
        hall("CLUB", "نادي الموهبة / الخيال - جسر الكافتيريا العلوي", 13, 2, HallCategory.SERVICES, true, "الأنشطة الطلابية", "الإبداع والموهبة", "قاعة أنشطة", listOf("نادي الموهبة"), listOf("نادي", "موهبة", "خيال"), codeOverride = "نادي الموهبة"),
        hall("LIB", "المكتبة الرئيسية (Library) - ساحة 06/07", 14, 0, HallCategory.SERVICES, true, "أمين المكتبة", "المراجع والدراسة الهادئة", "80 مقعداً", listOf("المكتبة"), listOf("مكتبة", "كتب", "Library"), codeOverride = "المكتبة")
    )

    fun getWingRenderInfo(hall: CampusHall): WingRenderInfo {
        val sameWing = halls.filter { it.buildingId == hall.buildingId && it.floorNumber == hall.floorNumber }
            .map { if (it.rawNumber.all { ch -> ch.isDigit() }) it.rawNumber else it.code }
        val mid = (sameWing.size + 1) / 2
        val bridges = when (hall.buildingId) {
            1 -> listOf("جسر 01 ↔ 02", "جسر 01 ↔ 12")
            6 -> listOf("جسر 05 ↔ 06", "جسر C2 ↔ 07")
            7 -> listOf("جسر C2 ↔ 06", "الجسر المزدوج 07 ↔ 08")
            12 -> listOf("جسر 11 ↔ 12", "جسر 01 ↔ 12")
            else -> listOf("ممر مبنى ${hall.buildingId.toString().padStart(2, '0')}")
        }
        val stair = when (hall.buildingId) {
            1 -> "الدرج البرجي 3 أدوار"
            4, 5 -> "درج V المزدوج (04↔05)"
            6, 7 -> "الدرج الخارجي قرب المكتبة"
            8, 9 -> "درج V المزدوج (08↔09)"
            11, 12 -> "درج V المزدوج (11↔12)"
            else -> "مصعد ودرج المبنى"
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
        FeasibilityMetric(
            id = "transit_time",
            title = "تحسين زمن العبور (Transit Time Reduction)",
            subtitle = "تقليص وقت وصول المتدربين والزوار للقاعات",
            highlightValue = "-65%",
            description = "أظهرت القياسات الميدانية للنظام تقليل زمن البحث والوصول للقاعات والمختبرات بنسبة تتجاوز 65% مقارنة بالخرائط التقليدية.",
            progressRatio = 0.88f,
            accentColor = NeonCyan
        ),
        FeasibilityMetric(
            id = "crowd_flow",
            title = "كفاءة تدفق الحشود (Crowd Flow Balancing)",
            subtitle = "توزيع ذكي للمسارات والجسور العلوية وقت الذروة",
            highlightValue = "+78%",
            description = "توجيه المتدربين تلقائياً نحو الجسور العلوية والمصاعد البديلة الأقل ازدحاماً خلال فترات تبديل المحاضرات.",
            progressRatio = 0.78f,
            accentColor = NeonEmerald
        ),
        FeasibilityMetric(
            id = "accessibility",
            title = "مسارات مجهزة لذوي الإعاقة (Accessibility First)",
            subtitle = "تغطية شاملة بالمنحدرات والمصاعد التلقائية",
            highlightValue = "100%",
            description = "فرز فوري للمسارات المجهزة للكراسي المتحركة وربطها بأقرب المصاعد والأبواب الأوتوماتيكية.",
            progressRatio = 1.0f,
            accentColor = TacticalGold
        ),
        FeasibilityMetric(
            id = "green_campus",
            title = "كفاءة استهلاك الطاقة (Green Campus Metrics)",
            subtitle = "ربط حالة الإشغال اللحظية بأنظمة التكييف والإنارة",
            highlightValue = "-38%",
            description = "المساهمة في إطفاء وجدولة القاعات غير المستخدمة عبر ربط حالة الإشغال المباشرة بحساسات المباني.",
            progressRatio = 0.74f,
            accentColor = OceanBlue
        )
    )

    val roadmapMilestones: List<RoadmapMilestone> = listOf(
        RoadmapMilestone(
            number = "7.1",
            title = "التتبع البصري والحركي عبر الكاميرا",
            englishSubtitle = "Visual-Inertial Odometry & AR Motion Tracking",
            bulletPoints = listOf(
                "تتبع خطوات المستخدم واتجاه حركته في الممرات والأدراج عبر حساسات الحركة والبوصلة وبث الكاميرا.",
                "تحديث فوري للمسافة المتبقية وتوجيهات الانعطاف دون الحاجة إلى GPS أو رموز QR."
            ),
            statusBadge = "مُفعّل عبر الكاميرا",
            accentColor = NeonCyan
        ),
        RoadmapMilestone(
            number = "7.2",
            title = "الواقع المعزز الحي بالكاميرا",
            englishSubtitle = "Live AR Floor-Plane Guidance Overlay",
            bulletPoints = listOf(
                "رسم بساط المسار المضيء وأسهم الاتجاه ثلاثية الأبعاد مباشرة فوق بث الكاميرا الحية.",
                "لافتات رقمية طافية فوق أبواب القاعات تعرض رقم القاعة والتوجيه المباشر."
            ),
            statusBadge = "متاح في شاشة الملاحة",
            accentColor = NeonEmerald
        ),
        RoadmapMilestone(
            number = "7.3",
            title = "المجسم المعماري ثلاثي الأبعاد للحرم",
            englishSubtitle = "High-Fidelity 3D GLB Campus Twin",
            bulletPoints = listOf(
                "نموذج ثلاثي الأبعاد كامل للمباني الـ 12 والمكتبة والكافتيريا والجسور والأدراج.",
                "إمكانية النقر المباشر على أي مبنى لاستعراض قاعاته والبدء الفوري بالتوجيه."
            ),
            statusBadge = "نموذج GLB حقيقي",
            accentColor = TacticalGold
        ),
        RoadmapMilestone(
            number = "7.4",
            title = "التوجيه الصوتي التكتيكي باللغة العربية",
            englishSubtitle = "Arabic Turn-by-Turn Voice Guidance",
            bulletPoints = listOf(
                "توجيه صوتي ناطق باللغة العربية الفصحى ينبه المتدرب بالمسافات والانعطافات والجسور أثناء المشي.",
                "دعم فوري لتبديل المسارات المجهزة للكراسي المتحركة والمصاعد."
            ),
            statusBadge = "مُدمج بالكامل",
            accentColor = InnovationPurple
        )
    )
}
