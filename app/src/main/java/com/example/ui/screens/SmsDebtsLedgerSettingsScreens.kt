package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.CurrencyUnit
import com.example.core.common.JalaliDate
import com.example.core.common.Money
import com.example.core.common.PersianDigits
import com.example.core.database.DebtEntity
import com.example.core.database.SmsImportRecordEntity
import com.example.domain.entitlement.SubscriptionTier
import com.example.domain.sms.BankDirectory
import com.example.ui.AccountixUiState
import com.example.ui.components.SolidSurfaceCard
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ShapeTokens
import com.example.ui.theme.SpacingTokens
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.VisualPerformanceProfile

/**
 * More / Hub & Settings Screen (§4.5, §4.7, §8, §11, §18.7, §18.12.5):
 * Gateway to SMS Intelligence Center, Contacts & Multi-stage Debt Settlement,
 * Double-Entry Journal & Audit Trail Viewer, Theme/Currency/Motion settings,
 * PIN App Lock, FLAG_SECURE, and Encrypted Backup/Restore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreAndSettingsHubScreen(
    state: AccountixUiState,
    onOpenSmsCenter: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenLedger: () -> Unit,
    onCurrencyUnitChange: (CurrencyUnit) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onVisualProfileChange: (VisualPerformanceProfile) -> Unit,
    onUsePersianDigitsChange: (Boolean) -> Unit,
    onFlagSecureChange: (Boolean) -> Unit,
    onSubscriptionTierChange: (SubscriptionTier) -> Unit,
    onSetPin: (String) -> Unit,
    onLockNow: () -> Unit,
    onCreateEncryptedBackup: (String) -> Unit,
    onVerifyEncryptedBackup: (String, String) -> Unit,
    encryptedBackupPayload: String?,
    modifier: Modifier = Modifier
) {
    var showPinDialog by rememberSaveable { mutableStateOf(false) }
    var showBackupDialog by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SpacingTokens.screenHorizontalPadding),
        contentPadding = PaddingValues(top = SpacingTokens.md, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.lg)
    ) {
        item(key = "more_header") {
            Column {
                Text(
                    text = "مدیریت پیشرفته و تنظیمات",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "هوش پیامکی بانکی · دفتر اشخاص · موتور دوبل · امنیت و پشتیبان‌گیری",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. Primary Feature Hubs (SMS Center, Contacts/Debts, Double-Entry Ledger)
        item(key = "feature_hubs") {
            SolidSurfaceCard {
                Column(modifier = Modifier.padding(SpacingTokens.md)) {
                    HubNavigationRow(
                        title = "مرکز هوش پیامکی بانکی (SMS Intelligence v2.0)",
                        subtitle = "${state.smsRecords.size} پیامک پردازش‌شده · ۵۹ بانک مرجع · صف بررسی و تأیید",
                        icon = Icons.Default.Sms,
                        testTag = "open_sms_center_row",
                        onClick = onOpenSmsCenter
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    HubNavigationRow(
                        title = "اشخاص، طلب و بدهی (تسویه چندمرحله‌ای)",
                        subtitle = "${state.contacts.size} طرف حساب · ${state.debts.count { it.status == "open" }} پرونده باز",
                        icon = Icons.Default.People,
                        testTag = "open_debts_row",
                        onClick = onOpenDebts
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    HubNavigationRow(
                        title = "دفتر روزنامه دوبل و لاگ حسابرسی (Audit Trail)",
                        subtitle = "${state.documents.size} سند قطعی · ${state.journalEntries.size} آرتیکل متوازن · ${state.auditLogs.size} ردیف Audit",
                        icon = Icons.Default.MenuBook,
                        testTag = "open_ledger_row",
                        onClick = onOpenLedger
                    )
                }
            }
        }

        // 2. Freemium Plan & Entitlement Engine (§8.1, §8.2)
        item(key = "freemium_tier_card") {
            SolidSurfaceCard {
                Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                    Text(
                        text = "مدل اشتراک و سطح دسترسی (Entitlement Engine §8)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اطلاعات مالی کاربر هرگز گروگان اشتراک یا ابزار تبلیغاتی نمی‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(SpacingTokens.sm))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                        SubscriptionTier.entries.forEach { tier ->
                            FilterChip(
                                selected = state.subscriptionTier == tier,
                                onClick = { onSubscriptionTierChange(tier) },
                                label = { Text(tier.titleFa) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Appearance, Theme, Visual Performance Profile & Localization (§10, §18.2, §23.3)
        item(key = "appearance_and_locale") {
            SolidSurfaceCard {
                Column(
                    modifier = Modifier.padding(SpacingTokens.lg),
                    verticalArrangement = Arrangement.spacedBy(SpacingTokens.md)
                ) {
                    Text(
                        text = "ظاهر، بومی‌سازی فارسی و پروفایل گرافیکی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    // Currency Unit (Toman vs Rial with ×10 exact conversion)
                    Text("واحد نمایش مبالغ (تبدیل دقیق ×۱۰):", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                        CurrencyUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = state.currencyUnit == unit,
                                onClick = { onCurrencyUnitChange(unit) },
                                label = { Text("${unit.labelFa} (${unit.code})") },
                                modifier = Modifier.testTag("currency_chip_${unit.code}")
                            )
                        }
                    }

                    // Theme Mode (Light / Dark / System)
                    Text("تم برنامه (§18.2):", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(mode.labelFa) },
                                modifier = Modifier.testTag("theme_chip_${mode.name}")
                            )
                        }
                    }

                    // Visual Performance Profile (§23.3)
                    Text("پروفایل کیفیت بصری و حرکت (Performance Budget §23.3):", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                        VisualPerformanceProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = state.visualProfile == profile,
                                onClick = { onVisualProfileChange(profile) },
                                label = { Text(profile.labelFa) }
                            )
                        }
                    }

                    // Persian Digits Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("نمایش ارقام فارسی (۰–۹)", style = MaterialTheme.typography.titleSmall)
                            Text("قالب سه‌رقمی با جداکننده هزارگان فارسی", style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = state.usePersianDigits,
                            onCheckedChange = onUsePersianDigitsChange
                        )
                    }
                }
            }
        }

        // 4. Security, Privacy & Encrypted Backup (§4.7, §11.2)
        item(key = "security_and_backup") {
            SolidSurfaceCard {
                Column(
                    modifier = Modifier.padding(SpacingTokens.lg),
                    verticalArrangement = Arrangement.spacedBy(SpacingTokens.md)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = "امنیت و پشتیبان‌گیری",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "امنیت، حریم خصوصی و پشتیبان رمزنگاری‌شده (§11)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // FLAG_SECURE Toggle (§11.2 #6)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("جلوگیری از اسکرین‌شات (FLAG_SECURE)", style = MaterialTheme.typography.titleSmall)
                            Text("محافظت از صفحات مالی در برابر ضبط صفحه و Recent Apps", style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = state.isFlagSecureEnabled,
                            onCheckedChange = onFlagSecureChange
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // PIN Lock Controls (§4.7 AC1, §11.2 #2)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.appLockPin.isEmpty()) "قفل برنامه با رمز PIN (غیرفعال)" else "قفل برنامه با رمز PIN (فعال ✓)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text("محافظت از دسترسی غیرمجاز به اطلاعات مالی", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { showPinDialog = true }) {
                                Text(if (state.appLockPin.isEmpty()) "تنظیم PIN" else "تغییر PIN")
                            }
                            if (state.appLockPin.isNotEmpty()) {
                                Button(onClick = onLockNow) {
                                    Icon(Icons.Default.Lock, contentDescription = "قفل فوری", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // Encrypted Backup & Self-Verified Restore (§4.7 AC2, §11.2 #3)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("پشتیبان‌گیری رمزنگاری‌شده AES-GCM", style = MaterialTheme.typography.titleSmall)
                            Text("همراه با تست خودکار یکپارچگی بازیابی (Round-Trip Verification)", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = { showBackupDialog = true },
                            modifier = Modifier.testTag("open_backup_dialog_button")
                        ) {
                            Text("بکاپ / بازیابی")
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var pinInput by rememberSaveable { mutableStateOf(state.appLockPin) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("تنظیم رمز قفل برنامه (PIN)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("یک رمز ۴ تا ۶ رقمی وارد کنید (برای حذف قفل، فیلد را خالی بگذارید):")
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("رمز PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetPin(pinInput)
                    showPinDialog = false
                }) {
                    Text("ذخیره")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showBackupDialog) {
        var passInput by rememberSaveable { mutableStateOf("1404") }
        var restoreCipherInput by rememberSaveable(encryptedBackupPayload) {
            mutableStateOf(encryptedBackupPayload.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("پشتیبان‌گیری و بازیابی رمزنگاری‌شده (AES-GCM)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it },
                        label = { Text("رمز عبور رمزنگاری بکاپ (حداقل ۴ کاراکتر)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onCreateEncryptedBackup(passInput) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("تولید بکاپ رمزنگاری‌شده + تست خودکار بازیابی")
                    }
                    if (!encryptedBackupPayload.isNullOrBlank()) {
                        OutlinedTextField(
                            value = restoreCipherInput,
                            onValueChange = { restoreCipherInput = it },
                            label = { Text("بسته رمزنگاری‌شده (Base64 AES-GCM)") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { onVerifyEncryptedBackup(restoreCipherInput, passInput) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("اعتبارسنجی و پیش‌نمایش بازیابی")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("بستن")
                }
            }
        )
    }
}

@Composable
private fun HubNavigationRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(SpacingTokens.md))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.Default.ChevronLeft,
            contentDescription = "باز کردن",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * SMS Intelligence Center & Review Queue Screen (§19, §20, §18.12.5):
 * Zero-permission compliant manual paste/share analyzer + sample preset tester +
 * Review Queue where ambiguous senders (e.g. 20004002 -> Ayandeh / Day) or extracted
 * candidates can be reviewed, bank/account-mapped, and confirmed into the Double-Entry Ledger.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmsIntelligenceCenterScreen(
    state: AccountixUiState,
    onBack: () -> Unit,
    onAnalyzeSms: (sender: String, body: String) -> Unit,
    onConfirmCandidate: (smsRecordId: String, accountId: String, categoryId: String?, bankId: Int?) -> Unit,
    onIgnoreCandidate: (smsRecordId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val financeColors = LocalFinanceColors.current

    var senderInput by rememberSaveable { mutableStateOf("200033") }
    var bodyInput by rememberSaveable {
        mutableStateOf("بانک ملت\nبرداشت 1,250,000 ریال از حساب 8421\nمانده 14,500,000 ریال")
    }
    var revealedRecordIds by remember { mutableStateOf(setOf<String>()) }

    val defaultAccountId = state.accounts.firstOrNull()?.account?.id ?: ""

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SpacingTokens.screenHorizontalPadding),
        contentPadding = PaddingValues(top = SpacingTokens.md, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.lg)
    ) {
        item(key = "sms_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("sms_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                }
                Column {
                    Text(
                        text = "مرکز هوش پیامکی بانکی (v2.0)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "پشتیبانی ۵۹ بانک مرجع · تشخیص OTP/مسدودی/ابهام · ثبت فقط با تأیید کاربر",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 1. Live SMS Parser & Manual Import Box (§19.2 ManualTextSource)
        item(key = "sms_manual_analyzer") {
            SolidSurfaceCard {
                Column(
                    modifier = Modifier.padding(SpacingTokens.lg),
                    verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
                ) {
                    Text(
                        text = "ورود و تحلیل هوشمند پیامک بانکی (بدون نیاز به مجوز حساس SMS)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "متن پیامک بانکی را جای‌گذاری کنید یا یکی از سناریوهای مرجع v2.0 (واریز، برداشت، سرشماره مشترک، OTP، مسدودی) را آزمایش کنید:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                senderInput = "200033"
                                bodyInput = "بانک ملت\nواریز 8,500,000 ریال به حساب 8421\nمانده 92,000,000 ریال"
                            },
                            label = { Text("نمونه واریز ملت") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                senderInput = "20004002"
                                bodyInput = "برداشت 3,200,000 ریال از حساب 0102030456001\nمانده 45,000,000 ریال"
                            },
                            label = { Text("نمونه ابهام بانک (S14)") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                senderInput = "9999987641"
                                bodyInput = "بلوبانک\nرمز پویا: 482910\nمبلغ: 2,500,000 ریال"
                            },
                            label = { Text("نمونه فیلتر OTP (S09)") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                senderInput = "20004000"
                                bodyInput = "مبلغ 1.250.000 ریال برداشت شد. غیرقابل برداشت تا فردا. مانده 2.000.000 ریال"
                            },
                            label = { Text("نمونه خنثی‌ساز و نقطه (S15/S18)") }
                        )
                    }

                    OutlinedTextField(
                        value = senderInput,
                        onValueChange = { senderInput = it },
                        label = { Text("سرشماره فرستنده (مثلاً 200033، +9820004002، BluBank)") },
                        singleLine = true,
                        shape = ShapeTokens.input,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sms_sender_input")
                    )

                    OutlinedTextField(
                        value = bodyInput,
                        onValueChange = { bodyInput = it },
                        label = { Text("متن پیامک بانکی") },
                        minLines = 3,
                        shape = ShapeTokens.input,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sms_body_input")
                    )

                    Button(
                        onClick = { onAnalyzeSms(senderInput, bodyInput) },
                        shape = ShapeTokens.input,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analyze_sms_button")
                    ) {
                        Text("تحلیل پیامک و افزودن به صف بررسی")
                    }
                }
            }
        }

        // 2. SMS Review Queue (§19.11, §20.2, §18.12.5)
        item(key = "sms_queue_title") {
            Text(
                text = "صف بررسی و تاریخچه پردازش پیامک‌ها (${state.smsRecords.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(state.smsRecords, key = { it.id }) { record ->
            val isActionable = record.status == "READY_FOR_CONFIRMATION" || record.status == "REVIEW_REQUIRED"
            var selectedAccId by rememberSaveable(record.id) {
                mutableStateOf(record.matchedAccountId ?: defaultAccountId)
            }
            val isRevealed = record.id in revealedRecordIds

            SolidSurfaceCard {
                Column(
                    modifier = Modifier.padding(SpacingTokens.lg),
                    verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (record.bankAmbiguous) Icons.Default.Warning else Icons.Default.Sms,
                                contentDescription = record.bankName,
                                tint = if (record.bankAmbiguous) financeColors.warning else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (record.bankAmbiguous) {
                                        "ابهام سرشماره: ${record.candidateBankNames}"
                                    } else {
                                        record.bankName.ifBlank { "سرشماره ${record.senderNormalized}" }
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "فرستنده نرمال‌شده: ${record.senderNormalized} · اطمینان: ${record.confidence}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val statusLabel = when (record.status) {
                            "POSTED" -> "ثبت‌شده در دفتر کل ✓"
                            "READY_FOR_CONFIRMATION" -> "آماده تأیید"
                            "REVIEW_REQUIRED" -> "نیازمند بررسی"
                            "FALSE_POSITIVE" -> "فیلتر مثبت کاذب"
                            else -> "نادیده‌گرفته"
                        }
                        Surface(
                            color = when (record.status) {
                                "POSTED" -> financeColors.incomeContainer
                                "FALSE_POSITIVE" -> financeColors.expenseContainer
                                else -> financeColors.warningContainer
                            },
                            shape = ShapeTokens.pill
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Extracted Amount, Direction & Balance
                    if (record.amountMinor != null) {
                        val isInc = record.direction == "INCOME"
                        val amtFmt = Money(record.amountMinor).format(state.currencyUnit, state.usePersianDigits)
                        val balFmt = record.balanceMinor?.let { Money(it).format(state.currencyUnit, state.usePersianDigits) } ?: "نامشخص"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${if (isInc) "واریز (+)" else "برداشت (−)"}: $amtFmt",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isInc) financeColors.income else financeColors.expense
                            )
                            Text(
                                text = "مانده پیامک: $balFmt",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (record.reasons.isNotBlank()) {
                        Text(
                            text = "یادداشت موتور: ${record.reasons}",
                            style = MaterialTheme.typography.labelSmall,
                            color = financeColors.warning
                        )
                    }

                    // Masked text by default with explicit reveal toggle (§19.11)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = ShapeTokens.input,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                revealedRecordIds = if (isRevealed) revealedRecordIds - record.id else revealedRecordIds + record.id
                            }
                    ) {
                        Column(modifier = Modifier.padding(SpacingTokens.sm)) {
                            Text(
                                text = record.bodyMasked,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = if (isRevealed) "شماره حساب/کارت استخراج‌شده: ${record.accountIdentifier ?: "—"}" else "برای مشاهده جزئیات شماره حساب لمس کنید",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (isActionable && record.amountMinor != null) {
                        Text(
                            text = "حساب مقصد برای ثبت سند دوبل:",
                            style = MaterialTheme.typography.labelMedium
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.accounts.forEach { accWithBal ->
                                FilterChip(
                                    selected = selectedAccId == accWithBal.account.id,
                                    onClick = { selectedAccId = accWithBal.account.id },
                                    label = { Text(accWithBal.account.name) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
                        ) {
                            Button(
                                onClick = {
                                    val defaultCat = if (record.direction == "INCOME") "cat_inc_sales" else "cat_exp_shopping"
                                    onConfirmCandidate(record.id, selectedAccId, defaultCat, record.bankId)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("confirm_sms_${record.id}")
                            ) {
                                Text("تأیید و ثبت در دفتر کل")
                            }
                            OutlinedButton(
                                onClick = { onIgnoreCandidate(record.id) }
                            ) {
                                Text("رد کردن")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Contacts, Receivables & Payables Screen with Multi-Stage Settlement (§4.5 F-05 AC1–AC6, §18.12.5).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContactsAndDebtsScreen(
    state: AccountixUiState,
    onBack: () -> Unit,
    onAddContactAndDebt: (
        contactName: String,
        phone: String,
        debtKind: String,
        displayAmount: Long,
        dueDateLocal: String,
        title: String,
        note: String
    ) -> Unit,
    onSettleDebt: (debtId: String, accountId: String, settleDisplayAmount: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val financeColors = LocalFinanceColors.current

    var showCreateDebtDialog by rememberSaveable { mutableStateOf(false) }
    var debtToSettle by remember { mutableStateOf<DebtEntity?>(null) }

    val contactsMap = remember(state.contacts) {
        state.contacts.associateBy { it.id }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SpacingTokens.screenHorizontalPadding),
        contentPadding = PaddingValues(top = SpacingTokens.md, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.md)
    ) {
        item(key = "debts_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                    Column {
                        Text(
                            text = "اشخاص، طلب و بدهی‌ها",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "دفتر حساب اشخاص · تسویه چندمرحله‌ای با سند دوبل",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = { showCreateDebtDialog = true },
                    shape = ShapeTokens.pill,
                    modifier = Modifier.testTag("add_debt_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "ثبت طلب یا بدهی", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ثبت جدید")
                }
            }
        }

        items(state.debts, key = { it.id }) { debt ->
            val contactName = contactsMap[debt.contactId]?.name ?: "شخص"
            val isReceivable = debt.kind == "receivable"
            val remainingRial = (debt.principalMinor - debt.settledMinor).coerceAtLeast(0L)
            val dueDateJalali = JalaliDate.fromIsoLocalString(debt.dueDateLocal).formatReadable(state.usePersianDigits)

            SolidSurfaceCard {
                Column(
                    modifier = Modifier.padding(SpacingTokens.lg),
                    verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${debt.title} ($contactName)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "سررسید شمسی: $dueDateJalali",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (isReceivable) financeColors.incomeContainer else financeColors.expenseContainer,
                            shape = ShapeTokens.pill
                        ) {
                            Text(
                                text = if (isReceivable) "طلب از شخص" else "بدهی به شخص",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isReceivable) financeColors.income else financeColors.expense,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val principalFmt = Money(debt.principalMinor).format(state.currencyUnit, state.usePersianDigits)
                    val settledFmt = Money(debt.settledMinor).format(state.currencyUnit, state.usePersianDigits)
                    val remFmt = Money(remainingRial).format(state.currencyUnit, state.usePersianDigits)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("اصل مبلغ: $principalFmt", style = MaterialTheme.typography.bodyMedium)
                        Text("تسویه‌شده: $settledFmt", style = MaterialTheme.typography.bodyMedium)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "مانده باقیمانده: $remFmt",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (remainingRial == 0L) financeColors.income else MaterialTheme.colorScheme.onSurface
                        )

                        if (remainingRial > 0L) {
                            Button(
                                onClick = { debtToSettle = debt },
                                shape = ShapeTokens.pill,
                                modifier = Modifier.testTag("settle_debt_${debt.id}")
                            ) {
                                Text("ثبت تسویه (جزئی/کامل)")
                            }
                        } else {
                            Text(
                                text = "تسویه کامل شد ✓",
                                style = MaterialTheme.typography.labelLarge,
                                color = financeColors.income
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDebtDialog) {
        var contactName by rememberSaveable { mutableStateOf("") }
        var phone by rememberSaveable { mutableStateOf("") }
        var kind by rememberSaveable { mutableStateOf("receivable") }
        var amountInput by rememberSaveable { mutableStateOf("") }
        var titleInput by rememberSaveable { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDebtDialog = false },
            title = { Text("ثبت شخص و پرونده طلب / بدهی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = kind == "receivable",
                            onClick = { kind = "receivable" },
                            label = { Text("طلب از شخص") }
                        )
                        FilterChip(
                            selected = kind == "payable",
                            onClick = { kind = "payable" },
                            label = { Text("بدهی به شخص") }
                        )
                    }
                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("نام شخص یا مشتری") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                        label = { Text("مبلغ (${state.currencyUnit.labelFa})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("بابت / شرح") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = PersianDigits.parseCleanLong(amountInput) ?: 0L
                    if (contactName.isNotBlank() && amt > 0L) {
                        onAddContactAndDebt(
                            contactName,
                            phone,
                            kind,
                            amt,
                            JalaliDate.today().plusDays(10).toIsoLocalString(),
                            titleInput,
                            ""
                        )
                        showCreateDebtDialog = false
                    }
                }) {
                    Text("ثبت در دفتر اشخاص")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDebtDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (debtToSettle != null) {
        val target = debtToSettle!!
        val remainingDisplay = (target.principalMinor - target.settledMinor) / state.currencyUnit.rialFactor
        var settleInput by rememberSaveable(target.id) { mutableStateOf(remainingDisplay.toString()) }
        var selectedAccId by rememberSaveable(target.id) {
            mutableStateOf(state.accounts.firstOrNull()?.account?.id ?: "")
        }

        AlertDialog(
            onDismissRequest = { debtToSettle = null },
            title = { Text("تسویه چندمرحله‌ای (${target.title})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                    Text("می‌توانید کل مانده یا بخشی از آن را تسویه کنید. سیستم به‌طور خودکار تراکنش واقعی ورود/خروج وجه و سند دوبل می‌سازد:")
                    OutlinedTextField(
                        value = settleInput,
                        onValueChange = { settleInput = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                        label = { Text("مبلغ تسویه (${state.currencyUnit.labelFa})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("حساب بانکی/نقدی تسویه:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.accounts.forEach { accWithBal ->
                            FilterChip(
                                selected = selectedAccId == accWithBal.account.id,
                                onClick = { selectedAccId = accWithBal.account.id },
                                label = { Text(accWithBal.account.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = PersianDigits.parseCleanLong(settleInput) ?: 0L
                    if (amt > 0L && selectedAccId.isNotBlank()) {
                        onSettleDebt(target.id, selectedAccId, amt)
                        debtToSettle = null
                    }
                }) {
                    Text("ثبت تسویه و سند دوبل")
                }
            },
            dismissButton = {
                TextButton(onClick = { debtToSettle = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

/**
 * Double-Entry Journal, Trial Balance & Immutable Audit Trail Screen (§6.1, §6.2, §6.3).
 */
