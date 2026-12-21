package com.jaydippatel.liveweather.domain.usecase

import com.jaydippatel.liveweather.flashlightModule.TorchState
import com.jaydippatel.liveweather.flashlightModule.BatteryRepository
import com.jaydippatel.liveweather.flashlightModule.FlashlightRepository
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

class ObserveTorchStateUseCase @Inject constructor(
    private val repository: FlashlightRepository
) {
    operator fun invoke(): Flow<TorchState> = repository.torchState
}

class SetTorchUseCase @Inject constructor(
    private val repository: FlashlightRepository
) {
    suspend operator fun invoke(enabled: Boolean): Result<Unit> = repository.setTorch(enabled)
}

class ObserveBatteryLevelUseCase @Inject constructor(
    private val repository: BatteryRepository
) {
    operator fun invoke(): Flow<Int> = repository.batteryPercent
}

/**
 * Blinks the torch in the international SOS pattern (... --- ...) until the calling coroutine
 * is cancelled. The torch is always switched off again when the signal ends.
 *
 * Returns a failure only if the torch could not be switched (e.g. camera in use).
 */
class RunSosSignalUseCase @Inject constructor(
    private val repository: FlashlightRepository
) {
    suspend operator fun invoke(): Result<Unit> {
        try {
            while (currentCoroutineContext().isActive) {
                for ((on, durationMs) in SOS_PATTERN) {
                    repository.setTorch(on).onFailure { return Result.failure(it) }
                    delay(durationMs)
                }
                delay(WORD_GAP_EXTRA_MS)
            }
            return Result.success(Unit)
        } finally {
            withContext(NonCancellable) { repository.setTorch(false) }
        }
    }

    private companion object {
        const val DOT_MS = 200L
        const val DASH_MS = 600L
        const val SYMBOL_GAP_MS = 200L
        const val LETTER_GAP_MS = 600L
        const val WORD_GAP_EXTRA_MS = 800L // added on top of the last letter gap

        /** (torch on?, duration) steps for one "S O S" sequence. */
        val SOS_PATTERN: List<Pair<Boolean, Long>> = buildList {
            fun letter(vararg symbols: Long) {
                symbols.forEachIndexed { index, symbol ->
                    add(true to symbol)
                    add(false to if (index == symbols.lastIndex) LETTER_GAP_MS else SYMBOL_GAP_MS)
                }
            }
            letter(DOT_MS, DOT_MS, DOT_MS)
            letter(DASH_MS, DASH_MS, DASH_MS)
            letter(DOT_MS, DOT_MS, DOT_MS)
        }
    }
}
