package com.se114.recipeandmealplanner.core.ai

import android.content.Context

/** Lưu trạng thái chọn model Gemini vào SharedPreferences của app. */
class SharedPreferencesModelStateStore(context: Context) : ModelStateStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadOwner(): String? = prefs.getString(KEY_OWNER, null)

    override fun saveOwner(owner: String) {
        prefs.edit().putString(KEY_OWNER, owner).apply()
    }

    override fun loadCatalog(): CachedModelCatalog? {
        val models = prefs.getString(KEY_MODELS, null)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: return null
        return CachedModelCatalog(models, prefs.getLong(KEY_FETCHED_AT, 0L))
    }

    override fun saveCatalog(catalog: CachedModelCatalog) {
        prefs.edit()
            .putString(KEY_MODELS, catalog.models.joinToString(","))
            .putLong(KEY_FETCHED_AT, catalog.fetchedAtMillis)
            .apply()
    }

    override fun loadBlocks(): Map<String, ModelBlock> =
        prefs.getString(KEY_BLOCKS, null).orEmpty()
            .split(';')
            .mapNotNull { entry ->
                val parts = entry.split('|')
                if (parts.size != 3) return@mapNotNull null
                val until = parts[1].toLongOrNull() ?: return@mapNotNull null
                val reason = runCatching { ModelBlockReason.valueOf(parts[2]) }.getOrNull()
                    ?: return@mapNotNull null
                parts[0] to ModelBlock(until, reason)
            }
            .toMap()

    override fun saveBlocks(blocks: Map<String, ModelBlock>) {
        val encoded = blocks.entries.joinToString(";") { (model, block) ->
            "$model|${block.untilMillis}|${block.reason.name}"
        }
        prefs.edit().putString(KEY_BLOCKS, encoded).apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "gemini_model_state"
        const val KEY_OWNER = "owner"
        const val KEY_MODELS = "models"
        const val KEY_FETCHED_AT = "fetched_at"
        const val KEY_BLOCKS = "blocks"
    }
}
