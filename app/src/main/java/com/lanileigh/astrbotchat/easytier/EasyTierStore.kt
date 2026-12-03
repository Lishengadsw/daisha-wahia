package com.lanileigh.astrbotchat.easytier

import android.content.Context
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
        return EasyTierProfile(
            instanceName = prefs.getString(KEY_INSTANCE, "daisha-android") ?: "daisha-android",
            networkName = prefs.getString(KEY_NETWORK, null)?.takeIf { it.isNotBlank() } ?: defaultNetwork(),
            networkSecret = prefs.getString(KEY_SECRET, null)?.takeIf { it.isNotBlank() } ?: BuildConfig.EASYTIER_SECRET,
            peers = peers,
            hostname = prefs.getString(KEY_HOSTNAME, "") ?: "",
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

        private fun defaultProxy(): List<String> =
            BuildConfig.EASYTIER_PROXY
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf("10.200.200.0/24") }
    }
}
