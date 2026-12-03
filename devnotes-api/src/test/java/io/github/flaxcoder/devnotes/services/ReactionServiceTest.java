package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ReactionCountDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleReaction;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.ReactionType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class ReactionServiceTest {

    @Mock ArticleReactionRepository reactionRepository;
    @Mock ArticleRepository articleRepository;
    @Mock UserRepository userRepository;

    private ReactionService service;
    private User lettore;

    @BeforeEach
    void setUp() {
        service = new ReactionService(reactionRepository, articleRepository, userRepository);
        lettore = new User();
        lettore.setId(3L);
        lettore.setEmail("lettore@devnotes.it");
    }

    private void articolo(ArticleStatus status) {
        Article a = new Article();
        a.setId(10L);
        a.setStatus(status);
        when(articleRepository.findById(10L)).thenReturn(Optional.of(a));
    }

    @Test
    void ilVisitatoreVedeTutteLeReazioniNellOrdineGiustoSenzaReacted() {
        articolo(ArticleStatus.PUBLISHED);
        when(reactionRepository.countByType(10L))
                .thenReturn(List.<Object[]>of(new Object[] { ReactionType.FIRE, 2L }));

        List<ReactionCountDto> list = service.list(10L, null);

        assertEquals(List.of(ReactionType.values()), list.stream().map(ReactionCountDto::type).toList());
        assertEquals(2L, list.get(1).count());
        assertEquals(0L, list.get(0).count());
        assertTrue(list.stream().noneMatch(ReactionCountDto::reacted));
    }

    @Test
    void aggiungereUnaReazioneGiaDataNonLaDuplica() {
        articolo(ArticleStatus.PUBLISHED);
        when(reactionRepository.existsByUserIdAndArticleIdAndType(3L, 10L, ReactionType.HEART)).thenReturn(true);
        when(reactionRepository.countByType(10L))
                .thenReturn(List.<Object[]>of(new Object[] { ReactionType.HEART, 1L }));
        when(reactionRepository.findTypesByUser(3L, 10L)).thenReturn(List.of(ReactionType.HEART));

        List<ReactionCountDto> list = service.add(10L, ReactionType.HEART, lettore);

        verify(reactionRepository, never()).save(any());
        assertEquals(1L, list.get(0).count());
        assertTrue(list.get(0).reacted());
        assertFalse(list.get(1).reacted());
    }

    @Test
    void dueRichiesteQuasiInsiemeNonDannoErrore() {
        articolo(ArticleStatus.PUBLISHED);
        when(reactionRepository.save(any(ArticleReaction.class)))
                .thenThrow(new DataIntegrityViolationException("duplicato"));

        service.add(10L, ReactionType.FIRE, lettore); // nessuna eccezione
    }

    @Test
    void nienteReazioniSuArticoliNascosti() {
        articolo(ArticleStatus.HIDDEN);

        assertThrows(ResponseStatusException.class, () -> service.add(10L, ReactionType.HEART, lettore));
        assertThrows(ResponseStatusException.class, () -> service.remove(10L, ReactionType.HEART, lettore));
        verify(reactionRepository, never()).save(any());
    }

    @Test
    void topReactionsPrendeLePiuUsateEAParitaSegueLOrdine() {
        var top = ArticleService.topReactions(Map.of(
                ReactionType.LIGHTBULB, 5L,
                ReactionType.FIRE, 2L,
                ReactionType.HEART, 2L,
                ReactionType.MIND_BLOWN, 1L,
                ReactionType.RAISED_HANDS, 0L));

        assertEquals(List.of(ReactionType.LIGHTBULB, ReactionType.HEART, ReactionType.FIRE), top);
    }
}
