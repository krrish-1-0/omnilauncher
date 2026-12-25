package com.omnilauncher.app.core.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.MediaStore
import android.provider.Settings
import com.omnilauncher.app.core.platform.ActionResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class TorchState {
    OFF,
    ON,
    UNAVAILABLE,
    UNSUPPORTED,
    ERROR
}

/**
 * Read-only hardware telemetry snapshot. Nullable values represent unavailable readings
 * rather than fabricated defaults.
 */
data class DeviceTelemetrySnapshot(
    val batteryPercent: Int? = null,
    val batteryTempC: Float? = null,
    val batteryVoltageMv: Int? = null,
    val isCharging: Boolean = false,
    val chargeSource: String = "Unavailable",
    val ramUsedGb: Float? = null,
    val ramTotalGb: Float? = null,
    val ramPercent: Float? = null,
    val storageUsedGb: Float? = null,
    val storageTotalGb: Float? = null,
    val storagePercent: Float? = null,
    val mediaVolume: Int = 0,
    val mediaMaxVolume: Int = 15,
    val ringVolume: Int = 0,
    val ringMaxVolume: Int = 7,
    val alarmVolume: Int = 0,
    val alarmMaxVolume: Int = 7
)

/**
 * Single source of truth for Android hardware controls & system settings panels (API 26–35 safe).
 * - Flashlight via CameraManager.setTorchMode + TorchCallback using a verified flash-capable camera.
 * - Volume sliders via AudioManager.
 * - Android-managed panels for Internet/Wi-Fi, Bluetooth, Display, Battery, and Sound.
 * - Read-only telemetry via BatteryManager, StatFs, and ActivityManager.
 */
