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
