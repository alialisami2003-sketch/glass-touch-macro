package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    val isServiceEnabled: Boolean = false,
    val delayedClickMs: Int = 200,
    val buttonScale: Int = 60, // size in dp
    val buttonOpacity: Float = 0.6f,
    val isDelayedButtonVisible: Boolean = true,
    val isMacroActive: Boolean = true,
    val isProxyActive: Boolean = true,
    val isUiVisible: Boolean = true, // True = Visible, False = Temp Hidden
    val isMacroPaused: Boolean = false,
    val isDelayedClickPaused: Boolean = false
)
