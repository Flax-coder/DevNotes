package io.github.flaxcoder.devnotes.models;

/**
 * Che cos'è una nota (l'argomento lo dicono i tag). Nel database c'è il nome (VARCHAR 20);
 * etichetta ed emoji le sceglie il frontend, quindi si possono cambiare senza migrazioni.
 */
public enum NoteType {
    TIL,        // 💡 Ho imparato (predefinito)
    BUG_FIX,    // 🐛 Bug risolto
    GUIDE,      // 📘 Guida
    PROJECT,    // 🛠️ Progetto
    REFLECTION  // 💬 Riflessione
}
