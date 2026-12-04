package io.github.flaxcoder.devnotes.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * Pulizia notturna del bucket: cancella i file degli utenti che nessuna riga del database usa più
 * (immagini di note eliminate, foto profilo sostituite, account chiusi) quando la cancellazione
 * immediata non è riuscita, per esempio perché MinIO in quel momento non rispondeva.
 *
 * Un file viene toccato solo se ha almeno {@code storage.cleanup.min-age} (default 24 ore):
 * un'immagine appena caricata potrebbe non essere ancora salvata nel database.
 * Con {@code storage.cleanup.dry-run=true} elenca nel log cosa cancellerebbe, senza cancellare.
 */
@Service
public class OrphanFileSweeper {

    private static final Logger log = LoggerFactory.getLogger(OrphanFileSweeper.class);

    /** Esito di una pulizia: i file orfani trovati e quanti ne sono stati cancellati. */
    public record Result(List<String> orphanKeys, int deleted) {}

    private final S3Client s3;
    private final StoredFiles storedFiles;
    private final ImageRepository imageRepository;
    private final UserRepository userRepository;
    private final Duration minAge;
    private final boolean dryRun;
    private final Clock clock;

    public OrphanFileSweeper(S3Client s3,
                             StoredFiles storedFiles,
                             ImageRepository imageRepository,
                             UserRepository userRepository,
                             @Value("${storage.cleanup.min-age:PT24H}") Duration minAge,
                             @Value("${storage.cleanup.dry-run:false}") boolean dryRun,
                             Clock clock) {
        this.s3 = s3;
        this.storedFiles = storedFiles;
        this.imageRepository = imageRepository;
        this.userRepository = userRepository;
        this.minAge = minAge;
        this.dryRun = dryRun;
        this.clock = clock;
    }

    @Scheduled(cron = "${storage.cleanup.cron:0 30 3 * * *}")
    public void nightly() {
        try {
            sweep(dryRun);
        } catch (RuntimeException e) {
            log.warn("Pulizia dei file orfani non riuscita: {}", e.getMessage());
        }
    }

    public Result sweep(boolean dryRun) {
        Instant cutoff = clock.instant().minus(minAge);

        // Prima si legge il bucket e poi il database: un file caricato nel frattempo è comunque
        // troppo recente per essere toccato, e uno collegato nel frattempo risulta già usato.
        List<S3Object> candidates = new ArrayList<>();
        for (String folder : StoredFiles.FOLDERS) {
            s3.listObjectsV2Paginator(ListObjectsV2Request.builder()
                            .bucket(storedFiles.bucket())
                            .prefix(folder)
                            .build())
                    .contents()
                    .forEach(o -> {
                        if (o.lastModified() != null && o.lastModified().isBefore(cutoff)) candidates.add(o);
                    });
        }
        if (candidates.isEmpty()) return new Result(List.of(), 0);

        Set<String> inUse = new HashSet<>(storedFiles.keysOf(imageRepository.findAllPaths()));
        inUse.addAll(storedFiles.keysOf(userRepository.findAllAvatarUrls()));

        List<String> orphans = candidates.stream()
                .map(S3Object::key)
                .filter(k -> !inUse.contains(k))
                .toList();

        if (orphans.isEmpty()) return new Result(orphans, 0);

        if (dryRun) {
            log.info("Pulizia (prova): {} file orfani da cancellare: {}", orphans.size(), orphans);
            return new Result(orphans, 0);
        }
        int deleted = storedFiles.deleteKeys(orphans);
        log.info("Pulizia: cancellati {} file orfani su {}", deleted, orphans.size());
        return new Result(orphans, deleted);
    }
}
