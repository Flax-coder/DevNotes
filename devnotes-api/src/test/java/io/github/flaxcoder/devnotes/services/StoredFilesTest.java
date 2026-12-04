package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;

@ExtendWith(MockitoExtension.class)
class StoredFilesTest {

    private static final String BASE = "http://localhost:9000/media";

    @Mock S3Client s3;
    private StoredFiles files;

    @BeforeEach
    void setUp() {
        files = new StoredFiles(s3, "media", BASE);
    }

    @AfterEach
    void cleanUp() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void riconosceSoloIFileDelleNostreCartelle() {
        assertEquals("articles/a.png", files.keyOf(BASE + "/articles/a.png"));
        assertEquals("avatars/7-x.webp", files.keyOf(BASE + "/avatars/7-x.webp"));

        assertNull(files.keyOf("https://github.com/mario.png"));          // link esterno
        assertNull(files.keyOf(BASE + "/altro/file.png"));                // cartella non nostra
        assertNull(files.keyOf(BASE + "/articles/../segreto.txt"));       // niente risalite
        assertNull(files.keyOf(null));
    }

    @Test
    void senzaTransazioneCancellaSubito() {
        files.deleteAfterCommit(List.of(BASE + "/articles/a.png", "https://esterno.it/b.png", BASE + "/avatars/c.png"));

        ArgumentCaptor<DeleteObjectRequest> del = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3, times(2)).deleteObject(del.capture());
        assertEquals(List.of("articles/a.png", "avatars/c.png"),
                del.getAllValues().stream().map(DeleteObjectRequest::key).toList());
        assertEquals("media", del.getValue().bucket());
    }

    @Test
    void conTransazioneAspettaIlCommit() {
        TransactionSynchronizationManager.initSynchronization();

        files.deleteAfterCommit(BASE + "/articles/a.png");
        verifyNoInteractions(s3);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(s3).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void seLaTransazioneVieneAnnullataIFileRestano() {
        TransactionSynchronizationManager.initSynchronization();

        files.deleteAfterCommit(BASE + "/articles/a.png");
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void unErroreDiMinioNonBloccaGliAltriFileNeFallisce() {
        doThrow(new RuntimeException("minio giù"))
                .doReturn(null)
                .when(s3).deleteObject(any(DeleteObjectRequest.class));

        int deleted = files.deleteKeys(List.of("articles/a.png", "articles/b.png"));

        assertEquals(1, deleted);
        verify(s3, times(2)).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void nienteDaCancellareNessunaChiamata() {
        files.deleteAfterCommit(List.of("https://esterno.it/b.png"));
        files.deleteAfterCommit((String) null);
        verifyNoInteractions(s3);
    }
}
