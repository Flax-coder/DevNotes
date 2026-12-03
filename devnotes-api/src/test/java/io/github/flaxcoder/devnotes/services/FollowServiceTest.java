package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.FollowStateDto;
import io.github.flaxcoder.devnotes.models.Follow;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.FollowRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class FollowServiceTest {

    @Mock FollowRepository followRepository;
    @Mock UserRepository userRepository;
    @Mock ArticleRepository articleRepository;

    private FollowService service;
    private User me;
    private User mario;
    private final Principal principal = new UsernamePasswordAuthenticationToken("me@devnotes.it", null, List.of());

    @BeforeEach
    void setUp() {
        service = new FollowService(followRepository, userRepository, articleRepository);

        me = user(1L, "me@devnotes.it", "io");
        mario = user(2L, "mario@devnotes.it", "mario");

        when(userRepository.findByEmail("me@devnotes.it")).thenReturn(me);
    }

    private static User user(long id, String email, String handle) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setHandle(handle);
        return u;
    }

    @Test
    void seguireUnUtenteSalvaIlFollowERestituisceIlNuovoConteggio() {
        when(userRepository.findByHandle("mario")).thenReturn(Optional.of(mario));
        when(followRepository.existsByFollowerIdAndFollowedId(1L, 2L)).thenReturn(false);
        when(followRepository.countByFollowedId(2L)).thenReturn(1L);

        FollowStateDto state = service.follow("Mario", principal); // l'handle viene normalizzato

        ArgumentCaptor<Follow> saved = ArgumentCaptor.forClass(Follow.class);
        verify(followRepository).save(saved.capture());
        assertEquals(1L, saved.getValue().getFollowerId());
        assertEquals(2L, saved.getValue().getFollowedId());
        assertTrue(state.following());
        assertEquals(1L, state.followersCount());
    }

    @Test
    void seguireDiNuovoNonCreaDoppioni() {
        when(userRepository.findByHandle("mario")).thenReturn(Optional.of(mario));
        when(followRepository.existsByFollowerIdAndFollowedId(1L, 2L)).thenReturn(true);

        assertTrue(service.follow("mario", principal).following());
        verify(followRepository, never()).save(any());
    }

    @Test
    void nonSiPuoSeguireSeStessi() {
        when(userRepository.findByHandle("io")).thenReturn(Optional.of(me));

        var ex = assertThrows(ResponseStatusException.class, () -> service.follow("io", principal));

        assertEquals(HttpStatus.BAD_REQUEST, HttpStatus.valueOf(ex.getStatusCode().value()));
        verify(followRepository, never()).save(any());
    }

    @Test
    void seguireUnHandleInesistente404() {
        when(userRepository.findByHandle("nessuno")).thenReturn(Optional.empty());

        var ex = assertThrows(ResponseStatusException.class, () -> service.follow("nessuno", principal));
        assertEquals(HttpStatus.NOT_FOUND, HttpStatus.valueOf(ex.getStatusCode().value()));
    }

    @Test
    void smettereDiSeguire() {
        when(userRepository.findByHandle("mario")).thenReturn(Optional.of(mario));
        when(followRepository.countByFollowedId(2L)).thenReturn(0L);

        FollowStateDto state = service.unfollow("mario", principal);

        verify(followRepository).unfollow(1L, 2L);
        assertFalse(state.following());
        assertEquals(0L, state.followersCount());
    }
}
