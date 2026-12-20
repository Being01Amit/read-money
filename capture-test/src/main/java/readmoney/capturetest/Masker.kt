package readmoney.capturetest

/** Removes the obvious identifiers before samples leave the phone. Names still need a manual check. */
object Masker {
    private val link = Regex("""(?:https?://|www\.)\S+""", RegexOption.IGNORE_CASE)
    private val handle = Regex("""[\w.+-]+@[\w.-]+""")
    private val money = """(?:₹|\brs\.?|\binr\.?)\s*\d[\d,]*(?:\.\d{1,2})?"""
    // Amounts are left alone. Any other run of three or more digits is masked.
    private val moneyOrDigits = Regex("""($money)|\d{3,}""", RegexOption.IGNORE_CASE)

    fun mask(text: String): String = text
        .replace(link, "[link]")
        .replace(handle, "[id]")
        .replace(moneyOrDigits) { m -> if (m.groups[1] != null) m.value else "X".repeat(m.value.length) }
}
