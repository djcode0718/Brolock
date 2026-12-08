package com.tableguard.app.domain

/**
 * Pure Kotlin speech-to-integer normalizer tailored for offline English / Indian-English STT
 * outputs during multiplication table recitation (tables 3..9, answers 3..90).
 */
object SpeechNumberParser {

    private val UNITS: Map<String, Int> = mapOf(
        "zero" to 0,
        "oh" to 0,
        "one" to 1,
        "won" to 1,
        "wan" to 1,
        "two" to 2,
        "to" to 2,
        "too" to 2,
        "tu" to 2,
        "three" to 3,
        "tree" to 3,
        "free" to 3,
        "thee" to 3,
        "tri" to 3,
        "four" to 4,
        "for" to 4,
        "fore" to 4,
        "foor" to 4,
        "five" to 5,
        "fife" to 5,
        "hive" to 5,
        "six" to 6,
        "sex" to 6,
        "sicks" to 6,
        "sics" to 6,
        "seven" to 7,
        "sevan" to 7,
        "saven" to 7,
        "eight" to 8,
        "ate" to 8,
        "ait" to 8,
        "aight" to 8,
        "hate" to 8,
        "nine" to 9,
        "nin" to 9,
        "nyne" to 9,
        "nien" to 9,
        "nein" to 9
    )

    private val TEENS: Map<String, Int> = mapOf(
        "ten" to 10,
        "tin" to 10,
        "eleven" to 11,
        "twelve" to 12,
        "twelf" to 12,
        "thirteen" to 13,
        "thurteen" to 13,
        "fourteen" to 14,
        "forteen" to 14,
        "fifteen" to 15,
        "sixteen" to 16,
        "seventeen" to 17,
        "eighteen" to 18,
        "ateen" to 18,
        "nineteen" to 19,
        "ninteen" to 19
    )

    private val TENS: Map<String, Int> = mapOf(
        "twenty" to 20,
        "tweny" to 20,
        "thirty" to 30,
        "thurty" to 30,
        "forty" to 40,
        "fourty" to 40,
        "fifty" to 50,
        "sixty" to 60,
        "sexty" to 60,
        "seventy" to 70,
        "eighty" to 80,
        "aty" to 80,
        "eightty" to 80,
        "ninety" to 90,
        "ninty" to 90
    )

    private val TENS_PREFIXES = listOf(
        "twenty", "thirty", "forty", "fourty", "fifty", "sixty", "seventy", "eighty", "ninety"
    )

    private val NON_ALPHANUMERIC_REGEX = Regex("[^a-z0-9]+")
    private val DIGITS_ONLY_REGEX = Regex("^\\d+$")

    /**
     * Extracts the last valid integer spoken in [rawText], or `null` if no number is present.
     */
    fun parseLastNumber(rawText: String): Int? = parseAllNumbers(rawText).lastOrNull()

    /**
     * Extracts all integers recognized in [rawText] in left-to-right order.
     */
    fun parseAllNumbers(rawText: String): List<Int> {
        if (rawText.isBlank()) return emptyList()

        val cleaned = rawText
            .lowercase()
            .replace(NON_ALPHANUMERIC_REGEX, " ")
            .trim()
        if (cleaned.isEmpty()) return emptyList()

        val rawTokens = cleaned.split(" ").filter { it.isNotEmpty() }
        val tokens = expandFusedCompoundWords(rawTokens)

        val results = mutableListOf<Int>()
        var pendingTens: Int? = null

        fun flushPending() {
            pendingTens?.let { results.add(it) }
            pendingTens = null
        }

        for (token in tokens) {
            if (DIGITS_ONLY_REGEX.matches(token)) {
                val number = token.toIntOrNull()
                if (number != null && number in 0..999) {
                    val currentTens = pendingTens
                    if (currentTens != null && number in 1..9) {
                        results.add(currentTens + number)
                        pendingTens = null
                    } else {
                        flushPending()
                        if (number in 20..90 && number % 10 == 0) {
                            pendingTens = number
                        } else {
                            results.add(number)
                        }
                    }
                } else {
                    flushPending()
                }
                continue
            }

            if (token == "hundred") {
                if (pendingTens == null && results.isNotEmpty() && results.last() in 1..9) {
                    val base = results.removeAt(results.lastIndex)
                    results.add(base * 100)
                } else {
                    flushPending()
                    results.add(100)
                }
                continue
            }

            val tensVal = TENS[token]
            if (tensVal != null) {
                flushPending()
                pendingTens = tensVal
                continue
            }

            val teenVal = TEENS[token]
            if (teenVal != null) {
                flushPending()
                results.add(teenVal)
                continue
            }

            val unitVal = UNITS[token]
            if (unitVal != null) {
                val currentTens = pendingTens
                if (currentTens != null && unitVal in 1..9) {
                    results.add(currentTens + unitVal)
                    pendingTens = null
                } else {
                    flushPending()
                    results.add(unitVal)
                }
                continue
            }

            // Ignore filler word like "and" between compound words only if irrelevant; flush pending tens
            // so "twenty uh four" still doesn't accidentally merge across long pauses unless adjacent.
            if (token != "and") {
                flushPending()
            }
        }

        flushPending()
        return results
    }

    private fun expandFusedCompoundWords(tokens: List<String>): List<String> {
        val expanded = ArrayList<String>(tokens.size)
        for (token in tokens) {
            if (TENS.containsKey(token) || TEENS.containsKey(token) || UNITS.containsKey(token)) {
                expanded.add(token)
                continue
            }
            var splitDone = false
            for (prefix in TENS_PREFIXES) {
                if (token.startsWith(prefix) && token.length > prefix.length) {
                    val suffix = token.substring(prefix.length)
                    if (UNITS.containsKey(suffix)) {
                        expanded.add(prefix)
                        expanded.add(suffix)
                        splitDone = true
                        break
                    }
                }
            }
            if (!splitDone) {
                expanded.add(token)
            }
        }
        return expanded
    }
}
