package com.jaydippatel.liveweather.flashlightModule

import kotlinx.coroutines.flow.Flow

interface FlashlightRepository {

    /** Live torch state; also reflects changes made by other apps or the system quick tile. */
    val torchState: Flow<TorchState>

    suspend fun setTorch(enabled: Boolean): Result<Unit>
}
