package com.willb.batteryhealth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.willb.batteryhealth.data.BatteryRepository
import com.willb.batteryhealth.data.BatterySnapshot
import com.willb.batteryhealth.data.ShizukuStatus
import com.willb.batteryhealth.shizuku.ShizukuManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BatteryHealthUiState(
    val isRefreshing: Boolean = false,
    val snapshot: BatterySnapshot? = null,
    val shizukuStatus: ShizukuStatus = ShizukuStatus(
        state = com.willb.batteryhealth.data.ShizukuState.NOT_RUNNING,
        title = "Checking Shizuku",
        detail = "Waiting for the Shizuku service state.",
    ),
    val errorMessage: String? = null,
)

class BatteryHealthViewModel(
    private val repository: BatteryRepository,
    private val shizukuManager: ShizukuManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BatteryHealthUiState(shizukuStatus = shizukuManager.currentStatus()))
    val uiState: StateFlow<BatteryHealthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            shizukuManager.status.collect { status ->
                _uiState.value = _uiState.value.copy(shizukuStatus = status)
            }
        }
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true, errorMessage = null)
            runCatching { repository.refresh() }
                .onSuccess { snapshot ->
                    _uiState.value = _uiState.value.copy(
                        isRefreshing = false,
                        snapshot = snapshot,
                        shizukuStatus = snapshot.shizukuStatus,
                    )
                }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(
                        isRefreshing = false,
                        errorMessage = throwable.message ?: "Battery refresh failed.",
                        shizukuStatus = shizukuManager.currentStatus(),
                    )
                }
        }
    }
}

class BatteryHealthViewModelFactory(
    private val repository: BatteryRepository,
    private val shizukuManager: ShizukuManager,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(BatteryHealthViewModel::class.java)) {
            "Unknown ViewModel class"
        }
        return BatteryHealthViewModel(repository, shizukuManager) as T
    }
}
