package io.github.flaxcoder.devnotes.services;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;

/**
 * Cancellazione dei file caricati dagli utenti (immagini delle note e foto profilo) dal bucket.
 *
 * Regola: il file si cancella solo DOPO che il database ha confermato. Se la transazione viene
 * annullata il file resta, così una nota non si ritrova mai con un'immagine rotta. Se invece è
 * MinIO a dare errore l'operazione dell'utente è comunque riuscita: il file rimasto orfano lo
 * toglie {@link OrphanFileSweeper} la notte successiva.
 *
 * Si toccano solo gli URL che puntano al nostro bucket e alle nostre cartelle: un link esterno
 * (es. un vecchio avatar su GitHub) viene ignorato.
 */
@Service
public class StoredFiles {

    private static final Logger log = LoggerFactory.getLogger(StoredFiles.class);

    /** Cartelle del bucket che contengono file degli utenti. */
    public static final List<String> FOLDERS = List.of("articles/", "avatars/");

    private final S3Client s3;
    private final String bucket;
    private final String publicPrefix;

    public StoredFiles(S3Client s3,
                       @Value("${storage.s3.bucket}") String bucket,
                       @Value("${storage.s3.public-base-url}") String publicBaseUrl) {
        this.s3 = s3;
        this.bucket = bucket;
        this.publicPrefix = publicBaseUrl.endsWith("/") ? publicBaseUrl : publicBaseUrl + "/";
    }

    /** Chiave nel bucket di un URL pubblico, oppure null se l'URL non è un nostro file. */
    public String keyOf(String url) {
        if (url == null || !url.startsWith(publicPrefix)) return null;
        String key = url.substring(publicPrefix.length());
        if (key.contains("..") || FOLDERS.stream().noneMatch(key::startsWith)) return null;
        return key;
    }

    /**
     * Cancella i file a cui puntano gli URL: a transazione confermata se ce n'è una in corso,
     * altrimenti subito (va chiamato dopo aver già salvato la modifica nel database).
     */
    public void deleteAfterCommit(Collection<String> urls) {
        Set<String> keys = keysOf(urls);
        if (keys.isEmpty()) return;

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteKeys(keys);
                }
            });
        } else {
            deleteKeys(keys);
        }
    }

    public void deleteAfterCommit(String url) {
        deleteAfterCommit(Collections.singletonList(url));
    }

    /** Cancella le chiavi una per una: un errore su un file non blocca gli altri. Restituisce quante ne ha cancellate. */
    int deleteKeys(Collection<String> keys) {
        int deleted = 0;
        for (String key : keys) {
            if (key == null) continue;
            try {
                s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
                deleted++;
            } catch (RuntimeException e) {
                log.warn("Impossibile cancellare il file {}: {} (lo riproverà la pulizia notturna)", key, e.getMessage());
            }
        }
        return deleted;
    }

    String bucket() {
        return bucket;
    }

    /** Le chiavi di più URL, scartando quelli che non sono file nostri. */
    Set<String> keysOf(Collection<String> urls) {
        Set<String> keys = new LinkedHashSet<>();
        urls.stream().map(this::keyOf).filter(Objects::nonNull).forEach(keys::add);
        return keys;
    }
}
