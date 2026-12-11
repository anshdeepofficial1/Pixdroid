package com.pixdroid.app.engine.prompt

import com.pixdroid.app.core.model.AdvancedSettings
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig

/**
 * Builds the prompts that actually reach V-Editor.
 *
 * For paired batches the user's single common prompt is wrapped in a panel-aware
 * instruction so the model edits both photographs independently. The UI always
 * keeps showing only the user's own prompt.
 */
object PromptEngine {

    fun singlePrompt(userPrompt: String, config: GenerationConfig, mode: CreateMode): String {
        val additions = StringBuilder()
        if (config.sameFace) {
            additions.append(" Preserve the subject's facial identity, facial features and skin tone faithfully.")
        }
        if (config.samePose) {
            additions.append(" Preserve the subject's pose, body position and silhouette faithfully.")
        }
        if (mode == CreateMode.REFERENCE) {
            additions.append(
                " Use the second image only as a visual reference for the requested look. " +
                    "Keep the source photograph's subject and composition unless the instruction explicitly changes them."
            )
        }
        if (config.preserveAspect) {
            additions.append(" Keep the original framing and aspect ratio; do not crop or add borders.")
        }
        val base = userPrompt.trim()
        return if (additions.isEmpty()) base else base + additions
    }

    fun pairPrompt(
        userPrompt: String,
        orientation: String,
        config: GenerationConfig,
        advanced: AdvancedSettings
    ): String {
        val panels = if (orientation == "HORIZONTAL") "LEFT and RIGHT" else "TOP and BOTTOM"
        val template = if (orientation == "HORIZONTAL") {
            advanced.horizontalTemplate
        } else {
            advanced.verticalTemplate
        }
        val faceInstruction = if (config.sameFace) {
            " Keep each person's facial identity consistent with their own source photograph."
        } else ""
        val poseInstruction = if (config.samePose) {
            " Keep each subject's pose consistent with their own source photograph."
        } else ""
        val composition = if (config.preserveComposition) {
            " Preserve each original frame, crop and composition inside its panel."
        } else ""
        val filled = template
            .replace("{prompt}", userPrompt.trim())
            .replace("{faces}", faceInstruction)
            .replace("{poses}", poseInstruction)
            .replace("{composition}", composition)
        return if (filled.contains(panels)) filled else "$filled ($panels panels)"
    }

    fun enhancementPrompt(userPrompt: String): String {
        val base = userPrompt.trim().ifBlank {
            "Enhance this photograph with natural fine detail, accurate colour and clean edges."
        }
        return "$base Do not change the subject, composition, identity or framing. " +
            "Keep all existing elements exactly where they are."
    }
}
