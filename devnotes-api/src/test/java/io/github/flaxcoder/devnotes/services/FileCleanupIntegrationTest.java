package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.atLeast;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Image;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;

/**
 * Cancellazione definitiva: sul database vero (con transazioni vere, quindi niente @Transactional
 * sulla classe) si controlla che i file spariscano dal bucket solo a cancellazione confermata.
 * Il bucket è finto: S3Client è un mock.
 */
@SpringBootTest
class FileCleanupIntegrationTest {

    @MockitoBean S3Client s3;

    @Autowired AccountService accountService;
    @Autowired ArticleService articleService;
    @Autowired ImageService imageService;
    @Autowired UserRepository userRepository;
    @Autowired ArticleRepository articleRepository;
    @Autowired ImageRepository imageRepository;
    @Autowired TransactionTemplate tx;

    @Value("${storage.s3.public-base-url}") String base;

    private User user;
    private Long articleId;
    private Long imageId;
    private String tag;

    @BeforeEach
    void setUp() {
        tag = UUID.randomUUID().toString().substring(0, 8);

        User u = new User();
        u.setUsername("file_" + tag);
        u.setHandle("file_" + tag);
        u.setEmail("file_" + tag + "@test.devnotes");
        u.setPassword("x");
        u.setAvatarUrl(base + "/avatars/foto-" + tag + ".png");
        user = userRepository.save(u);

        Article a = new Article();
        a.setTitle("nota con immagini");
        a.setSubtitle("sottotitolo");
        a.setBody("testo");
        a.setUser(user);
        a.setStatus(ArticleStatus.PUBLISHED);
        articleId = articleRepository.save(a).getId();

        Article saved = articleRepository.findById(articleId).orElseThrow();
        imageId = imageRepository.save(Image.builder().path(base + "/articles/uno-" + tag + ".png").article(saved).build()).getId();
        imageRepository.save(Image.builder().path(base + "/articles/due-" + tag + ".jpg").article(saved).build());

        clearInvocations(s3);
    }

    @AfterEach
    void cleanUp() {
        userRepository.findById(user.getId()).ifPresent(accountService::deleteUserAndContent);
    }

    private Principal author() {
        return new UsernamePasswordAuthenticationToken(user.getEmail(), null, List.of());
    }

    private Set<String> deletedKeys() {
        ArgumentCaptor<DeleteObjectRequest> del = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3, atLeast(0)).deleteObject(del.capture());
        return del.getAllValues().stream().map(DeleteObjectRequest::key).collect(Collectors.toSet());
    }

    @Test
    void eliminandoLAccountSparisconoImmaginiEFotoProfilo() {
        accountService.deleteUserAndContent(userRepository.findById(user.getId()).orElseThrow());

        assertFalse(userRepository.existsById(user.getId()));
        assertEquals(Set.of("articles/uno-" + tag + ".png", "articles/due-" + tag + ".jpg", "avatars/foto-" + tag + ".png"),
                deletedKeys());
    }

    @Test
    void seLaCancellazioneDellAccountVieneAnnullataIFileRestano() {
        tx.executeWithoutResult(status -> {
            accountService.deleteUserAndContent(userRepository.findById(user.getId()).orElseThrow());
            status.setRollbackOnly();
        });

        assertTrue(userRepository.existsById(user.getId()));
        verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void eliminandoUnaNotaSparisconoLeSueImmagini() {
        articleService.deleteMine(articleId, author());

        assertFalse(articleRepository.existsById(articleId));
        assertEquals(Set.of("articles/uno-" + tag + ".png", "articles/due-" + tag + ".jpg"), deletedKeys());
    }

    @Test
    void eliminandoUnImmagineSparisceSoloQuella() {
        imageService.delete(imageId, author());

        assertFalse(imageRepository.existsById(imageId));
        assertEquals(Set.of("articles/uno-" + tag + ".png"), deletedKeys());
    }
}
