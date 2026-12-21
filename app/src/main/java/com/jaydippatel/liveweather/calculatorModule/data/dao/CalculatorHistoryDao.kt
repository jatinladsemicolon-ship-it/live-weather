package com.jaydippatel.liveweather.calculatorModule.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaydippatel.liveweather.calculatorModule.data.model.CalculatorHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CalculatorHistoryDao {

    @Query("SELECT * FROM calculator_history ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<CalculatorHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CalculatorHistoryEntity): Long

    @Delete
    suspend fun delete(entity: CalculatorHistoryEntity)

    @Query("DELETE FROM calculator_history")
    suspend fun clearAll()
}
