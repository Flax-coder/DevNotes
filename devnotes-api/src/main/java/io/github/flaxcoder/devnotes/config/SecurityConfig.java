package io.github.flaxcoder.devnotes.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final CorsConfigurationSource corsConfigurationSource;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, CorsConfigurationSource corsConfigurationSource) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.corsConfigurationSource = corsConfigurationSource;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e
                .defaultAuthenticationEntryPointFor(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                    req -> req.getRequestURI().startsWith("/api")
                )
            )
            .authorizeHttpRequests(auth -> auth
            .requestMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
            .requestMatchers("/api/auth/**").permitAll()
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .requestMatchers(HttpMethod.GET, "/api/categories/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/tags/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/search").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/{id:\\d+}").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/comments").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/reactions").permitAll()
            .requestMatchers("/api/moderation/**").hasAnyRole("MODERATOR", "ADMIN")
            // Profilo privato (prima della regola pubblica qui sotto, che altrimenti lo includerebbe)
            .requestMatchers("/api/users/me", "/api/users/me/**").authenticated()
            .requestMatchers(HttpMethod.GET, "/api/users/*").permitAll()   // profili e suggerimenti
            .requestMatchers(HttpMethod.GET, "/api/users/*/followers", "/api/users/*/following").permitAll()
            // POST/DELETE /api/users/{handle}/follow ricadono in "/api/**" authenticated qui sotto
            .requestMatchers(HttpMethod.GET, "/api/images/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/images").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/images/**").permitAll()
            // Tutto il resto richiede solo il login: pubblicare, modificare e cancellare i propri
            // articoli e le loro immagini è aperto a tutti gli utenti. Il controllo "è tuo?"
            // lo fanno i service (findByIdAndUser, SecurityUtils.canEditArticleImages).
            .requestMatchers("/api/**").authenticated()
            .anyRequest().permitAll()
        );

        http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
