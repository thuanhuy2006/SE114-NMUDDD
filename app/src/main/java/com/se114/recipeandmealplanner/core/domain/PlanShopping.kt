package com.se114.recipeandmealplanner.core.domain

import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import com.se114.recipeandmealplanner.core.translation.CookingGlossary
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Collator
import java.util.Locale

/**
 * Một món trong kế hoạch khi gom nguyên liệu.
 *
 * @param ingredients nguyên liệu gốc của TheMealDB, để đọc đúng đơn vị tiếng Anh.
 * @param shownNames tên nguyên liệu để hiển thị, cùng thứ tự với [ingredients]. Các tên giống nhau
 *   được gộp, nên "Onion" và "Onions" cùng dịch là "Hành tây" sẽ thành một dòng.
 * @param portion nấu gấp mấy lần công thức.
 */
data class PlannedDish(
    val name: String,
    val ingredients: List<IngredientMeasure>,
    val shownNames: List<String>,
    val portion: Double = 1.0
)

/** Một dòng cần mua cho cả tuần, đã cộng từ mọi món dùng tới nó. */
data class PlanShoppingLine(
    val name: String,
    val quantity: Double,
    val unit: String = "",
    val note: String = "",
    val dishes: List<String> = emptyList()
)

/**
 * Gộp nguyên liệu của nhiều món. Chỉ cộng những lượng quy đổi được cho nhau: khối lượng ra g/kg,
 * thể tích ra muỗng/ml/lít, và số đếm cùng đơn vị (tép, bó...). "200 g" và "1 cốc" bột để hai dòng,
 * vì đổi qua lại cần biết khối lượng riêng của từng thứ.
 */
fun mergeIngredients(dishes: List<PlannedDish>): List<PlanShoppingLine> {
    val byName = LinkedHashMap<String, MutableList<Entry>>()
    dishes.forEach { dish ->
        dish.ingredients.forEachIndexed { index, ingredient ->
            val name = (dish.shownNames.getOrNull(index) ?: ingredient.name).trim()
            if (name.isNotEmpty()) {
                byName.getOrPut(name.key()) { mutableListOf() } +=
                    Entry(name, dish.name, amountOf(ingredient.measure, dish.portion))
            }
        }
    }
    val collator = Collator.getInstance(Locale.forLanguageTag("vi"))
    return byName.values.flatMap(::linesOf).sortedWith { a, b -> collator.compare(a.name, b.name) }
}

/**
 * Trừ phần đã mua ([bought]) khỏi danh sách; dòng đã mua đủ thì bỏ. Mục có đơn vị không quy đổi được
 * thì không trừ, để không báo thiếu thành đủ.
 */
fun subtractBought(
    lines: List<PlanShoppingLine>,
    bought: List<ShoppingItem>
): List<PlanShoppingLine> = lines.mapNotNull { line ->
    val lineUnit = SCALED_BY_LABEL[line.unit]
    val had = bought.filter { it.name.key() == line.name.key() }.sumOf { item ->
        val itemUnit = SCALED_BY_LABEL[item.unit]
        when {
            item.unit == line.unit -> item.quantity
            lineUnit != null && lineUnit.kind == itemUnit?.kind ->
                item.quantity * itemUnit.factor / lineUnit.factor
            else -> 0.0
        }
    }
    val left = (line.quantity - had).rounded()
    if (left <= 0.0) null else line.copy(quantity = left)
}

private enum class Kind { MASS, VOLUME }

