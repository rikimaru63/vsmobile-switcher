package jp.local.vsmobileswitcher.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
private data class EncryptedCredentialPayload(
    val commonPassword: String = "",
    val profilePasswords: Map<String, String> = emptyMap(),
)

/**
 * Stores Bandai Namco ID passwords encrypted locally with Android Keystore (AES-256-GCM).
 * Passwords are NEVER exported to plain JSON backups.
 */
class SecureCredentialStore(context: Context) {
    private val appContext = context.applicationContext
    private val dataFile = File(appContext.filesDir, "vsm_credentials_v1.enc")
    private val tempFile = File(appContext.filesDir, "vsm_credentials_v1.enc.tmp")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private var cachedPayload: EncryptedCredentialPayload = loadPayload()

    fun getCommonPassword(): String = cachedPayload.commonPassword

    fun hasCommonPassword(): Boolean = cachedPayload.commonPassword.isNotEmpty()

    fun setCommonPassword(password: String) {
        cachedPayload = cachedPayload.copy(commonPassword = password)
        savePayload(cachedPayload)
    }

    fun getProfilePassword(profileId: String): String =
        cachedPayload.profilePasswords[profileId].orEmpty()

    fun hasProfilePassword(profileId: String): Boolean =
        !cachedPayload.profilePasswords[profileId].isNullOrEmpty()

    fun resolveEffectivePassword(profileId: String): String {
        val specific = cachedPayload.profilePasswords[profileId]
        return if (!specific.isNullOrEmpty()) specific else cachedPayload.commonPassword
    }

    fun setProfilePassword(profileId: String, password: String) {
        val next = cachedPayload.profilePasswords.toMutableMap()
        if (password.isEmpty()) {
            next.remove(profileId)
        } else {
            next[profileId] = password
        }
        cachedPayload = cachedPayload.copy(profilePasswords = next)
        savePayload(cachedPayload)
    }

    fun removeProfilePassword(profileId: String) {
        if (!cachedPayload.profilePasswords.containsKey(profileId)) return
        val next = cachedPayload.profilePasswords.toMutableMap()
        next.remove(profileId)
        cachedPayload = cachedPayload.copy(profilePasswords = next)
        savePayload(cachedPayload)
    }

    private fun loadPayload(): EncryptedCredentialPayload {
        if (!dataFile.exists()) return EncryptedCredentialPayload()
        return runCatching {
            val raw = dataFile.readBytes()
            if (raw.size <= IV_LENGTH_BYTES) return EncryptedCredentialPayload()
            val iv = raw.copyOfRange(0, IV_LENGTH_BYTES)
            val cipherBytes = raw.copyOfRange(IV_LENGTH_BYTES, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(cipherBytes).toString(Charsets.UTF_8)
            json.decodeFromString<EncryptedCredentialPayload>(plain)
        }.getOrElse {
            EncryptedCredentialPayload()
        }
    }

    private fun savePayload(payload: EncryptedCredentialPayload) {
        runCatching {
            val plainBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainBytes)

            val out = ByteArrayOutputStream(iv.size + encrypted.size)
            out.write(iv)
            out.write(encrypted)
            val bytes = out.toByteArray()

            tempFile.writeBytes(bytes)
            if (dataFile.exists()) {
                dataFile.delete()
            }
            if (!tempFile.renameTo(dataFile)) {
                dataFile.writeBytes(bytes)
                tempFile.delete()
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "vsm_switcher_cred_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }
}
