package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AccountixUiState
import com.example.ui.AccountixViewModel
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AddTransactionBottomSheet
import com.example.ui.screens.ContactsAndDebtsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DoubleEntryLedgerAndAuditScreen
import com.example.ui.screens.MoreAndSettingsHubScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SmsIntelligenceCenterScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.AccountixTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ShapeTokens
import com.example.ui.theme.SpacingTokens
import kotlinx.coroutines.launch

enum class AccountixDestination(
    val titleFa: String,
    val icon: ImageVector,
    val testTag: String
) {
    HOME("خانه", Icons.Default.Home, "nav_tab_home"),
    TRANSACTIONS("تراکنش‌ها", Icons.AutoMirrored.Filled.ReceiptLong, "nav_tab_transactions"),
    ACCOUNTS("حساب‌ها", Icons.Default.AccountBalanceWallet, "nav_tab_accounts"),
    REPORTS("گزارش‌ها", Icons.Default.BarChart, "nav_tab_reports"),
    MORE("بیشتر", Icons.Default.MoreHoriz, "nav_tab_more")
}

enum class SubDestination {
    NONE,
    SMS_CENTER,
    DEBTS_AND_CONTACTS,
    DOUBLE_ENTRY_LEDGER
}

class MainActivity : ComponentActivity() {

