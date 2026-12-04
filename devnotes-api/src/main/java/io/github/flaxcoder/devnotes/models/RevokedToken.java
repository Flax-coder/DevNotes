package io.github.flaxcoder.devnotes.models;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Token di login annullato con il logout (V11). Serve solo fino alla scadenza del token. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "revoked_tokens")
public class RevokedToken {

    @Id
    @Column(columnDefinition = "char(36)")
    private String jti;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
