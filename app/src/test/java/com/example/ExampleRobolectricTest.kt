package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.CampusRepository
import com.example.model.CampusRouteGraph
import com.example.model.StepStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `verify app name and verified 15-building 146-room campus data`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("وجهني - الملاحة التكتيكية", appName)
        assertEquals(15, CampusRepository.buildings.size)
        assertEquals(146, CampusRepository.halls.size)

        // Key verified halls & facilities from all 62 photos + 55 videos
        val expectedRaw = listOf(
            "GATE_S", "124", "127", "200", "222", "301", "304", "SBC",
            "402", "404", "405", "503", "504", "601", "604", "628", "631",
            "C1", "C2", "701", "703", "728", "730", "803", "830", "831",
            "928", "MED", "CAR", "FAB", "1003", "1102", "REG", "COOP", "1229",
            "A1", "CLUB", "KNOW", "COUN", "MOSQ"
        )
        for (raw in expectedRaw) {
            assertTrue("Missing verified hall: $raw", CampusRepository.halls.any { it.rawNumber == raw && it.steps.isNotEmpty() })
        }
    }

    @Test
    fun `verify per-hall Dijkstra routing across all 146 halls normal and wheelchair`() {
        val hall301 = CampusRepository.halls.first { it.rawNumber == "301" }
        val hall730 = CampusRepository.halls.first { it.rawNumber == "730" }
        val hall1229 = CampusRepository.halls.first { it.rawNumber == "1229" }
        val hallMed = CampusRepository.halls.first { it.rawNumber == "MED" }
        val hallC2 = CampusRepository.halls.first { it.rawNumber == "C2" }

        // Ground (B03) -> Upper (B07) normal route
        val route1 = CampusRouteGraph.buildHallToHallRoute(hall301, hall730, wheelchairOnly = false)
        assertTrue(route1.size >= 3)
        assertEquals(StepStage.ARRIVAL, route1.last().stage)
        assertTrue(route1.any { it.stage == StepStage.VERTICAL })

        // Wheelchair route uses elevator, never stairs
        val routeWc = CampusRouteGraph.buildHallToHallRoute(hallMed, hallC2, wheelchairOnly = true)
        assertTrue(routeWc.size >= 3)
        assertTrue(routeWc.any { it.instruction.contains("المصعد") })
        assertTrue(routeWc.none { it.instruction.contains("اصعد عبر درج") })

        // Every single hall is reachable from 1229 (Upper South Gallery) and has valid eye-level 1.70m label anchors
        for (dest in CampusRepository.halls) {
            val expectedLabelY = if (dest.floorNumber == 0) 1.70f else 6.10f
            assertEquals("Bad label height for ${dest.rawNumber}", expectedLabelY, dest.labelFilamentY, 0.02f)
            val steps = CampusRouteGraph.buildHallToHallRoute(hall1229, dest, wheelchairOnly = false)
            assertTrue("No route from 1229 to ${dest.rawNumber}", steps.isNotEmpty())
            assertEquals(StepStage.ARRIVAL, steps.last().stage)
            if (dest.rawNumber != "1229") {
                val poly = CampusRouteGraph.buildFullRoutePolyline(hall1229, dest, wheelchairOnly = false)
                assertTrue("Empty 3D polyline for 1229 -> ${dest.rawNumber}", poly.size >= 2)
            }
        }
    }
}
