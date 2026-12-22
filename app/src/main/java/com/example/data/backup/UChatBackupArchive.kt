package com.example.data.backup

import android.content.Context
import com.example.data.cache.LocalChatCache
import com.example.data.local.ConversationEntity
import com.example.data.local.LocalMediaEntity
import com.example.data.local.MessageEntity
import com.example.data.local.UChatDatabase
import com.example.data.model.ChatPref
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.SecureRandom
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupPackageSummary(
    val archiveFile: File,
    val sizeBytes: Long,
    val conversationCount: Int,
    val messageCount: Int,
    val mediaCount: Int,
    val isE2eeEncrypted: Boolean = false
)

data class RestorePackageSummary(
    val conversationCount: Int,
    val messageCount: Int,
    val mediaCount: Int,
    val chatPrefCount: Int = 0,
    val isE2eeEncrypted: Boolean = false
)

data class BackupFileHeader(
    val formatVersion: Int,
    val isE2eeEncrypted: Boolean,
    val flags: Byte,
    val salt: ByteArray?
)

class BackupKeyRequiredException(
    message: String = "This backup is end-to-end encrypted. Enter your backup password or 64-digit encryption key to restore."
) : Exception(message)

class InvalidBackupKeyException(
    message: String = "Incorrect backup password or 64-digit encryption key. Please try again."
) : Exception(message)

/**
 * Creates and restores AES-256-GCM encrypted `.uchatbak` archives containing Room chat history,
 * local media metadata, optional downloaded media files under `filesDir/uchat_media/<uid>/`,
 * and chat preferences (pinned, archived, muted, hidden, unreadCount).
 *
 * Format UCB3 (WhatsApp-style):
 *   Header: "UCB3" (4B) | flags (1B) | salt (32 random bytes)
 *     - flags = 0x00: standard account-keyed Google Drive backup (random salt + PBKDF2-120k)
 *     - flags = 0x01: zero-knowledge E2EE backup using user password or 64-digit hex recovery key
 *   Chunks: [encryptedLen: Int] [iv: 12B] [AES-256-GCM ciphertext + 128-bit tag] ... [0: Int]
 *   AAD per chunk: magic(4) || flags(1) || salt(32) || chunkIndex(4)
 *
 * Also decrypts legacy UCB2 archives seamlessly for backward compatibility.
 */
object UChatBackupArchive {
    private val MAGIC_V2 = byteArrayOf('U'.code.toByte(), 'C'.code.toByte(), 'B'.code.toByte(), '2'.code.toByte())
    private val MAGIC_V3 = byteArrayOf('U'.code.toByte(), 'C'.code.toByte(), 'B'.code.toByte(), '3'.code.toByte())

    private const val FLAG_STANDARD: Byte = 0x00
    private const val FLAG_E2EE_SECRET: Byte = 0x01
    private const val V3_SALT_LEN = 32
    private const val V3_PBKDF2_ITERATIONS = 120_000

    private const val CHUNK_SIZE_BYTES = 512 * 1024
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val LEGACY_V2_SALT_PREFIX = "uchat-gdrive-backup-v2:"