/** Đơn vị quy đổi được; [factor] tính theo gam hoặc mililit. */
private enum class ScaledUnit(
    val kind: Kind,
    val factor: Double,
    val label: String,
    vararg val words: String
) {
    GRAM(Kind.MASS, 1.0, "g", "g", "gr", "gram", "grams"),
    KILOGRAM(Kind.MASS, 1000.0, "kg", "kg", "kgs", "kilogram", "kilograms"),
    OUNCE(Kind.MASS, 28.35, "ounce", "oz", "ounce", "ounces"),
    POUND(Kind.MASS, 453.6, "pound", "lb", "lbs", "pound", "pounds"),
    MILLILITRE(Kind.VOLUME, 1.0, "ml", "ml", "millilitre", "millilitres", "milliliter", "milliliters"),
    LITRE(Kind.VOLUME, 1000.0, "lít", "l", "litre", "litres", "liter", "liters"),
    TEASPOON(Kind.VOLUME, 5.0, "muỗng cà phê", "tsp", "tsps", "teaspoon", "teaspoons"),
    TABLESPOON(
        Kind.VOLUME, 15.0, "muỗng canh",
        "tbsp", "tbsps", "tbs", "tbls", "tblsp", "tablespoon", "tablespoons"
    ),
    CUP(Kind.VOLUME, 240.0, "cốc", "cup", "cups")
}

private val SCALED_BY_WORD = ScaledUnit.entries.flatMap { unit -> unit.words.map { it to unit } }.toMap()
private val SCALED_BY_LABEL = ScaledUnit.entries.associateBy { it.label }

private val COUNT_LABELS = mapOf(
    "clove" to "tép", "slice" to "lát", "piece" to "miếng", "can" to "lon", "tin" to "lon",
    "pack" to "gói", "packet" to "gói", "package" to "gói", "bunch" to "bó", "bunche" to "bó", "sprig" to "nhánh",
    "stalk" to "cây", "stick" to "cây", "leaf" to "lá", "leave" to "lá", "head" to "cây",
    "jar" to "lọ", "bottle" to "chai", "pinch" to "nhúm", "pinche" to "nhúm", "handful" to "nắm"
)

/** Từ chỉ kích cỡ hay cách sơ chế: không ảnh hưởng tới lượng cần mua. */
private val DESCRIPTORS = setOf(
    "large", "medium", "small", "big", "whole", "fresh", "dried", "raw", "ripe", "frozen", "free",
    "range", "boneless", "skinless", "chopped", "minced", "crushed", "sliced", "diced", "cubed",
    "grated", "shredded", "peeled", "beaten", "melted", "ground", "halved", "quartered", "boiled",
    "cooked", "finely", "thinly", "roughly", "coarsely", "freshly", "thin", "thick", "cut", "of", "and"
)

private val WORD = Regex("[a-z]+")

/** "1 cup + 2 tbsp": một con số không diễn tả hết. */
private val COMPOUND = Regex("""(?:\+|&|\band\b|\bplus\b|\bor\b)\s*[\d½⅓⅔¼¾⅛]""", RegexOption.IGNORE_CASE)

/** "Juice of 2", "zest and juice of 1/2": phải mua chừng đó quả. */
private val FRUIT = Regex(
    """^(?:finely |grated )*(?:juice|zest)(?:\s*(?:and|&|/)\s*(?:juice|zest))? of (.+)$""",
    RegexOption.IGNORE_CASE
)

/** Chỉ ghi mỗi vật chứa: "Bunch", "Small bunch", "Can". Riêng "Pinch" là lượng áng chừng nên vẫn là ghi chú. */
private fun singleContainer(measure: String): String? =
    measure.trim().lowercase(Locale.ROOT).split(' ')
        .filterNot { it in DESCRIPTORS }
        .singleOrNull()
        ?.takeIf { it != "pinch" }
        ?.let(COUNT_LABELS::get)

private sealed interface Amount {
    data class Scaled(val quantity: Double, val unit: ScaledUnit) : Amount
    data class Counted(val quantity: Double, val unit: String) : Amount
    /** Không quy ra được một con số: "To taste", "1-2 tbsp". */
    data class Unmeasured(val text: String) : Amount
}

private class Entry(val name: String, val dish: String, val amount: Amount)

