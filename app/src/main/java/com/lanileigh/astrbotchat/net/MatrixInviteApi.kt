package com.lanileigh.astrbotchat.net

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 向 homeserver 核实「服务端真实存在的邀请房间」。
 *
 * 背景：Matrix SDK 本地数据库可能残留 INVITE 状态（邀请已被撤销/已 leave，
 * 但 App 的 sync filter 不含 leave，SDK 收不到状态变更事件）。
 * 仅靠本地 RoomSummary.membership 判断会把幽灵邀请一直显示出来。
 * 这里用服务端 sync 的 rooms.invite 作为权威数据源。
 */
object MatrixInviteApi {
    private const val TAG = "MatrixInviteApi"

    data class Result(val inviteRoomIds: Set<String>?)

    suspend fun fetchInvites(homeserver: String, token: String): Result = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            // 只取 invite，limit=0 且 timeout=0，最小化流量
            val filter = JSONObject().put("room", JSONObject().put("invite", JSONObject().put("limit", 1)))
            val url = homeserver.trimEnd('/') +
                "/_matrix/client/v3/sync?timeout=0&filter=" + URLEncoder.encode(filter.toString(), "UTF-8")
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            val code = conn.responseCode
            val text = if (code in 200..299) conn.inputStream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
                       else conn.errorStream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) {
                Log.w(TAG, "fetch invites HTTP $code: ${text.take(160)}")
                return@withContext Result(null)
            }
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext Result(null)
            val inviteObj = json.optJSONObject("rooms")?.optJSONObject("invite")
            val ids = if (inviteObj == null) emptySet()
                      else (0 until inviteObj.length()).mapNotNull { inviteObj.names()?.optString(it) }.toSet()
            Log.d(TAG, "server invites=$ids")
            Result(ids)
        } catch (t: Throwable) {
            Log.w(TAG, "fetch invites failed", t)
            Result(null)
        } finally {
            conn?.disconnect()
        }
    }
}
