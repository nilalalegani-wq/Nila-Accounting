package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.Money
import com.example.core.common.PersianDigits
import com.example.domain.sms.BankDirectory
import com.example.ui.AccountWithDerivedBalance
import com.example.ui.AccountixUiState
import com.example.ui.components.AccountSummaryCard
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.CategoryShareSlice
import com.example.ui.components.SolidSurfaceCard
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ShapeTokens
import com.example.ui.theme.SpacingTokens

/**
 * Accounts & Wallets Screen (§4.3 F-03 AC1–AC5, §18.7, §18.12.5):
 * Lists bank accounts, cash boxes, and digital wallets with balances strictly derived from the
 * Double-Entry LedgerEngine, plus balance reconciliation (مغایرت‌گیری) and account creation dialogs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountsScreen(
    state: AccountixUiState,
    onAddAccount: (
        name: String,
        type: String,
        bankId: Int?,
        maskedNumber: String,
        openingDisplayAmount: Long,
        colorHex: String,
        note: String
    ) -> Unit,
    onReconcileAccount: (accountId: String, actualDisplayAmount: Long, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var accountToReconcile by remember { mutableStateOf<AccountWithDerivedBalance?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SpacingTokens.screenHorizontalPadding),
        contentPadding = PaddingValues(top = SpacingTokens.md, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.md)
    ) {
        item(key = "acc_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "حساب‌ها و کیف‌پول‌ها",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "مانده مشتق از دفتر کل دوبل · پشتیبانی مغایرت‌گیری",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = { showCreateDialog = true },
                    shape = ShapeTokens.pill,
                    modifier = Modifier.testTag("add_account_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "افزودن حساب", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حساب جدید")
                }
            }
        }

        // Total Portfolio Summary Banner
        item(key = "acc_total_summary") {
            SolidSurfaceCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SpacingTokens.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "مجموع موجودی همه حساب‌های فعال",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val totalText = if (state.isPrivacyMasked) {
                            "•••٬•••٬••• ${state.currencyUnit.labelFa}"
                        } else {
                            Money(state.totalBalanceRial).format(
                                unit = state.currencyUnit,
                                usePersianDigits = state.usePersianDigits,
                                includeUnit = true
                            )
                        }
                        Text(
                            text = totalText,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = ShapeTokens.pill
                    ) {
                        val cStr = if (state.usePersianDigits) PersianDigits.toPersian(state.accounts.size.toString()) else state.accounts.size.toString()
                        Text(
                            text = "$cStr حساب فعال",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        items(state.accounts, key = { it.account.id }) { item ->
            val typeFa = when (item.account.type) {
                "bank" -> "حساب بانکی"
                "cash" -> "صندوق نقدی"
                "wallet" -> "کیف پول دیجیتال"
                "foreign" -> "حساب ارزی"
                else -> "سایر"
            }
            AccountSummaryCard(
                name = item.account.name,
                typeFa = typeFa,
                maskedNumber = item.account.accountNumberMasked.ifBlank { "بدون شماره" },
                balanceRial = item.derivedBalanceRial,
                accentHex = item.account.colorHex,
                currencyUnit = state.currencyUnit,
                isPrivacyMasked = state.isPrivacyMasked,
                usePersianDigits = state.usePersianDigits,
                onReconcileClick = { accountToReconcile = item }
            )
        }
    }

    // Create Account Dialog (§4.3 AC1)
    if (showCreateDialog) {
        var name by rememberSaveable { mutableStateOf("") }
        var type by rememberSaveable { mutableStateOf("bank") }
        var selectedBankId by rememberSaveable { mutableStateOf<Int?>(21) }
        var maskedNum by rememberSaveable { mutableStateOf("") }
        var openingInput by rememberSaveable { mutableStateOf("") }
        var note by rememberSaveable { mutableStateOf("") }

        val popularBanks = remember {
            listOf(21, 22, 30, 12, 26, 25, 17, 5, 14, 20, 41).mapNotNull { BankDirectory.getById(it) }
        }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("تعریف حساب یا کیف پول جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("نام حساب (مثلاً بانک سامان)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_account_name_input")
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "bank" to "بانکی",
                            "cash" to "صندوق نقدی",
                            "wallet" to "کیف‌پول دیجیتال",
                            "foreign" to "ارزی"
                        ).forEach { (k, label) ->
                            FilterChip(
                                selected = type == k,
                                onClick = { type = k },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (type == "bank") {
                        Text("انتخاب بانک (برای تطبیق پیامک هوشمند):", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            popularBanks.forEach { bank ->
                                FilterChip(
                                    selected = selectedBankId == bank.id,
                                    onClick = {
                                        selectedBankId = bank.id
                                        if (name.isBlank()) name = bank.nameFa
                                    },
                                    label = { Text(bank.nameFa) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = maskedNum,
                        onValueChange = { maskedNum = it },
                        label = { Text("۴ رقم آخر حساب یا کارت (اختیاری)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = openingInput,
                        onValueChange = { openingInput = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                        label = { Text("موجودی افتتاحیه (${state.currencyUnit.labelFa})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_account_opening_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val openingVal = PersianDigits.parseCleanLong(openingInput) ?: 0L
                            val colorHex = selectedBankId?.let { BankDirectory.getById(it)?.colorHex } ?: "#5267D8"
                            onAddAccount(
                                name,
                                type,
                                if (type == "bank") selectedBankId else null,
                                maskedNum,
                                openingVal,
                                colorHex,
                                note
                            )
                            showCreateDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_new_account_button")
                ) {
                    Text("ساخت حساب و ثبت سند افتتاحیه")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    // Balance Reconciliation Dialog (§4.3 AC3)
    if (accountToReconcile != null) {
        val target = accountToReconcile!!
        val currentDisplay = target.derivedBalanceRial / state.currencyUnit.rialFactor
        var actualInput by rememberSaveable(target.account.id) {
            mutableStateOf(currentDisplay.toString())
        }
        var reason by rememberSaveable(target.account.id) {
            mutableStateOf("مغایرت‌گیری با موجودی واقعی بانک")
        }

        AlertDialog(
            onDismissRequest = { accountToReconcile = null },
            title = { Text("مغایرت‌گیری موجودی (${target.account.name})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                    val curFmt = Money(target.derivedBalanceRial).format(
                        unit = state.currencyUnit,
                        usePersianDigits = state.usePersianDigits
                    )
                    Text(
                        text = "موجودی فعلی در دفتر کل دوبل: $curFmt",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "موجودی واقعی حساب را وارد کنید تا در صورت وجود اختلاف، سند تعدیل خودکار دوبل و ردیف Audit ثبت شود:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = actualInput,
                        onValueChange = { actualInput = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                        label = { Text("موجودی واقعی (${state.currencyUnit.labelFa})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reconcile_actual_input")
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("توضیح سند تعدیل") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val actualVal = PersianDigits.parseCleanLong(actualInput) ?: currentDisplay
                        onReconcileAccount(target.account.id, actualVal, reason)
                        accountToReconcile = null
                    },
                    modifier = Modifier.testTag("confirm_reconcile_button")
                ) {
                    Text("ثبت سند تعدیل مغایرت‌گیری")
                }
            },
            dismissButton = {
                TextButton(onClick = { accountToReconcile = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

/**
 * Reports & Financial Analytics Screen (§4.6 F-06 AC1–AC5, §18.7, §18.12.5):
 * Simple P&L (سود و زیان: درآمد − هزینه), Category Breakdown Donut Chart + accessible text list,
 * Cash Flow monthly comparison, and CSV Export preview dialog.
 */
