package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.ui.three_d.Exercise3DMusclePalette
import kotlin.math.hypot

/**
 * Pure-Kotlin anatomical polygon geometry & hit-testing model for the Front/Back Muscle Development Map.
 *
 * All coordinates are normalized to [0f..1f] inside an aspect-locked human body bounding box
 * (aspect ratio ~0.56 width:height), so the figure preserves authentic athletic proportions on
 * phones, foldables, and tablets alike without horizontal stretching.
 */
object AnatomicalMuscleMapModel {

    data class Pt(val x: Float, val y: Float)

    data class MusclePolygon(
        val muscleName: String,
        val points: List<Pt>,
        val fiberStart: Pt? = null,
        val fiberEnd: Pt? = null
    ) {
        val centroid: Pt by lazy {
            val sx = points.sumOf { it.x.toDouble() }.toFloat() / points.size.coerceAtLeast(1)
            val sy = points.sumOf { it.y.toDouble() }.toFloat() / points.size.coerceAtLeast(1)
            Pt(sx, sy)
        }
    }

    private fun mirrorX(pts: List<Pt>): List<Pt> = pts.map { Pt(1f - it.x, it.y) }

    private fun bilateral(
        muscleName: String,
        leftPoints: List<Pt>,
        fiberStart: Pt? = null,
        fiberEnd: Pt? = null
    ): List<MusclePolygon> = listOf(
        MusclePolygon(muscleName, leftPoints, fiberStart, fiberEnd),
        MusclePolygon(
            muscleName,
            mirrorX(leftPoints),
            fiberStart?.let { Pt(1f - it.x, it.y) },
            fiberEnd?.let { Pt(1f - it.x, it.y) }
        )
    )

    // Full athletic human outer silhouette (Front & Back share symmetric heroic stance)
    val bodySilhouette: List<Pt> = listOf(
        // Crown & jawline (right side going clockwise from top-center)
        Pt(0.50f, 0.025f),
        Pt(0.555f, 0.035f),
        Pt(0.578f, 0.072f),
        Pt(0.570f, 0.112f),
        Pt(0.542f, 0.132f),
        // Neck & upper trap slope
        Pt(0.548f, 0.158f),
        Pt(0.625f, 0.175f),
        // Outer deltoid cap & arm
        Pt(0.735f, 0.195f),
        Pt(0.790f, 0.235f),
        Pt(0.815f, 0.305f),
        Pt(0.840f, 0.388f),
        Pt(0.875f, 0.470f),
        Pt(0.895f, 0.545f),
        Pt(0.870f, 0.572f),
        Pt(0.832f, 0.558f),
        Pt(0.800f, 0.482f),
        Pt(0.760f, 0.405f),
        Pt(0.728f, 0.335f),
        // Lat taper & oblique waist
        Pt(0.695f, 0.285f),
        Pt(0.668f, 0.352f),
        Pt(0.638f, 0.432f),
        // Iliac hip & outer quad sweep
        Pt(0.668f, 0.505f),
        Pt(0.678f, 0.590f),
        Pt(0.655f, 0.678f),
        // Knee & outer gastrocnemius calf
        Pt(0.630f, 0.728f),
        Pt(0.648f, 0.795f),
        Pt(0.628f, 0.872f),
        // Ankle & foot
        Pt(0.610f, 0.935f),
        Pt(0.642f, 0.968f),
        Pt(0.572f, 0.975f),
        Pt(0.555f, 0.940f),
        // Inner calf, knee & thigh
        Pt(0.555f, 0.865f),
        Pt(0.542f, 0.795f),
        Pt(0.548f, 0.725f),
        Pt(0.532f, 0.625f),
        Pt(0.508f, 0.538f),
        Pt(0.500f, 0.532f),
        // Mirror left side ascending back to crown
        Pt(0.492f, 0.538f),
        Pt(0.468f, 0.625f),
        Pt(0.452f, 0.725f),
        Pt(0.458f, 0.795f),
        Pt(0.445f, 0.865f),
        Pt(0.445f, 0.940f),
        Pt(0.428f, 0.975f),
        Pt(0.358f, 0.968f),
        Pt(0.390f, 0.935f),
        Pt(0.372f, 0.872f),
        Pt(0.352f, 0.795f),
        Pt(0.370f, 0.728f),
        Pt(0.345f, 0.678f),
        Pt(0.322f, 0.590f),
        Pt(0.332f, 0.505f),
        Pt(0.362f, 0.432f),
        Pt(0.332f, 0.352f),
        Pt(0.305f, 0.285f),
        Pt(0.272f, 0.335f),
        Pt(0.240f, 0.405f),
        Pt(0.200f, 0.482f),
        Pt(0.168f, 0.558f),
        Pt(0.130f, 0.572f),
        Pt(0.105f, 0.545f),
        Pt(0.125f, 0.470f),
        Pt(0.160f, 0.388f),
        Pt(0.185f, 0.305f),
        Pt(0.210f, 0.235f),
        Pt(0.265f, 0.195f),
        Pt(0.375f, 0.175f),
        Pt(0.452f, 0.158f),
        Pt(0.458f, 0.132f),
        Pt(0.430f, 0.112f),
        Pt(0.422f, 0.072f),
        Pt(0.445f, 0.035f)
    )

