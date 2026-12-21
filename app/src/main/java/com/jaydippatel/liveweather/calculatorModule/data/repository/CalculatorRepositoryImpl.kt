package com.jaydippatel.liveweather.calculatorModule.data.repository

import com.jaydippatel.liveweather.calculatorModule.data.dao.CalculatorHistoryDao
import com.jaydippatel.liveweather.calculatorModule.data.model.CalculatorHistoryEntity
import com.jaydippatel.liveweather.calculatorModule.domain.repository.CalculatorRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalculatorRepositoryImpl @Inject constructor(
    private val historyDao: CalculatorHistoryDao
) : CalculatorRepository {

    override fun getAllHistory(): Flow<List<CalculatorHistoryEntity>> {
        return historyDao.getAllHistory()
    }

    override suspend fun insertHistory(expression: String, result: String): Long {
        val entity = CalculatorHistoryEntity(expression = expression, result = result)
        return historyDao.insert(entity)
    }

    override suspend fun deleteHistoryItem(entity: CalculatorHistoryEntity) {
        historyDao.delete(entity)
    }

    override suspend fun clearAllHistory() {
        historyDao.clearAll()
    }
}
