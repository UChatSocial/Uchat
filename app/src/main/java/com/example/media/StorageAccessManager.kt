package com.example.media

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Play-policy-compliant Storage Access manager backed by Android's Storage Access Framework
 * (OpenDocumentTree + persistent URI permissions via DocumentsContract).
 * Lets users explicitly grant a device folder for saving received PDFs, images, audio
 * (MP3/FLAC/WAV), ZIP, PPT, and DOC files without requesting restricted broad storage permissions.
 */
object StorageAccessManager {
    private const val PREFS_NAME = "uchat_storage_access_prefs"
    private const val KEY_TREE_URI = "granted_tree_uri"
    private const val KEY_PROMPTED = "storage_prompted_v1"

    private val _grantedTreeUri = MutableStateFlow<Uri?>(null)
    val grantedTreeUri: StateFlow<Uri?> = _grantedTreeUri.asStateFlow()

    private val _folderLabel = MutableStateFlow<String?>(null)
    val folderLabel: StateFlow<String?> = _folderLabel.asStateFlow()

    fun initialize(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedStr = prefs.getString(KEY_TREE_URI, null)
        if (!savedStr.isNullOrBlank()) {
            val uri = runCatching { Uri.parse(savedStr) }.getOrNull()
            val stillPersisted = uri != null && appCtx.contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == uri && perm.isReadPermission && perm.isWritePermission
            }
            if (stillPersisted && uri != null) {
                _grantedTreeUri.value = uri
                _folderLabel.value = readableFolderName(uri)
            } else {
                prefs.edit().remove(KEY_TREE_URI).apply()
                _grantedTreeUri.value = null
                _folderLabel.value = null
            }
        }
    }

    fun hasPromptedOnce(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PROMPTED, false)
    }

    fun markPromptHandled(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PROMPTED, true).apply()
    }

    fun saveGrantedTreeUri(context: Context, uri: Uri): Boolean {
        val appCtx = context.applicationContext
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            appCtx.contentResolver.takePersistableUriPermission(uri, flags)
        }
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_TREE_URI, uri.toString())
            .putBoolean(KEY_PROMPTED, true)
            .apply()
        _grantedTreeUri.value = uri
        _folderLabel.value = readableFolderName(uri)
        return true
    }

    fun clearGrantedFolder(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_TREE_URI).apply()
        _grantedTreeUri.value = null
        _folderLabel.value = null
    }

    /**
     * Copies a local UChat media/document file into the user's granted device folder
     * using Android's standard DocumentsContract SAF API.
     */
    suspend fun exportLocalFileToGrantedFolder(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val treeUri = _grantedTreeUri.value
            ?: return@withContext Result.failure(IllegalStateException("No storage folder selected yet."))
        if (!sourceFile.exists() || sourceFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("File is not downloaded locally yet."))
        }
        try {
            val resolver = context.applicationContext.contentResolver
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val safeName = AttachmentPolicy.ensureFileExtension(
                displayName.replace(Regex("[/\\\\:*?\"<>|]"), "_").take(120).ifBlank { sourceFile.name },
                mimeType
            )
            val createdUri = DocumentsContract.createDocument(resolver, parentDocUri, mimeType, safeName)
                ?: return@withContext Result.failure(IllegalStateException("Could not create file in granted folder."))
            resolver.openOutputStream(createdUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to write to granted folder."))
            Result.success(safeName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun readableFolderName(uri: Uri): String {
        val decoded = runCatching { DocumentsContract.getTreeDocumentId(uri) }
            .getOrElse { Uri.decode(uri.lastPathSegment ?: uri.toString()) }
        val clean = decoded.substringAfterLast(':').ifBlank { "Device Storage" }
        return clean.trimStart('/')
    }
}
