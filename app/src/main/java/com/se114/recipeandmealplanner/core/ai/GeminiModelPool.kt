package com.se114.recipeandmealplanner.core.ai

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import kotlin.coroutines.cancellation.CancellationException

/**
 * Quyết định app gọi model Gemini nào.
 *
 * - `GEMINI_MODEL=auto` (hoặc bỏ trống): hỏi Google danh sách model (làm mới mỗi ngày),
 *   giữ [poolSize] model miễn phí mới nhất. Model nào trả lỗi "hạn mức bằng 0" (không có
 *   gói miễn phí) hoặc không tồn tại thì bị bỏ qua, model kế tiếp tự vào thay.
 * - `GEMINI_MODEL=model-a,model-b`: chỉ dùng đúng các model này theo thứ tự đã ghi.
 *
 * Model bị giới hạn lượt gọi vẫn nằm trong nhóm, chỉ tạm bỏ qua tới khi hết thời gian chờ.
 */
class GeminiModelPool(
    private val api: GeminiApi,
    private val apiKey: String,
    configuredModels: String,
    private val store: ModelStateStore = InMemoryModelStateStore(),
    private val now: () -> Long = System::currentTimeMillis,
    private val poolSize: Int = AUTO_POOL_SIZE
) {
    private val manualModels: List<String> = configuredModels
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals(GeminiApi.AUTO_MODEL, ignoreCase = true) }
        .distinct()

    /** true khi app tự chọn model từ danh sách của Google. */
    val isAuto: Boolean = manualModels.isEmpty()

    private val mutex = Mutex()
    private var loaded = false
    private var catalog: CachedModelCatalog? = null
    private val blocks = mutableMapOf<String, ModelBlock>()

    /** Các model đang được dùng, theo thứ tự ưu tiên (đã bỏ model không dùng được). */
    suspend fun activeModels(): List<String> = mutex.withLock {
        ensureLoaded()
        val candidates = if (isAuto) catalogModels() else manualModels
        val time = now()
        val usable = candidates.filterNot { model ->
            blocks[model]?.let { it.reason == ModelBlockReason.UNAVAILABLE && it.untilMillis > time } == true
        }
        if (isAuto) usable.take(poolSize) else usable
    }

    /** Lý do và số giây còn phải chờ của model (null nếu dùng được ngay). */
    suspend fun blockOf(model: String): Pair<ModelBlockReason, Int>? = mutex.withLock {
        ensureLoaded()
        val block = blocks[model] ?: return@withLock null
        val remainingMillis = block.untilMillis - now()
        if (remainingMillis <= 0) return@withLock null
        block.reason to ((remainingMillis + 999) / 1000).toInt()
    }

    suspend fun markRateLimited(model: String, seconds: Int) =
        block(model, ModelBlockReason.RATE_LIMIT, seconds.toLong())

    suspend fun markDailyQuota(model: String, seconds: Int?) =
        block(model, ModelBlockReason.DAILY_QUOTA, (seconds ?: DAILY_QUOTA_BLOCK_SECONDS).toLong())

    suspend fun markUnavailable(model: String) =
        block(model, ModelBlockReason.UNAVAILABLE, UNAVAILABLE_BLOCK_SECONDS)

    private suspend fun block(model: String, reason: ModelBlockReason, seconds: Long) {
        mutex.withLock {
            ensureLoaded()
            blocks[model] = ModelBlock(now() + seconds.coerceAtLeast(1) * 1000, reason)
            val time = now()
            blocks.entries.removeAll { it.value.untilMillis <= time }
            store.saveBlocks(blocks.toMap())
        }
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val owner = ownerIdOf(apiKey)
        if (store.loadOwner() != owner) {
            store.clear()
            store.saveOwner(owner)
        }
        catalog = store.loadCatalog()
        blocks.putAll(store.loadBlocks())
    }

    /** Danh sách model mới nhất; làm mới sau [CATALOG_TTL_MILLIS], lỗi thì dùng tạm bản cũ. */
    private suspend fun catalogModels(): List<String> {
        val cached = catalog
        if (cached != null && now() - cached.fetchedAtMillis < CATALOG_TTL_MILLIS) {
            return cached.models
        }
        val fresh = try {
            fetchCatalog()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cached != null && cached.models.isNotEmpty()) return cached.models
            throw e
        }
        catalog = fresh
        store.saveCatalog(fresh)
        return fresh.models
    }

    private suspend fun fetchCatalog(): CachedModelCatalog {
        val all = mutableListOf<com.se114.recipeandmealplanner.core.ai.dto.GeminiModelInfo>()
        var pageToken: String? = null
        var pages = 0
        do {
            val page = api.listModels(apiKey = apiKey, pageToken = pageToken)
            all += page.models.orEmpty()
            pageToken = page.nextPageToken?.takeIf { it.isNotBlank() }
            pages++
        } while (pageToken != null && pages < MAX_CATALOG_PAGES)

        val models = GeminiModelCatalog.textModelsNewestFirst(all)
        if (models.isEmpty()) {
            throw SuggestionException(SuggestionMessages.NO_USABLE_MODEL, SuggestionErrorType.CONFIG)
        }
        return CachedModelCatalog(models, now())
    }

    companion object {
        /** Số model miễn phí mới nhất mà chế độ tự chọn sử dụng. */
        const val AUTO_POOL_SIZE = 3

        const val CATALOG_TTL_MILLIS = 24L * 60 * 60 * 1000
        const val UNAVAILABLE_BLOCK_SECONDS = 24L * 60 * 60

        /** Gemini không báo giờ làm mới hạn mức ngày thì thử lại sau 1 giờ. */
        const val DAILY_QUOTA_BLOCK_SECONDS = 60 * 60
        private const val MAX_CATALOG_PAGES = 5

        /** Chỉ lưu mã băm ngắn của key, không lưu key. */
        private fun ownerIdOf(apiKey: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(apiKey.toByteArray())
            return digest.take(8).joinToString("") { "%02x".format(it) }
        }
    }
}
