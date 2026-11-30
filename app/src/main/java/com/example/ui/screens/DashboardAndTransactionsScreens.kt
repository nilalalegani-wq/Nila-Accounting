package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.JalaliDate
import com.example.core.common.Money
import com.example.core.common.PersianDigits
import com.example.core.database.TransactionEntity
import com.example.ui.AccountixUiState
import com.example.ui.components.BalanceHeroCard
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.MonthlySummaryRow
import com.example.ui.components.QuickActionButton
import com.example.ui.components.SolidSurfaceCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ShapeTokens
import com.example.ui.theme.SpacingTokens

/**
 * Dashboard Screen (§4.1 F-01 AC1–AC6, §18.7, §18.11, §18.12.5).
 */
@Composable
fun DashboardScreen(
    state: AccountixUiState,
    onTogglePrivacy: () -> Unit,
    onQuickAddTx: (String) -> Unit,
    onOpenSmsCenter: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenLedger: () -> Unit,
    onNavigateTransactionsWithFilter: (String?) -> Unit,
    onVoidTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val todayJalali = remember { JalaliDate.today() }
    val pendingSmsCount = remember(state.smsRecords) {
        state.smsRecords.count { it.status == "READY_FOR_CONFIRMATION" || it.status == "REVIEW_REQUIRED" }
    }

    val accountsMap = remember(state.accounts) {
        state.accounts.associate { it.account.id to it.account.name }
    }
    val categoriesMap = remember(state.categories) {
        state.categories.associate { it.id to it.name }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SpacingTokens.screenHorizontalPadding),
        contentPadding = PaddingValues(top = SpacingTokens.md, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.lg)
    ) {
        // 1. Top Greeting & Jalali Date Header (§18.11 Wireframe)
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "سلام، وقت بخیر",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "پلتفرم حسابداری دوبل Accountix · ${state.subscriptionTier.badgeFa}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = ShapeTokens.pill
                ) {
                    Text(
                        text = todayJalali.formatReadable(state.usePersianDigits),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 2. Hero Balance Card (§4.1 AC1, §18.4, §18.8)
        item(key = "hero_balance") {
            BalanceHeroCard(
                totalBalanceRial = state.totalBalanceRial,
                monthlyIncomeRial = state.monthlyIncomeRial,
                monthlyExpenseRial = state.monthlyExpenseRial,
                monthlyChangePercent = state.monthlyChangePercent,
                currencyUnit = state.currencyUnit,
                isPrivacyMasked = state.isPrivacyMasked,
                usePersianDigits = state.usePersianDigits,
                onTogglePrivacy = onTogglePrivacy,
                onOpenLedger = onOpenLedger
            )
        }

        // 3. Quick Actions Row (§18.8: واریز، برداشت، انتقال، پیامک هوشمند)
        item(key = "quick_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
            ) {
                QuickActionButton(
                    title = "ثبت واریز",
                    icon = Icons.Default.ArrowDownward,
                    tintColor = financeColors.income,
                    containerColor = financeColors.incomeContainer,
                    testTag = "quick_action_income",
                    onClick = { onQuickAddTx("income") },
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    title = "ثبت برداشت",
                    icon = Icons.Default.ArrowUpward,
                    tintColor = financeColors.expense,
                    containerColor = financeColors.expenseContainer,
                    testTag = "quick_action_expense",
                    onClick = { onQuickAddTx("expense") },
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    title = "انتقال وجه",
                    icon = Icons.AutoMirrored.Filled.CompareArrows,
                    tintColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    testTag = "quick_action_transfer",
                    onClick = { onQuickAddTx("transfer") },
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    title = "پیامک بانکی",
                    icon = Icons.Default.Sms,
                    tintColor = financeColors.accentTeal,
                    containerColor = MaterialTheme.colorScheme.surface,
                    testTag = "quick_action_sms",
                    onClick = onOpenSmsCenter,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Monthly Income & Expense Summary (§4.1 AC2)
        item(key = "monthly_summary") {
            MonthlySummaryRow(
                monthlyIncomeRial = state.monthlyIncomeRial,
                monthlyExpenseRial = state.monthlyExpenseRial,
                currencyUnit = state.currencyUnit,
                isPrivacyMasked = state.isPrivacyMasked,
                usePersianDigits = state.usePersianDigits,
                onIncomeClick = { onNavigateTransactionsWithFilter("income") },
                onExpenseClick = { onNavigateTransactionsWithFilter("expense") }
            )
        }

        // 5. SMS Review Queue Alert Banner (if pending SMS candidates exist)
        if (pendingSmsCount > 0) {
            item(key = "sms_alert_card") {
                val countFa = if (state.usePersianDigits) PersianDigits.toPersian(pendingSmsCount.toString()) else pendingSmsCount.toString()
                Surface(
                    color = financeColors.warningContainer,
                    shape = ShapeTokens.panel,
                    border = BorderStroke(1.dp, financeColors.warning.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeTokens.panel)
                        .clickable { onOpenSmsCenter() }
                        .testTag("sms_pending_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(SpacingTokens.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sms,
                                contentDescription = "صف بررسی پیامک",
                                tint = financeColors.warning
                            )
                            Spacer(modifier = Modifier.width(SpacingTokens.sm))
                            Column {
                                Text(
                                    text = "$countFa پیامک بانکی آماده بررسی و ثبت در دفتر کل",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "هیچ پیامکی بدون تأیید شما وارد سند حسابداری قطعی نمی‌شود",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "بررسی ←",
                            style = MaterialTheme.typography.labelLarge,
                            color = financeColors.warning
                        )
                    }
                }
            }
        }

        // 6. Debts & Receivables Summary Card (§4.1 AC4) + Double-Entry Ledger Access
        item(key = "debts_and_ledger_cards") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpacingTokens.md)
            ) {
                SolidSurfaceCard(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ShapeTokens.card)
                        .clickable { onOpenDebts() }
                        .testTag("dashboard_debts_card")
                ) {
                    Column(modifier = Modifier.padding(SpacingTokens.md)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.People,
                                contentDescription = "اشخاص و بدهی‌ها",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "اشخاص، طلب و بدهی",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val recText = if (state.isPrivacyMasked) "•••" else Money(state.totalReceivableRial).format(state.currencyUnit, state.usePersianDigits)
                        val payText = if (state.isPrivacyMasked) "•••" else Money(state.totalPayableRial).format(state.currencyUnit, state.usePersianDigits)
                        Text(
                            text = "طلب: $recText",
                            style = MaterialTheme.typography.labelMedium,
                            color = financeColors.income
                        )
                        Text(
                            text = "بدهی: $payText",
                            style = MaterialTheme.typography.labelMedium,
                            color = financeColors.expense
                        )
                    }
                }

                SolidSurfaceCard(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ShapeTokens.card)
                        .clickable { onOpenLedger() }
                        .testTag("dashboard_ledger_card")
                ) {
                    Column(modifier = Modifier.padding(SpacingTokens.md)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = "دفتر روزنامه دوبل",
                                tint = financeColors.accentTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "موتور حسابداری دوبل",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val docCountStr = if (state.usePersianDigits) PersianDigits.toPersian(state.documents.size.toString()) else state.documents.size.toString()
                        Text(
                            text = "$docCountStr سند قطعی متوازن",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.isDoubleEntryBalanced) "Σ بدهکار = Σ بستانکار ✓" else "نیازمند بررسی",
                            style = MaterialTheme.typography.labelSmall,
                            color = financeColors.income
                        )
                    }
                }
            }
        }

        // 7. Cash Flow Chart (§4.1 AC3)
        item(key = "cashflow_chart") {
            SolidSurfaceCard {
                Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                    CashFlowBarChart(
                        points = state.cashFlowPoints,
                        currencyUnit = state.currencyUnit,
                        usePersianDigits = state.usePersianDigits
                    )
                }
            }
        }

        // 8. Recent Transactions List (§18.11 Wireframe)
        item(key = "recent_transactions_card") {
            SolidSurfaceCard {
                Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "آخرین تراکنش‌ها",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "مشاهده همه ←",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { onNavigateTransactionsWithFilter(null) }
                                .padding(4.dp)
                                .testTag("view_all_tx_button")
                        )
                    }

                    Spacer(modifier = Modifier.height(SpacingTokens.sm))

                    if (state.transactions.isEmpty()) {
                        // First-run Empty State (§4.1 AC6)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SpacingTokens.xl),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "هنوز تراکنشی ثبت نشده است",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "۱. حساب اول را بسازید ← ۲. اولین تراکنش را ثبت کنید",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val recent = state.transactions.take(6)
                        recent.forEachIndexed { idx, tx ->
                            TransactionRowItem(
                                transaction = tx,
                                accountName = accountsMap[tx.sourceAccountId] ?: "حساب",
                                destinationAccountName = tx.destinationAccountId?.let { accountsMap[it] },
                                categoryName = tx.categoryId?.let { categoriesMap[it] } ?: "عمومی",
                                currencyUnit = state.currencyUnit,
                                isPrivacyMasked = state.isPrivacyMasked,
                                usePersianDigits = state.usePersianDigits,
                                onVoidWithCorrection = onVoidTransaction
                            )
                            if (idx < recent.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Transactions Screen (§4.2 F-02 AC1–AC8, §18.7, §18.12.5):
 * Search across title/note/amount/tag, filter chips (All / Income / Expense / Transfer / Account),
 * and Jalali day grouping with daily headers and daily net total.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    state: AccountixUiState,
    initialKindFilter: String?,
    onAddTransactionClick: (String) -> Unit,
    onVoidTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedKind by rememberSaveable(initialKindFilter) { mutableStateOf(initialKindFilter) }
    var selectedAccountId by rememberSaveable { mutableStateOf<String?>(null) }

    val accountsMap = remember(state.accounts) {
        state.accounts.associate { it.account.id to it.account.name }
    }
    val categoriesMap = remember(state.categories) {
        state.categories.associate { it.id to it.name }
    }

    val filteredTransactions = remember(state.transactions, searchQuery, selectedKind, selectedAccountId) {
        val q = PersianDigits.toEnglish(searchQuery.trim())
        state.transactions.filter { tx ->
            val kindOk = selectedKind == null || tx.kind == selectedKind
            val accOk = selectedAccountId == null || tx.sourceAccountId == selectedAccountId || tx.destinationAccountId == selectedAccountId
            val queryOk = q.isEmpty() ||
                tx.title.contains(q, ignoreCase = true) ||
                tx.note.contains(q, ignoreCase = true) ||
                tx.tags.contains(q, ignoreCase = true) ||
                tx.amountMinor.toString().contains(q)
            kindOk && accOk && queryOk
        }
    }

    // Group by Jalali day (§4.2 AC8)
    val groupedByDate = remember(filteredTransactions) {
        filteredTransactions.groupBy { it.dateLocal }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SpacingTokens.screenHorizontalPadding),
        contentPadding = PaddingValues(top = SpacingTokens.md, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.md)
    ) {
        item(key = "tx_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "فهرست تراکنش‌ها",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "گروه‌بندی روزانه شمسی · اصلاح فقط با سند برگشتی دوبل",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = { onAddTransactionClick(selectedKind ?: "expense") },
                    shape = ShapeTokens.pill,
                    modifier = Modifier.testTag("add_tx_top_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "ثبت تراکنش", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ثبت جدید")
                }
            }
        }

        // Search & Filter Controls (§4.2 AC7)
        item(key = "tx_search_and_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("جست‌وجو در عنوان، یادداشت، برچسب یا مبلغ...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "جست‌وجو") },
                    singleLine = true,
                    shape = ShapeTokens.input,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_search_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
                ) {
                    val filters = listOf(
                        null to "همه (${filteredTransactions.size})",
                        "income" to "واریز / درآمد",
                        "expense" to "برداشت / هزینه",
                        "transfer" to "انتقال داخلی"
                    )
                    filters.forEach { (kindKey, label) ->
                        FilterChip(
                            selected = selectedKind == kindKey,
                            onClick = { selectedKind = kindKey },
                            label = { Text(label) },
                            modifier = Modifier.testTag("filter_chip_${kindKey ?: "all"}")
                        )
                    }
                }

                // Account Filter Chips
                if (state.accounts.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
                    ) {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = { selectedAccountId = null },
                            label = { Text("همه حساب‌ها") }
                        )
                        state.accounts.forEach { accWithBal ->
                            FilterChip(
                                selected = selectedAccountId == accWithBal.account.id,
                                onClick = {
                                    selectedAccountId = if (selectedAccountId == accWithBal.account.id) null else accWithBal.account.id
                                },
                                label = { Text(accWithBal.account.name) }
                            )
                        }
                    }
                }
            }
        }

        if (groupedByDate.isEmpty()) {
            item(key = "empty_search_state") {
                SolidSurfaceCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SpacingTokens.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "هیچ تراکنشی با فیلترهای انتخابی یافت نشد",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "فیلترها را پاک کنید یا یک تراکنش جدید ثبت نمایید.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(SpacingTokens.md))
                        OutlinedButton(
                            onClick = {
                                searchQuery = ""
                                selectedKind = null
                                selectedAccountId = null
                            }
                        ) {
                            Text("پاک‌سازی فیلترها")
                        }
                    }
                }
            }
        } else {
            groupedByDate.forEach { (dateIso, dayTxs) ->
                item(key = "day_group_$dateIso") {
                    val jalaliDate = JalaliDate.fromIsoLocalString(dateIso)
                    val dayNetRial = dayTxs.sumOf {
                        when (it.kind) {
                            "income" -> it.amountMinor
                            "expense" -> -it.amountMinor
                            else -> 0L
                        }
                    }
                    val dayNetFormatted = Money(dayNetRial).format(
                        unit = state.currencyUnit,
                        usePersianDigits = state.usePersianDigits,
                        includeUnit = true,
                        showSign = true
                    )

                    SolidSurfaceCard {
                        Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = jalaliDate.formatReadable(state.usePersianDigits),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "تراز روز: $dayNetFormatted",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(SpacingTokens.sm))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                            dayTxs.forEachIndexed { idx, tx ->
                                TransactionRowItem(
                                    transaction = tx,
                                    accountName = accountsMap[tx.sourceAccountId] ?: "حساب",
                                    destinationAccountName = tx.destinationAccountId?.let { accountsMap[it] },
                                    categoryName = tx.categoryId?.let { categoriesMap[it] } ?: "عمومی",
                                    currencyUnit = state.currencyUnit,
                                    isPrivacyMasked = state.isPrivacyMasked,
                                    usePersianDigits = state.usePersianDigits,
                                    onVoidWithCorrection = onVoidTransaction
                                )
                                if (idx < dayTxs.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared 3-Tap Transaction Entry Modal BottomSheet (§1.2, §4.2 AC1–AC3, §4.4 AC3, §18.8, §18.12.5):
 * Supports Income / Expense / Internal Transfer, smart category auto-suggestion, Jalali date picker,
 * live 3-digit separator preview, and Double-Entry journal preview before commit.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionBottomSheet(
    state: AccountixUiState,
    initialKind: String,
    onSuggestCategory: (String, String) -> String?,
    onDismiss: () -> Unit,
    onSubmit: (
        kind: String,
        displayAmount: Long,
        sourceAccountId: String,
        destinationAccountId: String?,
        categoryId: String?,
        contactId: String?,
        title: String,
        note: String,
        dateLocal: String,
        tags: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current

    var kind by rememberSaveable { mutableStateOf(initialKind) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var noteInput by rememberSaveable { mutableStateOf("") }
    var tagsInput by rememberSaveable { mutableStateOf("") }
    var showAdvancedFields by rememberSaveable { mutableStateOf(false) }

    val firstAccountId = state.accounts.firstOrNull()?.account?.id ?: ""
    val secondAccountId = state.accounts.getOrNull(1)?.account?.id ?: firstAccountId

    var sourceAccountId by rememberSaveable { mutableStateOf(firstAccountId) }
    var destinationAccountId by rememberSaveable { mutableStateOf(secondAccountId) }

    val matchingCategories = remember(state.categories, kind) {
        state.categories.filter { it.kind == kind || it.kind == "both" }
    }
    var selectedCategoryId by rememberSaveable(kind) {
        mutableStateOf(matchingCategories.firstOrNull()?.id)
    }
    var smartSuggestedBadge by remember { mutableStateOf(false) }

    // Jalali date selector (Today / Yesterday / Custom day in current Jalali month)
    val todayJalali = remember { JalaliDate.today() }
    var selectedDateOffsetDays by rememberSaveable { mutableStateOf(0) }
    val selectedJalaliDate = remember(selectedDateOffsetDays) {
        todayJalali.plusDays(selectedDateOffsetDays)
    }

    var inlineError by remember { mutableStateOf<String?>(null) }

    val parsedAmount = remember(amountInput) {
        PersianDigits.parseCleanLong(amountInput) ?: 0L
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = ShapeTokens.bottomSheetTop,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpacingTokens.xl)
                .padding(bottom = SpacingTokens.xxl),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.md)
        ) {
            Text(
                text = "ثبت سریع سند مالی و تراکنش",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // 1. Transaction Kind Selector (واریز / برداشت / انتقال)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
            ) {
                val kinds = listOf(
                    Triple("expense", "برداشت / هزینه", financeColors.expense),
                    Triple("income", "واریز / درآمد", financeColors.income),
                    Triple("transfer", "انتقال بین حساب", MaterialTheme.colorScheme.primary)
                )
                kinds.forEach { (k, label, activeColor) ->
                    val isSelected = kind == k
                    Surface(
                        color = if (isSelected) activeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = ShapeTokens.input,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 0.dp,
                            color = if (isSelected) activeColor else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(ShapeTokens.input)
                            .clickable {
                                kind = k
                                inlineError = null
                            }
                            .testTag("sheet_kind_$k")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2. Prominent Amount Input with Live 3-Digit Formatting (§18.8, §18.12.6)
            OutlinedTextField(
                value = amountInput,
                onValueChange = { raw ->
                    amountInput = raw.filter { it.isDigit() || it in '۰'..'۹' || it == ',' || it == '٬' }
                    inlineError = null
                },
                label = { Text("مبلغ (${state.currencyUnit.labelFa})") },
                placeholder = { Text("مثلاً ۸۵۰٬۰۰۰") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = ShapeTokens.input,
                supportingText = {
                    if (parsedAmount > 0L) {
                        val preview = PersianDigits.toPersian(Money.formatThreeDigits(parsedAmount))
                        Text("پیش‌نمایش مبلغ: $preview ${state.currencyUnit.labelFa}")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_amount_input")
            )

            // Quick Preset Amounts for 3-Tap Speed (§1.2)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
            ) {
                val presets = listOf(150_000L, 500_000L, 1_500_000L, 5_000_000L)
                presets.forEach { presetVal ->
                    val label = PersianDigits.toPersian(Money.formatThreeDigits(presetVal))
                    FilterChip(
                        selected = parsedAmount == presetVal,
                        onClick = { amountInput = presetVal.toString() },
                        label = { Text("+ $label") }
                    )
                }
            }

            // 3. Title with Smart Category Auto-Suggestion (§4.4 AC3)
            OutlinedTextField(
                value = titleInput,
                onValueChange = { newTitle ->
                    titleInput = newTitle
                    if (kind != "transfer") {
                        val suggested = onSuggestCategory(newTitle, kind)
                        if (suggested != null && suggested != selectedCategoryId) {
                            selectedCategoryId = suggested
                            smartSuggestedBadge = true
                        }
                    }
                },
                label = { Text("عنوان تراکنش (با پیشنهاد هوشمند دسته‌بندی)") },
                placeholder = { Text("مثلاً خرید سوپرمارکت، اسنپ، حقوق...") },
                singleLine = true,
                shape = ShapeTokens.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_title_input")
            )

            // 4. Account Selection (Source & Destination for Transfer)
            Text(
                text = if (kind == "transfer") "حساب مبدأ (برداشت):" else "حساب مرتبط:",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                state.accounts.forEach { accWithBal ->
                    FilterChip(
                        selected = sourceAccountId == accWithBal.account.id,
                        onClick = { sourceAccountId = accWithBal.account.id },
                        label = { Text(accWithBal.account.name) }
                    )
                }
            }

            if (kind == "transfer") {
                Text(
                    text = "حساب مقصد (واریز):",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                    state.accounts.forEach { accWithBal ->
                        FilterChip(
                            selected = destinationAccountId == accWithBal.account.id,
                            onClick = { destinationAccountId = accWithBal.account.id },
                            label = { Text(accWithBal.account.name) }
                        )
                    }
                }
            } else {
                // Category Selection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "دسته‌بندی:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (smartSuggestedBadge) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "پیشنهاد هوشمند",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "انتخاب خودکار از سابقه",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                    matchingCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                selectedCategoryId = cat.id
                                smartSuggestedBadge = false
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            // 5. Jalali Date Quick Selector (§10)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تاریخ شمسی: ${selectedJalaliDate.formatReadable(state.usePersianDigits)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "امروز", -1 to "دیروز", -2 to "۲ روز قبل").forEach { (offset, label) ->
                        FilterChip(
                            selected = selectedDateOffsetDays == offset,
                            onClick = { selectedDateOffsetDays = offset },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // 6. Progressive Disclosure for optional fields (§18.12.1)
            Text(
                text = if (showAdvancedFields) "بستن جزئیات تکمیلی ▲" else "افزودن یادداشت و برچسب (اختیاری) ▼",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable { showAdvancedFields = !showAdvancedFields }
                    .padding(vertical = 4.dp)
            )

            if (showAdvancedFields) {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("توضیح / یادداشت") },
                    singleLine = true,
                    shape = ShapeTokens.input,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { tagsInput = it },
                    label = { Text("برچسب‌ها (با کاما جدا کنید)") },
                    singleLine = true,
                    shape = ShapeTokens.input,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (inlineError != null) {
                Text(
                    text = inlineError!!,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Submit CTA (§18.6: 54dp height)
            Button(
                onClick = {
                    if (parsedAmount <= 0L) {
                        inlineError = "لطفاً یک مبلغ معتبر بزرگتر از صفر وارد کنید."
                        return@Button
                    }
                    if (sourceAccountId.isBlank()) {
                        inlineError = "لطفاً حساب مرتبط را انتخاب کنید."
                        return@Button
                    }
                    if (kind == "transfer" && sourceAccountId == destinationAccountId) {
                        inlineError = "در انتقال وجه، حساب مبدأ و مقصد باید متفاوت باشند."
                        return@Button
                    }
                    onSubmit(
                        kind,
                        parsedAmount,
                        sourceAccountId,
                        if (kind == "transfer") destinationAccountId else null,
                        if (kind == "transfer") null else selectedCategoryId,
                        null,
                        titleInput,
                        noteInput,
                        selectedJalaliDate.toIsoLocalString(),
                        tagsInput
                    )
                    onDismiss()
                },
                shape = ShapeTokens.input,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SpacingTokens.primaryButtonHeight)
                    .testTag("sheet_submit_tx_button")
            ) {
                Text(
                    text = "ثبت قطعی تراکنش و سند دوبل",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
