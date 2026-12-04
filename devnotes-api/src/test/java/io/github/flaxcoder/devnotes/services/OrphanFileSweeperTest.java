package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.paginators.ListObjectsV2Iterable;

@ExtendWith(MockitoExtension.class)
class OrphanFileSweeperTest {

    private static final String BASE = "http://localhost:9000/media";
    private static final Instant NOW = Instant.parse("2026-12-04T03:30:00Z");
    private static final Instant OLD = NOW.minus(Duration.ofDays(3));
    private static final Instant RECENT = NOW.minus(Duration.ofHours(2));

    @Mock S3Client s3;
    @Mock ImageRepository imageRepository;
    @Mock UserRepository userRepository;

    private OrphanFileSweeper sweeper;

    @BeforeEach
    void setUp() {
        sweeper = new OrphanFileSweeper(s3, new StoredFiles(s3, "media", BASE), imageRepository, userRepository,
                Duration.ofHours(24), false, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /** Il bucket finto: per ogni cartella, i file con la loro data. */
    private void bucket(Map<String, List<S3Object>> byFolder) {
        when(s3.listObjectsV2Paginator(any(ListObjectsV2Request.class)))
                .thenAnswer(inv -> new ListObjectsV2Iterable(s3, inv.getArgument(0)));
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenAnswer(inv -> {
            ListObjectsV2Request req = inv.getArgument(0);
            return ListObjectsV2Response.builder()
                    .contents(byFolder.getOrDefault(req.prefix(), List.of()))
                    .isTruncated(false)
                    .build();
        });
    }

    private static S3Object obj(String key, Instant modified) {
        return S3Object.builder().key(key).lastModified(modified).build();
    }

    @Test
    void cancellaSoloIFileVecchiCheNessunoUsa() {
        bucket(Map.of(
                "articles/", List.of(
                        obj("articles/usata.png", OLD),
                        obj("articles/orfana.png", OLD),
                        obj("articles/appena-caricata.png", RECENT)),
                "avatars/", List.of(
                        obj("avatars/7-attuale.png", OLD),
                        obj("avatars/7-vecchia.png", OLD))));
        when(imageRepository.findAllPaths()).thenReturn(List.of(BASE + "/articles/usata.png"));
        when(userRepository.findAllAvatarUrls()).thenReturn(List.of(
                BASE + "/avatars/7-attuale.png", "https://github.com/esterno.png"));

        OrphanFileSweeper.Result r = sweeper.sweep(false);

        assertEquals(List.of("articles/orfana.png", "avatars/7-vecchia.png"), r.orphanKeys());
        assertEquals(2, r.deleted());
        ArgumentCaptor<DeleteObjectRequest> del = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3, org.mockito.Mockito.times(2)).deleteObject(del.capture());
        assertEquals(List.of("articles/orfana.png", "avatars/7-vecchia.png"),
                del.getAllValues().stream().map(DeleteObjectRequest::key).toList());
    }

    @Test
    void inProvaElencaMaNonCancella() {
        bucket(Map.of("articles/", List.of(obj("articles/orfana.png", OLD))));
        when(imageRepository.findAllPaths()).thenReturn(List.of());
        when(userRepository.findAllAvatarUrls()).thenReturn(List.of());

        OrphanFileSweeper.Result r = sweeper.sweep(true);

        assertEquals(List.of("articles/orfana.png"), r.orphanKeys());
        assertEquals(0, r.deleted());
        verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void bucketSenzaFileVecchiNonInterrogaIlDatabase() {
        bucket(Map.of("articles/", List.of(obj("articles/nuova.png", RECENT))));

        assertEquals(List.of(), sweeper.sweep(false).orphanKeys());
        verify(imageRepository, never()).findAllPaths();
    }

    @Test
    void seMinioNonRispondeIlJobNonEsplode() {
        when(s3.listObjectsV2Paginator(any(ListObjectsV2Request.class)))
                .thenThrow(new RuntimeException("minio giù"));

        sweeper.nightly();   // nessuna eccezione
    }
}
