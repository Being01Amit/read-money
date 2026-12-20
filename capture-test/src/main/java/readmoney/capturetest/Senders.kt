package readmoney.capturetest

/** Where an alert came from. */
enum class Channel(val label: String) { SMS("SMS"), UPI("UPI app"), BANK("Bank app"), EMAIL("Email"), OTHER("Other app") }

object Senders {
    private val channels = mapOf(
        "com.google.android.apps.messaging" to Channel.SMS,
        "com.samsung.android.messaging" to Channel.SMS,
        "com.google.android.gm" to Channel.EMAIL,
        "com.samsung.android.email.provider" to Channel.EMAIL,
        "com.microsoft.office.outlook" to Channel.EMAIL,
        "com.google.android.apps.nbu.paisa.user" to Channel.UPI,
        "com.phonepe.app" to Channel.UPI,
        "net.one97.paytm" to Channel.UPI,
        "in.org.npci.upiapp" to Channel.UPI,
        "com.dreamplug.androidapp" to Channel.UPI,
        // Samsung Wallet, which includes Samsung Pay.
        "com.samsung.android.spay" to Channel.UPI,
        "com.kotak.bank.mobile" to Channel.BANK,
        "com.hdfcbank.android.now" to Channel.BANK,
        "com.iob.iobconnect" to Channel.BANK,
    )

    val suggestedApps: Set<String> get() = channels.keys

    fun channel(packageName: String) = channels[packageName] ?: Channel.OTHER

    /** Apps that carry private messages need each sender approved. Payment and bank apps do not. */
    fun needsSenderApproval(packageName: String) = channel(packageName) !in setOf(Channel.UPI, Channel.BANK)

    // Indian bank SMS headers look like "VM-HDFCBK-S". The first two letters change with the
    // network carrying the message, so only the middle part identifies the bank.
    private val smsHeader = Regex("""^[A-Z]{2}-([A-Z0-9]{3,9})(?:-[A-Z])?$""")
    private val bankWords = Regex("""bank|card|alert|upi|payment|wallet|paytm|phonepe""", RegexOption.IGNORE_CASE)

    fun key(sender: String): String {
        val s = sender.trim()
        return (smsHeader.find(s.uppercase())?.groupValues?.get(1) ?: s).lowercase()
    }

    /**
     * Only business-looking names are kept on disk while waiting for approval.
     * Anything else could be a private contact and stays in memory.
     */
    fun looksLikeBusiness(sender: String) =
        smsHeader.matches(sender.trim().uppercase()) || bankWords.containsMatchIn(sender)
}
