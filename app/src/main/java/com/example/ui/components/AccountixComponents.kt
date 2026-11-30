package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.CurrencyUnit
import com.example.core.common.JalaliDate
import com.example.core.common.Money
import com.example.core.common.PersianDigits
import com.example.core.database.TransactionEntity
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LocalVisualProfile
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.ShapeTokens
import com.example.ui.theme.SpacingTokens
import com.example.ui.theme.VisualPerformanceProfile

/**
 * Hero Balance Card (§18.4, §18.8, §18.11, §18.12.2):
 * The single primary Glassmorphic surface on the Dashboard.
 * Semi-transparent brand gradient, specular top highlight border, privacy mask toggle,
 * month-over-month indicator, and Double-Entry balanced indicator badge.
 */
@Composable
fun BalanceHeroCard(
    totalBalanceRial: Long,
    monthlyIncomeRial: Long,
    monthlyExpenseRial: Long,
    monthlyChangePercent: Int,
    currencyUnit: CurrencyUnit,
    isPrivacyMasked: Boolean,
    usePersianDigits: Boolean,
    onTogglePrivacy: () -> Unit,
    onOpenLedger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val visualProfile = LocalVisualProfile.current

    val brush = Brush.linearGradient(
        colors = listOf(
            financeColors.heroGradientStart,
            financeColors.heroGradientEnd
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (visualProfile == VisualPerformanceProfile.LOW_END) 2.dp else 10.dp,
                shape = ShapeTokens.heroCard,
                ambientColor = financeColors.heroGradientStart,
                spotColor = financeColors.heroGradientStart
            )
            .clip(ShapeTokens.heroCard)
            .background(brush)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.22f),
                shape = ShapeTokens.heroCard
            )
            .padding(SpacingTokens.xl)
            .testTag("balance_hero_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "موجودی کل حساب‌ها",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Spacer(modifier = Modifier.width(SpacingTokens.sm))
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = ShapeTokens.pill,
                        modifier = Modifier
                            .clickable { onOpenLedger() }
                            .testTag("double_entry_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "تراز دوبل معتبر",
                                tint = Color(0xFF75F5D8),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تراز دوبل",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onTogglePrivacy,
                    modifier = Modifier
                        .size(SpacingTokens.minTouchTarget)
                        .testTag("toggle_privacy_button")
                ) {
                    Icon(
                        imageVector = if (isPrivacyMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (isPrivacyMasked) "نمایش مبالغ" else "مخفی‌سازی مبالغ",
                        tint = Color.White
                    )
                }
            }

            // Main Balance Amount
            val balanceText = if (isPrivacyMasked) {
                "•••٬•••٬••• ${currencyUnit.labelFa}"
            } else {
                Money(totalBalanceRial).format(
                    unit = currencyUnit,
                    usePersianDigits = usePersianDigits,
                    includeUnit = true
                )
            }

            Text(
                text = balanceText,
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                modifier = Modifier
                    .padding(vertical = SpacingTokens.xs)
                    .animateContentSize(
                        animationSpec = tween(
                            durationMillis = if (visualProfile == VisualPerformanceProfile.REDUCED_MOTION) 0 else MotionTokens.MicroTransitionMs
                        )
                    )
                    .testTag("hero_total_balance_text")
            )

            // Month-over-month directional badge (§4.1 AC5: direction symbol + text, not color alone)
            val signSymbol = if (monthlyChangePercent >= 0) "↑ +" else "↓ "
            val pctStr = if (usePersianDigits) {
                PersianDigits.toPersian(kotlin.math.abs(monthlyChangePercent).toString())
            } else {
                kotlin.math.abs(monthlyChangePercent).toString()
            }
            Text(
                text = "$signSymbol$pctStr٪ جریان نقدینگی ماه جاری نسبت به دوره پایه",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * Monthly Income & Expense Summary KPI Cards (§4.1 AC2 & §18.11 Wireframe).
 * Always uses icon + direction text ("واریز / درآمد", "برداشت / هزینه") in addition to semantic color
 * for colorblind accessibility (§18.3).
 */
@Composable
fun MonthlySummaryRow(
    monthlyIncomeRial: Long,
    monthlyExpenseRial: Long,
    currencyUnit: CurrencyUnit,
    isPrivacyMasked: Boolean,
    usePersianDigits: Boolean,
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.md)
    ) {
        // Income Card
        Surface(
            color = financeColors.incomeContainer,
            shape = ShapeTokens.panel,
            border = BorderStroke(1.dp, financeColors.income.copy(alpha = 0.25f)),
            modifier = Modifier
                .weight(1f)
                .clip(ShapeTokens.panel)
                .clickable { onIncomeClick() }
                .testTag("monthly_income_card")
        ) {
            Column(modifier = Modifier.padding(SpacingTokens.md)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "ورودی درآمد",
                        tint = financeColors.income,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "درآمد این ماه (↑)",
                        style = MaterialTheme.typography.labelMedium,
                        color = financeColors.income
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                val incText = if (isPrivacyMasked) "•••٬•••" else {
                    Money(monthlyIncomeRial).format(
                        unit = currencyUnit,
                        usePersianDigits = usePersianDigits,
                        includeUnit = false
                    )
                }
                Text(
                    text = "$incText ${currencyUnit.labelFa}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = financeColors.income,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Expense Card
        Surface(
            color = financeColors.expenseContainer,
            shape = ShapeTokens.panel,
            border = BorderStroke(1.dp, financeColors.expense.copy(alpha = 0.25f)),
            modifier = Modifier
                .weight(1f)
                .clip(ShapeTokens.panel)
                .clickable { onExpenseClick() }
                .testTag("monthly_expense_card")
        ) {
            Column(modifier = Modifier.padding(SpacingTokens.md)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = "خروجی هزینه",
                        tint = financeColors.expense,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "هزینه این ماه (↓)",
                        style = MaterialTheme.typography.labelMedium,
                        color = financeColors.expense
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                val expText = if (isPrivacyMasked) "•••٬•••" else {
                    Money(monthlyExpenseRial).format(
                        unit = currencyUnit,
                        usePersianDigits = usePersianDigits,
                        includeUnit = false
                    )
                }
                Text(
                    text = "$expText ${currencyUnit.labelFa}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = financeColors.expense,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Quick Action Pill Button (§18.8: واریز، برداشت، انتقال، پیامک هوشمند)
 */
@Composable
fun QuickActionButton(
    title: String,
    icon: ImageVector,
    tintColor: Color,
    containerColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = ShapeTokens.panel,
        border = BorderStroke(1.dp, tintColor.copy(alpha = 0.2f)),
        modifier = modifier
            .height(64.dp)
            .clip(ShapeTokens.panel)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tintColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Solid Surface Card (§18.4, §18.12.2: Never apply blur to transaction rows or dense data).
 */
@Composable
fun SolidSurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = ShapeTokens.card,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth()
    ) {
        content()
    }
}

/**
 * Transaction Row Component (§18.4, §18.8, §18.12.6):
 * Solid high-contrast surface, explicit + / - and label ("واریز" / "برداشت" / "انتقال"),
 * category/account metadata, and optional reversal action (سند اصلاحی).
 */
@Composable
fun TransactionRowItem(
    transaction: TransactionEntity,
    accountName: String,
    destinationAccountName: String?,
    categoryName: String,
    currencyUnit: CurrencyUnit,
    isPrivacyMasked: Boolean,
    usePersianDigits: Boolean,
    onVoidWithCorrection: ((TransactionEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val (color, bg, labelFa, sign, icon) = when (transaction.kind) {
        "income" -> Quintuple(
            financeColors.income,
            financeColors.incomeContainer,
            "واریز",
            "+ ",
            Icons.Default.ArrowDownward
        )
        "transfer" -> Quintuple(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer,
            "انتقال داخلی",
            "⇄ ",
            Icons.AutoMirrored.Filled.CompareArrows
        )
        else -> Quintuple(
            financeColors.expense,
            financeColors.expenseContainer,
            "برداشت",
            "− ",
            Icons.Default.ArrowUpward
        )
    }

    val jalaliStr = JalaliDate.fromIsoLocalString(transaction.dateLocal).formatReadable(usePersianDigits)
    val amountFormatted = if (isPrivacyMasked) {
        "•••٬••• ${currencyUnit.labelFa}"
    } else {
        sign + Money(transaction.amountMinor).format(
            unit = currencyUnit,
            usePersianDigits = usePersianDigits,
            includeUnit = true
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .testTag("tx_row_${transaction.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = labelFa,
                    tint = color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(SpacingTokens.md))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = transaction.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (transaction.source == "sms") {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = ShapeTokens.pill
                        ) {
                            Text(
                                text = "پیامک",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                val subText = if (transaction.kind == "transfer" && !destinationAccountName.isNullOrBlank()) {
                    "$accountName ← $destinationAccountName · $jalaliStr"
                } else {
                    "$categoryName · $accountName · $jalaliStr"
                }
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountFormatted,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Text(
                    text = labelFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onVoidWithCorrection != null && transaction.source != "opening") {
                IconButton(
                    onClick = { onVoidWithCorrection(transaction) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("void_tx_${transaction.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "ابطال با سند اصلاحی دوبل",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)

/**
 * Cash-Flow Bar Chart with Accessible Text Equivalent (§4.1 AC3, §4.6 AC5, §18.8).
 * Always uses DrawScope size.width and size.height dynamically.
 */
data class MonthlyCashFlowPoint(
    val monthLabelFa: String,
    val incomeRial: Long,
    val expenseRial: Long
)

@Composable
fun CashFlowBarChart(
    points: List<MonthlyCashFlowPoint>,
    currencyUnit: CurrencyUnit,
    usePersianDigits: Boolean,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val maxVal = points.maxOfOrNull { maxOf(it.incomeRial, it.expenseRial) }?.coerceAtLeast(1L) ?: 1L

    Column(modifier = modifier.fillMaxWidth()) {
        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "روند جریان نقدینگی (ورودی و خروجی)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(financeColors.income)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("واریز", style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(financeColors.expense)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("برداشت", style = MaterialTheme.typography.labelSmall)
            }
        }

        Spacer(modifier = Modifier.height(SpacingTokens.md))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .semantics {
                    contentDescription = "نمودار میله‌ای جریان نقدینگی ماهانه"
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val groupWidth = size.width / points.size
            val barWidth = (groupWidth * 0.28f).coerceAtMost(24.dp.toPx())
            val chartHeight = size.height - 8.dp.toPx()

            points.forEachIndexed { index, pt ->
                val centerX = index * groupWidth + groupWidth / 2f
                val incRatio = (pt.incomeRial.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                val expRatio = (pt.expenseRial.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)

                val incHeight = chartHeight * incRatio
                val expHeight = chartHeight * expRatio

                // Income bar
                drawRoundRect(
                    color = financeColors.income,
                    topLeft = Offset(centerX - barWidth - 3.dp.toPx(), chartHeight - incHeight),
                    size = Size(barWidth, incHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )

                // Expense bar
                drawRoundRect(
                    color = financeColors.expense,
                    topLeft = Offset(centerX + 3.dp.toPx(), chartHeight - expHeight),
                    size = Size(barWidth, expHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        // Month labels row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.monthLabelFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Category Breakdown Donut Chart + Accessible Text List (§4.6 AC1 & AC5).
 */
data class CategoryShareSlice(
    val categoryName: String,
    val amountRial: Long,
    val percentage: Int,
    val color: Color
)

@Composable
fun CategoryDonutChart(
    slices: List<CategoryShareSlice>,
    totalLabel: String,
    currencyUnit: CurrencyUnit,
    usePersianDigits: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = SpacingTokens.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.size(136.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(120.dp)
                        .semantics { contentDescription = "نمودار دونات تفکیک دسته‌بندی هزینه‌ها" }
                ) {
                    val strokeWidth = 20.dp.toPx()
                    val total = slices.sumOf { it.amountRial }.coerceAtLeast(1L)
                    var startAngle = -90f
                    if (slices.isEmpty()) {
                        drawArc(
                            color = Color.Gray.copy(alpha = 0.25f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    } else {
                        slices.forEach { slice ->
                            val sweep = (slice.amountRial.toFloat() / total.toFloat()) * 360f
                            drawArc(
                                color = slice.color,
                                startAngle = startAngle,
                                sweepAngle = (sweep - 2f).coerceAtLeast(2f),
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            startAngle += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "تفکیک",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = totalLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.width(SpacingTokens.lg))

            // Accessible Text Legend (§4.6 AC5)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slices.take(5).forEach { slice ->
                    val pctText = if (usePersianDigits) {
                        PersianDigits.toPersian("${slice.percentage}٪")
                    } else {
                        "${slice.percentage}%"
                    }
                    val amtText = Money(slice.amountRial).format(
                        unit = currencyUnit,
                        usePersianDigits = usePersianDigits,
                        includeUnit = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(slice.color)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = slice.categoryName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "$pctText ($amtText)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Account Card with derived ledger balance and reconciliation button (§4.3, §18.7).
 */
@Composable
fun AccountSummaryCard(
    name: String,
    typeFa: String,
    maskedNumber: String,
    balanceRial: Long,
    accentHex: String,
    currencyUnit: CurrencyUnit,
    isPrivacyMasked: Boolean,
    usePersianDigits: Boolean,
    onReconcileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val parsedAccent = runCatching { Color(android.graphics.Color.parseColor(accentHex)) }
        .getOrDefault(MaterialTheme.colorScheme.primary)

    SolidSurfaceCard(modifier = modifier) {
        Column(modifier = Modifier.padding(SpacingTokens.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(ShapeTokens.input)
                            .background(parsedAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (typeFa.contains("نقد")) Icons.Default.AccountBalanceWallet else Icons.Default.AccountBalance,
                            contentDescription = name,
                            tint = parsedAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(SpacingTokens.md))
                    Column {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$typeFa · $maskedNumber",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = ShapeTokens.pill,
                    modifier = Modifier
                        .clip(ShapeTokens.pill)
                        .clickable { onReconcileClick() }
                        .testTag("reconcile_btn_$name")
                ) {
                    Text(
                        text = "مغایرت‌گیری",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(SpacingTokens.md))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "مانده مشتق از دفتر کل دوبل:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val balText = if (isPrivacyMasked) {
                    "•••٬••• ${currencyUnit.labelFa}"
                } else {
                    Money(balanceRial).format(
                        unit = currencyUnit,
                        usePersianDigits = usePersianDigits,
                        includeUnit = true
                    )
                }
                Text(
                    text = balText,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
