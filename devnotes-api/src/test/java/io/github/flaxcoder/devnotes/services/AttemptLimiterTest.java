package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AttemptLimiterTest {

    /** Orologio che si può far avanzare a mano. */
    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-04T10:00:00Z");
        void advance(Duration d) { now = now.plus(d); }
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    private MutableClock clock;
    private AttemptLimiter limiter;

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        limiter = new AttemptLimiter(3, Duration.ofMinutes(15), Duration.ofMinutes(15), clock);
    }

    @Test
    void bloccaAlTentativoDiTroppoEPoiSblocca() {
        limiter.record("k");
        limiter.record("k");
        assertTrue(limiter.blockedFor("k").isEmpty());

        limiter.record("k");
        assertEquals(Duration.ofMinutes(15), limiter.blockedFor("k").orElseThrow());

        clock.advance(Duration.ofMinutes(10));
        assertEquals(Duration.ofMinutes(5), limiter.blockedFor("k").orElseThrow());

        clock.advance(Duration.ofMinutes(5));
        assertTrue(limiter.blockedFor("k").isEmpty());
    }

    @Test
    void iTentativiVecchiNonContano() {
        limiter.record("k");
        limiter.record("k");
        clock.advance(Duration.ofMinutes(16));   // i primi due escono dalla finestra

        limiter.record("k");
        assertTrue(limiter.blockedFor("k").isEmpty());
    }

    @Test
    void leChiaviSonoIndipendentiEResetCancella() {
        limiter.record("a");
        limiter.record("a");
        limiter.record("a");
        assertTrue(limiter.blockedFor("a").isPresent());
        assertTrue(limiter.blockedFor("b").isEmpty());

        limiter.reset("a");
        assertTrue(limiter.blockedFor("a").isEmpty());
    }

    @Test
    void laPuliziaTogliePoiLeChiaviScadute() {
        limiter.record("a");
        limiter.record("b");
        limiter.record("b");
        limiter.record("b");   // b bloccata
        assertEquals(2, limiter.size());

        clock.advance(Duration.ofMinutes(16));
        limiter.purgeStale();
        assertEquals(0, limiter.size());
    }

    @Test
    void chiaveNullaIgnorata() {
        limiter.record(null);
        assertTrue(limiter.blockedFor(null).isEmpty());
        assertEquals(0, limiter.size());
    }
}
