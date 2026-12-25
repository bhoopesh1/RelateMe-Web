package com.example.domain.engine

import kotlin.math.cos
import kotlin.math.sin

data class UnitWorldBounds(
    val unitId: String,
    val centerX: Float,
    val centerY: Float,
    val relMinX: Float,
    val relMaxX: Float,
    val relMinY: Float,
    val relMaxY: Float,
)

/**
 * Resolves axis-aligned bounding-box overlaps between graph display units (single cards,
 * collapsed family blocks, and expanded split-view enclosures) by pushing colliding neighbors
 * outward while keeping [pinnedUnitId] anchored in place.
 */
object GraphOverlapHelper {

    fun resolveOverlaps(
        units: List<UnitWorldBounds>,
        pinnedUnitId: String? = null,
        minGapPx: Float = 24f,
        maxIterations: Int = 40,
    ): Map<String, Pair<Float, Float>> {
        if (units.isEmpty()) return emptyMap()
        if (units.size == 1) {
            val only = units.first()
            return mapOf(only.unitId to (only.centerX to only.centerY))
        }

        val n = units.size
        val cx = FloatArray(n) { units[it].centerX }
        val cy = FloatArray(n) { units[it].centerY }
        val pinIdx = units.indexOfFirst { it.unitId == pinnedUnitId }
        val halfGap = (minGapPx / 2f).coerceAtLeast(0f)

        for (iter in 0 until maxIterations) {
            var anyMoved = false
            for (i in 0 until n) {
                for (j in (i + 1) until n) {
                    val ui = units[i]
                    val uj = units[j]

                    val aLeft = cx[i] + ui.relMinX - halfGap
                    val aRight = cx[i] + ui.relMaxX + halfGap
                    val aTop = cy[i] + ui.relMinY - halfGap
                    val aBottom = cy[i] + ui.relMaxY + halfGap

                    val bLeft = cx[j] + uj.relMinX - halfGap
                    val bRight = cx[j] + uj.relMaxX + halfGap
                    val bTop = cy[j] + uj.relMinY - halfGap
                    val bBottom = cy[j] + uj.relMaxY + halfGap

                    val overlapX = minOf(aRight, bRight) - maxOf(aLeft, bLeft)
                    val overlapY = minOf(aBottom, bBottom) - maxOf(aTop, bTop)

                    if (overlapX > 0.5f && overlapY > 0.5f) {
                        anyMoved = true

                        val aCenterX = (aLeft + aRight) / 2f
                        val aCenterY = (aTop + aBottom) / 2f
                        val bCenterX = (bLeft + bRight) / 2f
                        val bCenterY = (bTop + bBottom) / 2f

                        var dx = bCenterX - aCenterX
                        var dy = bCenterY - aCenterY
                        if (kotlin.math.abs(dx) < 0.01f && kotlin.math.abs(dy) < 0.01f) {
                            val angle = ((i + 1) * 2.39996f)
                            dx = cos(angle)
                            dy = sin(angle)
                        }

                        val sepX: Float
                        val sepY: Float
                        if (overlapX <= overlapY) {
                            val dirX = if (dx >= 0f) 1f else -1f
                            sepX = dirX * (overlapX + 1f)
                            sepY = 0f
                        } else {
                            val dirY = if (dy >= 0f) 1f else -1f
                            sepX = 0f
                            sepY = dirY * (overlapY + 1f)
                        }

                        val weightA: Float
                        val weightB: Float
                        when {
                            i == pinIdx -> {
                                weightA = 0f
                                weightB = 1f
                            }
                            j == pinIdx -> {
                                weightA = 1f
                                weightB = 0f
                            }
                            pinIdx >= 0 -> {
                                val pinX = cx[pinIdx]
                                val pinY = cy[pinIdx]
                                val distA = (aCenterX - pinX) * (aCenterX - pinX) + (aCenterY - pinY) * (aCenterY - pinY)
                                val distB = (bCenterX - pinX) * (bCenterX - pinX) + (bCenterY - pinY) * (bCenterY - pinY)
                                if (distA <= distB) {
                                    weightA = 0.15f
                                    weightB = 0.85f
                                } else {
                                    weightA = 0.85f
                                    weightB = 0.15f
                                }
                            }
                            else -> {
                                weightA = 0.5f
                                weightB = 0.5f
                            }
                        }

                        cx[i] -= sepX * weightA
                        cy[i] -= sepY * weightA
                        cx[j] += sepX * weightB
                        cy[j] += sepY * weightB
                    }
                }
            }
            if (!anyMoved) break
        }

        return buildMap(n) {
            for (i in 0 until n) {
                put(units[i].unitId, cx[i] to cy[i])
            }
        }
    }

    fun hasAnyOverlap(
        units: List<UnitWorldBounds>,
        positions: Map<String, Pair<Float, Float>>,
        minGapPx: Float = 0f,
    ): Boolean {
        val halfGap = (minGapPx / 2f).coerceAtLeast(0f)
        for (i in units.indices) {
            val ui = units[i]
            val pi = positions[ui.unitId] ?: (ui.centerX to ui.centerY)
            for (j in (i + 1) until units.size) {
                val uj = units[j]
                val pj = positions[uj.unitId] ?: (uj.centerX to uj.centerY)

                val aLeft = pi.first + ui.relMinX - halfGap
                val aRight = pi.first + ui.relMaxX + halfGap
                val aTop = pi.second + ui.relMinY - halfGap
                val aBottom = pi.second + ui.relMaxY + halfGap

                val bLeft = pj.first + uj.relMinX - halfGap
                val bRight = pj.first + uj.relMaxX + halfGap
                val bTop = pj.second + uj.relMinY - halfGap
                val bBottom = pj.second + uj.relMaxY + halfGap

                val overlapX = minOf(aRight, bRight) - maxOf(aLeft, bLeft)
                val overlapY = minOf(aBottom, bBottom) - maxOf(aTop, bTop)
                if (overlapX > 1f && overlapY > 1f) return true
            }
        }
        return false
    }
}
