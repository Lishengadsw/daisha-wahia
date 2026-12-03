package com.lanileigh.astrbotchat

import android.app.Application
import org.matrix.android.sdk.api.Matrix
import org.matrix.android.sdk.api.MatrixConfiguration

class MatrixApplication : Application() {

    lateinit var matrix: Matrix
        private set

    override fun onCreate() {
        super.onCreate()
        matrix = Matrix(
            this,
            MatrixConfiguration(
                roomDisplayNameFallbackProvider = RoomDisplayNameFallbackProviderImpl()
            )
        )
        MatrixHolder.matrix = matrix

        matrix.authenticationService().getLastAuthenticatedSession()?.let { session ->
            MatrixHolder.session = session
            session.open()
            session.syncService().startSync(true)
        }
    }
}

object MatrixHolder {
    lateinit var matrix: Matrix
    @Volatile
    var session: org.matrix.android.sdk.api.session.Session? = null
}
