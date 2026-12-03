package io.github.flaxcoder.devnotes.services;

import java.io.IOException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Foto profilo: caricamento, sostituzione e rimozione.
 *
 * Il formato si decide dai primi byte del file e non dal Content-Type dichiarato dal client,
 * che è facile da falsificare. Sono ammessi solo JPEG, PNG e WebP (niente SVG, che può contenere script).
 * I file stanno nel bucket sotto {@code avatars/}; quando la foto cambia, la vecchia viene cancellata.
 */
@Service
public class AvatarService {

    private static final Logger log = LoggerFactory.getLogger(AvatarService.class);

    public static final long MAX_BYTES = 2L * 1024 * 1024;
    private static final String FOLDER = "avatars/";

    private final UserRepository userRepository;
    private final S3Client s3;
    private final String bucket;
    private final String publicPrefix;

    public AvatarService(UserRepository userRepository,
                         S3Client s3,
                         @Value("${storage.s3.bucket}") String bucket,
                         @Value("${storage.s3.public-base-url}") String publicBaseUrl) {
        this.userRepository = userRepository;
        this.s3 = s3;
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

        ImageFormat format = ImageFormat.detect(bytes);
        if (format == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Formato non supportato: usa JPEG, PNG o WebP");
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

        deleteStoredFile(previous);
        return user.getAvatarUrl();
    }

    /** Toglie la foto profilo (l'interfaccia torna a mostrare l'iniziale). */
    public void remove(String email) {
        User user = findUser(email);
        String previous = user.getAvatarUrl();
        if (previous == null) return;

        user.setAvatarUrl(null);
        userRepository.save(user);
        deleteStoredFile(previous);
    }

    /**
     * Cancella il file solo se è un avatar caricato qui: un vecchio URL esterno
     * (o un'immagine di un articolo) non va toccato. Un errore di MinIO non deve far fallire
     * l'operazione dell'utente, che è già salvata: al massimo resta un file orfano.
     */
    private void deleteStoredFile(String url) {
        if (url == null || !url.startsWith(publicPrefix + FOLDER)) return;

        String key = url.substring(publicPrefix.length());
        try {
            s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (RuntimeException e) {
            log.warn("Impossibile cancellare il vecchio avatar {}: {}", key, e.getMessage());
        }
    }

    private User findUser(String email) {
        User user = userRepository.findByEmail(email);
        if (user == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Utente non trovato");
        return user;
    }

    /** Formati ammessi, riconosciuti dalla "firma" all'inizio del file. */
    enum ImageFormat {
        JPEG("image/jpeg", "jpg"),
        PNG("image/png", "png"),
        WEBP("image/webp", "webp");

        final String contentType;
        final String extension;

        ImageFormat(String contentType, String extension) {
            this.contentType = contentType;
            this.extension = extension;
        }

        static ImageFormat detect(byte[] b) {
            if (startsWith(b, 0, 0xFF, 0xD8, 0xFF)) return JPEG;
            if (startsWith(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return PNG;
            if (startsWith(b, 0, 'R', 'I', 'F', 'F') && startsWith(b, 8, 'W', 'E', 'B', 'P')) return WEBP;
            return null;
        }

        private static boolean startsWith(byte[] b, int offset, int... signature) {
            if (b.length < offset + signature.length) return false;
            for (int i = 0; i < signature.length; i++) {
                if ((b[offset + i] & 0xFF) != signature[i]) return false;
            }
            return true;
        }
    }
}
