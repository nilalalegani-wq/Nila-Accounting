package com.example.domain.sms

import java.security.MessageDigest

/**
 * SMS Intelligence Engine v2.0 (Sections 19.4 – 19.10 & Section 20.1 – 20.6 of Accountix Spec v2.0).
 * Pure Kotlin pipeline:
 * 1. NormalizationPipeline (charMap, digitMap, stripChars, preserve)
 * 2. SenderResolver -> BankDirectory (exact match + ambiguity detection)
 * 3. False-Positive Guards & Route Classifiers (OTP, loan, statement, marketing, cheque, block_notice, etc.)
 * 4. SemanticClassifier (Neutralizers first, multi-word phrases before single tokens, strongestWins=true, tieBreak=expense)
 * 5. Amount, Balance & Account Extractors (dotGrouped & commaGrouped, minAmount=1000, maxSane=1_000_000_000_000)
 * 6. ConfidenceEvaluator & Idempotency Hash
 */

enum class SmsProcessStatus {
    READY_FOR_CONFIRMATION,
    REVIEW_REQUIRED,
    IGNORED,
    FALSE_POSITIVE,
    DUPLICATE
}

enum class SmsDirection {
    INCOME,
    EXPENSE
}

enum class SmsConfidence {
    HIGH,
    MEDIUM,
    LOW
}

enum class SmsErrorCode(val code: String, val messageFa: String) {
    UNKNOWN_SENDER("unknown_sender", "شماره تعریف نشده است."),
    IGNORED_BANK("ignored_bank", "نوع بانک جزء بانک‌های حذف شده است."),
    DUPLICATE("duplicate", "این ردیف پیشتر پردازش شده است."),
    IGNORED_SMS("ignored_sms", "این پیامک پیشتر حذف شده است."),
    NO_DIRECTION("no_direction", "متن پیامک حاوی هیچکدام از نشانگرهای واریز یا برداشت نیست."),
    FALSE_POSITIVE("false_positive", "متن پیامک حاوی عبارت غیرتراکنشی شناسایی‌شده است."),
    BLOCK_NOTICE("block_notice", "پیامک مسدودی یا رفع مسدودی حساب است و تراکنش نیست."),
    SMALL_AMOUNT("small_amount", "از پیامک‌های حاوی مانده یا مبلغ زیر ۱۰۰۰ ریال پشتیبانی نمی‌شود."),
    NO_BALANCE("no_balance", "بعد از مبلغ تراکنش مبلغ موجودی یا مانده درج نشده است."),
    BALANCE_MISSING("balance_missing", "مانده حساب پیدا نشد."),
    ACCOUNT_NOT_FOUND("account_not_found", "حساب متناظر با شماره حساب یافت نشد."),
    INSANE_AMOUNT("insane_amount", "مبلغ یا مانده بیش از حد معقول است."),
    SEPARATOR_MISSING("separator_missing", "جداکننده اعداد در متن پیامک یافت نشد.");
}

data class SmsEnvelope(
    val sender: String,
    val body: String,
    val receivedAt: Long = System.currentTimeMillis(),
    val source: String = "manual",
    val sourceMessageId: String = ""
)

data class SmsProcessingResult(
    val processResult: String, // "ok" or error code string
    val status: SmsProcessStatus,
    val errorCode: SmsErrorCode? = null,
    val route: String = "transaction", // "transaction" | "otp" | "loan" | "statement" | "marketing" | "cheque" | "block_notice" | "bill" | "receipt" | "activation" | "future" | "other"
    val normalizedSender: String,
    val normalizedBody: String,
    val maskedBody: String,
    val bankId: Int? = null,
    val bankName: String = "",
    val bankAmbiguous: Boolean = false,
    val candidateBanks: List<BankDirectoryEntry> = emptyList(),
    val direction: SmsDirection? = null,
    val amountMinor: Long? = null,
    val balanceMinor: Long? = null,
    val currencyDetected: String = "IRR",
    val accountIdentifier: String? = null,
    val otpCode: String? = null,
    val incomeScore: Int = 0,
    val expenseScore: Int = 0,
    val confidence: SmsConfidence = SmsConfidence.LOW,
    val reasons: List<String> = emptyList(),
    val idempotencyKey: String
)

