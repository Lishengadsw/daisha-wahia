package com.lanileigh.astrbotchat.net

import android.util.Log
import com.lanileigh.astrbotchat.util.displayNameOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 好友系统客户端。服务端契约见 docs/matrix/10-好友系统服务端方案.md。
 * 鉴权直接用当前 Matrix 账号的 access token，不引入新账号体系。
 */
object FriendsApi {
    private const val TAG = "FriendsApi"
    const val DEFAULT_AUTH_BASE = "https://daisha-auth.duckdns.org"

    data class Friend(
        val userId: String,
        val name: String,
        val since: Long = 0,
    )

    data class RequestItem(
        val id: String,
        val userId: String,   // incoming=发起方；outgoing=接收方
        val name: String,
        val createdAt: Long = 0,
    )

    data class Requests(val incoming: List<RequestItem>, val outgoing: List<RequestItem>)

    sealed interface Result<out T> {
        data class Ok<T>(val data: T) : Result<T>
        data class Failed(val message: String) : Result<Nothing>
    }

    private fun request(method: String, path: String, token: String, body: JSONObject? = null): Result<JSONObject> {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(DEFAULT_AUTH_BASE.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            body?.let { conn.outputStream.use { out -> out.write(it.toString().toByteArray()) } }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            Log.d(TAG, "$method $path -> $code ${text.take(160)}")
            if (code !in 200..299) {
                return Result.Failed(extractMessage(text) ?: "请求失败（HTTP $code）")
            }
            return Result.Ok(runCatching { JSONObject(text) }.getOrDefault(JSONObject()))
        } catch (t: Throwable) {
            Log.w(TAG, "好友请求失败 $path", t)
            return Result.Failed(t.message ?: "网络错误，检查是否已连上黛莎网络")
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractMessage(body: String): String? {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return json.optString("detail").takeIf { it.isNotBlank() }
            ?: json.optString("error").takeIf { it.isNotBlank() }
            ?: json.optString("message").takeIf { it.isNotBlank() }
    }

    /** 好友列表。服务端未就绪/无好友时返回空列表而不是错误，保证 UI 不空白崩溃。 */
    suspend fun list(token: String): Result<List<Friend>> = withContext(Dispatchers.IO) {
        when (val r = request("GET", "/api/v1/friends", token)) {
            is Result.Ok -> Result.Ok(parseFriends(r.data.optJSONArray("friends")))
            is Result.Failed -> r
        }
    }

    suspend fun requests(token: String): Result<Requests> = withContext(Dispatchers.IO) {
        when (val r = request("GET", "/api/v1/friends/requests", token)) {
            is Result.Ok -> Result.Ok(
                Requests(
                    incoming = parseRequests(r.data.optJSONArray("incoming"), isIncoming = true),
                    outgoing = parseRequests(r.data.optJSONArray("outgoing"), isIncoming = false),
                )
            )
            is Result.Failed -> r
        }
    }

    suspend fun add(token: String, toUser: String): Result<Unit> = withContext(Dispatchers.IO) {
        val body = JSONObject().put("to_user", toUser)
        when (val r = request("POST", "/api/v1/friends/request", token, body)) {
            is Result.Ok -> Result.Ok(Unit)
            is Result.Failed -> r
        }
    }

    suspend fun respond(token: String, requestId: String, accept: Boolean): Result<Friend?> = withContext(Dispatchers.IO) {
        val body = JSONObject().put("request_id", requestId).put("accept", accept)
        when (val r = request("POST", "/api/v1/friends/respond", token, body)) {
            is Result.Ok -> Result.Ok(parseFriend(r.data.optJSONObject("friend")))
            is Result.Failed -> r
        }
    }

    suspend fun remove(token: String, userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val encoded = java.net.URLEncoder.encode(userId, "UTF-8")
        when (val r = request("DELETE", "/api/v1/friends/$encoded", token)) {
            is Result.Ok -> Result.Ok(Unit)
            is Result.Failed -> r
        }
    }

    private fun parseFriends(arr: JSONArray?): List<Friend> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i -> parseFriend(arr.optJSONObject(i)) }
    }

    private fun parseFriend(o: JSONObject?): Friend? {
        if (o == null) return null
        val uid = o.optString("user_id").takeIf { it.isNotBlank() } ?: return null
        val rawName = o.optString("name").ifBlank { uid.substringBefore(':').removePrefix("@") }
        return Friend(
            userId = uid,
            // 数据源头统一：人格账号（服务端存 p00/i01）转成设定名，
            // 保证列表、资料页、头像等所有下游拿到的都是同一个名字
            name = displayNameOf(rawName),
            since = o.optLong("since", o.optLong("created_at", 0)),
        )
    }

    private fun parseRequests(arr: JSONArray?, isIncoming: Boolean): List<RequestItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val uid = if (isIncoming) o.optString("from_user") else o.optString("to_user")
            if (uid.isBlank()) return@mapNotNull null
            val rawName = o.optString(if (isIncoming) "from_name" else "to_name")
                .ifBlank { uid.substringBefore(':').removePrefix("@") }
            RequestItem(
                id = id,
                userId = uid,
                name = displayNameOf(rawName),  // 数据源头统一：人格 → 设定名
                createdAt = o.optLong("created_at", 0),
            )
        }
    }
}
