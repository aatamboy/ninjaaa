package com.ussdninja

object Validate {
    private val sep = Regex("[\\s,;|]+")
    fun tokens(raw: String): List<String> = raw.split(sep).filter { it.isNotBlank() }
    fun isDigits(s: String) = s.isNotEmpty() && s.all { it in '0'..'9' }
    fun isSix(s: String) = s.length == 6 && isDigits(s)
    fun digitCount(s: String) = s.count { it in '0'..'9' }
    /** Keeps digits and simple separators; everything else is dropped as you type. */
    fun sanitize(s: String, max: Int) = s.filter { it in '0'..'9' || it == ' ' || it == ',' || it == '\n' }.take(max)

    fun sixError(t: String): String? = when {
        isSix(t) -> null
        !t.all { it in '0'..'9' } -> Jokes.notDigits.random()
        t.length < 6 -> Jokes.tooShort6(t.length)
        else -> Jokes.tooLong6(t.length)
    }

    fun replyError(t: String): String? = when {
        t.length == 4 && isDigits(t) -> null
        !t.all { it in '0'..'9' } -> Jokes.notDigits.random()
        t.length < 4 -> Jokes.tooShort4(t.length)
        else -> Jokes.tooLong4(t.length)
    }

    /** last-number: length > 3 (4+ digits), capped at 20 for sanity. */
    fun lastError(t: String): String? = when {
        !t.all { it in '0'..'9' } -> Jokes.notDigits.random()
        t.length < 4 -> Jokes.tooShortLast(t.length)
        t.length > 20 -> Jokes.tooLongLast.random()
        else -> null
    }
}
