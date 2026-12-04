package io.github.flaxcoder.devnotes.controllers.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Image;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import software.amazon.awssdk.services.s3.S3Client;

/** Limiti per account, passando da sicurezza e controller (database vero, bucket finto). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ContentLimitsIntegrationTest {

    @MockitoBean S3Client s3;

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired ArticleRepository articleRepository;
    @Autowired ImageRepository imageRepository;

    private User author;
    private Long articleId;

    @BeforeEach
    void setUp() {
        String t = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername("lim_" + t);
        u.setHandle("lim_" + t);
        u.setEmail("lim_" + t + "@test.devnotes");
        u.setPassword("x");
        author = userRepository.save(u);

        Article a = new Article();
        a.setTitle("articolo");
        a.setSubtitle("sottotitolo");
        a.setBody("testo");
        a.setUser(author);
        a.setStatus(ArticleStatus.PUBLISHED);
        articleId = articleRepository.save(a).getId();
    }

    private org.springframework.test.web.servlet.ResultActions comment(String role) throws Exception {
        return mvc.perform(post("/api/articles/{id}/comments", articleId)
                .with(user(author.getEmail()).roles(role))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"ciao\"}"));
    }

    @Test
    void ilVentunesimoCommentoInUnOraVieneRifiutato() throws Exception {
        for (int i = 0; i < 20; i++) comment("USER").andExpect(status().isCreated());

        comment("USER")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message").value("Hai scritto molti commenti in poco tempo: riprova tra 60 minuti"));
    }

    @Test
    void unaNotaNonPuoAverePiuDi20Immagini() throws Exception {
        Article a = articleRepository.findById(articleId).orElseThrow();
        for (int i = 0; i < 20; i++) {
            imageRepository.save(Image.builder().path("http://localhost:9000/media/articles/x" + i + ".png").article(a).build());
        }

        mvc.perform(multipart("/api/articles/{id}/images", articleId)
                        .file(new MockMultipartFile("file", "a.png", "image/png", new byte[] { 1, 2, 3 }))
                        .with(user(author.getEmail()).roles("USER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Una nota può avere al massimo 20 immagini"));
    }
}
