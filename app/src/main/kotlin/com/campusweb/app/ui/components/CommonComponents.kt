package com.campusweb.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.campusweb.app.domain.model.AttendanceSummary
import com.campusweb.app.domain.model.RiskLevel
import com.campusweb.app.ui.theme.RetroEmerald
import com.campusweb.app.ui.theme.RetroEmeraldDim
import com.campusweb.app.ui.theme.RetroGold
import com.campusweb.app.ui.theme.RetroPanelTrack
import com.campusweb.app.ui.theme.StatusCritical
import com.campusweb.app.ui.theme.StatusCriticalContainer
import com.campusweb.app.ui.theme.StatusSafe
import com.campusweb.app.ui.theme.StatusSafeContainer
import com.campusweb.app.ui.theme.StatusWarning
import com.campusweb.app.ui.theme.StatusWarningContainer
import java.util.Locale

fun riskColors(riskLevel: RiskLevel): Pair<Color, Color> = when (riskLevel) {
    RiskLevel.SAFE -> StatusSafe to StatusSafeContainer
    RiskLevel.WARNING -> StatusWarning to StatusWarningContainer
    RiskLevel.CRITICAL -> StatusCritical to StatusCriticalContainer
}

fun riskIcon(riskLevel: RiskLevel): ImageVector = when (riskLevel) {
    RiskLevel.SAFE -> Icons.Rounded.CheckCircle
    RiskLevel.WARNING -> Icons.Rounded.Warning
    RiskLevel.CRITICAL -> Icons.Rounded.Error
}

fun riskLabel(riskLevel: RiskLevel): String = when (riskLevel) {
    RiskLevel.SAFE -> "Safe"
    RiskLevel.WARNING -> "Watch"
    RiskLevel.CRITICAL -> "Low"
}

fun formatPercent(value: Double): String = String.format(Locale.US, "%.1f%%", value)

fun marginHeadline(summary: AttendanceSummary): String = when {
    summary.conducted == 0 -> "No classes conducted yet"
    summary.classesNeeded > 0 -> "Attend next ${summary.classesNeeded} class(es) for ${summary.minRequiredPercent.toInt()}%"
    summary.safeMargin > 0 -> "Can skip ${summary.safeMargin} class(es) safely"
    else -> "Right on the ${summary.minRequiredPercent.toInt()}% edge — don't miss next"
}

@Composable
fun StatusPill(
    text: String,
    riskLevel: RiskLevel,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = riskColors(riskLevel)
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = riskIcon(riskLevel),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Smooth bubbly gradient circular attendance ring with soft rounded caps and glowing bead.
 */
@Composable
fun AttendanceProgressRing(
    percentage: Double,
    riskLevel: RiskLevel,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    strokeWidth: Dp = 11.dp
) {
    val targetSweep = (percentage.coerceIn(0.0, 100.0) / 100.0 * 360.0).toFloat()
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "bubblyRing"
    )
    val (fg, _) = riskColors(riskLevel)
    val gradientColors = when (riskLevel) {
        RiskLevel.SAFE -> listOf(RetroEmeraldDim, RetroEmerald, RetroGold)
        RiskLevel.WARNING -> listOf(RetroEmerald, RetroGold, Color(0xFFFFA000))
        RiskLevel.CRITICAL -> listOf(StatusCritical.copy(alpha = 0.65f), StatusCritical, RetroGold)
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = RetroPanelTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                brush = Brush.sweepGradient(gradientColors + gradientColors.first()),
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                style = stroke
            )
        }
        Text(
            text = formatPercent(percentage),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = fg
        )
    }
}

/**
 * Smooth bubbly pill attendance bar with emerald/gold gradient and crisp gold threshold marker.
 */
@Composable
fun ThresholdProgressBar(
    percentage: Double,
    thresholdPercent: Double,
    riskLevel: RiskLevel,
    modifier: Modifier = Modifier
) {
    val targetFraction = (percentage / 100.0).toFloat().coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "bubblyThreshold"
    )
    val gradientColors = when (riskLevel) {
        RiskLevel.SAFE -> listOf(RetroEmeraldDim, RetroEmerald, RetroGold)
        RiskLevel.WARNING -> listOf(RetroGold.copy(alpha = 0.8f), RetroGold)
        RiskLevel.CRITICAL -> listOf(StatusCritical.copy(alpha = 0.7f), StatusCritical)
    }
    val thresholdFraction = (thresholdPercent / 100.0).toFloat().coerceIn(0.05f, 0.95f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
    ) {
        val barHeight = 10.dp.toPx()
        val barTop = (size.height - barHeight) / 2f
        val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

        drawRoundRect(
            color = RetroPanelTrack,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barHeight),
            cornerRadius = corner
        )

        val fillWidth = (size.width * animatedFraction).coerceAtLeast(if (animatedFraction > 0f) barHeight else 0f)
        if (fillWidth > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(gradientColors, startX = 0f, endX = fillWidth),
                topLeft = Offset(0f, barTop),
                size = Size(fillWidth, barHeight),
                cornerRadius = corner
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.6f),
                radius = barHeight * 0.22f,
                center = Offset(fillWidth - barHeight * 0.4f, barTop + barHeight * 0.42f)
            )
        }

        // Crisp rounded gold minimum threshold marker
        val markerX = size.width * thresholdFraction
        drawLine(
            color = RetroGold,
            start = Offset(markerX, 1.dp.toPx()),
            end = Offset(markerX, size.height - 1.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                BubblyIconBadge(
                    icon = icon,
                    tint = RetroEmerald,
                    size = 30.dp,
                    iconSize = 17.dp
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.AutoAwesome
) {
    BubblyCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BubblyIconBadge(
                icon = icon,
                tint = RetroGold,
                size = 48.dp,
                iconSize = 24.dp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = RetroGold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
