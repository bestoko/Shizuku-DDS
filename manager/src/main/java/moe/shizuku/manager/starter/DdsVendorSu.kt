package moe.shizuku.manager.starter

import java.io.File

/**
 * The RG DDS firmware ships a setuid-root su at /system/bin/anbernicsu and no /system/bin/su,
 * so the libsu based "root" start can never work there.
 *
 * anbernicsu accepts the same arguments as su ("su [WHO [COMMAND...]]"), so it can launch the
 * starter directly. It only works from a process that may change its credentials: the Android
 * app seccomp policy kills anbernicsu at its setgid call (SIGSYS) unless the process runs as
 * uid 1000, which this build gets through the platform signature and
 * android:sharedUserId="android.uid.system". jni/starter.cpp accepts euid 0 as root mode
 * because anbernicsu raises the effective uid, not the real one.
 */
object DdsVendorSu {

    private val CANDIDATES = arrayOf(
            "/system/bin/anbernicsu",
            "/system/xbin/anbernicsu",
            "/vendor/bin/anbernicsu"
    )

    /** Exit code 128 + SIGSYS: the app seccomp filter stopped the setgid call. */
    const val EXIT_SECCOMP_KILLED = 128 + 31

    val binary: File? = CANDIDATES
            .map { File(it) }
            .firstOrNull { it.isFile && it.canExecute() }

    val isAvailable: Boolean
        get() = binary != null

    /**
     * Run the starter through the vendor su and stream its output. Returns the exit code of the
     * starter, or -1 when the vendor su is missing or could not be started.
     */
    fun startStarter(onLine: ((String) -> Unit)? = null): Int {
        val su = binary ?: return -1
        val process = ProcessBuilder(su.path, "0", Starter.userCommand, "--apk=" + Starter.apkPath)
                .redirectErrorStream(true)
                .start()

        process.inputStream.bufferedReader().use { reader ->
            while (true) {
                val line = reader.readLine() ?: break
                onLine?.invoke(line)
            }
        }

        return process.waitFor()
    }
}
