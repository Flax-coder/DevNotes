package io.github.flaxcoder.devnotes.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TagsTest {

    @ParameterizedTest
    @CsvSource({
            "Spring Boot,        spring-boot",
            "#Java,              java",
            "  Angular  ,        angular",
            "node_js,            node-js",
            "vue.js,             vue-js",
            "C++,                c",
            "Città  Intelligenti, citta-intelligenti",
            "--docker--,         docker"
    })
    void normalizzazione(String raw, String expected) {
        assertEquals(expected, Tags.normalize(raw));
    }

    @Test
    void parseTogliDoppioniEVuotiMantenendoLOrdine() {
        assertEquals(List.of("java", "spring-boot"), Tags.parse("Java, Spring Boot, , java,JAVA"));
    }

    @Test
    void parseDiStringaVuotaNessunTag() {
        assertTrue(Tags.parse("  ").isEmpty());
        assertTrue(Tags.parse(null).isEmpty());
    }

    @Test
    void massimoCinqueTag() {
        var ex = assertThrows(IllegalArgumentException.class, () -> Tags.parse("a1, b2, c3, d4, e5, f6"));
        assertTrue(ex.getMessage().contains("5"));
    }

    @Test
    void tagFattoSoloDiSimboliNonValido() {
        assertThrows(IllegalArgumentException.class, () -> Tags.parse("java, +++"));
    }

    @Test
    void tagTroppoLungoVieneTagliatoA30() {
        String name = Tags.normalize("questo è un tag decisamente troppo lungo per stare qui");
        assertTrue(name.length() <= 30);
        assertTrue(Tags.isValid(name));
    }
}