@Singleton
class DeviceControlManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    private val _torchState = MutableStateFlow(TorchState.UNAVAILABLE)
    val torchState: StateFlow<TorchState> = _torchState.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _torchAvailable = MutableStateFlow(false)
    val torchAvailable: StateFlow<Boolean> = _torchAvailable.asStateFlow()

    private var rearFlashCameraId: String? = null
    private var torchCallbackRegistered = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == rearFlashCameraId) {
                _torchEnabled.value = enabled
                _torchAvailable.value = true
                _torchState.value = if (enabled) TorchState.ON else TorchState.OFF
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == rearFlashCameraId) {
                _torchEnabled.value = false
                _torchAvailable.value = false
                _torchState.value = TorchState.UNAVAILABLE
            }
        }
    }

    init {
        rearFlashCameraId = findFlashCapableCameraId()
        if (rearFlashCameraId == null) {
            _torchAvailable.value = false
            _torchState.value = TorchState.UNSUPPORTED
        } else {
            _torchAvailable.value = true
            _torchState.value = TorchState.OFF
            registerTorchObserver()
        }
    }

    private fun findFlashCapableCameraId(): String? = runCatching {
        val cm = cameraManager ?: return@runCatching null
        val ids = cm.cameraIdList
        var fallbackFlashId: String? = null
        for (id in ids) {
            val chars = cm.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            if (!hasFlash) continue
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                return@runCatching id
            }
            if (fallbackFlashId == null) fallbackFlashId = id
        }
        fallbackFlashId
    }.getOrNull()

    fun registerTorchObserver() {
        if (torchCallbackRegistered) return
        val cm = cameraManager ?: return
        runCatching {
            cm.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
            torchCallbackRegistered = true
        }
    }

    fun unregisterTorchObserver() {
        if (!torchCallbackRegistered) return
        val cm = cameraManager ?: return
        runCatching {
            cm.unregisterTorchCallback(torchCallback)
            torchCallbackRegistered = false
        }
    }

    /**
     * Toggles the verified flash-capable camera torch and returns a typed [ActionResult].
     * Relies on [TorchCallback] to confirm real hardware state rather than assuming success.
     */
    fun toggleFlashlightResult(): ActionResult<Boolean> {
        val cm = cameraManager
            ?: return ActionResult.UnsupportedDevice("Camera service unavailable on this device.")
        val id = rearFlashCameraId ?: findFlashCapableCameraId()?.also { rearFlashCameraId = it }
            ?: run {
                _torchAvailable.value = false
                _torchState.value = TorchState.UNSUPPORTED
                return ActionResult.UnsupportedDevice("No flash-capable camera found on this device.")
            }
        if (_torchState.value == TorchState.UNAVAILABLE) {
            return ActionResult.Unavailable("Flashlight is currently in use by another app.")
        }
        val targetState = !_torchEnabled.value
        return runCatching {
            cm.setTorchMode(id, targetState)
            ActionResult.Success(targetState)
        }.getOrElse { err ->
            _torchState.value = TorchState.ERROR
            ActionResult.Failed(err.message ?: "Unable to change flashlight state.", err)
        }
    }

    /** Compatibility wrapper for callers expecting a simple Boolean. */
    fun toggleFlashlight(): Boolean = toggleFlashlightResult() is ActionResult.Success

    fun setStreamVolume(streamType: Int, value: Int): ActionResult<Int> {
        val am = audioManager ?: return ActionResult.Unavailable("Audio service unavailable.")
        return runCatching {
            val max = am.getStreamMaxVolume(streamType).coerceAtLeast(1)
            val clamped = value.coerceIn(0, max)
            am.setStreamVolume(streamType, clamped, 0)
            ActionResult.Success(clamped)
        }.getOrElse { err ->
            ActionResult.Failed(err.message ?: "Unable to adjust volume.", err)
        }
    }

    fun readTelemetry(): DeviceTelemetrySnapshot {
        // 1. Sticky Battery Broadcast (null when unavailable, never fabricated 100%)
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else null
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val batteryTempC = if (tempTenths != Int.MIN_VALUE && tempTenths > 0) tempTenths / 10f else null
        val voltageMvRaw = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val batteryVoltageMv = if (voltageMvRaw > 0) voltageMvRaw else null
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val chargeSource = when {
            batteryPct == null -> "Unavailable"
            plugged == BatteryManager.BATTERY_PLUGGED_AC -> "AC Power"
            plugged == BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            isCharging -> "Charging"
            else -> "On battery"
        }

        // 2. Read-only RAM estimate via ActivityManager.MemoryInfo
        var ramUsed: Float? = null
        var ramTotal: Float? = null
        var ramPct: Float? = null
        runCatching {
            val am = activityManager ?: return@runCatching
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            if (memInfo.totalMem > 0L) {
                val totalB = memInfo.totalMem
                val usedB = (totalB - memInfo.availMem).coerceAtLeast(0L)
                ramTotal = totalB / (1024f * 1024f * 1024f)
                ramUsed = usedB / (1024f * 1024f * 1024f)
                ramPct = (usedB.toFloat() / totalB.toFloat()).coerceIn(0f, 1f)
            }
        }

        // 3. Read-only Internal Storage estimate via StatFs
        var storageUsed: Float? = null
        var storageTotal: Float? = null
        var storagePct: Float? = null
        runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            if (stat.totalBytes > 0L) {
                val totalB = stat.totalBytes
                val availB = stat.availableBytes.coerceAtLeast(0L)
                val usedB = (totalB - availB).coerceAtLeast(0L)
                storageTotal = totalB / (1024f * 1024f * 1024f)
                storageUsed = usedB / (1024f * 1024f * 1024f)
                storagePct = (usedB.toFloat() / totalB.toFloat()).coerceIn(0f, 1f)
            }
        }

        // 4. Audio Stream Volumes
        val am = audioManager
        val mediaVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0 }.getOrDefault(0)
        val mediaMax = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }.getOrDefault(15).coerceAtLeast(1)
        val ringVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_RING) ?: 0 }.getOrDefault(0)
        val ringMax = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_RING) ?: 7 }.getOrDefault(7).coerceAtLeast(1)
        val alarmVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_ALARM) ?: 0 }.getOrDefault(0)
        val alarmMax = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_ALARM) ?: 7 }.getOrDefault(7).coerceAtLeast(1)

        return DeviceTelemetrySnapshot(
            batteryPercent = batteryPct,
            batteryTempC = batteryTempC,
            batteryVoltageMv = batteryVoltageMv,
            isCharging = isCharging,
            chargeSource = chargeSource,
            ramUsedGb = ramUsed,
            ramTotalGb = ramTotal,
            ramPercent = ramPct,
            storageUsedGb = storageUsed,
            storageTotalGb = storageTotal,
            storagePercent = storagePct,
            mediaVolume = mediaVol,
            mediaMaxVolume = mediaMax,
            ringVolume = ringVol,
            ringMaxVolume = ringMax,
            alarmVolume = alarmVol,
            alarmMaxVolume = alarmMax
        )
    }

    fun openInternetPanel(): ActionResult<Unit> {
        val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        return launchWithFallback(panelIntent, Intent(Settings.ACTION_WIFI_SETTINGS))
    }

    fun openVolumePanel(): ActionResult<Unit> {
        val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_VOLUME)
        } else {
            Intent(Settings.ACTION_SOUND_SETTINGS)
        }
        return launchWithFallback(panelIntent, Intent(Settings.ACTION_SOUND_SETTINGS))
    }

    fun openBluetoothSettings(): ActionResult<Unit> = launchSettingsAction(Settings.ACTION_BLUETOOTH_SETTINGS)
    fun openDisplaySettings(): ActionResult<Unit> = launchSettingsAction(Settings.ACTION_DISPLAY_SETTINGS)
    fun openBatterySettings(): ActionResult<Unit> = launchSettingsAction(Intent.ACTION_POWER_USAGE_SUMMARY)
    fun openSoundSettings(): ActionResult<Unit> = launchSettingsAction(Settings.ACTION_SOUND_SETTINGS)
    fun openSystemSettings(): ActionResult<Unit> = launchSettingsAction(Settings.ACTION_SETTINGS)

    fun openCamera(): ActionResult<Unit> = launchWithFallback(
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        Intent(MediaStore.ACTION_IMAGE_CAPTURE)
    )

    private fun launchSettingsAction(action: String): ActionResult<Unit> =
        launchWithFallback(Intent(action), Intent(Settings.ACTION_SETTINGS))

    private fun launchWithFallback(primary: Intent, fallback: Intent): ActionResult<Unit> {
        primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(primary)
            ActionResult.Success(Unit)
        }.recoverCatching {
            context.startActivity(fallback)
            ActionResult.Success(Unit)
        }.getOrElse { err ->
            ActionResult.Failed(err.message ?: "Unable to open Android settings panel.", err)
        }
    }
}
