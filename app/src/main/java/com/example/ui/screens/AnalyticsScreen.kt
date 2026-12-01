package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CurrencyCode
import com.example.data.FolioFormatters
import com.example.data.Holding
import com.example.ui.components.AllocationDonutCard
import com.example.ui.components.GoalProgressBar
import com.example.ui.components.ReturnPill
import com.example.ui.theme.FolioMonoStyles
import com.example.ui.theme.LocalFolioColors
import com.example.viewmodel.FolioUiState

@Composable
fun AnalyticsScreen(
    state: FolioUiState,
    onSelectFolio: (String) -> Unit,
    onHoldingClick: (Holding) -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val currency = state.displayCurrency

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "insights_header") {
            Column {
                Text(
                    text = stringResource(R.string.insights_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = state.activeFolio?.name ?: "Combined across all ${state.folios.size} folios",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (state.scopedHoldings.isEmpty()) {
            item(key = "insights_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Add holdings to unlock insights",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "See asset allocation, sector concentration, projected passive dividend income, and top performers.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // Passive Income Projection Card
        item(key = "income_card") {
            val annual = state.metrics.estimatedAnnualIncome
            val monthly = annual / 12.0
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, folioColors.gold.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(folioColors.goldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = folioColors.gold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.insights_income_projection),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Weighted yield ${FolioFormatters.formatPercent(state.metrics.portfolioYieldPercent, signed = false)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Estimated Monthly",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = FolioFormatters.formatCurrency(monthly, currency),
                                style = FolioMonoStyles.cardAmount,
                                color = folioColors.gain
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Estimated Annual",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = FolioFormatters.formatCurrency(annual, currency),
                                style = FolioMonoStyles.cardAmount,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Allocation Donut
        item(key = "insights_donut") {
            AllocationDonutCard(
                slices = state.allocationSlices,
                totalValue = state.metrics.totalMarketValue,
                currency = currency,
                selectedClass = null,
                onSelectClass = {}
            )
        }

        // Sector Exposure Horizontal Bars
        if (state.sectorBreakdowns.isNotEmpty()) {
            item(key = "sector_exposure") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.insights_sector_exposure),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        state.sectorBreakdowns.forEach { sector ->
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = sector.sector,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${FolioFormatters.formatCompactCurrency(sector.totalValue, currency)} (${FolioFormatters.formatPercent(sector.weightPercent, signed = false)})",
                                        style = FolioMonoStyles.caption,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((sector.weightPercent / 100.0).toFloat().coerceIn(0.02f, 1f))
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Folio Breakdown
        if (state.folioSummaries.isNotEmpty()) {
            item(key = "folios_breakdown_header") {
                Text(
                    text = stringResource(R.string.insights_folios_breakdown),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(state.folioSummaries, key = { it.folio.id }) { summary ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectFolio(summary.folio.id) },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(summary.folio.accentEnum.color)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = summary.folio.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${summary.holdingCount} holding${if (summary.holdingCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = FolioFormatters.formatCurrency(summary.marketValue, summary.folio.currencyEnum),
                                    style = FolioMonoStyles.cardAmount,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ReturnPill(
                                    gainLoss = summary.gainLoss,
                                    gainLossPercent = summary.gainLossPercent,
                                    currency = summary.folio.currencyEnum,
                                    showAmount = false
                                )
                            }
                        }
                        if (summary.folio.targetGoal > 0.0) {
                            GoalProgressBar(
                                currentValue = summary.marketValue,
                                targetGoal = summary.folio.targetGoal,
                                progress = summary.goalProgress,
                                currency = summary.folio.currencyEnum
                            )
                        }
                    }
                }
            }
        }

        // Top Performers
        if (state.topPerformers.isNotEmpty()) {
            item(key = "top_performers") {
                PerformerSectionCard(
                    title = stringResource(R.string.insights_top_performers),
                    holdings = state.topPerformers,
                    currency = currency,
                    onHoldingClick = onHoldingClick
                )
            }
        }

        // Underperformers
        if (state.underPerformers.isNotEmpty()) {
            item(key = "under_performers") {
                PerformerSectionCard(
                    title = stringResource(R.string.insights_needs_attention),
                    holdings = state.underPerformers,
                    currency = currency,
                    onHoldingClick = onHoldingClick
                )
            }
        }

        item(key = "insights_bottom_spacer") {
            Spacer(Modifier.height(88.dp))
        }
    }
}

@Composable
private fun PerformerSectionCard(
    title: String,
    holdings: List<Holding>,
    currency: CurrencyCode,
    onHoldingClick: (Holding) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            holdings.forEach { holding ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onHoldingClick(holding) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = holding.symbol,
                            style = FolioMonoStyles.ticker,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = holding.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    ReturnPill(
                        gainLoss = holding.gainLoss,
                        gainLossPercent = holding.gainLossPercent,
                        currency = currency,
                        showAmount = true
                    )
                }
            }
        }
    }
}
