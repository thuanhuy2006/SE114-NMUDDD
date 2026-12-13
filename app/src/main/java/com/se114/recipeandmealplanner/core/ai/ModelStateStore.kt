package com.se114.recipeandmealplanner.core.ai

/** Danh sách model đã lấy từ Google, mới nhất đứng đầu. */
data class CachedModelCatalog(
    val models: List<String>,
    val fetchedAtMillis: Long
)

enum class ModelBlockReason {
    /** Vượt giới hạn lượt gọi mỗi phút, chờ vài giây là dùng lại được. */
    RATE_LIMIT,

    /** Hết lượt trong ngày. */
    DAILY_QUOTA,

    /** Model không miễn phí với key này hoặc không tồn tại; bỏ qua lâu hơn. */
    UNAVAILABLE
}

data class ModelBlock(
    val untilMillis: Long,
    val reason: ModelBlockReason
)

/**
 * Nơi lưu danh sách model và các model đang tạm bỏ qua, để mở lại app không phải
 * gọi thử lại các model không miễn phí. Bản Android dùng SharedPreferences,
 * test dùng [InMemoryModelStateStore].
 */
interface ModelStateStore {
    /** Mã nhận diện API key đang dùng; đổi key thì dữ liệu cũ bị xóa. */
    fun loadOwner(): String?
    fun saveOwner(owner: String)
    fun loadCatalog(): CachedModelCatalog?
    fun saveCatalog(catalog: CachedModelCatalog)
    fun loadBlocks(): Map<String, ModelBlock>
    fun saveBlocks(blocks: Map<String, ModelBlock>)
    fun clear()
}

class InMemoryModelStateStore : ModelStateStore {
    private var owner: String? = null
    private var catalog: CachedModelCatalog? = null
    private var blocks: Map<String, ModelBlock> = emptyMap()

    override fun loadOwner(): String? = owner
    override fun saveOwner(owner: String) {
        this.owner = owner
    }

    override fun loadCatalog(): CachedModelCatalog? = catalog
    override fun saveCatalog(catalog: CachedModelCatalog) {
        this.catalog = catalog
    }

    override fun loadBlocks(): Map<String, ModelBlock> = blocks
    override fun saveBlocks(blocks: Map<String, ModelBlock>) {
        this.blocks = blocks.toMap()
    }

    override fun clear() {
        owner = null
        catalog = null
        blocks = emptyMap()
    }
}
