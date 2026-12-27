package com.example.a212423.data

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real UKM Bangi campus transit stops used by the GPS Location Sensor pillar
 * to compute distances and automatically identify the nearest bus stop.
 */
data class CampusStop(
    val id: String,
    val name: String,
    val routeTag: String,
    val latitude: Double,
    val longitude: Double
)

data class CampusStopDistance(
    val stop: CampusStop,
    val distanceKm: Double
)

object UkmCampusStops {
    val stops: List<CampusStop> = listOf(
        CampusStop("kpz", "Kolej Pendeta Za'ba", "T01", 2.9228, 101.7824),
        CampusStop("pusanika", "PUSANIKA Student Hub", "T01 / T02", 2.9278, 101.7780),
        CampusStop("fst", "FST Block A (Science & Tech)", "T01 / T02", 2.9261, 101.7809),
        CampusStop("ftsm", "FTSM (Computing & Informatics)", "T02", 2.9182, 101.7712),
        CampusStop("ptsl", "Perpustakaan Tun Seri Lanang", "T01", 2.9288, 101.7794),
        CampusStop("fkab", "FKAB (Engineering & Built Env)", "T01 / T02", 2.9212, 101.7731),
        CampusStop("dectar", "DECTAR / Chancellory", "T01", 2.9296, 101.7773),
        CampusStop("ktm", "Stesen KTM UKM", "T02 Express", 2.9397, 101.7885)
    )

    /**
     * Computes great-circle distance in kilometers between two GPS coordinates using Haversine.
     */
    fun haversineDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun rankStopsByDistance(userLat: Double, userLon: Double): List<CampusStopDistance> {
        return stops
            .map { stop ->
                CampusStopDistance(
                    stop = stop,
                    distanceKm = haversineDistanceKm(userLat, userLon, stop.latitude, stop.longitude)
                )
            }
            .sortedBy { it.distanceKm }
    }
}
