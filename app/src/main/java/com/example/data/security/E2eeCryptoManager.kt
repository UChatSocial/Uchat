package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val E2EE_TAG = "E2eeCrypto"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val MASTER_KEY_ALIAS = "uchat_e2ee_master_wrap_v1"
private const val PREFS_NAME = "uchat_e2ee_keys_v1"
private const val TEXT_PREFIX = "e2ee:v1:"
private const val GCM_IV_LEN = 12
private const val GCM_TAG_BITS = 128

/**
 * Hardware-backed End-to-End Encryption (E2EE) manager for UChat direct chats.
 *
 * Protocol:
 *  - Per-user ECDH P-256 (secp256r1) identity keypair generated on-device.
 *  - Private key (PKCS#8) is wrapped with an Android Keystore AES-256-GCM master key before storage.
 *  - Per-conversation 256-bit AES key derived via ECDH shared secret + HKDF-SHA256 bound to conversationId.
 *  - Text messages use versioned envelope: "e2ee:v1:<iv_b64>:<ct_b64>"
 *  - Media blobs (full-quality images, voice, documents) use binary header: MAGIC(12) || IV(12) || AES-GCM ciphertext.
 *  - Legacy unencrypted messages & files remain 100% readable for backward compatibility.
 */
object E2eeCryptoManager {
    private val MAGIC_HEADER = byteArrayOf(
        'U'.code.toByte(), 'C'.code.toByte(), 'E'.code.toByte(), '2'.code.toByte(),
        'E'.code.toByte(), 'E'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte(),
        0, 0, 0, 1
    )

