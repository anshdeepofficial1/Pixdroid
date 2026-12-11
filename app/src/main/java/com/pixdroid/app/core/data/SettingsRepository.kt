package com.pixdroid.app.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pixdroid.app.core.model.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "pixdroid_settings")

/**
 * Single source of truth for every user preference.
 *
 * Stored as one versioned JSON document in DataStore. Updates are serialised with a
 * mutex so concurrent screens cannot clobber each other, and unknown keys survive
 * upgrades via [Json.ignoreUnknownKeys].
 */
class SettingsRepository(context: Context, private val scope: CoroutineScope) {

    private val store = context.settingsDataStore
    private val key = stringPreferencesKey("settings_v1")
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val _settings = MutableStateFlow(loadInitial())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings get() = _settings.value

    private fun loadInitial(): AppSettings = runCatching {
        runBlocking { readFromStore() }
    }.getOrElse { AppSettings.DEFAULTS }

    private suspend fun readFromStore(): AppSettings {
        val raw = store.data.first()[key] ?: return AppSettings.DEFAULTS
        return runCatching { json.decodeFromString<AppSettings>(raw) }
            .getOrElse { AppSettings.DEFAULTS }
    }

    init {
        scope.launch {
            store.data.collect { prefs ->
                val raw = prefs[key] ?: return@collect
                runCatching { json.decodeFromString<AppSettings>(raw) }
                    .onSuccess { _settings.value = it }
            }
        }
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) = mutex.withLock {
        val next = transform(_settings.value)
        store.edit { it[key] = json.encodeToString(AppSettings.serializer(), next) }
        _settings.value = next
    }

    fun updateAsync(transform: (AppSettings) -> AppSettings) {
        scope.launch { update(transform) }
    }

    suspend fun replaceAll(next: AppSettings) = mutex.withLock {
        store.edit { it[key] = json.encodeToString(AppSettings.serializer(), next) }
        _settings.value = next
    }

    suspend fun resetAll() = replaceAll(AppSettings.DEFAULTS.copy(onboardingComplete = true))

    suspend fun resetSection(section: String) {
        update { s ->
            when (section) {
                "appearance" -> s.copy(appearance = AppSettings.DEFAULTS.appearance)
                "generation" -> s.copy(generation = AppSettings.DEFAULTS.generation)
                "batch" -> s.copy(batch = AppSettings.DEFAULTS.batch)
                "reference" -> s.copy(reference = AppSettings.DEFAULTS.reference)
                "enhancement" -> s.copy(enhancement = AppSettings.DEFAULTS.enhancement)
                "storage" -> s.copy(storage = AppSettings.DEFAULTS.storage)
                "gallery" -> s.copy(gallery = AppSettings.DEFAULTS.gallery)
                "exports" -> s.copy(exports = AppSettings.DEFAULTS.exports)
                "background" -> s.copy(background = AppSettings.DEFAULTS.background)
                "network" -> s.copy(network = AppSettings.DEFAULTS.network)
                "notifications" -> s.copy(notifications = AppSettings.DEFAULTS.notifications)
                "privacy" -> s.copy(privacy = AppSettings.DEFAULTS.privacy)
                "credits" -> s.copy(credits = AppSettings.DEFAULTS.credits)
                "advanced" -> s.copy(advanced = AppSettings.DEFAULTS.advanced)
                "profile" -> s.copy(profile = AppSettings.DEFAULTS.profile)
                else -> s
            }
        }
    }

    /** Ordinary preference export. Credentials live in SecureStore and are never included. */
    fun exportJson(settings: AppSettings = current): String =
        json.encodeToString(AppSettings.serializer(), sanitized(settings))

    fun importJson(raw: String): Result<AppSettings> = runCatching {
        sanitized(json.decodeFromString<AppSettings>(raw))
    }

    /**
     * Credentials never travel in preference documents. A PIN lives in SecureStore,
     * so an imported file must not be able to leave the app locked without a PIN.
     */
    private fun sanitized(settings: AppSettings): AppSettings =
        settings.copy(
            privacy = settings.privacy.copy(appLock = false)
        )
}

