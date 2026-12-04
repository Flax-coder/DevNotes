package io.github.flaxcoder.devnotes.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

import io.github.flaxcoder.devnotes.models.EmailToken;
import io.github.flaxcoder.devnotes.models.EmailToken.Purpose;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.EmailTokenRepository;
import io.github.flaxcoder.devnotes.repositories.PasswordResetTokenRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.utils.SecureTokens;

/**
 * Conferma dell'email, alla registrazione e quando si cambia email dal profilo.
 *
 * - La registrazione risponde sempre allo stesso modo: non si scopre chi è iscritto.
 *   Email nuova: account creato ma non attivo, con un link di conferma.
 *   Email già confermata: al titolare arriva un avviso. Email in attesa: si rimanda il link.
 * - Il cambio email vale solo dopo aver aperto il link inviato al nuovo indirizzo;
 *   al vecchio arriva un avviso.
 * - I link valgono {@link #VALIDITY}, una volta sola; nel database c'è solo l'impronta SHA-256.
 * - Al massimo {@link #MAX_PER_HOUR} email all'ora per account.
 * - Gli account mai confermati si cancellano dopo {@link #UNVERIFIED_HOURS} ore
 *   ({@link UnverifiedAccountsCleanup}).
 */
@Service
public class EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);

    static final Duration VALIDITY = Duration.ofHours(24);
    static final int MAX_PER_HOUR = 3;
    public static final int UNVERIFIED_HOURS = 48;
    static final String INVALID_LINK = "Il link non è valido o è scaduto";

    public enum Outcome { VERIFIED, EMAIL_CHANGED }

    private final UserRepository userRepository;
    private final EmailTokenRepository tokenRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final EmailService emailService;
    private final Clock clock;
    private final String frontendBaseUrl;
    /** Avvisi "qualcuno ha provato a registrarsi con la tua email": non creano link, si contano qui. */
    private final AttemptLimiter noticesByEmail;

    public EmailVerificationService(UserRepository userRepository,
                                    EmailTokenRepository tokenRepository,
                                    PasswordResetTokenRepository resetTokenRepository,
                                    EmailService emailService,
                                    Clock clock,
                                    @Value("${app.frontend-base-url}") String frontendBaseUrl) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.emailService = emailService;
        this.clock = clock;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
        this.noticesByEmail = new AttemptLimiter(MAX_PER_HOUR, Duration.ofHours(1), Duration.ofHours(1), clock);
    }

    /**
     * Registrazione. Nome, handle (già controllato) e password (già cifrata) li prepara il controller.
     * Non lancia eccezioni che dipendano dall'email: la risposta deve essere sempre la stessa.
     */
    @Transactional
    public void register(String username, String handle, String email, String encodedPassword) {
        User existing = userRepository.findByEmail(email);

        if (existing == null) {
            User u = new User();
            u.setUsername(username);
            u.setHandle(handle);
            u.setEmail(email);
            u.setPassword(encodedPassword);
            userRepository.saveAndFlush(u);   // email o handle appena presi da un altro: errore qui, prima dell'email
            sendVerification(u);
        } else if (existing.getEmailVerifiedAt() == null) {
            // ancora da confermare: si rimanda il link (la password resta quella scelta la prima volta)
            sendVerification(existing);
        } else {
            noticesByEmail.purgeStale();
            String key = existing.getEmail().toLowerCase(Locale.ROOT);
            if (noticesByEmail.blockedFor(key).isPresent()) return;
            noticesByEmail.record(key);
            sendAlreadyRegistered(existing);
        }
    }

    /** "Invia di nuovo il link": risponde sempre allo stesso modo. */
    @Transactional
    public void resend(String email) {
        User u = email == null ? null : userRepository.findByEmail(email.trim());
        if (u != null && u.getEmailVerifiedAt() == null) sendVerification(u);
    }

    /**
     * Cambio email dal profilo (la password attuale l'ha già controllata AccountService).
     * Se l'email è già di un altro account non si invia niente, ma la risposta è la stessa.
     */
    @Transactional
    public void requestEmailChange(User user, String newEmail) {
        Instant now = clock.instant();
        if (tokenRepository.countRecent(user.getId(), now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Hai già chiesto diversi cambi di email: riprova tra un'ora");
        }
        if (userRepository.existsByEmail(newEmail)) {
            log.info("Cambio email dell'utente {}: indirizzo già in uso, nessun link inviato", user.getId());
            return;
        }

        String token = saveToken(user, Purpose.CHANGE, newEmail, now);
        String link = frontendBaseUrl + "/conferma-email?token=" + token;

        emailService.sendHtmlEmail(newEmail, "Conferma la tua nuova email su DevNotes",
                text(user, "hai chiesto di usare questo indirizzo per il tuo account DevNotes. "
                        + "Per confermarlo apri questo link entro 24 ore:", link,
                        "Se non l'hai chiesto tu, ignora questa email: non cambierà niente."),
                html(user, "hai chiesto di usare questo indirizzo per il tuo account DevNotes. Il link vale 24 ore.",
                        "Conferma la nuova email", link,
                        "Se non l'hai chiesto tu, ignora questa email: non cambierà niente."));

        String notice = "è stato chiesto di cambiare l'email del tuo account DevNotes in " + newEmail
                + ". Il cambio avverrà solo se verrà confermato da quell'indirizzo.";
        String footer = "Se la richiesta non l'hai fatta tu, accedi e cambia subito la password.";
        emailService.sendHtmlEmail(user.getEmail(), "Richiesta di cambio email su DevNotes",
                text(user, notice, null, footer), html(user, notice, null, null, footer));
    }

    /** Apre un link di conferma: attiva l'account o applica la nuova email. */
    @Transactional
    public Outcome confirm(String token) {
        if (token == null || token.isBlank()) throw invalidLink();

        EmailToken t = tokenRepository.findByTokenHash(SecureTokens.sha256(token.trim()))
                .filter(found -> found.getExpiresAt().isAfter(clock.instant()))
                .orElseThrow(EmailVerificationService::invalidLink);
        User user = t.getUser();

        if (t.getPurpose() == Purpose.VERIFY) {
            if (user.getEmailVerifiedAt() == null) user.setEmailVerifiedAt(clock.instant());
            userRepository.save(user);
            tokenRepository.deleteAllByUserId(user.getId());
            return Outcome.VERIFIED;
        }

        String newEmail = t.getNewEmail();
        if (userRepository.existsByEmail(newEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Questa email è già usata da un altro account");
        }
        user.setEmail(newEmail);
        user.setEmailVerifiedAt(clock.instant());
        SessionService.revokeAll(user);   // si rientra con la nuova email su ogni dispositivo
        userRepository.save(user);
        tokenRepository.deleteAllByUserId(user.getId());
        resetTokenRepository.deleteAllByUserId(user.getId());   // i link di recupero erano per la vecchia email
        return Outcome.EMAIL_CHANGED;
    }

    // -----------------------------------------------------------------

    private void sendVerification(User user) {
        Instant now = clock.instant();
        if (tokenRepository.countRecent(user.getId(), now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
            log.info("Conferma email: troppi invii per l'utente {}, ignorato", user.getId());
            return;
        }
        String token = saveToken(user, Purpose.VERIFY, null, now);
        String link = frontendBaseUrl + "/conferma-email?token=" + token;
        String intro = "ti diamo il benvenuto su DevNotes! Per attivare il tuo account conferma la tua email";
        String footer = "Se non hai creato tu l'account, ignora questa email: l'account verrà cancellato da solo.";
        emailService.sendHtmlEmail(user.getEmail(), "Conferma la tua email su DevNotes",
                text(user, intro + " aprendo questo link entro 24 ore:", link, footer),
                html(user, intro + ". Il link vale 24 ore.", "Attiva l'account", link, footer));
    }

    private void sendAlreadyRegistered(User user) {
        String link = frontendBaseUrl + "/password-dimenticata";
        String intro = "qualcuno ha provato a registrarsi su DevNotes con questo indirizzo, "
                + "ma hai già un account. Se eri tu, accedi con la tua password oppure recuperala:";
        String footer = "Se non eri tu, ignora questa email: il tuo account non è cambiato.";
        emailService.sendHtmlEmail(user.getEmail(), "Hai già un account DevNotes",
                text(user, intro, link, footer),
                html(user, intro, "Recupera la password", link, footer));
    }

    private String saveToken(User user, Purpose purpose, String newEmail, Instant now) {
        String token = SecureTokens.newToken();
        EmailToken t = new EmailToken();
        t.setUser(user);
        t.setPurpose(purpose);
        t.setNewEmail(newEmail);
        t.setTokenHash(SecureTokens.sha256(token));
        t.setCreatedAt(now);
        t.setExpiresAt(now.plus(VALIDITY));
        tokenRepository.save(t);
        return token;
    }

    private static String text(User user, String intro, String link, String footer) {
        return "Ciao " + user.getUsername() + ",\n\n" + intro + "\n\n"
                + (link != null ? link + "\n\n" : "")
                + footer + "\n\nDevNotes\n";
    }

    /** Versione HTML con un pulsante; stili in linea perché molti programmi di posta ignorano gli altri. */
    private static String html(User user, String intro, String button, String link, String footer) {
        String action = link == null ? "" : """
                    <p style="margin:0 0 24px;">
                      <a href="%1$s" style="display:inline-block;background:#1d6b43;color:#ffffff;text-decoration:none;
                         padding:12px 20px;border-radius:8px;font-weight:bold;">%2$s</a>
                    </p>
                    <p style="margin:0 0 8px;font-size:13px;color:#59636e;">Se il pulsante non funziona, copia questo indirizzo nel browser:</p>
                    <p style="margin:0 0 20px;font-size:13px;word-break:break-all;"><a href="%1$s" style="color:#1d6b43;">%1$s</a></p>
                """.formatted(link, HtmlUtils.htmlEscape(button));
        return """
                <!DOCTYPE html>
                <html lang="it">
                <body style="margin:0;padding:24px;background:#f4f5f7;font-family:Arial,Helvetica,sans-serif;color:#1f2328;">
                  <div style="max-width:520px;margin:0 auto;background:#ffffff;border-radius:10px;padding:28px;">
                    <p style="margin:0 0 18px;font-size:20px;font-weight:bold;">Dev<span style="color:#1d6b43;">Notes</span></p>
                    <p style="margin:0 0 12px;">Ciao %s,</p>
                    <p style="margin:0 0 20px;line-height:1.5;">%s</p>
                %s    <p style="margin:0;font-size:13px;color:#59636e;">%s</p>
                  </div>
                </body>
                </html>
                """.formatted(HtmlUtils.htmlEscape(user.getUsername()), HtmlUtils.htmlEscape(intro),
                        action, HtmlUtils.htmlEscape(footer));
    }

    private static ResponseStatusException invalidLink() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_LINK);
    }
}