object SmsNormalizer {
    private val stripSet = setOf('\'', '"', '`', '%', ';', '\\')

    /**
     * Normalization v2.0 (§19.5):
     * - charMap: ي -> ی, ك -> ک, ٬ -> ,
     * - digitMap: Persian ۰-۹ and Arabic ٠-٩ -> 0-9
     * - stripChars: ', ", `, %, ;, \
     * - preserve: space, newline, CR, :, ,, ،, .
     */
    fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in stripSet) continue
            val mapped = when (ch) {
                'ي', 'ى' -> 'ی'
                'ك' -> 'ک'
                '٬' -> ','
                in '۰'..'۹' -> ('0'.code + (ch - '۰')).toChar()
                in '٠'..'٩' -> ('0'.code + (ch - '٠')).toChar()
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    fun maskSensitiveText(body: String): String {
        val norm = normalize(body)
        return Regex("""\d{6,}""").replace(norm) { match ->
            val v = match.value
            if (v.length <= 6) v else "${v.take(2)}***${v.takeLast(3)}"
        }
    }
}

object SmsIntelligenceEngine {

    private const val MIN_AMOUNT = 1000L
    private const val MAX_SANE_AMOUNT = 1_000_000_000_000L
    private const val SYMBOLIC_BLOCK_AMOUNT = 999999999999L

    // Weighted lexicon (§19.7) ordered longest phrase first so multi-word matches consume tokens first
    private data class WeightedToken(val phrase: String, val weight: Int)

    private val incomeLexicon = listOf(
        WeightedToken("واریز به حساب", 5),
        WeightedToken("واریز به", 4),
        WeightedToken("واریز سود", 4),
        WeightedToken("پرداخت گروهی", 3),
        WeightedToken("واریز", 3),
        WeightedToken("نشست", 3),
        WeightedToken("variz", 3),
        WeightedToken("بازگشت", 2),
        WeightedToken("انتقال", 2),
        WeightedToken("سود", 2),
        WeightedToken("به:", 2),
        WeightedToken("به حساب", 2),
        WeightedToken("پایا", 1)
    )

    private val expenseLexicon = listOf(
        WeightedToken("برداشت از حساب", 5),
        WeightedToken("برداشت از", 4),
        WeightedToken("انتقال از", 4),
        WeightedToken("خرید اینترنتی", 4),
        WeightedToken("پایانه فروش", 3),
        WeightedToken("انتقال محلی", 3),
        WeightedToken("بن کارت", 3),
        WeightedToken("برداشت", 3),
        WeightedToken("پرید", 3),
        WeightedToken("bardasht", 3),
        WeightedToken("کارمزد", 3),
        WeightedToken("پرداخت", 2),
        WeightedToken("خرید", 2),
        WeightedToken("قبض", 2),
        WeightedToken("چک", 2),
        WeightedToken("از حساب", 2),
        WeightedToken("پایا", 1),
        WeightedToken("از:", 1),
        WeightedToken("از ", 1)
    )

    private val neutralizers = listOf(
        "غیرقابل برداشت",
        "غیر قابل برداشت",
        "قابل برداشت"
    )

    private val blockNoticeRegex = Regex("""(ایجاد|رفع)\s*مسدودی""")

    private data class FalsePositiveRule(val pattern: String, val route: String, val isRegex: Boolean = false)

