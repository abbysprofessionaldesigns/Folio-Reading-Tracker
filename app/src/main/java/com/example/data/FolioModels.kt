package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ChartBond
import com.example.ui.theme.ChartCash
import com.example.ui.theme.ChartCommodity
import com.example.ui.theme.ChartEtf
import com.example.ui.theme.ChartMutualFund
import com.example.ui.theme.ChartRealEstate
import com.example.ui.theme.ChartStock
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CurrencyCode(val symbol: String, val label: String) {
    USD("$", "US Dollar"),
    EUR("€", "Euro"),
    GBP("£", "British Pound"),
    INR("₹", "Indian Rupee"),
    JPY("¥", "Japanese Yen"),
    CAD("C$", "Canadian Dollar"),
    AUD("A$", "Australian Dollar");

    companion object {
        fun fromRaw(raw: String?): CurrencyCode =
            entries.firstOrNull { it.name == raw } ?: USD
    }
}

enum class FolioAccent(val label: String, val color: Color) {
    EMERALD("Emerald", Color(0xFF0E7C5B)),
    GOLD("Gold", Color(0xFFC49342)),
    SLATE("Slate", Color(0xFF2E6B8A)),
    TEAL("Teal", Color(0xFF2A9D8F)),
    COPPER("Copper", Color(0xFFB85D43)),
    INDIGO("Indigo", Color(0xFF5C6BC0));

    companion object {
        fun fromRaw(raw: String?): FolioAccent =
            entries.firstOrNull { it.name == raw } ?: EMERALD
    }
}

enum class AssetClass(val displayName: String, val shortLabel: String, val chartColor: Color) {
    STOCK("Stocks", "Stock", ChartStock),
    ETF("ETFs", "ETF", ChartEtf),
    MUTUAL_FUND("Mutual Funds", "Fund", ChartMutualFund),
    BOND("Bonds", "Bond", ChartBond),
    CASH("Cash & Savings", "Cash", ChartCash),
    REAL_ESTATE("Real Estate", "REIT", ChartRealEstate),
    COMMODITY("Commodities", "Metal", ChartCommodity);

    companion object {
        fun fromRaw(raw: String?): AssetClass =
            entries.firstOrNull { it.name == raw } ?: STOCK
    }
}

enum class TransactionType(val displayName: String, val badgeLabel: String) {
    BUY("Buy", "BUY"),
    SELL("Sell", "SELL"),
    DIVIDEND("Dividend", "DIV"),
    DEPOSIT("Deposit", "DEP"),
    WITHDRAWAL("Withdrawal", "WDR");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: BUY
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val defaultCurrency: String = CurrencyCode.USD.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val currencyEnum: CurrencyCode
        get() = CurrencyCode.fromRaw(defaultCurrency)
}

@Keep
@IgnoreExtraProperties
data class Folio(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val currency: String = CurrencyCode.USD.name,
    val targetGoal: Double = 0.0,
    val accentKey: String = FolioAccent.EMERALD.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val currencyEnum: CurrencyCode
        get() = CurrencyCode.fromRaw(currency)

    @get:Exclude
    val accentEnum: FolioAccent
        get() = FolioAccent.fromRaw(accentKey)
}

@Keep
@IgnoreExtraProperties
data class Holding(
    @DocumentId val id: String = "",
    val userId: String = "",
    val folioId: String = "",
    val symbol: String = "",
    val name: String = "",
    val assetClass: String = AssetClass.STOCK.name,
    val sector: String = "",
    val quantity: Double = 0.0,
    val avgCost: Double = 0.0,
    val currentPrice: Double = 0.0,
    val dividendYield: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val assetClassEnum: AssetClass
        get() = AssetClass.fromRaw(assetClass)

    @get:Exclude
    val marketValue: Double
        get() = quantity * currentPrice

    @get:Exclude
    val costBasis: Double
        get() = quantity * avgCost

    @get:Exclude
    val gainLoss: Double
        get() = marketValue - costBasis

    @get:Exclude
    val gainLossPercent: Double
        get() = if (costBasis > 0.0) (gainLoss / costBasis) * 100.0 else 0.0

    @get:Exclude
    val estimatedAnnualDividend: Double
        get() = marketValue * (dividendYield / 100.0)
}

@Keep
@IgnoreExtraProperties
data class FolioTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val folioId: String = "",
    val holdingId: String = "",
    val symbol: String = "",
    val type: String = TransactionType.BUY.name,
    val quantity: Double = 0.0,
    val pricePerUnit: Double = 0.0,
    val fees: Double = 0.0,
    val totalAmount: Double = 0.0,
    val dateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val typeEnum: TransactionType
        get() = TransactionType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class WatchlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val name: String = "",
    val assetClass: String = AssetClass.STOCK.name,
    val currentPrice: Double = 0.0,
    val targetPrice: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val assetClassEnum: AssetClass
        get() = AssetClass.fromRaw(assetClass)

    @get:Exclude
    val reachedTarget: Boolean
        get() = targetPrice > 0.0 && currentPrice <= targetPrice

    @get:Exclude
    val distanceToTargetPercent: Double
        get() = if (targetPrice > 0.0) ((currentPrice - targetPrice) / targetPrice) * 100.0 else 0.0
}

enum class DeletionRequestStatus(val label: String) {
    PENDING("Pending"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): DeletionRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class AccountDeletionRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reason: String = "",
    val notes: String = "",
    val status: String = DeletionRequestStatus.PENDING.name,
    val deleteAllData: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val statusEnum: DeletionRequestStatus
        get() = DeletionRequestStatus.fromRaw(status)
}

