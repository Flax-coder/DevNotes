package io.github.flaxcoder.devnotes.services;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.repositories.EmailTokenRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

/**
 * Ogni ora cancella gli account mai confermati dopo {@link EmailVerificationService#UNVERIFIED_HOURS} ore
 * (email e handle tornano liberi) e i link di conferma scaduti.
 */
@Component
public class UnverifiedAccountsCleanup {

    private static final Logger log = LoggerFactory.getLogger(UnverifiedAccountsCleanup.class);

    private final UserRepository userRepository;
    private final EmailTokenRepository tokenRepository;
    private final AccountService accountService;
    private final Clock clock;

    public UnverifiedAccountsCleanup(UserRepository userRepository,
                                     EmailTokenRepository tokenRepository,
                                     AccountService accountService,
                                     Clock clock) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.accountService = accountService;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.email-verification.cleanup-cron:0 15 * * * *}")
    @Transactional
    public int run() {
        List<Long> ids = userRepository.findUnverifiedIdsOlderThan(EmailVerificationService.UNVERIFIED_HOURS);
        // non ha potuto accedere, quindi non ha contenuti: si usa comunque la cancellazione completa
        ids.forEach(id -> userRepository.findById(id).ifPresent(accountService::deleteUserAndContent));
        int tokens = tokenRepository.deleteExpiredBefore(clock.instant().minus(Duration.ofHours(1)));
        if (!ids.isEmpty() || tokens > 0) {
            log.info("Conferma email: cancellati {} account mai confermati e {} link scaduti", ids.size(), tokens);
        }
        return ids.size();
    }
}
