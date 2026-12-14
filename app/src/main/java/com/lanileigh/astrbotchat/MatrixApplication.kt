package com.lanileigh.astrbotchat

import android.app.Application
import com.lanileigh.astrbotchat.settings.AccountStore
import com.lanileigh.astrbotchat.settings.SavedAccount
import org.matrix.android.sdk.api.Matrix
import org.matrix.android.sdk.api.MatrixConfiguration
import org.matrix.android.sdk.api.SyncConfig
import org.matrix.android.sdk.api.session.sync.filter.SyncFilterParams

class MatrixApplication : Application() {

    lateinit var matrix: Matrix
        private set

    override fun onCreate() {
        super.onCreate()
        // Matrix SDK 构造必须发生在主线程：SDK 内部（Realm / 加密模块 / 状态机）
        // 会往主线程 Looper 投递初始化任务并等待，放到后台线程会在部分 ROM
        // （实测华为 EMUI 10 / TEL-AN10）上死锁，表现为开屏后一直转圈。
        // 构造本身很快（实测 1~2s），真正慢的是下面的会话恢复，那部分才放后台。
        matrix = runCatching {
            Matrix(
                this,
                MatrixConfiguration(
                    roomDisplayNameFallbackProvider = RoomDisplayNameFallbackProviderImpl(),
                    // 保持 SDK 默认的成员懒加载（群判定用 m.room.name，不需要全量成员）。
                )
            )
        }.getOrElse { e ->
            android.util.Log.e("BOOT", "Matrix init failed", e)
            MatrixHolder.bootDone = true   // 避免永远停在等待页
            throw e
        }
        MatrixHolder.matrix = matrix
        MatrixHolder.matrixReady = true

        // 会话恢复（读库、打开房间、启动同步）仍然很重，放后台；
        // 开屏动画先跑，结束后再进主界面。
        Thread({
            runCatching {
                val session = matrix.authenticationService().getLastAuthenticatedSession()
                // 注意：这里绝不能用 `?: return@Thread` —— 那是非局部返回，
                // 会跳过下面的 bootDone 置位，导致「首次安装 / 未登录」时永远停在等待页。
                if (session != null) {
                    session.open()
                    MatrixHolder.session = session
                    session.syncService().startSync(true)
                    // 兼容旧版本：若账号列表为空，把当前 session 补进去
                    val store = AccountStore(this)
                    val cp = session.sessionParams.credentials
                    if (store.get(cp.userId) == null) {
                        store.save(
                            SavedAccount(
                                userId = cp.userId,
                                homeserver = session.sessionParams.homeServerUrl,
                                accessToken = cp.accessToken,
                                deviceId = cp.deviceId,
                                lastActiveAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }.onFailure { android.util.Log.e("BOOT", "session restore failed", it) }
            MatrixHolder.bootDone = true
        }, "matrix-boot").apply { isDaemon = true }.start()
    }
}

object MatrixHolder {
    @Volatile
    private var _matrix: Matrix? = null

    /** SDK 实例是否已构造完成。 */
    @Volatile
    var matrixReady: Boolean = false
        internal set

    @Volatile
    var session: org.matrix.android.sdk.api.session.Session? = null

    /** 后台初始化是否已完成（有 session 或确认未登录）。 */
    @Volatile
    var bootDone: Boolean = false

    /** 已就绪的 Matrix 实例；未就绪时抛异常，避免静默拿到半初始化对象。 */
    var matrix: Matrix
        get() = _matrix ?: error("Matrix 尚未初始化完成")
        internal set(value) {
            _matrix = value
        }

    /** 等待 SDK 就绪（后台构造完成）。 */
    suspend fun awaitMatrix(timeoutMs: Long = 20_000): Matrix {
        val start = System.currentTimeMillis()
        while (_matrix == null) {
            if (System.currentTimeMillis() - start > timeoutMs) {
                error("Matrix 初始化超时")
            }
            kotlinx.coroutines.delay(50)
        }
        return _matrix!!
    }
}
