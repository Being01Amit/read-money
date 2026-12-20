package me.amitportfolio.readmoney.core

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.util.Currency

// The names of Confidence and Ignored are stored. Add new ones, but never rename them.

enum class Outcome { PAYMENT, IGNORED, CODE }

enum class Flow { OUT, IN }

/** HIGH is saved without asking. MEDIUM is saved and needs a look. LOW is only shown, and nothing is saved until you act. */
enum class Confidence { HIGH, MEDIUM, LOW }

enum class Ignored { CODE, REQUEST, UPCOMING, FAILED, OFFER, BALANCE, OTHER, NOT_A_PAYMENT }

enum class CardKind { CREDIT, DEBIT }

/** What one alert says. Anything it does not say is null. */
data class Reading(
    val outcome: Outcome,
    val ignored: Ignored? = null,
    val confidence: Confidence? = null,
    /** The wording that was recognised, or "general". */
    val rule: String? = null,
    /** In the smallest unit of [currency], such as paise. */
    val amountMinor: Long? = null,
    val currency: String = "INR",
    val flow: Flow? = null,
    val isRefund: Boolean = false,
    val isCardBill: Boolean = false,
    val shop: String? = null,
    /** A UPI ID, when the alert gives one beside the name. */
    val handle: String? = null,
    val bank: Bank? = null,
    val digits: String? = null,
    val card: CardKind? = null,
    val method: PaymentMethod = PaymentMethod.UNKNOWN,
    val paidWith: PaidWith = PaidWith.UNKNOWN,
    val reference: String? = null,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
)

/** Reads the text of one alert. Nothing here touches Android or storage. */
object AlertReader {
    /** Raise this when the rules get better, so alerts that were not understood are read again. */
    const val VERSION = 1

    private val ic = RegexOption.IGNORE_CASE

    /** Wordings a bank is known to use. Each one stands alone, so adding one cannot change the others. */
    private class Wording(val id: String, val bank: Bank, pattern: String) {
        val pattern = Regex(pattern, RegexOption.IGNORE_CASE)
    }

    private val wordings = listOf(
        Wording("hdfc-upi-sent", Bank.HDFC, """^\s*sent\s+rs\.?\s*[\d,.]+\s+from\s+hdfc\s+bank"""),
        Wording(
            "hdfc-card-spent",
            Bank.HDFC,
            """^\s*spent\s+rs\.?\s*[\d,.]+\s+(?:on|from)\s+hdfc\s+bank\s+(?:\w+\s+)?card"""
        ),
        Wording(
            "hdfc-netbanking",
            Bank.HDFC,
            """^\s*payment\s+successful\W+rs\.?\s*[\d,.]+\s+from\s+a/c"""
        ),
        Wording(
            "hdfc-received",
            Bank.HDFC,
            """^\s*(?:credit\s+alert\W+|update\W+)?(?:rs\.?|inr)\s*[\d,.]+\s+(?:is\s+|has\s+been\s+)?(?:credited|deposited)\s+(?:to|in)\s+(?:your\s+)?hdfc\s+bank"""
        ),
        Wording(
            "hdfc-withdrawn",
            Bank.HDFC,
            """^\s*(?:rs\.?\s*[\d,.]+\s+withdrawn|withdrawn\s+rs\.?\s*[\d,.]+)\s+from\s+hdfc\s+bank"""
        ),
        Wording("kotak-sent", Bank.KOTAK, """^\s*sent\s+rs\.?\s*[\d,.]+\s+from\s+(?:kotak|x+\d)"""),
        Wording(
            "kotak-received",
            Bank.KOTAK,
            """^\s*received\s+rs\.?\s*[\d,.]+\s+in\s+your\s+kotak"""
        ),
        Wording(
            "kotak-cashback",
            Bank.KOTAK,
            """^\s*cashback\s+of\s+rs\.?\s*[\d,.]+\s+has\s+been\s+sent\s+to\s+your\s+kotak"""
        ),
        Wording(
            "kotak-card-spent",
            Bank.KOTAK,
            """^\s*(?:rs\.?|[a-z]{3})\s*[\d,.]+\s+spent\s+(?:on|via)\s+(?:your\s+)?kotak\s+(?:\w+\s+)?card"""
        ),
        Wording(
            "kotak-card-bill",
            Bank.KOTAK,
            """^\s*payment\s+of\s+(?:rs\.?|inr)\s*[\d,.]+\s+(?:has\s+been\s+)?received\s+(?:on|towards|for|against)\s+your\s+kotak\s+(?:\w+\s+)?card"""
        ),
        Wording(
            "iob-credited",
            Bank.IOB,
            """^\s*your\s+a/c\s+no\.?\s*x+\d+\s+is\s+credited\s+by"""
        ),
        Wording(
            "iob-debited",
            Bank.IOB,
            """^\s*your\s+a/c\s+no\.?\s*x+\d+\s+(?:is\s+)?debited\s+for\s+payee"""
        ),
        Wording(
            "iob-moved",
            Bank.IOB,
            """^\s*rs\.?\s*[\d,.]+\s+(?:debited\s+to|credited\s+to)\s+\w{2}-x+\d+"""
        ),
    )

