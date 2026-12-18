package com.example.myteledisco

import android.content.Context
import android.os.Environment
import android.util.Log
import com.example.myteledisco.BuildConfig
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.ArrayList

class TgClient private constructor(private val ctx: Context) {
    companion object {
        @Volatile
        private var INSTANCE: TgClient? = null

        fun getInstance(ctx: Context): TgClient {
            return INSTANCE ?: synchronized(this) {
                val client = TgClient(ctx)
                INSTANCE = client
                client
            }
        }

        // Static chat list exposed for TeleDiscoProvider
        var chatList: List<TgFile> = emptyList()

        // Static file list exposed for TeleDiscoProvider (chatId -> files)
        var fileMap: MutableMap<Long, List<TgFile>> = mutableMapOf()

        fun getChatListStatic(): List<TgFile> = chatList

        fun getFileListForChatStatic(chatId: Long): List<TgFile> = fileMap[chatId] ?: emptyList()
    }

    private val client: Client = Client.create(
        { update ->
            when (update) {
                is TdApi.UpdateAuthorizationState -> {
                    val state = (update as TdApi.UpdateAuthorizationState).authorizationState
                    when (state) {
                        is TdApi.AuthorizationStateWaitPhoneNumber -> {
                            Log.d("TgClient", "Waiting for phone number")
                        }
                        is TdApi.AuthorizationStateWaitCode -> {
                            Log.d("TgClient", "Waiting for code")
                        }
                        is TdApi.AuthorizationStateWaitPassword -> {
                            Log.d("TgClient", "Waiting for password")
                        }
                        is TdApi.AuthorizationStateReady -> {
                            Log.d("TgClient", "Authorization ready")
                        }
                        else -> {
                            Log.d("TgClient", "Auth state: ${state::class.java.simpleName}")
                        }
                    }
                }
                else -> Unit
            }
        },
        { error -> Log.e("TgClient", "Exception: $error") },
        { result -> Log.d("TgClient", "Result: $result") }
    )

    init {
        // Set TDLib parameters with API credentials from BuildConfig
        val params = TdApi.SetTdlibParameters()
        params.useTestDc = false
        params.systemLanguageCode = "en"
        params.deviceModel = "Android"
        params.applicationVersion = "1.0"
        params.useSecretChats = false
        params.useChatInfoDatabase = false
        params.apiId = BuildConfig.TELEGRAM_API_ID
        params.apiHash = BuildConfig.TELEGRAM_API_HASH
        params.databaseDirectory = ctx.filesDir.absolutePath + "/tdlib"
        params.filesDirectory = ctx.filesDir.absolutePath + "/tdlib"
        params.useMessageDatabase = true
        client.send(params, { result ->
            Log.d("TgClient", "SetTdlibParameters success")
        }, { error ->
            Log.e("TgClient", "SetTdlibParameters error: ${error.message}")
        })
    }

    fun startAuth(phone: String, onResult: (Boolean, String?) -> Unit) {
        client.send(TdApi.SetAuthenticationPhoneNumber(phone, null), { result ->
            onResult(true, null)
        }, { error ->
            onResult(false, error.message)
        })
    }

    fun checkCode(code: String, onResult: (Boolean, String?) -> Unit) {
        client.send(TdApi.CheckAuthenticationCode(code), { result ->
            onResult(true, null)
        }, { error ->
            onResult(false, error.message)
        })
    }

    fun listFiles(path: String, onResult: (List<TgFile>, String?) -> Unit) {
        client.send(TdApi.GetChats(TdApi.ChatListMain(), 100), { result ->
            val chats = result as? TdApi.Chats ?: return@send
            val files = ArrayList<TgFile>()
            for (chatId in chats.chatIds) {
                client.send(TdApi.GetChat(chatId), { chatResult ->
                    val chat = chatResult as? TdApi.Chat
                    if (chat != null) {
                        val fileId = extractFileIdFromChat(chat)
                        val chatFile = TgFile(
                            name = chat.title ?: "Chat $chatId",
                            path = "chat/$chatId",
                            size = 0L,
                            exists = true,
                            fileId = fileId
                        )
                        files.add(chatFile)
                        // Store files for this chat
                        val chatFiles = ArrayList<TgFile>()
                        if (fileId > 0) {
                            chatFiles.add(TgFile(
                                name = chat.title ?: "File $fileId",
                                path = "file/$fileId",
                                size = 0L,
                                exists = true,
                                fileId = fileId
                            ))
                        }
                        fileMap[chatId] = chatFiles
                    }
                }, { _ ->
                    files.add(TgFile(
                        name = "Chat $chatId",
                        path = "chat/$chatId",
                        size = 0L,
                        exists = true,
                        fileId = 0
                    ))
                })
            }
            chatList = files
            onResult(files, null)
        }, { error ->
            onResult(ArrayList(), error.message)
        })
    }

    private fun extractFileIdFromChat(chat: TdApi.Chat): Int {
        val msg = chat.lastMessage
        val content = msg?.content
        return when (content) {
            is TdApi.MessagePhoto -> content.photo.sizes.lastOrNull()?.photo?.id ?: 0
            is TdApi.MessageDocument -> content.document.document.id
            is TdApi.MessageVideo -> content.video.video.id
            is TdApi.MessageAudio -> content.audio.audio.id
            is TdApi.MessageVoiceNote -> content.voiceNote.voice.id
            is TdApi.MessageAnimation -> content.animation.animation.id
            else -> 0
        }
    }

    fun downloadFile(path: String, ctx: Context, onResult: (Boolean, String?) -> Unit) {
        // Extract file ID from path (format: "file/$fileId" or "chat/$chatId")
        val fileId = when {
            path.startsWith("file/") -> path.substringAfter("file/").toIntOrNull() ?: 0
            else -> {
                // Try to get file ID from chat data
                val chatId = path.substringAfterLast("/").toLongOrNull() ?: 0L
                if (chatId > 0) {
                    val chatFiles = fileMap[chatId]
                    chatFiles?.firstOrNull()?.fileId ?: 0
                } else {
                    0
                }
            }
        }

        if (fileId == 0) {
            onResult(false, "No valid file ID found in path: $path")
            return
        }

        client.send(TdApi.DownloadFile(fileId, 1, 0, 0, true), { result ->
            onResult(true, null)
        }, { error ->
            onResult(false, error.message)
        })
    }

    fun getFile(path: String): File? {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DOWNLOADS
        )
        return File(downloadsDir, path)
    }

    fun resolvePath(docId: String): String? {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DOWNLOADS
        )
        return File(downloadsDir, docId).absolutePath
    }

    data class TgFile(
        val name: String,
        val path: String,
        val size: Long,
        val exists: Boolean = false,
        val fileId: Int = 0
    )
}