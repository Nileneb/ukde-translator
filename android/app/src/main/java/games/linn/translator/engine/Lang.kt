package games.linn.translator.engine

enum class Lang(val code: String, val tesseract: String, val label: String, val flag: String) {
    UK("uk", "ukr", "Українська", "🇺🇦"),
    DE("de", "deu", "Deutsch", "🇩🇪");

    val other: Lang get() = if (this == UK) DE else UK
}

data class Direction(val source: Lang, val target: Lang) {
    val key: String get() = "${source.code}-${target.code}"
    fun swapped() = Direction(target, source)

    companion object {
        val UK_DE = Direction(Lang.UK, Lang.DE)
        val DE_UK = Direction(Lang.DE, Lang.UK)
    }
}
