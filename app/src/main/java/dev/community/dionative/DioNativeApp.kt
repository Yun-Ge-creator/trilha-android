package dev.community.dionative

import android.app.Application
import dev.community.dionative.core.AppContainer

class DioNativeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
