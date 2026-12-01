package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountDeletionRequest
import com.example.data.AssetClass
import com.example.data.CurrencyCode
import com.example.data.Folio
import com.example.data.FolioFormatters
import com.example.data.Holding
import com.example.data.TransactionType
import com.example.data.WatchlistItem
import com.example.ui.theme.FolioMonoStyles

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogTransactionSheet(
    folios: List<Folio>,
    holdings: List<Holding>,
    defaultFolioId: String?,
    prefillHolding: Holding? = null,
    currency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (
        folioId: String,
        linkedHolding: Holding?,
        symbol: String,
        type: TransactionType,
        quantity: Double,
        pricePerUnit: Double,
        fees: Double,
        totalAmount: Double,
        dateMillis: Long,
        notes: String,
        applyToHolding: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFolioId by remember(prefillHolding, defaultFolioId, folios) {
        mutableStateOf(
            prefillHolding?.folioId
                ?: defaultFolioId?.takeIf { id -> folios.any { it.id == id } }
                ?: folios.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedType by remember { mutableStateOf(TransactionType.BUY) }
    var linkedHolding by remember(prefillHolding) { mutableStateOf(prefillHolding) }
    var symbol by remember(prefillHolding) { mutableStateOf(prefillHolding?.symbol ?: "") }
    var quantityText by remember { mutableStateOf("") }
    var unitPriceText by remember(prefillHolding) {
        mutableStateOf(prefillHolding?.currentPrice?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var feesText by remember { mutableStateOf("0") }
    var directTotalText by remember { mutableStateOf("") }
    var applyToHolding by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val folioHoldings = remember(holdings, selectedFolioId) {
        holdings.filter { it.folioId == selectedFolioId }
    }
    val isTradeType = selectedType == TransactionType.BUY || selectedType == TransactionType.SELL

    val computedTotal = remember(isTradeType, quantityText, unitPriceText, feesText, directTotalText) {
        if (isTradeType) {
            val q = quantityText.trim().toDoubleOrNull() ?: 0.0
            val p = unitPriceText.trim().toDoubleOrNull() ?: 0.0
            val f = feesText.trim().toDoubleOrNull() ?: 0.0
            (q * p) + f
        } else {
            directTotalText.trim().toDoubleOrNull() ?: 0.0
        }
    }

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
                text = "Log Activity",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransactionType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            if ((type == TransactionType.DEPOSIT || type == TransactionType.WITHDRAWAL) && symbol.isBlank()) {
                                symbol = currency.name
                            }
                        },
                        label = { Text(type.displayName) }
                    )
                }
            }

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
                            onClick = {
                                selectedFolioId = folio.id
                                if (linkedHolding?.folioId != folio.id) linkedHolding = null
                            },
                            label = { Text(folio.name) }
                        )
                    }
                }
            }

            if (folioHoldings.isNotEmpty() && selectedType != TransactionType.DEPOSIT && selectedType != TransactionType.WITHDRAWAL) {
                Text(
                    text = "Link Existing Holding (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    folioHoldings.take(10).forEach { h ->
                        val selected = linkedHolding?.id == h.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected) {
                                    linkedHolding = null
                                } else {
                                    linkedHolding = h
                                    symbol = h.symbol
                                    unitPriceText = h.currentPrice.toString()
                                }
                            },
                            label = { Text(h.symbol) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = symbol,
                onValueChange = { symbol = it.uppercase().take(16); errorText = null },
                label = { Text("Symbol / Label *") },
                placeholder = { Text(if (isTradeType) "AAPL" else currency.name) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_symbol_input")
            )

            if (isTradeType) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it; errorText = null },
                        label = { Text("Quantity *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_quantity_input")
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it; errorText = null },
                        label = { Text("Price / Unit *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_price_input")
                    )
                }

                OutlinedTextField(
                    value = feesText,
                    onValueChange = { feesText = it; errorText = null },
                    label = { Text("Fees / Commission") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (linkedHolding != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update ${linkedHolding!!.symbol} position",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Automatically recalculate shares & average cost",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = applyToHolding,
                                onCheckedChange = { applyToHolding = it }
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = directTotalText,
                    onValueChange = { directTotalText = it; errorText = null },
                    label = { Text("Total Amount (${currency.symbol}) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_total_input")
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Memo / Notes (Optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Cash Impact",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = FolioFormatters.formatCurrency(computedTotal, currency),
                        style = FolioMonoStyles.cardAmount,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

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
                    val qty = if (isTradeType) quantityText.trim().toDoubleOrNull() else 0.0
                    val price = if (isTradeType) unitPriceText.trim().toDoubleOrNull() else 0.0
                    val fees = if (isTradeType) (feesText.trim().toDoubleOrNull() ?: 0.0) else 0.0
                    val total = if (isTradeType) computedTotal else directTotalText.trim().toDoubleOrNull()

                    when {
                        selectedFolioId.isBlank() -> errorText = "Please select a folio."
                        cleanSymbol.isEmpty() -> errorText = "Enter a symbol or label."
                        isTradeType && (qty == null || qty <= 0.0) -> errorText = "Enter a positive quantity."
                        isTradeType && (price == null || price < 0.0) -> errorText = "Enter a valid unit price."
                        fees < 0.0 -> errorText = "Fees cannot be negative."
                        total == null || total < 0.0 -> errorText = "Enter a valid total amount."
                        else -> onSave(
                            selectedFolioId,
                            linkedHolding,
                            cleanSymbol,
                            selectedType,
                            qty ?: 0.0,
                            price ?: 0.0,
                            fees,
                            total,
                            System.currentTimeMillis(),
                            notes.trim(),
                            isTradeType && applyToHolding
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp)
                    .height(50.dp)
                    .testTag("save_tx_button")
            ) {
                Text("Record ${selectedType.displayName}")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WatchlistFormSheet(
    existingItem: WatchlistItem?,
    currency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (
        symbol: String,
        name: String,
        assetClass: AssetClass,
        currentPrice: Double,
        targetPrice: Double,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var symbol by remember(existingItem) { mutableStateOf(existingItem?.symbol ?: "") }
    var name by remember(existingItem) { mutableStateOf(existingItem?.name ?: "") }
    var assetClass by remember(existingItem) { mutableStateOf(existingItem?.assetClassEnum ?: AssetClass.STOCK) }
    var currentPriceText by remember(existingItem) { mutableStateOf(existingItem?.currentPrice?.toString() ?: "") }
    var targetPriceText by remember(existingItem) { mutableStateOf(existingItem?.targetPrice?.toString() ?: "") }
    var notes by remember(existingItem) { mutableStateOf(existingItem?.notes ?: "") }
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
                text = if (existingItem == null) "Add to Watchlist" else "Edit ${existingItem.symbol}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it.uppercase().take(16); errorText = null },
                    label = { Text("Symbol *") },
                    placeholder = { Text("MSFT") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .weight(0.4f)
                        .testTag("watch_symbol_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80); errorText = null },
                    label = { Text("Asset Name *") },
                    placeholder = { Text("Microsoft Corp.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .weight(0.6f)
                        .testTag("watch_name_input")
                )
            }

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

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPriceText,
                    onValueChange = { currentPriceText = it; errorText = null },
                    label = { Text("Current Price (${currency.symbol}) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("watch_current_price_input")
                )
                OutlinedTextField(
                    value = targetPriceText,
                    onValueChange = { targetPriceText = it; errorText = null },
                    label = { Text("Target Buy (${currency.symbol}) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("watch_target_price_input")
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Thesis / Notes (Optional)") },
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
                    val curr = currentPriceText.trim().toDoubleOrNull()
                    val target = targetPriceText.trim().toDoubleOrNull()
                    when {
                        cleanSymbol.isEmpty() -> errorText = "Enter a symbol."
                        cleanName.isEmpty() -> errorText = "Enter an asset name."
                        curr == null || curr < 0.0 -> errorText = "Enter a valid observed price."
                        target == null || target < 0.0 -> errorText = "Enter a valid target entry price."
                        else -> onSave(cleanSymbol, cleanName, assetClass, curr, target, notes.trim())
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp)
                    .height(50.dp)
                    .testTag("save_watch_button")
            ) {
                Text(if (existingItem == null) "Save to Watchlist" else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickUpdatePricesSheet(
    holdings: List<Holding>,
    currency: CurrencyCode,
    onDismiss: () -> Unit,
    onSavePrices: (Map<String, Double>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val draftPrices = remember(holdings) {
        mutableStateMapOf<String, String>().apply {
            holdings.forEach { put(it.id, it.currentPrice.toString()) }
        }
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
                text = "Mark-to-Market Prices",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Quickly update latest unit prices across your active holdings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            holdings.forEach { holding ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                            maxLines = 1
                        )
                    }
                    OutlinedTextField(
                        value = draftPrices[holding.id] ?: "",
                        onValueChange = {
                            draftPrices[holding.id] = it
                            errorText = null
                        },
                        prefix = { Text(currency.symbol) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(138.dp)
                    )
                }
            }

            errorText?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val updates = mutableMapOf<String, Double>()
                    for (h in holdings) {
                        val parsed = draftPrices[h.id]?.trim()?.toDoubleOrNull()
                        if (parsed == null || parsed < 0.0) {
                            errorText = "Invalid price for ${h.symbol}"
                            return@Button
                        }
                        if (parsed != h.currentPrice) {
                            updates[h.id] = parsed
                        }
                    }
                    if (updates.isEmpty()) {
                        onDismiss()
                    } else {
                        onSavePrices(updates)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 18.dp)
                    .height(50.dp)
                    .testTag("save_batch_prices_button")
            ) {
                Text("Save Updated Prices")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountSettingsSheet(
    displayName: String,
    email: String?,
    defaultCurrency: CurrencyCode,
    folioCount: Int,
    holdingCount: Int,
    pendingDeletionRequest: AccountDeletionRequest?,
    onCurrencyChange: (CurrencyCode) -> Unit,
    onRequestDeletionClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Account & Preferences",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = displayName.ifBlank { "Investor" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!email.isNullOrBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$folioCount folio${if (folioCount == 1) "" else "s"} • $holdingCount holding${if (holdingCount == 1) "" else "s"} synced to cloud",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Default Display Currency",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CurrencyCode.entries.forEach { code ->
                        FilterChip(
                            selected = defaultCurrency == code,
                            onClick = { onCurrencyChange(code) },
                            label = { Text("${code.symbol} ${code.name}") }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.account_privacy_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (pendingDeletionRequest != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.deletion_pending_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "Ref: ${pendingDeletionRequest.id.take(10).uppercase()} • Tap below to manage or cancel",
                                    style = FolioMonoStyles.caption,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onRequestDeletionClick,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("request_account_deletion_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (pendingDeletionRequest != null) {
                            "Manage Account Deletion"
                        } else {
                            stringResource(R.string.action_request_account_deletion)
                        }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            OutlinedButton(
                onClick = onSignOutClick,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
