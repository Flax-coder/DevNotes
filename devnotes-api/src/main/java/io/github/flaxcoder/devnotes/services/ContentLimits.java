package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

/**
 * Limiti per account sulle azioni che creano contenuti o avvisano altri utenti:
 * contro spam, bot e riempimento del disco. Sono pensati alti per un uso umano.
 * Oltre il limite: 429 con Retry-After e un messaggio che dice tra quanto riprovare.
 * Admin e moderatori sono esenti. Tutti i valori sono qui.
 */
@Service
public class ContentLimits {

    /** Numero massimo di immagini su una singola nota. */
    public static final int MAX_IMAGES_PER_NOTE = 20;

    public enum Action {
        NOTE_CREATE("Hai pubblicato molte note in poco tempo", limit(10, 1), limit(30, 24)),
        NOTE_EDIT("Hai modificato molte note in poco tempo", limit(60, 1)),
        COMMENT("Hai scritto molti commenti in poco tempo", limit(20, 1)),
        IMAGE("Hai caricato molte immagini in poco tempo", limit(30, 1)),
        AVATAR("Hai cambiato foto profilo molte volte", limit(10, 1)),
        FOLLOW("Hai seguito o smesso di seguire molti profili in poco tempo", limit(60, 1)),
        REACTION("Hai reagito a molte note in poco tempo", limit(120, 1)),
        CAREER_REQUEST("Hai già inviato diverse richieste oggi", limit(3, 24)),
        REPORT("Hai inviato molte segnalazioni oggi", limit(20, 24));

        final String message;
        final Limit[] limits;

        Action(String message, Limit... limits) {
            this.message = message;
            this.limits = limits;
        }
    }

    record Limit(int max, Duration window) {}

    private static Limit limit(int max, int hours) {
        return new Limit(max, Duration.ofHours(hours));
    }

    private final Map<Action, List<SlidingWindowLimiter>> limiters = new EnumMap<>(Action.class);

    public ContentLimits(Clock clock) {
        for (Action a : Action.values()) {
            List<SlidingWindowLimiter> list = new ArrayList<>();
            for (Limit l : a.limits) list.add(new SlidingWindowLimiter(l.max(), l.window(), clock));
            limiters.put(a, list);
        }
    }

    /** Conta un'azione dell'utente; 429 se ne ha già fatte troppe. */
    public void check(Principal principal, Action action) {
        check(principal, action, 1);
    }

    /** Come {@link #check(Principal, Action)} per {@code count} azioni insieme (es. più immagini in un invio). */
    public synchronized void check(Principal principal, Action action, int count) {
        if (principal == null || count <= 0 || isExempt(principal)) return;
        String key = principal.getName();
        List<SlidingWindowLimiter> list = limiters.get(action);

        // prima si controlla che ci sia posto in tutte le finestre, poi si registra:
        // un invio rifiutato non consuma niente
        for (SlidingWindowLimiter l : list) {
            Optional<Duration> wait = l.waitFor(key, count);
            if (wait.isPresent()) throw tooMany(action, wait.get());
        }
        for (SlidingWindowLimiter l : list) l.record(key, count);
    }

    @Scheduled(fixedDelay = 600_000)
    public void purgeStale() {
        limiters.values().forEach(list -> list.forEach(SlidingWindowLimiter::purgeStale));
    }

    private static boolean isExempt(Principal principal) {
        if (!(principal instanceof Authentication auth)) return false;
        for (GrantedAuthority a : auth.getAuthorities()) {
            String r = a.getAuthority();
            if ("ROLE_ADMIN".equals(r) || "ROLE_MODERATOR".equals(r)) return true;
        }
        return false;
    }

    private static LoginProtection.TooManyAttemptsException tooMany(Action action, Duration wait) {
        long minutes = Math.max(1, (wait.toSeconds() + 59) / 60);
        String when = minutes <= 90 ? minutes + (minutes == 1 ? " minuto" : " minuti")
                : ((minutes + 59) / 60) + " ore";
        return new LoginProtection.TooManyAttemptsException(action.message + ": riprova tra " + when, wait.toSeconds());
    }
}
