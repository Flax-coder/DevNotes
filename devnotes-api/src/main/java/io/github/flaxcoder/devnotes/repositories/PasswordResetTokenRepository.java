package io.github.flaxcoder.devnotes.repositories;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.PasswordResetToken;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /** Quanti link ha chiesto l'utente dopo un certo istante (limite di richieste). */
    @Query("select count(t) from PasswordResetToken t where t.user.id = :userId and t.createdAt > :since")
    long countRecent(@Param("userId") Long userId, @Param("since") Instant since);

    /** Annulla tutti i link dell'utente: dopo un reset riuscito o un cambio password dal profilo. */
    @Modifying
    @Query("delete from PasswordResetToken t where t.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);

    /** Pulizia: i link scaduti non servono più a niente. */
    @Modifying
    @Query("delete from PasswordResetToken t where t.expiresAt < :before")
    int deleteExpiredBefore(@Param("before") Instant before);
}
