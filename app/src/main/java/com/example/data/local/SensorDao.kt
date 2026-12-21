package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SensorDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReading(reading: SensorReadingEntity)

    @Query("SELECT * FROM sensor_readings ORDER BY timestamp DESC LIMIT 500")
    fun getAllReadings(): Flow<List<SensorReadingEntity>>

    @Query("SELECT * FROM sensor_readings WHERE isSynced = 0 ORDER BY timestamp ASC LIMIT 50")
    suspend fun getUnsyncedReadings(): List<SensorReadingEntity>

    @Query("UPDATE sensor_readings SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markAsSynced(ids: List<Long>)

    @Query("DELETE FROM sensor_readings WHERE timestamp < :cutoffTime")
    suspend fun deleteOldReadings(cutoffTime: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEntity)

    @Query("SELECT * FROM safety_alerts ORDER BY timestamp DESC LIMIT 100")
    fun getAllAlerts(): Flow<List<AlertEntity>>

    @Query("UPDATE safety_alerts SET isAcknowledged = 1 WHERE id = :alertId")
    suspend fun acknowledgeAlert(alertId: Long)
}
