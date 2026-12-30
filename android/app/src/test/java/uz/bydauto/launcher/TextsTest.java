package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Map;

public class TextsTest {
    private static final Texts.Table ENGLISH = Texts.compile(Map.of(
            "Ochiq:", "Open:", "Old chap", "Front left", "Old", "Front", "Bagaj", "Boot",
            "oyna ochiq", "window open", "Bosh ekran", "Home", "BYD", "BYD"));

    @Test
    public void wholeTextIsLookedUpFirst() {
        assertEquals("Home", Texts.translate(ENGLISH, "Bosh ekran"));
        assertEquals(" Home ", Texts.translate(ENGLISH, " Bosh ekran "));
    }

    @Test
    public void knownPiecesAreReplacedLongestFirst() {
        assertEquals("Open: Front left, Boot · window open",
                Texts.translate(ENGLISH, "Ochiq: Old chap, Bagaj · oyna ochiq"));
    }

    @Test
    public void aPieceInsideAnotherWordIsLeftAlone() {
        assertEquals("Oldin", Texts.translate(ENGLISH, "Oldin"));
        assertEquals("Bagajda", Texts.translate(ENGLISH, "Bagajda"));
    }

    @Test
    public void unknownTextStaysAsItIs() {
        assertEquals("72 km/soat", Texts.translate(ENGLISH, "72 km/soat"));
        assertEquals("", Texts.translate(ENGLISH, ""));
    }

    @Test
    public void dictionaryFileIsRead() {
        Map<String, String> words = Texts.parse(
                "window.BYD_I18N = window.BYD_I18N || {};\nwindow.BYD_I18N.en = {\n\"Bagaj\":\"Boot\",\n\"Yo‘q\":\"No {x}\"\n};\n");
        assertEquals("Boot", words.get("Bagaj"));
        assertEquals("No {x}", words.get("Yo‘q"));
        assertEquals(0, Texts.parse("broken").size());
    }
}
