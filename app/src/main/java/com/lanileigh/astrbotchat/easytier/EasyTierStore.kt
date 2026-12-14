package com.lanileigh.astrbotchat.easytier

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.lanileigh.astrbotchat.BuildConfig

/** 持久化 EasyTier 配置。网络密钥放加密存储，不进代码、不进 APK 资源。 */
class EasyTierStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            "daisha_easytier",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun load(): EasyTierProfile {
        val peers = prefs.getString(KEY_PEERS, null)
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.takeIf { it.isNotEmpty() }
            ?: defaultPeers()
        val proxy = prefs.getString(KEY_PROXY, null)
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.takeIf { it.isNotEmpty() }
            ?: defaultProxy()
        // hostname 必须每台设备唯一：EasyTier 的 DHCP 会把它当作分配虚拟 IP 的依据，
        // 多台设备都用系统默认的 "localhost" 时会拿到同一个 10.200.200.x，
        // 导致后连的那台完全不通（实测两台 Android 都是 10.200.200.3）。
        // 这里首次生成「机型-ANDROID_ID后4位」并落盘，之后固定不变（用户也可在设置里改）。
        val hostname = prefs.getString(KEY_HOSTNAME, null)?.takeIf { it.isNotBlank() }
            ?: buildDefaultHostname(appContext).also { prefs.edit().putString(KEY_HOSTNAME, it).apply() }
        return EasyTierProfile(
            instanceName = prefs.getString(KEY_INSTANCE, "daisha-android") ?: "daisha-android",
            networkName = prefs.getString(KEY_NETWORK, null)?.takeIf { it.isNotBlank() } ?: defaultNetwork(),
            networkSecret = prefs.getString(KEY_SECRET, null)?.takeIf { it.isNotBlank() } ?: BuildConfig.EASYTIER_SECRET,
            peers = peers,
            hostname = hostname,
            proxyNetworks = proxy,
        )
    }

    fun save(profile: EasyTierProfile) {
        prefs.edit()
            .putString(KEY_INSTANCE, profile.instanceName)
            .putString(KEY_NETWORK, profile.networkName)
            .putString(KEY_SECRET, profile.networkSecret)
            .putString(KEY_PEERS, profile.peers.joinToString("\n"))
            .putString(KEY_HOSTNAME, profile.hostname)
            .putString(KEY_PROXY, profile.proxyNetworks.joinToString("\n"))
            .apply()
    }

    companion object {
        val DEFAULT_PEERS = listOf("tcp://112.126.94.49:12010", "udp://112.126.94.49:12010")
        private const val KEY_INSTANCE = "instance_name"
        private const val KEY_NETWORK = "network_name"
        private const val KEY_SECRET = "network_secret"
        private const val KEY_PEERS = "peers"
        private const val KEY_HOSTNAME = "hostname"
        private const val KEY_PROXY = "proxy_networks"

        private fun defaultNetwork(): String =
            BuildConfig.EASYTIER_NETWORK.ifBlank { "daishaapp" }

        private fun defaultPeers(): List<String> =
            BuildConfig.EASYTIER_PEERS
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { DEFAULT_PEERS }

        /**
         * 生成稳定的设备唯一 hostname，如 `daisha-TEL-AN10-1a2b`。
         * 用机型 + ANDROID_ID 末 4 位：同机重装保持一致，不同机必定不同。
         */
        private fun buildDefaultHostname(context: Context): String {
            val model = (Build.MODEL ?: "android")
                .replace(Regex("[^A-Za-z0-9]+"), "-")
                .trim('-')
                .take(16)
                .ifBlank { "android" }
            val androidId = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty()
            val suffix = androidId.takeLast(4).ifBlank { "0000" }
            return "daisha-$model-$suffix"
        }

        private fun defaultProxy(): List<String> =
            BuildConfig.EASYTIER_PROXY
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf("10.200.200.0/24") }
    }
}
