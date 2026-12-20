package readmoney.capturetest

/** What an alert turned out to be. The names are stored, so do not rename them mid-test. */
enum class Outcome(val label: String) {
    PAYMENT("Readable payment"),
    NO_AMOUNT("No amount visible"),
    NOT_PAYMENT("Not a completed payment"),
    CODE("One-time code, text not stored"),
    HIDDEN("Hidden by Android"),
}

enum class Direction { OUT, IN }

data class Reading(
    val outcome: Outcome,
    val amountPaise: Long? = null,
    val direction: Direction? = null,
    val reference: String? = null,
)

/** Reads the text of one alert. Plain Kotlin, so it can be tested without a phone. */
object AlertReader {
    private val ic = RegexOption.IGNORE_CASE

    // "Never share your OTP" appears in ordinary debit alerts, so the code itself must be present.
    private const val CODE_WORD = """(?:otp|one[\s-]?time\s(?:password|passcode|pin|code)|verification\scode|security\scode|passcode)"""
    private val codes = listOf(
        Regex("""\b\d{4,8}\b[^.\n]{0,40}\b$CODE_WORD\b""", ic),
        Regex("""\b$CODE_WORD\b\s*[:\-]?\s*\d{4,8}\b""", ic),
        Regex("""\b$CODE_WORD\b[\s\S]{0,120}?\bis\s*:?\s*\d{4,8}\b(?!\s*(?:/-|rupees))""", ic),
    )

    private const val NUMBER = """(\d[\d,]*(?:\.\d{1,2})?)"""
    private val amounts = listOf(
        Regex("""(?:₹|\brs\.?|\binr\.?)\s*$NUMBER""", ic),
        // Some banks leave the currency out: "A/C X1234 debited by 40.0".
        Regex("""\b(?:debited|credited)\s+(?:by|for|with)\s+$NUMBER(?![\d/-])""", ic),
    )
    private val balanceBefore = Regex("""\b(?:bal(?:ance)?|limit|lmt|outstanding|due)\b[^₹.;!\n]{0,30}$""", ic)

    private val completed = Regex(
        """\b(?:debited|spent|paid|sent|withdrawn|deducted|charged|purchased?|credited|received|refunded|deposited|reversed)\b|\bpayment successful\b""", ic,
    )
    // "Sent to your account" is money in, unlike "sent" on its own.
    private const val TO_YOU = """(?:(?:to\s+)?you\b|to\s+your\s+(?:\w+\s+){0,3}(?:a/c|account)\b)"""
    private val incoming = Regex(
        """\b(?:credited|received|refunded|refund|deposited|reversed)\b|\b(?:paid|sent)\s+$TO_YOU""", ic,
    )
    private val outgoing = Regex("""\b(?:debited|spent|paid|sent|withdrawn|deducted|charged|purchased?)\b(?!\s+$TO_YOU)""", ic)
    private val notCompleted = Regex(
        """\brequest(?:ed|ing|s)?\b|\bwill be (?:auto[\s-]?)?(?:debited|deducted|charged|credited)\b|\b(?:failed|declined|unsuccessful|rejected)\b|""" +
            """\b(?:could not|couldn't|not) be (?:completed|processed)\b|\b(?:is|are|amount|total|minimum|min)\s+due\b|\bdue\s+(?:on|date|by)\b|""" +
            """\b(?:offer|coupon|voucher|lucky|win)\b|\bupto\b|\bup to\b""", ic,
    )
    private val referenceNumber = Regex(
        """\b(?:ref(?:erence)?|refno|utr|rrn|upi|txn|transaction)(?:[\s.:#/-]|no|number|id|ref)*(\d{9,18})\b""", ic,
    )

    fun isCode(text: String) = codes.any { it.containsMatchIn(text) }

    fun read(text: String): Reading {
        if (isCode(text)) return Reading(Outcome.CODE)
        val amount = amount(text)
        val ref = referenceNumber.find(text)?.groupValues?.get(1)
        if (notCompleted.containsMatchIn(text)) return Reading(Outcome.NOT_PAYMENT, amount, reference = ref)
        if (amount == null) {
            // A balance on its own is not a payment. If money moved, the amount is missing from the alert.
            val onlyBalance = amounts.any { it.containsMatchIn(text) } && !completed.containsMatchIn(text)
            return Reading(if (onlyBalance) Outcome.NOT_PAYMENT else Outcome.NO_AMOUNT, reference = ref)
        }
        if (!completed.containsMatchIn(text)) return Reading(Outcome.NOT_PAYMENT, amount, reference = ref)
        return Reading(Outcome.PAYMENT, amount, direction(text), ref)
    }

    private fun amount(text: String): Long? = amounts.firstNotNullOfOrNull { pattern ->
        pattern.findAll(text)
            .filterNot { balanceBefore.containsMatchIn(text.substring(0, it.range.first)) }
            .firstNotNullOfOrNull { toPaise(it.groupValues[1]) }
    }

    // Whichever comes first wins: "debited for Rs 40; SHOP credited" is money going out.
    private fun direction(text: String): Direction {
        val out = outgoing.find(text)?.range?.first ?: Int.MAX_VALUE
        val into = incoming.find(text)?.range?.first ?: Int.MAX_VALUE
        return if (into < out) Direction.IN else Direction.OUT
    }

    /** Exact conversion, never through a floating-point number. */
    fun toPaise(input: String): Long? {
        val clean = input.replace(",", "").trim()
        if (!Regex("""\d{1,12}(\.\d{0,2})?""").matches(clean)) return null
        val rupees = clean.substringBefore('.').toLong()
        val paise = clean.substringAfter('.', "").padEnd(2, '0').toLong()
        return (rupees * 100 + paise).takeIf { it > 0 }
    }
}

/** Shows paise in Indian grouping, for example 12450050 as ₹1,24,500.50. */
fun rupees(paise: Long): String {
    val whole = (paise / 100).toString()
    val head = whole.dropLast(3)
    val grouped = if (head.isEmpty()) whole
    else head.reversed().chunked(2).joinToString(",").reversed() + "," + whole.takeLast(3)
    val part = paise % 100
    return "₹$grouped" + if (part == 0L) "" else "." + part.toString().padStart(2, '0')
}
