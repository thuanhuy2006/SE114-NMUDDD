package com.se114.recipeandmealplanner.core.ai

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GeminiModelPoolTest {

    private var clock = 1_000_000L
    private val store = InMemoryModelStateStore()

    private val newestModels = listOf(
        textModel("gemini-3.1-flash-lite"),
        textModel("gemini-3.6-flash"),
        textModel("gemini-4-hydrogen"),
        textModel("gemini-3.8-flash"),
        textModel("gemini-3.5-flash-lite")
    )

    private fun pool(api: FakeGeminiApi, configured: String = "auto", key: String = "key-1") =
        GeminiModelPool(api, key, configured, store, now = { clock })

    @Test
    fun auto_usesThreeNewestModels_andCachesListForADay() = runTest {
        val api = FakeGeminiApi(models = newestModels)
        val pool = pool(api)

        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.6-flash"),
            pool.activeModels()
        )
        pool.activeModels()
        assertEquals(1, api.listCalls)

        clock += GeminiModelPool.CATALOG_TTL_MILLIS + 1
        api.models = newestModels + textModel("gemini-5-flash")
        assertEquals(
            listOf("gemini-5-flash", "gemini-4-hydrogen", "gemini-3.8-flash"),
            pool.activeModels()
        )
        assertEquals(2, api.listCalls)
    }

    @Test
    fun auto_unavailableModelIsReplacedByNextNewest() = runTest {
        val pool = pool(FakeGeminiApi(models = newestModels))

        pool.markUnavailable("gemini-4-hydrogen")

        assertEquals(
            listOf("gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite"),
            pool.activeModels()
        )
    }

    @Test
    fun rateLimitedModel_staysInPool_butIsBlockedUntilTheWaitEnds() = runTest {
        val pool = pool(FakeGeminiApi(models = newestModels))

        pool.markRateLimited("gemini-4-hydrogen", 20)

        assertEquals("gemini-4-hydrogen", pool.activeModels().first())
        assertEquals(ModelBlockReason.RATE_LIMIT to 20, pool.blockOf("gemini-4-hydrogen"))
        clock += 20_000
        assertNull(pool.blockOf("gemini-4-hydrogen"))
    }

    @Test
    fun refreshFails_keepsUsingOldList() = runTest {
        val api = FakeGeminiApi(models = newestModels)
        val pool = pool(api)
        pool.activeModels()

        clock += GeminiModelPool.CATALOG_TTL_MILLIS + 1
        api.listError = IOException("offline")

        assertEquals("gemini-4-hydrogen", pool.activeModels().first())
    }

    @Test
    fun stateIsSharedThroughStore_andClearedWhenKeyChanges() = runTest {
        val api = FakeGeminiApi(models = newestModels)
        pool(api).markUnavailable("gemini-4-hydrogen")

        // Mở lại app (tạo pool mới) với cùng key: vẫn nhớ model không dùng được, không hỏi lại danh sách.
        assertEquals("gemini-3.8-flash", pool(api).activeModels().first())
        assertEquals(1, api.listCalls)

        // Đổi key: dữ liệu cũ bị xóa.
        assertEquals("gemini-4-hydrogen", pool(api, key = "key-2").activeModels().first())
        assertEquals(2, api.listCalls)
    }

    @Test
    fun manualList_usesExactlyTheConfiguredModelsInOrder() = runTest {
        val api = FakeGeminiApi(models = newestModels)
        val pool = pool(api, configured = " gemini-3.6-flash , gemini-4-hydrogen,gemini-3.6-flash ")

        assertTrue(!pool.isAuto)
        assertEquals(listOf("gemini-3.6-flash", "gemini-4-hydrogen"), pool.activeModels())
        assertEquals(0, api.listCalls)
    }
}
