package com.example.data.backup

import android.content.Context
import com.example.data.cache.LocalChatCache
import com.example.data.local.ConversationEntity
import com.example.data.local.LocalMediaEntity
import com.example.data.local.MessageEntity
import com.example.data.local.UChatDatabase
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
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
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
    val mediaCount: Int
)

data class RestorePackageSummary(
    val conversationCount: Int,
    val messageCount: Int,
    val mediaCount: Int
)

/**
 * Creates and restores AES-256-GCM encrypted `.uchatbak` archives containing Room chat history,
 * local media metadata, and optional downloaded media files under `filesDir/uchat_media/<uid>/`.
 * Uses 1 MB chunked GCM framing so even large media backups stream cleanly in constant memory.
 */
object UChatBackupArchive {
    private val FILE_MAGIC = byteArrayOf('U'.code.toByte(), 'C'.code.toByte(), 'B'.code.toByte(), '2'.code.toByte())
    private const val CHUNK_SIZE_BYTES = 512 * 1024
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val KEY_SALT_PREFIX = "uchat-gdrive-backup-v2:"

    private fun safeUid(userId: String): String =
        userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "user" }

    private fun deriveKey(userId: String): SecretKey {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(
            userId.toCharArray(),
            (KEY_SALT_PREFIX + userId).toByteArray(Charsets.UTF_8),
            60_000,
            256
        )
        val raw = factory.generateSecret(spec).encoded
        return SecretKeySpec(raw, "AES")
    }

    suspend fun buildEncryptedBackup(
        context: Context,
        userId: String,
        includeMedia: Boolean,
        outputEncryptedFile: File
    ): Result<BackupPackageSummary> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempZip = File(appCtx.cacheDir, "uchat_backup_stage_${System.currentTimeMillis()}.zip")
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
                    put("version", 2)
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

                // 5. Chat preferences & app settings from LocalChatCache if present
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

            encryptStreamedFile(tempZip, outputEncryptedFile, deriveKey(userId))
            BackupPackageSummary(
                archiveFile = outputEncryptedFile,
                sizeBytes = outputEncryptedFile.length(),
                conversationCount = conversations.size,
                messageCount = allMessages.size,
                mediaCount = packedMediaCount
            )
        }.also {
            runCatching { tempZip.delete() }
        }
    }

    suspend fun restoreEncryptedBackup(
        context: Context,
        userId: String,
        encryptedFile: File
    ): Result<RestorePackageSummary> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempZip = File(appCtx.cacheDir, "uchat_restore_stage_${System.currentTimeMillis()}.zip")
        runCatching {
            decryptStreamedFile(encryptedFile, tempZip, deriveKey(userId))

            val db = UChatDatabase.getInstance(appCtx)
            val mediaRoot = File(File(appCtx.filesDir, "uchat_media"), safeUid(userId)).apply {
                mkdirs()
            }
            val canonicalMediaRoot = mediaRoot.canonicalFile

            var conversationsJson: String? = null
            var messagesJson: String? = null
            var mediaIndexJson: String? = null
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

            RestorePackageSummary(
                conversationCount = conversations.size,
                messageCount = messages.size,
                mediaCount = restoredMediaFiles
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

    private fun encryptStreamedFile(inputFile: File, outputFile: File, key: SecretKey) {
        val random = SecureRandom()
        outputFile.parentFile?.mkdirs()
        DataOutputStream(BufferedOutputStream(FileOutputStream(outputFile))).use { out ->
            out.write(FILE_MAGIC)
            FileInputStream(inputFile).use { input ->
                val buffer = ByteArray(CHUNK_SIZE_BYTES)
                var chunkIndex = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    val iv = ByteArray(GCM_IV_LEN).also { random.nextBytes(it) }
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.updateAAD(intToBytes(chunkIndex))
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

    private fun decryptStreamedFile(inputFile: File, outputFile: File, key: SecretKey) {
        outputFile.parentFile?.mkdirs()
        DataInputStream(BufferedInputStream(FileInputStream(inputFile))).use { input ->
            val magic = ByteArray(4)
            input.readFully(magic)
            if (!magic.contentEquals(FILE_MAGIC)) {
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
