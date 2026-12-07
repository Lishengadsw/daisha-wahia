package com.lanileigh.astrbotchat.net

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 只读查询服务端「我已加入的房间」列表。
 *
 * 用途：Matrix SDK 本地数据库会残留已 leave 的房间（本地 JOIN 状态，服务端已无），
 * 导致消息列表出现幽灵「空房间」。用服务端 joined_rooms 作为权威数据源过滤。
 *
 * 注意：这里只做 GET 读取，不通过 HTTP 修改任何状态——所有状态变更仍走 SDK，
 * 避免 SDK 本地库与服务器不一致（这正是幽灵邀请 bug 的根源）。
 */
object MatrixRoomApi {
    private const val TAG = "MatrixRoomApi"

    suspend fun fetchJoinedRooms(homeserver: String, token: String): Set<String>? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(homeserver.trimEnd('/') + "/_matrix/client/v3/joined_rooms").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            val code = conn.responseCode
            val text = if (code in 200..299) conn.inputStream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
                       else conn.errorStream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) {
                Log.w(TAG, "joined_rooms HTTP $code: ${text.take(160)}")
                return@withContext null
            }
            val arr = runCatching { JSONObject(text).optJSONArray("joined_rooms") }.getOrNull()
                ?: return@withContext null
            val ids = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
            Log.d(TAG, "server joined rooms=${ids.size}")
            ids
        } catch (t: Throwable) {
            Log.w(TAG, "fetch joined rooms failed", t)
            null
        } finally {
            conn?.disconnect()
        }
    }
}
