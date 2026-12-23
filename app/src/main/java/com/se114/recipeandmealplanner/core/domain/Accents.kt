package com.se114.recipeandmealplanner.core.domain

import java.text.Normalizer
import java.util.Locale

private val ACCENTS = Regex("\\p{M}+")

/** Chữ thường không dấu, để gõ "pho bo" cũng khớp "Phở bò". */
internal fun String.withoutAccents(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(ACCENTS, "")
        .lowercase(Locale.ROOT)
        .replace('đ', 'd')
