package com.example.ui.screens.map.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas

private val sRoadTextPaint = android.graphics.Paint().apply {
    color = android.graphics.Color.WHITE
    textAlign = android.graphics.Paint.Align.CENTER
    isFakeBoldText = true
    isAntiAlias = true
    setShadowLayer(5f, 1f, 1f, android.graphics.Color.BLACK)
}
private val sRoundPaint = android.graphics.Paint().apply {
    color = android.graphics.Color.WHITE
    textAlign = android.graphics.Paint.Align.CENTER
    isFakeBoldText = true
    isAntiAlias = true
    setShadowLayer(5f, 1f, 1f, android.graphics.Color.BLACK)
}
private val sDistPaint = android.graphics.Paint().apply {
    color = android.graphics.Color.WHITE
    textAlign = android.graphics.Paint.Align.CENTER
    isFakeBoldText = true
    isAntiAlias = true
    setShadowLayer(6f, 1f, 1f, android.graphics.Color.BLACK)
}
private val sPillPaint = android.graphics.Paint().apply {
    color = android.graphics.Color.parseColor("#B30F172A")
    isAntiAlias = true
    style = android.graphics.Paint.Style.FILL
}
private val sBorderPaint = android.graphics.Paint().apply {
    color = android.graphics.Color.parseColor("#475569")
    isAntiAlias = true
    style = android.graphics.Paint.Style.STROKE
    strokeWidth = 1.2f
}

/**
 * Draws structured city roads, ring-roads, blocks and parks in high-contrast neon cartographic style
 */
