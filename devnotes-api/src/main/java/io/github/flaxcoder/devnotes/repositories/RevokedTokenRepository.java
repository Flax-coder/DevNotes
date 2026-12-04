package io.github.flaxcoder.devnotes.repositories;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.RevokedToken;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, String> {

    /** Pulizia: un token scaduto viene rifiutato comunque, la riga non serve più. */
    @Modifying
    @Query("delete from RevokedToken t where t.expiresAt < :before")
    int deleteExpiredBefore(@Param("before") Instant before);
}
