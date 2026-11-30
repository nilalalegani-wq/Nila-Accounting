package com.example.domain.sms

/**
 * Complete Reference Bank & Financial Institution Directory (Seed v2.0 - Section 19.12 & 20.5).
 * Implements exact case-insensitive matching after sender cleaning (+98, +, leading zero removal).
 * Explicitly preserves and reports ambiguous senders (e.g., 20004002 -> Ayandeh & Day,
 * 300058 -> Sarmaye & Etebari Tosee) without fuzzy matching.
 */
data class BankDirectoryEntry(
    val id: Int,
    val nameFa: String,
    val logoAsset: String,
    val senderAliases: List<String>,
    val colorHex: String = "#5267D8"
)

data class SenderResolutionResult(
    val cleanedSender: String,
    val matchedBanks: List<BankDirectoryEntry>,
    val primaryBank: BankDirectoryEntry?,
    val isAmbiguous: Boolean
)

object BankDirectory {

    val entries: List<BankDirectoryEntry> = listOf(
        BankDirectoryEntry(1, "بانک آینده", "ayande.png", listOf("20004001", "20004002", "AyandehBank", "Ayandeh Bank"), "#8B5A2B"),
        BankDirectoryEntry(2, "بانک اقتصاد نوین", "eghtesadnovin.png", listOf("200050", "500015", "ENBank", "EN Bank", "200051", "90004800"), "#6B2D5C"),
        BankDirectoryEntry(3, "بانک انصار", "anasr.png", listOf("200036"), "#B8860B"),
        BankDirectoryEntry(4, "بانک ایران زمین", "iranzamin.png", listOf("300069000", "500045", "IZBANK", "IZ BANK", "30006905"), "#5E35B1"),
        BankDirectoryEntry(5, "بانک تجارت", "tejarat.png", listOf("200070", "100080", "50001080", "TejaratBank", "Tejarat Bank", "5000973189", "500012253"), "#1E40AF"),
        BankDirectoryEntry(6, "بانک توسعه تعاون", "toseetavon.png", listOf("20006438", "5000157", "TTBANK"), "#0284C7"),
        BankDirectoryEntry(7, "بانک توسعه صادرات", "tosesaderat.png", listOf("200048", "700730"), "#0F766E"),
        BankDirectoryEntry(8, "بانک حکمت ایرانیان", "hekmat.png", listOf("30008955"), "#1D4ED8"),
        BankDirectoryEntry(9, "بانک خاورمیانه", "khavar.png", listOf("20004860", "20004861", "KH M BANK"), "#B45309"),
        BankDirectoryEntry(10, "بانک دی", "day.png", listOf("20004002", "200043", "30002726", "2000766", "Day Bank"), "#0369A1"),
        BankDirectoryEntry(11, "بانک رفاه", "refah.png", listOf("300066", "Refah Bank", "RefahBank"), "#1E3A8A"),
        BankDirectoryEntry(12, "بانک سامان", "saman.png", listOf("20000", "Saman Bank", "9999920000", "SamanBank", "9999984080", "2000084080"), "#0284C7"),
        BankDirectoryEntry(13, "بانک سرمایه", "sarmaye.png", listOf("300058", "7007058"), "#475569"),
        BankDirectoryEntry(14, "بانک سپه", "sepah.png", listOf("200015", "6715000015", "6715000", "SEPAH BANK", "SEPAHBANK"), "#EA580C"),
        BankDirectoryEntry(15, "بانک سینا", "sina.png", listOf("300028", "500048", "Sina Bank", "SinaBank", "500019"), "#1D4ED8"),
        BankDirectoryEntry(16, "بانک شهر", "shahr.png", listOf("200035", "Bank Shahr"), "#DC2626"),
        BankDirectoryEntry(17, "بانک صادرات", "saderat.png", listOf("200040", "200060", "20004008", "700719", "BankSaderat", "30009419", "Bank Saderat"), "#1E3A8A"),
        BankDirectoryEntry(18, "بانک قرض‌الحسنه رسالت", "resalat.png", listOf("20004747", "500014747", "50004747", "ResalatBank", "50001474701", "Resalat Bank", "2000474701"), "#0891B2"),
        BankDirectoryEntry(19, "بانک قوامین", "ghavvamin.png", listOf("1000222", "20000222"), "#15803D"),
        BankDirectoryEntry(20, "بانک مسکن", "maskan.png", listOf("10002503", "500094", "50004920", "Bank Maskan", "BankMaskan"), "#EA580C"),
        BankDirectoryEntry(21, "بانک ملت", "mellat.png", listOf("20003304", "30007505", "30007501", "200033", "Bank Mellat", "BankMellat", "15560001"), "#DC2626"),
        BankDirectoryEntry(22, "بانک ملی", "melli.png", listOf("20004000", "200044", "700717", "30009417", "Bank Melli", "BankMelli", "3000941001"), "#B45309"),
        BankDirectoryEntry(23, "بانک مهر اقتصاد", "mehreeghtesad.png", listOf("200089", "1000089", "MEHREQTESAD", "MEHR EQTESAD"), "#16A34A"),
        BankDirectoryEntry(24, "بانک مهر ایران", "mehr.png", listOf("30008528", "10008528", "3000852803", "3000852800", "B.QMEHRIRAN"), "#16A34A"),
        BankDirectoryEntry(25, "بانک پارسیان", "parsian.png", listOf("300054", "200082", "500024", "PARSIANBANK", "PARSIAN BANK", "99902318"), "#991B1B"),
        BankDirectoryEntry(26, "بانک پاسارگاد", "pasargad.png", listOf("1000900", "30009000", "20009000", "B.Pasargad", "500019000", "50009000"), "#CA8A04"),
        BankDirectoryEntry(27, "بانک کارآفرین", "karafarin.png", listOf("30004321", "200004321", "1000004", "B.Karafarin"), "#15803D"),
        BankDirectoryEntry(28, "بانک کشاورزی", "keshavarzi.png", listOf("300081301", "5000181301", "KESHAVARZI"), "#166534"),
        BankDirectoryEntry(29, "بانک گردشگری", "gardeshgari.png", listOf("2000300", "TourismBank"), "#B91C1C"),
        BankDirectoryEntry(30, "بلوبانک", "bluebank.png", listOf("9999987641", "300087641", "90000258"), "#2563EB"),
        BankDirectoryEntry(31, "تجارت الکترونیک پارسیان", "tejartparsian.png", listOf("50002318"), "#991B1B"),
        BankDirectoryEntry(32, "صندوق کارآفرینی امید", "omid.png", listOf("10006858", "20006858"), "#0D9488"),
        BankDirectoryEntry(33, "مؤسسه آرمان", "arman.png", listOf("30008514"), "#4F46E5"),
        BankDirectoryEntry(34, "مؤسسه اعتباری توسعه", "etebaritose.png", listOf("30005816", "300058"), "#0369A1"),
        BankDirectoryEntry(35, "مؤسسه افضل توس", "afzal.png", listOf("30008878"), "#4338CA"),
        BankDirectoryEntry(36, "مؤسسه ثامن", "samen.png", listOf("20006901"), "#15803D"),
        BankDirectoryEntry(37, "مؤسسه عسکریه", "askar.png", listOf("200074374"), "#B45309"),
        BankDirectoryEntry(38, "مؤسسه میزان", "mizan.png", listOf("3000700500"), "#374151"),
        BankDirectoryEntry(39, "مؤسسه کوثر", "kowsar.png", listOf("50002477"), "#0F766E"),
        BankDirectoryEntry(40, "پست بانک", "postbank.png", listOf("200029", "100029", "50004940", "20004940", "POSTBANK"), "#1D4ED8"),
        BankDirectoryEntry(41, "ویپاد", "pod.png", listOf("30009017", "1000214", "5000114"), "#059669"),
        BankDirectoryEntry(42, "مؤسسهٔ اعتباری نور", "noor.png", listOf("30009480"), "#0284C7"),
        BankDirectoryEntry(43, "بانک مرکزی", "markazi.png", listOf("3000941004"), "#1E293B"),
        BankDirectoryEntry(44, "قرض‌الحسنه", "qarz.png", emptyList(), "#0D9488"),
        BankDirectoryEntry(45, "بانک صنعت و معدن", "sanatvamadan.png", listOf("100099"), "#334155"),
        BankDirectoryEntry(46, "صندوق قرض‌الحسنهٔ امداد ولایت", "sqev.png", listOf("SQEV"), "#059669"),
        BankDirectoryEntry(47, "بانک مشترک ایران و ونزوئلا", "iv.png", listOf("1000018"), "#1E40AF"),
        BankDirectoryEntry(48, "صندوق قرض‌الحسنه جام جم", "jamejam.png", listOf("5000150697"), "#2563EB"),
        BankDirectoryEntry(49, "کارت اتکا", "hekmatetka.png", listOf("100072419", "100061915"), "#4F46E5"),
        BankDirectoryEntry(50, "مؤسسهٔ اعتباری ملل", "melal.png", listOf("200022222"), "#B45309"),
        BankDirectoryEntry(51, "صندوق قرض‌الحسنهٔ جاویدان", "sjbank.png", listOf("30008410"), "#0D9488"),
        BankDirectoryEntry(52, "صندوق حامی مفید", "mofid.png", listOf("MofidCard"), "#0284C7"),
        BankDirectoryEntry(53, "دیجی‌کارت", "digipay.png", listOf("50003004602"), "#E11D48"),
        BankDirectoryEntry(54, "صندوق قرض‌الحسنهٔ مس", "mes.png", listOf("30004948222355"), "#D97706"),
        BankDirectoryEntry(55, "اعتبار بلوبانک", "bluebank.png", listOf("اعتبار بلوبانک"), "#3B82F6"),
        BankDirectoryEntry(56, "میلی کارت", "milli.png", listOf("Milli"), "#D97706"),
        BankDirectoryEntry(57, "صندوق هدیه فارابی", "farabi.png", listOf("صندوق هدیه فارابی"), "#4F46E5"),
        BankDirectoryEntry(58, "کیف پول ایران", "iranwallet.png", listOf("IRANWallet"), "#059669"),
        BankDirectoryEntry(59, "بلو بیزینس", "bluebank.png", listOf("بلو بیزینس"), "#1D4ED8")
    )

