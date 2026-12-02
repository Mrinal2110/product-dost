package app.dost.ledger

/**
 * Turns a short English declaration into a sale draft.
 *
 *   "sold ten teas, two at eight"         -> 10 tea, 2 at ₹8
 *   "80 teas today, ten went for 8"       -> day total 80 tea, 10 at ₹8
 *   "3 samosa at 12 each"                 -> 3 samosa, all at ₹12
 *
 * Works on typed text or speech-to-text output. Prices are whole rupees.
 * When the sentence is unclear it returns [ParseResult.NeedsClarification]
 * instead of guessing; the app should repeat back and ask.
 *
 * English only for the prototype. Other languages get their own parser.
 */
class SaleParser(private val products: List<Product>) {

    sealed interface ParseResult {
        data class Parsed(val draft: SaleDraft) : ParseResult
        data class NeedsClarification(val reason: Reason) : ParseResult
    }

    enum class Reason {
        NO_PRODUCT,       // no known product mentioned
        MANY_PRODUCTS,    // more than one product; ask for one at a time
        NO_QUANTITY,      // product found but no number before it
        AMBIGUOUS_PRICE,  // "for 96": per item or for all?
        TOO_MANY_BARGAINED, // "5 teas, 7 at 8"
    }

    /** A sale ready to become a [SaleEntry] once it gets an id and a day. */
    data class SaleDraft(
        val product: Product,
        val qty: Int,
        val bargained: List<PriceTier>,
        val isDayTotal: Boolean,
    ) {
        fun toEntry(id: String, day: java.time.LocalDate, source: Source) =
            SaleEntry(id, day, source, product.id, qty, product.listPrice, bargained, isDayTotal)
    }

    fun parse(text: String): ParseResult {
        val norm = normalize(text)

        val mentions = products.mapNotNull { p ->
            val m = productRegex(p).find(norm) ?: return@mapNotNull null
            p to m
        }
        if (mentions.isEmpty()) {
            val named = products.any { p -> nameRegex(p).containsMatchIn(norm) }
            return ParseResult.NeedsClarification(if (named) Reason.NO_QUANTITY else Reason.NO_PRODUCT)
        }
        if (mentions.map { it.first.id }.distinct().size > 1) {
            return ParseResult.NeedsClarification(Reason.MANY_PRODUCTS)
        }
        val (product, match) = mentions.first()
        val qty = match.groupValues[1].toIntOrNull()
            ?: return ParseResult.NeedsClarification(Reason.NO_QUANTITY)
        if (qty <= 0) return ParseResult.NeedsClarification(Reason.NO_QUANTITY)

        val tiers = mutableListOf<PriceTier>()
        var rest = norm.substring(match.range.last + 1)

        // "<product> at 8" / "<product> 8 each" right after the quantity: every unit at that price.
        WHOLE_PRICE.find(rest)?.let { m ->
            tiers += PriceTier(qty, rupees(firstNumber(m)))
            rest = rest.removeRange(m.range)
        }
        for (m in TIER.findAll(rest)) {
            val n = m.groupValues[1].toInt()
            val price = m.groupValues.drop(2).first { it.isNotEmpty() }.toLong()
            if (n > 0) tiers += PriceTier(n, rupees(price))
        }
        if (tiers.isEmpty() && AMBIGUOUS_FOR.containsMatchIn(rest)) {
            return ParseResult.NeedsClarification(Reason.AMBIGUOUS_PRICE)
        }
        if (tiers.sumOf { it.qty } > qty) return ParseResult.NeedsClarification(Reason.TOO_MANY_BARGAINED)

        val isDayTotal = DAY_TOTAL.containsMatchIn(norm)
        return ParseResult.Parsed(SaleDraft(product, qty, mergeListPriceTiers(tiers, product), isDayTotal))
    }

    /** "2 at 10" when tea is ₹10 is not bargaining; drop such tiers. */
    private fun mergeListPriceTiers(tiers: List<PriceTier>, p: Product) =
        tiers.filter { it.unitPrice != p.listPrice }

    private fun nameRegex(p: Product): Regex {
        val alt = (p.aliases + p.name).joinToString("|") { Regex.escape(it.lowercase()) }
        return Regex("""\b(?:$alt)(?:e?s)?\b""")
    }

