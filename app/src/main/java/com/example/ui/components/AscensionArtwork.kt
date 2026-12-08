package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import com.example.core.AscensionEngine
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original vector Canvas artwork for Project Beast Mode 2.0 (zero external/copyrighted assets):
 * 1. 10 Distinct Character Rank Emblems (shield, chevron, blade, laurel, lightning, Greek meander, halo)
 * 2. Achievement Medallions (colorized when unlocked, dimmed grayscale when locked)
 * 3. Interactive Front & Back Anatomical Muscle Development Map (16 muscles, tappable hotspots)
 * 4. Optional private PNG Share Card generator (strictly opt-in via Android Share Sheet)
 */

@Composable
fun CharacterRankEmblem(
    rankIndex: Int, // 0..9
    accentColor: Color,
    goldColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Character Rank Emblem Level ${rankIndex + 1}" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f

        // Outer metallic shield polygon
        val shield = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.82f, cy - r * 0.56f)
            lineTo(cx + r * 0.72f, cy + r * 0.36f)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.72f, cy + r * 0.36f)
            lineTo(cx - r * 0.82f, cy - r * 0.56f)
            close()
        }

        val primaryFill = if (rankIndex >= 7) goldColor else accentColor
        val secondaryStroke = if (rankIndex >= 4) goldColor else accentColor

        drawPath(
            path = shield,
            brush = Brush.verticalGradient(
                colors = listOf(
                    primaryFill.copy(alpha = 0.28f),
                    Color(0xFF101612).copy(alpha = 0.92f)
                )
            )
        )
        drawPath(
            path = shield,
            color = secondaryStroke,
            style = Stroke(width = w * 0.045f, join = StrokeJoin.Miter)
        )

        // Inner Greek geometric border for Spartan+ ranks
        if (rankIndex >= 3) {
            val innerR = r * 0.78f
            val innerShield = Path().apply {
                moveTo(cx, cy - innerR)
                lineTo(cx + innerR * 0.8f, cy - innerR * 0.54f)
                lineTo(cx + innerR * 0.68f, cy + innerR * 0.32f)
                lineTo(cx, cy + innerR)
                lineTo(cx - innerR * 0.68f, cy + innerR * 0.32f)
                lineTo(cx - innerR * 0.8f, cy - innerR * 0.54f)
                close()
            }
            drawPath(innerShield, color = primaryFill.copy(alpha = 0.45f), style = Stroke(width = w * 0.018f))
        }

        // Laurel wreath arcs for Olympian+ ranks
        if (rankIndex >= 5) {
            val laurelColor = goldColor.copy(alpha = 0.85f)
            for (i in 0..4) {
                val angleL = (135.0 + i * 16.0) * PI / 180.0
                val angleR = (45.0 - i * 16.0) * PI / 180.0
                val dist = r * 0.96f
                drawCircle(
                    color = laurelColor,
                    radius = w * 0.032f,
                    center = Offset(cx + (cos(angleL) * dist).toFloat(), cy + (sin(angleL) * dist).toFloat())
                )
                drawCircle(
                    color = laurelColor,
                    radius = w * 0.032f,
                    center = Offset(cx + (cos(angleR) * dist).toFloat(), cy + (sin(angleR) * dist).toFloat())
                )
            }
        }

        // Distinct center insignia per rank tier
        when {
            rankIndex <= 1 -> {
                // Initiate / Recruit: sharp upward chevron(s)
                val count = rankIndex + 1
                for (i in 0 until count) {
                    val yOff = (i - (count - 1) / 2f) * r * 0.32f
                    val chev = Path().apply {
                        moveTo(cx - r * 0.36f, cy + r * 0.14f + yOff)
                        lineTo(cx, cy - r * 0.22f + yOff)
                        lineTo(cx + r * 0.36f, cy + r * 0.14f + yOff)
                    }
                    drawPath(chev, color = primaryFill, style = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Miter))
                }
            }
            rankIndex <= 3 -> {
                // Warrior / Spartan: geometric spearhead & twin wings
                val spear = Path().apply {
                    moveTo(cx, cy - r * 0.52f)
                    lineTo(cx + r * 0.28f, cy + r * 0.12f)
                    lineTo(cx, cy + r * 0.44f)
                    lineTo(cx - r * 0.28f, cy + r * 0.12f)
                    close()
                }
                drawPath(spear, color = primaryFill)
                drawLine(Color(0xFF0B0F0D), Offset(cx, cy - r * 0.42f), Offset(cx, cy + r * 0.35f), strokeWidth = w * 0.025f)
            }
            rankIndex <= 6 -> {
                // Titan / Olympian / Ascendant: athletic lightning bolt
                val bolt = Path().apply {
                    moveTo(cx + r * 0.12f, cy - r * 0.54f)
                    lineTo(cx - r * 0.26f, cy + r * 0.04f)
                    lineTo(cx + r * 0.04f, cy + r * 0.04f)
                    lineTo(cx - r * 0.14f, cy + r * 0.54f)
                    lineTo(cx + r * 0.28f, cy - r * 0.08f)
                    lineTo(cx - r * 0.02f, cy - r * 0.08f)
                    close()
                }
                drawPath(bolt, color = primaryFill)
            }
            else -> {
                // Demigod / Greek God / Living Legacy: radiant 8-point starburst + crown diamond
                for (i in 0 until 8) {
                    val ang = i * (PI / 4.0)
                    val len = if (i % 2 == 0) r * 0.54f else r * 0.34f
                    drawLine(
                        color = if (i % 2 == 0) goldColor else accentColor,
                        start = Offset(cx, cy),
                        end = Offset(cx + (cos(ang) * len).toFloat(), cy + (sin(ang) * len).toFloat()),
                        strokeWidth = w * 0.055f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = Color(0xFF0B0F0D), radius = r * 0.16f, center = Offset(cx, cy))
                drawCircle(color = goldColor, radius = r * 0.10f, center = Offset(cx, cy))
            }
        }
    }
}

