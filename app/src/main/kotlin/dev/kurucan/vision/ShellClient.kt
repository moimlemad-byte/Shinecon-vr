package dev.kurucan.vision

import android.content.Context

/**
 * No privileged shell bridge is used in this build.
 * External apps are launched on the phone display by VrActivity.launchOnPhone().
 */
class ShellClient(context: Context, private val onReady: () -> Unit, private val onLost: () -> Unit) {
    val service: IShellService? = null

    fun bind() = Unit
    fun unbind() = Unit

    inline fun <T> call(block: (IShellService) -> T): T? = null
}
