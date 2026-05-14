package com.willb.batteryhealth.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import com.willb.batteryhealth.BuildConfig
import com.willb.batteryhealth.data.SamsungBatteryDetails
import com.willb.batteryhealth.data.SamsungBatteryParser
import com.willb.batteryhealth.data.ShizukuState
import com.willb.batteryhealth.data.ShizukuStatus
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

class ShizukuManager(
    private val context: Context,
) {

    private val appContext = context.applicationContext
    private val listenersRegistered = AtomicBoolean(false)
    private val binderReady = AtomicBoolean(false)
    private val permissionDenied = AtomicBoolean(false)
    private var requestCode = 901

    private val _status = MutableStateFlow(computeStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        binderReady.set(true)
        permissionDenied.set(false)
        _status.value = computeStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        binderReady.set(false)
        _status.value = computeStatus()
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { code, result ->
        if (code != requestCode) return@OnRequestPermissionResultListener
        permissionDenied.set(result != PackageManager.PERMISSION_GRANTED)
        _status.value = computeStatus()
        pendingPermissionContinuation?.resume(result == PackageManager.PERMISSION_GRANTED)
        pendingPermissionContinuation = null
    }

    @Volatile
    private var pendingPermissionContinuation: CancellableContinuation<Boolean>? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            privilegedService = IPrivilegedBatteryService.Stub.asInterface(service)
            pendingServiceContinuation?.resume(privilegedService != null)
            pendingServiceContinuation = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            privilegedService = null
        }
    }

    @Volatile
    private var privilegedService: IPrivilegedBatteryService? = null

    @Volatile
    private var pendingServiceContinuation: CancellableContinuation<Boolean>? = null

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(BuildConfig.APPLICATION_ID, PrivilegedBatteryUserService::class.java.name),
    )
        .daemon(false)
        .processNameSuffix("battery")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    fun start() {
        if (listenersRegistered.compareAndSet(false, true)) {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionListener)
        }
        _status.value = computeStatus()
    }

    fun stop() {
        if (listenersRegistered.compareAndSet(true, false)) {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        }
    }

    fun shutdown() {
        runCatching {
            privilegedService?.destroy()
        }
        runCatching {
            if (binderReady.get()) {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
            }
        }
        privilegedService = null
        runCatching {
            pendingServiceContinuation?.resume(false)
        }
        pendingServiceContinuation = null
    }

    fun currentStatus(): ShizukuStatus = computeStatus()

    suspend fun requestPermissionIfNeeded(): Boolean {
        if (!isShizukuInstalled()) {
            _status.value = computeStatus()
            return false
        }
        if (!binderReady.get()) {
            _status.value = computeStatus()
            return false
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            permissionDenied.set(false)
            _status.value = computeStatus()
            return true
        }
        if (Shizuku.shouldShowRequestPermissionRationale()) {
            permissionDenied.set(true)
            _status.value = computeStatus()
            return false
        }
        return suspendCancellableCoroutine { continuation ->
            pendingPermissionContinuation = continuation
            Shizuku.requestPermission(requestCode)
            continuation.invokeOnCancellation {
                pendingPermissionContinuation = null
            }
        }
    }

    suspend fun readSamsungBatteryDetails(): SamsungBatteryDetails? = withContext(Dispatchers.IO) {
        if (!requestPermissionIfNeeded()) {
            return@withContext null
        }
        val service = ensureBoundService() ?: return@withContext null
        return@withContext try {
            val result = service.readBatteryDetails()
            val dump = result.getString(KEY_DUMPSYS).orEmpty()
            val sysfs = result.getString(KEY_SYSFS_SUMMARY)
            SamsungBatteryParser.parse(dump = dump, sysfsSummary = sysfs)
        } catch (_: Throwable) {
            _status.value = ShizukuStatus(
                state = ShizukuState.ERROR,
                title = "Shizuku error",
                detail = "The privileged battery read failed. Refresh after restarting Shizuku.",
            )
            null
        }
    }

    private suspend fun ensureBoundService(): IPrivilegedBatteryService? {
        privilegedService?.let { return it }
        val bound = withTimeoutOrNull(5_000) {
            suspendCancellableCoroutine { continuation ->
                pendingServiceContinuation = continuation
                try {
                    Shizuku.bindUserService(userServiceArgs, serviceConnection)
                } catch (_: Throwable) {
                    pendingServiceContinuation = null
                    continuation.resume(false)
                }
                continuation.invokeOnCancellation {
                    pendingServiceContinuation = null
                }
            }
        } ?: false
        if (!bound) {
            _status.value = ShizukuStatus(
                state = ShizukuState.ERROR,
                title = "Shizuku user service failed",
                detail = "The privileged worker did not connect. Try refreshing again or restarting Shizuku.",
            )
        }
        return if (bound) privilegedService else null
    }

    private fun isShizukuInstalled(): Boolean {
        return try {
            val flags = if (Build.VERSION.SDK_INT >= 33) {
                PackageManager.PackageInfoFlags.of(0)
            } else {
                null
            }
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.packageManager.getPackageInfo("moe.shizuku.privileged.api", flags!!)
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun computeStatus(): ShizukuStatus {
        if (!isShizukuInstalled()) {
            return ShizukuStatus(
                state = ShizukuState.NOT_INSTALLED,
                title = "Shizuku not installed",
                detail = "Install Shizuku, then start it before refreshing this screen.",
            )
        }
        if (!binderReady.get()) {
            return ShizukuStatus(
                state = ShizukuState.NOT_RUNNING,
                title = "Shizuku not running",
                detail = "Start Shizuku from wireless debugging or a computer, then come back here.",
            )
        }
        return try {
            when {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuStatus(
                    state = ShizukuState.READY,
                    title = "Shizuku ready",
                    detail = "Privileged Samsung battery details can be read now.",
                )

                permissionDenied.get() || Shizuku.shouldShowRequestPermissionRationale() -> ShizukuStatus(
                    state = ShizukuState.PERMISSION_DENIED,
                    title = "Shizuku permission denied",
                    detail = "Grant Shizuku permission to read Samsung battery details.",
                )

                else -> ShizukuStatus(
                    state = ShizukuState.PERMISSION_REQUIRED,
                    title = "Shizuku permission required",
                    detail = "Refresh once to trigger the Shizuku permission prompt.",
                )
            }
        } catch (_: Throwable) {
            ShizukuStatus(
                state = ShizukuState.ERROR,
                title = "Shizuku error",
                detail = "The Shizuku binder is present but the app could not talk to it cleanly.",
            )
        }
    }

    companion object {
        const val KEY_DUMPSYS = "dumpsys"
        const val KEY_SYSFS_SUMMARY = "sysfsSummary"
    }
}
