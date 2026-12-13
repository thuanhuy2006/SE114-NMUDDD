package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.ai.dto.GeminiModelInfo

/**
 * Lọc danh sách model Google trả về (models.list) để giữ lại các model chat/sinh văn bản
 * ổn định, rồi sắp xếp từ mới tới cũ theo số phiên bản trong tên (ví dụ 4 > 3.8 > 3.6).
 *
 * Google không cho biết model nào có gói miễn phí qua API, nên việc đó do
 * [GeminiModelPool] tự học khi gọi thử (model không miễn phí trả lỗi hạn mức bằng 0).
 */
internal object GeminiModelCatalog {

    /** Bỏ bản xem trước, thử nghiệm, alias "latest" và các model không dùng để chat văn bản. */
    private val EXCLUDED_KEYWORDS = listOf(
        "preview", "exp", "latest", "tts", "image", "live", "audio", "native", "embedding",
        "robotics", "transcribe", "omni", "banana", "veo", "imagen", "lyria", "gemma",
        "decision", "aqa", "learnlm", "customtools", "computer-use", "thinking"
    )

    private val VERSION_REGEX = Regex("^gemini-(\\d+)(?:\\.(\\d+))?")

    /** Bản cố định như "gemini-2.0-flash-001" trùng với model gốc nên bỏ đi. */
    private val PINNED_VERSION_REGEX = Regex("-\\d{3}$")

    fun textModelsNewestFirst(models: List<GeminiModelInfo>): List<String> =
        models.asSequence()
            .filter { it.supportedGenerationMethods.orEmpty().contains("generateContent") }
            .mapNotNull { it.name?.removePrefix("models/")?.trim() }
            .filter(::isUsableTextModel)
            .distinct()
            .sortedWith(
                compareByDescending<String> { versionOf(it).first }
                    .thenByDescending { versionOf(it).second }
                    // Cùng phiên bản thì ưu tiên bản đầy đủ trước bản "lite".
                    .thenBy { if (it.contains("lite")) 1 else 0 }
                    .thenBy { it }
            )
            .toList()

    private fun isUsableTextModel(id: String): Boolean {
        val lower = id.lowercase()
        return VERSION_REGEX.containsMatchIn(lower) &&
            EXCLUDED_KEYWORDS.none { lower.contains(it) } &&
            !PINNED_VERSION_REGEX.containsMatchIn(lower)
    }

    /** "gemini-3.8-flash" -> (3, 8); "gemini-4-hydrogen" -> (4, 0). */
    private fun versionOf(id: String): Pair<Int, Int> {
        val match = VERSION_REGEX.find(id.lowercase()) ?: return 0 to 0
        val major = match.groupValues[1].toIntOrNull() ?: 0
        val minor = match.groupValues[2].toIntOrNull() ?: 0
        return major to minor
    }
}
