package moe.shizuku.manager.starter

import java.io.File

/**
 * The RG DDS firmware ships a setuid-root su at /system/bin/anbernicsu and no /system/bin/su,
 * so the libsu based "root" start can never work there.
 *
 * anbernicsu accepts the same arguments as su ("su [WHO [COMMAND...]]"), so it can launch the
 * starter directly. Because it is only executed, not setuid()-ed into, the started process keeps
 * the caller's uid and SELinux domain and only gains euid 0; jni/starter.cpp accepts euid 0 as
 * root mode for that reason.
 */
object DdsVendorSu {

    private val CANDIDATES = arrayOf(
            "/system/bin/anbernicsu",
            "/system/xbin/anbernicsu",
            "/vendor/bin/anbernicsu"
    )

    val binary: File? = CANDIDATES
            .map { File(it) }
            .firstOrNull { it.isFile && it.canExecute() }

    val isAvailable: Boolean
        get() = binary != null
}
