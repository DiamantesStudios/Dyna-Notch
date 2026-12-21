package com.diamantes_lab.dyna_notch.overlay.activities

/** Small regex helpers for pulling display values out of notification text. */
internal object IslandParse {
    private val minutes = Regex("""(\d+)\s*(?:min|mins|minutes)\b""", RegexOption.IGNORE_CASE)
    private val amount = Regex(
        """(?:₱|\$|€|£|¥|₹|PHP|USD|EUR|GBP|SGD|JPY)\s?\d[\d,]*(?:\.\d{1,2})?""",
        RegexOption.IGNORE_CASE
    )
    private val iataPair = Regex("""\b([A-Z]{3})\s*(?:→|->|–|-|to)\s*([A-Z]{3})\b""")
    private val gate = Regex("""\bgate\s*([A-Z]?\d{1,3}[A-Z]?)\b""", RegexOption.IGNORE_CASE)
    private val terminal = Regex("""\bterminal\s*([A-Z0-9]{1,3})\b""", RegexOption.IGNORE_CASE)

    private val clock = Regex("""\b(?:[01]?\d|2[0-3]):[0-5]\d(?:\s?[AaPp][Mm])?""")
    private val dashScore = Regex("""(?<![\d:])(\d{1,3})\s*[-–]\s*(\d{1,3})(?![\d:])""")

    private fun join(vararg texts: String) = texts.joinToString(" • ")

    /** "14:25" or "7:45 PM" from text like "Arriving around 14:25", else null. */
    fun clock(vararg texts: String): String? =
        clock.find(join(*texts))?.value?.trim()

    /** "102 - 98" from "102-98" or "2 – 1", else null. Colon times such as 08:42 are not scores. */
    fun score(vararg texts: String): String? =
        dashScore.find(join(*texts))?.let { "${it.groupValues[1]} - ${it.groupValues[2]}" }

    fun minutes(vararg texts: String): String? =
        minutes.find(join(*texts))?.groupValues?.get(1)

    fun amount(vararg texts: String): String? =
        amount.find(join(*texts))?.value?.trim()

    /** "MNL → SIN" from text like "MNL to SIN" or "MNL-SIN", else null. */
    fun route(vararg texts: String): String? =
        iataPair.find(join(*texts))?.let { "${it.groupValues[1]} → ${it.groupValues[2]}" }

    fun gate(vararg texts: String): String? =
        gate.find(join(*texts))?.groupValues?.get(1)?.uppercase()

    fun terminal(vararg texts: String): String? =
        terminal.find(join(*texts))?.groupValues?.get(1)?.uppercase()

    fun has(text: String, vararg words: String): Boolean {
        val lower = text.lowercase()
        return words.any { lower.contains(it) }
    }
}
