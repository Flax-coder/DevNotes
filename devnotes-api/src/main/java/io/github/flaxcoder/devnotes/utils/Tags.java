package io.github.flaxcoder.devnotes.utils;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Regole dei tag: "Spring Boot" -> "spring-boot", "#Java" -> "java".
 * Nome finale: 1-30 caratteri (anche "c" o "r", nomi di linguaggi), solo a-z 0-9 e "-",
 * senza "-" ai bordi.
 */
public final class Tags {

    public static final int MAX_PER_ARTICLE = 5;
    public static final int MAX_LENGTH = 30;

    private static final Pattern VALID = Pattern.compile("^[a-z0-9](?:[a-z0-9-]{0,28}[a-z0-9])?$");

    private Tags() {}

    /** Forma canonica di un tag, oppure stringa vuota se non resta nulla di valido. */
    public static String normalize(String raw) {
        if (raw == null) return "";

        String ascii = Normalizer.normalize(raw, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("^#+", "")             // "#java" -> "java"
                .replaceAll("[\\s_.]+", "-")        // spazi, _ e . diventano "-"
                .replaceAll("[^a-z0-9-]", "")       // via tutto il resto (es. "c++" -> "c")
                .replaceAll("-{2,}", "-")
                .replaceAll("^-+|-+$", "");

        if (slug.length() > MAX_LENGTH) slug = slug.substring(0, MAX_LENGTH).replaceAll("-+$", "");
        return slug;
    }

    public static boolean isValid(String name) {
        return name != null && VALID.matcher(name).matches();
    }

    /**
     * Da "Java, Spring Boot, java" a ["java", "spring-boot"]: normalizza, scarta i vuoti
     * e i doppioni, mantiene l'ordine. Lancia IllegalArgumentException con un messaggio
     * per l'utente se un tag non è valido o se sono più di MAX_PER_ARTICLE.
     */
    public static List<String> parse(String commaSeparated) {
        if (commaSeparated == null || commaSeparated.isBlank()) return List.of();

        Set<String> names = new LinkedHashSet<>();
        for (String part : commaSeparated.split(",")) {
            if (part.isBlank()) continue;
            String name = normalize(part);
            if (!isValid(name)) {
                throw new IllegalArgumentException(
                        "Tag non valido: \"" + part.trim() + "\" (fino a 30 caratteri: lettere, numeri e -)");
            }
            names.add(name);
        }

        if (names.size() > MAX_PER_ARTICLE) {
            throw new IllegalArgumentException("Puoi usare al massimo " + MAX_PER_ARTICLE + " tag");
        }
        return List.copyOf(names);
    }
}