    val frontPolygons: List<MusclePolygon> = buildList {
        // Upper Trapezius slopes (front view)
        addAll(
            bilateral(
                "Traps",
                listOf(
                    Pt(0.455f, 0.152f), Pt(0.442f, 0.172f), Pt(0.362f, 0.185f),
                    Pt(0.332f, 0.194f), Pt(0.382f, 0.170f), Pt(0.448f, 0.146f)
                )
            )
        )
        // Upper Chest (clavicular pectoralis fan)
        addAll(
            bilateral(
                "Upper Chest",
                listOf(
                    Pt(0.494f, 0.186f), Pt(0.430f, 0.184f), Pt(0.358f, 0.196f),
                    Pt(0.328f, 0.222f), Pt(0.358f, 0.240f), Pt(0.492f, 0.228f)
                ),
                fiberStart = Pt(0.482f, 0.205f),
                fiberEnd = Pt(0.352f, 0.218f)
            )
        )
        // Lower / Mid Chest (sternal pectoralis major sculpted plates)
        addAll(
            bilateral(
                "Chest",
                listOf(
                    Pt(0.492f, 0.232f), Pt(0.356f, 0.242f), Pt(0.324f, 0.258f),
                    Pt(0.340f, 0.305f), Pt(0.415f, 0.316f), Pt(0.490f, 0.298f)
                ),
                fiberStart = Pt(0.480f, 0.270f),
                fiberEnd = Pt(0.348f, 0.268f)
            )
        )
        // Front Delts (anterior deltoid wedge)
        addAll(
            bilateral(
                "Front Delts",
                listOf(
                    Pt(0.352f, 0.196f), Pt(0.286f, 0.204f), Pt(0.256f, 0.246f),
                    Pt(0.278f, 0.294f), Pt(0.320f, 0.278f), Pt(0.324f, 0.228f)
                ),
                fiberStart = Pt(0.325f, 0.214f),
                fiberEnd = Pt(0.280f, 0.276f)
            )
        )
        // Lateral Delts (rounded outer deltoid cap)
        addAll(
            bilateral(
                "Lateral Delts",
                listOf(
                    Pt(0.284f, 0.204f), Pt(0.230f, 0.220f), Pt(0.205f, 0.264f),
                    Pt(0.218f, 0.310f), Pt(0.258f, 0.298f), Pt(0.256f, 0.246f)
                ),
                fiberStart = Pt(0.252f, 0.224f),
                fiberEnd = Pt(0.232f, 0.292f)
            )
        )
        // Biceps (spindle anterior arm belly)
        addAll(
            bilateral(
                "Biceps",
                listOf(
                    Pt(0.274f, 0.298f), Pt(0.216f, 0.312f), Pt(0.184f, 0.364f),
                    Pt(0.194f, 0.416f), Pt(0.242f, 0.410f), Pt(0.272f, 0.356f)
                ),
                fiberStart = Pt(0.245f, 0.316f),
                fiberEnd = Pt(0.215f, 0.402f)
            )
        )
        // Forearms (tapered brachioradialis & flexors)
        addAll(
            bilateral(
                "Forearms",
                listOf(
                    Pt(0.236f, 0.416f), Pt(0.182f, 0.414f), Pt(0.146f, 0.468f),
                    Pt(0.122f, 0.532f), Pt(0.160f, 0.540f), Pt(0.202f, 0.480f)
                ),
                fiberStart = Pt(0.205f, 0.430f),
                fiberEnd = Pt(0.145f, 0.525f)
            )
        )
        // Abs (sculpted rectus abdominis + tapered oblique core)
        add(
            MusclePolygon(
                "Abs",
                listOf(
                    Pt(0.422f, 0.324f), Pt(0.578f, 0.324f),
                    Pt(0.606f, 0.382f), Pt(0.592f, 0.458f),
                    Pt(0.548f, 0.514f), Pt(0.500f, 0.526f),
                    Pt(0.452f, 0.514f), Pt(0.408f, 0.458f),
                    Pt(0.394f, 0.382f)
                ),
                fiberStart = Pt(0.500f, 0.332f),
                fiberEnd = Pt(0.500f, 0.516f)
            )
        )
        // Quads (sweeping vastus lateralis + rectus femoris + teardrop VMO)
        addAll(
            bilateral(
                "Quads",
                listOf(
                    Pt(0.462f, 0.526f), Pt(0.356f, 0.518f), Pt(0.326f, 0.588f),
                    Pt(0.344f, 0.672f), Pt(0.376f, 0.718f), Pt(0.448f, 0.716f),
                    Pt(0.470f, 0.634f), Pt(0.486f, 0.556f)
                ),
                fiberStart = Pt(0.402f, 0.536f),
                fiberEnd = Pt(0.412f, 0.704f)
            )
        )
        // Calves (anterior flare of gastrocnemius + tibialis)
        addAll(
            bilateral(
                "Calves",
                listOf(
                    Pt(0.446f, 0.752f), Pt(0.376f, 0.752f), Pt(0.356f, 0.806f),
                    Pt(0.376f, 0.876f), Pt(0.402f, 0.922f), Pt(0.436f, 0.920f),
                    Pt(0.454f, 0.858f), Pt(0.458f, 0.798f)
                ),
                fiberStart = Pt(0.410f, 0.764f),
                fiberEnd = Pt(0.416f, 0.908f)
            )
        )
    }

