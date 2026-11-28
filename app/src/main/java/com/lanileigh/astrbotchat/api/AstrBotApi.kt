package com.lanileigh.astrbotchat.api

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.lanileigh.astrbotchat.settings.SettingsStore
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Persona(val id: String, val name: String)
data class RemoteSession(val id: String, val username: String?)

sealed class ChatEvent {
    data class SessionId(val id: String) : ChatEvent()
    data class TextDelta(val text: String) : ChatEvent()
    data class FinalText(val text: String) : ChatEvent()
    data class Error(val message: String) : ChatEvent()
    data object End : ChatEvent()
}

/**
 * AstrBot HTTP API 封装。
 *
 * 事实核对（AstrBot 源码 `astrbot/dashboard/schemas.py` 的 OpenApiChatRequest）：
 * `POST /api/v1/chat` 只接受 username / session_id / conversation_id / message /
 * enable_streaming / locale / config_id / config_name / platform_id / flags，
 * **没有 persona 参数**。服务端还会把会话固定建成
 * `webchat:FriendMessage:webchat!{username}!{session_id}`（is_group=0），
 * 所以人格只能靠 `/切换人格` 这类命令驱动，群聊也只能由客户端编排。
 */
object AstrBotApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun newClient() = client

    private fun endpoint(settings: SettingsStore, path: String): String =
        settings.baseUrl.trim().trimEnd('/') + path

    private fun Request.Builder.auth(settings: SettingsStore): Request.Builder =
        this.header("Authorization", "Bearer ${settings.apiKey}")
            .header("X-API-Key", settings.apiKey)

    /** 拉取服务端人格列表。结构比 /人格列表 命令稳定，优先用它。 */
    fun getPersonas(settings: SettingsStore, callback: (Result<List<Persona>>) -> Unit) {
        val request = Request.Builder()
            .url(endpoint(settings, "/api/v1/personas"))
            .auth(settings)
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = callback(Result.failure(e))

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        callback(Result.failure(IOException("HTTP ${resp.code}")))
                        return
                    }
                    val body = resp.body?.string().orEmpty()
                    try {
                        callback(Result.success(parsePersonas(body)))
                    } catch (e: Exception) {
                        callback(Result.failure(e))
                    }
                }
            }
        })
    }

    private fun parsePersonas(body: String): List<Persona> {
        val array = when {
            body.trimStart().startsWith("[") -> JSONArray(body)
            else -> {
                val obj = JSONObject(body)
                obj.optJSONArray("data")
                    ?: obj.optJSONArray("personas")
                    ?: obj.optJSONArray("items")
                    ?: JSONArray()
            }
        }
        return (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val name = obj.optString("name", obj.optString("persona_name", ""))
            if (name.isBlank()) return@mapNotNull null
            val id = obj.optString("id", obj.optString("persona_id", name))
            Persona(id, name)
        }
    }

    /** 连通性探测：用一个便宜的 GET 验证地址 + Key 是否可用。 */
    fun probe(settings: SettingsStore, callback: (Result<Int>) -> Unit) {
        val request = Request.Builder()
            .url(endpoint(settings, "/api/v1/chat/sessions?username=__probe__&page=1&page_size=1"))
            .auth(settings)
            .get()
            .build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = callback(Result.failure(e))
            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (resp.isSuccessful) callback(Result.success(resp.code))
                    else callback(Result.failure(IOException("HTTP ${resp.code}")))
                }
            }
        })
    }

    /** 构造 WebChat 会话的 UMO，与服务端 `webchat:FriendMessage:webchat!{username}!{session_id}` 一致。 */
    fun umoOf(username: String, sessionId: String): String =
        "webchat:FriendMessage:webchat!$username!$sessionId"

    /**
     * 把某个会话永久绑定到一个人格。
     *
     * 走 `POST /api/v1/sessions/rules` 的 `config_overrides`，覆盖路径为
     * `agent.config.persona.persona_id`（astrbot 运行时；非 astrbot 运行时为
     * `agent.config.persona_id`）。这是 AstrBot 自带的会话级配置覆盖机制，
     * 不需要 `astrbot_plugin_user_policy`，也不需要发任何聊天命令。
     *
     * 需要 API Key 带 `data` 权限，否则返回 403。
     */
    fun bindSessionPersona(
        settings: SettingsStore,
        username: String,
        sessionId: String,
        personaName: String,
        callback: (Result<Unit>) -> Unit
    ) {
        val ruleValue = JSONObject()
            .put("agent.config.persona.persona_id", personaName)
            .put("agent.config.persona_id", personaName)
        val payload = JSONObject()
            .put("umo", umoOf(username, sessionId))
            .put("rule_key", "config_overrides")
            .put("rule_value", ruleValue)

        val request = Request.Builder()
            .url(endpoint(settings, "/api/v1/sessions/rules"))
            .auth(settings)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = callback(Result.failure(e))

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        callback(Result.failure(IOException("HTTP ${resp.code}")))
                        return
                    }
                    try {
                        val obj = JSONObject(body)
                        val status = obj.optString("status", "ok")
                        if (status == "error") {
                            callback(
                                Result.failure(
                                    IOException(obj.optString("message", "绑定人格失败"))
                                )
                            )
                        } else {
                            callback(Result.success(Unit))
                        }
                    } catch (e: Exception) {
                        // 有些版本不带 envelope，HTTP 200 即视为成功
                        callback(Result.success(Unit))
                    }
                }
            }
        })
    }

    fun getSessions(
        settings: SettingsStore,
        username: String,
        callback: (Result<List<RemoteSession>>) -> Unit
    ) {
        val url = endpoint(settings, "/api/v1/chat/sessions") +
            "?username=${Uri.encode(username)}&page=1&page_size=100"
        val request = Request.Builder().url(url).auth(settings).get().build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = callback(Result.failure(e))

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        callback(Result.failure(IOException("HTTP ${resp.code}")))
                        return
                    }
                    val body = resp.body?.string().orEmpty()
                    try {
                        val array = when {
                            body.trimStart().startsWith("[") -> JSONArray(body)
                            else -> {
                                val obj = JSONObject(body)
                                obj.optJSONArray("sessions")
                                    ?: obj.optJSONArray("data")
                                    ?: JSONArray()
                            }
                        }
                        val sessions = (0 until array.length()).mapNotNull { i ->
                            val item = array.optJSONObject(i) ?: return@mapNotNull null
                            val id = item.optString("session_id", item.optString("id", ""))
                            if (id.isBlank()) return@mapNotNull null
                            RemoteSession(id, item.optString("creator", username))
                        }
                        callback(Result.success(sessions))
                    } catch (e: Exception) {
                        callback(Result.failure(e))
                    }
                }
            }
        })
    }

    fun uploadAttachment(
        context: Context,
        settings: SettingsStore,
        uri: Uri,
        callback: (Result<String>) -> Unit
    ): Call {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: run {
                callback(Result.failure(IOException("无法读取图片")))
                return client.newCall(Request.Builder().url("http://localhost").build())
            }

        val displayName = context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else "image.jpg"
        } ?: "image.jpg"

        val mediaType = (context.contentResolver.getType(uri) ?: "image/*").toMediaTypeOrNull()
            ?: "image/*".toMediaType()
        val filePart = bytes.toRequestBody(mediaType)
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", displayName, filePart)
            .build()

        val request = Request.Builder()
            .url(endpoint(settings, "/api/v1/file"))
            .auth(settings)
            .post(body)
            .build()

        val uploadCall = client.newCall(request)
        uploadCall.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = callback(Result.failure(e))

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        callback(Result.failure(IOException("HTTP ${resp.code}")))
                        return
                    }
                    val bodyText = resp.body?.string().orEmpty()
                    try {
                        val obj = JSONObject(bodyText)
                        val id = obj.optString("attachment_id", obj.optString("id", ""))
                        if (id.isBlank()) callback(Result.failure(IOException("未返回 attachment_id")))
                        else callback(Result.success(id))
                    } catch (e: Exception) {
                        callback(Result.failure(e))
                    }
                }
            }
        })

        return uploadCall
    }

    /**
     * SSE 流式对话。
     *
     * 注意：这里**不再**携带 persona 字段——服务端不认。
     * 人格切换由调用方通过发送 `/切换人格` 命令完成。
     */
    fun streamChat(
        settings: SettingsStore,
        username: String,
        sessionId: String?,
        segments: List<JSONObject>,
        onEvent: (ChatEvent) -> Unit
    ): Call {
        val messageArray = JSONArray()
        segments.forEach { messageArray.put(it) }

        val payload = JSONObject()
            .put("username", username)
            .put("message", messageArray)
            .put("enable_streaming", true)
            .put("locale", "zh-CN")

        sessionId?.takeIf { it.isNotBlank() }?.let { payload.put("session_id", it) }

        payload.put(
            "flags",
            JSONObject()
                .put("enable_streaming", true)
                .put("enable_reasoning", false)
                .put("enable_inline_genui", false)
                .put("enable_default_system_prompt", true)
        )

        val request = Request.Builder()
            .url(endpoint(settings, "/api/v1/chat"))
            .auth(settings)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                onEvent(ChatEvent.Error("连接失败：${e.message ?: "未知错误"}"))
                onEvent(ChatEvent.End)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val body = resp.body?.string()?.take(300).orEmpty()
                        onEvent(ChatEvent.Error("请求失败 ${resp.code}：$body"))
                        onEvent(ChatEvent.End)
                        return
                    }
                    val source = resp.body?.source()
                    if (source == null) {
                        onEvent(ChatEvent.Error("响应为空"))
                        onEvent(ChatEvent.End)
                        return
                    }
                    var dataBuffer: String? = null
                    try {
                        while (true) {
                            val line = source.readUtf8Line() ?: break
                            when {
                                line.isEmpty() -> {
                                    dataBuffer?.let { dispatch(it, onEvent) }
                                    dataBuffer = null
                                }
                                line.startsWith("data:") -> {
                                    val chunk = line.substring(5).trimStart()
                                    if (chunk.isNotEmpty()) {
                                        dataBuffer = if (dataBuffer == null) chunk else "$dataBuffer\n$chunk"
                                    }
                                }
                            }
                        }
                        dataBuffer?.let { dispatch(it, onEvent) }
                    } catch (e: Exception) {
                        onEvent(ChatEvent.Error("读取响应失败：${e.message ?: "未知错误"}"))
                    }
                    onEvent(ChatEvent.End)
                }
            }
        })
        return call
    }

    private fun dispatch(data: String, onEvent: (ChatEvent) -> Unit) {
        if (data == "[DONE]") {
            onEvent(ChatEvent.End)
            return
        }
        try {
            val obj = JSONObject(data)
            val type = obj.optString("type", obj.optString("t", ""))
            val value = obj.opt("data")
            when (type) {
                "session_id" -> obj.optString("session_id")
                    .takeIf { it.isNotBlank() }
                    ?.let { onEvent(ChatEvent.SessionId(it)) }

                "plain" -> textOf(value).takeIf { it.isNotEmpty() }
                    ?.let { onEvent(ChatEvent.TextDelta(it)) }

                "complete", "break" -> textOf(value).takeIf { it.isNotEmpty() }
                    ?.let { onEvent(ChatEvent.FinalText(it)) }

                "error" -> {
                    val message = when (value) {
                        is JSONObject -> value.optString(
                            "message",
                            value.optString("code", obj.optString("code", ""))
                        )
                        else -> textOf(value)
                    }
                    onEvent(ChatEvent.Error(message.ifBlank { "未知错误" }))
                }

                // 命令回执、统计、落库回执：不需要单独事件
                "message_saved", "agent_stats", "pong" -> Unit

                "end" -> onEvent(ChatEvent.End)
            }
        } catch (_: Exception) {
            // 忽略心跳或无法解析的帧
        }
    }

    private fun textOf(value: Any?): String = when (value) {
        is String -> value
        is JSONObject -> value.optString("text", value.optString("content", value.optString("message", "")))
        else -> value?.toString() ?: ""
    }
}
