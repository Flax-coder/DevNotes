package io.github.flaxcoder.devnotes.services;

import java.time.Clock;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.RevokedToken;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.RevokedTokenRepository;

/**
 * Revoca delle sessioni (token di login).
 *
 * - Logout: si annulla solo il token di quel dispositivo (il suo jti va in revoked_tokens).
 * - Tutte le sessioni dell'utente: si aumenta users.token_version, così ogni token emesso
 *   prima non corrisponde più. Succede cambiando o reimpostando la password, confermando
 *   una nuova email o con "Esci da tutti i dispositivi".
 *
 * Il controllo avviene in JwtAuthFilter a ogni richiesta.
 */
@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    private final RevokedTokenRepository revokedTokenRepository;
    private final Clock clock;

    public SessionService(RevokedTokenRepository revokedTokenRepository, Clock clock) {
        this.revokedTokenRepository = revokedTokenRepository;
        this.clock = clock;
    }

    /** Annulla un singolo token (logout). */
    @Transactional
    public void revoke(String jti, Instant expiresAt) {
        if (jti == null || expiresAt == null || !expiresAt.isAfter(clock.instant())) return;
        if (!revokedTokenRepository.existsById(jti)) {
            revokedTokenRepository.save(new RevokedToken(jti, expiresAt));
        }
    }

    public boolean isRevoked(String jti) {
        return jti != null && revokedTokenRepository.existsById(jti);
    }

    /** Annulla tutte le sessioni dell'utente; il chiamante salva l'utente. */
    public static void revokeAll(User user) {
        user.setTokenVersion(user.getTokenVersion() + 1);
    }

    @Scheduled(cron = "${app.sessions.cleanup-cron:0 20 * * * *}")
    @Transactional
    public void deleteExpired() {
        int n = revokedTokenRepository.deleteExpiredBefore(clock.instant());
        if (n > 0) log.debug("Sessioni: cancellati {} token annullati ormai scaduti", n);
    }
}
