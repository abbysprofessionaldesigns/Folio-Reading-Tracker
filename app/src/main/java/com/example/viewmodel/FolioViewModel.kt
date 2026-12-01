package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountDeletionOutcome
import com.example.data.AccountDeletionRequest
import com.example.data.AssetClass
import com.example.data.CurrencyCode
import com.example.data.DeletionRequestStatus
import com.example.data.Folio
import com.example.data.FolioAccent
import com.example.data.FolioRepository
import com.example.data.FolioTransaction
import com.example.data.Holding
import com.example.data.TransactionType
import com.example.data.UserProfile
import com.example.data.WatchlistItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HoldingSortOption(val label: String) {
    VALUE_DESC("Highest Value"),
    GAIN_DESC("Top Gain ($)"),
    GAIN_PCT_DESC("Top Return (%)"),
    NAME_ASC("Symbol A-Z")
}

data class AllocationSlice(
    val assetClass: AssetClass,
    val totalValue: Double,
    val weightPercent: Double,
    val holdingCount: Int
)

data class SectorBreakdown(
    val sector: String,
    val totalValue: Double,
    val weightPercent: Double
)

data class FolioSummaryItem(
    val folio: Folio,
    val marketValue: Double,
    val costBasis: Double,
    val gainLoss: Double,
    val gainLossPercent: Double,
    val holdingCount: Int,
    val goalProgress: Float
)

data class PortfolioMetrics(
    val totalMarketValue: Double = 0.0,
    val totalCostBasis: Double = 0.0,
    val totalGainLoss: Double = 0.0,
    val totalGainLossPercent: Double = 0.0,
    val estimatedAnnualIncome: Double = 0.0,
    val portfolioYieldPercent: Double = 0.0,
    val activeTargetGoal: Double = 0.0,
    val goalProgress: Float = 0f,
    val totalDividendsLogged: Double = 0.0,
    val totalInvestedLogged: Double = 0.0
)

sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Success<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

data class FolioUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val userProfile: UserProfile? = null,
    val displayCurrency: CurrencyCode = CurrencyCode.USD,
    val folios: List<Folio> = emptyList(),
    val selectedFolioId: String? = null, // null == All Folios
    val allHoldings: List<Holding> = emptyList(),
    val scopedHoldings: List<Holding> = emptyList(),
    val filteredHoldings: List<Holding> = emptyList(),
    val allTransactions: List<FolioTransaction> = emptyList(),
    val filteredTransactions: List<FolioTransaction> = emptyList(),
    val watchlist: List<WatchlistItem> = emptyList(),
    val searchQuery: String = "",
    val selectedAssetClassFilter: AssetClass? = null,
    val selectedTransactionFilter: TransactionType? = null,
    val sortOption: HoldingSortOption = HoldingSortOption.VALUE_DESC,
    val metrics: PortfolioMetrics = PortfolioMetrics(),
    val allocationSlices: List<AllocationSlice> = emptyList(),
    val sectorBreakdowns: List<SectorBreakdown> = emptyList(),
    val folioSummaries: List<FolioSummaryItem> = emptyList(),
    val topPerformers: List<Holding> = emptyList(),
    val underPerformers: List<Holding> = emptyList(),
    val pendingDeletionRequest: AccountDeletionRequest? = null,
    val isDeletingAccount: Boolean = false
) {
    val activeFolio: Folio?
        get() = selectedFolioId?.let { id -> folios.firstOrNull { it.id == id } }
}

private data class FilterCriteria(
    val selectedFolioId: String?,
    val searchQuery: String,
    val assetClassFilter: AssetClass?,
    val transactionFilter: TransactionType?,
    val sortOption: HoldingSortOption
)

