package games.linn.translator

import games.linn.translator.engine.SentenceSplitter
import games.linn.translator.engine.UkrainianNumbers
import org.junit.Assert.assertEquals
import org.junit.Test

class TextProcessingTest {
    @Test fun ukrainianNumbers() {
        assertEquals("нуль", UkrainianNumbers.spell(0))
        assertEquals("сто двадцять", UkrainianNumbers.spell(120))
        assertEquals("одинадцять", UkrainianNumbers.spell(11))
        assertEquals("одна тисяча", UkrainianNumbers.spell(1000))
        assertEquals("дві тисячі двадцять шість", UkrainianNumbers.spell(2026))
        assertEquals("п'ять тисяч", UkrainianNumbers.spell(5000))
        assertEquals("одинадцять тисяч", UkrainianNumbers.spell(11000))
        assertEquals("два мільйони триста тисяч", UkrainianNumbers.spell(2_300_000))
        assertEquals("тиск сто двадцять на вісімдесят", UkrainianNumbers.verbalize("тиск 120 на 80"))
        assertEquals("тридцять сім кома п'ять", UkrainianNumbers.verbalize("37,5"))
    }

    @Test fun splitterKeepsLinesAndSentences() {
        val p = SentenceSplitter.split("Guten Morgen. Wie geht es Ihnen?\nIch heiße Anna.")
        assertEquals(listOf("Guten Morgen.", "Wie geht es Ihnen?", "Ich heiße Anna."), p.map { it.text })
        assertEquals(listOf(" ", "\n", ""), p.map { it.separator })
    }

    @Test fun splitterDoesNotBreakOnLowercaseAfterDot() {
        assertEquals(1, SentenceSplitter.split("Bitte 3 Tbl. täglich einnehmen.").size)
    }
}
