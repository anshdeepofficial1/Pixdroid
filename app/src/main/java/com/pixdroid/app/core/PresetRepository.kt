package com.pixdroid.app.core

import com.pixdroid.app.core.data.db.PixDatabase
import com.pixdroid.app.core.data.db.PresetEntity
import com.pixdroid.app.core.model.PresetConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

data class Preset(
    val id: String,
    val name: String,
    val config: PresetConfig,
    val isBuiltIn: Boolean
)

class PresetRepository(private val db: PixDatabase, private val scope: CoroutineScope) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    val presets: Flow<List<Preset>> = db.presetDao().observeAll().map { list ->
        list.mapNotNull { entity ->
            runCatching {
                Preset(entity.id, entity.name, json.decodeFromString(PresetConfig.serializer(), entity.configJson), entity.isBuiltIn)
            }.getOrNull()
        }
    }

    fun seedBuiltIns() {
        scope.launch {
            val existing = db.presetDao().get("builtin_max_quality")
            if (existing != null) return@launch
            builtIns.forEach { preset ->
                db.presetDao().upsert(
                    PresetEntity(
                        id = preset.id,
                        name = preset.name,
                        configJson = json.encodeToString(PresetConfig.serializer(), preset.config),
                        isBuiltIn = true
                    )
                )
            }
        }
    }

    suspend fun save(name: String, config: PresetConfig, id: String? = null): String {
        val targetId = id ?: "custom_${UUID.randomUUID()}"
        db.presetDao().upsert(
            PresetEntity(
                id = targetId,
                name = name.trim().ifBlank { "Untitled preset" },
                configJson = json.encodeToString(PresetConfig.serializer(), config),
                isBuiltIn = false,
                updatedAt = System.currentTimeMillis()
            )
        )
        return targetId
    }

    suspend fun delete(id: String) {
        val preset = db.presetDao().get(id) ?: return
        if (preset.isBuiltIn) return
        db.presetDao().delete(id)
    }

    fun export(preset: Preset): String =
        json.encodeToString(PresetConfig.serializer(), preset.config)

    fun importPreset(name: String, raw: String): PresetConfig =
        json.decodeFromString(PresetConfig.serializer(), raw)

    companion object {
        val builtIns = listOf(
            Preset(
                id = "builtin_max_quality",
                name = "Maximum Quality",
                config = PresetConfig(resolution = 2, megapixels = 4f, steps = 8, format = "PNG", aspect = "default", smartPairing = false, policy = "MAX_QUALITY"),
                isBuiltIn = true
            ),
            Preset(
                id = "builtin_credit_saver",
                name = "Credit Saver",
                config = PresetConfig(resolution = 1, megapixels = 2f, steps = 4, format = "PNG", aspect = "default", smartPairing = true, policy = "CREDIT_SAVER"),
                isBuiltIn = true
            ),
            Preset(
                id = "builtin_fast",
                name = "Fast Processing",
                config = PresetConfig(resolution = 0, megapixels = 1f, steps = 2, format = "JPG", aspect = "default", smartPairing = true, policy = "CREDIT_SAVER"),
                isBuiltIn = true
            ),
            Preset(
                id = "builtin_character",
                name = "Character Consistency",
                config = PresetConfig(resolution = 2, megapixels = 4f, steps = 6, format = "PNG", aspect = "default", sameFace = true, samePose = true, smartPairing = false, policy = "MAX_QUALITY"),
                isBuiltIn = true
            )
        )
    }
}