internal fun DrawScope.drawCityRoadGrid(
    centerX: Float,
    centerY: Float,
    metersPerPx: Float,
    widthPx: Float,
    heightPx: Float,
    panOffset: Offset,
    zoomScale: Float,
    selectedCity: String,
    originLat: Double,
    originLng: Double,
    metersPerDegreeLat: Double,
    metersPerDegreeLng: Double
) {
    fun geoToScreen(lat: Double, lng: Double): Offset {
        val xm = ((lng - originLng) * metersPerDegreeLng).toFloat()
        val ym = (-(lat - originLat) * metersPerDegreeLat).toFloat()
        return Offset(centerX + (xm / metersPerPx), centerY + (ym / metersPerPx))
    }

    // 1. Urban Cartographic Background Blocks
    val gridSize = (140f * zoomScale.coerceIn(0.5f, 2.5f))
    val startX = (panOffset.x % gridSize) - gridSize
    val startY = (panOffset.y % gridSize) - gridSize

    val blockColor = Color(0xFF131D31)
    val blockBorderColor = Color(0xFF1E2C44)

    var currentY = startY
    while (currentY < heightPx + gridSize) {
        var currentX = startX
        while (currentX < widthPx + gridSize) {
            drawRoundRect(
                color = blockColor,
                topLeft = Offset(currentX + 8f, currentY + 8f),
                size = Size(gridSize - 16f, gridSize - 16f),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawRoundRect(
                color = blockBorderColor,
                topLeft = Offset(currentX + 8f, currentY + 8f),
                size = Size(gridSize - 16f, gridSize - 16f),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(width = 1f)
            )
            currentX += gridSize
        }
        currentY += gridSize
    }

    // 2. Real Public Parks and Waterfronts
    getCityParks(selectedCity).forEach { p ->
        val centerPt = geoToScreen(p.lat, p.lng)
        val wPx = p.wM / metersPerPx
        val hPx = p.hM / metersPerPx
        val rectTopLeft = Offset(centerPt.x - wPx / 2f, centerPt.y - hPx / 2f)
        if (rectTopLeft.x < widthPx + 200f && rectTopLeft.x + wPx > -200f &&
            rectTopLeft.y < heightPx + 200f && rectTopLeft.y + hPx > -200f
        ) {
            drawRoundRect(
                color = Color(0xFF10B981).copy(alpha = 0.40f),
                topLeft = rectTopLeft,
                size = Size(wPx, hPx),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = Color(0xFF059669).copy(alpha = 0.70f),
                topLeft = rectTopLeft,
                size = Size(wPx, hPx),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 1.5f)
            )
        }
    }

    // 3. Real Geodesic Roads
    val highwayOuterColor = Color(0xFFF59E0B)
    val highwayInnerColor = Color(0xFFFEF08A)
    val streetOuterColor = Color(0xFF0284C7)
    val streetInnerColor = Color(0xFFE0F2FE)

    val roadTextPaint = sRoadTextPaint.apply {
        textSize = (20f * zoomScale.coerceIn(0.7f, 1.6f)).coerceIn(16f, 28f)
    }

    getCityRoads(selectedCity).forEach { r ->
        val shouldDrawSegment = if (r.isHighway) true else zoomScale >= 0.55f
        if (shouldDrawSegment) {
            val pts = r.points.map { geoToScreen(it.first, it.second) }
            val zoomFactor = zoomScale.coerceIn(0.4f, 4.0f)
            val outerW = if (r.isHighway) (8.0f * zoomFactor).coerceIn(4f, 24f) else (5.0f * zoomFactor).coerceIn(2.5f, 16f)
            val innerW = if (r.isHighway) (outerW * 0.55f) else (outerW * 0.45f)
            val oCol = if (r.isHighway) highwayOuterColor else streetOuterColor
            val iCol = if (r.isHighway) highwayInnerColor else streetInnerColor

            for (i in 0 until pts.size - 1) {
                val p1 = pts[i]
                val p2 = pts[i + 1]
                drawLine(color = oCol, start = p1, end = p2, strokeWidth = outerW)
                drawLine(color = iCol, start = p1, end = p2, strokeWidth = innerW)
            }

            val shouldShowLabel = if (r.isHighway) zoomScale >= 0.45f else zoomScale >= 0.85f
            if (shouldShowLabel && pts.size >= 2) {
                val midIdx = (pts.size - 1) / 2
                val midX = (pts[midIdx].x + pts[midIdx + 1].x) / 2f
                val midY = (pts[midIdx].y + pts[midIdx + 1].y) / 2f
                if (midX in -80f..(widthPx + 80f) && midY in -80f..(heightPx + 80f)) {
                    drawContext.canvas.nativeCanvas.drawText(r.name + " 🛣️", midX, midY - 8f, roadTextPaint)
                }
            }
        }
    }

    // 4. Real Roundabouts & Landmarks
    val roundPaint = sRoundPaint.apply {
        textSize = (20f * zoomScale.coerceIn(0.7f, 1.5f)).coerceIn(15f, 26f)
    }

    getCityRoundabouts(selectedCity).forEach { rb ->
        val shouldShowRb = rb.isHighlight || zoomScale >= 0.75f
        if (shouldShowRb) {
            val pt = geoToScreen(rb.lat, rb.lng)
            if (pt.x in -120f..(widthPx + 120f) && pt.y in -120f..(heightPx + 120f)) {
                val ringColor = if (rb.isHighlight) Color(0xFF00E5FF) else Color(0xFFFBBF24)
                drawCircle(color = ringColor.copy(alpha = 0.35f), radius = 16f, center = pt)
                drawCircle(color = ringColor, radius = 9f, center = pt)
                drawCircle(color = Color(0xFF0F172A), radius = 5f, center = pt)
                drawContext.canvas.nativeCanvas.drawText(rb.name, pt.x, pt.y + 24f, roundPaint)
            }
        }
    }

    // 5. Real Neighborhood Badges
    val distPaint = sDistPaint.apply {
        textSize = (22f * zoomScale.coerceIn(0.7f, 1.5f)).coerceIn(16f, 28f)
    }

    getCityDistricts(selectedCity).forEach { d ->
        val pt = geoToScreen(d.lat, d.lng)
        if (pt.x in -120f..(widthPx + 120f) && pt.y in -120f..(heightPx + 120f)) {
            val label = "${d.emoji} ${d.name}"
            val textW = distPaint.measureText(label)
            val bgRect = android.graphics.RectF(pt.x - textW / 2f - 10f, pt.y - 20f, pt.x + textW / 2f + 10f, pt.y + 8f)
            drawContext.canvas.nativeCanvas.drawRoundRect(bgRect, 8f, 8f, sPillPaint)
            drawContext.canvas.nativeCanvas.drawRoundRect(bgRect, 8f, 8f, sBorderPaint)
            drawContext.canvas.nativeCanvas.drawText(label, pt.x, pt.y, distPaint)
        }
    }
}
