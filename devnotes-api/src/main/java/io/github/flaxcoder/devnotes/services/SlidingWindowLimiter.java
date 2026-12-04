package io.github.flaxcoder.devnotes.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Al massimo {@code max} azioni per chiave in una finestra di tempo che scorre:
 * l'azione di troppo viene rifiutata finché la più vecchia non esce dalla finestra.
 * In memoria, come {@link AttemptLimiter}: con un solo server basta.
 */
public class SlidingWindowLimiter {

    private final int max;
    private final Duration window;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Instant>> entries = new ConcurrentHashMap<>();

    public SlidingWindowLimiter(int max, Duration window, Clock clock) {
        this.max = max;
        this.window = window;
        this.clock = clock;
    }

    /** Vuoto se c'è ancora posto per {@code needed} azioni, altrimenti quanto manca. Non registra niente. */
    public Optional<Duration> waitFor(String key, int needed) {
        if (needed > max) return Optional.of(window);
        Deque<Instant> d = entries.get(key);
        if (d == null) return Optional.empty();
        synchronized (d) {
            Instant now = clock.instant();
            prune(d, now);
            int excess = d.size() + needed - max;
            if (excess <= 0) return Optional.empty();
            // bisogna aspettare che escano dalla finestra le "excess" azioni più vecchie
            Instant freeAt = d.stream().skip(excess - 1).findFirst().orElseThrow().plus(window);
            return Optional.of(Duration.between(now, freeAt));
        }
    }

    public void record(String key, int count) {
        Deque<Instant> d = entries.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (d) {
            Instant now = clock.instant();
            for (int i = 0; i < count; i++) d.addLast(now);
        }
    }

    /** Toglie le chiavi senza azioni recenti. */
    public void purgeStale() {
        Instant now = clock.instant();
        entries.entrySet().removeIf(en -> {
            synchronized (en.getValue()) {
                prune(en.getValue(), now);
                return en.getValue().isEmpty();
            }
        });
    }

    private void prune(Deque<Instant> d, Instant now) {
        Instant limit = now.minus(window);
        while (!d.isEmpty() && !d.peekFirst().isAfter(limit)) d.removeFirst();
    }
}
