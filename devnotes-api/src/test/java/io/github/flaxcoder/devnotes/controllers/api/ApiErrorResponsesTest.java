package io.github.flaxcoder.devnotes.controllers.api;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Category;
import io.github.flaxcoder.devnotes.models.Comment;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CategoryRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

/**
 * Verifica, attraverso sicurezza + controller + ExceptionHandling, che gli errori
 * abbiano il codice HTTP giusto e un corpo JSON uniforme senza dettagli interni.
 * Solo richieste che NON modificano dati.
 *
 * I dati che servono (un articolo con un commento) li crea il test stesso: prima davano per scontato
 * che esistesse l'articolo con id 1, vero sul database di sviluppo ma non su uno nuovo (es. nella CI).
 * @Transactional: a fine test vengono annullati. MockMvc gira nello stesso thread, quindi li vede.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApiErrorResponsesTest {

    @Autowired
    MockMvc mvc;

    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ArticleRepository articleRepository;
    @Autowired CommentRepository commentRepository;

    private Long articleId;

    @BeforeEach
    void setUp() {
        String tag = UUID.randomUUID().toString().substring(0, 8);

        User author = new User();
        author.setUsername("autore_" + tag);
        author.setHandle("autore_" + tag);
        author.setEmail("autore_" + tag + "@test.devnotes");
        author.setPassword("x");
        author = userRepository.save(author);

        Category category = new Category();
        category.setName("test_" + tag);
        category = categoryRepository.save(category);

        Article article = new Article();
        article.setTitle("articolo di prova");
        article.setSubtitle("sottotitolo");
        article.setBody("testo");
        article.setUser(author);
        article.setCategory(category);
        article.setStatus(ArticleStatus.PUBLISHED);
        articleId = articleRepository.save(article).getId();

        // Commento di un utente con email: così il test sulle email controlla un caso reale
        Comment comment = new Comment();
        comment.setBody("un commento");
        comment.setCreatedAt(LocalDate.now());
        comment.setArticle(article);
        comment.setUser(author);
        commentRepository.save(comment);
    }

    @Test
    void articoloInesistente404() throws Exception {
        mvc.perform(get("/api/articles/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/articles/999999"));
    }

    @Test
    void commentiDiArticoloInesistente404() throws Exception {
        mvc.perform(get("/api/articles/999999/comments"))
                .andExpect(status().isNotFound());
    }

    @Test
    void loginConCredenzialiSbagliate401SenzaDettagli() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nessuno@devnotes.test\",\"password\":\"sbagliata123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Credenziali non valide"));
    }

    @Test
    void jsonMalformato400NonErroreInterno() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{questo non è json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Richiesta non valida"));
    }

    @Test
    void azioneRiservataSenzaLogin401() throws Exception {
        mvc.perform(put("/api/articles/{id}/reactions/HEART", articleId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenNonValidoTrattatoComeAnonimoNon500() throws Exception {
        // Su una rotta pubblica un token falso non deve rompere nulla...
        mvc.perform(get("/api/articles/{id}/reactions", articleId)
                        .header("Authorization", "Bearer token.falso.davvero"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("HEART"))
                .andExpect(jsonPath("$[0].reacted").value(false));

        // ...e su una rotta privata deve dare 401, non 500.
        mvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer token.falso.davvero"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profiloPubblicoInesistente404() throws Exception {
        mvc.perform(get("/api/users/handle_che_non_esiste_davvero"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Utente non trovato"));
    }

    @Test
    void profiloPrivatoMeRestaRiservatoAncheConLaRottaPubblica() throws Exception {
        // /api/users/{handle} è pubblico, ma /api/users/me deve continuare a richiedere il login
        mvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void seguireRichiedeIlLogin() throws Exception {
        mvc.perform(post("/api/users/qualcuno/follow"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void followerDiUnUtenteInesistente404() throws Exception {
        mvc.perform(get("/api/users/handle_che_non_esiste_davvero/followers"))
                .andExpect(status().isNotFound());
    }

    @Test
    void homePaginataConFormatoStabile() throws Exception {
        mvc.perform(get("/api/articles").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.hasNext").isBoolean());
    }

    @Test
    void suggerimentiPubbliciNonSonoScambiatiPerUnHandle() throws Exception {
        // "/api/users/suggestions" deve arrivare ai suggerimenti, non al profilo di un utente "suggestions"
        mvc.perform(get("/api/users/suggestions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void commentiPubbliciNonEspongonoEmail() throws Exception {
        mvc.perform(get("/api/articles/{id}/comments", articleId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("un commento")))   // il commento c'è davvero
                .andExpect(content().string(not(containsString("email"))))
                .andExpect(content().string(not(containsString("password"))));
    }
}
