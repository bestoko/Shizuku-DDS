package moe.shizuku.manager.starter

import moe.shizuku.manager.application
import java.io.File

object Starter {

    private val starterFile = File(application.applicationInfo.nativeLibraryDir, "libshizuku.so")

    val file: File
        get() = starterFile

    val userCommand: String = starterFile.absolutePath

    val apkPath: String = application.applicationInfo.sourceDir

    val adbCommand = "adb shell $userCommand"

    val internalCommand = "$userCommand --apk=$apkPath"
}
