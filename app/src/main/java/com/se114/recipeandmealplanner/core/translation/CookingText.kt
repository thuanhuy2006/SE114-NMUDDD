package com.se114.recipeandmealplanner.core.translation

/**
 * Xử lý văn bản nấu ăn trước và sau khi dịch.
 *
 * ML Kit dịch theo nghĩa phổ thông nên hay sai thuật ngữ bếp ("stock" thành "cổ phiếu", "lime" thành
 * "vôi"). [prepare] viết lại câu tiếng Anh bằng từ mà ML Kit dịch đúng; [polish] sửa các từ còn sai.
 * Các quy tắc được chọn bằng cách dịch thử 53 công thức thật của TheMealDB.
 */
internal object CookingText {

    private val FRACTIONS = mapOf(
        '½' to "1/2", '⅓' to "1/3", '⅔' to "2/3", '¼' to "1/4", '¾' to "3/4", '⅕' to "1/5",
        '⅛' to "1/8", '⅜' to "3/8", '⅝' to "5/8", '⅞' to "7/8"
    )
    private val SPACES = Regex("\\s+")
    private val SENTENCE_BREAK = Regex("""(?<=[.!?])\s+(?=[A-Z0-9"“(])""")
    private val NUMBER = Regex("\\d+")

    /** Viết lại câu tiếng Anh cho dễ dịch; không làm đổi số lượng. */
    fun prepare(english: String): String {
        val text = buildString {
            english.forEach { char ->
                val fraction = FRACTIONS[char]
                when {
                    fraction == null -> append(if (char == '⁄') '/' else char)
                    lastOrNull()?.isDigit() == true -> append(' ').append(fraction)
                    else -> append(fraction)
                }
            }
        }.replace(SPACES, " ")
        return REWRITES.fold(text) { current, (pattern, replacement) ->
            pattern.replace(current, replacement)
        }.trim().capitalizeFirst()
    }

    /** Sửa từ dịch sai, chỉ khi câu gốc thật sự nói tới thứ đó. */
    fun polish(preparedEnglish: String, vietnamese: String): String =
        CORRECTIONS.fold(vietnamese) { current, rule ->
            if (rule.source == null || rule.source.containsMatchIn(preparedEnglish)) {
                rule.wrong.replace(current, rule.right)
            } else {
                current
            }
        }.trim().capitalizeFirst()

    fun splitSentences(line: String): List<String> =
        line.split(SENTENCE_BREAK).map { it.trim() }.filter { it.isNotEmpty() }

    /** Bản dịch phải giữ đủ mọi con số, vì sai định lượng hay nhiệt độ là hỏng món. */
    fun hasSameNumbers(a: String, b: String): Boolean = numbersOf(a) == numbersOf(b)

    private fun numbersOf(text: String): List<String> =
        NUMBER.findAll(text).map { it.value }.sorted().toList()

    private fun String.capitalizeFirst(): String = replaceFirstChar { it.uppercase() }

    private class Correction(val source: Regex?, val wrong: Regex, val right: String)

    private fun rewrite(pattern: String, replacement: String) =
        Regex(pattern, RegexOption.IGNORE_CASE) to replacement

    private fun correct(source: String?, wrong: String, right: String) = Correction(
        source = source?.let { Regex(it, RegexOption.IGNORE_CASE) },
        wrong = Regex(wrong, RegexOption.IGNORE_CASE),
        right = right
    )

