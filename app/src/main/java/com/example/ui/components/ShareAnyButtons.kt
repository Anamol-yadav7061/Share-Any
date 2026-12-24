package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ShareAnyTokens

val ShareAnyButtonShape = RoundedCornerShape(8.dp)

@Composable
fun ShareAnyPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()

    val baseBg = colors.accent
    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> colors.elevatedBg
            pressed -> baseBg.copy(alpha = 0.80f)
            hovered -> baseBg.copy(alpha = 0.90f)
            else -> baseBg
        },
        animationSpec = tween(120),
        label = "primaryBtnBg",
    )
    val fg = if (enabled) colors.onAccent else colors.mutedText

    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        interactionSource = interaction,
        shape = ShareAnyButtonShape,
        border = if (focused && enabled) BorderStroke(1.5.dp, colors.borderStrong) else null,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            hoveredElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg,
            disabledContainerColor = colors.elevatedBg,
            disabledContentColor = colors.mutedText,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        modifier = modifier
            .height(48.dp)
            .hoverable(interaction),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = fg,
                strokeWidth = 2.dp,
            )
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ShareAnySecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()

    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            pressed -> colors.hoverBg
            hovered -> colors.elevatedBg
            else -> colors.cardBg
        },
        animationSpec = tween(120),
        label = "secBtnBg",
    )
    val borderColor = when {
        !enabled -> colors.border.copy(alpha = 0.5f)
        focused -> colors.accent
        hovered || pressed -> colors.borderStrong
        else -> colors.border
    }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = ShareAnyButtonShape,
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bg,
            contentColor = colors.primaryText,
            disabledContentColor = colors.mutedText,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = modifier
            .height(48.dp)
            .hoverable(interaction),
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = if (enabled) colors.secondaryText else colors.mutedText,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ShareAnyOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            pressed -> colors.hoverBg.copy(alpha = 0.7f)
            hovered -> colors.elevatedBg.copy(alpha = 0.6f)
            else -> Color.Transparent
        },
        animationSpec = tween(120),
        label = "outlineBtnBg",
    )

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = ShareAnyButtonShape,
        border = BorderStroke(1.dp, if (enabled) colors.borderStrong else colors.border.copy(alpha = 0.4f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bg,
            contentColor = if (colors.isDark) colors.primaryText else colors.accent,
            disabledContentColor = colors.mutedText,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = modifier
            .height(48.dp)
            .hoverable(interaction),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ShareAnyDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            pressed -> colors.statusError.copy(alpha = 0.16f)
            hovered -> colors.statusError.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = tween(120),
        label = "dangerBtnBg",
    )

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = ShareAnyButtonShape,
        border = BorderStroke(1.dp, colors.statusError.copy(alpha = if (enabled) 0.55f else 0.25f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bg,
            contentColor = colors.statusError,
            disabledContentColor = colors.mutedText,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = modifier
            .height(48.dp)
            .hoverable(interaction),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ShareAnyGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    TextButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = ShareAnyButtonShape,
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (hovered && enabled) colors.elevatedBg.copy(alpha = 0.6f) else Color.Transparent,
            contentColor = if (colors.isDark) colors.secondaryText else colors.accent,
            disabledContentColor = colors.mutedText,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .hoverable(interaction),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Consistent 48dp square icon button with subtle bordered surface hover & badge dot support.
 */
@Composable
fun ShareAnyIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlined: Boolean = false,
    badgeCount: Int = 0,
    tint: Color? = null,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            pressed -> colors.hoverBg
            hovered -> colors.elevatedBg
            outlined -> colors.cardBg
            else -> Color.Transparent
        },
        animationSpec = tween(120),
        label = "iconBtnBg",
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(ShareAnyButtonShape)
            .background(bg)
            .then(
                if (outlined) {
                    Modifier.border(
                        1.dp,
                        if (hovered || pressed) colors.borderStrong else colors.border,
                        ShareAnyButtonShape,
                    )
                } else Modifier,
            )
            .hoverable(interaction)
            .clickable(enabled = enabled, interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> colors.mutedText
                tint != null -> tint
                else -> colors.primaryText
            },
            modifier = Modifier.size(20.dp),
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "9" else "$badgeCount",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.onAccent,
                )
            }
        }
    }
}

@Composable
fun ShareAnySegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    Row(
        modifier = modifier
            .clip(ShareAnyButtonShape)
            .background(colors.secondaryBg)
            .border(1.dp, colors.border, ShareAnyButtonShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        tabs.forEachIndexed { idx, label ->
            val selected = selectedIndex == idx
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val bg by animateColorAsState(
                targetValue = when {
                    selected -> colors.accent
                    hovered -> colors.elevatedBg
                    else -> Color.Transparent
                },
                animationSpec = tween(140),
                label = "tabBg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
                    .hoverable(interaction)
                    .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple()) { onSelect(idx) }
                    .alpha(if (selected) 1f else 0.92f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (selected) colors.onAccent else colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }
}
