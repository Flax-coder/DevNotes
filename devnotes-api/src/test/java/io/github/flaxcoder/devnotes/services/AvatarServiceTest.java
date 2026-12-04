package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@ExtendWith(MockitoExtension.class)
class AvatarServiceTest {

    private static final String EMAIL = "mario@devnotes.it";
    private static final String BASE = "http://localhost:9000/media";

    private static final byte[] PNG = TestImages.png();
    private static final byte[] JPEG = TestImages.jpeg();
    private static final byte[] WEBP = TestImages.webpWithMetadata();

    @Mock UserRepository userRepository;
    @Mock S3Client s3;

    private AvatarService service;
    private User user;

    @BeforeEach
    void setUp() {
        // StoredFiles vero sullo stesso S3 finto: senza transazione cancella subito
        service = new AvatarService(userRepository, s3, new StoredFiles(s3, "media", BASE), "media", BASE);
        user = new User();
        user.setId(7L);
        user.setEmail(EMAIL);
    }

    private static MockMultipartFile file(byte[] bytes, String declaredType) {
        return new MockMultipartFile("file", "foto", declaredType, bytes);
    }

    private static HttpStatus statusOf(Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        return HttpStatus.valueOf(ex.getStatusCode().value());
    }

    @Test
    void caricaUnPngESalvaLUrlPubblico() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);

        String url = service.upload(EMAIL, file(PNG, "image/png"));

        ArgumentCaptor<PutObjectRequest> put = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3).putObject(put.capture(), any(RequestBody.class));
        assertEquals("media", put.getValue().bucket());
        assertTrue(put.getValue().key().matches("avatars/7-[0-9a-f-]{36}\\.png"), put.getValue().key());
        assertEquals("image/png", put.getValue().contentType());
        assertEquals(BASE + "/" + put.getValue().key(), url);
        assertEquals(url, user.getAvatarUrl());
        verify(userRepository).save(user);
    }

    @Test
    void ilFormatoSiDecideDaiByteNonDalContentTypeDichiarato() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);

        // dichiarato PNG ma in realtà è un JPEG: viene salvato come JPEG
        service.upload(EMAIL, file(JPEG, "image/png"));
        ArgumentCaptor<PutObjectRequest> put = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3).putObject(put.capture(), any(RequestBody.class));
        assertEquals("image/jpeg", put.getValue().contentType());
        assertTrue(put.getValue().key().endsWith(".jpg"));
    }

    @Test
    void accettaWebp() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);
        assertTrue(service.upload(EMAIL, file(WEBP, "image/webp")).endsWith(".webp"));
    }

    @Test
    void rifiutaUnSvgAncheSeDichiaratoComeImmagine() {
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>".getBytes();

        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, statusOf(() -> service.upload(EMAIL, file(svg, "image/png"))));
        verifyNoInteractions(s3, userRepository);
    }

    @Test
    void salvaLaFotoSenzaMetadati() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);

        service.upload(EMAIL, file(TestImages.jpegWithMetadata(false), "image/jpeg"));

        ArgumentCaptor<RequestBody> body = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3).putObject(any(PutObjectRequest.class), body.capture());
        String saved = TestImages.ascii(readAll(body.getValue()));
        assertFalse(saved.contains("GPS"));
        assertFalse(saved.contains("Mario"));
    }

    @Test
    void rifiutaUnFileDanneggiato() {
        byte[] broken = Arrays.copyOf(JPEG, JPEG.length / 2);

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.upload(EMAIL, file(broken, "image/jpeg"))));
        verifyNoInteractions(s3, userRepository);
    }

    private static byte[] readAll(RequestBody body) {
        try (var in = body.contentStreamProvider().newStream()) {
            return in.readAllBytes();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    void rifiutaUnFileTroppoGrande() {
        byte[] big = Arrays.copyOf(PNG, (int) AvatarService.MAX_BYTES + 1);

        assertEquals(HttpStatus.CONTENT_TOO_LARGE, statusOf(() -> service.upload(EMAIL, file(big, "image/png"))));
        verifyNoInteractions(s3, userRepository);
    }

    @Test
    void rifiutaUnFileVuoto() {
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.upload(EMAIL, file(new byte[0], "image/png"))));
        verifyNoInteractions(s3);
    }

    @Test
    void sostituendoLaFotoCancellaQuellaVecchia() {
        user.setAvatarUrl(BASE + "/avatars/7-vecchia.png");
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);

        service.upload(EMAIL, file(PNG, "image/png"));

        ArgumentCaptor<DeleteObjectRequest> del = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3).deleteObject(del.capture());
        assertEquals("media", del.getValue().bucket());
        assertEquals("avatars/7-vecchia.png", del.getValue().key());
    }

    @Test
    void unVecchioUrlEsternoNonVieneToccato() {
        user.setAvatarUrl("https://github.com/mario.png");
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);

        service.upload(EMAIL, file(PNG, "image/png"));

        verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void seLaCancellazioneDellaVecchiaFallisceLaNuovaRestaSalvata() {
        user.setAvatarUrl(BASE + "/avatars/7-vecchia.png");
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);
        doThrow(new RuntimeException("minio giù")).when(s3).deleteObject(any(DeleteObjectRequest.class));

        String url = service.upload(EMAIL, file(PNG, "image/png"));

        assertEquals(url, user.getAvatarUrl());
        verify(userRepository).save(user);
    }

    @Test
    void rimuoviTogliendoLaFotoCancellaAncheIlFile() {
        user.setAvatarUrl(BASE + "/avatars/7-attuale.webp");
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);

        service.remove(EMAIL);

        assertNull(user.getAvatarUrl());
        verify(userRepository).save(user);
        ArgumentCaptor<DeleteObjectRequest> del = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3).deleteObject(del.capture());
        assertEquals("avatars/7-attuale.webp", del.getValue().key());
    }

    @Test
    void rimuoviSenzaFotoNonFaNiente() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);

        service.remove(EMAIL);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(s3);
    }
}