    val backPolygons: List<MusclePolygon> = buildList {
        // Traps (diamond upper + mid trapezius kite)
        add(
            MusclePolygon(
                "Traps",
                listOf(
                    Pt(0.462f, 0.146f), Pt(0.538f, 0.146f),
                    Pt(0.648f, 0.188f), Pt(0.574f, 0.242f),
                    Pt(0.500f, 0.302f), Pt(0.426f, 0.242f),
                    Pt(0.352f, 0.188f)
                ),
                fiberStart = Pt(0.500f, 0.156f),
                fiberEnd = Pt(0.500f, 0.292f)
            )
        )
        // Rear Delts (posterior deltoid wedges)
        addAll(
            bilateral(
                "Rear Delts",
                listOf(
                    Pt(0.356f, 0.194f), Pt(0.290f, 0.204f), Pt(0.264f, 0.248f),
                    Pt(0.286f, 0.288f), Pt(0.340f, 0.266f), Pt(0.356f, 0.222f)
                ),
                fiberStart = Pt(0.340f, 0.214f),
                fiberEnd = Pt(0.282f, 0.268f)
            )
        )
        // Lateral Delts (outer deltoid contour visible from posterior view)
        addAll(
            bilateral(
                "Lateral Delts",
                listOf(
                    Pt(0.288f, 0.204f), Pt(0.232f, 0.220f), Pt(0.206f, 0.264f),
                    Pt(0.222f, 0.306f), Pt(0.266f, 0.290f), Pt(0.264f, 0.246f)
                )
            )
        )
        // Upper Back (rhomboids, infraspinatus & teres major)
        addAll(
            bilateral(
                "Upper Back",
                listOf(
                    Pt(0.494f, 0.234f), Pt(0.424f, 0.242f), Pt(0.346f, 0.224f),
                    Pt(0.336f, 0.278f), Pt(0.412f, 0.326f), Pt(0.492f, 0.326f)
                ),
                fiberStart = Pt(0.484f, 0.276f),
                fiberEnd = Pt(0.356f, 0.260f)
            )
        )
        // Lats (wide V-taper latissimus dorsi wings tapering to lower back)
        addAll(
            bilateral(
                "Lats",
                listOf(
                    Pt(0.338f, 0.280f), Pt(0.304f, 0.318f), Pt(0.338f, 0.398f),
                    Pt(0.382f, 0.456f), Pt(0.488f, 0.456f), Pt(0.490f, 0.332f),
                    Pt(0.408f, 0.328f)
                ),
                fiberStart = Pt(0.330f, 0.312f),
                fiberEnd = Pt(0.474f, 0.436f)
            )
        )
        // Triceps (horseshoe posterior arm)
        addAll(
            bilateral(
                "Triceps",
                listOf(
                    Pt(0.282f, 0.294f), Pt(0.218f, 0.308f), Pt(0.184f, 0.364f),
                    Pt(0.194f, 0.416f), Pt(0.244f, 0.408f), Pt(0.278f, 0.352f)
                ),
                fiberStart = Pt(0.252f, 0.312f),
                fiberEnd = Pt(0.216f, 0.402f)
            )
        )
        // Forearms (posterior extensors)
        addAll(
            bilateral(
                "Forearms",
                listOf(
                    Pt(0.238f, 0.416f), Pt(0.182f, 0.414f), Pt(0.146f, 0.468f),
                    Pt(0.122f, 0.532f), Pt(0.160f, 0.540f), Pt(0.204f, 0.480f)
                )
            )
        )
        // Glutes (sculpted gluteus maximus plates)
        addAll(
            bilateral(
                "Glutes",
                listOf(
                    Pt(0.494f, 0.466f), Pt(0.382f, 0.466f), Pt(0.334f, 0.506f),
                    Pt(0.332f, 0.562f), Pt(0.388f, 0.592f), Pt(0.486f, 0.576f)
                ),
                fiberStart = Pt(0.478f, 0.512f),
                fiberEnd = Pt(0.356f, 0.544f)
            )
        )
        // Hamstrings (biceps femoris + semitendinosus bellies)
        addAll(
            bilateral(
                "Hamstrings",
                listOf(
                    Pt(0.482f, 0.584f), Pt(0.386f, 0.596f), Pt(0.338f, 0.582f),
                    Pt(0.346f, 0.672f), Pt(0.376f, 0.720f), Pt(0.448f, 0.718f),
                    Pt(0.474f, 0.648f)
                ),
                fiberStart = Pt(0.412f, 0.596f),
                fiberEnd = Pt(0.412f, 0.708f)
            )
        )
        // Calves (sculpted diamond gastrocnemius medial + lateral heads)
        addAll(
            bilateral(
                "Calves",
                listOf(
                    Pt(0.446f, 0.744f), Pt(0.376f, 0.744f), Pt(0.354f, 0.802f),
                    Pt(0.378f, 0.868f), Pt(0.402f, 0.922f), Pt(0.436f, 0.920f),
                    Pt(0.456f, 0.858f), Pt(0.462f, 0.796f)
                ),
                fiberStart = Pt(0.408f, 0.758f),
                fiberEnd = Pt(0.416f, 0.870f)
            )
        )
    }

