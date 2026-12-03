package io.github.flaxcoder.devnotes.models;

/**
 * Reazioni possibili a un articolo, nell'ordine in cui le mostra l'interfaccia.
 * Nel database c'è il nome (VARCHAR 20); l'emoji la sceglie il frontend.
 */
public enum ReactionType {
    HEART,        // ❤️ Mi piace
    FIRE,         // 🔥 Top
    MIND_BLOWN,   // 🤯 Illuminante
    RAISED_HANDS, // 🙌 Grazie
    LIGHTBULB     // 💡 Utile
}
