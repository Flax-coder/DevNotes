package io.github.flaxcoder.devnotes.config;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import io.github.flaxcoder.devnotes.services.CustomUserDetails;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    static final String VERSION_CLAIM = "ver";

    @Value("${jwt.expirationMinutes:60}")
    private long expirationMinutes;

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public <T> T extractClaim(String token, Function<Claims, T> resolver) {
        Claims claims = Jwts.parserBuilder()
            .setSigningKey(getSigningKey())
            .build()
            .parseClaimsJws(token)
            .getBody();
        return resolver.apply(claims);
    }

    /**
     * Token di login. Oltre a email e ruoli (solo informativi per il frontend: il server
     * li rilegge dal database) porta un identificativo unico (jti, per il logout) e la
     * versione delle sessioni dell'utente (ver, per annullarle tutte insieme).
     */
    public String generateToken(CustomUserDetails userDetails) {

        List<String> roles = userDetails.getAuthorities()
        .stream()
        .map(GrantedAuthority::getAuthority)
        .collect(Collectors.toList());

        Date now = new Date();
        Date exp = new Date(now.getTime() + expirationMinutes * 60_000);

        return Jwts.builder()
            .setClaims(Map.of("roles", roles, VERSION_CLAIM, userDetails.getTokenVersion()))
            .setId(UUID.randomUUID().toString())
            .setSubject(userDetails.getUsername())
            .setIssuedAt(now)
            .setExpiration(exp)
            .signWith(getSigningKey())
            .compact();
    }

    /** Firma verificata e non scaduto: i dati del token. Lancia un'eccezione altrimenti. */
    public Claims parse(String token) {
        return Jwts.parserBuilder()
            .setSigningKey(getSigningKey())
            .build()
            .parseClaimsJws(token)
            .getBody();
    }

    /**
     * Il token appartiene ancora a questo utente e alla sua versione di sessioni attuale.
     * I token senza versione (emessi prima di V11) non valgono più.
     */
    public boolean isTokenValid(Claims claims, CustomUserDetails userDetails) {
        Object ver = claims.get(VERSION_CLAIM);
        return userDetails.getUsername().equals(claims.getSubject())
                && claims.getId() != null
                && ver instanceof Number n && n.intValue() == userDetails.getTokenVersion();
    }

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }
}