    fun polygonsFor(showFront: Boolean): List<MusclePolygon> =
        if (showFront) frontPolygons else backPolygons

    fun musclesVisibleOn(showFront: Boolean): Set<String> =
        polygonsFor(showFront).map { it.muscleName }.toSet()

    /**
     * Keeps selection consistent when flipping between Front and Back views:
     * if [currentSelected] is already visible on [targetShowFront], retain it; otherwise return
     * the anatomically paired default for that side so the inspector never shows a phantom highlight.
     */
    fun resolveSelectionForSide(currentSelected: String?, targetShowFront: Boolean): String? {
        if (currentSelected == null) return null
        val visible = musclesVisibleOn(targetShowFront)
        if (currentSelected in visible) return currentSelected
        return if (targetShowFront) "Upper Chest" else "Lats"
    }

    /**
     * Exact ray-casting point-in-polygon hit-test with a small touch-forgiveness fallback
     * (normalized distance <= 0.055) for narrow regions like Traps / Rear Delts / Forearms.
     */
    fun hitTest(showFront: Boolean, normX: Float, normY: Float): String? {
        val polys = polygonsFor(showFront)
        polys.firstOrNull { isPointInPolygon(normX, normY, it.points) }?.let { return it.muscleName }
        val nearest = polys.minByOrNull { hypot(normX - it.centroid.x, normY - it.centroid.y) }
        if (nearest != null && hypot(normX - nearest.centroid.x, normY - nearest.centroid.y) <= 0.055f) {
            return nearest.muscleName
        }
        return null
    }

    fun isPointInPolygon(x: Float, y: Float, poly: List<Pt>): Boolean {
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersects = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { it != 0f } ?: 1e-6f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }
}

