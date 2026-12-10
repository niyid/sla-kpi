package com.vasworks.slakpi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeoTest {
    @Test fun distance_lagos_to_abuja_is_about_530km() {
        val d = Geo.distanceMeters(6.5244, 3.3792, 9.0765, 7.3986) / 1000
        assertTrue(d in 520.0..545.0, "got $d")
    }

    @Test fun distance_is_zero_for_same_point_and_symmetric() {
        assertEquals(0.0, Geo.distanceMeters(6.2, 6.7, 6.2, 6.7), 1e-6)
        assertEquals(Geo.distanceMeters(1.0, 2.0, 3.0, 4.0), Geo.distanceMeters(3.0, 4.0, 1.0, 2.0), 1e-6)
    }

    @Test fun distance_across_antimeridian_is_short() {
        assertTrue(Geo.distanceMeters(0.0, 179.9999, 0.0, -179.9999) < 50)
    }

    @Test fun coordinate_validation() {
        assertTrue(Geo.isValid(6.2, 6.7))
        assertFalse(Geo.isValid(91.0, 0.0)); assertFalse(Geo.isValid(0.0, 181.0))
        assertFalse(Geo.isValid(null, 1.0)); assertFalse(Geo.isValid(Double.NaN, 1.0))
    }

    @Test fun bounding_box_contains_points_inside_radius() {
        val b = Geo.boundingBox(6.1985, 6.7337, 200.0)
        val p = Pair(6.1990, 6.7340) // ~60 m away
        assertTrue(p.first in b.minLat..b.maxLat && p.second in b.minLon..b.maxLon)
        assertFalse(b.wraps)
    }

    @Test fun bounding_box_flags_antimeridian_wrap_and_clamps_poles() {
        assertTrue(Geo.boundingBox(0.0, 179.9995, 500.0).wraps)
        val polar = Geo.boundingBox(89.9999, 10.0, 1000.0)
        assertEquals(90.0, polar.maxLat)
        assertFailsWith<IllegalArgumentException> { Geo.boundingBox(100.0, 0.0, 10.0) }
    }

    @Test fun nearby_is_sorted_and_skips_bad_coordinates() {
        data class S(val n: String, val lat: Double?, val lon: Double?)
        val sites = listOf(S("far", 6.30, 6.80), S("near", 6.1986, 6.7338), S("mid", 6.1995, 6.7345), S("nocoords", null, null), S("bad", 999.0, 0.0))
        val r = Geo.nearby(sites, 6.1985, 6.7337, 200.0) { it.lat to it.lon }
        assertEquals(listOf("near", "mid"), r.map { it.item.n })
    }

    @Test fun verifier_within_outside_lowaccuracy() {
        val site = 6.1985 to 6.7337
        assertTrue(SiteVerifier.verify(GeoFix(6.1986, 6.7338, 10f), site.first, site.second, 200.0) is SiteVerification.Within)
        assertTrue(SiteVerifier.verify(GeoFix(6.2500, 6.7337, 10f), site.first, site.second, 200.0) is SiteVerification.Outside)
        // 150 m away but GPS says ±400 m: can't prove presence
        assertTrue(SiteVerifier.verify(GeoFix(6.19985, 6.7337, 400f), site.first, site.second, 200.0) is SiteVerification.LowAccuracy)
        assertTrue(SiteVerifier.verify(null, site.first, site.second, 200.0) is SiteVerification.NoFix)
        assertTrue(SiteVerifier.verify(GeoFix(6.1, 6.7), null, null, 200.0) is SiteVerification.NoSiteCoordinates)
    }
}
