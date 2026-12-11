package com.pixdroid.app.core

import com.pixdroid.app.core.data.SettingsRepository
import com.pixdroid.app.core.model.ProcessingPolicy
import com.pixdroid.app.core.model.TaskStatus

data class CreditsState(
    val credits: Double? = null,
    val checkedAt: Long? = null,
    val loading: Boolean = false,
    val error: String? = null
)

/** Holds the last live credit reading. Never invents a balance. */
class CreditsRepository {
    private val _state = kotlinx.coroutines.flow.MutableStateFlow(CreditsState())
    val state: kotlinx.coroutines.flow.StateFlow<CreditsState> = _state

    suspend fun refresh(client: com.pixdroid.app.core.network.VModelClient, secure: com.pixdroid.app.core.security.SecureStore) {
        if (!secure.hasApiKey()) {
            _state.value = CreditsState(error = "Add your API key first.")
            return
        }
        _state.value = _state.value.copy(loading = true, error = null)
        runCatching { client.credits() }
            .onSuccess {
                _state.value = CreditsState(credits = it, checkedAt = System.currentTimeMillis(), loading = false)
            }
            .onFailure {
                _state.value = _state.value.copy(
                    loading = false,
                    error = it.message ?: "Could not read credits."
                )
            }
    }

    fun clear() {
        _state.value = CreditsState()
    }
}
