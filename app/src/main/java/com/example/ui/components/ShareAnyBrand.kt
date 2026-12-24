package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ShareAnyTokens

/**
 * Custom scalable SHARE ANY interlocking S-arrow glyph.
 * Strictly monochrome silver/white in Dark Mode and brand blue in Light Mode.
 */
@Composable
fun ShareAnyLogoGlyph(
    size: Dp = 28.dp,
    tint: Color? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    val mainColor = tint ?: if (colors.isDark) colors.primaryText else colors.accent
    val secondaryColor = if (tint != null) {
        tint.copy(alpha = 0.72f)
    } else if (colors.isDark) {
        colors.secondaryText
    } else {
        colors.progressFill.copy(alpha = 0.80f)
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "SHARE ANY logo" },
    ) {
        val w = this.size.width
        val h = this.size.height

        // Upper forward-right directional S-arm
        val topArm = Path().apply {
            moveTo(w * 0.16f, h * 0.42f)
            lineTo(w * 0.28f, h * 0.18f)
            lineTo(w * 0.68f, h * 0.18f)
            lineTo(w * 0.68f, h * 0.08f)
            lineTo(w * 0.90f, h * 0.28f)
            lineTo(w * 0.68f, h * 0.48f)
            lineTo(w * 0.68f, h * 0.36f)
            lineTo(w * 0.37f, h * 0.36f)
            lineTo(w * 0.30f, h * 0.49f)
            close()
        }
        drawPath(path = topArm, color = mainColor)

        // Lower return-left directional S-arm
        val bottomArm = Path().apply {
            moveTo(w * 0.84f, h * 0.58f)
            lineTo(w * 0.72f, h * 0.82f)
            lineTo(w * 0.32f, h * 0.82f)
            lineTo(w * 0.32f, h * 0.92f)
            lineTo(w * 0.10f, h * 0.72f)
            lineTo(w * 0.32f, h * 0.52f)
            lineTo(w * 0.32f, h * 0.64f)
            lineTo(w * 0.63f, h * 0.64f)
            lineTo(w * 0.70f, h * 0.51f)
            close()
        }
        drawPath(path = bottomArm, color = secondaryColor)
    }
}

/**
 * Brand app tile featuring the interlocking S-arrow glyph inside a refined rounded badge.
 */
@Composable
fun ShareAnyLogoBadge(
    badgeSize: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(shape)
            .background(if (colors.isDark) colors.elevatedBg else colors.accentContainer)
            .border(1.dp, if (colors.isDark) colors.borderStrong else colors.accent.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center,
    ) {
        ShareAnyLogoGlyph(size = badgeSize * 0.68f)
    }
}

@Composable
fun ShareAnyBrandHeader(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = ShareAnyTokens.colors
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        ShareAnyLogoBadge(badgeSize = if (compact) 28.dp else 32.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            text = "SHARE ANY",
            style = (if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium).copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            ),
            color = colors.primaryText,
        )
    }
}

/**
 * Clean geometric cross-device & folder emblem for the Desktop/Tablet Hero banner.
 * Adapts automatically to pure monochrome Dark Mode and blue-accented Light Mode.
 */
@Composable
fun ShareAnyHeroArtwork(
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val lineColor = if (colors.isDark) colors.borderStrong else colors.accent.copy(alpha = 0.22f)
        val surfaceFill = if (colors.isDark) colors.elevatedBg else Color.White
        val backFill = if (colors.isDark) colors.secondaryBg else colors.accentContainer
        val strokeColor = if (colors.isDark) colors.borderStrong else colors.accent.copy(alpha = 0.35f)
        val glyphTint = if (colors.isDark) colors.primaryText else colors.accent

        // Subtle orbital transfer arcs (minimal, zero neon)
        drawCircle(
            color = lineColor,
            radius = h * 0.48f,
            center = Offset(w * 0.48f, h * 0.52f),
            style = Stroke(width = 1.5f),
        )
        drawCircle(
            color = lineColor.copy(alpha = 0.45f),
            radius = h * 0.64f,
            center = Offset(w * 0.48f, h * 0.52f),
            style = Stroke(width = 1f),
        )

        // Minimalist laptop silhouette on right
        val laptopW = w * 0.54f
        val laptopH = h * 0.56f
        val lx = w * 0.14f
        val ly = h * 0.18f
        drawRoundRect(
            color = backFill,
            topLeft = Offset(lx, ly),
            size = Size(laptopW, laptopH),
            cornerRadius = CornerRadius(10f, 10f),
        )
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(lx, ly),
            size = Size(laptopW, laptopH),
            cornerRadius = CornerRadius(10f, 10f),
            style = Stroke(width = 1.8f),
        )
        // Base bar
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(lx - w * 0.05f, ly + laptopH + 4f),
            size = Size(laptopW + w * 0.10f, h * 0.055f),
            cornerRadius = CornerRadius(6f, 6f),
        )

        // Subtle transfer glyph inside laptop screen
        val cx = lx + laptopW * 0.5f
        val cy = ly + laptopH * 0.5f
        val armW = laptopW * 0.24f
        val arrowPath = Path().apply {
            moveTo(cx - armW, cy - armW * 0.35f)
            lineTo(cx + armW * 0.65f, cy - armW * 0.35f)
            moveTo(cx + armW * 0.32f, cy - armW * 0.72f)
            lineTo(cx + armW * 0.72f, cy - armW * 0.35f)
            lineTo(cx + armW * 0.32f, cy + armW * 0.02f)

            moveTo(cx + armW, cy + armW * 0.35f)
            lineTo(cx - armW * 0.65f, cy + armW * 0.35f)
            moveTo(cx - armW * 0.32f, cy - armW * 0.02f)
            lineTo(cx - armW * 0.72f, cy + armW * 0.35f)
            lineTo(cx - armW * 0.32f, cy + armW * 0.72f)
        }
        drawPath(
            path = arrowPath,
            color = glyphTint.copy(alpha = 0.85f),
            style = Stroke(width = 3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Overlapping crisp phone frame on bottom-right
        val phoneW = w * 0.25f
        val phoneH = h * 0.56f
        val px = w * 0.62f
        val py = h * 0.30f
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(surfaceFill, backFill)),
            topLeft = Offset(px, py),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
            color = if (colors.isDark) colors.primaryText.copy(alpha = 0.45f) else colors.accent.copy(alpha = 0.55f),
            topLeft = Offset(px, py),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 2f),
        )
        // Small check bar inside phone
        drawRoundRect(
            color = glyphTint,
            topLeft = Offset(px + phoneW * 0.28f, py + phoneH * 0.42f),
            size = Size(phoneW * 0.44f, phoneH * 0.06f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(px + phoneW * 0.22f, py + phoneH * 0.55f),
            size = Size(phoneW * 0.56f, phoneH * 0.045f),
            cornerRadius = CornerRadius(3f, 3f),
        )
    }
}
