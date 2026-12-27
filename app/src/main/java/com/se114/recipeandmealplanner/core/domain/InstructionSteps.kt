package com.se114.recipeandmealplanner.core.domain

private val STEP_HEADING = Regex("""(?i)^(step\s*)?\d+[.):]?$""")
private val LEADING_NUMBER = Regex("""^(?i)(step\s*)?\d+\s*[.):-]\s*""")

/**
 * Tách hướng dẫn thành từng bước: mỗi dòng không rỗng là một bước; bỏ các tiêu đề
 * kiểu "STEP 1" và số thứ tự đầu dòng ("1.", "2)") vì UI đã tự đánh số.
 */
fun instructionSteps(instructions: String): List<String> =
    instructions
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .filterNot { STEP_HEADING.matches(it) }
        .map { it.replaceFirst(LEADING_NUMBER, "").trim() }
        .filter { it.isNotEmpty() }