private fun amountOf(measure: String, portion: Double): Amount {
    FRUIT.find(measure.trim())?.let { match ->
        val count = match.groupValues[1].replace("one", "1", ignoreCase = true)
        return amountOf(count, portion)
    }
    singleContainer(measure)?.let { return Amount.Counted(portion, it) }
    val parsed = parseMeasure(measure)
    if (measure.isBlank() || parsed.note.isNotEmpty() || COMPOUND.containsMatchIn(parsed.unit)) {
        val text = CookingGlossary.measure(measure)
        val scaled = portion != 1.0 && text.any(Char::isDigit)
        return Amount.Unmeasured(if (scaled) "$text (×${formatQuantity(portion)})" else text)
    }
    val quantity = parsed.quantity * portion
    val unit = parsed.unit.lowercase(Locale.ROOT)
    val word = WORD.findAll(unit).map { it.value }.firstOrNull { it !in DESCRIPTORS }
    val scaled = SCALED_BY_WORD[word]
    return when {
        // "2 x 400g" hay "2 (14 oz) can": con số trong đơn vị là cỡ của từng gói, phải giữ lại.
        unit.any(Char::isDigit) && (scaled == null || !unit.startsWith(word.orEmpty())) ->
            Amount.Counted(quantity, CookingGlossary.measure(parsed.unit))
        scaled != null -> Amount.Scaled(quantity, scaled)
        word == null -> Amount.Counted(quantity, "")
        else -> Amount.Counted(
            quantity,
            COUNT_LABELS[word.removeSuffix("s")] ?: CookingGlossary.measure(parsed.unit)
        )
    }
}

/** Các dòng của một nguyên liệu: mỗi loại lượng một dòng, ghi chú nằm chung dòng đầu. */
private fun linesOf(entries: List<Entry>): List<PlanShoppingLine> {
    val name = entries.first().name
    val (unmeasured, measured) = entries.partition { it.amount is Amount.Unmeasured }
    val note = unmeasured.map { (it.amount as Amount.Unmeasured).text }
        .filter { it.isNotBlank() }
        .let { texts ->
            // "Vừa ăn" chỉ cần nhắc một lần, nhưng "1-2 muỗng canh" của hai món là cần gấp đôi.
            val (amounts, remarks) = texts.partition { it.any(Char::isDigit) }
            amounts + remarks.distinct()
        }
        .joinToString(", ")
    if (measured.isEmpty()) {
        return listOf(PlanShoppingLine(name, 1.0, note = note, dishes = entries.dishes()))
    }
    return measured
        .groupBy { entry ->
            when (val amount = entry.amount) {
                is Amount.Scaled -> amount.unit.kind
                is Amount.Counted -> amount.unit
                is Amount.Unmeasured -> error("đã tách ở trên")
            }
        }
        .values
        .mapIndexed { index, group ->
            val (quantity, unit) = total(group.map { it.amount })
            PlanShoppingLine(
                name = name,
                quantity = quantity.rounded(),
                unit = unit,
                note = if (index == 0) note else "",
                dishes = (if (index == 0) group + unmeasured else group).dishes()
            )
        }
}

private fun List<Entry>.dishes(): List<String> = map { it.dish }.distinct()

private fun total(amounts: List<Amount>): Pair<Double, String> {
    val counted = amounts.filterIsInstance<Amount.Counted>()
    if (counted.isNotEmpty()) return counted.sumOf { it.quantity } to counted.first().unit

    val scaled = amounts.filterIsInstance<Amount.Scaled>()
    val unit = scaled.first().unit
    val isSpoonOrCup = unit.kind == Kind.VOLUME &&
        unit != ScaledUnit.MILLILITRE && unit != ScaledUnit.LITRE
    if (isSpoonOrCup && scaled.all { it.unit == unit }) {
        return scaled.sumOf { it.quantity } to unit.label
    }
    val base = scaled.sumOf { it.quantity * it.unit.factor }
    val (small, big) = when (unit.kind) {
        Kind.MASS -> ScaledUnit.GRAM to ScaledUnit.KILOGRAM
        Kind.VOLUME -> ScaledUnit.MILLILITRE to ScaledUnit.LITRE
    }
    return when {
        base >= big.factor -> base / big.factor to big.label
        base >= 1.0 -> base.rounded(0) to small.label
        else -> base to small.label
    }
}

private fun String.key(): String = trim().lowercase(Locale.ROOT)

private fun Double.rounded(scale: Int = 2): Double =
    BigDecimal.valueOf(this).setScale(scale, RoundingMode.HALF_UP).toDouble()
