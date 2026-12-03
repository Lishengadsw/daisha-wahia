package com.lanileigh.astrbotchat.net

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 邀请码注册。云端只做开通：校验邀请码 → 在 homeserver 建号 → 返回登录信息。
 * 不保存聊天内容，也不下发任何管理员凭据。
 */
object AuthApi {

    private const val TAG = "AuthApi"

    data class Registered(
        val userId: String?,
        val homeserver: String?,
        val raw: String,
    )

    sealed interface Result {
        data class Ok(val data: Registered) : Result
        data class Failed(val message: String) : Result
    }

    suspend fun register(
        baseUrl: String,
        inviteCode: String,
        username: String,
        password: String,
        deviceName: String,
    ): Result = withContext(Dispatchers.IO) {
        val endpoint = baseUrl.trimEnd('/') + "/api/v1/register"
        val payload = JSONObject().apply {
            put("invite_code", inviteCode)
            put("username", username)
            put("password", password)
            put("device_id", deviceName)
            put("device_name", deviceName)
        }
        try {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray()) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            Log.d(TAG, "register http=$code body=${body.take(200)}")

            if (code !in 200..299) {
                return@withContext Result.Failed(extractMessage(body) ?: "注册失败（HTTP $code）")
            }
            val json = runCatching { JSONObject(body) }.getOrNull()
            val data = json?.optJSONObject("data") ?: json
            Result.Ok(
                Registered(
                    userId = data?.optString("user_id")?.takeIf { it.isNotBlank() }
                        ?: data?.optString("username")?.takeIf { it.isNotBlank() },
                    homeserver = data?.optString("homeserver")?.takeIf { it.isNotBlank() },
                    raw = body,
                )
            )
        } catch (t: Throwable) {
            Log.w(TAG, "注册请求失败", t)
            Result.Failed(t.message ?: "网络错误，检查是否已连上虚拟局域网")
        }
    }

    private fun extractMessage(body: String): String? {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return json.optString("detail").takeIf { it.isNotBlank() }
            ?: json.optString("message").takeIf { it.isNotBlank() }
            ?: json.optString("error").takeIf { it.isNotBlank() }
    }
}
