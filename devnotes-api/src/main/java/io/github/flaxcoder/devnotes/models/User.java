package io.github.flaxcoder.devnotes.models;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "users")
public class User {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** Nome visualizzato, libero (es. "Flavio Trettenero"). */
    @Column(nullable = false)
    private String username;
    /** Identificativo pubblico univoco per gli URL (es. "flavio_trettenero"), vedi Handles. */
    @Column(nullable = false, unique = true, length = 30)
    private String handle;
    @Column(nullable = false, unique = true)
    private String email;
    /** Quando l'utente ha confermato l'email (V10). Null = account non ancora attivo. */
    @Column(name = "email_verified_at")
    private java.time.Instant emailVerifiedAt;

    /** Versione delle sessioni (V11): aumentarla annulla tutti i token di login già emessi. */
    @Column(name = "token_version", nullable = false)
    private int tokenVersion;
    /** Data di iscrizione: la valorizza il database (DEFAULT CURRENT_TIMESTAMP). */
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    @JsonIgnore
    private String password;
    @Column(length = 500)
    private String bio;
    private String avatarUrl;
    private String roleTitle;
    private String githubUrl;
    private String linkedinUrl;
    private String portfolioUrl;

    // Nessun cascade: i ruoli sono dati di riferimento condivisi da tutti gli utenti.
    // Con CascadeType.ALL, cancellare un utente cancellava anche le righe di "roles"
    // (e, con ON DELETE CASCADE su users_roles, il ruolo spariva a tutti).
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
    name = "users_roles",
    joinColumns = @JoinColumn(name = "USER_ID", referencedColumnName = "ID"),
    inverseJoinColumns = @JoinColumn(name = "ROLE_ID", referencedColumnName = "ID")
    )
    @JsonIgnoreProperties({"users"}) 
    private List<Role> roles = new ArrayList<>();    
}
