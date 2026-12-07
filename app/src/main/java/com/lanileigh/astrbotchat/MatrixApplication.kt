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
        matrix = Matrix(
            this,
            MatrixConfiguration(
                roomDisplayNameFallbackProvider = RoomDisplayNameFallbackProviderImpl(),
                // 关闭成员懒加载：默认只同步「发过言」的成员，导致 3 人群只报 2 人，
                // 群聊/私聊判断和成员数都会出错。房间数量很少，全量成员代价可接受。
                syncConfig = SyncConfig(
                    syncFilterParams = SyncFilterParams(
                        lazyLoadMembersForStateEvents = false,
                        lazyLoadMembersForMessageEvents = false,
                    )
                ),
            )
        )
        MatrixHolder.matrix = matrix

        matrix.authenticationService().getLastAuthenticatedSession()?.let { session ->
            MatrixHolder.session = session
            session.open()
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
    }
}

object MatrixHolder {
    lateinit var matrix: Matrix
    @Volatile
    var session: org.matrix.android.sdk.api.session.Session? = null
}
