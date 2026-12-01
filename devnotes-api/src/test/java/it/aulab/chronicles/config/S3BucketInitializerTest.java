package it.aulab.chronicles.config;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

@ExtendWith(MockitoExtension.class)
class S3BucketInitializerTest {

    @Mock S3Client s3;

    @Test
    @SuppressWarnings("unchecked")
    void creaIlBucketSeManca() throws Exception {
        when(s3.headBucket(any(Consumer.class))).thenThrow(NoSuchBucketException.builder().build());

        new S3BucketInitializer(s3, "chronicles").run(null);

        verify(s3).createBucket(any(Consumer.class));
        verify(s3).putBucketPolicy(any(Consumer.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void nonRicreaUnBucketEsistenteMaNeAggiornaLaPolicy() throws Exception {
        new S3BucketInitializer(s3, "chronicles").run(null);

        verify(s3, never()).createBucket(any(Consumer.class));
        verify(s3).putBucketPolicy(any(Consumer.class));
    }

    @Test
    void laPolicyConcedeSoloLaLetturaDegliOggetti() {
        String policy = S3BucketInitializer.publicReadPolicy("chronicles");

        assertTrue(policy.contains("\"s3:GetObject\""));
        assertTrue(policy.contains("arn:aws:s3:::chronicles/*"));
        assertTrue(!policy.contains("s3:ListBucket") && !policy.contains("s3:PutObject"),
                "niente elenco dei file né scrittura per gli anonimi");
    }
}