    private val secureRandom = SecureRandom()
    private val derivedKeyCache = ConcurrentHashMap<String, SecretKey>()
    private val privateKeyCache = ConcurrentHashMap<String, PrivateKey>()
    private val publicKeyB64Cache = ConcurrentHashMap<String, String>()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun requirePrefs(): android.content.SharedPreferences? {
        val ctx = appContext ?: return null
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun getOrCreateMasterKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey) ?: run {
                val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    MASTER_KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                gen.init(spec)
                gen.generateKey()
            }
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "AndroidKeyStore master key unavailable: ${e.message}")
            null
        }
    }

    private fun wrapPrivateKey(rawPkcs8: ByteArray): String? {
        val master = getOrCreateMasterKey() ?: return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, master)
            val iv = cipher.iv
            val ct = cipher.doFinal(rawPkcs8)
            "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ct, Base64.NO_WRAP)}"
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "Failed wrapping E2EE private key: ${e.message}")
            null
        }
    }

    private fun unwrapPrivateKey(wrapped: String): ByteArray? {
        val parts = wrapped.split(':')
        if (parts.size != 2) return null
        val master = getOrCreateMasterKey() ?: return null
        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, master, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ct)
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "Failed unwrapping E2EE private key: ${e.message}")
            null
        }
    }

    @Synchronized
    fun getOrCreatePublicKeyBase64(userId: String): String? {
        if (userId.isBlank()) return null
        publicKeyB64Cache[userId]?.let { return it }
        val prefs = requirePrefs() ?: return null
        val savedPub = prefs.getString("pub_$userId", null)
        val savedPrivWrapped = prefs.getString("priv_$userId", null)
        if (!savedPub.isNullOrBlank() && !savedPrivWrapped.isNullOrBlank()) {
            val unwrapped = unwrapPrivateKey(savedPrivWrapped)
            if (unwrapped != null) {
                val priv = runCatching {
                    KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(unwrapped))
                }.getOrNull()
                if (priv != null) {
                    privateKeyCache[userId] = priv
                    publicKeyB64Cache[userId] = savedPub
                    return savedPub
                }
            }
        }

        // Generate a fresh ECDH P-256 keypair for this user on-device
        return try {
            val kpg = KeyPairGenerator.getInstance("EC")
            kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
            val kp = kpg.generateKeyPair()
            val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
            val wrappedPriv = wrapPrivateKey(kp.private.encoded) ?: return null
            prefs.edit()
                .putString("pub_$userId", pubB64)
                .putString("priv_$userId", wrappedPriv)
                .apply()
            privateKeyCache[userId] = kp.private
            publicKeyB64Cache[userId] = pubB64
            pubB64
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "Failed generating E2EE keypair: ${e.message}")
            null
        }
    }

    private fun getPrivateKey(userId: String): PrivateKey? {
        privateKeyCache[userId]?.let { return it }
        getOrCreatePublicKeyBase64(userId)
        return privateKeyCache[userId]
    }

    /**
     * Derives the shared AES-256 conversation key for a 1:1 direct chat using ECDH + HKDF-SHA256.
     */
    fun deriveConversationKey(
        myUid: String,
        conversationId: String,
        peerPublicKeyBase64: String?
    ): SecretKey? {
        if (myUid.isBlank() || conversationId.isBlank() || peerPublicKeyBase64.isNullOrBlank()) return null
        val cacheKey = "$myUid|$conversationId|${peerPublicKeyBase64.hashCode()}"
        derivedKeyCache[cacheKey]?.let { return it }

        val myPriv = getPrivateKey(myUid) ?: return null
        return try {
            val peerPubBytes = Base64.decode(peerPublicKeyBase64.trim(), Base64.DEFAULT)
            val peerPub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(peerPubBytes))
            val ka = KeyAgreement.getInstance("ECDH")
            ka.init(myPriv)
            ka.doPhase(peerPub, true)
            val sharedSecret = ka.generateSecret()

            val derived = hkdfSha256(
                ikm = sharedSecret,
                salt = "uchat-e2ee-salt-v1".toByteArray(Charsets.UTF_8),
                info = "uchat-e2ee-v1:$conversationId".toByteArray(Charsets.UTF_8),
                length = 32
            )
            val secretKey = SecretKeySpec(derived, "AES")
            derivedKeyCache[cacheKey] = secretKey
            secretKey
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "ECDH key derivation failed: ${e.message}")
            null
        }
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val macExtract = Mac.getInstance("HmacSHA256")
        macExtract.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = macExtract.doFinal(ikm)

        val macExpand = Mac.getInstance("HmacSHA256")
        macExpand.init(SecretKeySpec(prk, "HmacSHA256"))
        val result = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            macExpand.reset()
            macExpand.update(t)
            macExpand.update(info)
            macExpand.update(counter.toByte())
            t = macExpand.doFinal()
            val copyLen = minOf(t.size, length - offset)
            System.arraycopy(t, 0, result, offset, copyLen)
            offset += copyLen
            counter++
        }
        return result
    }

    fun isEncryptedText(value: String?): Boolean =
        !value.isNullOrBlank() && value.startsWith(TEXT_PREFIX)

    fun encryptText(plaintext: String, key: SecretKey): String {
        if (plaintext.isEmpty()) return plaintext
        val iv = ByteArray(GCM_IV_LEN).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return "$TEXT_PREFIX${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ct, Base64.NO_WRAP)}"
    }

    fun decryptText(payload: String, key: SecretKey): String? {
        if (!isEncryptedText(payload)) return payload
        val body = payload.removePrefix(TEXT_PREFIX)
        val sep = body.indexOf(':')
        if (sep <= 0 || sep >= body.lastIndex) return null
        return try {
            val iv = Base64.decode(body.substring(0, sep), Base64.NO_WRAP)
            val ct = Base64.decode(body.substring(sep + 1), Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "Text decryption failed: ${e.message}")
            null
        }
    }

    fun isEncryptedBytes(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.size <= MAGIC_HEADER.size + GCM_IV_LEN + 16) return false
        for (i in MAGIC_HEADER.indices) {
            if (bytes[i] != MAGIC_HEADER[i]) return false
        }
        return true
    }

    fun encryptBytes(plainBytes: ByteArray, key: SecretKey): ByteArray {
        val iv = ByteArray(GCM_IV_LEN).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(MAGIC_HEADER.size + iv.size + ct.size)
            .put(MAGIC_HEADER)
            .put(iv)
            .put(ct)
            .array()
    }

    fun decryptBytes(cipherBytes: ByteArray, key: SecretKey): ByteArray? {
        if (!isEncryptedBytes(cipherBytes)) return cipherBytes
        return try {
            val ivOffset = MAGIC_HEADER.size
            val ctOffset = ivOffset + GCM_IV_LEN
            val iv = cipherBytes.copyOfRange(ivOffset, ctOffset)
            val ct = cipherBytes.copyOfRange(ctOffset, cipherBytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ct)
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "Media decryption failed: ${e.message}")
            null
        }
    }

    data class SecurityFingerprint(
        val isActive: Boolean,
        val safetyNumberGroups: List<String>,
        val hexFingerprint: String,
        val gridBytes: ByteArray,
        val algorithmLabel: String,
        val statusNote: String
    ) {
        val formattedSafetyNumber: String
            get() = safetyNumberGroups.chunked(3).joinToString("\n") { it.joinToString("  ") }
    }

    /**
     * Computes a deterministic End-to-End Encryption verification fingerprint shared identically
     * by both participants from their ECDH P-256 public keys + derived conversation key.
     */
    fun computeSecurityFingerprint(
        myUid: String,
        peerUid: String,
        conversationId: String,
        peerPublicKeyBase64: String?
    ): SecurityFingerprint {
        val myPub = getOrCreatePublicKeyBase64(myUid)
        if (myPub.isNullOrBlank() || peerPublicKeyBase64.isNullOrBlank() || peerUid.isBlank()) {
            return SecurityFingerprint(
                isActive = false,
                safetyNumberGroups = emptyList(),
                hexFingerprint = "",
                gridBytes = ByteArray(32),
                algorithmLabel = "ECDH P-256 + AES-256-GCM",
                statusNote = "Waiting for both accounts to finish E2EE key exchange on an updated device."
            )
        }
        return try {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            // Sort (uid, pubKey) deterministically so both sender and receiver get the exact same key visualization
            val ordered = listOf(myUid to myPub.trim(), peerUid to peerPublicKeyBase64.trim()).sortedBy { it.first }
            md.update("uchat-e2ee-verify-v1|".toByteArray(Charsets.UTF_8))
            md.update(conversationId.toByteArray(Charsets.UTF_8))
            ordered.forEach { (uid, pub) ->
                md.update("|".toByteArray(Charsets.UTF_8))
                md.update(uid.toByteArray(Charsets.UTF_8))
                md.update(":".toByteArray(Charsets.UTF_8))
                md.update(pub.toByteArray(Charsets.UTF_8))
            }
            val sharedSecret = deriveConversationKey(myUid, conversationId, peerPublicKeyBase64)?.encoded
            if (sharedSecret != null) {
                md.update("|secret:".toByteArray(Charsets.UTF_8))
                md.update(sharedSecret)
            }
            val digest = md.digest() // 32 bytes
            val digest2 = java.security.MessageDigest.getInstance("SHA-256").digest(digest + "v2".toByteArray(Charsets.UTF_8))
            val combined = digest + digest2 // 64 bytes

            // Build 12 groups of 5 decimal digits (60-digit safety number)
            val groups = (0 until 12).map { idx ->
                val o = idx * 4
                val v = ((combined[o].toInt() and 0xFF).toLong() shl 24) or
                    ((combined[o + 1].toInt() and 0xFF).toLong() shl 16) or
                    ((combined[o + 2].toInt() and 0xFF).toLong() shl 8) or
                    (combined[o + 3].toInt() and 0xFF).toLong()
                String.format(java.util.Locale.US, "%05d", v % 100_000L)
            }
            val hex = digest.joinToString("") { "%02X".format(it) }
                .chunked(4)
                .joinToString(" ")

            SecurityFingerprint(
                isActive = sharedSecret != null,
                safetyNumberGroups = groups,
                hexFingerprint = hex,
                gridBytes = digest,
                algorithmLabel = "ECDH P-256 + HKDF-SHA256 + AES-256-GCM",
                statusNote = "Messages, photos, voice notes, and files in this chat are end-to-end encrypted. Compare this image and code with your contact to verify."
            )
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "Failed computing security fingerprint: ${e.message}")
            SecurityFingerprint(
                isActive = false,
                safetyNumberGroups = emptyList(),
                hexFingerprint = "",
                gridBytes = ByteArray(32),
                algorithmLabel = "ECDH P-256 + AES-256-GCM",
                statusNote = "Unable to compute encryption fingerprint on this device."
            )
        }
    }

    fun clearUserKeys(userId: String) {
        if (userId.isBlank()) return
        privateKeyCache.remove(userId)
        publicKeyB64Cache.remove(userId)
        derivedKeyCache.keys.removeIf { it.startsWith("$userId|") }
        requirePrefs()?.edit()
            ?.remove("pub_$userId")
            ?.remove("priv_$userId")
            ?.apply()
    }
}
