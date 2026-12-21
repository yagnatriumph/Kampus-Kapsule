package com.campusweb.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.campusweb.app.ui.theme.MidnightAvatarBorder
import com.campusweb.app.ui.theme.MidnightAvatarEnd
import com.campusweb.app.ui.theme.MidnightBg
import com.campusweb.app.ui.theme.MidnightCardBorder
import com.campusweb.app.ui.theme.MidnightCardEnd
import com.campusweb.app.ui.theme.MidnightCardStart
import com.campusweb.app.ui.theme.MidnightCrimson
import com.campusweb.app.ui.theme.MidnightCrimsonBright
import com.campusweb.app.ui.theme.MidnightCrimsonDeep
import com.campusweb.app.ui.theme.MidnightCrimsonFillEnd
import com.campusweb.app.ui.theme.MidnightCrimsonFillStart
import com.campusweb.app.ui.theme.MidnightEyebrow
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightHeroStart
import com.campusweb.app.ui.theme.MidnightMuted
import com.campusweb.app.ui.theme.MidnightPillBg
import com.campusweb.app.ui.theme.MidnightPillText
import com.campusweb.app.ui.theme.MidnightTrack
import com.campusweb.app.ui.theme.MidnightWhite
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private data class SnowSeed(val xFrac: Float, val speed: Float, val phase: Float, val radiusDp: Float, val isStar: Boolean)
private data class GlitterSeed(val xFrac: Float, val yFrac: Float, val phase: Float)

/**
 * Exact KAMPUS KAPSULE — Midnight Edition atmospheric backdrop:
 * deep #080809 canvas, radial crimson nebula glows, animated falling snowflakes,
 * and pulsing crimson glitter specks.
 */
@Composable
fun BubblyEmeraldBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val snowSeeds = remember {
        List(32) { i ->
            SnowSeed(
                xFrac = ((i * 37) % 100) / 100f,
                speed = 0.65f + ((i * 19) % 10) * 0.08f,
                phase = ((i * 53) % 100) / 100f,
                radiusDp = 1.1f + (i % 4) * 0.55f,
                isStar = i % 6 == 0
            )
        }
    }
    val glitterSeeds = remember {
        List(18) { i ->
            GlitterSeed(
                xFrac = ((i * 43 + 11) % 96) / 100f + 0.02f,
                yFrac = ((i * 29 + 7) % 92) / 100f + 0.04f,
                phase = ((i * 31) % 100) / 100f
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "midnightAmbient")
    val snowProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 16_000, easing = LinearEasing)),
        label = "snowFall"
    )
    val glitterPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 4_200, easing = LinearEasing), RepeatMode.Restart),
        label = "glitterGlow"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Top-right crimson ambient nebula (#8f17252b)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3D8F1725), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.10f),
                    radius = size.width * 0.68f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.10f),
                radius = size.width * 0.68f
            )
            // Bottom-left crimson mist (#59101b18)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x2B59101B), Color.Transparent),
                    center = Offset(size.width * 0.05f, size.height * 0.78f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.05f, size.height * 0.78f),
                radius = size.width * 0.65f
            )

            // Falling snowflakes
            snowSeeds.forEach { seed ->
                val t = (snowProgress * seed.speed + seed.phase) % 1f
                val x = (size.width * seed.xFrac + t * 34.dp.toPx()) % size.width
                val y = t * (size.height + 24.dp.toPx()) - 12.dp.toPx()
                val alpha = (1f - t) * 0.45f
                val r = seed.radiusDp.dp.toPx()
                if (seed.isStar) {
                    drawLine(
                        color = Color.White.copy(alpha = alpha),
                        start = Offset(x - r * 1.4f, y),
                        end = Offset(x + r * 1.4f, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = alpha),
                        start = Offset(x, y - r * 1.4f),
                        end = Offset(x, y + r * 1.4f),
                        strokeWidth = 1.dp.toPx()
                    )
                } else {
                    drawCircle(color = Color.White.copy(alpha = alpha), radius = r, center = Offset(x, y))
                }
            }

            // Pulsing crimson glitter specks
            glitterSeeds.forEach { g ->
                val wave = 0.5f + 0.5f * sin(glitterPhase + g.phase * 6.28f)
                val alpha = 0.14f + wave * 0.72f
                val r = (1.1f + wave * 1.5f).dp.toPx()
                val c = Offset(size.width * g.xFrac, size.height * g.yFrac)
                drawCircle(color = MidnightCrimson.copy(alpha = alpha * 0.35f), radius = r * 3.1f, center = c)
                drawCircle(color = MidnightCrimsonBright.copy(alpha = alpha), radius = r, center = c)
            }
        }
        CompositionLocalProvider(LocalContentColor provides MidnightWhite) {
            content()
        }
    }
}

/**
 * Midnight Edition top header bar: Hamburger | KAMPUS KAPSULE | Circular Crimson Avatar.
 */
