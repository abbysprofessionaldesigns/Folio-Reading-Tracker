package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PriceChange
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssetClass
import com.example.data.CurrencyCode
import com.example.data.Folio
import com.example.data.FolioFormatters
import com.example.data.Holding
import com.example.ui.components.AllocationDonutCard
import com.example.ui.components.GoalProgressBar
import com.example.ui.components.ReturnPill
import com.example.ui.theme.FolioMonoStyles
import com.example.ui.theme.LocalFolioColors
import com.example.viewmodel.FolioUiState
import com.example.viewmodel.HoldingSortOption

@Composable
fun OverviewScreen(
    state: FolioUiState,
    onSelectFolio: (String?) -> Unit,
    onCreateFolioClick: () -> Unit,
    onEditFolioClick: (Folio) -> Unit,
    onAddHoldingClick: () -> Unit,
    onLogActivityClick: () -> Unit,
    onUpdatePricesClick: () -> Unit,
    onHoldingClick: (Holding) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleAssetClassFilter: (AssetClass?) -> Unit,
    onSortOptionSelect: (HoldingSortOption) -> Unit,
    onAccountClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    var sortMenuExpanded by remember { mutableStateOf(false) }

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Editorial Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.activeFolio?.name ?: stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.activeFolio != null) {
                            state.activeFolio!!.description.ifBlank {
                                "${state.scopedHoldings.size} position${if (state.scopedHoldings.size == 1) "" else "s"} • ${state.activeFolio!!.currency}"
                            }
                        } else {
                            "${state.folios.size} folio${if (state.folios.size == 1) "" else "s"} • ${state.allHoldings.size} position${if (state.allHoldings.size == 1) "" else "s"}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    state.activeFolio?.let { folio ->
                        IconButton(
                            onClick = { onEditFolioClick(folio) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_active_folio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit active folio",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onAccountClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("account_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = stringResource(R.string.action_account_settings),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        // Error Banner (non-blocking)
        state.errorMessage?.let { errorMsg ->
            item(key = "error_banner") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Multi-Folio Switcher Strip
        item(key = "folio_switcher") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "all_folios_chip") {
                    FilterChip(
                        selected = state.selectedFolioId == null,
                        onClick = { onSelectFolio(null) },
                        label = {
                            Text(
                                text = stringResource(R.string.all_folios),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("chip_all_folios")
                    )
                }
                items(state.folios, key = { it.id }) { folio ->
                    val selected = state.selectedFolioId == folio.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFolio(folio.id) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.onPrimary else folio.accentEnum.color)
                            )
                        },
                        label = {
                            Text(
                                text = folio.name,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("chip_folio_${folio.id}")
                    )
                }
                item(key = "new_folio_chip") {
                    FilterChip(
                        selected = false,
                        onClick = onCreateFolioClick,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.action_new_folio),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        modifier = Modifier.testTag("chip_new_folio")
                    )
                }
            }
        }

        // First-launch Empty State when no folios exist yet
        if (state.folios.isEmpty()) {
            item(key = "empty_first_folio") {
                EmptyFolioHeroCard(
                    onCreateFolioClick = onCreateFolioClick,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            return@LazyColumn
        }

        // Hero Net Worth Card
        item(key = "hero_net_worth") {
            HeroNetWorthCard(
                state = state,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Quick Action Row
        item(key = "quick_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Add,
                    label = stringResource(R.string.action_add_holding),
                    onClick = onAddHoldingClick,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_holding")
                )
                QuickActionTile(
                    icon = Icons.Rounded.ReceiptLong,
                    label = stringResource(R.string.action_log_activity),
                    onClick = onLogActivityClick,
                    accent = folioColors.gold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_log_activity")
                )
                QuickActionTile(
                    icon = Icons.Rounded.PriceChange,
                    label = stringResource(R.string.action_update_prices),
                    onClick = onUpdatePricesClick,
                    accent = folioColors.gain,
                    enabled = state.scopedHoldings.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_update_prices")
                )
            }
        }

        // Asset Allocation Donut Card (when holdings exist)
        if (state.allocationSlices.isNotEmpty()) {
            item(key = "allocation_donut") {
                AllocationDonutCard(
                    slices = state.allocationSlices,
                    totalValue = state.metrics.totalMarketValue,
                    currency = state.displayCurrency,
                    selectedClass = state.selectedAssetClassFilter,
                    onSelectClass = onToggleAssetClassFilter,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // Holdings Header + Search + Sort
        item(key = "holdings_controls") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.your_holdings)} (${state.filteredHoldings.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Box {
                        Surface(
                            onClick = { sortMenuExpanded = true },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.testTag("sort_holdings_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sort,
                                    contentDescription = "Sort holdings",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = state.sortOption.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            HoldingSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            fontWeight = if (option == state.sortOption) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        sortMenuExpanded = false
                                        onSortOptionSelect(option)
                                    }
                                )
                            }
                        }
                    }
                }

                if (state.scopedHoldings.size >= 3 || state.searchQuery.isNotEmpty()) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(stringResource(R.string.search_holdings_hint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_holdings_input")
                    )
                }
            }
        }

        // Holdings List or Empty View
        if (state.filteredHoldings.isEmpty()) {
            item(key = "empty_holdings") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.empty_holdings_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.empty_holdings_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        if (state.selectedAssetClassFilter != null || state.searchQuery.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    onToggleAssetClassFilter(null)
                                    onSearchQueryChange("")
                                }
                            ) {
                                Text("Reset filters")
                            }
                        } else {
                            Button(
                                onClick = onAddHoldingClick,
                                modifier = Modifier.testTag("empty_add_holding_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_add_holding))
                            }
                        }
                    }
                }
            }
        } else {
            items(state.filteredHoldings, key = { it.id }) { holding ->
                val weight = if (state.metrics.totalMarketValue > 0.0) {
                    (holding.marketValue / state.metrics.totalMarketValue) * 100.0
                } else {
                    0.0
                }
                val folioName = if (state.selectedFolioId == null) {
                    state.folios.firstOrNull { it.id == holding.folioId }?.name
                } else {
                    null
                }
                HoldingCard(
                    holding = holding,
                    weightPercent = weight,
                    currency = state.displayCurrency,
                    folioBadge = folioName,
                    onClick = { onHoldingClick(holding) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun HeroNetWorthCard(
    state: FolioUiState,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val metrics = state.metrics
    val currency = state.displayCurrency

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, folioColors.gold.copy(alpha = 0.35f)),
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(folioColors.heroStart, folioColors.heroEnd)
                    )
                )
                .padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.total_net_worth).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.heroMuted
                    )
                    Surface(
                        color = Color(0x26E3B868),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = currency.name,
                            style = FolioMonoStyles.caption,
                            color = Color(0xFFF6EBD7),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = FolioFormatters.formatCurrency(metrics.totalMarketValue, currency),
                    style = FolioMonoStyles.heroBalance,
                    color = folioColors.heroOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("hero_total_value")
                )

                ReturnPill(
                    gainLoss = metrics.totalGainLoss,
                    gainLossPercent = metrics.totalGainLossPercent,
                    currency = currency,
                    showAmount = true,
                    onHeroDarkSurface = true
                )

                HorizontalDivider(color = Color(0x22FFFFFF))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.cost_basis),
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.heroMuted
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = FolioFormatters.formatCurrency(metrics.totalCostBasis, currency),
                            style = FolioMonoStyles.cardAmount,
                            color = folioColors.heroOnSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.est_annual_income),
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.heroMuted
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${FolioFormatters.formatCurrency(metrics.estimatedAnnualIncome, currency)} (${FolioFormatters.formatPercent(metrics.portfolioYieldPercent, signed = false)})",
                            style = FolioMonoStyles.cardAmount,
                            color = Color(0xFFF2D296)
                        )
                    }
                }

                if (metrics.activeTargetGoal > 0.0) {
                    GoalProgressBar(
                        currentValue = metrics.totalMarketValue,
                        targetGoal = metrics.activeTargetGoal,
                        progress = metrics.goalProgress,
                        currency = currency,
                        onDarkHero = true
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    accent: Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (enabled) 0.14f else 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HoldingCard(
    holding: Holding,
    weightPercent: Double,
    currency: CurrencyCode,
    folioBadge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val assetClass = holding.assetClassEnum
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("holding_card_${holding.symbol}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(assetClass.chartColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = holding.symbol.take(4),
                            style = FolioMonoStyles.ticker,
                            color = assetClass.chartColor,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = holding.symbol,
                                style = FolioMonoStyles.ticker,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = assetClass.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (folioBadge != null) {
                                Text(
                                    text = folioBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = holding.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FolioFormatters.formatCurrency(holding.marketValue, currency),
                        style = FolioMonoStyles.cardAmount,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    ReturnPill(
                        gainLoss = holding.gainLoss,
                        gainLossPercent = holding.gainLossPercent,
                        currency = currency,
                        showAmount = false
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${FolioFormatters.formatQuantity(holding.quantity)} @ ${FolioFormatters.formatCurrency(holding.currentPrice, currency)} • Avg ${FolioFormatters.formatCurrency(holding.avgCost, currency)}",
                    style = FolioMonoStyles.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${FolioFormatters.formatPercent(weightPercent, signed = false)} wt",
                    style = FolioMonoStyles.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyFolioHeroCard(
    onCreateFolioClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_folio_1796127497861),
                contentDescription = stringResource(R.string.empty_folio_image_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.empty_folio_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.empty_folio_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onCreateFolioClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("create_first_folio_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Create Your First Folio",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}
