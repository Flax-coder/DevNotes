package io.github.flaxcoder.devnotes.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Conta i tentativi per chiave (un'email, un indirizzo IP) e blocca la chiave quando sono troppi.
 *
 * Se in {@code window} si accumulano {@code maxAttempts} tentativi, la chiave resta bloccata per
 * {@code blockFor}. Tutto sta in memoria: niente database, e i dati spariscono da soli
 * (vedi {@link #purgeStale()}). Con un solo server basta; con più server servirebbe qualcosa
 * di condiviso (es. Redis).
 */
public class AttemptLimiter {

    private static final class Entry {
        final Deque<Instant> attempts = new ArrayDeque<>();
        Instant blockedUntil;
    }

    private final int maxAttempts;
    private final Duration window;
    private final Duration blockFor;
    private final Clock clock;
    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    public AttemptLimiter(int maxAttempts, Duration window, Duration blockFor, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.window = window;
        this.blockFor = blockFor;
        this.clock = clock;
    }

    /** Se la chiave è bloccata, per quanto ancora. */
    public Optional<Duration> blockedFor(String key) {
        if (key == null) return Optional.empty();
        Entry e = entries.get(key);
        if (e == null) return Optional.empty();
        synchronized (e) {
            Instant now = clock.instant();
            if (e.blockedUntil != null && e.blockedUntil.isAfter(now)) {
                return Optional.of(Duration.between(now, e.blockedUntil));
            }
            return Optional.empty();
        }
    }

    /** Registra un tentativo; se è quello di troppo, la chiave viene bloccata. */
    public void record(String key) {
        if (key == null) return;
        Instant now = clock.instant();
        Entry e = entries.computeIfAbsent(key, k -> new Entry());
        synchronized (e) {
            prune(e, now);
            e.attempts.addLast(now);
            if (e.attempts.size() >= maxAttempts) {
                e.blockedUntil = now.plus(blockFor);
                e.attempts.clear();
            }
        }
    }

    /** Dimentica la chiave: tentativi e blocco (es. dopo un login riuscito). */
    public void reset(String key) {
        if (key != null) entries.remove(key);
    }

    /** Toglie le chiavi senza tentativi recenti né blocchi in corso. */
    public void purgeStale() {
        Instant now = clock.instant();
        entries.entrySet().removeIf(en -> {
            Entry e = en.getValue();
            synchronized (e) {
                prune(e, now);
                boolean blocked = e.blockedUntil != null && e.blockedUntil.isAfter(now);
                return !blocked && e.attempts.isEmpty();
            }
        });
    }

    int size() {
        return entries.size();
    }

    private void prune(Entry e, Instant now) {
        Instant limit = now.minus(window);
        while (!e.attempts.isEmpty() && !e.attempts.peekFirst().isAfter(limit)) {
            e.attempts.removeFirst();
        }
    }
}
