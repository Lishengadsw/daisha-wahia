package com.lanileigh.astrbotchat.net

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 只读查询服务端「我已加入的房间」列表，用于清理 SDK 本地残留的幽灵房间。
 *
 * 用 OkHttp 而不是 HttpURLConnection：本项目 homeserver 走 EasyTier 隧道，
 * HttpURLConnection 在该环境下会长时间挂起（实测），而 OkHttp 与 Matrix SDK
 * 使用同一网络栈，行为一致可靠。
 *
 * 只做 GET 读取，不通过 HTTP 修改任何状态——所有状态变更仍走 SDK。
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
}
