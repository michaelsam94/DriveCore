package tech.softera.drivecore.designsystem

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun SpeedGauge(
    speed: () -> Float,
    limit: Float,
    unit: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalDrivePalette.current
    val animate = LocalShouldAnimate.current
    val target = speed().coerceIn(0f, 240f)
    val shown by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium),
        label = "speed-arc",
    )
    val sweep = if (animate) shown else target
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(280.dp).semantics {
            stateDescription = "${target.roundToInt()} $unit"
            liveRegion = LiveRegionMode.Polite
        }) {
            val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = palette.outline,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = stroke,
                topLeft = Offset(24.dp.toPx(), 24.dp.toPx()),
                size = Size(size.width - 48.dp.toPx(), size.height - 48.dp.toPx()),
            )
            drawArc(
                color = palette.brand400,
                startAngle = 135f,
                sweepAngle = 270f * (sweep / 240f),
                useCenter = false,
                style = stroke,
                topLeft = Offset(24.dp.toPx(), 24.dp.toPx()),
                size = Size(size.width - 48.dp.toPx(), size.height - 48.dp.toPx()),
            )
            val limitSweep = 270f * (limit.coerceIn(0f, 240f) / 240f)
            val angle = Math.toRadians((135.0 + limitSweep))
            val radius = size.minDimension / 2f - 24.dp.toPx()
            val cx = center.x + (kotlin.math.cos(angle) * radius).toFloat()
            val cy = center.y + (kotlin.math.sin(angle) * radius).toFloat()
            drawCircle(palette.warning, radius = 5.dp.toPx(), center = Offset(cx, cy))
        }
        Text(target.roundToInt().toString(), style = androidx.compose.material3.MaterialTheme.typography.displayLarge, color = palette.brand400)
        Text(unit, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun PowerMeter(powerKw: () -> Float, modifier: Modifier = Modifier) {
    val palette = LocalDrivePalette.current
    val value = powerKw()
    Column(modifier.fillMaxWidth()) {
        Text("POWER", style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val mid = size.width / 2f
            drawLine(palette.outline, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = 10.dp.toPx(), cap = StrokeCap.Round)
            val span = (value.coerceIn(-150f, 150f) / 150f) * mid
            val color = if (value < 0f) palette.regen else palette.brand400
            drawLine(color, Offset(mid, center.y), Offset(mid + span, center.y), strokeWidth = 10.dp.toPx(), cap = StrokeCap.Round)
        }
        Text("${value.roundToInt()} kW", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
    }
}

@Composable
fun SocRing(soc: () -> Float, rangeText: String, modifier: Modifier = Modifier) {
    val palette = LocalDrivePalette.current
    val value = soc().coerceIn(0f, 100f)
    val color = when {
        value < 5f -> palette.error
        value < 15f -> palette.warning
        else -> palette.success
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(140.dp)) {
            drawArc(palette.outline, 0f, 360f, false, style = Stroke(10.dp.toPx()))
            drawArc(color, -90f, 360f * (value / 100f), false, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
        }
        Text("${value.roundToInt()}%", style = androidx.compose.material3.MaterialTheme.typography.displayMedium)
        Text(rangeText, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun GearSelector(selected: String, modifier: Modifier = Modifier) {
    val palette = LocalDrivePalette.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        listOf("P", "R", "N", "D").forEach { gear ->
            val active = gear == selected
            Box(
                Modifier.size(TouchTarget.Min).clip(AppShapes.medium).background(if (active) palette.brand400 else palette.surface),
                contentAlignment = Alignment.Center,
            ) {
                Text(gear, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = if (active) palette.background else Neutral600)
            }
        }
    }
}

@Composable
fun ParkedOnlyCard(reason: String, modifier: Modifier = Modifier) {
    val palette = LocalDrivePalette.current
    Column(
        modifier.fillMaxWidth().clip(AppShapes.medium).background(palette.surface).border(1.dp, palette.outline, AppShapes.medium).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text("Available when parked", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
        Text(reason, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun AlertBanner(title: String, body: String, critical: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalDrivePalette.current
    val color = if (critical) palette.error else palette.warning
    Column(modifier.fillMaxWidth().background(color).padding(Spacing.lg)) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = Neutral950)
        Text(body, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = Neutral950)
    }
}

@Composable
fun EmptyState(title: String, action: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(Spacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(action, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}
