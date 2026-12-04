package io.github.flaxcoder.devnotes.services;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ImageApiDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.Image;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.utils.SecurityUtils;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import jakarta.transaction.Transactional;

@Service
public class MinioImageServiceImpl implements ImageService {

  private static final Logger log = LoggerFactory.getLogger(MinioImageServiceImpl.class);

  private final ImageRepository imageRepository;
  private final ArticleRepository articleRepository;
  private final S3Client s3;
  private final StoredFiles storedFiles;

  @Value("${storage.s3.bucket}")
  private String bucket;

  @Value("${storage.s3.public-base-url}")
  private String publicBaseUrl;

  /** Come il limite multipart di Spring (10 MB), ma con un messaggio chiaro. */
  public static final long MAX_BYTES = 10L * 1024 * 1024;

  public MinioImageServiceImpl(ImageRepository imageRepository,
                               ArticleRepository articleRepository,
                               S3Client s3,
                               StoredFiles storedFiles) {
    this.imageRepository = imageRepository;
    this.articleRepository = articleRepository;
    this.s3 = s3;
    this.storedFiles = storedFiles;
  }

  public void saveImageOnDB(String url, Article article) {
    imageRepository.save(Image.builder().path(url).article(article).build());
  }

  @Override
  public String store(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nessun file ricevuto");
    }
    if (file.getSize() > MAX_BYTES) {
      throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "L'immagine supera i 10 MB");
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
      bytes = ImageFiles.stripMetadata(bytes, format);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'immagine sembra danneggiata");
    }

    String key = "articles/" + UUID.randomUUID() + "." + format.extension;
    try {
      s3.putObject(PutObjectRequest.builder()
              .bucket(bucket)
              .key(key)
              .contentType(format.contentType)
              .build(),
          RequestBody.fromBytes(bytes));
    } catch (RuntimeException e) {
      log.error("Upload su MinIO fallito (bucket {}, key {})", bucket, key, e);
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Archivio immagini non raggiungibile, riprova");
    }
    return publicBaseUrl + "/" + key;
  }

  @Override
  public ImageApiDto uploadToArticle(Long articleId, Principal principal, MultipartFile file) {
      Article article = articleRepository.findById(articleId)
          .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

      requireCanEditImages(article, principal);
      if (imageRepository.findByArticleId(articleId).size() >= ContentLimits.MAX_IMAGES_PER_NOTE) {
          throw new ResponseStatusException(HttpStatus.CONFLICT,
                  "Una nota può avere al massimo " + ContentLimits.MAX_IMAGES_PER_NOTE + " immagini");
      }

      String url = store(file);
      saveImageOnDB(url, article);

      return ImageApiDto.builder().path(url).build();
  }

  @Override
  public List<ImageApiDto> listByArticle(Long articleId) {

      return imageRepository.findByArticleId(articleId)
              .stream()
              .map(img -> ImageApiDto.builder()
                      .id(img.getId())
                      .path(img.getPath())
                      .build())
              .toList();
  }

  @Transactional
  @Override
  public void delete(Long imageId, Principal principal) {

      Image img = imageRepository.findById(imageId)
              .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Immagine non trovata"));

      requireCanEditImages(img.getArticle(), principal);

      String path = img.getPath();

      Article a = img.getArticle();
      if (a != null) {
          if (a.getImages() != null) {
              a.getImages().remove(img);
          }
          img.setArticle(null);
      }
      imageRepository.delete(img);

      // il file sparisce solo se la cancellazione della riga va a buon fine
      storedFiles.deleteAfterCommit(path);
  }

  /** Solo l'autore dell'articolo o un ADMIN possono aggiungere/rimuovere immagini. */
  private void requireCanEditImages(Article article, Principal principal) {
      if (!SecurityUtils.canEditArticleImages(article, principal)) {
          throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                  "Non puoi modificare le immagini di questo articolo");
      }
  }
}
