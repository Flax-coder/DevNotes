package io.github.flaxcoder.devnotes.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

import io.github.flaxcoder.devnotes.models.PasswordResetToken;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.PasswordResetTokenRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

/**
 * Recupero password via email.
 *
 * - La richiesta non dice mai se l'email è registrata: la risposta è sempre la stessa.
 * - Il link vale {@link #VALIDITY} e una volta sola; usandolo (o cambiando la password dal profilo)
 *   si annullano anche gli altri link dell'utente.
 * - Al massimo {@link #MAX_PER_HOUR} richieste all'ora per account, contro l'invio di email a raffica.
 * - Nel database c'è solo l'impronta SHA-256 del token.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    static final Duration VALIDITY = Duration.ofMinutes(30);
    static final int MAX_PER_HOUR = 3;
    static final String INVALID_LINK = "Il link non è valido o è scaduto: chiedine uno nuovo";

    private final SecureRandom random = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final Clock clock;
    private final String frontendBaseUrl;
    private final LoginProtection loginProtection;

    public PasswordResetService(UserRepository userRepository,
                                PasswordResetTokenRepository tokenRepository,
                                PasswordEncoder passwordEncoder,
                                EmailService emailService,
                                Clock clock,
                                @Value("${app.frontend-base-url}") String frontendBaseUrl,
                                LoginProtection loginProtection) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.clock = clock;
        this.loginProtection = loginProtection;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    /** Se l'email appartiene a un account, gli invia un link per scegliere una nuova password. */
    @Transactional
    public void requestReset(String email) {
        User user = email == null ? null : userRepository.findByEmail(email.trim());
        if (user == null) return;   // stessa risposta di un'email registrata

        Instant now = clock.instant();
        if (tokenRepository.countRecent(user.getId(), now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
            log.info("Recupero password: troppe richieste per l'utente {}, ignorata", user.getId());
            return;
        }

        String token = newToken();
        PasswordResetToken t = new PasswordResetToken();
        t.setUser(user);
        t.setTokenHash(sha256(token));
        t.setCreatedAt(now);
        t.setExpiresAt(now.plus(VALIDITY));
        tokenRepository.save(t);

        String link = frontendBaseUrl + "/reimposta-password?token=" + token;
        emailService.sendHtmlEmail(user.getEmail(), "Reimposta la password di DevNotes",
                emailText(user, link), emailHtml(user, link));
    }

    /** Imposta la nuova password se il link è valido; poi il link (e ogni altro dell'utente) non vale più. */
    @Transactional
    public void resetPassword(String token, String newPassword) {
        if (token == null || token.isBlank()) throw invalidLink();

        PasswordResetToken t = tokenRepository.findByTokenHash(sha256(token.trim()))
                .filter(found -> found.getExpiresAt().isAfter(clock.instant()))
                .orElseThrow(PasswordResetService::invalidLink);

        User user = t.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        tokenRepository.deleteAllByUserId(user.getId());
        // chi ha dimostrato di avere accesso all'email non resta bloccato dai tentativi falliti di altri
        loginProtection.passwordReset(user.getEmail());
    }

    /** Ogni notte toglie i link scaduti: non servono più nemmeno per il limite di richieste. */
    @Scheduled(cron = "${app.password-reset.cleanup-cron:0 45 3 * * *}")
    @Transactional
    public void deleteExpired() {
        int n = tokenRepository.deleteExpiredBefore(clock.instant().minus(Duration.ofHours(1)));
        if (n > 0) log.info("Recupero password: cancellati {} link scaduti", n);
    }

    private String emailText(User user, String link) {
        return """
                Ciao %s,

                abbiamo ricevuto una richiesta per reimpostare la password del tuo account DevNotes.
                Per sceglierne una nuova apri questo link entro %d minuti:

                %s

                Se non l'hai chiesto tu, ignora questa email: la tua password resta quella di prima.

                DevNotes
                """.formatted(user.getUsername(), VALIDITY.toMinutes(), link);
    }

    /** Stesso contenuto in HTML, con un pulsante. Stili in linea: molti programmi di posta ignorano gli altri. */
    private String emailHtml(User user, String link) {
        return """
                <!DOCTYPE html>
                <html lang="it">
                <body style="margin:0;padding:24px;background:#f4f5f7;font-family:Arial,Helvetica,sans-serif;color:#1f2328;">
                  <div style="max-width:520px;margin:0 auto;background:#ffffff;border-radius:10px;padding:28px;">
                    <p style="margin:0 0 18px;font-size:20px;font-weight:bold;">Dev<span style="color:#1d6b43;">Notes</span></p>
                    <p style="margin:0 0 12px;">Ciao %s,</p>
                    <p style="margin:0 0 20px;line-height:1.5;">abbiamo ricevuto una richiesta per reimpostare la password
                      del tuo account DevNotes. Il link vale %d minuti.</p>
                    <p style="margin:0 0 24px;">
                      <a href="%s" style="display:inline-block;background:#1d6b43;color:#ffffff;text-decoration:none;
                         padding:12px 20px;border-radius:8px;font-weight:bold;">Scegli una nuova password</a>
                    </p>
                    <p style="margin:0 0 8px;font-size:13px;color:#59636e;">Se il pulsante non funziona, copia questo indirizzo nel browser:</p>
                    <p style="margin:0 0 20px;font-size:13px;word-break:break-all;"><a href="%s" style="color:#1d6b43;">%s</a></p>
                    <p style="margin:0;font-size:13px;color:#59636e;">Se non l'hai chiesto tu, ignora questa email:
                      la tua password resta quella di prima.</p>
                  </div>
                </body>
                </html>
                """.formatted(HtmlUtils.htmlEscape(user.getUsername()), VALIDITY.toMinutes(), link, link, link);
    }

    /** 32 byte casuali, in Base64 adatto agli URL (43 caratteri). */
    private String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ResponseStatusException invalidLink() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_LINK);
    }
}
