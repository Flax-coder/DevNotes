package it.aulab.chronicles.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.models.ArticleStatus;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {

    @Mock UserRepository userRepository;
    @Mock ArticleRepository articleRepository;
    @Mock ImageService imageService;

    private ArticleService service;
    private User autore;
    private final Principal principal =
            new UsernamePasswordAuthenticationToken("autore@devnotes.it", null, List.of());

    @BeforeEach
    void setUp() {
        service = new ArticleService(userRepository, articleRepository, imageService);

        autore = new User();
        autore.setId(1L);
        autore.setEmail("autore@devnotes.it");
        when(userRepository.findByEmail("autore@devnotes.it")).thenReturn(autore);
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

        service.create(fromForm, principal, null);

        ArgumentCaptor<Article> saved = ArgumentCaptor.forClass(Article.class);
        verify(articleRepository).save(saved.capture());

        assertNull(saved.getValue().getId(), "l'id deve essere generato dal database");
        assertSame(autore, saved.getValue().getUser());
        assertEquals(ArticleStatus.PUBLISHED, saved.getValue().getStatus());
        assertNull(saved.getValue().getPublishDate(), "la data la imposta @PrePersist al salvataggio");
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
