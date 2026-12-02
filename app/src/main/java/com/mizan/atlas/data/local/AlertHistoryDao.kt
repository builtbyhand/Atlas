package com.mizan.atlas.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertHistoryDao {
    @Query("SELECT * FROM alert_history ORDER BY triggeredAtEpochMs DESC LIMIT 100")
    fun observeAlertHistory(): Flow<List<AlertHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlertHistory(items: List<AlertHistoryEntity>)

    @Query("DELETE FROM alert_history")
    suspend fun clearAlertHistory()
}