    /** Thứ tự quan trọng: quy tắc sau chạy trên kết quả của quy tắc trước. */
    private val REWRITES = listOf(
        rewrite("""^heat oven\b|\bheat oven\b""", "heat the oven"),
        rewrite("""\btender\b""", "soft"),
        rewrite(""", covered,""", ", with the lid on,"),
        rewrite("""\bcasserole(?: dish)?\b""", "pot"),
        rewrite("""\bslaw\b""", "shredded vegetables"),
        rewrite("""\bdollop\b""", "put"),
        rewrite("""\bin a ((?:large |small |shallow )?)dish\b""", "in a \$1bowl"),
        rewrite("""\b(large|shallow) dish\b""", "\$1 plate"),
        rewrite("""\b(coriander|cilantro|mint|parsley|basil|thyme) sprigs\b""", "\$1 leaves"),
        rewrite("""\bsprigs of (?:fresh )?(coriander|cilantro|mint|parsley|basil|thyme)\b""", "\$1 leaves"),
        rewrite("""\bspoon (?=(?:the|over|some|a|into|it)\b|\d)""", "put "),
        rewrite("""\b(\d+) ?°? ?C ?/ ?(?:fan ?)?(\d+) ?°? ?C(?: ?fan)?(?: ?/ ?gas(?: mark)? ?\d*)?""", "\$1 degrees C (\$2 degrees C with fan)"),
        rewrite("""(?<=\d) ?°? ?C\b""", " degrees C"),
        rewrite("""(?<=\d) ?°? ?F\b""", " degrees F"),
        rewrite("""\bdrain(?:ed)? (?:briefly |well )?on (?:some )?(?:kitchen paper|paper towels?|kitchen towels?)\b""", "put on paper towel to absorb the oil"),
        rewrite("""\bseason (.{1,40}?) with salt and (?:black )?pepper\b""", "add salt and pepper to \$1"),
        rewrite("""^for the ([\w ]{3,30}?), """, "To make the \$1, "),
        rewrite("""\bdrizzle over\b""", "pour over"),
        rewrite("""\ba drizzle of\b""", "a little"),
        rewrite("""\bdrizzle with\b""", "add"),
        rewrite("""\bdrizzle\b""", "pour"),
        rewrite("""\bdrizzling consistency\b""", "thin sauce"),
        rewrite("""\bturn over\b""", "flip over"),
        rewrite("""\bturn (them|it)(?! (?:down|off|out|up))\b""", "flip \$1"),
        rewrite("""\bturn out the dough\b""", "take out the dough"),
        rewrite("""\bleave to rest\b|\blet (?:it |the \w+ )?rest\b|\b(?:set aside|leave) to rest\b""", "leave it"),
        rewrite("""\bjust (?=cooked|tender|cover|soft)""", ""),
        rewrite("""\bhalve\b""", "cut in half"),
        rewrite("""\bfluff\b""", "loosen"),
        rewrite("""\bzest\b""", "peel"),
        rewrite("""\bwhisk(?! (?:the |in the )?(?:eggs?|egg whites?)\b)""", "mix"),
        rewrite("""\bcombine\b""", "mix"),
        rewrite("""\bwarm through\b""", "heat up"),
        rewrite("""\bknob of\b""", "piece of"),
        rewrite("""\bmatchsticks\b""", "thin strips"),
        rewrite("""\bpetits? pois\b""", "green peas"),
        rewrite("""\bparcels?\b""", "packages"),
        rewrite("""\bcoat (?=the|both|each)""", "cover "),
        rewrite("""\bconsistency\b""", "thickness"),
        rewrite("""\bscattered with\b""", "with"),
        rewrite("""\bruns clear\b""", "is clear"),
        rewrite("""\bmarinade\b""", "marinade sauce"),
        rewrite("""\btbsps?\b\.?|\btbs\b\.?|\btblsp\b\.?""", "tablespoons"),
        rewrite("""\btsps?\b\.?""", "teaspoons"),
        rewrite("""(\d)\s*mins?\b\.?""", "\$1 minutes"),
        rewrite("""\bmins?\b\.?""", "minutes"),
        rewrite("""(\d)\s*hrs?\b\.?""", "\$1 hours"),
        rewrite("""(\d)\s*secs?\b\.?""", "\$1 seconds"),
        rewrite("""\bstock cubes?\b""", "bouillon cube"),
        rewrite("""\bstock\b""", "broth"),
        rewrite("""\bfollowing (?:the )?pack(?:et|age)? instructions\b|\baccording to (?:the )?pack(?:et|age)? instructions\b""", "as instructed on the package"),
        rewrite("""\bchar on all sides\b""", "cook until slightly burnt on all sides"),
        rewrite("""\bonce charred\b""", "when slightly burnt"),
        rewrite("""\bcharred\b""", "slightly burnt"),
        rewrite("""\bturn the heat right down\b|\b(?:turn|reduce|lower|bring) (?:the heat |it |down |the heat down )?(?:down )?to a (?:gentle )?simmer\b|\bturn (?:down the heat|the heat down)(?: to low)?\b|\breduce the heat(?! to)\b|\blower the heat\b""", "reduce the heat to low"),
        rewrite("""\bbring (.{1,40}?) (?:up )?to (?:the|a) boil\b""", "boil \$1"),
        rewrite("""\bbring to (?:the|a) (?:gentle )?(?:boil|simmer)\b""", "boil"),
        rewrite("""\bsimmer(?:ed)?\b""", "cook on low heat"),
        rewrite("""\bsimmering\b""", "cooking on low heat"),
        rewrite("""\bover (?:a |an )?(?:low|gentle) heat\b""", "on low heat"),
        rewrite("""\bover (?:a )?medium[- ]high heat\b|\bover (?:a )?high heat\b""", "over a high heat"),
        rewrite("""\bover (?:a )?medium[- ]low heat\b""", "on low heat"),
        rewrite("""\bover (?:a )?(?:medium|moderate) heat\b""", "on medium heat"),
        rewrite("""\b(?:remove|take) (?:it |the \w+ )?(?:from|off) the heat\b""", "turn off the stove"),
        rewrite("""\bheat gently\b""", "heat on low heat"),
        rewrite("""\btipping\b""", "pouring"),
        rewrite("""\btip (?=(?:the|in|into|onto|out|it|them|everything|over)\b)""", "put "),
        rewrite("""\bput in the\b""", "add the"),
        rewrite("""\bsit (?=(?:the|it|them)\b)""", "place "),
        rewrite("""\bpop (?=(?:the|it|them|in|into|on|onto)\b)""", "put "),
        rewrite("""\bpile (?=(?:the|it|them|in|into|on|onto)\b)""", "put "),
        rewrite("""\bheaped |\bheaping |\blevel (?=t)""", ""),
        rewrite("""\bsplash (?:in|over)\b""", "add"),
        rewrite("""\bsplash of\b""", "little"),
        rewrite("""\bcling ?film\b|\bplastic wrap\b|\bsaran wrap\b""", "food wrap"),
        rewrite("""\btea towel\b""", "cloth"),
        rewrite("""\bchopping board\b""", "cutting board"),
        rewrite("""\boiled cutting board\b""", "cutting board coated with oil"),
        rewrite("""\boiled plate\b""", "plate coated with oil"),
        rewrite("""\bslotted spoon or spider\b""", "slotted spoon"),
        rewrite("""\bvegetable peeler\b""", "knife"),
        rewrite("""\bheatproof\b""", "heat resistant"),
        rewrite("""\bserving (?=(?:bowl|plate|dish|platter))""", ""),
        rewrite("""\bbefore straining\b""", "then filter the broth"),
        rewrite("""\bstrain\b""", "filter"),
        rewrite("""\bdrain(?:ed)? and refresh under\b""", "pour out the water and rinse under"),
        rewrite("""\brefresh under\b""", "rinse under"),
        rewrite("""\bdrain (the|them|it)\b""", "pour out the water from \$1"),
        rewrite("""\bdrain well\b|\bdrain\b""", "pour out the water"),
        rewrite("""\bseason (?:well |generously |lightly )?with\b""", "add"),
        rewrite("""\bseason (?:well )?to taste\b""", "add salt and pepper to taste"),
        rewrite("""\bto season\b""", "to add flavor"),
        rewrite("""\bseason (?:the|well|both)\b""", "add salt and pepper to the"),
        rewrite("""\bseasoning\b""", "salt and pepper"),
        rewrite("""\bblitz\b|\bwhizz\b|\bwhiz\b""", "blend"),
        rewrite("""\bscrunch\b""", "squeeze"),
        rewrite("""\btoss(?:ing)? (?:together|around|well)\b""", "mix well"),
        rewrite("""\btossing\b""", "mixing"),
        rewrite("""\btoss\b""", "mix"),
        rewrite("""\bscatter(?:ed)? (?:over |with |on )+""", "sprinkle with "),
        rewrite("""\bscatter\b""", "sprinkle"),
        rewrite("""\bsprinkle over\b""", "sprinkle with"),
        rewrite("""\bstir (?:in|through) (?!batches)""", "add "),
        rewrite("""\bstir into\b""", "add to"),
        rewrite("""\bfold in\b""", "gently mix in"),
        rewrite("""\bbubble the\b""", "boil the"),
        rewrite("""\bbubble\b""", "boil"),
        rewrite("""\bin batches\b""", "in several small portions"),
        rewrite("""\bset aside\b""", "put it aside"),
        rewrite("""\btopping each with (.+?)(?=[.,;]|$)""", "and put \$1 on top"),
        rewrite("""\btop (?:each |it |them |the \w+ )?(?:bowl )?with (.+?)(?=[.,;]|$)""", "put \$1 on top"),
        rewrite("""\bsplit between\b|\bdivide between\b""", "divide into"),
        rewrite("""\bdivide (.{1,40}?) between\b""", "divide \$1 into"),
        rewrite("""\bserved? scattered with\b|\bserve sprinkled with\b""", "sprinkle with"),
        rewrite("""\band serve\b(?=\s*[.!]|$|\s+immediately)""", "and enjoy"),
        rewrite("""\bto serve\b""", "when eating"),
        rewrite("""\bserve\b""", "eat"),
        rewrite("""\benjoy immediately\b""", "eat immediately"),
        rewrite("""\bdressing\b""", "salad sauce"),
        rewrite("""\bgarnish(?:ed)?\b""", "decorate"),
        rewrite("""\bveggies\b""", "vegetables"),
        rewrite("""\bbroil(ing|ed)?\b""", "grill"),
        rewrite("""\b(pork|beef|lamb|turkey|chicken) mince\b""", "minced \$1"),
        rewrite("""\bground (pork|beef|lamb|turkey|chicken)\b""", "minced \$1"),
        rewrite("""\bspring onions?\b|\bscallions?\b""", "green onions"),
        rewrite("""\bchill?i(?:e?s)?(?= sauce)""", "chili"),
        rewrite("""\bred chill?ies\b|\bchill?ies\b|\bchillis\b""", "chili peppers"),
        rewrite("""\bchilli\b""", "chili"),
        rewrite("""\bsoy\b(?! ?(?:sauce|milk|bean|and))""", "soy sauce"),
        rewrite("""\bsoy and\b""", "soy sauce and"),
        rewrite("""\bbean ?sprouts\b""", "bean sprouts"),
        rewrite("""\b(?:rice paper|spring roll) (?:sheets?|wrappers?|rounds?)\b""", "rice paper"),
        rewrite("""\bcorn ?(?:flour|starch)\b""", "corn flour"),
        rewrite("""\bskin[- ]side[- ]down\b""", "with the skin facing down"),
        rewrite("""\bskin[- ]side[- ]up\b""", "with the skin facing up"),
        rewrite("""\bcut[- ]side[- ]down\b""", "with the cut side facing down"),
        rewrite("""\buntil syrupy\b""", "until thick"),
        rewrite("""\bthe filling\b""", "the meat mixture"),
        rewrite("""\bfilling\b""", "meat mixture"),
        rewrite("""\bswirl(?:ing)?\b""", "shaking"),
        rewrite("""\bby the cooker\b""", "next to the stove"),
        rewrite("""\bwarmed through\b|\bheated through\b""", "hot"),
        rewrite("""\bcooked through\b""", "fully cooked"),
        rewrite("""\bline (a|the) (.{3,30}?) with\b""", "cover the bottom of \$1 \$2 with"),
        rewrite("""\bbaking parchment\b|\bparchment paper\b|\bgreaseproof paper\b""", "baking paper"),
        rewrite("""\btaste and\b""", "taste it and"),
        rewrite("""\bpak choi\b|\bpak choy\b|\bbok choi\b|\bbok choy\b""", "bok choy"),
        rewrite("""\bcook over low heat\b""", "cook on low heat")
    )

