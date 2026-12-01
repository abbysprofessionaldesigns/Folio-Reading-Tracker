package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AssetClass
import com.example.data.CurrencyCode
import com.example.data.Folio
import com.example.data.FolioAccent
import com.example.data.Holding
import com.example.data.WatchlistItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FolioFormSheet(
    existingFolio: Folio?,
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, currency: CurrencyCode, targetGoal: Double, accent: FolioAccent) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(existingFolio) { mutableStateOf(existingFolio?.name ?: "") }
    var description by remember(existingFolio) { mutableStateOf(existingFolio?.description ?: "") }
    var currency by remember(existingFolio) { mutableStateOf(existingFolio?.currencyEnum ?: defaultCurrency) }
    var goalText by remember(existingFolio) {
        mutableStateOf(
            if (existingFolio != null && existingFolio.targetGoal > 0.0) existingFolio.targetGoal.toString() else ""
        )
    }
    var accent by remember(existingFolio) { mutableStateOf(existingFolio?.accentEnum ?: FolioAccent.EMERALD) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existingFolio == null) "Create Investment Folio" else "Edit Folio",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60); errorText = null },
                label = { Text("Folio Name *") },
                placeholder = { Text("e.g. Core Growth, Retirement, Dividends") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folio_name_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(200) },
                label = { Text("Strategy or Notes (Optional)") },
                placeholder = { Text("Long-term index & dividend holdings") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folio_desc_input")
            )

            OutlinedTextField(
                value = goalText,
                onValueChange = { goalText = it; errorText = null },
                label = { Text("Target Wealth Goal (${currency.symbol}, Optional)") },
                placeholder = { Text("e.g. 250000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folio_goal_input")
            )

            Text(
                text = "Base Currency",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CurrencyCode.entries.forEach { code ->
                    FilterChip(
                        selected = currency == code,
                        onClick = { currency = code },
                        label = { Text("${code.symbol} ${code.name}") }
                    )
                }
            }

            Text(
                text = "Accent Color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FolioAccent.entries.forEach { item ->
                    val selected = accent == item
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(item.color)
                            .then(
                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { accent = item },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = item.label,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            errorText?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingFolio != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete folio")
                    }
                }
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        val parsedGoal = if (goalText.isBlank()) 0.0 else goalText.trim().toDoubleOrNull()
                        when {
                            trimmedName.isEmpty() -> errorText = "Please enter a folio name."
                            parsedGoal == null || parsedGoal < 0.0 -> errorText = "Target goal must be a valid non-negative number."
                            else -> onSave(trimmedName, description.trim(), currency, parsedGoal, accent)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_folio_button")
                ) {
                    Text(if (existingFolio == null) "Create Folio" else "Save Changes")
                }
            }
        }
    }

    if (confirmDelete && existingFolio != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${existingFolio.name}\"?") },
            text = { Text("This deletes this folio along with all holdings and logged activities inside it. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete(existingFolio.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Folio")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HoldingFormSheet(
    folios: List<Folio>,
    defaultFolioId: String?,
    existingHolding: Holding? = null,
    prefillWatchlist: WatchlistItem? = null,
    onDismiss: () -> Unit,
    onSave: (
        folioId: String,
        symbol: String,
        name: String,
        assetClass: AssetClass,
        sector: String,
        quantity: Double,
        avgCost: Double,
        currentPrice: Double,
        dividendYield: Double,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFolioId by remember(existingHolding, defaultFolioId, folios) {
        mutableStateOf(
            existingHolding?.folioId
                ?: defaultFolioId?.takeIf { id -> folios.any { it.id == id } }
                ?: folios.firstOrNull()?.id.orEmpty()
        )
    }
    var symbol by remember(existingHolding, prefillWatchlist) {
        mutableStateOf(existingHolding?.symbol ?: prefillWatchlist?.symbol ?: "")
    }
    var name by remember(existingHolding, prefillWatchlist) {
        mutableStateOf(existingHolding?.name ?: prefillWatchlist?.name ?: "")
    }
    var assetClass by remember(existingHolding, prefillWatchlist) {
        mutableStateOf(existingHolding?.assetClassEnum ?: prefillWatchlist?.assetClassEnum ?: AssetClass.ETF)
    }
    var sector by remember(existingHolding) { mutableStateOf(existingHolding?.sector ?: "") }
    var quantityText by remember(existingHolding) {
        mutableStateOf(existingHolding?.quantity?.toString() ?: "")
    }
    var avgCostText by remember(existingHolding, prefillWatchlist) {
        mutableStateOf(
            existingHolding?.avgCost?.toString()
                ?: prefillWatchlist?.currentPrice?.takeIf { it > 0.0 }?.toString()
                ?: ""
        )
    }
    var currentPriceText by remember(existingHolding, prefillWatchlist) {
        mutableStateOf(
            existingHolding?.currentPrice?.toString()
                ?: prefillWatchlist?.currentPrice?.takeIf { it > 0.0 }?.toString()
                ?: ""
        )
    }
    var yieldText by remember(existingHolding) {
        mutableStateOf(
            existingHolding?.dividendYield?.takeIf { it > 0.0 }?.toString() ?: ""
        )
    }
    var notes by remember(existingHolding, prefillWatchlist) {
        mutableStateOf(existingHolding?.notes ?: prefillWatchlist?.notes ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingHolding == null) "Add Holding" else "Edit ${existingHolding.symbol}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (folios.size > 1) {
                Text(
                    text = "Folio",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    folios.forEach { folio ->
                        FilterChip(
                            selected = selectedFolioId == folio.id,
                            onClick = { selectedFolioId = folio.id },
                            label = { Text(folio.name) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it.uppercase().take(16); errorText = null },
                    label = { Text("Symbol *") },
                    placeholder = { Text("VTI") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .weight(0.4f)
                        .testTag("holding_symbol_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80); errorText = null },
                    label = { Text("Asset Name *") },
                    placeholder = { Text("Vanguard Total Stock") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .weight(0.6f)
                        .testTag("holding_name_input")
                )
            }

            Text(
                text = "Asset Class",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssetClass.entries.forEach { cls ->
                    FilterChip(
                        selected = assetClass == cls,
                        onClick = { assetClass = cls },
                        label = { Text(cls.displayName) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it; errorText = null },
                    label = { Text("Quantity *") },
                    placeholder = { Text("10") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("holding_quantity_input")
                )
                OutlinedTextField(
                    value = avgCostText,
                    onValueChange = {
                        avgCostText = it
                        if (existingHolding == null && currentPriceText.isBlank()) {
                            currentPriceText = it
                        }
                        errorText = null
                    },
                    label = { Text("Avg Cost *") },
                    placeholder = { Text("150.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("holding_avg_cost_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = currentPriceText,
                    onValueChange = { currentPriceText = it; errorText = null },
                    label = { Text("Current Price *") },
                    placeholder = { Text("175.50") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("holding_current_price_input")
                )
                OutlinedTextField(
                    value = yieldText,
                    onValueChange = { yieldText = it; errorText = null },
                    label = { Text("Annual Yield %") },
                    placeholder = { Text("1.5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("holding_yield_input")
                )
            }

            OutlinedTextField(
                value = sector,
                onValueChange = { sector = it.take(40) },
                label = { Text("Sector / Category (Optional)") },
                placeholder = { Text("Technology, Broad Market, Fixed Income") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Notes (Optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            errorText?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanSymbol = symbol.trim().uppercase()
                    val cleanName = name.trim()
                    val qty = quantityText.trim().toDoubleOrNull()
                    val cost = avgCostText.trim().toDoubleOrNull()
                    val price = currentPriceText.trim().toDoubleOrNull()
                    val divYield = if (yieldText.isBlank()) 0.0 else yieldText.trim().toDoubleOrNull()
                    when {
                        selectedFolioId.isBlank() -> errorText = "Select a folio first."
                        cleanSymbol.isEmpty() -> errorText = "Enter an asset symbol."
                        cleanName.isEmpty() -> errorText = "Enter an asset name."
                        qty == null || qty < 0.0 -> errorText = "Enter a valid non-negative quantity."
                        cost == null || cost < 0.0 -> errorText = "Enter a valid non-negative average cost."
                        price == null || price < 0.0 -> errorText = "Enter a valid non-negative current price."
                        divYield == null || divYield !in 0.0..100.0 -> errorText = "Dividend yield must be between 0% and 100%."
                        else -> onSave(
                            selectedFolioId,
                            cleanSymbol,
                            cleanName,
                            assetClass,
                            sector.trim(),
                            qty,
                            cost,
                            price,
                            divYield,
                            notes.trim()
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp)
                    .height(50.dp)
                    .testTag("save_holding_button")
            ) {
                Text(if (existingHolding == null) "Save Holding" else "Update Holding")
            }
        }
    }
}
