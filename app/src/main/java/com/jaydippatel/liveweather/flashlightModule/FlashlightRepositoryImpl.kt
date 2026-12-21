package com.jaydippatel.liveweather.data.repository

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import com.jaydippatel.liveweather.flashlightModule.TorchState
import com.jaydippatel.liveweather.flashlightModule.FlashlightRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

@Singleton
class FlashlightRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context
) : FlashlightRepository {

    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    /** Back camera that has a flash unit, or null if the device has none. */
    private val flashCameraId: String? = findFlashCameraId()

    override val torchState: Flow<TorchState> = callbackFlow {
        val manager = cameraManager
        val cameraId = flashCameraId
        if (manager == null || cameraId == null) {
            trySend(TorchState.UNAVAILABLE)
            awaitClose { }
            return@callbackFlow
        }

        // The callback is invoked right after registration with the current state.
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) {
                if (id == cameraId) trySend(if (enabled) TorchState.ON else TorchState.OFF)
            }

            override fun onTorchModeUnavailable(id: String) {
                if (id == cameraId) trySend(TorchState.UNAVAILABLE)
            }
        }
        manager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        awaitClose { manager.unregisterTorchCallback(callback) }
    }.distinctUntilChanged()

    override suspend fun setTorch(enabled: Boolean): Result<Unit> = runCatching {
        val manager = cameraManager ?: error("Camera service unavailable")
        val cameraId = flashCameraId ?: error("No flashlight on this device")
        manager.setTorchMode(cameraId, enabled)
    }

    private fun findFlashCameraId(): String? = runCatching {
        val manager = cameraManager ?: return@runCatching null
        manager.cameraIdList.firstOrNull { id ->
            val characteristics = manager.getCameraCharacteristics(id)
            characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                characteristics.get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        }
    }.getOrNull()
}
