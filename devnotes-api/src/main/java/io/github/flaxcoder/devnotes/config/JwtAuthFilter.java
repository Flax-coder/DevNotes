package io.github.flaxcoder.devnotes.config;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.github.flaxcoder.devnotes.services.CustomUserDetails;
import io.github.flaxcoder.devnotes.services.CustomUserDetailsService;
import io.github.flaxcoder.devnotes.services.SessionService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final SessionService sessionService;

    public static final String TOKEN_ID_ATTRIBUTE = "devnotes.jwt.id";
    public static final String TOKEN_EXPIRES_ATTRIBUTE = "devnotes.jwt.expires";

    public JwtAuthFilter(JwtService jwtService, CustomUserDetailsService userDetailsService,
                         SessionService sessionService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.sessionService = sessionService;
    }

    @Override
    protected void doFilterInternal(       
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain) throws ServletException, IOException {
            
        String path = request.getRequestURI();

        if (request.getMethod().equals("OPTIONS")
                || path.equals("/api/auth/login")
                || path.equals("/api/auth/register")) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        Claims claims;
        try {
            claims = jwtService.parse(token);
        } catch (Exception e) {
            // Token scaduto, firmato con un altro segreto o malformato: la richiesta prosegue
            // come anonima e Spring Security risponde 401 dove serve il login.
            log.debug("JWT non valido su {}: {}", path, e.getMessage());
            filterChain.doFilter(request, response);
            return;
        }

        String email = claims.getSubject();
        if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {

            CustomUserDetails userDetails;
            try {
                userDetails = userDetailsService.loadUserByUsername(email);
            } catch (UsernameNotFoundException e) {
                // Token ancora valido ma utente eliminato o email cambiata: trattalo come anonimo.
                log.debug("JWT di un utente inesistente: {}", email);
                filterChain.doFilter(request, response);
                return;
            }

            // Versione delle sessioni cambiata (password, email, "esci da tutti") o logout fatto
            // con questo token: non vale più.
            if (jwtService.isTokenValid(claims, userDetails) && !sessionService.isRevoked(claims.getId())) {

                // I ruoli si leggono dal database, non dal token: se un admin ne toglie uno
                // l'effetto è immediato.
                UsernamePasswordAuthenticationToken authToken =
                        new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );

                authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authToken);
                // per il logout: quale token annullare e fino a quando
                request.setAttribute(TOKEN_ID_ATTRIBUTE, claims.getId());
                request.setAttribute(TOKEN_EXPIRES_ATTRIBUTE, claims.getExpiration().toInstant());
            }
        }

        filterChain.doFilter(request, response);
    }
}


