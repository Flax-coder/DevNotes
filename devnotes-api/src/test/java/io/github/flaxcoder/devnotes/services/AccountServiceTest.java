package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.UpdateMeRequest;
import io.github.flaxcoder.devnotes.models.Role;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CareerRequestRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.PasswordResetTokenRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private static final String EMAIL = "mario@devnotes.it";
    private static final String PASSWORD = "password-attuale";

    @Mock UserRepository userRepository;
    @Mock ArticleRepository articleRepository;
    @Mock CommentRepository commentRepository;
    @Mock ArticleReactionRepository reactionRepository;
    @Mock ImageRepository imageRepository;
    @Mock CareerRequestRepository careerRequestRepository;
    @Mock StoredFiles storedFiles;
    @Mock PasswordResetTokenRepository resetTokenRepository;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private AccountService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new AccountService(userRepository, articleRepository, commentRepository,
                reactionRepository, imageRepository, careerRequestRepository, encoder, storedFiles, resetTokenRepository);

        user = new User();
        user.setId(7L);
        user.setUsername("Mario");
        user.setHandle("mario");
        user.setEmail(EMAIL);
        user.setPassword(encoder.encode(PASSWORD));
        user.setRoles(new ArrayList<>());

        // lenient: i test sull'handle dei nuovi utenti non cercano l'utente loggato
        lenient().when(userRepository.findByEmail(EMAIL)).thenReturn(user);
    }

    private UpdateMeRequest request(String email, String newPassword, String currentPassword) {
        UpdateMeRequest r = new UpdateMeRequest();
        r.username = "Mario Rossi";
        r.email = email;
        r.password = newPassword;
        r.currentPassword = currentPassword;
        r.bio = "Ciao";
        return r;
    }

    private static HttpStatus statusOf(ResponseStatusException ex) {
        return HttpStatus.valueOf(ex.getStatusCode().value());
    }

    @Nested
    class UpdateMe {

        @Test
        void modificaSoloDatiPubbliciNonRichiedePasswordNeNuovoLogin() {
            var result = service.updateMe(EMAIL, request(EMAIL, null, null));

            assertFalse(result.reloginRequired());
            assertEquals("Mario Rossi", user.getUsername());
            verify(userRepository).save(user);
        }

        @Test
        void cambioEmailSenzaPasswordAttualeRifiutato() {
            var ex = assertThrows(ResponseStatusException.class,
                    () -> service.updateMe(EMAIL, request("nuova@devnotes.it", null, null)));

            assertEquals(HttpStatus.BAD_REQUEST, statusOf(ex));
            assertEquals(EMAIL, user.getEmail());
            verify(userRepository, never()).save(any());
        }

        @Test
        void cambioEmailConPasswordSbagliataRifiutato() {
            var ex = assertThrows(ResponseStatusException.class,
                    () -> service.updateMe(EMAIL, request("nuova@devnotes.it", null, "sbagliata")));

            assertEquals(HttpStatus.BAD_REQUEST, statusOf(ex));
            verify(userRepository, never()).save(any());
        }

        @Test
        void cambioEmailVersoEmailGiaUsataRifiutato() {
            when(userRepository.existsByEmail("presa@devnotes.it")).thenReturn(true);

            var ex = assertThrows(ResponseStatusException.class,
                    () -> service.updateMe(EMAIL, request("presa@devnotes.it", null, PASSWORD)));

            assertEquals(HttpStatus.CONFLICT, statusOf(ex));
        }

        @Test
        void cambioEmailCorrettoRichiedeNuovoLogin() {
            var result = service.updateMe(EMAIL, request("nuova@devnotes.it", null, PASSWORD));

            assertTrue(result.reloginRequired());
            assertEquals("nuova@devnotes.it", user.getEmail());
        }

        @Test
        void cambioSoloMaiuscoleEmailNonContaComeCambio() {
            var result = service.updateMe(EMAIL, request("MARIO@devnotes.it", null, null));
            assertFalse(result.reloginRequired());
        }

        @Test
        void cambioPasswordSenzaPasswordAttualeRifiutato() {
            assertThrows(ResponseStatusException.class,
                    () -> service.updateMe(EMAIL, request(EMAIL, "nuova-password", null)));
            assertTrue(encoder.matches(PASSWORD, user.getPassword()));
        }

        @Test
        void cambioPasswordCorrettoSalvaLaNuovaCifrata() {
            var result = service.updateMe(EMAIL, request(EMAIL, "nuova-password", PASSWORD));

            assertFalse(result.reloginRequired());
            assertTrue(encoder.matches("nuova-password", user.getPassword()));
            // i link di recupero password ancora aperti non valgono più
            verify(resetTokenRepository).deleteAllByUserId(7L);
        }
    }

    @Nested
    class Handle {

        private UpdateMeRequest withHandle(String handle) {
            UpdateMeRequest r = request(EMAIL, null, null);
            r.handle = handle;
            return r;
        }

        @Test
        void cambioVersoHandleLiberoSalvatoInMinuscolo() {
            service.updateMe(EMAIL, withHandle("Mario_Dev"));
            assertEquals("mario_dev", user.getHandle());
        }

        @Test
        void handleGiaPresoRifiutato() {
            when(userRepository.existsByHandle("preso")).thenReturn(true);

            var ex = assertThrows(ResponseStatusException.class,
                    () -> service.updateMe(EMAIL, withHandle("preso")));

            assertEquals(HttpStatus.CONFLICT, statusOf(ex));
            assertEquals("mario", user.getHandle());
        }

        @Test
        void handleNonValidoRifiutato() {
            var ex = assertThrows(ResponseStatusException.class,
                    () -> service.updateMe(EMAIL, withHandle("1 non va")));
            assertEquals(HttpStatus.BAD_REQUEST, statusOf(ex));
        }

        @Test
        void handleRiservatoRifiutato() {
            var ex = assertThrows(ResponseStatusException.class,
                    () -> service.updateMe(EMAIL, withHandle("admin")));
            assertEquals(HttpStatus.CONFLICT, statusOf(ex));
        }

        @Test
        void stessoHandleConMaiuscoleNonEUnCambio() {
            service.updateMe(EMAIL, withHandle("MARIO"));

            assertEquals("mario", user.getHandle());
            verify(userRepository, never()).existsByHandle(any());
        }

        @Test
        void nuovoUtenteSenzaHandleLoRiceveDalNomeConSuffissoSeOccupato() {
            when(userRepository.existsByHandle("mario_rossi")).thenReturn(true);
            when(userRepository.existsByHandle("mario_rossi2")).thenReturn(false);

            assertEquals("mario_rossi2", service.handleForNewUser(null, "Mario Rossi"));
        }

        @Test
        void nuovoUtenteConHandleSceltoValidoELibero() {
            assertEquals("super_dev", service.handleForNewUser("Super_Dev", "Mario Rossi"));
        }
    }

    @Nested
    class DeleteMe {

        @Test
        void passwordSbagliataNonCancellaNulla() {
            assertThrows(ResponseStatusException.class, () -> service.deleteMe(EMAIL, "sbagliata"));

            verify(userRepository, never()).delete(any());
            verify(articleRepository, never()).deleteAllByAuthor(anyLong());
        }

        @Test
        void ultimoAdminNonPuoCancellarsi() {
            Role admin = new Role(1L, "ROLE_ADMIN", List.of());
            user.setRoles(new ArrayList<>(List.of(admin)));
            when(userRepository.countByRoles_Name("ROLE_ADMIN")).thenReturn(1L);

            var ex = assertThrows(ResponseStatusException.class, () -> service.deleteMe(EMAIL, PASSWORD));

            assertEquals(HttpStatus.CONFLICT, statusOf(ex));
            verify(userRepository, never()).delete(any());
        }

        @Test
        void cancellaContenutiNellOrdineGiustoPoiLUtente() {
            service.deleteMe(EMAIL, PASSWORD);

            // Prima ciò che punta agli articoli, poi gli articoli, poi l'utente.
            InOrder order = inOrder(reactionRepository, commentRepository, imageRepository,
                    articleRepository, careerRequestRepository, userRepository);
            order.verify(reactionRepository).deleteAllInvolvingUser(7L);
            order.verify(commentRepository).deleteAllInvolvingUser(7L);
            order.verify(imageRepository).deleteAllOnArticlesOf(7L);
            order.verify(articleRepository).deleteAllByAuthor(7L);
            order.verify(careerRequestRepository).deleteAllByUserId(7L);
            order.verify(userRepository).delete(user);
        }

        @Test
        void cancellaAncheIFileDelleNoteELaFotoProfiloDopoLeRighe() {
            user.setAvatarUrl("http://localhost:9000/media/avatars/7-foto.png");
            when(imageRepository.findPathsOnArticlesOf(7L)).thenReturn(List.of(
                    "http://localhost:9000/media/articles/a.png",
                    "http://localhost:9000/media/articles/b.jpg"));

            service.deleteMe(EMAIL, PASSWORD);

            // gli URL si leggono prima di cancellare le righe; i file si cancellano dopo l'utente
            InOrder order = inOrder(imageRepository, userRepository, storedFiles);
            order.verify(imageRepository).findPathsOnArticlesOf(7L);
            order.verify(imageRepository).deleteAllOnArticlesOf(7L);
            order.verify(userRepository).delete(user);
            order.verify(storedFiles).deleteAfterCommit(List.of(
                    "http://localhost:9000/media/articles/a.png",
                    "http://localhost:9000/media/articles/b.jpg",
                    "http://localhost:9000/media/avatars/7-foto.png"));
        }
    }
}
