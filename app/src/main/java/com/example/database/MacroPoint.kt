package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "macro_points")
data class MacroPoint(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val xRatio: Float, // horizontal portion of screen (0.0f to 1.0f)
    val yRatio: Float, // vertical portion of screen (0.0f to 1.0f)
    val type: String,  // "SLAVE", "DELAYED", "PROXY_TRIGGER", "PROXY_TARGET", "MASTER"
    val labelText: String = ""
)
