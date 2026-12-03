package io.github.flaxcoder.devnotes.utils;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Regole dell'handle pubblico (es. "flavio_trettenero" -> /u/flavio_trettenero).
 * Le stesse regole sono applicate dalla migrazione V3 agli utenti già esistenti.
 */
public final class Handles {

    /** 3-30 caratteri, solo a-z 0-9 _, inizia con una lettera. */
    public static final String REGEX = "^[a-z][a-z0-9_]{2,29}$";
    public static final String RULES_MESSAGE =
            "L'handle deve avere 3-30 caratteri (lettere minuscole, numeri, _) e iniziare con una lettera";

    private static final Pattern PATTERN = Pattern.compile(REGEX);

    /** Parole che coincidono con pagine/rotte del sito o che potrebbero ingannare. */
    private static final Set<String> RESERVED = Set.of(
            "admin", "api", "me", "moderation", "login", "register", "profile",
            "feed", "search", "settings", "u", "user", "users", "devnotes", "support",
            "suggestions");

    /** Handle proposto quando dal nome non si ricava nulla di valido (non è una parola riservata). */
    static final String FALLBACK = "dev";

    private Handles() {}

    /** Forma canonica: senza spazi ai bordi e in minuscolo (gli handle non distinguono le maiuscole). */
    public static String normalize(String handle) {
        return handle == null ? null : handle.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValid(String handle) {
        return handle != null && PATTERN.matcher(handle).matches();
    }

    public static boolean isReserved(String handle) {
        return handle != null && RESERVED.contains(handle);
    }

    /**
     * Proposta di handle a partire dal nome visualizzato ("Flavio Trettenero" -> "flavio_trettenero").
     * Gli accenti vengono tolti ("Niccolò" -> "niccolo"). Non garantisce l'unicità.
     */
    public static String suggestFrom(String displayName) {
        if (displayName == null) return FALLBACK;

        String ascii = Normalizer.normalize(displayName, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");                     // toglie gli accenti
        String slug = ascii.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")                  // tutto il resto -> _
                .replaceAll("^_+|_+$", "");                     // niente _ ai bordi

        if (slug.length() > 30) slug = slug.substring(0, 30).replaceAll("_+$", "");
        if (!isValid(slug)) return FALLBACK;
        // Prima ripiegava su "user", che però è a sua volta riservato.
        if (isReserved(slug)) return slug + "_dev";             // "Admin" -> "admin_dev"
        return slug;
    }
}
