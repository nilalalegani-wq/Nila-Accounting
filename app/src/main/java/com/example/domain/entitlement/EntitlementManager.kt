package com.example.domain.entitlement

/**
 * Freemium Subscription & Entitlement Gate Engine (Section 8.1, 8.2, Step 10 of Spec v2.0).
 * Ensures all commercial gates are checked via semantic capability flags (never hardcoded `if` scattered in UI),
 * while strictly guaranteeing that user's existing financial data is NEVER held hostage.
 */
enum class SubscriptionTier(
    val titleFa: String,
    val subtitleFa: String,
    val badgeFa: String
) {
    FREE(
        titleFa = "پلن پایه (Free)",
        subtitleFa = "هسته حسابداری شخصی، آفلاین و بدون تبلیغات",
        badgeFa = "رایگان"
    ),
    PRO(
        titleFa = "پلن حرفه‌ای (Pro)",
        subtitleFa = "حساب‌های نامحدود، گزارش پیشرفته، اشخاص و هوش پیامکی کامل",
        badgeFa = "حرفه‌ای"
    ),
    BUSINESS(
        titleFa = "پلن کسب‌وکار (Business)",
        subtitleFa = "حسابداری دوبل پیشرفته، چند فضای کاری، انبار و فاکتور",
        badgeFa = "تجاری"
    )
}

enum class FeatureCapability(val titleFa: String, val requiredTier: SubscriptionTier) {
    UNLIMITED_ACCOUNTS("حساب‌های بانکی و کیف‌پول نامحدود", SubscriptionTier.PRO),
    ADVANCED_REPORTS("گزارش‌های تحلیلی و سود و زیان پیشرفته", SubscriptionTier.PRO),
    DEBTS_AND_REMINDERS("دفتر اشخاص، بدهی/طلب و یادآوری سررسید", SubscriptionTier.PRO),
    SMS_INTELLIGENCE_AUTO("پردازش انبوه و هوشمند پیامک‌های بانکی", SubscriptionTier.PRO),
    DOUBLE_ENTRY_LEDGER_UI("مشاهده دفتر روزنامه، دفتر کل و تراز آزمایشی دوبل", SubscriptionTier.BUSINESS),
    MULTI_WORKSPACE("چند فضای کاری مستقل (شخصی و فروشگاهی)", SubscriptionTier.BUSINESS)
}

object EntitlementManager {
    fun isGranted(currentTier: SubscriptionTier, capability: FeatureCapability): Boolean {
        return currentTier.ordinal >= capability.requiredTier.ordinal
    }
}
