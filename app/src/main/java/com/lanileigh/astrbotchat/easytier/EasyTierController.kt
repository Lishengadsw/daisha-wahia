package com.lanileigh.astrbotchat.easytier

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.easytier.jni.EasyTierJNI
import com.easytier.jni.EasyTierVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 管理 EasyTier 网络实例的生命周期，并把 TUN 交给 [EasyTierVpnService]。
 *
 * 流程：runNetworkInstance → 轮询 collectNetworkInfos 拿虚拟 IP 与代理网段 →
 * 启动 VpnService 建立 TUN → setTunFd 回填。
 */
object EasyTierController {

    private const val TAG = "EasyTierCtrl"
    private const val POLL_INTERVAL_MS = 1500L
    private const val CONNECT_TIMEOUT_MS = 20_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<EasyTierState>(EasyTierState.Stopped)
    val state: StateFlow<EasyTierState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var activeProfile: EasyTierProfile? = null
    private var appContext: Context? = null
    private var tunnelStarted = false

    val isActive: Boolean
        get() = _state.value is EasyTierState.Connected || _state.value is EasyTierState.Connecting

    /** 同步入口：重复调用会被忽略。 */
    fun connect(context: Context, profile: EasyTierProfile) {
        if (isActive) {
            Log.d(TAG, "已在连接中，忽略重复请求")
            return
        }
        appContext = context.applicationContext
        activeProfile = profile
        tunnelStarted = false
        _state.value = EasyTierState.Connecting("正在启动 EasyTier…")

        scope.launch {
            val toml = profile.toToml()
            Log.i(TAG, "启动配置:\n$toml")
            runCatching { EasyTierJNI.deleteNetworkInstance(profile.instanceName) }
            val rc = runCatching { EasyTierJNI.runNetworkInstance(toml) }
                .getOrElse { t ->
                    Log.e(TAG, "runNetworkInstance 异常", t)
                    _state.value = EasyTierState.Failed(t.message ?: "启动失败")
                    return@launch
                }
            if (rc != 0) {
                val err = runCatching { EasyTierJNI.getLastError() }.getOrNull()
                Log.e(TAG, "runNetworkInstance rc=$rc err=$err")
                _state.value = EasyTierState.Failed(err ?: "EasyTier 启动失败（code=$rc）")
                return@launch
            }
            Log.i(TAG, "网络实例已启动: ${profile.instanceName}")
            Log.i(TAG, "listInstances=${runCatching { EasyTierJNI.listInstances(8) }.getOrNull()}")
            awaitVirtualIp(profile)
        }
    }

    private suspend fun awaitVirtualIp(profile: EasyTierProfile) {
        val deadline = System.currentTimeMillis() + CONNECT_TIMEOUT_MS
        while (scope.isActive && System.currentTimeMillis() < deadline) {
            delay(POLL_INTERVAL_MS)
            val info = readInstance(profile.instanceName)
            if (info == null) {
                _state.value = EasyTierState.Connecting("等待节点信息…")
                continue
            }
            if (!info.running) {
                _state.value = EasyTierState.Failed(info.error ?: "实例未运行")
                return
            }
            val ipv4 = info.ipv4
            if (ipv4 == null) {
                _state.value = EasyTierState.Connecting("等待分配虚拟 IP…")
                continue
            }
            startTunnel(profile, ipv4, info.proxyCidrs.ifEmpty { profile.proxyNetworks })
            _state.value = EasyTierState.Connected(
                ipv4 = ipv4,
                peers = info.peers,
                routes = info.proxyCidrs.ifEmpty { profile.proxyNetworks },
            )
            startPolling(profile)
            return
        }
        if (_state.value is EasyTierState.Connecting) {
            _state.value = EasyTierState.Failed("超时：未拿到虚拟 IP，检查网络名称/密码/节点")
        }
    }

    private suspend fun startTunnel(profile: EasyTierProfile, ipv4: String, cidrs: List<String>) {
        val ctx = appContext ?: return
        withContext(Dispatchers.Main) {
            val intent = Intent(ctx, EasyTierVpnService::class.java).apply {
                action = EasyTierVpnService.ACTION_START
                putExtra(EasyTierVpnService.EXTRA_IPV4, ipv4)
                putStringArrayListExtra(EasyTierVpnService.EXTRA_CIDRS, ArrayList(cidrs))
                putExtra(EasyTierVpnService.EXTRA_INSTANCE, profile.instanceName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
            tunnelStarted = true
        }
    }

    private fun startPolling(profile: EasyTierProfile) {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS * 2)
                val info = readInstance(profile.instanceName) ?: continue
                val current = _state.value
                if (current is EasyTierState.Connected) {
                    if (!info.running) {
                        _state.value = EasyTierState.Failed(info.error ?: "连接已断开")
                        return@launch
                    }
                    if (info.ipv4 != null && info.ipv4 != current.ipv4) {
                        _state.value = current.copy(ipv4 = info.ipv4)
                    }
                    if (info.proxyCidrs != current.routes) {
                        _state.value = current.copy(routes = info.proxyCidrs, peers = info.peers)
                    }
                }
            }
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        pollJob = null
        val profile = activeProfile
        val ctx = appContext
        scope.launch {
            runCatching {
                if (tunnelStarted && ctx != null) {
                    ctx.stopService(Intent(ctx, EasyTierVpnService::class.java))
                }
            }
            runCatching {
                profile?.let { EasyTierJNI.deleteNetworkInstance(it.instanceName) }
                    ?: EasyTierJNI.retainNetworkInstance(null)
            }
            tunnelStarted = false
            _state.value = EasyTierState.Stopped
            Log.i(TAG, "已断开")
        }
    }

