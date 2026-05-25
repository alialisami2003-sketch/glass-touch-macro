package com.example.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DatabaseDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun getSettingsFlow(): Flow<AppSettings?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettings(): AppSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettings)

    @Query("SELECT * FROM macro_points")
    fun getAllPointsFlow(): Flow<List<MacroPoint>>

    @Query("SELECT * FROM macro_points")
    suspend fun getAllPoints(): List<MacroPoint>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoint(point: MacroPoint): Long

    @Update
    suspend fun updatePoint(point: MacroPoint)

    @Delete
    suspend fun deletePoint(point: MacroPoint)

    @Query("DELETE FROM macro_points WHERE type = :type")
    suspend fun deletePointsByType(type: String)

    @Query("DELETE FROM macro_points")
    suspend fun clearAllPoints()
}
