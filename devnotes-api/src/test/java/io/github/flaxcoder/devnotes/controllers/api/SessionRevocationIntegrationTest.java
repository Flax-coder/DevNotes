package io.github.flaxcoder.devnotes.controllers.api;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.RoleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.EmailService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** Revoca delle sessioni sul database vero (V11), passando dal filtro JWT. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SessionRevocationIntegrationTest {

    private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    @MockitoBean EmailService emailService;

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired RoleRepository roleRepository;
    @Autowired PasswordEncoder encoder;
    @Value("${jwt.secret}") String jwtSecret;

    private User user;
    private String ip;

    @BeforeEach
    void setUp() {
        String t = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername("sess_" + t);
        u.setHandle("sess_" + t);
        u.setEmail("sess_" + t + "@test.devnotes");
        u.setPassword(encoder.encode("password-1"));
        u.setEmailVerifiedAt(Instant.now());
        u.setRoles(new ArrayList<>());
        user = userRepository.save(u);
        ip = "10.99.0." + NEXT_IP.getAndIncrement();
    }

    /** Un login = un dispositivo: restituisce il token. */
    private String login(String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").with(r -> { r.setRemoteAddr(ip); return r; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token));
    }

    private ResultActions changePassword(String token, String current, String next) throws Exception {
        return mvc.perform(put("/api/users/me").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user.getUsername() + "\",\"email\":\"" + user.getEmail()
                        + "\",\"password\":\"" + next + "\",\"currentPassword\":\"" + current + "\"}"));
    }

    @Test
    void ilLogoutAnnullaSoloIlTokenDiQuelDispositivo() throws Exception {
        String pc = login("password-1");
        String telefono = login("password-1");

        mvc.perform(post("/api/users/me/logout").header("Authorization", "Bearer " + pc))
                .andExpect(status().isNoContent());

        me(pc).andExpect(status().isUnauthorized());
        me(telefono).andExpect(status().isOk());
    }

    @Test
    void cambiandoLaPasswordEsconoGliAltriDispositiviMaNonQuesto() throws Exception {
        String pc = login("password-1");
        String telefono = login("password-1");

        String body = changePassword(pc, "password-1", "password-2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andReturn().getResponse().getContentAsString();
        String nuovo = JsonPath.read(body, "$.token");

        me(pc).andExpect(status().isUnauthorized());
        me(telefono).andExpect(status().isUnauthorized());
        me(nuovo).andExpect(status().isOk());
    }

    @Test
    void senzaCambioPasswordNessunTokenNuovoESessioniIntatte() throws Exception {
        String pc = login("password-1");
        String telefono = login("password-1");

        mvc.perform(put("/api/users/me").header("Authorization", "Bearer " + pc)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"Nome nuovo\",\"email\":\"" + user.getEmail() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").doesNotExist());

        me(pc).andExpect(status().isOk());
        me(telefono).andExpect(status().isOk());
    }

    @Test
    void esciDaTuttiIDispositivi() throws Exception {
        String pc = login("password-1");
        String telefono = login("password-1");

        mvc.perform(post("/api/users/me/logout-all").header("Authorization", "Bearer " + pc))
                .andExpect(status().isNoContent());

        me(pc).andExpect(status().isUnauthorized());
        me(telefono).andExpect(status().isUnauthorized());
        // si può rientrare normalmente
        me(login("password-1")).andExpect(status().isOk());
    }

    @Test
    void ogniLoginHaUnTokenDiverso() throws Exception {
        assertNotEquals(login("password-1"), login("password-1"));
    }

    @Test
    void unRuoloToltoValeSubito() throws Exception {
        user.getRoles().add(roleRepository.findByName("ROLE_ADMIN"));
        userRepository.saveAndFlush(user);
        String token = login("password-1");
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        user.getRoles().clear();
        userRepository.saveAndFlush(user);

        // il token dice ancora ADMIN, ma il server guarda il database
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
    }

    @Test
    void tokenDiPrimaDellaRevocaSenzaVersioneRifiutato() throws Exception {
        // firmato con il segreto giusto ma senza "ver" né jti, come quelli emessi prima di V11
        String vecchio = Jwts.builder()
                .setClaims(Map.of("roles", List.of("ROLE_USER")))
                .setSubject(user.getEmail())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 600_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        me(vecchio).andExpect(status().isUnauthorized());
    }
}
