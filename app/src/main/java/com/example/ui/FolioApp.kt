package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.reauthenticateWithGoogle
import com.example.auth.signOut
import com.example.data.Folio
import com.example.data.FolioRepository
import com.example.data.Holding
import com.example.data.WatchlistItem
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HoldingDetailScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.sheets.AccountDeletionSheet
import com.example.ui.sheets.AccountSettingsSheet
import com.example.ui.sheets.FolioFormSheet
import com.example.ui.sheets.HoldingFormSheet
import com.example.ui.sheets.LogTransactionSheet
import com.example.ui.sheets.QuickUpdatePricesSheet
import com.example.ui.sheets.WatchlistFormSheet
import com.example.viewmodel.FolioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class FolioTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    FOLIO(
        labelRes = R.string.nav_folio,
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_tab_folio"
    ),
    ACTIVITY(
        labelRes = R.string.nav_activity,
        selectedIcon = Icons.Rounded.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_tab_activity"
    ),
    INSIGHTS(
        labelRes = R.string.nav_insights,
        selectedIcon = Icons.Rounded.DonutLarge,
        unselectedIcon = Icons.Outlined.DonutLarge,
        testTag = "nav_tab_insights"
    ),
    WATCHLIST(
        labelRes = R.string.nav_watchlist,
        selectedIcon = Icons.Rounded.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder,
        testTag = "nav_tab_watchlist"
    )
}