@Composable
fun ReportsScreen(
    state: AccountixUiState,
    onExportCsvClick: () -> Unit,
    csvPreviewContent: String?,
    onDismissCsvPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val categoriesMap = remember(state.categories) {
        state.categories.associateBy { it.id }
    }

    val paletteColors = listOf(
        Color(0xFF5267D8),
        Color(0xFF20A995),
        Color(0xFFD65B68),
        Color(0xFFB7791F),
        Color(0xFF7C3AED),
        Color(0xFF0284C7)
    )

    val expenseSlices = remember(state.transactions, state.categories) {
        val expenseTxs = state.transactions.filter { it.kind == "expense" && it.status != "void" }
        val totalExp = expenseTxs.sumOf { it.amountMinor }.coerceAtLeast(1L)
        expenseTxs
            .groupBy { it.categoryId ?: "other" }
            .entries
            .sortedByDescending { entry -> entry.value.sumOf { it.amountMinor } }
            .mapIndexed { idx, entry ->
                val sum = entry.value.sumOf { it.amountMinor }
                val catName = categoriesMap[entry.key]?.name ?: "سایر هزینه‌ها"
                val pct = ((sum * 100L) / totalExp).toInt().coerceIn(1, 100)
                CategoryShareSlice(
                    categoryName = catName,
                    amountRial = sum,
                    percentage = pct,
                    color = paletteColors[idx % paletteColors.size]
                )
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SpacingTokens.screenHorizontalPadding),
        contentPadding = PaddingValues(top = SpacingTokens.md, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.lg)
    ) {
        item(key = "rep_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "گزارش‌ها و تحلیل مالی",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "سود و زیان، تفکیک دسته‌ها و جریان نقدی شمسی",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = onExportCsvClick,
                    shape = ShapeTokens.pill,
                    modifier = Modifier.testTag("export_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = "خروجی CSV", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("خروجی CSV")
                }
            }
        }

        // 1. Profit & Loss Summary Card (§4.6 AC3: سود و زیان ساده = درآمد − هزینه)
        item(key = "pnl_card") {
            SolidSurfaceCard {
                Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                    Text(
                        text = "صورت سود و زیان و تراز ماه جاری",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(SpacingTokens.md))

                    val incFmt = Money(state.monthlyIncomeRial).format(state.currencyUnit, state.usePersianDigits)
                    val expFmt = Money(state.monthlyExpenseRial).format(state.currencyUnit, state.usePersianDigits)
                    val netFmt = Money(state.netMonthlyRial).format(
                        unit = state.currencyUnit,
                        usePersianDigits = state.usePersianDigits,
                        showSign = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("جمع درآمدهای شناسایی‌شده:", style = MaterialTheme.typography.bodyMedium)
                        Text(incFmt, style = MaterialTheme.typography.titleSmall, color = financeColors.income)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("جمع هزینه‌های ماه:", style = MaterialTheme.typography.bodyMedium)
                        Text(expFmt, style = MaterialTheme.typography.titleSmall, color = financeColors.expense)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "سود / مازاد خالص دوره (درآمد − هزینه):",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = netFmt,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (state.netMonthlyRial >= 0) financeColors.income else financeColors.expense
                        )
                    }
                }
            }
        }

        // 2. Category Breakdown Donut Chart + Accessible Text List (§4.6 AC1 & AC5)
        item(key = "category_donut_card") {
            SolidSurfaceCard {
                Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                    Text(
                        text = "تفکیک هزینه‌ها بر اساس دسته‌بندی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(SpacingTokens.sm))

                    val totalExpFormatted = Money(state.monthlyExpenseRial).format(
                        unit = state.currencyUnit,
                        usePersianDigits = state.usePersianDigits,
                        includeUnit = false
                    )
                    CategoryDonutChart(
                        slices = expenseSlices,
                        totalLabel = totalExpFormatted,
                        currencyUnit = state.currencyUnit,
                        usePersianDigits = state.usePersianDigits
                    )
                }
            }
        }

        // 3. Monthly Cash Flow Bar Chart + Text Table (§4.6 AC2 & AC5)
        item(key = "cashflow_report_card") {
            SolidSurfaceCard {
                Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                    CashFlowBarChart(
                        points = state.cashFlowPoints,
                        currencyUnit = state.currencyUnit,
                        usePersianDigits = state.usePersianDigits
                    )
                    Spacer(modifier = Modifier.height(SpacingTokens.md))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(SpacingTokens.sm))
                    Text(
                        text = "جدول متنی جریان نقدی ماهانه (معادل دسترس‌پذیری):",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    state.cashFlowPoints.forEach { pt ->
                        val inc = Money(pt.incomeRial).format(state.currencyUnit, state.usePersianDigits)
                        val exp = Money(pt.expenseRial).format(state.currencyUnit, state.usePersianDigits)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(pt.monthLabelFa, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("ورودی: $inc | خروجی: $exp", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (csvPreviewContent != null) {
        AlertDialog(
            onDismissRequest = onDismissCsvPreview,
            title = { Text("خروجی CSV گزارش تراکنش‌ها آماده شد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "پیش‌نمایش ساختار CSV تولیدشده با تاریخ شمسی و مبالغ دقیق:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = ShapeTokens.input,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = csvPreviewContent.lines().take(8).joinToString("\n"),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(SpacingTokens.sm)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = onDismissCsvPreview) {
                    Text("بستن")
                }
            }
        )
    }
}
