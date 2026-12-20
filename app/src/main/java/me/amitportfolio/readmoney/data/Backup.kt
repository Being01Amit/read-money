package me.amitportfolio.readmoney.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Everything a backup holds. */
@Serializable
data class Snapshot(
    val version: Int = VERSION,
    val savedAt: Long,
    val weekStart: Int,
    val monthStart: Int,
    val accounts: List<Account>,
    val categories: List<Category>,
    val merchants: List<Merchant>,
    val aliases: List<MerchantAlias>,
    val payments: List<Payment>,
    /** Missing from backups made before alerts were read. The original text of an alert is never in a backup. */
    val alerts: List<CapturedAlert> = emptyList(),
    val apps: List<AlertApp> = emptyList(),
    val senders: List<AlertSender> = emptyList(),
) {
    companion object {
        const val VERSION = 1
    }
}

/** The password is wrong, or the file is damaged. Encryption cannot tell these two apart. */
class BackupNotReadable : Exception()

class BackupTooNew : Exception()

/**
 * The backup file: a short header, then the encrypted contents. The key is worked out slowly from the password, so
 * guessing is slow too. Changing a single byte anywhere in the file makes it unreadable.
 */
object Backup {
    private val magic = "READMONEY".toByteArray(Charsets.US_ASCII)
    private const val FORMAT: Byte = 1
    private const val ROUNDS = 600_000
    private const val MOST_ROUNDS = 5_000_000
    private const val SALT = 16
    private const val IV = 12
    private val headerSize = magic.size + 1 + Int.SIZE_BYTES + SALT + IV
    private val json = Json { ignoreUnknownKeys = true }

    fun seal(snapshot: Snapshot, password: CharArray, rounds: Int = ROUNDS): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT).also(random::nextBytes)
        val iv = ByteArray(IV).also(random::nextBytes)
        val header =
            ByteBuffer.allocate(headerSize).put(magic).put(FORMAT).putInt(rounds).put(salt).put(iv)
                .array()
        val packed = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use {
                it.write(
                    json.encodeToString(snapshot).toByteArray()
                )
            }
        }.toByteArray()
        return header + cipher(Cipher.ENCRYPT_MODE, password, salt, iv, rounds, header).doFinal(
            packed
        )
    }

    fun open(file: ByteArray, password: CharArray): Snapshot {
        if (file.size <= headerSize || !file.copyOf(magic.size)
                .contentEquals(magic)
        ) throw BackupNotReadable()
        val header = file.copyOf(headerSize)
        val fields = ByteBuffer.wrap(header, magic.size, headerSize - magic.size)
        if (fields.get() > FORMAT) throw BackupTooNew()
        val rounds = fields.int
        if (rounds !in 1..MOST_ROUNDS) throw BackupNotReadable()
        val salt = ByteArray(SALT).also(fields::get)
        val iv = ByteArray(IV).also(fields::get)
        val snapshot = try {
            val packed = cipher(Cipher.DECRYPT_MODE, password, salt, iv, rounds, header).doFinal(
                file,
                headerSize,
                file.size - headerSize
            )
            json.decodeFromString<Snapshot>(GZIPInputStream(ByteArrayInputStream(packed)).use { it.readBytes() }
                .toString(Charsets.UTF_8))
        } catch (_: GeneralSecurityException) {
            throw BackupNotReadable()
        } catch (_: IllegalArgumentException) {
            throw BackupNotReadable()
        }
        if (snapshot.version > Snapshot.VERSION) throw BackupTooNew()
        return snapshot
    }

    private fun cipher(
        mode: Int,
        password: CharArray,
        salt: ByteArray,
        iv: ByteArray,
        rounds: Int,
        header: ByteArray
    ): Cipher {
        val spec = PBEKeySpec(password, salt, rounds, 256)
        val key = SecretKeySpec(
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES"
        )
        spec.clearPassword()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, key, GCMParameterSpec(128, iv))
            updateAAD(header)
        }
    }
}
