package io.github.flaxcoder.devnotes.models;

/**
 * Stato di un articolo nel modello "social": si pubblica subito, la moderazione è a posteriori.
 */
public enum ArticleStatus {

    /** Visibile a tutti (stato iniziale di ogni nuovo articolo). */
    PUBLISHED,

    /** Nascosto da un moderatore: lo vedono solo l'autore, i moderatori e gli admin. Ripristinabile. */
    HIDDEN
}
