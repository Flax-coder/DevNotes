package io.github.flaxcoder.devnotes.services;

import java.io.IOException;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Foto profilo: caricamento, sostituzione e rimozione.
 *
 * Formato e metadati: vedi {@link ImageFiles}.
 * I file stanno nel bucket sotto {@code avatars/}; quando la foto cambia, la vecchia viene cancellata.
 */
@Service
public class AvatarService {

    public static final long MAX_BYTES = 2L * 1024 * 1024;
    private static final String FOLDER = "avatars/";

    private final UserRepository userRepository;
    private final S3Client s3;
    private final StoredFiles storedFiles;
    private final String bucket;
    private final String publicPrefix;

    public AvatarService(UserRepository userRepository,
                         S3Client s3,
                         StoredFiles storedFiles,
                         @Value("${storage.s3.bucket}") String bucket,
                         @Value("${storage.s3.public-base-url}") String publicBaseUrl) {
        this.userRepository = userRepository;
        this.s3 = s3;
        this.storedFiles = storedFiles;
        this.bucket = bucket;
        this.publicPrefix = publicBaseUrl.endsWith("/") ? publicBaseUrl : publicBaseUrl + "/";
    }

    /** Salva la nuova foto, la collega all'utente e cancella quella precedente. Restituisce l'URL pubblico. */
    public String upload(String email, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nessun file ricevuto");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "La foto supera i 2 MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File non leggibile");
        }

        ImageFiles.Format format = ImageFiles.detect(bytes);
        if (format == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Formato non supportato: usa JPEG, PNG o WebP");
        }
        try {
            bytes = ImageFiles.stripMetadata(bytes, format);   // il ritaglio nel browser li toglie già, qui per sicurezza
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'immagine sembra danneggiata");
        }

        User user = findUser(email);
        String key = FOLDER + user.getId() + "-" + UUID.randomUUID() + "." + format.extension;

        s3.putObject(PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(format.contentType)
                        .cacheControl("public, max-age=31536000, immutable")
                        .build(),
                RequestBody.fromBytes(bytes));

        String previous = user.getAvatarUrl();
        user.setAvatarUrl(publicPrefix + key);
        userRepository.save(user);

        storedFiles.deleteAfterCommit(previous);
        return user.getAvatarUrl();
    }

    /** Toglie la foto profilo (l'interfaccia torna a mostrare l'iniziale). */
    public void remove(String email) {
        User user = findUser(email);
        String previous = user.getAvatarUrl();
        if (previous == null) return;

        user.setAvatarUrl(null);
        userRepository.save(user);
        storedFiles.deleteAfterCommit(previous);
    }


    private User findUser(String email) {
        User user = userRepository.findByEmail(email);
        if (user == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Utente non trovato");
        return user;
    }

}
