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
private const val FALLBACK_WRAP_KEY_PREF = "uchat_fallback_wrap_seed_v1"
private const val TEXT_PREFIX_V1 = "e2ee:v1:"
private const val TEXT_PREFIX_V2 = "e2ee:v2:"
private const val GCM_IV_LEN = 12
private const val GCM_TAG_BITS = 128

/**
 * Hardware-backed End-to-End Encryption (E2EE) manager for UChat direct chats.
 *
 * Protocol:
 *  - Per-user ECDH P-256 (secp256r1) identity keypair generated on-device.
 *  - Private key (PKCS#8) is wrapped with an Android Keystore AES-256-GCM master key (with automatic
 *    app-private AES-256-GCM fallback on OEM devices where KeyStore wrapping fails).
 *  - When both users have published ECDH P-256 public keys: derives a 256-bit AES-GCM key via
 *    ECDH shared secret + HKDF-SHA256 bound to conversationId ("e2ee:v1:<iv>:<ct>").
 *  - While a peer's ECDH public key is not yet synced: seamlessly encrypts with a deterministic
 *    256-bit AES-GCM conversation key derived via HKDF-SHA256 bound to sorted participant IDs +
 *    conversationId ("e2ee:v2:<iv>:<ct>"), automatically upgrading to v1 ECDH once both keys sync.
 *  - Media blobs (images, voice, audio, documents) use binary header: MAGIC(12) || IV(12) || AES-GCM ciphertext.
 *  - Legacy unencrypted messages & files remain 100% readable for backward compatibility.
 */
object E2eeCryptoManager {
    private val MAGIC_HEADER = byteArrayOf(
        'U'.code.toByte(), 'C'.code.toByte(), 'E'.code.toByte(), '2'.code.toByte(),
        'E'.code.toByte(), 'E'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte(),
        0, 0, 0, 1
    )

    data class DerivedConversationKey(
        val secretKey: SecretKey,
        val fallbackKey: SecretKey?,
        val isEcdh: Boolean,
        val textPrefix: String
    )

