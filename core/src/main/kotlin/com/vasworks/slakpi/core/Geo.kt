package com.vasworks.slakpi.core

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    const val EARTH_RADIUS_M = 6_371_000.0

    fun isValid(lat: Double?, lon: Double?): Boolean =
        lat != null && lon != null && lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

    /** Great-circle distance in metres (haversine). */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2)
        val dp = p2 - p1; val dl = Math.toRadians(lon2 - lon1)
        val a = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(a)))
    }

    /** Cheap pre-filter box for database queries. [wraps] is true when the box crosses the antimeridian. */
    data class Box(val minLat: Double, val maxLat: Double, val minLon: Double, val maxLon: Double, val wraps: Boolean)

    fun boundingBox(lat: Double, lon: Double, radiusM: Double): Box {
        require(isValid(lat, lon)) { "invalid coordinates" }
        val dLat = Math.toDegrees(radiusM / EARTH_RADIUS_M)
        val cosLat = max(cos(Math.toRadians(lat)), 1e-6)
        val dLon = min(180.0, Math.toDegrees(radiusM / (EARTH_RADIUS_M * cosLat)))
        val minLon = lon - dLon; val maxLon = lon + dLon
        val wraps = minLon < -180.0 || maxLon > 180.0
        return Box(
            max(-90.0, lat - dLat), min(90.0, lat + dLat),
            if (minLon < -180.0) minLon + 360.0 else minLon,
            if (maxLon > 180.0) maxLon - 360.0 else maxLon,
            wraps
        )
    }

    data class Located<T>(val item: T, val distanceM: Double)

    /** Items within [radiusM] of the point, nearest first. Items without valid coordinates are skipped. */
    fun <T> nearby(items: Collection<T>, lat: Double, lon: Double, radiusM: Double, coords: (T) -> Pair<Double?, Double?>): List<Located<T>> =
        items.mapNotNull { item ->
            val (la, lo) = coords(item)
            if (!isValid(la, lo)) null else distanceMeters(lat, lon, la!!, lo!!).let { d -> if (d <= radiusM) Located(item, d) else null }
        }.sortedBy { it.distanceM }
}

/** A device location reading. */
data class GeoFix(val lat: Double, val lon: Double, val accuracyM: Float? = null)

sealed interface SiteVerification {
    /** On site: within the allowed radius with a trustworthy fix. */
    data class Within(val distanceM: Double) : SiteVerification
    data class Outside(val distanceM: Double) : SiteVerification
    /** GPS accuracy is worse than the allowed radius so presence can't be proven either way. */
    data class LowAccuracy(val accuracyM: Float) : SiteVerification
    object NoSiteCoordinates : SiteVerification
    object NoFix : SiteVerification
}

object SiteVerifier {
    fun verify(fix: GeoFix?, siteLat: Double?, siteLon: Double?, radiusM: Double): SiteVerification {
        if (fix == null || !Geo.isValid(fix.lat, fix.lon)) return SiteVerification.NoFix
        if (!Geo.isValid(siteLat, siteLon)) return SiteVerification.NoSiteCoordinates
        val d = Geo.distanceMeters(fix.lat, fix.lon, siteLat!!, siteLon!!)
        val acc = fix.accuracyM
        return when {
            d <= radiusM && (acc == null || acc <= radiusM) -> SiteVerification.Within(d)
            d > radiusM + (acc ?: 0f) -> SiteVerification.Outside(d)   // even in the best case for the accuracy circle, too far
            acc != null && acc > radiusM -> SiteVerification.LowAccuracy(acc)
            else -> SiteVerification.Outside(d)
        }
    }
}
