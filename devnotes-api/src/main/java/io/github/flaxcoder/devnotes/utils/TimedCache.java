package io.github.flaxcoder.devnotes.utils;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * Un valore calcolato di rado e tenuto in memoria: si ricalcola quando è più vecchio di ttl.
 * Serve per liste che costano molto (contano su tutte le note) e cambiano lentamente,
 * come i tag popolari o gli autori più attivi.
 *
 * Se più richieste lo trovano scaduto nello stesso momento, lo ricalcola una sola;
 * le altre aspettano quel calcolo invece di rifarlo. Ogni istanza del backend ha la sua copia.
 */
public final class TimedCache<T> {

    private record Entry<T>(T value, Instant loadedAt) {}

    private final Duration ttl;
    private final Supplier<T> loader;
    private volatile Entry<T> entry;

    public TimedCache(Duration ttl, Supplier<T> loader) {
        this.ttl = ttl;
        this.loader = loader;
    }

    public T get() {
        Entry<T> e = entry;
        if (isStale(e)) {
            synchronized (this) {
                e = entry;
                if (isStale(e)) {
                    e = new Entry<>(loader.get(), Instant.now());
                    entry = e;
                }
            }
        }
        return e.value();
    }

    /** Il prossimo get() ricalcola (es. nei test, dopo aver cambiato i dati). */
    public void invalidate() {
        entry = null;
    }

    private boolean isStale(Entry<T> e) {
        return e == null || e.loadedAt().plus(ttl).isBefore(Instant.now());
    }
}
