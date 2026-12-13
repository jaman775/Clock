package com.clock.android

enum class WordStatus { CORRECT, WRONG, MISSING }

data class WordResult(val expected: String, val status: WordStatus, val typed: String? = null)

data class ChallengeResult(val words: List<WordResult>, val extraWords: List<String>) {
    val passed: Boolean get() = extraWords.isEmpty() && words.all { it.status == WordStatus.CORRECT }
    val problemCount: Int get() = words.count { it.status != WordStatus.CORRECT } + extraWords.size
}

/** Built-in sentences for the Random Text Typing dismissal mode. */
object SentenceBank {
    val sentences = listOf(
        "I am ready to start my day.",
        "Today is a fresh start.",
        "I choose to rise and shine.",
        "Small steps lead to big changes.",
        "I am awake, focused and ready.",
        "Every morning is a new chance.",
        "I will make today count.",
        "Good things come to those who get up.",
        "I have the energy to do great things.",
        "Progress begins with getting out of bed.",
        "I am stronger than my snooze button.",
        "Today I will do my best.",
        "A positive mind starts a positive day.",
        "I am grateful for this new morning.",
        "Discipline is choosing what matters most.",
        "I can handle whatever today brings.",
        "The best time to start is now.",
        "I wake up with purpose and a plan.",
        "Courage is getting up when it is hard.",
        "My goals are waiting for me.",
        "Let us make this a productive morning.",
        "I am proud of the effort I put in.",
        "Hard work today builds tomorrow.",
        "Breathe in, stand up and begin.",
        "I am open to learning something new today.",
    )

    fun pick(random: java.util.Random = java.util.Random()): String = sentences[random.nextInt(sentences.size)]
}

/**
 * Typing challenge. Capital/small letters and punctuation (. , ! ? ; : ' " and the Bengali danda)
 * are ignored, and so are extra spaces. Every word must still be spelled correctly, present, in order.
 */
object TextChallenge {
    fun normalize(word: String): String = word.lowercase().filter { it.isLetterOrDigit() }

    private fun words(text: String): List<String> =
        text.trim().split(Regex("\\s+")).filter { normalize(it).isNotEmpty() }

    fun verify(sentence: String, input: String): Boolean = check(sentence, input).passed

    /** Word-by-word comparison so the UI can show exactly which words are wrong. */
    fun check(sentence: String, input: String): ChallengeResult {
        val shown = words(sentence)
        val expected = shown.map { normalize(it) }
        val typedRaw = words(input)
        val typed = typedRaw.map { normalize(it) }
        val n = expected.size
        val m = typed.size

        // Longest common subsequence = words that are right and in the right place.
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (expected[i] == typed[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
        val matches = ArrayList<Pair<Int, Int>>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                expected[i] == typed[j] -> { matches.add(i to j); i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> i++
                else -> j++
            }
        }
        matches.add(n to m) // sentinel closes the last gap

        val results = ArrayList<WordResult>()
        val extra = ArrayList<String>()
        var ei = 0
        var tj = 0
        for ((mi, mj) in matches) {
            val gapE = mi - ei
            val gapT = mj - tj
            for (k in 0 until maxOf(gapE, gapT)) {
                when {
                    k < gapE && k < gapT -> results.add(WordResult(shown[ei + k], WordStatus.WRONG, typedRaw[tj + k]))
                    k < gapE -> results.add(WordResult(shown[ei + k], WordStatus.MISSING))
                    else -> extra.add(typedRaw[tj + k])
                }
            }
            if (mi < n) results.add(WordResult(shown[mi], WordStatus.CORRECT))
            ei = mi + 1
            tj = mj + 1
        }
        return ChallengeResult(results, extra)
    }
}
