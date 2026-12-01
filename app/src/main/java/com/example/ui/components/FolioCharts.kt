package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssetClass
import com.example.data.CurrencyCode
import com.example.data.FolioFormatters
import com.example.ui.theme.FolioMonoStyles
import com.example.ui.theme.LocalFolioColors
import com.example.viewmodel.AllocationSlice
import kotlin.math.min

@Composable
fun ReturnPill(
    gainLoss: Double,
    gainLossPercent: Double,
    currency: CurrencyCode,
    showAmount: Boolean = true,
    onHeroDarkSurface: Boolean = false
) {
    val folioColors = LocalFolioColors.current
    val isPositive = gainLoss >= 0.0

    val containerColor = when {
        onHeroDarkSurface && isPositive -> Color(0x2E3FD5A7)
        onHeroDarkSurface && !isPositive -> Color(0x33F47266)
        isPositive -> folioColors.gainContainer
        else -> folioColors.lossContainer
    }
    val contentColor = when {
        onHeroDarkSurface && isPositive -> Color(0xFF5AE8BB)
        onHeroDarkSurface && !isPositive -> Color(0xFFFF8F85)
        isPositive -> folioColors.gain
        else -> folioColors.loss
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isPositive) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                contentDescription = if (isPositive) "Positive return" else "Negative return",
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            val label = if (showAmount) {
                "${FolioFormatters.formatCurrency(gainLoss, currency, signed = true)} (${FolioFormatters.formatPercent(gainLossPercent)})"
            } else {
                FolioFormatters.formatPercent(gainLossPercent)
            }
            Text(
                text = label,
                style = FolioMonoStyles.badge,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllocationDonutCard(
    slices: List<AllocationSlice>,
    totalValue: Double,
    currency: CurrencyCode,
    selectedClass: AssetClass?,
    onSelectClass: (AssetClass?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSlice = selectedClass?.let { cls -> slices.firstOrNull { it.assetClass == cls } }
    val sweepProgress by animateFloatAsState(
        targetValue = if (slices.isEmpty()) 0f else 1f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "donutSweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Asset Allocation",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (selectedClass != null) {
                    Text(
                        text = "Clear filter",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectClass(null) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Custom responsive Canvas Donut
                Box(
                    modifier = Modifier.size(132.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = min(size.width, size.height) * 0.16f
                        val diameter = min(size.width, size.height) - strokeWidth
                        val topLeft = Offset(
                            (size.width - diameter) / 2f,
                            (size.height - diameter) / 2f
                        )
                        val arcSize = Size(diameter, diameter)

                        if (slices.isEmpty() || totalValue <= 0.0) {
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                        } else {
                            var startAngle = -90f
                            val gapAngle = if (slices.size > 1) 2.5f else 0f
                            slices.forEach { slice ->
                                val rawSweep = (slice.weightPercent / 100.0 * 360.0).toFloat() * sweepProgress
                                val sweep = (rawSweep - gapAngle).coerceAtLeast(1.5f)
                                val isDimmed = selectedClass != null && selectedClass != slice.assetClass
                                val color = if (isDimmed) {
                                    slice.assetClass.chartColor.copy(alpha = 0.25f)
                                } else {
                                    slice.assetClass.chartColor
                                }
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(
                                        width = if (selectedClass == slice.assetClass) strokeWidth * 1.15f else strokeWidth,
                                        cap = StrokeCap.Butt
                                    )
                                )
                                startAngle += rawSweep
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = activeSlice?.assetClass?.shortLabel ?: "${slices.size} Classes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (activeSlice != null) {
                                FolioFormatters.formatPercent(activeSlice.weightPercent, signed = false)
                            } else {
                                FolioFormatters.formatCompactCurrency(totalValue, currency)
                            },
                            style = FolioMonoStyles.ticker,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                // Tappable Legend
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slices.take(5).forEach { slice ->
                        val isSelected = selectedClass == slice.assetClass
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) slice.assetClass.chartColor.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable { onSelectClass(slice.assetClass) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(slice.assetClass.chartColor)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = slice.assetClass.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = FolioFormatters.formatPercent(slice.weightPercent, signed = false),
                                style = FolioMonoStyles.caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (slices.size > 5) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            slices.drop(5).forEach { extra ->
                                Text(
                                    text = "${extra.assetClass.shortLabel} ${FolioFormatters.formatPercent(extra.weightPercent, signed = false)}",
                                    style = FolioMonoStyles.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onSelectClass(extra.assetClass) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GoalProgressBar(
    currentValue: Double,
    targetGoal: Double,
    progress: Float,
    currency: CurrencyCode,
    onDarkHero: Boolean = false,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "goalProgress"
    )
    val folioColors = LocalFolioColors.current
    val trackColor = if (onDarkHero) Color(0x33FFFFFF) else MaterialTheme.colorScheme.surfaceVariant
    val fillColor = if (onDarkHero) folioColors.gold else MaterialTheme.colorScheme.primary
    val primaryText = if (onDarkHero) folioColors.heroOnSurface else MaterialTheme.colorScheme.onSurface
    val mutedText = if (onDarkHero) folioColors.heroMuted else MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Goal ${FolioFormatters.formatCompactCurrency(targetGoal, currency)}",
                style = MaterialTheme.typography.labelMedium,
                color = mutedText
            )
            Text(
                text = "${(animatedProgress * 100).toInt()}% (${FolioFormatters.formatCompactCurrency(currentValue, currency)})",
                style = FolioMonoStyles.caption,
                color = primaryText
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50))
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fillColor)
            )
        }
    }
}