    // "Never share your OTP" appears in ordinary payment alerts, so the code itself must be there.
    private const val CODE_WORD =
        """(?:otp|one[\s-]?time\s(?:password|passcode|pin|code)|verification\scode|security\scode|passcode)"""
    private val codes = listOf(
        Regex("""\b\d{4,8}\b[^.\n]{0,40}\b$CODE_WORD\b""", ic),
        Regex("""\b$CODE_WORD\b\s*[:\-]?\s*\d{4,8}\b""", ic),
        Regex("""\b$CODE_WORD\b[\s\S]{0,120}?\bis\s*:?\s*\d{4,8}\b(?!\s*(?:/-|rupees))""", ic),
    )

    private const val NUMBER = """(\d[\d,]*(?:\.\d{1,2})?)"""
    private val rupeeAmounts = listOf(
        Regex("""(?:₹|\brs\.?|\binr\.?)\s*$NUMBER""", ic),
        // Some banks leave the currency out: "A/C X1234 debited by 40.0".
        Regex("""\b(?:debited|credited)\s+(?:by|for|with)\s+$NUMBER(?![\d/-])""", ic),
    )
    private val foreignAmount =
        Regex("""(?:\b(USD|EUR|GBP|AED|SGD|THB|JPY|AUD|CAD|CHF|NZD|HKD|CNY|MYR|IDR|VND|KRW|LKR|NPR|BDT|BTN|QAR|SAR|OMR|KWD|BHD|ZAR|SEK|NOK|DKK|TRY)|([$€£]))\s*(\d[\d,]*(?:\.\d{1,3})?)""")
    private val balanceBefore =
        Regex("""\b(?:bal(?:ance)?|acbal|limit|lmt|outstanding|due)\b[^₹.;!\n]{0,30}$""", ic)
    private val balanceWord = Regex("""\b(?:bal(?:ance)?|limit|statement)\b""", ic)

    private val completed = Regex(
        """\b(?:debited|spent|paid|sent|withdrawn|deducted|charged|purchased?|credited|received|refunded|deposited|reversed)\b|\bpayment successful\b""",
        ic
    )

    // "Sent to your account" is money in, unlike "sent" on its own.
    private const val TO_YOU =
        """(?:(?:to\s+)?you\b|to\s+your\s+(?:\w+\s+){0,3}(?:a/c|account)\b)"""
    private val incoming = Regex(
        """\b(?:credited|received|refunded|refund|deposited|reversed)\b|\b(?:paid|sent)\s+$TO_YOU""",
        ic
    )
    private val outgoing = Regex(
        """\b(?:debited|spent|paid|sent|withdrawn|deducted|charged|purchased?)\b(?!\s+$TO_YOU)""",
        ic
    )
    private val refund = Regex("""\b(?:refund(?:ed)?|revers(?:ed|al))\b""", ic)

    // Says that money has already moved, unlike "will be debited".
    private val moved = Regex(
        """(?<!\b(?:be|get)\s)(?<!\bauto[\s-])\b(?:debited|spent|withdrawn|deducted)\b|\b(?:is|was|has been)\s+credited\b""",
        ic
    )

    private val request = Regex("""\brequest(?:ed|ing|s)?\b""", ic)
    private val failed = Regex(
        """\b(?:failed|declined|unsuccessful|rejected)\b|\b(?:could not|couldn't|not) be (?:completed|processed)\b""",
        ic
    )
    private val upcoming = Regex(
        """\bwill be (?:auto[\s-]?)?(?:debited|deducted|charged|credited)\b|\b(?:is|are|amount|total|minimum|min)\s+due\b|\bdue\s+(?:on|date|by)\b""",
        ic
    )

    // Shops can be called "Win Mart", so these words count only when the wording is not a known one.
    private val offer = Regex("""\b(?:offer|coupon|voucher|lucky|win|upto|up to)\b""", ic)

    private val referenceNumber = Regex(
        """\b(?:ref(?:erence)?|refno|utr|rrn|upi|txn|transaction)(?:[\s.:#/-]|no|number|id|ref)*(\d{9,18})\b""",
        ic
    )

    private val digitPatterns = listOf(
        Regex(
            """(?:\ba/?c|\bacct|\baccount|\bcard|\bsb|\bca)\b(?:\s*no\.?)?(?:\s+ending(?:\s+(?:with|in))?)?[\s:.\-]*[x*]*(\d{2,4})\b""",
            ic
        ),
        Regex("""(?<![a-z0-9])[x*]{2,}(\d{2,4})\b""", ic),
    )

