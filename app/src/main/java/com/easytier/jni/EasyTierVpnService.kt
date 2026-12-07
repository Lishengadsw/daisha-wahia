package com.easytier.jni

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 持有 EasyTier 的 TUN 接口。
 *
 * 由 [com.lanileigh.astrbotchat.easytier.EasyTierController] 启动：控制器先把 EasyTier
 * 网络实例跑起来，拿到虚拟 IP 与需要代理的 CIDR，再启动本服务建立 TUN 并回填 fd。
 */
class EasyTierVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)
    private var instanceName: String? = null

    companion object {
        private const val TAG = "EasyTierVpn"
        const val ACTION_START = "com.easytier.jni.START"
        const val ACTION_STOP = "com.easytier.jni.STOP"
        const val EXTRA_IPV4 = "ipv4_address"
        const val EXTRA_CIDRS = "proxy_cidrs"
        const val EXTRA_INSTANCE = "instance_name"

        private const val CHANNEL_ID = "easytier_vpn"
        private const val NOTIFICATION_ID = 4101
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "服务已创建")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
            stopSelf()
            return START_NOT_STICKY
        }

        val ipv4 = intent?.getStringExtra(EXTRA_IPV4)
        val cidrs = intent?.getStringArrayListExtra(EXTRA_CIDRS) ?: arrayListOf()
        instanceName = intent?.getStringExtra(EXTRA_INSTANCE)

        if (ipv4.isNullOrBlank() || instanceName.isNullOrBlank()) {
            Log.e(TAG, "缺少参数 ipv4=$ipv4 instance=$instanceName")
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely()
        if (running.get() && vpnInterface != null) {
            Log.d(TAG, "TUN 已存在，仅更新路由")
            return START_STICKY
        }

        return try {
            establish(ipv4, cidrs, instanceName!!)
            START_STICKY
        } catch (t: Throwable) {
            Log.e(TAG, "建立 TUN 失败", t)
            stopSelf()
            START_NOT_STICKY
        }
    }

    private fun establish(ipv4Cidr: String, cidrs: List<String>, instance: String) {
        val (ip, prefix) = splitCidr(ipv4Cidr, defaultPrefix = 24)

        val builder = Builder()
            .setSession("黛莎网络")
            .setMtu(1420)
            .addAddress(ip, prefix)

        // 显式把本应用纳入隧道：Android 7 上 VpnService 默认让宿主进程的流量绕过 VPN，
        // 导致 App 内 HTTP 请求到不了 homeserver（实测 connect timed out，而 shell 层正常）。
        // EasyTier 连接远端节点用公网地址，不在代理网段内，因此不会形成回环。
        runCatching { builder.addAllowedApplication(packageName) }
            .onFailure { Log.w(TAG, "addAllowedApplication 失败: ${it.message}") }

        var routeCount = 0
        cidrs.distinct().forEach { cidr ->
            val parsed = runCatching { splitCidr(cidr, 32) }.getOrNull()
            if (parsed != null) {
                runCatching { builder.addRoute(parsed.first, parsed.second) }
                    .onSuccess { routeCount++ }
                    .onFailure { Log.w(TAG, "添加路由失败 $cidr: ${it.message}") }
            } else {
                Log.w(TAG, "忽略非法 CIDR: $cidr")
            }
        }
        if (routeCount == 0) {
            Log.w(TAG, "没有任何代理路由，退回默认网段")
            builder.addRoute("10.200.200.0", 24)
            builder.addRoute("10.144.144.0", 24)
        }

        val pfd = builder.establish()
            ?: throw IllegalStateException("establish() 返回 null，检查是否已授权 VPN")

        vpnInterface = pfd
        val rc = EasyTierJNI.setTunFd(instance, pfd.fd)
        if (rc != 0) {
            Log.e(TAG, "setTunFd 失败 rc=$rc err=${EasyTierJNI.getLastError()}")
            pfd.close()
            vpnInterface = null
            throw IllegalStateException("setTunFd 失败: ${EasyTierJNI.getLastError()}")
        }

        running.set(true)
        Log.i(TAG, "TUN 已就绪 ip=$ip/$prefix routes=$routeCount fd=${pfd.fd}")
    }

    private fun splitCidr(value: String, defaultPrefix: Int): Pair<String, Int> {
        val trimmed = value.trim()
        if (!trimmed.contains("/")) return trimmed to defaultPrefix
        val parts = trimmed.split("/")
        return parts[0] to parts[1].toInt()
    }

    private fun startForegroundSafely() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = getSystemService(NotificationManager::class.java)
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    manager.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID, "黛莎网络", NotificationManager.IMPORTANCE_LOW)
                    )
                }
            }
            startForeground(NOTIFICATION_ID, buildNotification())
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground 失败: ${t.message}")
        }
    }

    private fun buildNotification(): Notification {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        val pending = launch?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        builder.setContentTitle("黛莎网络已连接")
            .setContentText("黛莎网络正在运行")
            .setSmallIcon(com.lanileigh.astrbotchat.R.mipmap.ic_launcher)
            .setOngoing(true)
        pending?.let { builder.setContentIntent(it) }
        return builder.build()
    }

    private fun stopTunnel() {
        if (!running.compareAndSet(true, false) && vpnInterface == null) return
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        instanceName?.let { runCatching { EasyTierJNI.deleteNetworkInstance(it) } }
        Log.i(TAG, "TUN 已关闭")
    }

    override fun onRevoke() {
        Log.w(TAG, "VPN 授权被系统回收")
        stopTunnel()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
        Log.d(TAG, "服务已销毁")
    }
}
