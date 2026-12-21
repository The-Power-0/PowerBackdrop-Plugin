package com.power.powerbackdrop

import android.content.Context
import android.os.Binder
import android.os.Process

/** The launcher must access the wallpaper content URI without a URI-grant handshake.
 * Restrict binder and file reads to Arc Launcher, PowerLauncher and our own process. */
private val SUPPORTED_LAUNCHERS = setOf(
    "com.omeda.arc", "com.omeda.arc.debug",
    "com.power.powerlauncher", "com.power.powerlauncher.debug",
)

internal fun allowedCaller(context: Context): Boolean {
    val uid = Binder.getCallingUid()
    if (uid == Process.myUid()) return true
    val packages = context.packageManager.getPackagesForUid(uid) ?: return false
    return packages.any { it in SUPPORTED_LAUNCHERS }
}


/** Older Arc and PowerLauncher versions still receive only a static poster. */
internal fun nativeVideoCaller(context: Context, minimum: Int = 903): Boolean {
    val packages = context.packageManager.getPackagesForUid(Binder.getCallingUid()) ?: return false
    return packages.any { pkg ->
        pkg in setOf("com.power.powerlauncher", "com.power.powerlauncher.debug") &&
            try { context.packageManager.getPackageInfo(pkg, 0).versionCode >= minimum } catch (_: Exception) { false }
    }
}