    /** 进程被杀后重新连上时清理残留实例。 */
    fun emergencyStop() {
        pollJob?.cancel()
        runCatching { EasyTierJNI.retainNetworkInstance(null) }
        tunnelStarted = false
        _state.value = EasyTierState.Stopped
    }

    // ---- JSON 解析 ----

    private data class InstanceInfo(
        val running: Boolean,
        val ipv4: String?,
        val peers: Int,
        val proxyCidrs: List<String>,
        val error: String?,
    )

    private fun readInstance(instanceName: String): InstanceInfo? {
        val raw = runCatching { EasyTierJNI.collectNetworkInfos(16) }.getOrNull()
        if (raw.isNullOrBlank()) {
            Log.d(TAG, "collectNetworkInfos 为空")
            return null
        }
        Log.d(TAG, "networkInfos=${raw.take(600)}")
        return runCatching { parse(raw, instanceName) }
            .onFailure { Log.w(TAG, "解析网络信息失败: ${it.message} raw=${raw.take(300)}") }
            .getOrNull()
    }

    private fun parse(raw: String, instanceName: String): InstanceInfo? {
        val root = JSONObject(raw)
        val map = root.optJSONObject("map") ?: root
        val node = map.optJSONObject(instanceName)
            ?: firstObjectWithKey(map, "running")
            ?: return null

        val running = node.optBoolean("running", false)
        val error = firstString(node, "error_msg", "errorMsg", "error")
        val ipv4 = extractIpv4(node)
        val peers = firstArray(node, "peers", "peer_list", "peerList")?.length() ?: 0
        val cidrs = mutableListOf<String>()
        firstArray(node, "routes")?.let { routes ->
            for (i in 0 until routes.length()) {
                val r = routes.optJSONObject(i) ?: continue
                firstArray(r, "proxy_cidrs", "proxyCidrs")?.let { arr ->
                    for (j in 0 until arr.length()) {
                        val v = arr.optString(j, "")
                        if (v.isNotBlank()) cidrs.add(v)
                    }
                }
            }
        }
        return InstanceInfo(running, ipv4, peers, cidrs.distinct(), error)
    }

    private fun extractIpv4(node: JSONObject): String? {
        val inet = firstObject(node, "my_node_info", "myNodeInfo")
            ?.let { firstObject(it, "virtual_ipv4", "virtualIpv4") }
            ?: return null
        val address = firstObject(inet, "address")
        val addr = (address ?: inet).let {
            when {
                it.has("addr") -> it.optLong("addr", -1)
                it.has("address") -> it.optLong("address", -1)
                else -> -1L
            }
        }
        if (addr < 0) return null
        val prefix = inet.optInt("network_length", inet.optInt("networkLength", 24))
        return "${toDotted(addr)}/$prefix"
    }

    private fun toDotted(value: Long): String {
        val v = value and 0xFFFFFFFFL
        return "${(v shr 24) and 0xFF}.${(v shr 16) and 0xFF}.${(v shr 8) and 0xFF}.${v and 0xFF}"
    }

    private fun firstObject(obj: JSONObject, vararg keys: String): JSONObject? {
        for (k in keys) obj.optJSONObject(k)?.let { return it }
        return null
    }

    private fun firstArray(obj: JSONObject, vararg keys: String): JSONArray? {
        for (k in keys) obj.optJSONArray(k)?.let { return it }
        return null
    }

    private fun firstString(obj: JSONObject, vararg keys: String): String? {
        for (k in keys) {
            val v = obj.optString(k, "")
            if (v.isNotBlank()) return v
        }
        return null
    }

    private fun firstObjectWithKey(obj: JSONObject, key: String): JSONObject? {
        val names = obj.keys()
        while (names.hasNext()) {
            val n = names.next()
            if (!n.equals("map", true) && obj.optJSONObject(n)?.has(key) == true) {
                return obj.optJSONObject(n)
            }
        }
        return null
    }
}
