package me.amitportfolio.readmoney.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the random key that opens the database. Only its encrypted form is written to the phone,
 * and the key that encrypts it never leaves Android Keystore.
 */
class Vault(context: Context, private val alias: String = "database") {
    private val file = File(context.noBackupFilesDir, "$alias.key")

    /** Reads the key, or makes one the first time. The caller should clear the array after use. */
    fun databaseKey(databaseExists: Boolean): ByteArray = synchronized(lock) {
        if (file.exists()) return open(AtomicFile(file).readFully())
        // A new key can never open old data, so say so instead of starting an empty database over it.
        if (databaseExists) throw KeyLostException()
        ByteArray(KEY_BYTES).also { key ->
            SecureRandom().nextBytes(key)
            val sealed = seal(key)
            val target = AtomicFile(file)
            val out = target.startWrite()
            out.write(sealed)
            target.finishWrite(out)
        }
    }

    fun destroy() = synchronized(lock) {
        file.delete()
        keystore().deleteEntry(alias)
    }

    private fun seal(key: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, wrappingKey()) }
        return cipher.iv + cipher.doFinal(key)
    }

    private fun open(sealed: ByteArray): ByteArray {
        val wrapping = keystore().getKey(alias, null) as? SecretKey ?: throw KeyLostException()
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, wrapping, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        return try {
            cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
        } catch (_: AEADBadTagException) {
            // The saved key belongs to another Keystore key, so it can never be opened again.
            throw KeyLostException()
        }
    }

    private fun wrappingKey(): SecretKey {
        (keystore().getKey(alias, null) as? SecretKey)?.let { return it }
        // No fingerprint or unlocked screen is asked for: alerts also arrive while the phone is locked.
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply { init(spec) }.generateKey()
    }

    private fun keystore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val CIPHER = "AES/GCM/NoPadding"
        const val KEY_BYTES = 32
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        val lock = Any()
    }
}

/** The payments on this phone cannot be opened. A backup still can, because it uses your password instead. */
class KeyLostException : Exception("The key for the saved payments is missing")