    // A name ends where the next fact starts.
    private const val NAME =
        """([^\n]{2,60}?)(?=\s+on\s+(?:date\s+)?\d|\s+(?:ref(?:no|erence)?|via|using|through|upi ref)\b|\s+for\s+(?:rs|inr|₹)|\s*[(;,\[]|\.(?:\s|$)|\.\w+\s+ref\b|\s*\n|\s*$)"""
    private val paidTo = listOf(
        Regex("""\b(?:payee|towards)\s+$NAME""", ic),
        Regex("""\bat\s+(?:upi-\d+-)?$NAME""", ic),
        Regex("""\bto\s+(?:vpa\s+)?$NAME""", ic),
        Regex(""";\s*([^\n;]{2,60}?)\s+credited\b""", ic),
        Regex("""]\s*$NAME""", ic),
    )
    private val cameFrom = listOf(
        Regex("""\bfrom\s+(?:vpa\s+)?$NAME""", ic),
        Regex("""\blinked\s+to\s+vpa\s+$NAME""", ic),
        Regex("""^\s*([^\n₹]{2,60}?)\s+(?:has\s+)?(?:paid|sent)\s+you\b""", ic),
    )
    private val notAName = Regex(
        """^(?:your|you|block|report|avoid|know|date|\w{2}-x+\d+|x+\d+|\*+\d+)\b|\ba/?c\b|\baccount\b|\bcard\b|^\d+$|^https?:""",
        ic
    )
    private val nameAndHandle = Regex("""(.{2,}?)-([\w.\-]+@[\w.\-]+)""")

    private val months =
        listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val yearFirst =
        Regex("""\b(20\d{2})-(\d{2})-(\d{2})(?::(\d{2}):(\d{2})(?::(\d{2}))?)?""")
    private val dayFirst = Regex("""(?<![\d/-])(\d{1,2})[/-](\d{1,2})[/-](20\d{2}|\d{2})(?!\d)""")
    private val monthName = Regex(
        """(?<![\d])(\d{1,2})[\s-]?(${months.joinToString("|")})[a-z]*[\s-]?(20\d{2}|\d{2})(?!\d)""",
        ic
    )

    fun isCode(text: String) = codes.any { it.containsMatchIn(text) }