    private val CORRECTIONS = listOf(
        correct("""\blimes?\b""", """vôi""", "chanh"),
        correct("""\bbroth\b""", """cổ phiếu""", "nước dùng"),
        correct(null, """hành (?:tây )?mùa xuân""", "hành lá"),
        correct("""\bgreen onions?\b""", """hành (?:tây )?xanh""", "hành lá"),
        correct("""\brice paper\b""", """giấy (?:cơm|gạo)""", "bánh tráng"),
        correct("""\brice paper\b""", """tờ giấy""", "bánh tráng"),
        correct("""\bfood wrap\b""", """bọc thực phẩm(?: bằng nhựa)?""", "màng bọc thực phẩm"),
        correct("""\bslotted spoon\b""", """(?:muỗng|thìa) có rãnh""", "muôi thủng"),
        correct("""\bbean sprouts\b""", """mầm đậu""", "giá đỗ"),
        correct("""\bchili""", """chilli|chili""", "ớt"),
        correct("""\bshallots?\b""", """hẹ tây|hẹ""", "hành tím"),
        correct("""\bcorn flour\b""", """bột ngô""", "bột bắp"),
        correct(null, """cilantro""", "rau mùi"),
        correct("""\bpalm sugar\b""", """đường cọ""", "đường thốt nốt"),
        correct("""\bbok choy\b""", """bok ch?oy""", "cải thìa"),
        correct("""\blow heat\b""", """quá nhiệt|ở nhiệt độ thấp|trên nhiệt độ thấp""", "trên lửa nhỏ"),
        correct("""\bmedium heat\b""", """(?:trên|ở) nhiệt độ trung bình|trên nhiệt trung bình""", "trên lửa vừa"),
        correct("""\bhigh heat\b""", """(?:trên|ở) nhiệt độ cao|trên lửa cao""", "trên lửa lớn"),
        correct("""\breduce the heat\b""", """giảm nhiệt(?: độ)?(?: xuống)? thấp""", "giảm nhỏ lửa"),
        correct("""\bincrease the heat\b""", """tăng nhiệt(?: độ)?""", "tăng lửa"),
        correct("""\bin several small portions\b""", """trong một số phần nhỏ""", "thành nhiều mẻ nhỏ"),
        correct("""\bcooked? rice\b|\brice\b""", """lúa""", "cơm"),
        correct("""\btablespoon""", """thìa canh""", "muỗng canh"),
        correct("""\bfrying pan\b""", """chảo rán""", "chảo"),
        correct("""\bbaking paper\b""", """giấy nướng bánh|giấy nướng""", "giấy nến"),
        correct(null, """crigs|sprigs""", "nhánh"),
        correct(null, """thành phần""", "nguyên liệu"),
        correct("""\bforks?\b""", """ngã ba|cái dĩa""", "cái nĩa"),
        correct("""\bmedium rare\b""", """trung bình hiếm|hiếm vừa""", "chín tái"),
        correct("""\bsea bass\b""", """(?:cá )?(?:bass biển|biển bass|vược biển|bass)""", "cá chẽm"),
        correct("""\baside\b""", """(?:đặt|cất|để) (?:nó |chúng )?sang một bên""", "để riêng"),
        correct(null, """(?:củ )?hành lá (?:màu )?xanh(?: lá cây)?|củ hành lá""", "hành lá"),
        correct("""\bbean sprouts\b""", """đậu đậu|bệp""", "giá đỗ"),
        correct("""\bcurry paste\b""", """bột cà ri|dán cà ri""", "sốt cà ri"),
        correct("""\bplates?\b""", """(?<![a-zà-ỹ])tấm(?= phủ|[ .,]|$)""", "đĩa"),
        correct("""\bherbs?\b""", """(?:các loại )?thảo mộc""", "rau thơm"),
        correct("""\bpackages?\b""", """bưu kiện""", "gói"),
        correct("""\bbrush\b""", """chải""", "phết"),
        correct("""\buntil\b""", """(?<=khi )Vàng""", "vàng"),
        correct("""\bpaper towel\b""", """khăn giấy""", "giấy thấm dầu"),
        correct("""\bheat\b""", """tắt nhiệt""", "tắt lửa"),
        correct("""\bdegrees\b""", """ở tốc độ""", "ở"),
        correct("""\bchili peppers\b""", """ớt ớt""", "ớt"),
        correct("""\bwedges?\b""", """nêm""", "miếng"),
        correct("""\bremove\b""", """loại bỏ""", "lấy ra"),
        correct("""\bfish sauce\b""", """nước sốt cá|sốt cá""", "nước mắm"),
        correct("""\b(?:pork|bacon|ham|lard)\b""", """lợn""", "heo")
    )
}
