package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.ai.dto.GeminiModelInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class GeminiModelCatalogTest {

    @Test
    fun keepsStableTextModels_newestVersionFirst() {
        val models = listOf(
            textModel("gemini-2.5-flash-lite"),
            textModel("gemini-3.6-flash"),
            textModel("gemini-3.5-flash-lite"),
            textModel("gemini-4-hydrogen"),
            textModel("gemini-3.8-flash"),
            textModel("gemini-3.1-flash-lite")
        )

        assertEquals(
            listOf(
                "gemini-4-hydrogen",
                "gemini-3.8-flash",
                "gemini-3.6-flash",
                "gemini-3.5-flash-lite",
                "gemini-3.1-flash-lite",
                "gemini-2.5-flash-lite"
            ),
            GeminiModelCatalog.textModelsNewestFirst(models)
        )
    }

    @Test
    fun dropsPreviewAliasesSpeechImageAndNonChatModels() {
        val models = listOf(
            textModel("gemini-3-flash-preview"),
            textModel("gemini-flash-latest"),
            textModel("gemini-3.8-flash-lite-tts"),
            textModel("gemini-3.1-flash-image"),
            textModel("gemini-3.8-live"),
            textModel("gemini-embedding-2"),
            textModel("gemini-robotics-er-2-preview"),
            textModel("gemma-4"),
            textModel("gemini-2.0-flash-001"),
            GeminiModelInfo(name = "models/gemini-3.6-flash", supportedGenerationMethods = listOf("embedContent")),
            textModel("gemini-3.8-flash")
        )

        assertEquals(listOf("gemini-3.8-flash"), GeminiModelCatalog.textModelsNewestFirst(models))
    }

    @Test
    fun sameVersion_prefersFullModelBeforeLite() {
        val models = listOf(textModel("gemini-5-flash-lite"), textModel("gemini-5-flash"))

        assertEquals(
            listOf("gemini-5-flash", "gemini-5-flash-lite"),
            GeminiModelCatalog.textModelsNewestFirst(models)
        )
    }
}
