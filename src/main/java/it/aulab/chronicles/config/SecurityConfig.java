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
            .requestMatchers(HttpMethod.GET, "/api/articles").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/search").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/{id:\\d+}").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/comments").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/likes").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/mine/**")
                .hasAnyRole("WRITER", "ADMIN")
            .requestMatchers(HttpMethod.POST, "/api/articles")
                .hasAnyRole("WRITER", "ADMIN")
            .requestMatchers(HttpMethod.PUT, "/api/articles/mine/**")
                .hasAnyRole("WRITER", "ADMIN")
            .requestMatchers(HttpMethod.DELETE, "/api/articles/**")
                .hasAnyRole("WRITER", "ADMIN")
            .requestMatchers(HttpMethod.GET, "/api/review/**").hasAnyRole("REVISOR", "ADMIN")
            .requestMatchers(HttpMethod.PATCH, "/api/review/**").hasAnyRole("REVISOR", "ADMIN")
            .requestMatchers(HttpMethod.GET, "/api/images/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/images").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/articles/*/images/**").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/articles/*/images").hasAnyRole("WRITER", "ADMIN")
            .requestMatchers(HttpMethod.DELETE, "/api/images/**").hasAnyRole("WRITER", "ADMIN")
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