private fun buildSmoothClosedPath(
    pts: List<AnatomicalMuscleMapModel.Pt>,
    originX: Float,
    originY: Float,
    figW: Float,
    figH: Float
): Path {
    val path = Path()
    if (pts.size < 3) return path
    fun sx(p: AnatomicalMuscleMapModel.Pt) = originX + p.x * figW
    fun sy(p: AnatomicalMuscleMapModel.Pt) = originY + p.y * figH

    val last = pts.last()
    val first = pts.first()
    path.moveTo((sx(last) + sx(first)) * 0.5f, (sy(last) + sy(first)) * 0.5f)
    for (i in pts.indices) {
        val curr = pts[i]
        val next = pts[(i + 1) % pts.size]
        val midX = (sx(curr) + sx(next)) * 0.5f
        val midY = (sy(curr) + sy(next)) * 0.5f
        path.quadraticTo(sx(curr), sy(curr), midX, midY)
    }
    path.close()
    return path
}

/**
 * Interactive Front & Back Anatomical Muscle Development Map (Ascension 3.0 Phase 4.1).
 * Replaces boxy rectangular segments with sculpted, aspect-locked anatomical muscle polygons,
 * subtle fiber contours, obsidian studio backdrop glow, and exact point-in-polygon tap detection.
 */
