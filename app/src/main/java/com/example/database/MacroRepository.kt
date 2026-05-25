package com.example.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MacroRepository(private val dao: DatabaseDao) {

    val settingsFlow: Flow<AppSettings> = dao.getSettingsFlow().map { it ?: DEFAULT_SETTINGS }
    val allPointsFlow: Flow<List<MacroPoint>> = dao.getAllPointsFlow()

    suspend fun getSettings(): AppSettings {
        return dao.getSettings() ?: DEFAULT_SETTINGS
    }

    suspend fun saveSettings(settings: AppSettings) {
        dao.saveSettings(settings)
    }

    suspend fun getAllPoints(): List<MacroPoint> = dao.getAllPoints()

    suspend fun insertPoint(point: MacroPoint) = dao.insertPoint(point)

    suspend fun updatePoint(point: MacroPoint) = dao.updatePoint(point)

    suspend fun deletePoint(point: MacroPoint) = dao.deletePoint(point)

    suspend fun deletePointsByType(type: String) = dao.deletePointsByType(type)

    suspend fun clearAllPoints() = dao.clearAllPoints()

    companion object {
        val DEFAULT_SETTINGS = AppSettings(
            id = 1,
            isServiceEnabled = false,
            delayedClickMs = 200,
            buttonScale = 54, // default elegant medium size in dp
            buttonOpacity = 0.65f, // premium opacity
            isDelayedButtonVisible = true,
            isMacroActive = true,
            isProxyActive = true,
            isUiVisible = true,
            isMacroPaused = false,
            isDelayedClickPaused = false
        )
    }
}
