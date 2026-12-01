package com.example.vwg_christmas_special.infofeier

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the flyer's source files directly, so a wrong asset, wording or layout is caught without a device. */
class InfoFeierResourcesTest {
    private fun mainSource(path: String): File =
        listOf(File("src/main/$path"), File("app/src/main/$path")).firstOrNull { it.isFile }
            ?: error("Missing src/main/$path")

    @Test
    fun flyerIsABundledPdfAtTheLoadedAssetPath() {
        val header = ByteArray(5)
        mainSource("assets/${JahresabschlussfeierFragment.FLYER_ASSET_PATH}").inputStream().use {
            assertEquals(header.size, it.read(header))
        }

        assertEquals("%PDF-", String(header, Charsets.US_ASCII))
    }

    @Test
    fun explanationHasTheFourRequiredGermanSentencesInOrder() {
        val xml = mainSource("res/values/infofeier.xml").readText(Charsets.UTF_8)
        val array = Regex("""<string-array name="infofeier_explanation">(.*?)</string-array>""", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1) ?: error("infofeier_explanation is missing")

        assertEquals(
            listOf(
                "Die Feier findet am 18. Dezember ab 18 Uhr im Lokschuppen in Bielefeld statt.",
                "Die Teilnehmenden sollen ihren Betriebsausweis mit Lichtbild und den Einladungs-QR-Code mitbringen.",
                "Auf dem Flyer werden die verschiedenen Parkmöglichkeiten angezeigt.",
                "Über den QR-Code sind weitere Informationen verfügbar.",
            ),
            Regex("""<item>(.*?)</item>""").findAll(array).map { it.groupValues[1] }.toList(),
        )
    }

    @Test
    fun screenHasNoBackgroundImageAndKeepsTheMainMenuButtonAboveThePdf() {
        val layout = mainSource("res/layout/fragment_jahresabschlussfeier.xml").readText(Charsets.UTF_8)
        val code = mainSource("java/com/example/vwg_christmas_special/infofeier/JahresabschlussfeierFragment.kt")
            .readText(Charsets.UTF_8)

        assertFalse(layout.contains("m_background"))
        assertFalse(code.contains("m_background"))
        val button = layout.indexOf("@layout/include_main_menu_button")
        val viewer = layout.indexOf("@+id/infofeier_viewer")
        assertTrue("The main menu button is missing", button >= 0)
        assertTrue("The viewer is missing", viewer >= 0)
        assertTrue("The main menu button must be placed above the PDF viewer", button < viewer)
    }
}
