package games.linn.translator.engine

/**
 * Spells out digits for the Ukrainian Piper voice, which is trained on letters only and
 * silently drops "120/80", doses, room numbers etc. Cardinal, masculine/nominative form.
 */
object UkrainianNumbers {
    private val ones = listOf("", "один", "два", "три", "чотири", "п'ять", "шість", "сім", "вісім", "дев'ять")
    private val onesFem = listOf("", "одна", "дві") + ones.drop(3)
    private val teens = listOf("десять", "одинадцять", "дванадцять", "тринадцять", "чотирнадцять", "п'ятнадцять",
        "шістнадцять", "сімнадцять", "вісімнадцять", "дев'ятнадцять")
    private val tens = listOf("", "", "двадцять", "тридцять", "сорок", "п'ятдесят", "шістдесят", "сімдесят", "вісімдесят", "дев'яносто")
    private val hundreds = listOf("", "сто", "двісті", "триста", "чотириста", "п'ятсот", "шістсот", "сімсот", "вісімсот", "дев'ятсот")

    private data class Scale(val one: String, val few: String, val many: String, val feminine: Boolean)

    private val scales = listOf(
        1_000_000_000L to Scale("мільярд", "мільярди", "мільярдів", false),
        1_000_000L to Scale("мільйон", "мільйони", "мільйонів", false),
        1_000L to Scale("тисяча", "тисячі", "тисяч", true),
    )

    private val number = Regex("""\d+(?:[.,]\d+)?""")

    fun verbalize(text: String): String = number.replace(text) { m ->
        val parts = m.value.split('.', ',')
        val whole = parts[0].toBigInteger()
        if (whole.bitLength() > 40) return@replace m.value.toList().joinToString(" ") { digit(it) }
        val head = spell(whole.toLong())
        if (parts.size == 1) head else "$head кома ${spell(parts[1].toLong())}"
    }

    fun spell(n: Long): String {
        if (n == 0L) return "нуль"
        var rest = n
        val words = mutableListOf<String>()
        for ((size, scale) in scales) {
            val count = (rest / size).toInt()
            if (count > 0) {
                words += below1000(count, scale.feminine)
                words += form(count, scale)
                rest %= size
            }
        }
        words += below1000(rest.toInt(), feminine = false)
        return words.filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun below1000(n: Int, feminine: Boolean): List<String> {
        val h = n / 100
        val t = (n % 100) / 10
        val o = n % 10
        val unit = if (feminine) onesFem else ones
        return listOf(hundreds[h]) + if (t == 1) listOf(teens[o]) else listOf(tens[t], unit[o])
    }

    private fun form(count: Int, s: Scale): String {
        val lastTwo = count % 100
        val last = count % 10
        return when {
            lastTwo in 11..14 -> s.many
            last == 1 -> s.one
            last in 2..4 -> s.few
            else -> s.many
        }
    }

    private fun digit(c: Char) = if (c.isDigit()) spell((c - '0').toLong()) else ""
}
