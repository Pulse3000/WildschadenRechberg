package de.wildschaden.app.domain

import de.wildschaden.app.data.local.WalkedPerimeterResult
import org.osmdroid.util.GeoPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

object PerimeterGeometry {
    private const val EARTH_RADIUS_M = 6_371_000.0
    const val RECHBERG_CENTER_LAT = 48.7981
    const val RECHBERG_CENTER_LON = 9.7231

    fun haversineDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val radLat1 = Math.toRadians(lat1)
        val radLat2 = Math.toRadians(lat2)

        val sinDLat = sin(dLat / 2.0)
        val sinDLon = sin(dLon / 2.0)
        val a = sinDLat * sinDLat + cos(radLat1) * cos(radLat2) * sinDLon * sinDLon
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_M * c
    }

    fun calculateFromGeoPoints(points: List<GeoPoint>): WalkedPerimeterResult {
        return calculateFromCoordinates(points.map { it.latitude to it.longitude })
    }

    fun calculateFromCoordinates(points: List<Pair<Double, Double>>): WalkedPerimeterResult {
        if (points.size < 3) {
            val perim = if (points.size == 2) {
                haversineDistanceMeters(
                    points[0].first,
                    points[0].second,
                    points[1].first,
                    points[1].second
                )
            } else {
                0.0
            }
            val center = points.firstOrNull() ?: (RECHBERG_CENTER_LAT to RECHBERG_CENTER_LON)
            return WalkedPerimeterResult(
                areaM2 = 0.0,
                perimeterM = perim,
                radiusM = 0.0,
                maxRadiusM = 0.0,
                centerLat = center.first,
                centerLon = center.second,
                waypointsCount = points.size,
                points = points
            )
        }

        val meanLat = points.map { it.first }.average()
        val meanLon = points.map { it.second }.average()
        val latRad = Math.toRadians(meanLat)

        val localMeterPoints = points.map { (lat, lon) ->
            val x = Math.toRadians(lon - meanLon) * EARTH_RADIUS_M * cos(latRad)
            val y = Math.toRadians(lat - meanLat) * EARTH_RADIUS_M
            x to y
        }

        val n = localMeterPoints.size
        var areaSum = 0.0
        var perimeterM = 0.0
        var maxDistM = 0.0

        for (i in 0 until n) {
            val next = (i + 1) % n
            val (xi, yi) = localMeterPoints[i]
            val (xj, yj) = localMeterPoints[next]
            areaSum += (xi * yj) - (xj * yi)

            perimeterM += haversineDistanceMeters(
                points[i].first,
                points[i].second,
                points[next].first,
                points[next].second
            )
            maxDistM = max(maxDistM, sqrt(xi * xi + yi * yi))
        }

        val areaM2 = abs(areaSum) / 2.0
        val radiusM = if (areaM2 > 0.0) sqrt(areaM2 / PI) else 0.0

        return WalkedPerimeterResult(
            areaM2 = areaM2,
            perimeterM = perimeterM,
            radiusM = radiusM,
            maxRadiusM = if (maxDistM > 0.0) maxDistM else radiusM,
            centerLat = meanLat,
            centerLon = meanLon,
            waypointsCount = n,
            points = points
        )
    }

    /**
     * Generates a realistic ~480 m² irregular wildlife damage polygon around a center coordinate
     * in Revier Rechberg (used by "Demo-Lauf simulieren").
     */
    fun buildRechbergDemoPolygon(
        centerLat: Double = RECHBERG_CENTER_LAT,
        centerLon: Double = RECHBERG_CENTER_LON
    ): List<Pair<Double, Double>> {
        val meterOffsets = listOf(
            -11.5 to -7.0,
            -4.0 to -11.8,
            6.5 to -10.5,
            13.0 to -4.2,
            12.2 to 5.8,
            5.0 to 11.4,
            -5.5 to 10.6,
            -12.4 to 3.5
        )
        val cosLat = cos(Math.toRadians(centerLat))
        return meterOffsets.map { (dxMeters, dyMeters) ->
            val dLat = Math.toDegrees(dyMeters / EARTH_RADIUS_M)
            val dLon = Math.toDegrees(dxMeters / (EARTH_RADIUS_M * cosLat))
            (centerLat + dLat) to (centerLon + dLon)
        }
    }
}