    private val viewModel: AccountixViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Zero-permission Intent.ACTION_SEND shared bank SMS handler (§19.2 ManualTextSource)
        handleIncomingSharedText(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            // Apply or clear FLAG_SECURE dynamically per §11.2 #6
            LaunchedEffect(state.isFlagSecureEnabled) {
                if (state.isFlagSecureEnabled) {
                    window?.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            AccountixTheme(
                themeMode = state.themeMode,
                visualProfile = state.visualProfile
            ) {
                AccountixRootApp(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingSharedText(intent)
    }

    private fun handleIncomingSharedText(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                viewModel.analyzeAndIngestSms(
                    sender = "200033",
                    body = sharedText,
                    source = "share"
                )
            }
        }
    }
}

@Composable
fun AccountixRootApp(
    state: AccountixUiState,
    viewModel: AccountixViewModel
) {
    val scope = rememberCoroutineScope()

    var currentTab by rememberSaveable { mutableStateOf(AccountixDestination.HOME) }
    var subDestination by rememberSaveable { mutableStateOf(SubDestination.NONE) }
    var transactionKindFilter by rememberSaveable { mutableStateOf<String?>(null) }

    var showAddTxSheet by rememberSaveable { mutableStateOf(false) }
    var addTxInitialKind by rememberSaveable { mutableStateOf("expense") }

    var csvPreviewContent by remember { mutableStateOf<String?>(null) }
    var encryptedBackupPayload by remember { mutableStateOf<String?>(null) }

    // BackHandler for non-Home tabs (§Guidelines: Navigation)
    BackHandler(enabled = subDestination != SubDestination.NONE || currentTab != AccountixDestination.HOME) {
        if (subDestination != SubDestination.NONE) {
            subDestination = SubDestination.NONE
        } else {
            currentTab = AccountixDestination.HOME
        }
    }

    // PIN Lock Gate (§4.7 AC1, §11.2 #2)
    if (state.isAppLocked) {
        PinLockScreen(
            onUnlock = { enteredPin -> viewModel.unlockWithPin(enteredPin) }
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (subDestination == SubDestination.NONE && (currentTab == AccountixDestination.HOME || currentTab == AccountixDestination.TRANSACTIONS)) {
                FloatingActionButton(
                    onClick = {
                        addTxInitialKind = "expense"
                        showAddTxSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = ShapeTokens.card,
                    modifier = Modifier
                        .padding(bottom = 78.dp)
                        .testTag("fab_quick_add_tx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "ثبت سریع تراکنش")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ثبت سریع",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
            ) {
                // Status Feedback Banner
                AnimatedVisibility(visible = state.statusBannerMessage != null) {
                    val msg = state.statusBannerMessage.orEmpty()
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = ShapeTokens.input,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SpacingTokens.screenHorizontalPadding, vertical = 6.dp)
                            .testTag("status_feedback_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearBanner() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "بستن پیام",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Main Content Area
                Box(modifier = Modifier.weight(1f)) {
                    when (subDestination) {
                        SubDestination.SMS_CENTER -> {
                            SmsIntelligenceCenterScreen(
                                state = state,
                                onBack = { subDestination = SubDestination.NONE },
                                onAnalyzeSms = { sender, body -> viewModel.analyzeAndIngestSms(sender, body) },
                                onConfirmCandidate = { recId, accId, catId, bankId ->
                                    viewModel.confirmSmsCandidate(recId, accId, catId, bankId)
                                },
                                onIgnoreCandidate = { recId -> viewModel.ignoreSmsCandidate(recId) }
                            )
                        }
                        SubDestination.DEBTS_AND_CONTACTS -> {
                            ContactsAndDebtsScreen(
                                state = state,
                                onBack = { subDestination = SubDestination.NONE },
                                onAddContactAndDebt = { name, phone, kind, amt, due, title, note ->
                                    viewModel.addContactAndDebt(name, phone, kind, amt, due, title, note)
                                },
                                onSettleDebt = { debtId, accId, amt ->
                                    viewModel.settleDebt(debtId, accId, amt)
                                }
                            )
                        }
                        SubDestination.DOUBLE_ENTRY_LEDGER -> {
                            DoubleEntryLedgerAndAuditScreen(
                                state = state,
                                onBack = { subDestination = SubDestination.NONE }
                            )
                        }
                        SubDestination.NONE -> {
                            when (currentTab) {
                                AccountixDestination.HOME -> {
                                    DashboardScreen(
                                        state = state,
                                        onTogglePrivacy = { viewModel.togglePrivacyMask() },
                                        onQuickAddTx = { kind ->
                                            addTxInitialKind = kind
                                            showAddTxSheet = true
                                        },
                                        onOpenSmsCenter = { subDestination = SubDestination.SMS_CENTER },
                                        onOpenDebts = { subDestination = SubDestination.DEBTS_AND_CONTACTS },
                                        onOpenLedger = { subDestination = SubDestination.DOUBLE_ENTRY_LEDGER },
                                        onNavigateTransactionsWithFilter = { kindFilter ->
                                            transactionKindFilter = kindFilter
                                            currentTab = AccountixDestination.TRANSACTIONS
                                        },
                                        onVoidTransaction = { tx -> viewModel.voidTransaction(tx) }
                                    )
                                }
                                AccountixDestination.TRANSACTIONS -> {
                                    TransactionsScreen(
                                        state = state,
                                        initialKindFilter = transactionKindFilter,
                                        onAddTransactionClick = { kind ->
                                            addTxInitialKind = kind
                                            showAddTxSheet = true
                                        },
                                        onVoidTransaction = { tx -> viewModel.voidTransaction(tx) }
                                    )
                                }
                                AccountixDestination.ACCOUNTS -> {
                                    AccountsScreen(
                                        state = state,
                                        onAddAccount = { name, type, bankId, masked, opening, color, note ->
                                            viewModel.addAccount(name, type, bankId, masked, opening, color, note)
                                        },
                                        onReconcileAccount = { accId, actualAmt, reason ->
                                            viewModel.reconcileAccount(accId, actualAmt, reason)
                                        }
                                    )
                                }
                                AccountixDestination.REPORTS -> {
                                    ReportsScreen(
                                        state = state,
                                        onExportCsvClick = {
                                            scope.launch {
                                                csvPreviewContent = viewModel.repository.exportTransactionsCsv(state.currencyUnit)
                                            }
                                        },
                                        csvPreviewContent = csvPreviewContent,
                                        onDismissCsvPreview = { csvPreviewContent = null }
                                    )
                                }
                                AccountixDestination.MORE -> {
                                    MoreAndSettingsHubScreen(
                                        state = state,
                                        onOpenSmsCenter = { subDestination = SubDestination.SMS_CENTER },
                                        onOpenDebts = { subDestination = SubDestination.DEBTS_AND_CONTACTS },
                                        onOpenLedger = { subDestination = SubDestination.DOUBLE_ENTRY_LEDGER },
                                        onCurrencyUnitChange = { viewModel.setCurrencyUnit(it) },
                                        onThemeModeChange = { viewModel.setThemeMode(it) },
                                        onVisualProfileChange = { viewModel.setVisualProfile(it) },
                                        onUsePersianDigitsChange = { viewModel.setUsePersianDigits(it) },
                                        onFlagSecureChange = { viewModel.setFlagSecure(it) },
                                        onSubscriptionTierChange = { viewModel.setSubscriptionTier(it) },
                                        onSetPin = { viewModel.setAppLockPin(it) },
                                        onLockNow = { viewModel.lockSessionNow() },
                                        onCreateEncryptedBackup = { passphrase ->
                                            scope.launch {
                                                viewModel.repository.createEncryptedBackupPayload(passphrase)
                                                    .onSuccess { cipher ->
                                                        encryptedBackupPayload = cipher
                                                        viewModel.showBanner("فایل پشتیبان رمزنگاری‌شده AES-GCM تولید و تست بازیابی آن با موفقیت تأیید شد.")
                                                    }
                                                    .onFailure {
                                                        viewModel.showBanner("خطا در بکاپ: ${it.message}")
                                                    }
                                            }
                                        },
                                        onVerifyEncryptedBackup = { cipher, passphrase ->
                                            viewModel.repository.verifyEncryptedBackupPayload(cipher, passphrase)
                                                .onSuccess { summary -> viewModel.showBanner(summary) }
                                                .onFailure { viewModel.showBanner("خطا در رمزگشایی: ${it.message}") }
                                        },
                                        encryptedBackupPayload = encryptedBackupPayload
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Glassmorphic Bottom Navigation Bar (§18.4, §18.7, §18.11, §18.12.2)
            // Explicitly applies navigationBarsPadding() so bottom system bar never clips it!
            FloatingGlassBottomBar(
                currentTab = currentTab,
                onSelectTab = { dest ->
                    subDestination = SubDestination.NONE
                    if (dest != AccountixDestination.TRANSACTIONS) {
                        transactionKindFilter = null
                    }
                    currentTab = dest
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }

    if (showAddTxSheet) {
        AddTransactionBottomSheet(
            state = state,
            initialKind = addTxInitialKind,
            onSuggestCategory = { title, kind -> viewModel.suggestCategoryForTitle(title, kind) },
            onDismiss = { showAddTxSheet = false },
            onSubmit = { kind, displayAmount, sourceAcc, destAcc, catId, contactId, title, note, dateLocal, tags ->
                viewModel.addTransaction(
                    kind = kind,
                    displayAmount = displayAmount,
                    sourceAccountId = sourceAcc,
                    destinationAccountId = destAcc,
                    categoryId = catId,
                    contactId = contactId,
                    title = title,
                    note = note,
                    dateLocal = dateLocal,
                    tags = tags
                )
            }
        )
    }
}

/**
 * Secondary Glass Surface Floating Navigation Bar (§18.4, §18.7, §18.12.2):
 * Semi-transparent glass tint, subtle border, and clear active indicator with both icon and Persian label.
 */
@Composable
fun FloatingGlassBottomBar(
    currentTab: AccountixDestination,
    onSelectTab: (AccountixDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .shadow(
                elevation = 8.dp,
                shape = ShapeTokens.card
            )
            .clip(ShapeTokens.card)
            .background(financeColors.glassSurfaceTint)
            .border(
                width = 1.dp,
                color = financeColors.glassBorder,
                shape = ShapeTokens.card
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("floating_glass_bottom_bar"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccountixDestination.entries.forEach { dest ->
            val isSelected = currentTab == dest
            val tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ShapeTokens.input)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else androidx.compose.ui.graphics.Color.Transparent
                    )
                    .clickable { onSelectTab(dest) }
                    .padding(vertical = 6.dp)
                    .testTag(dest.testTag),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = dest.icon,
                    contentDescription = dest.titleFa,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = dest.titleFa,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = tint
                )
            }
        }
    }
}

@Composable
private fun PinLockScreen(
    onUnlock: (String) -> Boolean
) {
    var enteredPin by rememberSaveable { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(SpacingTokens.xxl),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = ShapeTokens.heroCard,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(SpacingTokens.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SpacingTokens.md)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "قفل امنیتی Accountix",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "قفل امنیتی Accountix",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "برای ورود به فضای مالی، رمز PIN خود را وارد کنید",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = enteredPin,
                    onValueChange = {
                        enteredPin = it.filter { ch -> ch.isDigit() }.take(6)
                        errorMsg = null
                    },
                    label = { Text("رمز PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = ShapeTokens.input,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        if (!onUnlock(enteredPin)) {
                            errorMsg = "رمز واردشده صحیح نیست."
                        }
                    },
                    shape = ShapeTokens.input,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SpacingTokens.primaryButtonHeight)
                ) {
                    Text("بازگشایی قفل")
                }
            }
        }
    }
}