    private val falsePositiveRules = listOf(
        FalsePositiveRule("واریز قسط", "loan"),
        FalsePositiveRule("مانده تسهیلات", "loan"),
        FalsePositiveRule("اقساط", "loan"),
        FalsePositiveRule("تسهیلات", "loan"),
        FalsePositiveRule("سررسید", "loan"),
        FalsePositiveRule("بازپرداخت", "loan"),
        FalsePositiveRule("موعد", "loan"),
        FalsePositiveRule("رمز پویا", "otp"),
        FalsePositiveRule("رمز تراکنش", "otp"),
        FalsePositiveRule("شناسه تایید", "otp"),
        FalsePositiveRule("کد تایید", "otp"),
        FalsePositiveRule("کد تأیید", "otp"),
        FalsePositiveRule("code", "otp"),
        FalsePositiveRule("صورتحساب", "statement"),
        FalsePositiveRule("طرح حساب پشتوانه", "marketing"),
        FalsePositiveRule("اعتبار تراکنش", "marketing"),
        FalsePositiveRule("بسته پیامکی", "marketing"),
        FalsePositiveRule("تغییر تعرفه", "marketing"),
        FalsePositiveRule("برگشت چک", "cheque"),
        FalsePositiveRule("موکول شد", "cheque"),
        FalsePositiveRule("انسداد", "block_notice"),
        FalsePositiveRule("مسدود شد", "block_notice"),
        FalsePositiveRule("شماره پذیرنده", "receipt"),
        FalsePositiveRule("دوره آبونمان", "bill"),
        FalsePositiveRule("با موفقیت فعال گردید", "activation"),
        FalsePositiveRule("برداشت می گردد", "future"),
        FalsePositiveRule("برداشت می‌گردد", "future"),
        FalsePositiveRule("برداشت خواهد شد", "future"),
        FalsePositiveRule("لغو و به حساب دیجیتال", "other"),
        FalsePositiveRule("برداشت وجه مستقیم", "other"),
        FalsePositiveRule("بلیت", "other"),
        FalsePositiveRule("نیکوکاری", "charity"),
        FalsePositiveRule("فرزند معنوی", "charity")
    )

    // Numeric regexes (§19.9)
    private val dotGroupedRegex = Regex("""(?<!\d)(?!\d\.)\d{1,3}(\.\d{3})+(?!\d)(?!\.\d)""")
    private val commaGroupedRegex = Regex("""\d{1,3}([,،]\d{3})+""")
    private val balanceKeywordRegex = Regex("""(مانده|موجودی|مانده حساب|موجودی قابل برداشت|باقیمانده|mande|mandeh)[\s:=\-]*([\d.,،]+)""", RegexOption.IGNORE_CASE)
    private val accountExtractRegex = Regex(
        """(برداشت از حساب|واریز به حساب|شماره حساب|برداشت از|واریز به|از حساب|به حساب|حساب|سپرده|کارت|بن کارت|hesab)[\s:=\-]*([0-9*•xX.\-/]{4,26})""",
        RegexOption.IGNORE_CASE
    )