@Composable
fun AnatomicalMuscleMapCanvas(
    showFront: Boolean,
    statsByName: Map<String, AscensionEngine.MuscleGroupStat>,
    selectedMuscle: String?,
    accentColor: Color,
    goldColor: Color,
    baseSurfaceColor: Color,
    onSelectMuscle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val polygons = AnatomicalMuscleMapModel.polygonsFor(showFront)
    val figureAspect = 0.58f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(352.dp)
            .pointerInput(showFront) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val figH = h * 0.96f
                    val figW = minOf(w * 0.92f, figH * figureAspect)
                    val originX = (w - figW) * 0.5f
                    val originY = (h - figH) * 0.5f
                    val nx = (offset.x - originX) / figW
                    val ny = (offset.y - originY) / figH
                    if (nx in -0.05f..1.05f && ny in -0.05f..1.05f) {
                        AnatomicalMuscleMapModel.hitTest(showFront, nx, ny)?.let(onSelectMuscle)
                    }
                }
            }
            .semantics {
                contentDescription = "Interactive ${if (showFront) "Front" else "Back"} Anatomical Muscle Map"
            }
            .testTag("anatomical_muscle_map_canvas")
    ) {
        val w = size.width
        val h = size.height
        val figH = h * 0.96f
        val figW = minOf(w * 0.92f, figH * figureAspect)
        val originX = (w - figW) * 0.5f
        val originY = (h - figH) * 0.5f

        // Subtle obsidian studio radial spotlight behind the anatomical figure
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1F2633).copy(alpha = 0.72f),
                    Color(0xFF10131A).copy(alpha = 0.35f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.44f),
                radius = maxOf(figW * 0.95f, figH * 0.58f)
            )
        )

        // Subtle anatomical vertical centerline axis
        drawLine(
            color = Color.White.copy(alpha = 0.06f),
            start = Offset(originX + figW * 0.5f, originY + figH * 0.02f),
            end = Offset(originX + figW * 0.5f, originY + figH * 0.96f),
            strokeWidth = 1.5f
        )

        // Full sculpted athletic body silhouette base
        val bodyPath = buildSmoothClosedPath(
            AnatomicalMuscleMapModel.bodySilhouette,
            originX,
            originY,
            figW,
            figH
        )
        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF282E3A),
                    Color(0xFF1E232D),
                    Color(0xFF171B24)
                ),
                startY = originY,
                endY = originY + figH
            )
        )
        drawPath(
            path = bodyPath,
            color = Color(0xFF475266).copy(alpha = 0.85f),
            style = Stroke(width = 2.2f, join = StrokeJoin.Round)
        )

        // Subtle facial / head / anatomical landmark lines
        drawAnatomicalLandmarks(showFront, originX, originY, figW, figH)

        // Draw every sculpted muscle group polygon
        polygons.forEach { poly ->
            val stat = statsByName[poly.muscleName]
            val ratio = if (stat != null && stat.plannedWeeklySets > 0.0) {
                (stat.effectiveSets7d / stat.plannedWeeklySets).toFloat().coerceIn(0f, 1.25f)
            } else if ((stat?.effectiveSets7d ?: 0.0) > 0.0) {
                0.7f
            } else 0f

            val isSelected = selectedMuscle == poly.muscleName
            val isPriority = stat?.isAestheticPriority == true

            val fillColor = when {
                ratio >= 0.85f -> goldColor.copy(alpha = 0.90f)
                ratio >= 0.45f -> accentColor.copy(alpha = 0.78f)
                ratio > 0f -> accentColor.copy(alpha = 0.44f)
                else -> baseSurfaceColor.copy(alpha = 0.82f)
            }
            val topHighlight = when {
                ratio >= 0.85f -> Color(0xFFFFD88A).copy(alpha = 0.35f)
                ratio > 0f -> Color(0xFF93C5FD).copy(alpha = 0.24f)
                else -> Color.White.copy(alpha = 0.07f)
            }

            val path = buildSmoothClosedPath(poly.points, originX, originY, figW, figH)

            // Soft glow halo behind selected muscle
            if (isSelected) {
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.28f),
                    style = Stroke(width = 9f, join = StrokeJoin.Round)
                )
            }

            drawPath(path = path, color = fillColor)
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(topHighlight, Color.Transparent),
                    startY = originY + (poly.points.minOf { it.y } * figH),
                    endY = originY + (poly.points.maxOf { it.y } * figH)
                )
            )

            // Subtle muscle-fiber contour line inside each belly
            if (poly.fiberStart != null && poly.fiberEnd != null) {
                drawLine(
                    color = if (ratio > 0f) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f),
                    start = Offset(originX + poly.fiberStart.x * figW, originY + poly.fiberStart.y * figH),
                    end = Offset(originX + poly.fiberEnd.x * figW, originY + poly.fiberEnd.y * figH),
                    strokeWidth = 1.4f,
                    cap = StrokeCap.Round
                )
            }

            // Crisp contour outline (White = Selected, Amber = V-Taper Priority, Slate = Default)
            drawPath(
                path = path,
                color = when {
                    isSelected -> Color.White
                    isPriority -> goldColor.copy(alpha = 0.90f)
                    ratio > 0f -> Color.White.copy(alpha = 0.32f)
                    else -> Color(0xFF556075).copy(alpha = 0.65f)
                },
                style = Stroke(
                    width = when {
                        isSelected -> 4.2f
                        isPriority -> 2.4f
                        else -> 1.5f
                    },
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

private fun DrawScope.drawAnatomicalLandmarks(
    showFront: Boolean,
    originX: Float,
    originY: Float,
    figW: Float,
    figH: Float
) {
    val lineColor = Color.White.copy(alpha = 0.12f)
    if (showFront) {
        // Clavicle V-line
        drawLine(
            color = lineColor,
            start = Offset(originX + figW * 0.50f, originY + figH * 0.184f),
            end = Offset(originX + figW * 0.34f, originY + figH * 0.194f),
            strokeWidth = 1.6f
        )
        drawLine(
            color = lineColor,
            start = Offset(originX + figW * 0.50f, originY + figH * 0.184f),
            end = Offset(originX + figW * 0.66f, originY + figH * 0.194f),
            strokeWidth = 1.6f
        )
        // Subtle 6-pack tendinous intersections on rectus abdominis
        listOf(0.375f, 0.422f, 0.468f).forEach { yFrac ->
            drawLine(
                color = Color.Black.copy(alpha = 0.24f),
                start = Offset(originX + figW * 0.432f, originY + figH * yFrac),
                end = Offset(originX + figW * 0.568f, originY + figH * yFrac),
                strokeWidth = 1.5f
            )
        }
        // Knee patella subtle arcs
        drawCircle(
            color = lineColor,
            radius = figW * 0.028f,
            center = Offset(originX + figW * 0.412f, originY + figH * 0.734f),
            style = Stroke(width = 1.3f)
        )
        drawCircle(
            color = lineColor,
            radius = figW * 0.028f,
            center = Offset(originX + figW * 0.588f, originY + figH * 0.734f),
            style = Stroke(width = 1.3f)
        )
    } else {
        // Spine groove & scapular ridge
        drawLine(
            color = Color.Black.copy(alpha = 0.28f),
            start = Offset(originX + figW * 0.50f, originY + figH * 0.16f),
            end = Offset(originX + figW * 0.50f, originY + figH * 0.48f),
            strokeWidth = 2.0f
        )
    }
}

/**
 * Compact miniature anatomical silhouette badge used on Exercise Library cards (for non-3D exercises)
 * and Training Program split cards (Push / Pull / Legs / Recovery) to replace generic dumbbell icons
 * with scannable anatomical muscle highlighting.
 */
@Composable
fun MiniAnatomicalRegionBadge(
    highlightedMuscles: Set<String>,
    showFront: Boolean = true,
    highlightColor: Color = Exercise3DMusclePalette.PrimaryAmber,
    secondaryColor: Color = Exercise3DMusclePalette.SecondaryBlue,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val polygons = AnatomicalMuscleMapModel.polygonsFor(showFront)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF12161E))
            .border(1.dp, highlightColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val figH = h * 0.90f
            val figW = minOf(w * 0.88f, figH * 0.62f)
            val ox = (w - figW) * 0.5f
            val oy = (h - figH) * 0.5f

            val bodyPath = buildSmoothClosedPath(
                AnatomicalMuscleMapModel.bodySilhouette,
                ox,
                oy,
                figW,
                figH
            )
            drawPath(bodyPath, color = Color(0xFF232936))
            drawPath(bodyPath, color = Color(0xFF475266).copy(alpha = 0.7f), style = Stroke(width = 1.1f))

            polygons.forEach { poly ->
                val isPrimary = poly.muscleName in highlightedMuscles
                if (isPrimary) {
                    val p = buildSmoothClosedPath(poly.points, ox, oy, figW, figH)
                    drawPath(p, color = highlightColor.copy(alpha = 0.92f))
                } else if (highlightedMuscles.isEmpty()) {
                    val p = buildSmoothClosedPath(poly.points, ox, oy, figW, figH)
                    drawPath(p, color = secondaryColor.copy(alpha = 0.30f))
                }
            }
        }
    }
}

