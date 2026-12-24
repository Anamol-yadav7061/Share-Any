package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ShareAnyTokens

/**
 * Crisp custom pill switch matching pure monochrome Dark Mode and blue-accented Light Mode.
 * Reserves a 48dp minimum interactive target.
 */
@Composable
fun ShareAnySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.elevatedBg.copy(alpha = 0.5f)
            checked -> colors.accent
            else -> colors.elevatedBg
        },
        animationSpec = tween(150),
        label = "switchTrack",
    )
    val thumbColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.mutedText
            checked -> colors.onAccent
            else -> colors.secondaryText
        },
        animationSpec = tween(150),
        label = "switchThumb",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "switchThumbOffset",
    )

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 48.dp)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = false, radius = 22.dp),
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 26.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(1.dp, if (checked) colors.accent else colors.borderStrong, CircleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(thumbColor),
            )
        }
    }
}

/**
 * Clean outlined dropdown selector with rotating chevron and hover/focus states.
 */
@Composable
fun <T> ShareAnyDropdown(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ShareAnyTokens.colors
    var expanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(150),
        label = "dropdownChevron",
    )

    Box(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(ShareAnyButtonShape)
                    .background(if (hovered && enabled) colors.elevatedBg else colors.secondaryBg)
                    .border(
                        1.dp,
                        when {
                            expanded -> colors.accent
                            hovered -> colors.borderStrong
                            else -> colors.border
                        },
                        ShareAnyButtonShape,
                    )
                    .hoverable(interaction)
                    .clickable(enabled = enabled) { expanded = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = optionLabel(selected),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (enabled) colors.primaryText else colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Select $label",
                    tint = colors.secondaryText,
                    modifier = Modifier.size(18.dp).rotate(chevronRotation),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.cardBg,
        ) {
            options.forEach { opt ->
                val isSelected = opt == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = optionLabel(opt),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isSelected) (if (colors.isDark) colors.primaryText else colors.accent) else colors.secondaryText,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(opt)
                    },
                )
            }
        }
    }
}

/**
 * Circular ring gauge for Transfer Progress & Storage Status.
 */
@Composable
fun ShareAnyCircularProgress(
    progress: Float,
    primaryLabel: String,
    secondaryLabel: String = "",
    size: Dp = 148.dp,
    strokeWidth: Dp = 10.dp,
    progressColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "ringProgress",
    )
    val trackColor = colors.border
    val activeColor = progressColor ?: colors.progressFill

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (animated > 0.005f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText,
            )
            if (secondaryLabel.isNotBlank()) {
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                )
            }
        }
    }
}

/**
 * Calm concentric radar visual for Mobile Home "Ready to Share" & Nearby Devices discovery.
 */
@Composable
fun ShareAnyRadarRing(
    title: String,
    subtitle: String,
    active: Boolean,
    icon: ImageVector = Icons.Outlined.Wifi,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    val infinite = rememberInfiniteTransition(label = "radarPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseFactor",
    )

    val ringColor = if (colors.isDark) colors.borderStrong else colors.accent.copy(alpha = 0.25f)
    val accentTint = if (colors.isDark) colors.primaryText else colors.accent

    Box(
        modifier = modifier
            .size(210.dp)
            .clip(CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            // Base concentric rings
            drawCircle(color = ringColor.copy(alpha = 0.35f), radius = maxR * 0.94f, center = center, style = Stroke(width = 1.2f))
            drawCircle(color = ringColor.copy(alpha = 0.55f), radius = maxR * 0.72f, center = center, style = Stroke(width = 1.2f))

            // Subtle breathing pulse when server/discovery active
            if (active) {
                val pRadius = maxR * (0.48f + pulse * 0.48f)
                val pAlpha = (1f - pulse) * 0.45f
                drawCircle(color = accentTint.copy(alpha = pAlpha), radius = pRadius, center = center, style = Stroke(width = 2f))
            }

            // Inner soft halo
            drawCircle(
                color = if (colors.isDark) colors.cardBg else colors.accentContainer.copy(alpha = 0.55f),
                radius = maxR * 0.52f,
                center = center,
            )
            drawCircle(
                color = if (colors.isDark) colors.borderStrong else colors.accent.copy(alpha = 0.22f),
                radius = maxR * 0.52f,
                center = center,
                style = Stroke(width = 1.5f),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentTint,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
