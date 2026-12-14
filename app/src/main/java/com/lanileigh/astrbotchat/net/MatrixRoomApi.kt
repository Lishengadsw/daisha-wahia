package com.lanileigh.astrbotchat.net

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 只读查询服务端「我已加入的房间」列表，用于清理 SDK 本地残留的幽灵房间。
 *
 * 用 OkHttp 而不是 HttpURLConnection：本项目 homeserver 走 EasyTier 隧道，
 * HttpURLConnection 在该环境下会长时间挂起（实测），而 OkHttp 与 Matrix SDK
 * 使用同一网络栈，行为一致可靠。
 *
 * 默认只做 GET 读取。唯一例外是 sendReadReceipt：SDK 的 markAsRead() 在
 * 「本地已认为读过」时会跳过网络请求（SetReadMarkersTask 里的 isEventRead 判断），
 * 导致对端永远收不到 m.read 回执。这里直连 HTTP 补发，保证已读状态真的能传出去。
 */
object MatrixRoomApi {
    private const val TAG = "MatrixRoomApi"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun fetchJoinedRooms(homeserver: String, token: String): Set<String>? = withContext(Dispatchers.IO) {
        try {
            val url = homeserver.trimEnd('/') + "/_matrix/client/v3/joined_rooms"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    Log.w(TAG, "joined_rooms HTTP ${resp.code}: ${body.take(160)}")
                    return@withContext null
                }
                val arr = runCatching { JSONObject(body).optJSONArray("joined_rooms") }.getOrNull()
                    ?: return@withContext null
                val ids = (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i).takeIf { it.isNotBlank() }
                }.toSet()
                Log.d(TAG, "server joined rooms=${ids.size}")
                ids
            }
        } catch (t: Throwable) {
            Log.w(TAG, "fetch joined rooms failed: ${t.javaClass.simpleName} ${t.message}")
            null
        }
    }

    /** 查房间真实已加入成员（服务端权威），用于区分私聊/群聊。 */
    suspend fun fetchJoinedMemberIds(homeserver: String, token: String, roomId: String): Set<String>? =
        withContext(Dispatchers.IO) {
            try {
                // 只编码冒号；'!' 必须保留原样，否则服务端 404/400
                val encoded = roomId.replace(":", "%3A")
                val url = homeserver.trimEnd('/') + "/_matrix/client/v3/rooms/$encoded/joined_members"
                val request = Request.Builder().url(url)
                    .header("Authorization", "Bearer $token").get().build()
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) return@withContext null
                    val joined = runCatching { JSONObject(body).optJSONObject("joined") }.getOrNull()
                        ?: return@withContext null
                    (0 until joined.length()).mapNotNull { joined.names()?.optString(it) }.toSet()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "joined_members failed: ${t.javaClass.simpleName}")
                null
            }
        }

    /**
     * 直接向 homeserver 发送 m.read 回执（POST，不能是 PUT——实测 Conduit 对 PUT 返回 405）。
     * 用于规避 SDK「本地已读就不发」的优化，确保对端能收到已读状态。
     */
    suspend fun sendReadReceipt(
        homeserver: String,
        token: String,
        roomId: String,
        eventId: String,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val base = homeserver.trimEnd('/')
            val url = "$base/_matrix/client/v3/rooms/${Uri.encode(roomId)}/receipt/m.read/${Uri.encode(eventId)}"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { resp ->
                Log.i(TAG, "receipt ${roomId.take(14)}/${eventId.take(12)} -> HTTP ${resp.code}")
                resp.isSuccessful
            }
        } catch (t: Throwable) {
            Log.w(TAG, "sendReadReceipt failed", t)
            false
        }
    }

    /**
     * 直接用 HTTP 加入房间。SDK 的 roomService.joinRoom() 在本项目的 Conduit 上
     * 会「返回成功但服务端并没有真正加入」（本地 state 被乐观更新成 JOIN，
     * 对端成员列表里却没有自己），因此这里绕过 SDK 直接请求，并能拿到错误详情。
     */
    suspend fun joinRoom(homeserver: String, token: String, roomId: String): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            try {
                val base = homeserver.trimEnd('/')
                val url = "$base/_matrix/client/v3/join/${Uri.encode(roomId)}"
                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .post("{}".toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    Log.i(TAG, "join ${roomId.take(16)} -> HTTP ${resp.code}")
                    resp.isSuccessful to "HTTP ${resp.code} ${body.take(180)}"
                }
            } catch (t: Throwable) {
                false to (t::class.java.simpleName + ": " + (t.message ?: ""))
            }
        }
}

