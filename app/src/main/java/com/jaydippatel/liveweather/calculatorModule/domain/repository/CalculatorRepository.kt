package com.jaydippatel.liveweather.calculatorModule.domain.repository

import com.jaydippatel.liveweather.calculatorModule.data.model.CalculatorHistoryEntity
import kotlinx.coroutines.flow.Flow

interface CalculatorRepository {
    fun getAllHistory(): Flow<List<CalculatorHistoryEntity>>
    suspend fun insertHistory(expression: String, result: String): Long
    suspend fun deleteHistoryItem(entity: CalculatorHistoryEntity)
    suspend fun clearAllHistory()
}
