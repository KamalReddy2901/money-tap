package app.moneytap.core.export

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional passphrase protection for backup files: PBKDF2-HMAC-SHA256 -> AES-256-GCM.
 * The envelope is a single text line so it survives being shared through any app:
 *   MTB1:<iterations>:<salt b64>:<iv b64>:<ciphertext+tag b64>
 * A wrong passphrase or a modified file fails authentication; nothing is silently corrupted.
 */
object BackupCrypto {
    private const val MAGIC = "MTB1"
    const val DEFAULT_ITERATIONS = 210_000

    class WrongPassphraseOrCorrupt : Exception("Wrong passphrase, or the backup file is damaged")

    fun isEncrypted(text: String): Boolean = text.startsWith("$MAGIC:")

    fun encrypt(plain: String, passphrase: CharArray, iterations: Int = DEFAULT_ITERATIONS): String {
        require(passphrase.size >= 8) { "Use a passphrase of at least 8 characters" }
        val rnd = SecureRandom()
        val salt = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(12).also(rnd::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(passphrase, salt, iterations), GCMParameterSpec(128, iv))
        cipher.updateAAD(MAGIC.toByteArray())
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val b = Base64.getEncoder()
        return listOf(MAGIC, iterations.toString(), b.encodeToString(salt), b.encodeToString(iv), b.encodeToString(ct)).joinToString(":")
    }

    fun decrypt(envelope: String, passphrase: CharArray): String {
        val parts = envelope.trim().split(':')
        if (parts.size != 5 || parts[0] != MAGIC) throw WrongPassphraseOrCorrupt()
        try {
            val d = Base64.getDecoder()
            val iterations = parts[1].toInt()
            require(iterations in 10_000..10_000_000)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(passphrase, d.decode(parts[2]), iterations), GCMParameterSpec(128, d.decode(parts[3])))
            cipher.updateAAD(MAGIC.toByteArray())
            return String(cipher.doFinal(d.decode(parts[4])), Charsets.UTF_8)
        } catch (e: Exception) {
            throw WrongPassphraseOrCorrupt()
        }
    }

    private fun key(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, iterations, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
