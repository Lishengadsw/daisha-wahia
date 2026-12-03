package com.lanileigh.astrbotchat.settings

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject

/**
 * 多账号凭据存储。
 *
 * Matrix SDK 内部虽然也会保存 session，但没有公开 API 枚举全部账号，
 * 所以这里自己存一份（token 加密保存），用于「账号列表 + 切换」。
 */
data class SavedAccount(
    val userId: String,
    val homeserver: String,
    val accessToken: String,
    val deviceId: String,
    val displayName: String? = null,
    val lastActiveAt: Long = 0L,
) {
    fun toJson(): String = JSONObject().apply {
        put("userId", userId)
        put("homeserver", homeserver)
        put("accessToken", accessToken)
        put("deviceId", deviceId)
        put("displayName", displayName ?: "")
        put("lastActiveAt", lastActiveAt)
    }.toString()

    companion object {
        fun fromJson(json: String): SavedAccount? = runCatching {
            val o = JSONObject(json)
            SavedAccount(
                userId = o.optString("userId"),
                homeserver = o.optString("homeserver"),
                accessToken = o.optString("accessToken"),
                deviceId = o.optString("deviceId"),
                displayName = o.optString("displayName").ifBlank { null },
                lastActiveAt = o.optLong("lastActiveAt"),
            ).takeIf { it.userId.isNotBlank() && it.accessToken.isNotBlank() }
        }.getOrNull()
    }
}

class AccountStore(context: Context) {
    private val appContext = context.applicationContext
    private val masterKey = MasterKey.Builder(appContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        appContext,
        "daisha_accounts",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    /** 按最后活跃时间倒序返回所有账号。 */
    fun all(): List<SavedAccount> = prefs.all.values
        .mapNotNull { (it as? String)?.let(SavedAccount::fromJson) }
        .sortedByDescending { it.lastActiveAt }

    fun get(userId: String): SavedAccount? =
        (prefs.getString(userId, null) as? String)?.let(SavedAccount::fromJson)

    fun save(account: SavedAccount) {
        prefs.edit().putString(account.userId, account.toJson()).apply()
    }

    fun touch(userId: String) {
        get(userId)?.copy(lastActiveAt = System.currentTimeMillis())?.let { save(it) }
    }

    fun remove(userId: String) {
        prefs.edit().remove(userId).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
