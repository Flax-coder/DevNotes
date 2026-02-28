package it.aulab.chronicles.config;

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

@Configuration
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
            .cors(cors -> {})
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e
                .defaultAuthenticationEntryPointFor(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                    req -> req.getRequestURI().startsWith("/api/")
                )
            )
            .authorizeHttpRequests(auth -> auth
            // AUTH
            .requestMatchers("/api/auth/**").permitAll()

            // ADMIN
            .requestMatchers("/api/admin/**").hasRole("ADMIN")

            // CATEGORIE (pubbliche)
            .requestMatchers(HttpMethod.GET, "/api/categories/**").permitAll()

            // ARTICOLI (pubblici)
            .requestMatchers(HttpMethod.GET, "/api/articles").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/{id:\\d+}").permitAll()

            // ARTICOLI (writer)
            .requestMatchers(HttpMethod.GET, "/api/articles/mine/**")
                .hasAnyRole("WRITER", "ADMIN")

            .requestMatchers(HttpMethod.POST, "/api/articles")
                .hasAnyRole("WRITER", "ADMIN")

            .requestMatchers(HttpMethod.PUT, "/api/articles/mine/**")
                .hasAnyRole("WRITER", "ADMIN")

            .requestMatchers(HttpMethod.DELETE, "/api/articles/**")
                .hasAnyRole("WRITER", "ADMIN")

            // REVIEW
            .requestMatchers(HttpMethod.GET, "/api/review/**").hasAnyRole("REVISOR", "ADMIN")
            .requestMatchers(HttpMethod.PATCH, "/api/review/**").hasAnyRole("REVISOR", "ADMIN")

            // IMMAGINI: tutti possono vedere
            .requestMatchers(HttpMethod.GET, "/api/images/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/images").permitAll()
            // (opzionale) se hai anche sottopath tipo /api/articles/1/images/qualcosa
            .requestMatchers(HttpMethod.GET, "/api/articles/*/images/**").permitAll()

            // IMMAGINI: solo writer/admin possono modificare
            .requestMatchers(HttpMethod.POST, "/api/articles/*/images").hasAnyRole("WRITER", "ADMIN")
            .requestMatchers(HttpMethod.DELETE, "/api/images/**").hasAnyRole("WRITER", "ADMIN")

            // tutto il resto sotto /api richiede login
            .requestMatchers("/api/**").authenticated()

            // risorse non-api libere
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
