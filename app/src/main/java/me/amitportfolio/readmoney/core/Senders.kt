package me.amitportfolio.readmoney.core

/** The kind of app an alert came from. The names are stored. [needsSender] marks apps that also carry private messages. */
enum class Channel(val label: String, val needsSender: Boolean) {
    SMS("Bank texts", true),
    EMAIL("Bank emails", true),
    UPI("Payment app", false),
    BANK("Bank app", false),
    OTHER("Other app", true),
}

enum class Bank { KOTAK, HDFC, IOB }

/** An app that can show payment alerts. */
class AlertSourceApp(
    val packageName: String,
    val name: String,
    val channel: Channel,
    val paidWith: PaidWith = PaidWith.UNKNOWN,
    val bank: Bank? = null
)

/** Which apps and senders may be read. Everything else is dropped without being saved. */
object Senders {
    /** The order they are listed in. */
    val apps = listOf(
        AlertSourceApp("com.samsung.android.messaging", "Samsung Messages", Channel.SMS),
        AlertSourceApp("com.google.android.apps.messaging", "Google Messages", Channel.SMS),
        AlertSourceApp("com.google.android.gm", "Gmail", Channel.EMAIL),
        AlertSourceApp(
            "com.google.android.apps.nbu.paisa.user",
            "Google Pay",
            Channel.UPI,
            PaidWith.GOOGLE_PAY
        ),
        AlertSourceApp("net.one97.paytm", "Paytm", Channel.UPI, PaidWith.PAYTM),
        AlertSourceApp(
            "com.samsung.android.spay",
            "Samsung Wallet",
            Channel.UPI,
            PaidWith.SAMSUNG_PAY
        ),
        AlertSourceApp("com.kotak.bank.mobile", "Kotak Bank", Channel.BANK, bank = Bank.KOTAK),
        AlertSourceApp("com.hdfcbank.android.now", "HDFC Bank", Channel.BANK, bank = Bank.HDFC),
        AlertSourceApp("com.iob.iobconnect", "IOB Connect", Channel.BANK, bank = Bank.IOB),
    )

    fun app(packageName: String) = apps.find { it.packageName == packageName }
    fun channel(packageName: String) = app(packageName)?.channel ?: Channel.OTHER

    /** Your banks' names, approved from the start. */
    val approved = listOf("KOTAKB", "KOTAKD", "Kotak Mahindra Bank", "HDFCBK", "IOBCHN")

    /** The same names in the form [key] gives, with the bank each belongs to. */
    val banks: Map<String, Bank> = mapOf(
        "kotakb" to Bank.KOTAK,
        "kotakd" to Bank.KOTAK,
        "kotak mahindra bank" to Bank.KOTAK,
        "hdfcbk" to Bank.HDFC,
        "iobchn" to Bank.IOB,
    )

    // Bank texts come from names such as "VM-HDFCBK-S". The first two letters change with the operator, and the last one
    // with the route, so only the middle part names the bank.
    private val header = Regex("""[A-Z]{2}-([A-Z0-9]{3,9})(?:-[A-Z])?""")
    private val businessWord = Regex(
        """\b(?:bank|card|alerts?|upi|payments?|wallet|paytm|phonepe)\b|bank""",
        RegexOption.IGNORE_CASE
    )

    fun name(sender: String): String =
        sender.trim().let { s -> header.matchEntire(s.uppercase())?.groupValues?.get(1) ?: s }

    fun key(sender: String): String = name(sender).lowercase()

    /** Only such names are offered for approval. Anything else could be a private contact, and is never kept. */
    fun looksLikeBusiness(sender: String): Boolean =
        header.matches(sender.trim().uppercase()) || businessWord.containsMatchIn(sender)
}
