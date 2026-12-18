package com.example.myteledisco

import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsProvider
import android.util.Log
import java.io.File

class TeleDiscoProvider : DocumentsProvider() {
    private val TAG = "TeleDiscoProvider"

    // Cache for chat data from TgClient (static, no context needed)
    private var chatCache: List<TgClient.TgFile> = emptyList()

    override fun onCreate(): Boolean {
        refreshCache()
        return true
    }

    private fun refreshCache() {
        try {
            // Use TgClient's static methods (don't need app context)
            chatCache = TgClient.getChatListStatic()
            Log.d(TAG, "Refreshed chat cache: ${chatCache.size} chats")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to refresh cache: ${e.message}")
            chatCache = emptyList()
        }
    }

    override fun queryRoots(projection: Array<out String>?): android.database.Cursor? {
        val cursor = MatrixCursor(arrayOf(
            "_id",
            "_display_name",
            "_data",
            "mime_type"
        ))
        val row = arrayOf<Any?>(
            "root",
            "TeleDisco",
            "",
            "application/vnd.telegram.root"
        )
        cursor.addRow(row)
        return cursor
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): android.database.Cursor? {
        if (parentDocumentId == "root") {
            return createChatCursor()
        }
        // Return files under a specific chat
        return createFileCursor(parentDocumentId)
    }

    private fun createChatCursor(): MatrixCursor {
        val cursor = MatrixCursor(arrayOf(
            "_id",
            "_display_name",
            "_data",
            "mime_type"
        ))

        for (f in chatCache) {
            val row = arrayOf<Any?>(
                "chat/${f.path}",
                f.name,
                "",
                "application/vnd.telegram.chat"
            )
            cursor.addRow(row)
        }
        return cursor
    }

    private fun createFileCursor(parentDocumentId: String): MatrixCursor {
        // parentDocumentId is "chat/$chatId", extract chat ID
        val chatId = parentDocumentId.substringAfter("chat/").toLongOrNull()
        val files = if (chatId != null && chatId > 0) {
            TgClient.getFileListForChatStatic(chatId)
        } else {
            emptyList()
        }

        val cursor = MatrixCursor(arrayOf(
            "_id",
            "_display_name",
            "_data",
            "mime_type"
        ))

        for (file in files) {
            val row = arrayOf<Any?>(
                file.path,
                file.name,
                "",
                "application/vnd.telegram.file"
            )
            cursor.addRow(row)
        }
        return cursor
    }

    override fun queryDocument(
        documentId: String,
        projection: Array<out String>?
    ): android.database.Cursor? {
        return null
    }

    override fun openDocument(
        documentId: String,
        mode: String?,
        signal: android.os.CancellationSignal?
    ): ParcelFileDescriptor? {
        // documentId format: "chat/$chatId" or "file/$fileId"
        if (documentId.startsWith("chat/")) {
            // Return a placeholder file for the chat
            val file = File("/storage/emulated/0/Download/telegram_chat")
            if (file.exists()) {
                return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            }
        } else if (documentId.startsWith("file/")) {
            // Return a file from the file ID
            val fileId = documentId.substringAfter("file/").toIntOrNull() ?: 0
            if (fileId > 0) {
                val file = File("/storage/emulated/0/Download/file_$fileId")
                if (file.exists()) {
                    return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                }
            }
        }
        return null
    }

    override fun getDocumentType(documentId: String): String? {
        if (documentId.startsWith("chat/")) {
            return "application/vnd.telegram.chat"
        } else if (documentId.startsWith("file/")) {
            return "application/vnd.telegram.file"
        }
        return null
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        return true
    }

    override fun createDocument(
        parentDocumentId: String?,
        mimeType: String?,
        displayName: String
    ): String {
        return ""
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        return ""
    }

    override fun deleteDocument(documentId: String) {
        // Not supported
    }
}