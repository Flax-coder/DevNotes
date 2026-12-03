package io.github.flaxcoder.devnotes.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

/**
 * All'avvio si assicura che il bucket delle immagini esista e sia leggibile pubblicamente
 * (le immagini degli articoli sono pubbliche). Così un ambiente nuovo (Docker Compose,
 * Kubernetes) funziona al primo avvio, senza passaggi manuali né container di inizializzazione.
 *
 * Se lo storage non è raggiungibile riprova qualche volta e poi lascia partire comunque l'app:
 * solo le funzioni sulle immagini non funzioneranno finché lo storage non torna disponibile.
 * Disattivabile con storage.s3.auto-create-bucket=false (es. bucket gestito da altri).
 */
@Component
@ConditionalOnProperty(name = "storage.s3.auto-create-bucket", havingValue = "true", matchIfMissing = true)
public class S3BucketInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(S3BucketInitializer.class);

    private static final int MAX_ATTEMPTS = 10;
    private static final long WAIT_MILLIS = 3_000;

    private final S3Client s3;
    private final String bucket;

    public S3BucketInitializer(S3Client s3, @Value("${storage.s3.bucket}") String bucket) {
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Override
    public void run(ApplicationArguments args) throws InterruptedException {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                ensureBucket();
                return;
            } catch (RuntimeException e) {
                log.warn("Storage S3 non pronto (tentativo {}/{}): {}", attempt, MAX_ATTEMPTS, e.getMessage());
                Thread.sleep(WAIT_MILLIS);
            }
        }
        log.error("Bucket '{}' non verificato: upload e visualizzazione delle immagini potrebbero non funzionare", bucket);
    }

    private void ensureBucket() {
        try {
            s3.headBucket(b -> b.bucket(bucket));
        } catch (NoSuchBucketException e) {
            s3.createBucket(b -> b.bucket(bucket));
            log.info("Creato il bucket '{}'", bucket);
        }
        // Lettura pubblica degli oggetti (non dell'elenco): stessa regola di "mc anonymous set download".
        s3.putBucketPolicy(b -> b.bucket(bucket).policy(publicReadPolicy(bucket)));
        log.info("Bucket '{}' pronto (lettura pubblica)", bucket);
    }

    static String publicReadPolicy(String bucket) {
        return """
            {
              "Version": "2012-10-17",
              "Statement": [{
                "Effect": "Allow",
                "Principal": {"AWS": ["*"]},
                "Action": ["s3:GetObject"],
                "Resource": ["arn:aws:s3:::%s/*"]
              }]
            }
            """.formatted(bucket);
    }
}