    private fun productRegex(p: Product): Regex {
        val names = (p.aliases + p.name).map { Regex.escape(it.lowercase()) }
        val alt = names.joinToString("|")
        // number, optional unit word ("cups of"), product name with optional plural
        return Regex("""(\d+) (?:(?:cups?|plates?|glass(?:es)?|packets?|pieces?) (?:of )?)?(?:$alt)(?:e?s)?\b""")
    }

    companion object {
        /** Price for every unit, right after the product: "at 8", "8 each", "for 8 each". */
        private val WHOLE_PRICE = Regex("""^ ?(?:at (\d+)|(?:for )?(\d+) each)\b""")

        /** Some units at a price: "2 at 8", "10 went for 8", "2 were 8", "2 for 8 each". */
        private val TIER = Regex("""\b(\d+) (?:[a-z]+ )?(?:at (\d+)|went for (\d+)|were (\d+)|for (\d+) each)""")

        /** "for 16" without "each" may be a total for several items: ask. */
        private val AMBIGUOUS_FOR = Regex("""\bfor \d+\b(?! each)""")

        private fun firstNumber(m: MatchResult) = m.groupValues.drop(1).first { it.isNotEmpty() }.toLong()
        private val DAY_TOTAL = Regex("""\b(today|total|in all|whole day|all day|altogether)\b""")

        private val UNITS = mapOf(
            "zero" to 0, "one" to 1, "a" to 1, "an" to 1, "two" to 2, "three" to 3, "four" to 4,
            "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
            "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
            "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19,
        )
        private val TENS = mapOf(
            "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
            "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
        )
        private val FILLER = setOf("rupees", "rupee", "rs", "inr", "only", "and", "of", "the", "i", "sold", "we")

        /** Lowercase, strip punctuation and currency words, turn number words into digits. */
        fun normalize(text: String): String {
            val raw = text.lowercase()
                .replace("₹", " ")
                .replace(Regex("""(\d),(\d)"""), "$1$2")
                .replace(Regex("""[^a-z0-9 ]"""), " ")
                .split(Regex("\\s+")).filter { it.isNotBlank() }

            val out = mutableListOf<String>()
            var i = 0
            while (i < raw.size) {
                val (value, used) = readNumber(raw, i)
                if (used > 0) {
                    out += value.toString(); i += used
                } else {
                    if (raw[i] !in FILLER) out += raw[i]
                    i++
                }
            }
            return out.joinToString(" ")
        }

        private enum class Last { NONE, DIGITS, UNIT, TENS, HUNDRED }

        /**
         * Reads "a hundred and twenty five", "eighty", "2", "a dozen".
         * Returns value and tokens used (0 used = not a number).
         * Adjacent separate numbers ("two eight") are not merged.
         */
        private fun readNumber(t: List<String>, start: Int): Pair<Int, Int> {
            var i = start
            var value = 0
            var last = Last.NONE
            fun at(k: Int) = t.getOrNull(i + k)
            loop@ while (i < t.size) {
                val w = t[i]
                when {
                    last == Last.NONE && w.all { it.isDigit() } -> { value = w.toInt(); last = Last.DIGITS; i++ }
                    last == Last.NONE && (w == "a" || w == "an") -> { value = 1; last = Last.UNIT; i++ }
                    w in TENS && (last == Last.NONE || last == Last.HUNDRED) -> {
                        value += TENS.getValue(w); last = Last.TENS; i++
                    }
                    w in UNITS && w != "a" && w != "an" &&
                        (last == Last.NONE || last == Last.TENS || last == Last.HUNDRED) -> {
                        value += UNITS.getValue(w); last = Last.UNIT; i++
                    }
                    w == "hundred" && (last == Last.UNIT || last == Last.DIGITS) && value in 1..99 -> {
                        value *= 100; last = Last.HUNDRED; i++
                        if (at(0) == "and" && at(1)?.let { it in UNITS || it in TENS } == true) i++
                    }
                    w == "dozen" && (last == Last.UNIT || last == Last.DIGITS) -> {
                        value *= 12; i++; break@loop
                    }
                    else -> break@loop
                }
            }
            if (last == Last.NONE) return 0 to 0
            // A lone "a"/"an" not followed by a noun-like quantity still means one ("sold a tea").
            return value to (i - start)
        }
    }
}
