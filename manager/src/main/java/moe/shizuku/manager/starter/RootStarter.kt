package moe.shizuku.manager.starter

import android.os.Process
import android.os.SystemClock
import com.topjohnwu.superuser.Shell
import rikka.shizuku.Shizuku

object RootStarter {
    // Both boot broadcasts run on separate workers. The native starter exits before Binder
    // is available. Serialize the decision and allow a retry if launch actually fails.
    private var pendingUntil = 0L

    @Synchronized
    fun start(force: Boolean, log: (String) -> Unit): Int? {
        if (!force && (Shizuku.pingBinder() || SystemClock.elapsedRealtime() < pendingUntil)) {
            log("Root start skipped: already running or starting")
            return 0
        }
        val root = try {
            Shell.getShell().isRoot.also { if (!it) Shell.getCachedShell()?.close() }
        } catch (e: Exception) {
            log("Root shell unavailable: $e")
            false
        }
        val code = try {
            when {
                root -> {
                    log("Starting via standard su")
                    val result = Shell.cmd(Starter.internalCommand).exec()
                    result.out.forEach(log)
                    result.code
                }
                !DdsVendorSu.isAvailable -> return null
                Process.myUid() >= Process.FIRST_APPLICATION_UID -> {
                    // On stock DDS the app sandbox blocks setgid. Only Control Center can
                    // run the vendor script. Never launch a second server after a su error.
                    log("Use Shizuku.sh from Control Center (anbernicsu)")
                    return null
                }
                else -> {
                    log("Starting via anbernicsu")
                    DdsVendorSu.startStarter(log)
                }
            }
        } catch (e: Exception) {
            log("Starter failed: $e")
            return -1
        }
        if (code == 0) pendingUntil = SystemClock.elapsedRealtime() + 10_000L
        return code
    }
}