    /**
     * Lookup sequence L01..L58 mapping per Section 20.5:
     * L01=1 .. L30=30, L31=55, L32=59, L33=56, L34=31..L44=41, L45=57, L46=58, L47=42, L48=43, L49=45..L58=54
     */
    val lookupTestOrderBankIds: List<Int> = listOf(
        1, 2, 3, 4, 5, 6, 7, 8, 9, 10,
        11, 12, 13, 14, 15, 16, 17, 18, 19, 20,
        21, 22, 23, 24, 25, 26, 27, 28, 29, 30,
        55, 59, 56, 31, 32, 33, 34, 35, 36, 37,
        38, 39, 40, 41, 57, 58, 42, 43, 45, 46,
        47, 48, 49, 50, 51, 52, 53, 54
    )

    fun getById(id: Int): BankDirectoryEntry? = entries.find { it.id == id }

    /**
     * Cleans sender number per §19.6:
     * Remove "+98", remove "+", remove leading "0", normalize Persian/Arabic characters & trim whitespace.
     */
    fun cleanSender(rawSender: String): String {
        var s = SmsNormalizer.normalize(rawSender).trim()
        if (s.startsWith("+98")) {
            s = s.removePrefix("+98")
        } else if (s.startsWith("98") && s.length > 6 && s.all { it.isDigit() }) {
            s = s.removePrefix("98")
        }
        if (s.startsWith("+")) {
            s = s.removePrefix("+")
        }
        while (s.startsWith("0") && s.length > 1) {
            s = s.removePrefix("0")
        }
        return s.trim()
    }

    /**
     * Exact case-insensitive resolution against BankDirectoryEntry.senderAliases (§19.6).
     * Never uses fuzzy matching. Reports isAmbiguous = true when multiple banks share an alias.
     */
    fun resolveSender(rawSender: String): SenderResolutionResult {
        val cleaned = cleanSender(rawSender)
        if (cleaned.isEmpty()) {
            return SenderResolutionResult(cleaned, emptyList(), null, false)
        }
        val matched = entries.filter { entry ->
            entry.senderAliases.any { alias ->
                cleanSender(alias).equals(cleaned, ignoreCase = true)
            }
        }
        return SenderResolutionResult(
            cleanedSender = cleaned,
            matchedBanks = matched,
            primaryBank = matched.firstOrNull(),
            isAmbiguous = matched.size > 1
        )
    }
}