    private fun safeUid(userId: String): String =
        userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "user" }

    /**
     * Generates a cryptographically secure 64-digit hex recovery key formatted in 16 blocks of 4.
     */
    fun generate64DigitRecoveryKey(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02X".format(Locale.US, it) }
        return hex.chunked(4).joinToString(" ")
    }

    /**
     * Returns true if the input represents a 64-digit hexadecimal recovery key
     * (ignoring whitespace and hyphens).
     */
    fun is64DigitHexKey(raw: String): Boolean {
        val compact = raw.replace(Regex("[\\s-]"), "")
        return compact.length == 64 && compact.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    /**
     * Normalizes 64-digit hex recovery keys (uppercase, no spaces/dashes) while preserving
     * user-chosen passphrases verbatim.
     */
    fun normalizeBackupSecret(raw: String): String {
        val compact = raw.replace(Regex("[\\s-]"), "")
        return if (compact.length == 64 && compact.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            compact.uppercase(Locale.US)
        } else {
            raw
        }
    }

    private fun deriveV3Key(secretOrUid: String, salt: ByteArray): SecretKey {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(
            secretOrUid.toCharArray(),
            salt,
            V3_PBKDF2_ITERATIONS,
            256
        )
        return try {
            val raw = factory.generateSecret(spec).encoded
            SecretKeySpec(raw, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun deriveLegacyV2Key(userId: String): SecretKey {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(
            userId.toCharArray(),
            (LEGACY_V2_SALT_PREFIX + userId).toByteArray(Charsets.UTF_8),
            60_000,
            256
        )
        return try {
            val raw = factory.generateSecret(spec).encoded
            SecretKeySpec(raw, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    /**
     * Reads only the header of a `.uchatbak` file to detect format version and E2EE lock state
     * without downloading extra data or touching Room.
     */
    fun peekBackupHeader(file: File): BackupFileHeader? {
        if (!file.exists() || file.length() < 4L) return null
        return runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                val magic = ByteArray(4)
                input.readFully(magic)
                when {
                    magic.contentEquals(MAGIC_V3) -> {
                        val flags = input.readByte()
                        val salt = ByteArray(V3_SALT_LEN)
                        input.readFully(salt)
                        BackupFileHeader(
                            formatVersion = 3,
                            isE2eeEncrypted = (flags.toInt() and FLAG_E2EE_SECRET.toInt()) != 0,
                            flags = flags,
                            salt = salt
                        )
                    }
                    magic.contentEquals(MAGIC_V2) -> {
                        BackupFileHeader(
                            formatVersion = 2,
                            isE2eeEncrypted = false,
                            flags = 0,
                            salt = null
                        )
                    }
                    else -> null
                }
            }
        }.getOrNull()
    }

    suspend fun buildEncryptedBackup(
        context: Context,
        userId: String,
        includeMedia: Boolean,
        outputEncryptedFile: File,
        encryptionSecret: String? = null
    ): Result<BackupPackageSummary> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempZip = File(appCtx.cacheDir, "uchat_backup_stage_${System.currentTimeMillis()}.zip")
        val normalizedSecret = encryptionSecret?.takeIf { it.isNotBlank() }?.let(::normalizeBackupSecret)
        val useE2ee = !normalizedSecret.isNullOrBlank()

        runCatching {
            val db = UChatDatabase.getInstance(appCtx)
            db.checkpointWal()

            val conversations = db.conversationDao().getConversationsSync(userId)
            val allMessages = mutableListOf<MessageEntity>()
            for (conv in conversations) {
                allMessages += db.messageDao().getMessagesForConversationSync(userId, conv.id)
            }
            val mediaEntries = db.localMediaDao().getAllMediaSync(userId)
            val mediaRoot = File(File(appCtx.filesDir, "uchat_media"), safeUid(userId))

            var packedMediaCount = 0
            tempZip.parentFile?.mkdirs()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZip))).use { zip ->
                zip.setLevel(Deflater.DEFAULT_COMPRESSION)

                // 1. Metadata manifest
                val metaJson = JSONObject().apply {
                    put("version", 3)
                    put("e2ee", useE2ee)
                    put("ownerUid", userId)
                    put("createdAtMs", System.currentTimeMillis())
                    put("includeMedia", includeMedia)
                    put("conversationCount", conversations.size)
                    put("messageCount", allMessages.size)
                }
                writeZipStringEntry(zip, "manifest.json", metaJson.toString())

                // 2. Conversations JSON
                val convArray = JSONArray().apply {
                    conversations.forEach { put(encodeConversation(it)) }
                }
                writeZipStringEntry(zip, "conversations.json", convArray.toString())

                // 3. Messages JSON
                val msgArray = JSONArray().apply {
                    allMessages.forEach { put(encodeMessage(it)) }
                }
                writeZipStringEntry(zip, "messages.json", msgArray.toString())

                // 4. Local Media index + optional physical files
                val packedPaths = HashSet<String>()
                val mediaMetaArray = JSONArray()
                for (entry in mediaEntries) {
                    val file = File(entry.localPath)
                    var relativePath: String? = null
                    if (includeMedia && file.exists() && file.isFile && file.length() > 0L) {
                        val rel = runCatching {
                            file.canonicalFile.relativeTo(mediaRoot.canonicalFile).invariantSeparatorsPath
                        }.getOrNull()?.takeIf { !it.startsWith("..") }
                            ?: "${entry.category}/${file.name}"
                        relativePath = rel
                        if (packedPaths.add(rel)) {
                            writeZipFileEntry(zip, "media/$rel", file)
                            packedMediaCount++
                        }
                    }
                    mediaMetaArray.put(encodeMedia(entry, relativePath))
                }
                writeZipStringEntry(zip, "media_index.json", mediaMetaArray.toString())

                // 5. Chat preferences (pinned, archived, muted, hidden, unreadCount)
                val cache = LocalChatCache(appCtx)
                cache.getChatPrefs(userId)?.let { prefsMap ->
                    val arr = JSONArray()
                    prefsMap.values.forEach { pref ->
                        arr.put(
                            JSONObject().apply {
                                put("id", pref.id)
                                put("conversationId", pref.conversationId)
                                put("pinned", pref.pinned)
                                put("archived", pref.archived)
                                put("muted", pref.muted)
                                put("hidden", pref.hidden)
                                put("unreadCount", pref.unreadCount)
                            }
                        )
                    }
                    writeZipStringEntry(zip, "chat_prefs.json", arr.toString())
                }
            }

            val salt = ByteArray(V3_SALT_LEN).also { SecureRandom().nextBytes(it) }
            val flags = if (useE2ee) FLAG_E2EE_SECRET else FLAG_STANDARD
            val keyInput = if (useE2ee) normalizedSecret!! else userId
            val secretKey = deriveV3Key(keyInput, salt)
            encryptStreamedFileV3(tempZip, outputEncryptedFile, secretKey, flags, salt)

            BackupPackageSummary(
                archiveFile = outputEncryptedFile,
                sizeBytes = outputEncryptedFile.length(),
                conversationCount = conversations.size,
                messageCount = allMessages.size,
                mediaCount = packedMediaCount,
                isE2eeEncrypted = useE2ee
            )
        }.also {
            runCatching { tempZip.delete() }
        }
    }

    suspend fun restoreEncryptedBackup(
        context: Context,
        userId: String,
        encryptedFile: File,
        encryptionSecret: String? = null
    ): Result<RestorePackageSummary> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempZip = File(appCtx.cacheDir, "uchat_restore_stage_${System.currentTimeMillis()}.zip")
        runCatching {
            val header = peekBackupHeader(encryptedFile)
                ?: throw IllegalStateException("Unsupported or corrupted UChat backup file.")

            when (header.formatVersion) {
                3 -> {
                    val salt = header.salt
                        ?: throw IllegalStateException("Corrupted backup header.")
                    if (header.isE2eeEncrypted) {
                        val cleaned = encryptionSecret?.takeIf { it.isNotBlank() }?.let(::normalizeBackupSecret)
                            ?: throw BackupKeyRequiredException()
                        val key = deriveV3Key(cleaned, salt)
                        try {
                            decryptStreamedFileV3(encryptedFile, tempZip, key, header.flags, salt)
                        } catch (_: AEADBadTagException) {
                            throw InvalidBackupKeyException()
                        }
                    } else {
                        val key = deriveV3Key(userId, salt)
                        try {
                            decryptStreamedFileV3(encryptedFile, tempZip, key, header.flags, salt)
                        } catch (_: AEADBadTagException) {
                            throw IllegalStateException("Unable to decrypt this backup for your account.")
                        }
                    }
                }
                2 -> {
                    try {
                        decryptStreamedFileLegacyV2(encryptedFile, tempZip, deriveLegacyV2Key(userId))
                    } catch (_: AEADBadTagException) {
                        throw IllegalStateException("Unable to decrypt this legacy backup for your account.")
                    }
                }
                else -> throw IllegalStateException("Unsupported UChat backup version.")
            }

            // Stage everything in memory before writing to Room so partial/corrupt files never damage local state.
            val db = UChatDatabase.getInstance(appCtx)
            val mediaRoot = File(File(appCtx.filesDir, "uchat_media"), safeUid(userId)).apply {
                mkdirs()
            }
            val canonicalMediaRoot = mediaRoot.canonicalFile

            var conversationsJson: String? = null
            var messagesJson: String? = null
            var mediaIndexJson: String? = null
            var chatPrefsJson: String? = null
            var manifestOwner: String? = null
            var restoredMediaFiles = 0

            ZipInputStream(BufferedInputStream(FileInputStream(tempZip))).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }
                    val name = entry.name
                    when {
                        name == "manifest.json" -> {
                            val txt = zis.readBytes().toString(Charsets.UTF_8)
                            manifestOwner = JSONObject(txt).optString("ownerUid", "")
                        }
                        name == "conversations.json" -> {
                            conversationsJson = zis.readBytes().toString(Charsets.UTF_8)
                        }
                        name == "messages.json" -> {
                            messagesJson = zis.readBytes().toString(Charsets.UTF_8)
                        }
                        name == "media_index.json" -> {
                            mediaIndexJson = zis.readBytes().toString(Charsets.UTF_8)
                        }
                        name == "chat_prefs.json" -> {
                            chatPrefsJson = zis.readBytes().toString(Charsets.UTF_8)
                        }
                        name.startsWith("media/") -> {
                            val rel = name.removePrefix("media/")
                            if (rel.isNotBlank()) {
                                val target = File(canonicalMediaRoot, rel).canonicalFile
                                // Strictly guard against Zip Slip path traversal
                                if (target.path.startsWith(canonicalMediaRoot.path + File.separator)) {
                                    target.parentFile?.mkdirs()
                                    FileOutputStream(target).use { out ->
                                        zis.copyTo(out, bufferSize = 32 * 1024)
                                    }
                                    restoredMediaFiles++
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }

            if (!manifestOwner.isNullOrBlank() && manifestOwner != userId) {
                throw IllegalStateException("This backup belongs to a different UChat account.")
            }

            val conversations = mutableListOf<ConversationEntity>()
            conversationsJson?.let { raw ->
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    conversations += decodeConversation(arr.getJSONObject(i), userId)
                }
            }

            val restoredPathByMsgId = HashMap<String, String>()
            val mediaEntities = mutableListOf<LocalMediaEntity>()
            mediaIndexJson?.let { raw ->
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val rel = obj.optString("relPath", "").takeIf { it.isNotBlank() }
                    val localFile = rel?.let { r ->
                        val candidate = File(canonicalMediaRoot, r).canonicalFile
                        if (candidate.path.startsWith(canonicalMediaRoot.path + File.separator) && candidate.exists()) {
                            candidate
                        } else {
                            null
                        }
                    }
                    val entity = decodeMedia(obj, userId, localFile?.absolutePath ?: "")
                    if (localFile != null) {
                        mediaEntities += entity
                        restoredPathByMsgId[entity.messageId] = localFile.absolutePath
                    }
                }
            }

            val messages = mutableListOf<MessageEntity>()
            messagesJson?.let { raw ->
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val decoded = decodeMessage(arr.getJSONObject(i), userId)
                    val restoredLocal = restoredPathByMsgId[decoded.id]
                    messages += if (restoredLocal != null) {
                        decoded.copy(localMediaPath = restoredLocal, mediaClearedLocally = false)
                    } else {
                        decoded
                    }
                }
            }

            val restoredPrefs = LinkedHashMap<String, ChatPref>()
            chatPrefsJson?.let { raw ->
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val convId = o.optString("conversationId", "")
                    if (convId.isNotBlank()) {
                        restoredPrefs[convId] = ChatPref(
                            id = o.optString("id", convId),
                            conversationId = convId,
                            pinned = o.optBoolean("pinned", false),
                            archived = o.optBoolean("archived", false),
                            muted = o.optBoolean("muted", false),
                            hidden = o.optBoolean("hidden", false),
                            unreadCount = o.optLong("unreadCount", 0L).coerceAtLeast(0L)
                        )
                    }
                }
            }

            if (conversations.isNotEmpty()) {
                db.conversationDao().upsertAll(conversations)
            }
            if (messages.isNotEmpty()) {
                messages.chunked(200).forEach { chunk ->
                    db.messageDao().upsertAll(chunk)
                }
            }
            mediaEntities.forEach { entity ->
                db.localMediaDao().upsert(entity)
            }
            if (restoredPrefs.isNotEmpty()) {
                val cache = LocalChatCache(appCtx)
                val merged = LinkedHashMap<String, ChatPref>()
                cache.getChatPrefs(userId)?.let { merged.putAll(it) }
                merged.putAll(restoredPrefs)
                cache.putChatPrefs(userId, merged)
            }

            RestorePackageSummary(
                conversationCount = conversations.size,
                messageCount = messages.size,
                mediaCount = restoredMediaFiles,
                chatPrefCount = restoredPrefs.size,
                isE2eeEncrypted = header.isE2eeEncrypted
            )
        }.also {
            runCatching { tempZip.delete() }
        }
    }

    private fun writeZipStringEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun writeZipFileEntry(zip: ZipOutputStream, name: String, file: File) {
        zip.putNextEntry(ZipEntry(name))
        FileInputStream(file).use { input ->
            input.copyTo(zip, bufferSize = 32 * 1024)
        }
        zip.closeEntry()
    }

    private fun buildV3ChunkAad(flags: Byte, salt: ByteArray, chunkIndex: Int): ByteArray {
        val aad = ByteArray(MAGIC_V3.size + 1 + salt.size + 4)
        System.arraycopy(MAGIC_V3, 0, aad, 0, MAGIC_V3.size)
        aad[MAGIC_V3.size] = flags
        System.arraycopy(salt, 0, aad, MAGIC_V3.size + 1, salt.size)
        val idxBytes = intToBytes(chunkIndex)
        System.arraycopy(idxBytes, 0, aad, MAGIC_V3.size + 1 + salt.size, 4)
        return aad
    }

    private fun encryptStreamedFileV3(
        inputFile: File,
        outputFile: File,
        key: SecretKey,
        flags: Byte,
        salt: ByteArray
    ) {
        val random = SecureRandom()
        outputFile.parentFile?.mkdirs()
        DataOutputStream(BufferedOutputStream(FileOutputStream(outputFile))).use { out ->
            out.write(MAGIC_V3)
            out.writeByte(flags.toInt())
            out.write(salt)
            FileInputStream(inputFile).use { input ->
                val buffer = ByteArray(CHUNK_SIZE_BYTES)
                var chunkIndex = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    val iv = ByteArray(GCM_IV_LEN).also { random.nextBytes(it) }
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.updateAAD(buildV3ChunkAad(flags, salt, chunkIndex))
                    val encrypted = cipher.doFinal(buffer, 0, read)
                    out.writeInt(encrypted.size)
                    out.write(iv)
                    out.write(encrypted)
                    chunkIndex++
                }
                out.writeInt(0) // EOF marker
            }
        }
    }

    private fun decryptStreamedFileV3(
        inputFile: File,
        outputFile: File,
        key: SecretKey,
        expectedFlags: Byte,
        expectedSalt: ByteArray
    ) {
        outputFile.parentFile?.mkdirs()
        DataInputStream(BufferedInputStream(FileInputStream(inputFile))).use { input ->
            val magic = ByteArray(4)
            input.readFully(magic)
            if (!magic.contentEquals(MAGIC_V3)) {
                throw IllegalStateException("Unsupported or corrupted UChat backup file.")
            }
            val flags = input.readByte()
            val salt = ByteArray(V3_SALT_LEN)
            input.readFully(salt)
            if (flags != expectedFlags || !salt.contentEquals(expectedSalt)) {
                throw IllegalStateException("Backup header changed during decryption.")
            }
            BufferedOutputStream(FileOutputStream(outputFile)).use { out ->
                var chunkIndex = 0
                while (true) {
                    val encryptedLen = input.readInt()
                    if (encryptedLen == 0) break
                    if (encryptedLen < 0 || encryptedLen > CHUNK_SIZE_BYTES + 1024) {
                        throw IllegalStateException("Corrupted backup chunk.")
                    }
                    val iv = ByteArray(GCM_IV_LEN)
                    input.readFully(iv)
                    val encrypted = ByteArray(encryptedLen)
                    input.readFully(encrypted)

                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.updateAAD(buildV3ChunkAad(flags, salt, chunkIndex))
                    val plain = cipher.doFinal(encrypted)
                    out.write(plain)
                    chunkIndex++
                }
            }
        }
    }

    private fun decryptStreamedFileLegacyV2(inputFile: File, outputFile: File, key: SecretKey) {
        outputFile.parentFile?.mkdirs()
        DataInputStream(BufferedInputStream(FileInputStream(inputFile))).use { input ->
            val magic = ByteArray(4)
            input.readFully(magic)
            if (!magic.contentEquals(MAGIC_V2)) {
                throw IllegalStateException("Unsupported or corrupted UChat backup file.")
            }
            BufferedOutputStream(FileOutputStream(outputFile)).use { out ->
                var chunkIndex = 0
                while (true) {
                    val encryptedLen = input.readInt()
                    if (encryptedLen == 0) break
                    if (encryptedLen < 0 || encryptedLen > CHUNK_SIZE_BYTES + 1024) {
                        throw IllegalStateException("Corrupted backup chunk.")
                    }
                    val iv = ByteArray(GCM_IV_LEN)
                    input.readFully(iv)
                    val encrypted = ByteArray(encryptedLen)
                    input.readFully(encrypted)

                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.updateAAD(intToBytes(chunkIndex))
                    val plain = cipher.doFinal(encrypted)
                    out.write(plain)
                    chunkIndex++
                }
            }
        }
    }

    private fun intToBytes(value: Int): ByteArray = byteArrayOf(
        ((value ushr 24) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )

    private fun encodeConversation(c: ConversationEntity): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("kind", c.kind)
        put("memberUidsJson", c.memberUidsJson)
        put("adminUidsJson", c.adminUidsJson)
        put("title", c.title)
        put("description", c.description)
        put("avatarUrl", c.avatarUrl)
        put("memberNamesJson", c.memberNamesJson)
        put("memberUsernamesJson", c.memberUsernamesJson)
        put("lastMessageText", c.lastMessageText)
        put("lastMessageType", c.lastMessageType)
        put("lastMessageSenderId", c.lastMessageSenderId)
        put("lastMessageAtMs", c.lastMessageAtMs)
        put("createdBy", c.createdBy)
        put("createdAtMs", c.createdAtMs)
        put("updatedAtMs", c.updatedAtMs)
    }

    private fun decodeConversation(o: JSONObject, ownerUid: String): ConversationEntity = ConversationEntity(
        ownerUid = ownerUid,
        id = o.optString("id"),
        kind = o.optString("kind", "direct"),
        memberUidsJson = o.optString("memberUidsJson", "[]"),
        adminUidsJson = o.optString("adminUidsJson", "[]"),
        title = o.optString("title", ""),
        description = o.optString("description", ""),
        avatarUrl = o.optString("avatarUrl", "").ifBlank { null },
        memberNamesJson = o.optString("memberNamesJson", "{}"),
        memberUsernamesJson = o.optString("memberUsernamesJson", "{}"),
        lastMessageText = o.optString("lastMessageText", ""),
        lastMessageType = o.optString("lastMessageType", "text"),
        lastMessageSenderId = o.optString("lastMessageSenderId", ""),
        lastMessageAtMs = o.optLong("lastMessageAtMs", 0L),
        typingUid = null,
        typingAtMs = null,
        createdBy = o.optString("createdBy", ""),
        createdAtMs = o.optLong("createdAtMs", 0L),
        updatedAtMs = o.optLong("updatedAtMs", 0L)
    )

    private fun encodeMessage(m: MessageEntity): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("conversationId", m.conversationId)
        put("senderId", m.senderId)
        put("senderName", m.senderName)
        put("memberUidsJson", m.memberUidsJson)
        put("messageType", m.messageType)
        put("text", m.text)
        put("remoteMediaUrl", m.remoteMediaUrl)
        put("mediaName", m.mediaName)
        put("mediaMimeType", m.mediaMimeType)
        put("mediaSizeBytes", m.mediaSizeBytes)
        put("mediaDurationSec", m.mediaDurationSec)
        put("waveformJson", m.waveformJson)
        put("latitude", m.latitude)
        put("longitude", m.longitude)
        put("contactName", m.contactName)
        put("contactUsername", m.contactUsername)
        put("replyToId", m.replyToId)
        put("replyToText", m.replyToText)
        put("replyToSender", m.replyToSender)
        put("forwarded", m.forwarded)
        put("edited", m.edited)
        put("deleted", m.deleted)
        put("deliveredToJson", m.deliveredToJson)
        put("readByJson", m.readByJson)
        put("starredByJson", m.starredByJson)
        put("reactionsJson", m.reactionsJson)
        put("syncStatus", m.syncStatus)
        put("mediaClearedLocally", m.mediaClearedLocally)
        put("serverPruned", m.serverPruned)
        put("createdAtMs", m.createdAtMs)
        put("updatedAtMs", m.updatedAtMs)
        put("persistedAtMs", m.persistedAtMs)
    }

    private fun decodeMessage(o: JSONObject, ownerUid: String): MessageEntity = MessageEntity(
        ownerUid = ownerUid,
        id = o.optString("id"),
        conversationId = o.optString("conversationId"),
        senderId = o.optString("senderId"),
        senderName = o.optString("senderName"),
        memberUidsJson = o.optString("memberUidsJson", "[]"),
        messageType = o.optString("messageType", "text"),
        text = o.optString("text", ""),
        remoteMediaUrl = o.optString("remoteMediaUrl", "").ifBlank { null },
        localMediaPath = null,
        mediaName = o.optString("mediaName", "").ifBlank { null },
        mediaMimeType = o.optString("mediaMimeType", "").ifBlank { null },
        mediaSizeBytes = if (o.has("mediaSizeBytes") && !o.isNull("mediaSizeBytes")) o.optLong("mediaSizeBytes") else null,
        mediaDurationSec = if (o.has("mediaDurationSec") && !o.isNull("mediaDurationSec")) o.optLong("mediaDurationSec") else null,
        waveformJson = o.optString("waveformJson", "").ifBlank { null },
        latitude = if (o.has("latitude") && !o.isNull("latitude")) o.optDouble("latitude") else null,
        longitude = if (o.has("longitude") && !o.isNull("longitude")) o.optDouble("longitude") else null,
        contactName = o.optString("contactName", "").ifBlank { null },
        contactUsername = o.optString("contactUsername", "").ifBlank { null },
        replyToId = o.optString("replyToId", "").ifBlank { null },
        replyToText = o.optString("replyToText", "").ifBlank { null },
        replyToSender = o.optString("replyToSender", "").ifBlank { null },
        forwarded = o.optBoolean("forwarded", false),
        edited = o.optBoolean("edited", false),
        deleted = o.optBoolean("deleted", false),
        deliveredToJson = o.optString("deliveredToJson", "[]"),
        readByJson = o.optString("readByJson", "[]"),
        starredByJson = o.optString("starredByJson", "[]"),
        reactionsJson = o.optString("reactionsJson", "{}"),
        syncStatus = o.optString("syncStatus", "sent"),
        mediaClearedLocally = o.optBoolean("mediaClearedLocally", false),
        serverPruned = o.optBoolean("serverPruned", false),
        createdAtMs = o.optLong("createdAtMs", 0L),
        updatedAtMs = o.optLong("updatedAtMs", 0L),
        persistedAtMs = o.optLong("persistedAtMs", System.currentTimeMillis())
    )

    private fun encodeMedia(e: LocalMediaEntity, relPath: String?): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("messageId", e.messageId)
        put("conversationId", e.conversationId)
        put("category", e.category)
        put("remoteUrl", e.remoteUrl)
        put("contentHash", e.contentHash)
        put("fileName", e.fileName)
        put("mimeType", e.mimeType)
        put("sizeBytes", e.sizeBytes)
        put("downloadedAtMs", e.downloadedAtMs)
        put("status", e.status)
        if (!relPath.isNullOrBlank()) put("relPath", relPath)
    }

    private fun decodeMedia(o: JSONObject, ownerUid: String, localPath: String): LocalMediaEntity = LocalMediaEntity(
        id = o.optString("id"),
        ownerUid = ownerUid,
        messageId = o.optString("messageId"),
        conversationId = o.optString("conversationId"),
        category = o.optString("category", "documents"),
        remoteUrl = o.optString("remoteUrl", "").ifBlank { null },
        contentHash = o.optString("contentHash", ""),
        localPath = localPath,
        fileName = o.optString("fileName", "file.bin"),
        mimeType = o.optString("mimeType", "application/octet-stream"),
        sizeBytes = o.optLong("sizeBytes", 0L),
        downloadedAtMs = o.optLong("downloadedAtMs", System.currentTimeMillis()),
        status = "available"
    )
}