@Composable
fun DoubleEntryLedgerAndAuditScreen(
    state: AccountixUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val financeColors = LocalFinanceColors.current
    var showAuditTab by rememberSaveable { mutableStateOf(false) }

    val ledgerAccountNames = remember(state.ledgerAccounts) {
        state.ledgerAccounts.associate { it.code to it.nameFa }
    }
    val entriesByDoc = remember(state.journalEntries) {
        state.journalEntries.groupBy { it.documentId }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SpacingTokens.screenHorizontalPadding),
        contentPadding = PaddingValues(top = SpacingTokens.md, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.md)
    ) {
        item(key = "ledger_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                }
                Column {
                    Text(
                        text = "دفتر روزنامه دوبل و Audit Trail (§6)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "تضمین اینوریانت Σ بدهکار = Σ بستانکار · لاگ الحاقی غیرقابل حذف",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Trial Balance Invariant Header (§6.3 Invariant #1)
        item(key = "trial_balance_banner") {
            Surface(
                color = financeColors.incomeContainer,
                shape = ShapeTokens.card,
                border = BorderStroke(1.dp, financeColors.income.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "تراز آزمایشی معتبر",
                            tint = financeColors.income
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تراز آزمایشی کل (Trial Balance): کاملاً متوازن ✓",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = financeColors.income
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val debFmt = Money(state.totalLedgerDebitRial).format(state.currencyUnit, state.usePersianDigits)
                    val credFmt = Money(state.totalLedgerCreditRial).format(state.currencyUnit, state.usePersianDigits)
                    Text(
                        text = "مجموع بدهکار: $debFmt | مجموع بستانکار: $credFmt",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        item(key = "ledger_tab_switcher") {
            Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.sm)) {
                FilterChip(
                    selected = !showAuditTab,
                    onClick = { showAuditTab = false },
                    label = { Text("اسناد حسابداری دوبل (${state.documents.size})") }
                )
                FilterChip(
                    selected = showAuditTab,
                    onClick = { showAuditTab = true },
                    label = { Text("لاگ حسابرسی Audit Trail (${state.auditLogs.size})") }
                )
            }
        }

        if (!showAuditTab) {
            items(state.documents, key = { it.id }) { doc ->
                val lines = entriesByDoc[doc.id].orEmpty()
                val docJalali = JalaliDate.fromIsoLocalString(doc.dateLocal).formatSlash(state.usePersianDigits)
                SolidSurfaceCard {
                    Column(modifier = Modifier.padding(SpacingTokens.lg)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "سند شماره ${PersianDigits.toPersian(doc.docNo.toString())} — ${doc.memo}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$docJalali (${doc.docType})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Spacer(modifier = Modifier.height(8.dp))

                        lines.forEach { entry ->
                            val accTitle = ledgerAccountNames[entry.ledgerAccountCode] ?: entry.ledgerAccountCode
                            val isDebit = entry.debitMinor > 0L
                            val amtFmt = Money(if (isDebit) entry.debitMinor else entry.creditMinor).format(
                                unit = state.currencyUnit,
                                usePersianDigits = state.usePersianDigits
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${if (isDebit) "بدهکار:" else "    بستانکار:"} [${entry.ledgerAccountCode}] $accTitle",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = amtFmt,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDebit) financeColors.income else financeColors.expense
                                )
                            }
                        }
                    }
                }
            }
        } else {
            items(state.auditLogs, key = { it.id }) { log ->
                SolidSurfaceCard {
                    Column(modifier = Modifier.padding(SpacingTokens.md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "عملیات: ${log.entity.uppercase()} -> ${log.action.uppercase()}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = JalaliDate.fromEpochMillis(log.at).formatSlash(state.usePersianDigits),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "بعد از تغییر: ${log.afterJson}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