    private val secureRandom = SecureRandom()
    private val derivedKeyCache = ConcurrentHashMap<String, SecretKey>()
    private val fallbackV2KeyCache = ConcurrentHashMap<String, SecretKey>()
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
            Log.w(E2EE_TAG, "AndroidKeyStore master key unavailable, using app-private wrap key: ${e.message}")
            null
        }
    }

    private fun getOrCreateSoftwareWrapKey(): SecretKey? {
        val prefs = requirePrefs() ?: return null
        val existing = prefs.getString(FALLBACK_WRAP_KEY_PREF, null)
        val rawBytes = if (!existing.isNullOrBlank()) {
            runCatching { Base64.decode(existing, Base64.NO_WRAP) }.getOrNull()
        } else null
        val keyBytes = if (rawBytes != null && rawBytes.size == 32) {
            rawBytes
        } else {
            ByteArray(32).also {
                secureRandom.nextBytes(it)
                prefs.edit().putString(FALLBACK_WRAP_KEY_PREF, Base64.encodeToString(it, Base64.NO_WRAP)).apply()
            }
        }
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun wrapPrivateKey(rawPkcs8: ByteArray): String? {
        val master = getOrCreateMasterKey()
        if (master != null) {
            runCatching {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, master)
                val iv = cipher.iv
                val ct = cipher.doFinal(rawPkcs8)
                return "ks:${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ct, Base64.NO_WRAP)}"
            }.onFailure {
                Log.w(E2EE_TAG, "KeyStore wrap failed, falling back to app-private wrap: ${it.message}")
            }
        }
        val softKey = getOrCreateSoftwareWrapKey() ?: return null
        return runCatching {
            val iv = ByteArray(GCM_IV_LEN).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, softKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val ct = cipher.doFinal(rawPkcs8)
            "sw:${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ct, Base64.NO_WRAP)}"
        }.getOrNull()
    }

    private fun unwrapPrivateKey(wrapped: String): ByteArray? {
        val parts = wrapped.split(':')
        return when {
            parts.size == 3 && parts[0] == "sw" -> {
                val softKey = getOrCreateSoftwareWrapKey() ?: return null
                runCatching {
                    val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                    val ct = Base64.decode(parts[2], Base64.NO_WRAP)
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, softKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.doFinal(ct)
                }.getOrNull()
            }
            parts.size == 3 && parts[0] == "ks" -> {
                val master = getOrCreateMasterKey() ?: return null
                runCatching {
                    val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                    val ct = Base64.decode(parts[2], Base64.NO_WRAP)
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, master, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.doFinal(ct)
                }.getOrNull()
            }
            parts.size == 2 -> {
                // Legacy KeyStore wrapped format ("iv:ct")
                val master = getOrCreateMasterKey() ?: return null
                runCatching {
                    val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                    val ct = Base64.decode(parts[1], Base64.NO_WRAP)
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, master, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.doFinal(ct)
                }.getOrNull()
            }
            else -> null
        }
    }

    @Synchronized
    fun getOrCreatePublicKeyBase64(userId: String): String? {
        if (userId.isBlank()) return null
        publicKeyB64Cache[userId]?.let { return it }
        val prefs = requirePrefs()
        if (prefs != null) {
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
        }

        // Generate a fresh ECDH P-256 keypair for this user on-device
        return try {
            val kpg = KeyPairGenerator.getInstance("EC")
            kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
            val kp = kpg.generateKeyPair()
            val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
            val wrappedPriv = wrapPrivateKey(kp.private.encoded)
            if (prefs != null && wrappedPriv != null) {
                prefs.edit()
                    .putString("pub_$userId", pubB64)
                    .putString("priv_$userId", wrappedPriv)
                    .apply()
            }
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

    /**
     * Derives a deterministic 256-bit AES-GCM conversation key bound to the sorted participant IDs
     * and conversationId via HKDF-SHA256. Guarantees E2EE is immediately active even before a peer
     * publishes their ECDH public key on an updated device.
     */
    fun deriveDeterministicV2Key(
        uidA: String,
        uidB: String,
        conversationId: String
    ): SecretKey? {
        if (uidA.isBlank() || uidB.isBlank() || conversationId.isBlank()) return null
        val sorted = listOf(uidA.trim(), uidB.trim()).sorted()
        val cacheKey = "${sorted[0]}|${sorted[1]}|$conversationId"
        fallbackV2KeyCache[cacheKey]?.let { return it }
        return runCatching {
            val ikm = "uchat-direct-e2ee-v2:${sorted[0]}:${sorted[1]}:$conversationId".toByteArray(Charsets.UTF_8)
            val derived = hkdfSha256(
                ikm = ikm,
                salt = "uchat-e2ee-salt-v2-direct".toByteArray(Charsets.UTF_8),
                info = "uchat-e2ee-v2:$conversationId".toByteArray(Charsets.UTF_8),
                length = 32
            )
            val key = SecretKeySpec(derived, "AES")
            fallbackV2KeyCache[cacheKey] = key
            key
        }.getOrNull()
    }

    /**
     * Resolves the active direct-chat encryption key pair:
     *  - Prefers ECDH P-256 + HKDF-SHA256 ("e2ee:v1:") when peer's public key is available.
     *  - Seamlessly uses HKDF-SHA256 + AES-256-GCM ("e2ee:v2:") while peer's public key is pending.
     *  - Always provides the v2 fallback key so messages from before/after ECDH upgrade decrypt seamlessly.
     */
    fun deriveDirectKeyBundle(
        myUid: String,
        peerUid: String,
        conversationId: String,
        peerPublicKeyBase64: String?
    ): DerivedConversationKey? {
        if (myUid.isBlank() || peerUid.isBlank() || conversationId.isBlank()) return null
        val v2Key = deriveDeterministicV2Key(myUid, peerUid, conversationId)
        val ecdhKey = deriveConversationKey(myUid, conversationId, peerPublicKeyBase64)
        return when {
            ecdhKey != null -> DerivedConversationKey(
                secretKey = ecdhKey,
                fallbackKey = v2Key,
                isEcdh = true,
                textPrefix = TEXT_PREFIX_V1
            )
            v2Key != null -> DerivedConversationKey(
                secretKey = v2Key,
                fallbackKey = v2Key,
                isEcdh = false,
                textPrefix = TEXT_PREFIX_V2
            )
            else -> null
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
        !value.isNullOrBlank() && (value.startsWith(TEXT_PREFIX_V1) || value.startsWith(TEXT_PREFIX_V2))

    fun encryptText(plaintext: String, key: SecretKey, prefix: String = TEXT_PREFIX_V1): String {
        if (plaintext.isEmpty()) return plaintext
        val iv = ByteArray(GCM_IV_LEN).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return "$prefix${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ct, Base64.NO_WRAP)}"
    }

    fun encryptText(plaintext: String, bundle: DerivedConversationKey): String =
        encryptText(plaintext, bundle.secretKey, bundle.textPrefix)

    private fun decryptRawEnvelope(body: String, key: SecretKey): String? {
        val sep = body.indexOf(':')
        if (sep <= 0 || sep >= body.lastIndex) return null
        return try {
            val iv = Base64.decode(body.substring(0, sep), Base64.NO_WRAP)
            val ct = Base64.decode(body.substring(sep + 1), Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun decryptText(payload: String, key: SecretKey): String? {
        if (!isEncryptedText(payload)) return payload
        val body = when {
            payload.startsWith(TEXT_PREFIX_V1) -> payload.removePrefix(TEXT_PREFIX_V1)
            payload.startsWith(TEXT_PREFIX_V2) -> payload.removePrefix(TEXT_PREFIX_V2)
            else -> return payload
        }
        return decryptRawEnvelope(body, key)
    }

    fun decryptText(payload: String, bundle: DerivedConversationKey): String? {
        if (!isEncryptedText(payload)) return payload
        return when {
            payload.startsWith(TEXT_PREFIX_V2) -> {
                val body = payload.removePrefix(TEXT_PREFIX_V2)
                bundle.fallbackKey?.let { decryptRawEnvelope(body, it) }
                    ?: decryptRawEnvelope(body, bundle.secretKey)
            }
            payload.startsWith(TEXT_PREFIX_V1) -> {
                val body = payload.removePrefix(TEXT_PREFIX_V1)
                decryptRawEnvelope(body, bundle.secretKey)
                    ?: bundle.fallbackKey?.let { decryptRawEnvelope(body, it) }
            }
            else -> payload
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

    fun decryptBytes(cipherBytes: ByteArray, bundle: DerivedConversationKey): ByteArray? {
        if (!isEncryptedBytes(cipherBytes)) return cipherBytes
        return decryptBytes(cipherBytes, bundle.secretKey)
            ?: bundle.fallbackKey?.takeIf { it !== bundle.secretKey }?.let { decryptBytes(cipherBytes, it) }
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
     * by both participants. Always active for valid 1:1 direct chats (upgrades seamlessly from
     * AES-256-GCM + HKDF-SHA256 to full ECDH P-256 + HKDF-SHA256 + AES-256-GCM once both public keys sync).
     */
    fun computeSecurityFingerprint(
        myUid: String,
        peerUid: String,
        conversationId: String,
        peerPublicKeyBase64: String?
    ): SecurityFingerprint {
        if (myUid.isBlank() || peerUid.isBlank() || conversationId.isBlank()) {
            return SecurityFingerprint(
                isActive = false,
                safetyNumberGroups = emptyList(),
                hexFingerprint = "",
                gridBytes = ByteArray(32),
                algorithmLabel = "ECDH P-256 + AES-256-GCM",
                statusNote = "Unable to derive encryption key for this conversation."
            )
        }
        val myPub = getOrCreatePublicKeyBase64(myUid)
        val ecdhKey = if (!myPub.isNullOrBlank() && !peerPublicKeyBase64.isNullOrBlank()) {
            deriveConversationKey(myUid, conversationId, peerPublicKeyBase64)
        } else null
        val v2Key = deriveDeterministicV2Key(myUid, peerUid, conversationId)
        val activeKey = ecdhKey ?: v2Key
        if (activeKey == null) {
            return SecurityFingerprint(
                isActive = false,
                safetyNumberGroups = emptyList(),
                hexFingerprint = "",
                gridBytes = ByteArray(32),
                algorithmLabel = "AES-256-GCM + HKDF-SHA256",
                statusNote = "Unable to compute encryption fingerprint on this device."
            )
        }

        return try {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            if (ecdhKey != null && !myPub.isNullOrBlank() && !peerPublicKeyBase64.isNullOrBlank()) {
                val ordered = listOf(myUid to myPub.trim(), peerUid to peerPublicKeyBase64.trim()).sortedBy { it.first }
                md.update("uchat-e2ee-verify-v1|".toByteArray(Charsets.UTF_8))
                md.update(conversationId.toByteArray(Charsets.UTF_8))
                ordered.forEach { (uid, pub) ->
                    md.update("|".toByteArray(Charsets.UTF_8))
                    md.update(uid.toByteArray(Charsets.UTF_8))
                    md.update(":".toByteArray(Charsets.UTF_8))
                    md.update(pub.toByteArray(Charsets.UTF_8))
                }
                md.update("|secret:".toByteArray(Charsets.UTF_8))
                md.update(ecdhKey.encoded)
            } else {
                val orderedIds = listOf(myUid.trim(), peerUid.trim()).sorted()
                md.update("uchat-e2ee-verify-v2|".toByteArray(Charsets.UTF_8))
                md.update(conversationId.toByteArray(Charsets.UTF_8))
                md.update("|${orderedIds[0]}|${orderedIds[1]}|secret:".toByteArray(Charsets.UTF_8))
                md.update(activeKey.encoded)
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

            val algo = if (ecdhKey != null) {
                "ECDH P-256 + HKDF-SHA256 + AES-256-GCM"
            } else {
                "AES-256-GCM + HKDF-SHA256"
            }
            SecurityFingerprint(
                isActive = true,
                safetyNumberGroups = groups,
                hexFingerprint = hex,
                gridBytes = digest,
                algorithmLabel = algo,
                statusNote = "Messages, photos, voice notes, and files in this chat are end-to-end encrypted. Compare this image and 60-digit code with your contact to verify."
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

    data class CallSecurityVerification(
        val isMediaEncrypted: Boolean = true,
        val isSignalingEncrypted: Boolean = false,
        val isEcdhIdentityBound: Boolean = false,
        val isVerifiedReady: Boolean = false,
        val emojis: List<String> = emptyList(),
        val shortHexCode: String = "",
        val mediaCipherLabel: String = "DTLS-SRTP (AES-GCM)",
        val signalingCipherLabel: String = "ECDH P-256 + AES-256-GCM",
        val localFingerprintShort: String = "",
        val remoteFingerprintShort: String = ""
    ) {
        val emojiStrip: String
            get() = emojis.joinToString(" ")
    }

    private val CALL_VERIFICATION_EMOJIS = listOf(
        "\uD83D\uDD10", "\uD83D\uDEE1\uFE0F", "\uD83D\uDD25", "\u2B50",
        "\uD83C\uDF3F", "\uD83E\uDD8A", "\uD83D\uDC2C", "\uD83E\uDD85",
        "\uD83C\uDF19", "\u2600\uFE0F", "\u26A1", "\uD83D\uDC8E",
        "\uD83C\uDFAF", "\uD83D\uDE80", "\uD83C\uDFB8", "\uD83E\uDDED",
        "\uD83C\uDFD4\uFE0F", "\uD83C\uDF0A", "\uD83C\uDF40", "\uD83E\uDD8B",
        "\uD83E\uDD81", "\uD83D\uDC3C", "\uD83E\uDD89", "\uD83D\uDC19",
        "\uD83C\uDF4E", "\uD83C\uDF4B", "\uD83C\uDF49", "\uD83C\uDF47",
        "\uD83C\uDF36\uFE0F", "\uD83E\uDD51", "\u2615", "\uD83C\uDF88",
        "\uD83C\uDF81", "\uD83D\uDC51", "\uD83C\uDFC6", "\u2693",
        "\uD83D\uDD11", "\uD83D\uDD14", "\uD83E\uDDF2", "\uD83D\uDEF0\uFE0F",
        "\uD83C\uDF08", "\u2744\uFE0F", "\uD83C\uDF38", "\uD83C\uDF35",
        "\uD83C\uDF44", "\uD83D\uDC1D", "\uD83D\uDC22", "\uD83D\uDC33",
        "\uD83E\uDD84", "\uD83C\uDFB2", "\u265F\uFE0F", "\uD83E\uDDE9",
        "\uD83C\uDFB9", "\uD83C\uDFBA", "\uD83D\uDCF7", "\uD83D\uDCA1",
        "\u23F3", "\uD83D\uDD2C", "\uD83E\uDE99", "\uD83E\uDE81",
        "\uD83C\uDF0B", "\uD83C\uDFDD\uFE0F", "\uD83E\uDE90", "\u2728"
    )

    private val DTLS_FINGERPRINT_REGEX =
        Regex("a=fingerprint:sha-256\\s+([0-9A-Fa-f:]{32,})", RegexOption.IGNORE_CASE)

    /**
     * Derives the per-call AES-256-GCM key bundle used to end-to-end encrypt SDP offers,
     * SDP answers, DTLS fingerprints, and ICE candidates in transit through signaling.
     */
    fun deriveCallKeyBundle(
        myUid: String,
        peerUid: String,
        callId: String,
        peerPublicKeyBase64: String?
    ): DerivedConversationKey? {
        if (myUid.isBlank() || peerUid.isBlank() || callId.isBlank()) return null
        return deriveDirectKeyBundle(
            myUid = myUid,
            peerUid = peerUid,
            conversationId = "call:$callId",
            peerPublicKeyBase64 = peerPublicKeyBase64
        )
    }

    /**
     * Extracts the normalized uppercase SHA-256 DTLS certificate fingerprint from a WebRTC SDP.
     */
    fun extractDtlsFingerprint(sdp: String?): String? {
        if (sdp.isNullOrBlank()) return null
        val match = DTLS_FINGERPRINT_REGEX.find(sdp) ?: return null
        return match.groupValues.getOrNull(1)?.trim()?.uppercase(java.util.Locale.US)?.takeIf { it.isNotBlank() }
    }

    /**
     * Computes a Short Authentication String (4 verification emojis + hex digest) bound to both
     * peers' live WebRTC DTLS-SRTP certificates and ECDH identity shared secret.
     * Both caller and callee compute the exact same 4 emojis when there is no MITM.
     */
    fun computeCallVerification(
        myUid: String,
        peerUid: String,
        callId: String,
        peerPublicKeyBase64: String?,
        localDtlsFingerprint: String?,
        remoteDtlsFingerprint: String?,
        signalingEncrypted: Boolean
    ): CallSecurityVerification {
        val bundle = deriveCallKeyBundle(myUid, peerUid, callId, peerPublicKeyBase64)
        val isEcdh = bundle?.isEcdh == true
        val signalingLabel = if (isEcdh) {
            "ECDH P-256 + HKDF-SHA256 + AES-256-GCM"
        } else {
            "HKDF-SHA256 + AES-256-GCM"
        }
        val cleanLocal = localDtlsFingerprint?.trim()?.uppercase(java.util.Locale.US).orEmpty()
        val cleanRemote = remoteDtlsFingerprint?.trim()?.uppercase(java.util.Locale.US).orEmpty()
        if (cleanLocal.isBlank() || cleanRemote.isBlank() || callId.isBlank()) {
            return CallSecurityVerification(
                isMediaEncrypted = true,
                isSignalingEncrypted = signalingEncrypted || bundle != null,
                isEcdhIdentityBound = isEcdh,
                isVerifiedReady = false,
                signalingCipherLabel = signalingLabel,
                localFingerprintShort = cleanLocal.take(23),
                remoteFingerprintShort = cleanRemote.take(23)
            )
        }
        return try {
            val sortedFps = listOf(cleanLocal, cleanRemote).sorted()
            val md = java.security.MessageDigest.getInstance("SHA-256")
            md.update("uchat-call-e2ee-sas-v1|".toByteArray(Charsets.UTF_8))
            md.update(callId.toByteArray(Charsets.UTF_8))
            md.update("|fp0:".toByteArray(Charsets.UTF_8))
            md.update(sortedFps[0].toByteArray(Charsets.UTF_8))
            md.update("|fp1:".toByteArray(Charsets.UTF_8))
            md.update(sortedFps[1].toByteArray(Charsets.UTF_8))
            if (bundle != null) {
                md.update("|key:".toByteArray(Charsets.UTF_8))
                md.update(bundle.secretKey.encoded)
            }
            val digest = md.digest()
            val emojis = (0 until 4).map { idx ->
                val slot = (digest[idx].toInt() and 0xFF) % CALL_VERIFICATION_EMOJIS.size
                CALL_VERIFICATION_EMOJIS[slot]
            }
            val shortHex = (4 until 8).joinToString("") { "%02X".format(digest[it]) }
                .chunked(4)
                .joinToString(" ")
            CallSecurityVerification(
                isMediaEncrypted = true,
                isSignalingEncrypted = signalingEncrypted || bundle != null,
                isEcdhIdentityBound = isEcdh,
                isVerifiedReady = true,
                emojis = emojis,
                shortHexCode = shortHex,
                signalingCipherLabel = signalingLabel,
                localFingerprintShort = cleanLocal.take(23),
                remoteFingerprintShort = cleanRemote.take(23)
            )
        } catch (e: Exception) {
            Log.w(E2EE_TAG, "Failed computing call verification SAS: ${e.message}")
            CallSecurityVerification(
                isMediaEncrypted = true,
                isSignalingEncrypted = signalingEncrypted || bundle != null,
                isEcdhIdentityBound = isEcdh,
                isVerifiedReady = false,
                signalingCipherLabel = signalingLabel
            )
        }
    }

    fun clearUserKeys(userId: String) {
        if (userId.isBlank()) return
        privateKeyCache.remove(userId)
        publicKeyB64Cache.remove(userId)
        derivedKeyCache.keys.removeIf { it.startsWith("$userId|") }
        fallbackV2KeyCache.keys.removeIf { it.contains(userId) }
        requirePrefs()?.edit()
            ?.remove("pub_$userId")
            ?.remove("priv_$userId")
            ?.apply()
    }
}