    fun read(text: String, channel: Channel, sender: String, packageName: String? = null): Reading {
        if (isCode(text)) return Reading(Outcome.CODE, Ignored.CODE)
        val app = packageName?.let(Senders::app)
        val bank = Senders.banks[Senders.key(sender)] ?: app?.bank
        val known = wordings.find { it.bank == bank && it.pattern.containsMatchIn(text) }
        fun ignore(why: Ignored) = Reading(Outcome.IGNORED, why)

        if (failed.containsMatchIn(text)) return ignore(Ignored.FAILED)
        val rupees = rupeeAmount(text)
        val digits = digitPatterns.firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1) }
        if (known == null) {
            // Banks end real payment alerts with "If you did not request this" or an advert. Once an alert has said what left
            // which account, such words no longer reject it.
            val told = moved.find(text)?.range?.first?.takeIf { rupees != null && digits != null }
                ?: Int.MAX_VALUE

            fun rejects(words: Regex) = words.find(text)?.let { it.range.first < told } == true
            if (rejects(request)) return ignore(Ignored.REQUEST)
            if (rejects(upcoming)) return ignore(Ignored.UPCOMING)
            if (rejects(offer)) return ignore(Ignored.OFFER)
        }
        if (!completed.containsMatchIn(text)) return ignore(if (balanceWord.containsMatchIn(text)) Ignored.BALANCE else Ignored.OTHER)

        val foreign = if (rupees == null) foreignAmount(text) else null
        val flow = flow(text)
        val amount = rupees ?: foreign?.second
        val reference = referenceNumber.find(text)?.groupValues?.get(1)
        val (shop, handle) = name(text, flow)
        val card = when {
            Regex("""\bcredit\s+card\b""", ic).containsMatchIn(text) -> CardKind.CREDIT
            Regex("""\bcard\b""", ic).containsMatchIn(text) -> CardKind.DEBIT
            else -> null
        }
        val isRefund = flow == Flow.IN && refund.containsMatchIn(text)
        val when_ = date(text)
        return Reading(
            Outcome.PAYMENT,
            confidence = when {
                amount == null -> Confidence.LOW
                known != null && (digits != null || reference != null) -> Confidence.HIGH
                else -> Confidence.MEDIUM
            },
            rule = known?.id ?: "general",
            amountMinor = amount,
            currency = foreign?.first ?: "INR",
            flow = flow,
            isRefund = isRefund,
            isCardBill = flow == Flow.IN && card == CardKind.CREDIT && !isRefund && Regex(
                """\bpayment\b""",
                ic
            ).containsMatchIn(text),
            shop = shop, handle = handle, bank = bank, digits = digits, card = card,
            method = method(text, channel, known?.id, card),
            paidWith = app?.paidWith?.takeIf { flow == Flow.OUT } ?: PaidWith.UNKNOWN,
            reference = reference,
            date = when_?.first, time = when_?.second,
        )
    }

    private fun rupeeAmount(text: String): Long? = rupeeAmounts.firstNotNullOfOrNull { pattern ->
        pattern.findAll(text)
            .filterNot { balanceBefore.containsMatchIn(text.substring(0, it.range.first)) }
            .firstNotNullOfOrNull { minor(it.groupValues[1], 2) }
    }

    private fun foreignAmount(text: String): Pair<String, Long>? =
        foreignAmount.findAll(text).firstNotNullOfOrNull { m ->
            val code = m.groupValues[1].ifEmpty {
                mapOf("$" to "USD", "€" to "EUR", "£" to "GBP").getValue(m.groupValues[2])
            }
            minor(m.groupValues[3], decimals(code))?.let { code to it }
        }

    // Whichever comes first wins: "debited for Rs 40; SHOP credited" is money going out.
    private fun flow(text: String): Flow {
        val out = outgoing.find(text)?.range?.first ?: Int.MAX_VALUE
        val into = incoming.find(text)?.range?.first ?: Int.MAX_VALUE
        return if (into < out) Flow.IN else Flow.OUT
    }

    private fun name(text: String, flow: Flow): Pair<String?, String?> {
        val patterns = if (flow == Flow.OUT) paidTo else cameFrom
        val found = patterns.firstNotNullOfOrNull { p ->
            p.findAll(text)
                .map { it.groupValues[1].trim().trimEnd('-', ':').replace(Regex("\\s+"), " ") }
                .firstOrNull { it.length >= 2 && !notAName.containsMatchIn(it) }
        } ?: return null to null
        val both = nameAndHandle.matchEntire(found) ?: return found to found.takeIf { '@' in it }
        return both.groupValues[1].trim() to both.groupValues[2]
    }

    private fun method(
        text: String,
        channel: Channel,
        rule: String?,
        card: CardKind?
    ): PaymentMethod {
        fun says(words: String) = Regex("""\b(?:$words)\b""", ic).containsMatchIn(text)
        return when {
            says("withdrawn|atm") -> PaymentMethod.ATM
            says("upi|vpa") || channel == Channel.UPI || rule == "hdfc-upi-sent" || rule == "kotak-sent" -> PaymentMethod.UPI
            card != null -> PaymentMethod.CARD
            says("neft|imps|rtgs|netbanking|net banking") -> PaymentMethod.BANK_TRANSFER
            else -> PaymentMethod.UNKNOWN
        }
    }

    private fun date(text: String): Pair<LocalDate, LocalTime?>? {
        fun day(year: String, month: Int, day: String) = try {
            LocalDate.of(year.toInt().let { if (it < 100) 2000 + it else it }, month, day.toInt())
        } catch (_: DateTimeException) {
            null
        }
        yearFirst.find(text)?.let { m ->
            val (y, mo, d, h, min, s) = m.destructured
            val date = day(y, mo.toInt(), d) ?: return@let
            val time = if (h.isEmpty()) null else try {
                LocalTime.of(h.toInt(), min.toInt(), s.ifEmpty { "0" }.toInt())
            } catch (_: DateTimeException) {
                null
            }
            return date to time
        }
        dayFirst.find(text)?.let { m ->
            day(
                m.groupValues[3],
                m.groupValues[2].toInt(),
                m.groupValues[1]
            )?.let { return it to null }
        }
        monthName.find(text)?.let { m ->
            day(
                m.groupValues[3],
                months.indexOf(m.groupValues[2].lowercase()) + 1,
                m.groupValues[1]
            )?.let { return it to null }
        }
        return null
    }

    /** Exact conversion, never through a floating-point number. */
    fun minor(input: String, decimals: Int): Long? {
        val clean = input.replace(",", "").trim()
        if (!Regex("""\d{1,12}(\.\d*)?""").matches(clean)) return null
        val whole = clean.substringBefore('.').toLong()
        val part =
            clean.substringAfter('.', "").padEnd(decimals, '0').take(decimals).ifEmpty { "0" }
                .toLong()
        var scale = 1L
        repeat(decimals) { scale *= 10 }
        return (whole * scale + part).takeIf { it > 0 }
    }
}

fun decimals(currency: String): Int = try {
    Currency.getInstance(currency).defaultFractionDigits.coerceAtLeast(0)
} catch (_: IllegalArgumentException) {
    2
}