class FolioViewModel(
    private val repository: FolioRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedFolioId = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _assetClassFilter = MutableStateFlow<AssetClass?>(null)
    private val _transactionFilter = MutableStateFlow<TransactionType?>(null)
    private val _sortOption = MutableStateFlow(HoldingSortOption.VALUE_DESC)
    private val _isDeletingAccount = MutableStateFlow(false)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName)
        }
    }

    private fun <T> Flow<T>.toSafeStreamState(label: String): Flow<StreamState<T>> =
        map<T, StreamState<T>> { StreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(StreamState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }

    private val profileFlow = repository.observeUserProfile(currentUserId).toSafeStreamState("profile")
    private val foliosFlow = repository.observeFolios(currentUserId).toSafeStreamState("folios")
    private val holdingsFlow = repository.observeHoldings(currentUserId).toSafeStreamState("holdings")
    private val transactionsFlow = repository.observeTransactions(currentUserId).toSafeStreamState("transactions")
    private val watchlistFlow = repository.observeWatchlist(currentUserId).toSafeStreamState("watchlist")
    private val deletionRequestsFlow = repository.observeDeletionRequests(currentUserId).toSafeStreamState("deletion requests")

    private val filterFlow = combine(
        _selectedFolioId,
        _searchQuery,
        _assetClassFilter,
        _transactionFilter,
        _sortOption
    ) { folioId, query, assetFilter, txFilter, sort ->
        FilterCriteria(folioId, query, assetFilter, txFilter, sort)
    }

    private val coreStreamsFlow = combine(
        profileFlow,
        foliosFlow,
        holdingsFlow,
        transactionsFlow,
        watchlistFlow
    ) { profile, folios, holdings, transactions, watchlist ->
        DataBundle(profile, folios, holdings, transactions, watchlist)
    }

    private val dataStreamsFlow = combine(
        coreStreamsFlow,
        deletionRequestsFlow,
        _isDeletingAccount
    ) { core, deletionReqs, isDeleting ->
        ExtendedDataBundle(core, deletionReqs, isDeleting)
    }

    val uiState: StateFlow<FolioUiState> = combine(dataStreamsFlow, filterFlow) { extended, filters ->
        val bundle = extended.core
        val firstError = listOfNotNull(
            (bundle.profile as? StreamState.Error)?.message,
            (bundle.folios as? StreamState.Error)?.message,
            (bundle.holdings as? StreamState.Error)?.message,
            (bundle.transactions as? StreamState.Error)?.message,
            (bundle.watchlist as? StreamState.Error)?.message
        ).firstOrNull()

        val stillLoading = bundle.folios is StreamState.Loading || bundle.holdings is StreamState.Loading

        val profile = (bundle.profile as? StreamState.Success)?.data
        val folios = (bundle.folios as? StreamState.Success)?.data ?: emptyList()
        val allHoldings = (bundle.holdings as? StreamState.Success)?.data ?: emptyList()
        val allTransactions = (bundle.transactions as? StreamState.Success)?.data ?: emptyList()
        val watchlist = (bundle.watchlist as? StreamState.Success)?.data ?: emptyList()
        val deletionRequests = (extended.deletionRequests as? StreamState.Success)?.data ?: emptyList()
        val pendingDeletion = deletionRequests.firstOrNull { it.statusEnum == DeletionRequestStatus.PENDING }

        // Reset selected folio if it was deleted
        val validSelectedFolioId = filters.selectedFolioId?.takeIf { id -> folios.any { it.id == id } }
        val activeFolio = validSelectedFolioId?.let { id -> folios.firstOrNull { it.id == id } }
        val displayCurrency = activeFolio?.currencyEnum ?: profile?.currencyEnum ?: CurrencyCode.USD

        val scopedHoldings = if (validSelectedFolioId == null) {
            allHoldings
        } else {
            allHoldings.filter { it.folioId == validSelectedFolioId }
        }

        val scopedTransactions = if (validSelectedFolioId == null) {
            allTransactions
        } else {
            allTransactions.filter { it.folioId == validSelectedFolioId }
        }

        val queryLower = filters.searchQuery.trim().lowercase()
        val filteredHoldings = scopedHoldings
            .filter { holding ->
                val matchesClass = filters.assetClassFilter == null || holding.assetClassEnum == filters.assetClassFilter
                val matchesQuery = queryLower.isEmpty() ||
                    holding.symbol.lowercase().contains(queryLower) ||
                    holding.name.lowercase().contains(queryLower) ||
                    holding.sector.lowercase().contains(queryLower)
                matchesClass && matchesQuery
            }
            .let { list ->
                when (filters.sortOption) {
                    HoldingSortOption.VALUE_DESC -> list.sortedByDescending { it.marketValue }
                    HoldingSortOption.GAIN_DESC -> list.sortedByDescending { it.gainLoss }
                    HoldingSortOption.GAIN_PCT_DESC -> list.sortedByDescending { it.gainLossPercent }
                    HoldingSortOption.NAME_ASC -> list.sortedBy { it.symbol }
                }
            }

        val filteredTransactions = scopedTransactions.filter { tx ->
            filters.transactionFilter == null || tx.typeEnum == filters.transactionFilter
        }

        // Compute aggregate portfolio metrics
        val totalMarketValue = scopedHoldings.sumOf { it.marketValue }
        val totalCostBasis = scopedHoldings.sumOf { it.costBasis }
        val totalGainLoss = totalMarketValue - totalCostBasis
        val totalGainLossPercent = if (totalCostBasis > 0.0) (totalGainLoss / totalCostBasis) * 100.0 else 0.0
        val estimatedAnnualIncome = scopedHoldings.sumOf { it.estimatedAnnualDividend }
        val portfolioYieldPercent = if (totalMarketValue > 0.0) (estimatedAnnualIncome / totalMarketValue) * 100.0 else 0.0

        val activeGoal = activeFolio?.targetGoal ?: folios.sumOf { it.targetGoal }
        val goalProgress = if (activeGoal > 0.0) {
            (totalMarketValue / activeGoal).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val totalDividendsLogged = scopedTransactions
            .filter { it.typeEnum == TransactionType.DIVIDEND }
            .sumOf { it.totalAmount }
        val totalInvestedLogged = scopedTransactions
            .filter { it.typeEnum == TransactionType.BUY || it.typeEnum == TransactionType.DEPOSIT }
            .sumOf { it.totalAmount }

        // Asset class allocation slices
        val allocationSlices = scopedHoldings
            .groupBy { it.assetClassEnum }
            .map { (assetClass, items) ->
                val value = items.sumOf { it.marketValue }
                AllocationSlice(
                    assetClass = assetClass,
                    totalValue = value,
                    weightPercent = if (totalMarketValue > 0.0) (value / totalMarketValue) * 100.0 else 0.0,
                    holdingCount = items.size
                )
            }
            .filter { it.totalValue > 0.0 || it.holdingCount > 0 }
            .sortedByDescending { it.totalValue }

        // Sector breakdown
        val sectorBreakdowns = scopedHoldings
            .groupBy { it.sector.trim().ifBlank { it.assetClassEnum.displayName } }
            .map { (sector, items) ->
                val value = items.sumOf { it.marketValue }
                SectorBreakdown(
                    sector = sector,
                    totalValue = value,
                    weightPercent = if (totalMarketValue > 0.0) (value / totalMarketValue) * 100.0 else 0.0
                )
            }
            .sortedByDescending { it.totalValue }
            .take(8)

        // Per-folio breakdown
        val folioSummaries = folios.map { folio ->
            val items = allHoldings.filter { it.folioId == folio.id }
            val value = items.sumOf { it.marketValue }
            val cost = items.sumOf { it.costBasis }
            val gain = value - cost
            val pct = if (cost > 0.0) (gain / cost) * 100.0 else 0.0
            val progress = if (folio.targetGoal > 0.0) (value / folio.targetGoal).toFloat().coerceIn(0f, 1f) else 0f
            FolioSummaryItem(
                folio = folio,
                marketValue = value,
                costBasis = cost,
                gainLoss = gain,
                gainLossPercent = pct,
                holdingCount = items.size,
                goalProgress = progress
            )
        }.sortedByDescending { it.marketValue }

        val topPerformers = scopedHoldings
            .filter { it.costBasis > 0.0 && it.gainLoss >= 0.0 }
            .sortedByDescending { it.gainLossPercent }
            .take(3)

        val underPerformers = scopedHoldings
            .filter { it.costBasis > 0.0 && it.gainLoss < 0.0 }
            .sortedBy { it.gainLossPercent }
            .take(3)

        FolioUiState(
            isLoading = stillLoading && firstError == null,
            errorMessage = firstError,
            userProfile = profile,
            displayCurrency = displayCurrency,
            folios = folios,
            selectedFolioId = validSelectedFolioId,
            allHoldings = allHoldings,
            scopedHoldings = scopedHoldings,
            filteredHoldings = filteredHoldings,
            allTransactions = allTransactions,
            filteredTransactions = filteredTransactions,
            watchlist = watchlist,
            searchQuery = filters.searchQuery,
            selectedAssetClassFilter = filters.assetClassFilter,
            selectedTransactionFilter = filters.transactionFilter,
            sortOption = filters.sortOption,
            metrics = PortfolioMetrics(
                totalMarketValue = totalMarketValue,
                totalCostBasis = totalCostBasis,
                totalGainLoss = totalGainLoss,
                totalGainLossPercent = totalGainLossPercent,
                estimatedAnnualIncome = estimatedAnnualIncome,
                portfolioYieldPercent = portfolioYieldPercent,
                activeTargetGoal = activeGoal,
                goalProgress = goalProgress,
                totalDividendsLogged = totalDividendsLogged,
                totalInvestedLogged = totalInvestedLogged
            ),
            allocationSlices = allocationSlices,
            sectorBreakdowns = sectorBreakdowns,
            folioSummaries = folioSummaries,
            topPerformers = topPerformers,
            underPerformers = underPerformers,
            pendingDeletionRequest = pendingDeletion,
            isDeletingAccount = extended.isDeletingAccount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FolioUiState(isLoading = true)
    )

    fun selectFolio(folioId: String?) {
        _selectedFolioId.value = folioId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleAssetClassFilter(assetClass: AssetClass?) {
        _assetClassFilter.value = if (_assetClassFilter.value == assetClass) null else assetClass
    }

    fun selectTransactionFilter(type: TransactionType?) {
        _transactionFilter.value = type
    }

    fun setSortOption(option: HoldingSortOption) {
        _sortOption.value = option
    }

    fun updateDefaultCurrency(currency: CurrencyCode) {
        viewModelScope.launch {
            repository.updateDefaultCurrency(currency)
                .onSuccess { _events.tryEmit("Display currency updated to ${currency.name}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update currency") }
        }
    }

    fun createFolio(
        name: String,
        description: String,
        currency: CurrencyCode,
        targetGoal: Double,
        accent: FolioAccent,
        selectOnCreate: Boolean = true
    ) {
        viewModelScope.launch {
            repository.createFolio(name, description, currency, targetGoal, accent)
                .onSuccess { createdId ->
                    if (selectOnCreate) _selectedFolioId.value = createdId
                    _events.tryEmit("Folio \"$name\" created")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not create folio") }
        }
    }

    fun updateFolio(
        folioId: String,
        name: String,
        description: String,
        currency: CurrencyCode,
        targetGoal: Double,
        accent: FolioAccent
    ) {
        viewModelScope.launch {
            repository.updateFolio(folioId, name, description, currency, targetGoal, accent)
                .onSuccess { _events.tryEmit("Folio updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update folio") }
        }
    }

    fun deleteFolio(folioId: String) {
        viewModelScope.launch {
            repository.deleteFolioAndRelated(folioId)
                .onSuccess {
                    if (_selectedFolioId.value == folioId) _selectedFolioId.value = null
                    _events.tryEmit("Folio deleted")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete folio") }
        }
    }

    fun addHolding(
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
    ) {
        viewModelScope.launch {
            repository.addHolding(
                folioId = folioId,
                symbol = symbol,
                name = name,
                assetClass = assetClass,
                sector = sector,
                quantity = quantity,
                avgCost = avgCost,
                currentPrice = currentPrice,
                dividendYield = dividendYield,
                notes = notes
            ).onSuccess {
                _events.tryEmit("${symbol.trim().uppercase()} added to folio")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not add holding")
            }
        }
    }

    fun updateHolding(
        holdingId: String,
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
    ) {
        viewModelScope.launch {
            repository.updateHolding(
                holdingId = holdingId,
                folioId = folioId,
                symbol = symbol,
                name = name,
                assetClass = assetClass,
                sector = sector,
                quantity = quantity,
                avgCost = avgCost,
                currentPrice = currentPrice,
                dividendYield = dividendYield,
                notes = notes
            ).onSuccess {
                _events.tryEmit("${symbol.trim().uppercase()} updated")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not update holding")
            }
        }
    }

    fun updateHoldingPrices(updates: Map<String, Double>) {
        viewModelScope.launch {
            repository.updateHoldingPrices(updates)
                .onSuccess { _events.tryEmit("Updated ${updates.size} market price${if (updates.size == 1) "" else "s"}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update prices") }
        }
    }

    fun deleteHolding(holdingId: String, symbol: String) {
        viewModelScope.launch {
            repository.deleteHolding(holdingId)
                .onSuccess { _events.tryEmit("$symbol removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete holding") }
        }
    }

    fun recordTransaction(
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
    ) {
        viewModelScope.launch {
            repository.recordTransaction(
                folioId = folioId,
                linkedHolding = linkedHolding,
                symbol = symbol,
                type = type,
                quantity = quantity,
                pricePerUnit = pricePerUnit,
                fees = fees,
                totalAmount = totalAmount,
                dateMillis = dateMillis,
                notes = notes,
                applyToHolding = applyToHolding
            ).onSuccess {
                _events.tryEmit("${type.displayName} activity recorded")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not record transaction")
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId)
                .onSuccess { _events.tryEmit("Activity entry removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not remove activity") }
        }
    }

    fun addWatchlistItem(
        symbol: String,
        name: String,
        assetClass: AssetClass,
        currentPrice: Double,
        targetPrice: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addWatchlistItem(symbol, name, assetClass, currentPrice, targetPrice, notes)
                .onSuccess { _events.tryEmit("Added ${symbol.trim().uppercase()} to Watchlist") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not add watchlist item") }
        }
    }

    fun updateWatchlistItem(
        watchItemId: String,
        symbol: String,
        name: String,
        assetClass: AssetClass,
        currentPrice: Double,
        targetPrice: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.updateWatchlistItem(watchItemId, symbol, name, assetClass, currentPrice, targetPrice, notes)
                .onSuccess { _events.tryEmit("Watchlist item updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update watchlist item") }
        }
    }

    fun deleteWatchlistItem(watchItemId: String, symbol: String) {
        viewModelScope.launch {
            repository.deleteWatchlistItem(watchItemId)
                .onSuccess { _events.tryEmit("$symbol removed from Watchlist") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not remove watchlist item") }
        }
    }

    fun submitAccountDeletionRequest(reason: String, notes: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.submitAccountDeletionRequest(reason, notes)
                .onSuccess {
                    _events.tryEmit("Account deletion request submitted")
                    onSuccess()
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not submit deletion request")
                }
        }
    }

    fun cancelAccountDeletionRequest(requestId: String) {
        viewModelScope.launch {
            repository.cancelAccountDeletionRequest(requestId)
                .onSuccess { _events.tryEmit("Account deletion request cancelled") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not cancel deletion request") }
        }
    }

    fun deleteAccountNow(
        onDeleted: () -> Unit,
        onRequiresRecentLogin: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            _isDeletingAccount.value = true
            try {
                when (val outcome = repository.deleteAllUserDataAndAccount()) {
                    AccountDeletionOutcome.Deleted -> onDeleted()
                    AccountDeletionOutcome.RequiresRecentLogin -> onRequiresRecentLogin()
                    is AccountDeletionOutcome.Error -> {
                        _events.tryEmit(outcome.message)
                        onError(outcome.message)
                    }
                }
            } finally {
                _isDeletingAccount.value = false
            }
        }
    }

    private data class DataBundle(
        val profile: StreamState<UserProfile?>,
        val folios: StreamState<List<Folio>>,
        val holdings: StreamState<List<Holding>>,
        val transactions: StreamState<List<FolioTransaction>>,
        val watchlist: StreamState<List<WatchlistItem>>
    )

    private data class ExtendedDataBundle(
        val core: DataBundle,
        val deletionRequests: StreamState<List<AccountDeletionRequest>>,
        val isDeletingAccount: Boolean
    )

    private companion object {
        const val TAG = "FolioViewModel"
    }
}
