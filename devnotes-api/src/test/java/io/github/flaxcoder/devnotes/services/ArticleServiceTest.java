package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.ReactionType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {

    @Mock UserRepository userRepository;
    @Mock ArticleRepository articleRepository;
    @Mock ImageService imageService;
    @Mock ArticleReactionRepository reactionRepository;
    @Mock CommentRepository commentRepository;
    @Mock TagService tagService;
    @Mock ImageRepository imageRepository;
    @Mock StoredFiles storedFiles;

    private ArticleService service;
    private User autore;
    private final Principal principal =
            new UsernamePasswordAuthenticationToken("autore@devnotes.it", null, List.of());

    @BeforeEach
    void setUp() {
        service = new ArticleService(userRepository, articleRepository, imageService,
                reactionRepository, commentRepository, tagService, imageRepository, storedFiles);

        autore = new User();
        autore.setId(1L);
        autore.setEmail("autore@devnotes.it");
        // lenient: i test del feed ricevono già l'utente e non lo cercano per email
        lenient().when(userRepository.findByEmail("autore@devnotes.it")).thenReturn(autore);
    }

    @Test
    void creazioneIgnoraIdStatoEDateInviatiDalClient() {
        when(articleRepository.save(any(Article.class))).thenAnswer(inv -> inv.getArgument(0));

        // Un client malintenzionato prova a sovrascrivere l'articolo 99 e a crearlo già "nascosto"
        Article fromForm = new Article();
        fromForm.setId(99L);
        fromForm.setTitle("Titolo");
        fromForm.setSubtitle("Sottotitolo");
        fromForm.setBody("Testo");
        fromForm.setStatus(ArticleStatus.HIDDEN);
        fromForm.setPublishDate(LocalDate.of(2000, 1, 1));

        service.create(fromForm, principal, null, null);

        ArgumentCaptor<Article> saved = ArgumentCaptor.forClass(Article.class);
        verify(articleRepository).save(saved.capture());

        assertNull(saved.getValue().getId(), "l'id deve essere generato dal database");
        assertSame(autore, saved.getValue().getUser());
        assertEquals(ArticleStatus.PUBLISHED, saved.getValue().getStatus());
        assertNull(saved.getValue().getPublishDate(), "la data la imposta @PrePersist al salvataggio");
    }

    @Test
    void feedAggiungeReazioniECommentiDaQueryAggregate() {
        Article a1 = new Article();
        a1.setId(10L);
        a1.setStatus(ArticleStatus.PUBLISHED);
        Article a2 = new Article();
        a2.setId(11L);
        a2.setStatus(ArticleStatus.PUBLISHED);

        when(articleRepository.findFeed(any(), any()))
                .thenReturn(new PageImpl<>(List.of(a1, a2), PageRequest.of(0, 10), 2));
        when(reactionRepository.countByArticleIdsAndType(List.of(10L, 11L)))
                .thenReturn(List.<Object[]>of(
                        new Object[] { 10L, ReactionType.HEART, 1L },
                        new Object[] { 10L, ReactionType.FIRE, 2L }));
        when(commentRepository.countByArticleIds(List.of(10L, 11L)))
                .thenReturn(List.<Object[]>of(new Object[] { 11L, 2L }));

        var page = service.readFeedPage(autore, 0, 10);

        assertEquals(2, page.items().size());
        assertEquals(3, page.items().get(0).getReactionsCount());
        assertEquals(List.of(ReactionType.FIRE, ReactionType.HEART), page.items().get(0).getTopReactions());
        assertEquals(0, page.items().get(0).getCommentsCount());
        assertEquals(0, page.items().get(1).getReactionsCount());
        assertEquals(List.of(), page.items().get(1).getTopReactions());
        assertEquals(2, page.items().get(1).getCommentsCount());
        assertEquals(false, page.hasNext());
    }

    @Test
    void dimensioneDellaPaginaLimitataLatoServer() {
        when(articleRepository.findFeed(any(), any())).thenAnswer(inv ->
                new PageImpl<Article>(List.of(), inv.getArgument(1), 0));

        var page = service.readFeedPage(autore, -3, 10_000);

        assertEquals(0, page.page());
        assertEquals(ArticleService.MAX_PAGE_SIZE, page.size());
    }

    @Test
    void modificaNonCambiaLoStato() {
        Article esistente = new Article();
        esistente.setId(5L);
        esistente.setUser(autore);
        esistente.setStatus(ArticleStatus.HIDDEN);
        when(articleRepository.findByIdAndUser(5L, autore)).thenReturn(Optional.of(esistente));
        when(articleRepository.save(any(Article.class))).thenAnswer(inv -> inv.getArgument(0));

        Article modifiche = new Article();
        modifiche.setTitle("Nuovo titolo");
        modifiche.setStatus(ArticleStatus.PUBLISHED); // tentativo di "auto-ripristino"

        service.updateMine(5L, modifiche, principal, null);

        assertEquals("Nuovo titolo", esistente.getTitle());
        assertEquals(ArticleStatus.HIDDEN, esistente.getStatus(), "solo un moderatore può ripristinarlo");
    }
}
