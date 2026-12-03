package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.CommentApiDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Comment;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock CommentRepository commentRepository;
    @Mock ArticleRepository articleRepository;

    private CommentService service;
    private User autore;

    @BeforeEach
    void setUp() {
        service = new CommentService(commentRepository, articleRepository);

        autore = new User();
        autore.setId(1L);
        autore.setUsername("Mario");
        autore.setEmail("mario@devnotes.it");
        autore.setAvatarUrl("https://img/mario.png");
    }

    private static Principal loggedIn(String email, String... roles) {
        return new UsernamePasswordAuthenticationToken(email, null,
                Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }

    private Article article(long id, ArticleStatus status) {
        Article a = new Article();
        a.setId(id);
        a.setStatus(status);
        a.setUser(autore);
        return a;
    }

    private Comment comment(long id, User user) {
        Comment c = new Comment();
        c.setId(id);
        c.setBody("Bel post");
        c.setUser(user);
        return c;
    }

    private static HttpStatus statusOf(ResponseStatusException ex) {
        return HttpStatus.valueOf(ex.getStatusCode().value());
    }

    @Test
    void ilDtoContieneSoloDatiPubbliciDellAutore() {
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(10L, ArticleStatus.PUBLISHED)));
        when(commentRepository.findByArticleIdOrderByCreatedAtDescIdDesc(10L))
                .thenReturn(List.of(comment(5L, autore)));

        CommentApiDto dto = service.getCommentsByArticle(10L, null).get(0);

        assertEquals("Mario", dto.authorName());
        assertEquals("https://img/mario.png", dto.authorAvatarUrl());
        // CommentApiDto non ha proprio un campo email: il record lo garantisce in compilazione.
    }

    @Test
    void commentiDiArticoloNonPubblicatoNascostiAiVisitatori() {
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(10L, ArticleStatus.HIDDEN)));

        var ex = assertThrows(ResponseStatusException.class,
                () -> service.getCommentsByArticle(10L, null));
        assertEquals(HttpStatus.NOT_FOUND, statusOf(ex));
    }

    @Test
    void nonSiCommentaUnArticoloNonPubblicato() {
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(10L, ArticleStatus.HIDDEN)));

        assertThrows(ResponseStatusException.class,
                () -> service.createComment(10L, "ciao", autore));
        verify(commentRepository, never()).save(any());
    }

    @Test
    void ilTestoVieneSalvatoSenzaSpaziAiBordi() {
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article(10L, ArticleStatus.PUBLISHED)));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));

        CommentApiDto dto = service.createComment(10L, "   ciao   ", autore);

        assertEquals("ciao", dto.body());
    }

    @Test
    void unAltroUtenteNonPuoCancellareIlCommento() {
        when(commentRepository.findById(5L)).thenReturn(Optional.of(comment(5L, autore)));

        var ex = assertThrows(ResponseStatusException.class,
                () -> service.deleteComment(5L, loggedIn("altro@devnotes.it", "ROLE_USER")));

        assertEquals(HttpStatus.FORBIDDEN, statusOf(ex));
        verify(commentRepository, never()).delete(any());
    }

    @Test
    void lAutoreCancellaIlProprioCommento() {
        Comment c = comment(5L, autore);
        when(commentRepository.findById(5L)).thenReturn(Optional.of(c));

        service.deleteComment(5L, loggedIn("mario@devnotes.it", "ROLE_USER"));

        verify(commentRepository).delete(c);
    }

    @Test
    void unAdminPuoModerareQualsiasiCommento() {
        Comment c = comment(5L, autore);
        when(commentRepository.findById(5L)).thenReturn(Optional.of(c));

        service.deleteComment(5L, loggedIn("admin@devnotes.it", "ROLE_ADMIN"));

        verify(commentRepository).delete(c);
    }
}
