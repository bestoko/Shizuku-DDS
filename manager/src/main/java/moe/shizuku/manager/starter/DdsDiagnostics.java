package moe.shizuku.manager.starter;

import android.os.Build;
import java.io.File;

final class DdsDiagnostics {
    static boolean isDds() {
        return "RG DDS".equalsIgnoreCase(Build.MODEL.trim());
    }

    static boolean hasVendorTool() {
        return isDds() && new File("/system/bin/anbernicsu").isFile();
    }

    static boolean isBinderFailure(String line) {
        return isDds() && line != null
                && line.contains("fatal: the su you are using does not allow app")
                && line.contains("with binder");
    }
}
