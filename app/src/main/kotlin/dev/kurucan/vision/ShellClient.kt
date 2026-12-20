package dev.kurucan.vision

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import rikka.shizuku.Shizuku

/** Shizuku state and the connection to the shell service. */
class ShellClient(
    private val context: Context,
    private val onReady: () -> Unit,
    private val onLost: () -> Unit,
) {
    enum class State { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, READY }

    @Volatile
    var service: IShellService? = null
        private set
    private var closing = false

    private val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellService::class.java.name))
        .daemon(false)
        .processNameSuffix("shell")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = IShellService.Stub.asInterface(binder)
            if (service != null) onReady()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            if (!closing) onLost()
        }
    }

    fun bind() {
        if (!closing && service == null && state(context) == State.READY) Shizuku.bindUserService(args, connection)
    }

    /** Also kills the service process; nothing is left running in the background. */
    fun unbind() {
        closing = true
        if (Shizuku.pingBinder()) runCatching { Shizuku.unbindUserService(args, connection, true) }
        service = null
    }

    /** Returns null if the service is missing or has died. */
    inline fun <T> call(block: (IShellService) -> T): T? {
        val s = service ?: return null
        return try {
            block(s)
        } catch (e: RemoteException) {
            Log.w("Vision", "shell", e)
            null
        }
    }

    companion object {
        const val SHIZUKU = "moe.shizuku.privileged.api"

        fun isReady() = Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

        fun state(context: Context): State = when {
            Shizuku.pingBinder() ->
                if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) State.READY else State.NO_PERMISSION
            runCatching { context.packageManager.getPackageInfo(SHIZUKU, 0) }.isSuccess -> State.NOT_RUNNING
            else -> State.NOT_INSTALLED
        }
    }
}
