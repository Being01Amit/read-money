package readmoney.capturetest

import java.time.Instant

object Export {
    fun csv(alerts: List<Alert>): String = buildString {
        appendLine("posted_at,received_at,app,channel,outcome,amount,direction,has_reference,caught_up,sender,masked_text")
        for (a in alerts) {
            appendLine(
                listOf(
                    Instant.ofEpochMilli(a.postedAt).toString(), Instant.ofEpochMilli(a.receivedAt).toString(), a.packageName, a.channel.label,
                    a.outcome.name, a.amountPaise?.let { "%d.%02d".format(it / 100, it % 100) }.orEmpty(), a.direction?.name.orEmpty(),
                    (a.reference != null).toString(), a.caughtUp.toString(), Masker.mask(a.sender), Masker.mask(a.text.orEmpty()),
                ).joinToString(",", transform = ::cell),
            )
        }
    }

    // A leading = + - or @ would run as a formula in a spreadsheet.
    private fun cell(value: String): String {
        val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
}
