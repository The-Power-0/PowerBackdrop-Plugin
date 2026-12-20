package com.power.powerbackdrop

import android.content.Context
import android.os.Binder
import android.os.Process

/** Arc must access the wallpaper content URI without a URI-grant handshake.
 * Restrict binder and file reads to Arc Launcher and our own process. */
internal fun allowedCaller(context: Context): Boolean {
    val uid = Binder.getCallingUid()
    if (uid == Process.myUid()) return true
    val packages = context.packageManager.getPackagesForUid(uid) ?: return false
    return packages.any { it == "com.omeda.arc" || it == "com.omeda.arc.debug" }
}
