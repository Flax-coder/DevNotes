package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.LikeStateDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.PostLike;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.PostLikeRepository;

@ExtendWith(MockitoExtension.class)
class PostLikeServiceTest {

    @Mock PostLikeRepository postLikeRepository;
    @Mock ArticleRepository articleRepository;

    private PostLikeService service;
    private User lettore;

    @BeforeEach
    void setUp() {
        service = new PostLikeService(postLikeRepository, articleRepository);

        lettore = new User();
        lettore.setId(3L);
        lettore.setEmail("lettore@devnotes.it");
    }

    private Article article(ArticleStatus status) {
        Article a = new Article();
        a.setId(10L);
        a.setStatus(status);
        return a;
    }

    @Test
    void primoClickMetteIlLike() {
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(ArticleStatus.PUBLISHED)));
        when(postLikeRepository.findByUserIdAndArticleId(3L, 10L)).thenReturn(Optional.empty());
        when(postLikeRepository.countByArticleId(10L)).thenReturn(1L);

        LikeStateDto state = service.toggleLike(10L, lettore);

        assertTrue(state.liked());
        assertEquals(1L, state.likesCount());
        verify(postLikeRepository).save(any(PostLike.class));
    }

    @Test
    void secondoClickToglieIlLike() {
        PostLike existing = new PostLike();
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(ArticleStatus.PUBLISHED)));
        when(postLikeRepository.findByUserIdAndArticleId(3L, 10L)).thenReturn(Optional.of(existing));
        when(postLikeRepository.countByArticleId(10L)).thenReturn(0L);

        LikeStateDto state = service.toggleLike(10L, lettore);

        assertFalse(state.liked());
        assertEquals(0L, state.likesCount());
        verify(postLikeRepository).delete(existing);
    }

    @Test
    void nienteLikeSuArticoliNonPubblicati() {
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(ArticleStatus.HIDDEN)));

        assertThrows(ResponseStatusException.class, () -> service.toggleLike(10L, lettore));
        verify(postLikeRepository, never()).save(any());
    }

    @Test
    void perIVisitatoriLikedESempreFalse() {
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(ArticleStatus.PUBLISHED)));
        when(postLikeRepository.countByArticleId(10L)).thenReturn(4L);

        LikeStateDto state = service.getLikeState(10L, null);

        assertEquals(4L, state.likesCount());
        assertFalse(state.liked());
        verify(postLikeRepository, never()).existsByUserEmailIgnoreCaseAndArticleId(anyString(), any());
    }

    @Test
    void perUnUtenteLoggatoLikedRifletteIlDatabase() {
        var principal = new UsernamePasswordAuthenticationToken("lettore@devnotes.it", null, List.of());
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(ArticleStatus.PUBLISHED)));
        when(postLikeRepository.countByArticleId(10L)).thenReturn(4L);
        when(postLikeRepository.existsByUserEmailIgnoreCaseAndArticleId("lettore@devnotes.it", 10L))
                .thenReturn(true);

        assertTrue(service.getLikeState(10L, principal).liked());
    }
}
