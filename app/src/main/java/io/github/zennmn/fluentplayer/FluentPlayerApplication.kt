package io.github.zennmn.fluentplayer

import android.app.Application
import android.os.Build
import io.github.zennmn.fluentplayer.core.CrashLogStore
import java.io.File

class FluentPlayerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogStore.init(this)
        val processName = currentProcessName()
        val isCrashProcess = processName.endsWith(":crash")
        if (!isCrashProcess) {
            CrashLogStore.consumeSafeResetIfRequested(this)
            CrashLogStore.installGlobalHandler(this)
        }
    }

    private fun currentProcessName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return getProcessName().orEmpty()
        }
        return runCatching {
            File("/proc/self/cmdline").readText().trim('\u0000', ' ', '\n', '\r')
        }.getOrDefault("")
    }
}
