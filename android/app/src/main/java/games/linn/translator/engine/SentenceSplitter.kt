package games.linn.translator.engine

/**
 * Splits text into translation units: lines first (keeps layout of letters/signs),
 * then sentences. Marian models are trained on single sentences and degrade on long inputs.
 */
object SentenceSplitter {
    private val boundary = Regex("""(?<=[.!?…])\s+(?=[\p{Lu}\p{N}"«„(\[-])""")

    data class Piece(val text: String, val separator: String)

    fun split(text: String): List<Piece> {
        val out = mutableListOf<Piece>()
        val lines = text.split("\n")
        lines.forEachIndexed { li, line ->
            val sentences = line.split(boundary).filter { it.isNotBlank() }
            sentences.forEachIndexed { si, s ->
                val sep = when {
                    si < sentences.lastIndex -> " "
                    li < lines.lastIndex -> "\n"
                    else -> ""
                }
                out += Piece(s.trim(), sep)
            }
            if (sentences.isEmpty() && li < lines.lastIndex) out += Piece("", "\n")
        }
        return out
    }
}
