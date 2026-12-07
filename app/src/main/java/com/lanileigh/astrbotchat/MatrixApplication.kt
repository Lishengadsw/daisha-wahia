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
        // 整个 SDK 初始化（Matrix 构造 + 会话恢复 + 打开数据库 + 启动同步）统一放后台。
        // 实测 Matrix 构造本身就要约 2.6 秒，放在主线程会把首帧拖到几秒之后，
        // 用户看到的就是"启动停顿一会才出现开屏动画"。
        // 开屏动画不依赖 SDK，先让它独占首帧。
        Thread({
            runCatching {
                val m = Matrix(
                    this,
                    MatrixConfiguration(
                        roomDisplayNameFallbackProvider = RoomDisplayNameFallbackProviderImpl(),
                        // 保持 SDK 默认的成员懒加载。
                        // 此前为修正群判断关闭了懒加载，导致首次启动要加载所有房间的全部成员，
                        // 冷启动被拖到近 10 秒。现在群/私聊判定已改用 m.room.name，
                        // 不再依赖成员数，因此恢复懒加载以换取启动速度。
                    )
                )
                MatrixHolder.matrix = m
                matrix = m
                MatrixHolder.matrixReady = true

                val session = m.authenticationService().getLastAuthenticatedSession()
                    ?: return@Thread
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