@Composable
fun MidnightHeaderBar(
    initials: String,
    onOpenDrawer: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    avatarContent: (@Composable () -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenDrawer()
            },
            modifier = Modifier.size(42.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = "Open menu",
                tint = MidnightWhite,
                modifier = Modifier.size(25.dp)
            )
        }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = MidnightWhite)) { append("KAMPUS ") }
                withStyle(SpanStyle(color = MidnightCrimson)) { append("KAPSULE") }
            },
            fontSize = 25.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.6.sp,
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(MidnightCrimsonBright, MidnightAvatarEnd)))
                .border(1.2.dp, MidnightAvatarBorder, CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenProfile()
                },
            contentAlignment = Alignment.Center
        ) {
            if (avatarContent != null) {
                avatarContent()
            } else {
                Text(
                    text = initials,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MidnightWhite
                )
            }
        }
    }
}

@Composable
fun MidnightEyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        fontSize = 10.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 2.sp,
        color = MidnightEyebrow,
        modifier = modifier
    )
}

@Composable
fun MidnightPill(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MidnightPillText,
    bgColor: Color = MidnightPillBg
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
fun MidnightActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (enabled) Brush.linearGradient(listOf(MidnightCrimsonBright, MidnightCrimsonDeep))
                else Brush.linearGradient(listOf(MidnightTrack, MidnightTrack))
            )
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (enabled) MidnightWhite else MidnightMuted
        )
    }
}

@Composable
fun MidnightHeroCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(MidnightHeroStart, MidnightCardEnd)
                )
            )
            .border(1.dp, MidnightHeroBorder, shape)
            .then(
                if (onClick != null) Modifier.clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                } else Modifier
            )
    ) {
        CompositionLocalProvider(LocalContentColor provides MidnightWhite) {
            content()
        }
    }
}

/**
 * Midnight Edition card (`linear-gradient(145deg, #19191C, #101012)`, `1dp #2B2B30`, `16dp` radius).
 */
@Composable
fun BubblyCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MidnightCardBorder,
    backgroundColor: Color = Color.Transparent,
    cornerRadius: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(cornerRadius)
    val effectiveBorder = if (borderColor == MidnightCrimsonBright) MidnightHeroBorder else borderColor.copy(alpha = 0.45f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (backgroundColor != Color.Transparent) {
                    Brush.linearGradient(listOf(backgroundColor, MidnightCardEnd))
                } else {
                    Brush.linearGradient(listOf(MidnightCardStart, MidnightCardEnd))
                }
            )
            .border(1.dp, effectiveBorder, shape)
            .then(
                if (onClick != null) Modifier.clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                } else Modifier
            )
    ) {
        CompositionLocalProvider(LocalContentColor provides MidnightWhite) {
            content()
        }
    }
}

@Composable
fun BubblyIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MidnightCrimsonBright,
    containerColor: Color = tint.copy(alpha = 0.14f),
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, tint.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun BubblyIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    size: Dp = 40.dp
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val scale = remember { Animatable(1f) }
    val bg by animateColorAsState(if (active) MidnightHeroStart else MidnightCardStart, tween(160), label = "btnBg")
    val border by animateColorAsState(if (active) MidnightCrimson else MidnightCardBorder, tween(160), label = "btnBorder")
    val tint by animateColorAsState(if (active) MidnightPillText else MidnightWhite, tween(160), label = "btnTint")

    Box(
        modifier = modifier
            .size(size)
            .scale(scale.value)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = contentDescription
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    scale.snapTo(0.86f)
                    scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
fun BubblyToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val haptic = LocalHapticFeedback.current
    val bg by animateColorAsState(if (selected) MidnightCrimson else MidnightCardStart, tween(160), label = "chipBg")
    val border by animateColorAsState(if (selected) MidnightCrimsonBright else MidnightCardBorder, tween(160), label = "chipBorder")
    val contentColor by animateColorAsState(if (selected) MidnightWhite else MidnightMuted, tween(160), label = "chipFg")

    Surface(
        modifier = modifier.clip(CircleShape).clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
            }
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun BubblyMarksBar(
    percentage: Double,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp
) {
    val targetFraction = (percentage / 100.0).toFloat().coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow),
        label = "midnightBarFill"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = MidnightTrack, cornerRadius = corner)
        val fillWidth = (size.width * animatedFraction).coerceAtLeast(if (animatedFraction > 0f) size.height else 0f)
        if (fillWidth > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(MidnightCrimsonFillStart, MidnightCrimsonFillEnd),
                    startX = 0f,
                    endX = fillWidth
                ),
                size = Size(fillWidth, size.height),
                cornerRadius = corner
            )
        }
    }
}

data class AvatarPreset(val start: Color, val end: Color)

val avatarPresets = listOf(
    AvatarPreset(MidnightCrimsonBright, MidnightAvatarEnd),
    AvatarPreset(Color(0xFF9F1239), Color(0xFF3F0716)),
    AvatarPreset(Color(0xFFED2638), Color(0xFF251115)),
    AvatarPreset(Color(0xFF3F3F46), Color(0xFF18181B))
)

@Composable
fun RetroCardFrame(
    modifier: Modifier = Modifier,
    borderColor: Color = MidnightCardBorder,
    @Suppress("UNUSED_PARAMETER") shadowColor: Color = Color.Transparent,
    backgroundColor: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    BubblyCard(
        modifier = modifier,
        borderColor = borderColor,
        backgroundColor = backgroundColor,
        content = content
    )
}