@Composable
fun FolioApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FolioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FolioViewModel(
                    repository = FolioRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentTab by remember { mutableStateOf(FolioTab.FOLIO) }
    var selectedHoldingId by remember { mutableStateOf<String?>(null) }

    // Modal sheet triggers
    var showCreateFolioSheet by remember { mutableStateOf(false) }
    var editingFolio by remember { mutableStateOf<Folio?>(null) }
    var showAddHoldingSheet by remember { mutableStateOf(false) }
    var editingHolding by remember { mutableStateOf<Holding?>(null) }
    var promoteWatchlistItem by remember { mutableStateOf<WatchlistItem?>(null) }
    var showLogTxSheet by remember { mutableStateOf(false) }
    var prefillTxHolding by remember { mutableStateOf<Holding?>(null) }
    var showBatchPriceSheet by remember { mutableStateOf(false) }
    var showWatchlistSheet by remember { mutableStateOf(false) }
    var editingWatchItem by remember { mutableStateOf<WatchlistItem?>(null) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showAccountDeletionSheet by remember { mutableStateOf(false) }
    var deletionErrorMessage by remember { mutableStateOf<String?>(null) }
    var isReauthenticatingForDelete by remember { mutableStateOf(false) }

    val activeDetailHolding = selectedHoldingId?.let { id ->
        state.allHoldings.firstOrNull { it.id == id }
    }

    if (activeDetailHolding != null) {
        val folioName = state.folios.firstOrNull { it.id == activeDetailHolding.folioId }?.name ?: "Folio"
        val folioCurrency = state.folios.firstOrNull { it.id == activeDetailHolding.folioId }?.currencyEnum
            ?: state.displayCurrency
        val linkedTx = remember(state.allTransactions, activeDetailHolding) {
            state.allTransactions.filter {
                it.holdingId == activeDetailHolding.id ||
                    (it.folioId == activeDetailHolding.folioId && it.symbol.equals(activeDetailHolding.symbol, ignoreCase = true))
            }
        }
        HoldingDetailScreen(
            holding = activeDetailHolding,
            folioName = folioName,
            portfolioTotalValue = state.metrics.totalMarketValue,
            currency = folioCurrency,
            linkedTransactions = linkedTx,
            onBack = { selectedHoldingId = null },
            onEditClick = { editingHolding = activeDetailHolding },
            onLogTransactionClick = {
                prefillTxHolding = activeDetailHolding
                showLogTxSheet = true
            },
            onQuickUpdatePrice = { newPrice ->
                viewModel.updateHoldingPrices(mapOf(activeDetailHolding.id to newPrice))
            },
            onDeleteConfirm = {
                val idToDelete = activeDetailHolding.id
                val sym = activeDetailHolding.symbol
                selectedHoldingId = null
                viewModel.deleteHolding(idToDelete, sym)
            }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (currentTab == FolioTab.FOLIO && state.folios.isNotEmpty()) {
                        FloatingActionButton(
                            onClick = {
                                promoteWatchlistItem = null
                                showAddHoldingSheet = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_holding")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.action_add_holding)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            FolioTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            FolioTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 840.dp)

                        when (currentTab) {
                            FolioTab.FOLIO -> OverviewScreen(
                                state = state,
                                onSelectFolio = viewModel::selectFolio,
                                onCreateFolioClick = { showCreateFolioSheet = true },
                                onEditFolioClick = { editingFolio = it },
                                onAddHoldingClick = {
                                    promoteWatchlistItem = null
                                    showAddHoldingSheet = true
                                },
                                onLogActivityClick = {
                                    prefillTxHolding = null
                                    showLogTxSheet = true
                                },
                                onUpdatePricesClick = { showBatchPriceSheet = true },
                                onHoldingClick = { selectedHoldingId = it.id },
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onToggleAssetClassFilter = viewModel::toggleAssetClassFilter,
                                onSortOptionSelect = viewModel::setSortOption,
                                onAccountClick = { showAccountSheet = true },
                                modifier = contentModifier
                            )

                            FolioTab.ACTIVITY -> ActivityScreen(
                                state = state,
                                onSelectFilter = viewModel::selectTransactionFilter,
                                onLogActivityClick = {
                                    prefillTxHolding = null
                                    showLogTxSheet = true
                                },
                                onDeleteTransaction = viewModel::deleteTransaction,
                                modifier = contentModifier
                            )

                            FolioTab.INSIGHTS -> AnalyticsScreen(
                                state = state,
                                onSelectFolio = { folioId ->
                                    viewModel.selectFolio(folioId)
                                    currentTab = FolioTab.FOLIO
                                },
                                onHoldingClick = { selectedHoldingId = it.id },
                                modifier = contentModifier
                            )

                            FolioTab.WATCHLIST -> WatchlistScreen(
                                state = state,
                                onAddWatchItemClick = {
                                    editingWatchItem = null
                                    showWatchlistSheet = true
                                },
                                onEditWatchItemClick = {
                                    editingWatchItem = it
                                    showWatchlistSheet = true
                                },
                                onPromoteToHoldingClick = { watchItem ->
                                    promoteWatchlistItem = watchItem
                                    showAddHoldingSheet = true
                                },
                                onDeleteWatchItem = { item ->
                                    viewModel.deleteWatchlistItem(item.id, item.symbol)
                                },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Modal Bottom Sheets ---

    if (showCreateFolioSheet || editingFolio != null) {
        val target = editingFolio
        FolioFormSheet(
            existingFolio = target,
            defaultCurrency = state.displayCurrency,
            onDismiss = {
                showCreateFolioSheet = false
                editingFolio = null
            },
            onSave = { name, desc, currency, goal, accent ->
                if (target == null) {
                    viewModel.createFolio(name, desc, currency, goal, accent)
                } else {
                    viewModel.updateFolio(target.id, name, desc, currency, goal, accent)
                }
                showCreateFolioSheet = false
                editingFolio = null
            },
            onDelete = if (target != null) { id ->
                viewModel.deleteFolio(id)
                editingFolio = null
            } else null
        )
    }

    if (showAddHoldingSheet || editingHolding != null) {
        val target = editingHolding
        HoldingFormSheet(
            folios = state.folios,
            defaultFolioId = state.selectedFolioId,
            existingHolding = target,
            prefillWatchlist = if (target == null) promoteWatchlistItem else null,
            onDismiss = {
                showAddHoldingSheet = false
                editingHolding = null
                promoteWatchlistItem = null
            },
            onSave = { folioId, symbol, name, assetClass, sector, qty, avgCost, price, yieldPct, notes ->
                if (target == null) {
                    viewModel.addHolding(folioId, symbol, name, assetClass, sector, qty, avgCost, price, yieldPct, notes)
                } else {
                    viewModel.updateHolding(target.id, folioId, symbol, name, assetClass, sector, qty, avgCost, price, yieldPct, notes)
                }
                showAddHoldingSheet = false
                editingHolding = null
                promoteWatchlistItem = null
            }
        )
    }

    if (showLogTxSheet) {
        LogTransactionSheet(
            folios = state.folios,
            holdings = state.allHoldings,
            defaultFolioId = state.selectedFolioId,
            prefillHolding = prefillTxHolding,
            currency = state.displayCurrency,
            onDismiss = {
                showLogTxSheet = false
                prefillTxHolding = null
            },
            onSave = { folioId, linked, sym, type, qty, price, fees, total, dateMillis, notes, apply ->
                viewModel.recordTransaction(folioId, linked, sym, type, qty, price, fees, total, dateMillis, notes, apply)
                showLogTxSheet = false
                prefillTxHolding = null
            }
        )
    }

    if (showBatchPriceSheet) {
        QuickUpdatePricesSheet(
            holdings = state.scopedHoldings,
            currency = state.displayCurrency,
            onDismiss = { showBatchPriceSheet = false },
            onSavePrices = { updates ->
                viewModel.updateHoldingPrices(updates)
                showBatchPriceSheet = false
            }
        )
    }

    if (showWatchlistSheet) {
        val target = editingWatchItem
        WatchlistFormSheet(
            existingItem = target,
            currency = state.displayCurrency,
            onDismiss = {
                showWatchlistSheet = false
                editingWatchItem = null
            },
            onSave = { symbol, name, assetClass, currentPrice, targetPrice, notes ->
                if (target == null) {
                    viewModel.addWatchlistItem(symbol, name, assetClass, currentPrice, targetPrice, notes)
                } else {
                    viewModel.updateWatchlistItem(target.id, symbol, name, assetClass, currentPrice, targetPrice, notes)
                }
                showWatchlistSheet = false
                editingWatchItem = null
            }
        )
    }

    if (showAccountSheet) {
        AccountSettingsSheet(
            displayName = state.userProfile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName,
            email = userEmail,
            defaultCurrency = state.userProfile?.currencyEnum ?: state.displayCurrency,
            folioCount = state.folios.size,
            holdingCount = state.allHoldings.size,
            pendingDeletionRequest = state.pendingDeletionRequest,
            onCurrencyChange = viewModel::updateDefaultCurrency,
            onRequestDeletionClick = {
                showAccountSheet = false
                deletionErrorMessage = null
                showAccountDeletionSheet = true
            },
            onSignOutClick = {
                showAccountSheet = false
                signOut(credentialManager = credentialManager, scope = scope)
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    if (showAccountDeletionSheet) {
        val triggerImmediateDeletion: (allowReauthRetry: Boolean) -> Unit = { allowReauthRetry ->
            deletionErrorMessage = null
            scope.launch {
                val lastSignIn = Firebase.auth.currentUser?.metadata?.lastSignInTimestamp ?: 0L
                val sessionAgeMs = System.currentTimeMillis() - lastSignIn
                // Proactively re-authenticate if session is older than 4 minutes so Firestore data
                // is never wiped before Firebase Auth verifies recent login.
                if (lastSignIn == 0L || sessionAgeMs > 240_000L) {
                    isReauthenticatingForDelete = true
                    val reauthResult = reauthenticateWithGoogle(context, credentialManager)
                    isReauthenticatingForDelete = false
                    if (reauthResult.isFailure) {
                        deletionErrorMessage = reauthResult.exceptionOrNull()?.localizedMessage
                            ?: "Please verify your Google account to confirm permanent deletion."
                        return@launch
                    }
                }

                viewModel.deleteAccountNow(
                    onDeleted = {
                        showAccountDeletionSheet = false
                        signOut(credentialManager = credentialManager, scope = scope)
                    },
                    onRequiresRecentLogin = {
                        if (!allowReauthRetry) {
                            deletionErrorMessage = "Recent sign-in required. Please verify your Google account and try again."
                        } else {
                            scope.launch {
                                isReauthenticatingForDelete = true
                                val retryReauth = reauthenticateWithGoogle(context, credentialManager)
                                isReauthenticatingForDelete = false
                                if (retryReauth.isSuccess) {
                                    viewModel.deleteAccountNow(
                                        onDeleted = {
                                            showAccountDeletionSheet = false
                                            signOut(credentialManager = credentialManager, scope = scope)
                                        },
                                        onRequiresRecentLogin = {
                                            deletionErrorMessage = "Please sign out and sign back in to finish deleting your account."
                                        },
                                        onError = { msg -> deletionErrorMessage = msg }
                                    )
                                } else {
                                    deletionErrorMessage = retryReauth.exceptionOrNull()?.localizedMessage
                                        ?: "Google verification was cancelled."
                                }
                            }
                        }
                    },
                    onError = { msg -> deletionErrorMessage = msg }
                )
            }
        }

        AccountDeletionSheet(
            pendingRequest = state.pendingDeletionRequest,
            folioCount = state.folios.size,
            holdingCount = state.allHoldings.size,
            isDeleting = state.isDeletingAccount || isReauthenticatingForDelete,
            errorMessage = deletionErrorMessage,
            onSubmitRequest = { reason, notes ->
                deletionErrorMessage = null
                viewModel.submitAccountDeletionRequest(reason = reason, notes = notes)
            },
            onCancelRequest = { requestId ->
                deletionErrorMessage = null
                viewModel.cancelAccountDeletionRequest(requestId)
            },
            onDeleteImmediately = { triggerImmediateDeletion(true) },
            onDismiss = {
                deletionErrorMessage = null
                showAccountDeletionSheet = false
            }
        )
    }
}