/**
 * Resolves which anatomical side and muscles to illuminate on [MiniAnatomicalRegionBadge]
 * from an exercise's primary muscle or a workout template title.
 */
fun resolveAnatomicalBadgeTarget(label: String): Pair<Boolean, Set<String>> {
    val norm = label.trim().lowercase()
    return when {
        norm.contains("push") -> true to setOf("Upper Chest", "Chest", "Front Delts", "Lateral Delts")
        norm.contains("pull") -> false to setOf("Lats", "Upper Back", "Traps", "Rear Delts")
        norm.contains("leg") || norm.contains("lower") -> true to setOf("Quads", "Calves")
        norm.contains("upper chest") || norm.contains("incline") -> true to setOf("Upper Chest", "Chest", "Front Delts")
        norm.contains("chest") || norm.contains("pec") || norm.contains("dip") -> true to setOf("Chest", "Upper Chest")
        norm.contains("rear delt") || norm.contains("face pull") -> false to setOf("Rear Delts", "Upper Back")
        norm.contains("lateral delt") || norm.contains("side delt") -> true to setOf("Lateral Delts", "Front Delts")
        norm.contains("front delt") || norm.contains("shoulder") || norm.contains("overhead") -> true to setOf("Front Delts", "Lateral Delts")
        norm.contains("lat") || norm.contains("pull-up") || norm.contains("pulldown") -> false to setOf("Lats", "Upper Back")
        norm.contains("upper back") || norm.contains("row") || norm.contains("mid back") -> false to setOf("Upper Back", "Lats", "Traps")
        norm.contains("trap") || norm.contains("shrug") -> false to setOf("Traps")
        norm.contains("tricep") -> false to setOf("Triceps")
        norm.contains("bicep") || norm.contains("curl") -> true to setOf("Biceps", "Forearms")
        norm.contains("forearm") -> true to setOf("Forearms")
        norm.contains("abs") || norm.contains("core") || norm.contains("plank") -> true to setOf("Abs")
        norm.contains("hamstring") || norm.contains("rdl") || norm.contains("hinge") -> false to setOf("Hamstrings", "Glutes")
        norm.contains("glute") -> false to setOf("Glutes", "Hamstrings")
        norm.contains("quad") || norm.contains("squat") || norm.contains("lunge") -> true to setOf("Quads")
        norm.contains("calv") || norm.contains("calf") -> false to setOf("Calves")
        else -> true to setOf("Upper Chest", "Abs", "Quads")
    }
}
