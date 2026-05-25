package com.example

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.database.AppDatabase
import com.example.database.AppSettings
import com.example.database.MacroPoint
import com.example.database.MacroRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MacroViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: MacroRepository
    val settingsState: StateFlow<AppSettings>
    val pointsState: StateFlow<List<MacroPoint>>

    val isOverlayPermissionGranted = MutableStateFlow(false)
    val isAccessibilityPermissionGranted = MutableStateFlow(false)

    init {
        val db = AppDatabase.getDatabase(application)
        repository = MacroRepository(db.dao())

        settingsState = repository.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MacroRepository.DEFAULT_SETTINGS
        )

        pointsState = repository.allPointsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        checkPermissions()
    }

    fun checkPermissions() {
        val context = getApplication<Application>()
        isOverlayPermissionGranted.value = Settings.canDrawOverlays(context)
        isAccessibilityPermissionGranted.value = MacroAccessibilityService.instance != null
    }

    fun toggleService() {
        viewModelScope.launch {
            val current = repository.getSettings()
            val nextEnabled = !current.isServiceEnabled
            repository.saveSettings(current.copy(isServiceEnabled = nextEnabled))

            // Initialize default overlay points on first launch/enable if empty
            val currentPoints = repository.getAllPoints()
            if (nextEnabled && currentPoints.isEmpty()) {
                repository.insertPoint(MacroPoint(xRatio = 0.25f, yRatio = 0.35f, type = "DELAYED"))
                repository.insertPoint(MacroPoint(xRatio = 0.50f, yRatio = 0.45f, type = "MASTER"))
                repository.insertPoint(MacroPoint(xRatio = 0.40f, yRatio = 0.60f, type = "SLAVE"))
                repository.insertPoint(MacroPoint(xRatio = 0.60f, yRatio = 0.60f, type = "SLAVE"))
                repository.insertPoint(MacroPoint(xRatio = 0.50f, yRatio = 0.80f, type = "PROXY_TRIGGER"))
                repository.insertPoint(MacroPoint(xRatio = 0.50f, yRatio = 0.18f, type = "PROXY_TARGET"))
            }
        }
    }

    fun updateDelayedMs(ms: Int) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(delayedClickMs = ms))
        }
    }

    fun updateScale(scale: Int) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(buttonScale = scale))
        }
    }

    fun updateOpacity(opacity: Float) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(buttonOpacity = opacity))
        }
    }

    fun toggleDelayedButton(show: Boolean) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(isDelayedButtonVisible = show))
        }
    }

    fun toggleMacro(show: Boolean) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(isMacroActive = show))
        }
    }

    fun toggleProxy(show: Boolean) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(isProxyActive = show))
        }
    }

    fun toggleUiVisible(visible: Boolean) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(isUiVisible = visible))
        }
    }

    fun toggleMacroPaused(paused: Boolean) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(isMacroPaused = paused))
        }
    }

    fun toggleDelayedClickPaused(paused: Boolean) {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(isDelayedClickPaused = paused))
        }
    }

    fun addSlavePoint() {
        viewModelScope.launch {
            val currentPoints = repository.getAllPoints()
            val currentSlaves = currentPoints.filter { it.type == "SLAVE" }
            val nextOffset = 0.35f + (currentSlaves.size * 0.05f).coerceAtMost(0.4f)
            repository.insertPoint(
                MacroPoint(
                    xRatio = 0.5f,
                    yRatio = nextOffset,
                    type = "SLAVE"
                )
            )
        }
    }

    fun clearSlavePoints() {
        viewModelScope.launch {
            repository.deletePointsByType("SLAVE")
        }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MacroViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return MacroViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