    fun process(
        envelope: SmsEnvelope,
        ignoredBankIds: Set<Int> = emptySet(),
        existingIdempotencyKeys: Set<String> = emptySet()
    ): SmsProcessingResult {
        val normBody = SmsNormalizer.normalize(envelope.body)
        val senderRes = BankDirectory.resolveSender(envelope.sender)
        val idempotencyKey = buildIdempotencyKey(senderRes.cleanedSender, normBody, envelope.sourceMessageId)
        val masked = SmsNormalizer.maskSensitiveText(normBody)

        // 0. Check duplicate idempotency
        if (idempotencyKey in existingIdempotencyKeys) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.DUPLICATE.code,
                status = SmsProcessStatus.DUPLICATE,
                errorCode = SmsErrorCode.DUPLICATE,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = senderRes.primaryBank?.id,
                bankName = senderRes.primaryBank?.nameFa.orEmpty(),
                bankAmbiguous = senderRes.isAmbiguous,
                candidateBanks = senderRes.matchedBanks,
                idempotencyKey = idempotencyKey
            )
        }

        // 1. Check block notice symbolic amount (999999999999) or block regex first (§19.8, S08)
        if (normBody.contains("999999999999") ||
            normBody.contains("999,999,999,999") ||
            blockNoticeRegex.containsMatchIn(normBody) ||
            normBody.contains("انسداد") ||
            normBody.contains("مسدود شد")
        ) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.BLOCK_NOTICE.code,
                status = SmsProcessStatus.FALSE_POSITIVE,
                errorCode = SmsErrorCode.BLOCK_NOTICE,
                route = "block_notice",
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = senderRes.primaryBank?.id,
                bankName = senderRes.primaryBank?.nameFa.orEmpty(),
                bankAmbiguous = senderRes.isAmbiguous,
                candidateBanks = senderRes.matchedBanks,
                reasons = listOf(SmsErrorCode.BLOCK_NOTICE.messageFa),
                idempotencyKey = idempotencyKey
            )
        }

        // 2. Check OTP and other false-positive guards (§19.8, S07, S09, S13, S17)
        val lowerBody = normBody.lowercase()
        for (rule in falsePositiveRules) {
            if (lowerBody.contains(rule.pattern.lowercase())) {
                val extractedOtp = if (rule.route == "otp") extractOtpCode(normBody) else null
                return SmsProcessingResult(
                    processResult = SmsErrorCode.FALSE_POSITIVE.code,
                    status = SmsProcessStatus.FALSE_POSITIVE,
                    errorCode = SmsErrorCode.FALSE_POSITIVE,
                    route = rule.route,
                    normalizedSender = senderRes.cleanedSender,
                    normalizedBody = normBody,
                    maskedBody = masked,
                    bankId = senderRes.primaryBank?.id,
                    bankName = senderRes.primaryBank?.nameFa.orEmpty(),
                    bankAmbiguous = senderRes.isAmbiguous,
                    candidateBanks = senderRes.matchedBanks,
                    otpCode = extractedOtp,
                    reasons = listOf("${SmsErrorCode.FALSE_POSITIVE.messageFa} (${rule.pattern})"),
                    idempotencyKey = idempotencyKey
                )
            }
        }

        // 3. Validate Sender against BankDirectory (§19.6, S11)
        if (senderRes.matchedBanks.isEmpty()) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.UNKNOWN_SENDER.code,
                status = SmsProcessStatus.REVIEW_REQUIRED,
                errorCode = SmsErrorCode.UNKNOWN_SENDER,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                reasons = listOf(SmsErrorCode.UNKNOWN_SENDER.messageFa),
                idempotencyKey = idempotencyKey
            )
        }

        val primaryBank = senderRes.primaryBank!!
        if (primaryBank.id in ignoredBankIds) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.IGNORED_BANK.code,
                status = SmsProcessStatus.IGNORED,
                errorCode = SmsErrorCode.IGNORED_BANK,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = primaryBank.id,
                bankName = primaryBank.nameFa,
                idempotencyKey = idempotencyKey
            )
        }

        // 4. Semantic Classification with Neutralizers (§19.7, S01..S06, S16, S18)
        var workingText = lowerBody
        for (neut in neutralizers) {
            workingText = workingText.replace(neut, " ")
        }

        // Special handling for transfer direction in S04 vs S05:
        // S04: "انتقال از حساب 111 به حساب 222" -> "انتقال از" (weight 4 Expense) wins over "به حساب" (weight 2 Income)
        // S05: "انتقال 1,000,000 به حساب 222" -> "انتقال" (weight 2 Income) + "به حساب" (weight 2 Income) -> Income
        val (maxIncomeWeight, totalIncomeScore) = scoreLexicon(workingText, incomeLexicon)
        val (maxExpenseWeight, totalExpenseScore) = scoreLexicon(workingText, expenseLexicon)

        if (maxIncomeWeight == 0 && maxExpenseWeight == 0) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.NO_DIRECTION.code,
                status = SmsProcessStatus.REVIEW_REQUIRED,
                errorCode = SmsErrorCode.NO_DIRECTION,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = primaryBank.id,
                bankName = primaryBank.nameFa,
                bankAmbiguous = senderRes.isAmbiguous,
                candidateBanks = senderRes.matchedBanks,
                reasons = listOf(SmsErrorCode.NO_DIRECTION.messageFa),
                idempotencyKey = idempotencyKey
            )
        }

        // strongestWins=true; if max weights equal, compare total scores; tieBreak=expense (§19.7)
        val direction = when {
            maxIncomeWeight > maxExpenseWeight -> SmsDirection.INCOME
            maxExpenseWeight > maxIncomeWeight -> SmsDirection.EXPENSE
            totalIncomeScore > totalExpenseScore -> SmsDirection.INCOME
            else -> SmsDirection.EXPENSE
        }

        // 5. Extract Account Identifier first so its digits aren't confused with monetary amounts
        val accountMatch = accountExtractRegex.find(normBody)
        val accountIdentifier = accountMatch?.groupValues?.getOrNull(2)?.trim()

        // 6. Extract Amounts & Balance (§19.9, S10, S12, S15)
        val extractedMoney = extractAmountAndBalance(normBody, accountIdentifier)

        if (extractedMoney.amount == null) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.SMALL_AMOUNT.code,
                status = SmsProcessStatus.REVIEW_REQUIRED,
                errorCode = SmsErrorCode.SMALL_AMOUNT,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = primaryBank.id,
                bankName = primaryBank.nameFa,
                direction = direction,
                reasons = listOf(SmsErrorCode.SMALL_AMOUNT.messageFa),
                idempotencyKey = idempotencyKey
            )
        }

        if (extractedMoney.amount < MIN_AMOUNT) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.SMALL_AMOUNT.code,
                status = SmsProcessStatus.IGNORED,
                errorCode = SmsErrorCode.SMALL_AMOUNT,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = primaryBank.id,
                bankName = primaryBank.nameFa,
                direction = direction,
                amountMinor = extractedMoney.amount,
                reasons = listOf(SmsErrorCode.SMALL_AMOUNT.messageFa),
                idempotencyKey = idempotencyKey
            )
        }

        if (extractedMoney.amount > MAX_SANE_AMOUNT || (extractedMoney.balance != null && extractedMoney.balance > MAX_SANE_AMOUNT)) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.INSANE_AMOUNT.code,
                status = SmsProcessStatus.REVIEW_REQUIRED,
                errorCode = SmsErrorCode.INSANE_AMOUNT,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = primaryBank.id,
                bankName = primaryBank.nameFa,
                direction = direction,
                amountMinor = extractedMoney.amount,
                balanceMinor = extractedMoney.balance,
                reasons = listOf(SmsErrorCode.INSANE_AMOUNT.messageFa),
                idempotencyKey = idempotencyKey
            )
        }

        if (extractedMoney.balance == null) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.NO_BALANCE.code,
                status = SmsProcessStatus.REVIEW_REQUIRED,
                errorCode = SmsErrorCode.NO_BALANCE,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = primaryBank.id,
                bankName = primaryBank.nameFa,
                direction = direction,
                amountMinor = extractedMoney.amount,
                accountIdentifier = accountIdentifier,
                reasons = listOf(SmsErrorCode.NO_BALANCE.messageFa),
                idempotencyKey = idempotencyKey
            )
        }

        if (extractedMoney.balance < MIN_AMOUNT) {
            return SmsProcessingResult(
                processResult = SmsErrorCode.SMALL_AMOUNT.code,
                status = SmsProcessStatus.IGNORED,
                errorCode = SmsErrorCode.SMALL_AMOUNT,
                normalizedSender = senderRes.cleanedSender,
                normalizedBody = normBody,
                maskedBody = masked,
                bankId = primaryBank.id,
                bankName = primaryBank.nameFa,
                direction = direction,
                amountMinor = extractedMoney.amount,
                balanceMinor = extractedMoney.balance,
                reasons = listOf(SmsErrorCode.SMALL_AMOUNT.messageFa),
                idempotencyKey = idempotencyKey
            )
        }

        // 7. Evaluate Confidence (§19.9)
        val margin = kotlin.math.abs(maxIncomeWeight - maxExpenseWeight)
        val confidence = when {
            senderRes.isAmbiguous -> SmsConfidence.MEDIUM
            margin >= 2 -> SmsConfidence.HIGH
            margin >= 1 -> SmsConfidence.MEDIUM
            else -> SmsConfidence.LOW
        }

        val status = if (senderRes.isAmbiguous || confidence == SmsConfidence.LOW) {
            SmsProcessStatus.REVIEW_REQUIRED
        } else {
            SmsProcessStatus.READY_FOR_CONFIRMATION
        }

        val reasons = mutableListOf<String>()
        if (senderRes.isAmbiguous) {
            val names = senderRes.matchedBanks.joinToString(" / ") { it.nameFa }
            reasons.add("سرشماره مشترک بین چند بانک ($names) — نیازمند تأیید بانک توسط کاربر")
        }

        val currencyDetected = if (lowerBody.contains("تومان") || lowerBody.contains("تومن") || lowerBody.contains("toman")) {
            "TOMAN"
        } else {
            "IRR"
        }

        return SmsProcessingResult(
            processResult = "ok",
            status = status,
            errorCode = null,
            route = "transaction",
            normalizedSender = senderRes.cleanedSender,
            normalizedBody = normBody,
            maskedBody = masked,
            bankId = primaryBank.id,
            bankName = primaryBank.nameFa,
            bankAmbiguous = senderRes.isAmbiguous,
            candidateBanks = senderRes.matchedBanks,
            direction = direction,
            amountMinor = extractedMoney.amount,
            balanceMinor = extractedMoney.balance,
            currencyDetected = currencyDetected,
            accountIdentifier = accountIdentifier,
            incomeScore = totalIncomeScore,
            expenseScore = totalExpenseScore,
            confidence = confidence,
            reasons = reasons,
            idempotencyKey = idempotencyKey
        )
    }

    private fun scoreLexicon(text: String, lexicon: List<WeightedToken>): Pair<Int, Int> {
        var remaining = text
        var maxWeight = 0
        var totalScore = 0
        for (item in lexicon) {
            val p = item.phrase.lowercase()
            if (remaining.contains(p)) {
                if (item.weight > maxWeight) maxWeight = item.weight
                totalScore += item.weight
                // Consume phrase so shorter sub-tokens don't double-count (§19.7)
                remaining = remaining.replaceFirst(p, " ")
            }
        }
        return Pair(maxWeight, totalScore)
    }

    private data class ExtractedMoneyPair(val amount: Long?, val balance: Long?)

    private fun extractAmountAndBalance(normBody: String, accountIdentifier: String?): ExtractedMoneyPair {
        var cleanedForNumbers = normBody
        if (!accountIdentifier.isNullOrBlank()) {
            cleanedForNumbers = cleanedForNumbers.replace(accountIdentifier, " ")
        }
        // Also strip Secondary transfer account patterns like "از حساب 111 به حساب 222"
        cleanedForNumbers = Regex("""(حساب|کارت|سپرده)\s*[0-9*•xX.\-/]+""").replace(cleanedForNumbers, " ")

        // 1. Check explicit balance keyword first
        val balanceMatch = balanceKeywordRegex.find(cleanedForNumbers)
        val explicitBalance: Long? = balanceMatch?.groupValues?.getOrNull(2)?.let { parseAmountToken(it) }

        // 2. Collect all grouped or plain numeric tokens
        val numericTokens = mutableListOf<Long>()
        val tokenRegex = Regex("""(?<!\d)(?:\d{1,3}(?:[.,،]\d{3})+|\d{3,15})(?!\d)""")
        for (m in tokenRegex.findAll(cleanedForNumbers)) {
            val parsed = parseAmountToken(m.value)
            if (parsed != null) {
                numericTokens.add(parsed)
            }
        }

        val txAmount = numericTokens.firstOrNull()
        val balAmount = explicitBalance ?: if (numericTokens.size >= 2) numericTokens[1] else null
        return ExtractedMoneyPair(txAmount, balAmount)
    }

    private fun parseAmountToken(raw: String): Long? {
        val digitsOnly = raw.replace(".", "").replace(",", "").replace("،", "").trim()
        return digitsOnly.toLongOrNull()
    }

    private fun extractOtpCode(normBody: String): String? {
        // Handles "123 456" or "123456" in S17
        val spacedMatch = Regex("""(?<!\d)(\d{3})\s+(\d{3})(?!\d)""").find(normBody)
        if (spacedMatch != null) {
            return spacedMatch.groupValues[1] + spacedMatch.groupValues[2]
        }
        val contiguousMatch = Regex("""(?<!\d)(\d{4,8})(?!\d)""").find(normBody)
        return contiguousMatch?.groupValues?.getOrNull(1)
    }

    fun buildIdempotencyKey(cleanedSender: String, normBody: String, sourceMessageId: String): String {
        val input = "$cleanedSender|${normBody.trim()}|$sourceMessageId"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
