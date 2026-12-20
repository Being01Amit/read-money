package me.amitportfolio.readmoney.core

import java.time.Duration
import java.time.LocalDate
import java.util.Locale

/** What is compared when an alert might describe a payment that is already there. */
data class Seen(
    val id: String,
    val flow: Flow,
    val amountMinor: Long,
    val currency: String,
    val at: Long,
    /** False when only the day is known. */
    val exact: Boolean,
    val day: LocalDate,
    val reference: String?,
    val accountId: String?,
    /** The kinds of alert behind it. Empty for a payment you typed in, and after restoring an old backup. */
    val channels: Set<Channel>,
    val typed: Boolean = false,
    val deleted: Boolean = false,
    /** True when the alert itself gives the time, to the second. */
    val timed: Boolean = false,
)

sealed interface Match {
    data object New : Match

    /** Another alert about the payment [id]. */
    data class Same(val id: String) : Match

    /** Perhaps the payment [id]. Left out of the totals until you choose. */
    data class Ask(val id: String) : Match

    /** Probably a second payment like [id]. Both count. */
    data class Twice(val id: String) : Match

    /** The other half of money moved between your own accounts. */
    data class Move(val id: String) : Match
}

private val CLOSE = Duration.ofMinutes(10).toMillis()

/** Decides what a new alert is, in the order of section 6 of the exploration document. */
fun match(new: Seen, known: List<Seen>): Match {
    val alike = known.filter { it.amountMinor == new.amountMinor && it.currency == new.currency }
    fun sameReference(k: Seen) = new.reference != null && k.reference == new.reference
    fun differ(k: Seen) =
        new.reference != null && k.reference != null && k.reference != new.reference

    fun near(k: Seen) =
        if (new.exact && k.exact) Math.abs(new.at - k.at) <= CLOSE else new.day == k.day

    fun sameAccount(k: Seen) =
        new.accountId == null || k.accountId == null || new.accountId == k.accountId

    fun bothYours(k: Seen) =
        new.accountId != null && k.accountId != null && new.accountId != k.accountId

    val (sameWay, otherWay) = alike.partition { it.flow == new.flow }
    sameWay.find(::sameReference)?.let { return Match.Same(it.id) }
    sameWay.find { it.timed && new.timed && it.at == new.at && !differ(it) && sameAccount(it) }
        ?.let { return Match.Same(it.id) }
    otherWay.find { sameReference(it) && bothYours(it) && !it.deleted }
        ?.let { return Match.Move(it.id) }

    val open = sameWay.filter { !differ(it) && sameAccount(it) }
    open.find { it.typed && it.channels.isEmpty() && !it.deleted && it.day == new.day }
        ?.let { return Match.Ask(it.id) }

    // A second payment like the first one may have been reported by another app too, so every close one is a candidate.
    val candidates = sameWay.filter { !it.typed || it.channels.isNotEmpty() }
        .filter { !differ(it) && sameAccount(it) && near(it) && it.channels.none(new.channels::contains) }
    if (candidates.size == 1) return Match.Same(candidates.single().id)
    if (candidates.size > 1) return Match.Ask(candidates.first().id)

    open.find { !it.deleted && near(it) && it.channels.any(new.channels::contains) }
        ?.let { return Match.Twice(it.id) }
    otherWay.find { !it.deleted && !differ(it) && bothYours(it) && near(it) }
        ?.let { return Match.Move(it.id) }
    return Match.New
}

/** "HIGHWAY FUELS" becomes "Highway Fuels". Short codes such as "NTB", and UPI IDs, stay as they are. */
fun shopName(text: String): String {
    val clean = text.trim().replace(Regex("\\s+"), " ")
    if ('@' in clean || clean.any { it.isLowerCase() } || clean.split(' ')
            .none { it.length > 3 }) return clean
    return clean.split(' ').joinToString(" ") { w ->
        w.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
    }
}

// A short list on purpose. Your own choice for a shop always comes first.
private val wellKnown = mapOf(
    "food" to "swiggy|zomato|dominos|mcdonalds|kfc|starbucks|eatsure",
    "groceries" to "bigbasket|blinkit|zepto|dmart|jiomart|instamart",
    "travel" to "uber|ola|rapido|irctc|redbus|indigo|fastag|makemytrip",
    "bills" to "airtel|jio|bescom|tneb|bsnl|tatapower",
    "shopping" to "amazon|flipkart|myntra|ajio|meesho|nykaa|ikea",
    "health" to "apollo|pharmeasy|netmeds|medplus|1mg",
    "entertainment" to "netflix|spotify|hotstar|bookmyshow|pvr|inox",
).mapValues { Regex("""\b(?:${it.value})\b""", RegexOption.IGNORE_CASE) }

fun usualCategory(shop: String): String? =
    wellKnown.entries.find { it.value.containsMatchIn(shop) }?.key
