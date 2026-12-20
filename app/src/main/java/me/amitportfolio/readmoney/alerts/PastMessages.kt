package me.amitportfolio.readmoney.alerts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony.Sms
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.Senders
import me.amitportfolio.readmoney.data.Incoming

/** Reads bank texts that are already on the phone, only with your permission: to find earlier payments, and to check for missed ones. */
class PastMessages(private val context: Context) : BankTexts {
    override val isAllowed: Boolean get() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /** Messages since [since] from [senders], in the form [Senders.key] gives. The text of every other message is left unread. */
    override suspend fun read(since: Long, senders: Set<String>): List<Incoming> = withContext(Dispatchers.IO) {
        class Header(val id: Long, val sender: String, val at: Long)

        val resolver = context.contentResolver
        val headers = buildList {
            resolver.query(Sms.Inbox.CONTENT_URI, arrayOf(Sms._ID, Sms.ADDRESS, Sms.DATE), "${Sms.DATE} >= ?", arrayOf(since.toString()), null)?.use { c ->
                while (c.moveToNext()) {
                    val sender = c.getString(1) ?: continue
                    if (Senders.key(sender) in senders) add(Header(c.getLong(0), sender, c.getLong(2)))
                }
            }
        }.associateBy { it.id }
        headers.keys.chunked(200).flatMap { ids ->
            buildList {
                resolver.query(Sms.Inbox.CONTENT_URI, arrayOf(Sms._ID, Sms.BODY), "${Sms._ID} IN (${ids.joinToString(",")})", null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val header = headers[c.getLong(0)] ?: continue
                        add(Incoming(Channel.SMS, null, header.sender, c.getString(1) ?: continue, null, header.at, header.at, inboxId = header.id))
                    }
                }
            }
        }
    }
}
