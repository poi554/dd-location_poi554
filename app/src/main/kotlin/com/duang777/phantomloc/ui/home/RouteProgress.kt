package com.duang777.phantomloc.ui.home

import com.duang777.phantomloc.geo.Wgs84
import com.duang777.phantomloc.geo.distanceTo
import com.duang777.phantomloc.sim.RoutePlan

/** 路线上已经走过的部分，供地图把它画成 Volt。里程取整到 2 米，免得每个 tick 都重画折线。 */
fun traveledPoints(plan: RoutePlan, traveledMeters: Double): List<Wgs84> {
    val d = (traveledMeters / 2.0).toInt() * 2.0
    if (d <= 0.0) return emptyList()
    val nodes = if (plan.loop) plan.points + plan.points.first() else plan.points
    val out = ArrayList<Wgs84>()
    out += nodes.first()
    var acc = 0.0
    for (i in 1 until nodes.size) {
        val seg = nodes[i - 1].distanceTo(nodes[i])
        if (acc + seg >= d) break
        acc += seg
        out += nodes[i]
    }
    out += plan.path.pointAt(d).position
    return out
}
