package com.example.auto_home

sealed class ParsedCommand {
    data class SetChannel(val ch: Int, val on: Boolean) : ParsedCommand()
    object AllOff : ParsedCommand()
    object Status : ParsedCommand()
}

object CommandParser {

    val devices = mapOf(
        1 to listOf("light", "lights", "lamp", "bulb", "tube", "batti", "light one"),
        2 to listOf("second light", "night lamp", "reading light", "dusra light", "light two"),
        3 to listOf("fan", "cooler", "pankha"),
        4 to listOf("socket", "plug", "charger", "switch board")
    )
''
    val onWords  = listOf("on", "start", "turn on", "switch on", "open", "chalu", "jala")
    val offWords = listOf("off", "stop", "shut", "close", "band", "bujha", "bandh")

    fun parse(input: String?): ParsedCommand? {
        if (input.isNullOrBlank()) return null
        val text = input.lowercase().trim()

        // Rule 2: Status check
        if (containsWord(text, "status") || containsWord(text, "check")) {
            return ParsedCommand.Status
        }

        // Rule 3: All Off check ("all", "everything", "mains" AND off-word)
        val hasAllKeyword = containsWord(text, "all") ||
                            containsWord(text, "everything") ||
                            containsWord(text, "mains")
        val hasOffWord = offWords.any { containsWordOrPhrase(text, it) }

        if (hasAllKeyword && hasOffWord) {
            return ParsedCommand.AllOff
        }

        // Rule 5: Check off-words BEFORE on-words
        val isOffAction = offWords.any { containsWordOrPhrase(text, it) }
        val isOnAction = if (isOffAction) false else onWords.any { containsWordOrPhrase(text, it) }

        if (!isOffAction && !isOnAction) {
            return null
        }

        val turnOn = isOnAction

        // Rule 4 & 6: Find device by exact match or fuzzy match
        val matchedChannel = findDeviceChannel(text) ?: return null

        return ParsedCommand.SetChannel(ch = matchedChannel, on = turnOn)
    }

    private fun findDeviceChannel(text: String): Int? {
        // 1. Check multi-word synonyms first
        for ((ch, synonyms) in devices) {
            for (synonym in synonyms) {
                if (synonym.contains(" ")) {
                    if (containsWordOrPhrase(text, synonym)) {
                        return ch
                    }
                }
            }
        }

        // 2. Tokenize text into single words
        val words = text.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }

        // 3. Exact single-word match
        for (word in words) {
            for ((ch, synonyms) in devices) {
                for (synonym in synonyms) {
                    if (!synonym.contains(" ") && word == synonym) {
                        return ch
                    }
                }
            }
        }

        // 4. Fuzzy match (Levenshtein distance <= 2)
        // Skip common action words to avoid false positive device matching
        val skipWords = (onWords + offWords + listOf("turn", "switch", "the", "please", "can", "you", "hey")).toSet()

        for (word in words) {
            if (word in skipWords || word.length < 3) continue

            var bestDistance = Int.MAX_VALUE
            var bestChannel: Int? = null

            for ((ch, synonyms) in devices) {
                for (synonym in synonyms) {
                    val singleSynonym = if (synonym.contains(" ")) synonym.split(" ").last() else synonym
                    val dist = levenshteinDistance(word, singleSynonym)
                    if (dist <= 2 && dist < bestDistance) {
                        bestDistance = dist
                        bestChannel = ch
                    }
                }
            }

            if (bestChannel != null) {
                return bestChannel
            }
        }

        return null
    }

    private fun containsWordOrPhrase(text: String, phrase: String): Boolean {
        val pattern = Regex("\\b" + Regex.escape(phrase) + "\\b")
        return pattern.containsMatchIn(text)
    }

    private fun containsWord(text: String, word: String): Boolean {
        return containsWordOrPhrase(text, word)
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        if (s1 == s2) return 0
        if (s1.isEmpty()) return s2.length
        if (s2.isEmpty()) return s1.length
        val dp = IntArray(s2.length + 1) { it }
        for (i in 1..s1.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..s2.length) {
                val temp = dp[j]
                dp[j] = if (s1[i - 1] == s2[j - 1]) prev else 1 + minOf(dp[j], dp[j - 1], prev)
                prev = temp
            }
        }
        return dp[s2.length]
    }
}
