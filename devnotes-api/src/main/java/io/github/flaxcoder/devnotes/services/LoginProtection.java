package io.github.flaxcoder.devnotes.services;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Protezione da chi prova le password a raffica.
 *
 * - Login: 5 errori in 15 minuti bloccano quell'email per 15 minuti (da qualunque computer);
 *   20 errori in 15 minuti bloccano quell'indirizzo IP per 15 minuti (su qualunque account).
 *   Un login riuscito azzera il contatore dell'email; un reset della password sblocca l'email.
 * - "Password dimenticata": al massimo 10 richieste all'ora per indirizzo IP.
 * - Registrazioni: al massimo 5 all'ora per IP; "invia di nuovo il link": al massimo 10 all'ora per IP.
 *
 * Il blocco vale anche per email non registrate, così non si scopre chi è iscritto.
 */
@Service
public class LoginProtection {

    static final int MAX_FAILURES_PER_EMAIL = 5;
    static final int MAX_FAILURES_PER_IP = 20;
    static final int MAX_FORGOT_PER_IP = 10;
    static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    static final Duration FORGOT_WINDOW = Duration.ofHours(1);
    static final int MAX_REGISTER_PER_IP = 5;
    static final int MAX_RESEND_PER_IP = 10;

    private final AttemptLimiter failuresByEmail;
    private final AttemptLimiter failuresByIp;
    private final AttemptLimiter forgotByIp;
    private final AttemptLimiter registerByIp;
    private final AttemptLimiter resendByIp;

    public LoginProtection(Clock clock) {
        this.failuresByEmail = new AttemptLimiter(MAX_FAILURES_PER_EMAIL, LOGIN_WINDOW, LOGIN_WINDOW, clock);
        this.failuresByIp = new AttemptLimiter(MAX_FAILURES_PER_IP, LOGIN_WINDOW, LOGIN_WINDOW, clock);
        this.forgotByIp = new AttemptLimiter(MAX_FORGOT_PER_IP, FORGOT_WINDOW, FORGOT_WINDOW, clock);
        this.registerByIp = new AttemptLimiter(MAX_REGISTER_PER_IP, FORGOT_WINDOW, FORGOT_WINDOW, clock);
        this.resendByIp = new AttemptLimiter(MAX_RESEND_PER_IP, FORGOT_WINDOW, FORGOT_WINDOW, clock);
    }

    /** 429 se l'email o l'IP sono bloccati. Va chiamato prima di controllare la password. */
    public void checkLogin(String email, String ip) {
        Optional<Duration> wait = longest(failuresByEmail.blockedFor(key(email)), failuresByIp.blockedFor(ip));
        wait.ifPresent(d -> { throw tooMany("Troppi tentativi di accesso", d); });
    }

    public void loginFailed(String email, String ip) {
        failuresByEmail.record(key(email));
        failuresByIp.record(ip);
    }

    public void loginSucceeded(String email) {
        failuresByEmail.reset(key(email));
    }

    /** Dopo un reset della password riuscito l'account si sblocca subito. */
    public void passwordReset(String email) {
        failuresByEmail.reset(key(email));
    }

    /** Conta una richiesta di "Password dimenticata"; 429 se l'IP ne ha già fatte troppe. */
    public void checkAndRecordForgot(String ip) {
        forgotByIp.blockedFor(ip).ifPresent(d -> { throw tooMany("Troppe richieste", d); });
        forgotByIp.record(ip);
    }

    /** Conta una registrazione; 429 se l'IP ne ha già fatte troppe. */
    public void checkAndRecordRegister(String ip) {
        registerByIp.blockedFor(ip).ifPresent(d -> { throw tooMany("Troppe registrazioni da questa rete", d); });
        registerByIp.record(ip);
    }

    /** Conta un "invia di nuovo il link di conferma"; 429 se l'IP ne ha già chiesti troppi. */
    public void checkAndRecordResend(String ip) {
        resendByIp.blockedFor(ip).ifPresent(d -> { throw tooMany("Troppe richieste", d); });
        resendByIp.record(ip);
    }

    @Scheduled(fixedDelay = 600_000)
    public void purgeStale() {
        failuresByEmail.purgeStale();
        failuresByIp.purgeStale();
        forgotByIp.purgeStale();
        registerByIp.purgeStale();
        resendByIp.purgeStale();
    }

    private static String key(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private static Optional<Duration> longest(Optional<Duration> a, Optional<Duration> b) {
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return a.get().compareTo(b.get()) >= 0 ? a : b;
    }

    private static ResponseStatusException tooMany(String what, Duration wait) {
        long minutes = Math.max(1, (wait.toSeconds() + 59) / 60);
        String message = what + ": riprova tra " + minutes + (minutes == 1 ? " minuto" : " minuti");
        return new TooManyAttemptsException(message, wait.toSeconds());
    }

    /** 429 con l'header Retry-After (secondi). */
    public static class TooManyAttemptsException extends ResponseStatusException {
        private final long retryAfterSeconds;

        TooManyAttemptsException(String message, long retryAfterSeconds) {
            super(HttpStatus.TOO_MANY_REQUESTS, message);
            this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
        }

        @Override
        public HttpHeaders getHeaders() {
            HttpHeaders h = new HttpHeaders();
            h.set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
            return h;
        }
    }
}