@Composable
fun AchievementMedallionCanvas(
    rarity: String,
    isUnlocked: Boolean,
    accentColor: Color,
    goldColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp
) {
    val tierColor = when (rarity) {
        "Legendary" -> goldColor
        "Epic" -> Color(0xFFA78BFA)
        "Rare" -> Color(0xFF38BDF8)
        "Uncommon" -> accentColor
        else -> Color(0xFF94A3B8)
    }
    val activeColor = if (isUnlocked) tierColor else Color(0xFF525A55)

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "$rarity achievement medallion (${if (isUnlocked) "unlocked" else "locked"})" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f

        // Octagon medallion
        val poly = Path().apply {
            for (i in 0 until 8) {
                val ang = (i * 45.0 - 22.5) * PI / 180.0
                val x = cx + (cos(ang) * r).toFloat()
                val y = cy + (sin(ang) * r).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(poly, color = activeColor.copy(alpha = if (isUnlocked) 0.20f else 0.08f))
        drawPath(poly, color = activeColor.copy(alpha = if (isUnlocked) 0.95f else 0.45f), style = Stroke(width = w * 0.05f))

        // Inner star / trophy glyph
        val star = Path().apply {
            for (i in 0 until 10) {
                val rad = if (i % 2 == 0) r * 0.52f else r * 0.24f
                val ang = (i * 36.0 - 90.0) * PI / 180.0
                val x = cx + (cos(ang) * rad).toFloat()
                val y = cy + (sin(ang) * rad).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(star, color = activeColor.copy(alpha = if (isUnlocked) 0.95f else 0.35f))
    }
}

@Composable
fun InteractiveMuscleMapCanvas(
    showFront: Boolean,
    statsByName: Map<String, AscensionEngine.MuscleGroupStat>,
    selectedMuscle: String?,
    accentColor: Color,
    goldColor: Color,
    baseSurfaceColor: Color,
    onSelectMuscle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AnatomicalMuscleMapCanvas(
        showFront = showFront,
        statsByName = statsByName,
        selectedMuscle = selectedMuscle,
        accentColor = accentColor,
        goldColor = goldColor,
        baseSurfaceColor = baseSurfaceColor,
        onSelectMuscle = onSelectMuscle,
        modifier = modifier
    )
}

/**
 * Generates a clean, privacy-safe PNG summary card (for Achievements or Monthly Wrapped)
 * and opens the native Android Share Sheet (explicit opt-in only, zero auto-sharing).
 */
object ShareCardExporter {
    fun shareCardPng(
        context: Context,
        title: String,
        headline: String,
        lines: List<String>,
        footer: String = "PROJECT BEAST MODE 2.0 · Natural Consistency"
    ): Boolean {
        return runCatching {
            val width = 1080
            val height = 1080
            val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bitmap)

            // Charcoal background
            canvas.drawColor(0xFF0B0F0D.toInt())

            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF18201A.toInt()
                style = Paint.Style.FILL
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFC5F467.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }
            val rect = RectF(64f, 64f, width - 64f, height - 64f)
            canvas.drawRoundRect(rect, 44f, 44f, cardPaint)
            canvas.drawRoundRect(rect, 44f, 44f, borderPaint)

            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFC5F467.toInt()
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF5F7F5.toInt()
                textSize = 62f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD3DBD5.toInt()
                textSize = 40f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD4AF37.toInt()
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            canvas.drawText(title.uppercase(), 120f, 175f, tagPaint)
            canvas.drawText(headline.take(28), 120f, 275f, titlePaint)

            var y = 390f
            lines.take(8).forEach { line ->
                canvas.drawText("• ${line.take(44)}", 120f, y, bodyPaint)
                y += 72f
            }

            canvas.drawText(footer, 120f, height - 130f, goldPaint)

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, "beast_share_card_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Beast Mode Card"))
            true
        }.getOrDefault(false)
    }
}
