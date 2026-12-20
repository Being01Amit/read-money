package me.amitportfolio.readmoney.core

import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The made-up ledger behind the design, with figures worked out by a separate script. */
object Ledger {
    private val file = File("../docs/design/sample-ledger.json")
    val json: JsonObject = Json.parseToJsonElement(file.readText()).jsonObject
    val today: LocalDate = LocalDate.parse(json.text("today"))

    val lines: List<PaymentLine> = json["payments"]!!.jsonArray.map { it.jsonObject }.map { p ->
        val date = LocalDate.parse(p.text("date"))
        PaymentLine(
            id = p.text("id")!!,
            type = PaymentType.valueOf(p.text("type")!!.uppercase()),
            amountMinor = paise(p["amountRupees"]!!.jsonPrimitive.double),
            occurredAt = LocalDateTime.parse("${date}T${p.text("time")}").atZone(ZoneId.of("Asia/Kolkata")).toInstant(),
            localDate = date,
            merchantId = p.text("merchant"), merchantName = p.text("merchant"),
            categoryId = p.text("category"), categoryName = p.text("category"), categoryIcon = null,
            accountId = p.text("account"), accountName = p.text("account"),
            counterAccountId = p.text("counterAccount"), counterAccountName = p.text("counterAccount"),
            paidWith = PaidWith.entries.find { it.label == p.text("paidWith") } ?: PaidWith.UNKNOWN,
            paymentMethod = PaymentMethod.valueOf(p.text("method")!!.uppercase().replace(' ', '_')),
            status = PaymentStatus.valueOf(p.text("status")!!.uppercase().replace("HELD", "HELD").replace(' ', '_')),
            note = p.text("note"),
        )
    }

    fun figures(period: String): JsonObject = json["figures"]!!.jsonObject[period]!!.jsonObject
    fun JsonObject.text(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull
    fun JsonObject.money(key: String): Long = paise(this[key]!!.jsonPrimitive.double)
    fun paise(rupees: Double): Long = Math.round(rupees * 100)
}
