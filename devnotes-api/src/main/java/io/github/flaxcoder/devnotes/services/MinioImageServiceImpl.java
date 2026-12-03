package io.github.flaxcoder.devnotes.services;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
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
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import jakarta.transaction.Transactional;

@Service
public class MinioImageServiceImpl implements ImageService {

  private static final Logger log = LoggerFactory.getLogger(MinioImageServiceImpl.class);

  private final ImageRepository imageRepository;
  private final ArticleRepository articleRepository;
  private final S3Client s3;

  @Value("${storage.s3.bucket}")
  private String bucket;

  @Value("${storage.s3.public-base-url}")
  private String publicBaseUrl;

  private static final Set<String> ALLOWED = Set.of("image/jpeg", "image/png", "image/webp");

  public MinioImageServiceImpl(ImageRepository imageRepository,
                               ArticleRepository articleRepository,
                               S3Client s3) {
    this.imageRepository = imageRepository;
    this.articleRepository = articleRepository;
    this.s3 = s3;
  }

  public void saveImageOnDB(String url, Article article) {
    imageRepository.save(Image.builder().path(url).article(article).build());
  }

  @Async
  public CompletableFuture<String> saveImageOnCloud(MultipartFile file) throws Exception {
    if (file == null || file.isEmpty()) {
      throw new IllegalArgumentException("File is empty");
    }

    String contentType = file.getContentType();
    if (contentType == null || !ALLOWED.contains(contentType)) {
      throw new IllegalArgumentException("Formato non supportato: " + contentType);
    }

    String ext = switch (contentType) {
      case "image/jpeg" -> "jpg";
      case "image/png" -> "png";
      case "image/webp" -> "webp";
      default -> "bin";
    };

    String key = "articles/" + UUID.randomUUID() + "." + ext;

    try {
      PutObjectRequest req = PutObjectRequest.builder()
          .bucket(bucket)
          .key(key)
          .contentType(contentType)
          .build();

      s3.putObject(req, RequestBody.fromBytes(file.getBytes()));

      String url = publicBaseUrl + "/" + key;
      return CompletableFuture.completedFuture(url);

    } catch (Exception e) {
      log.error("Upload su MinIO fallito (bucket {}, key {})", bucket, key, e);
      return CompletableFuture.failedFuture(e);
    }
  }

  @Async
  @Transactional
  public void deleteImage(String imagePath) throws IOException {
    if (imagePath == null || imagePath.isBlank()) return;

    imageRepository.deleteByPath(imagePath);

    String prefix = publicBaseUrl.endsWith("/") ? publicBaseUrl : publicBaseUrl + "/";
    String key = imagePath.startsWith(prefix) ? imagePath.substring(prefix.length()) : imagePath;

    DeleteObjectRequest del = DeleteObjectRequest.builder()
        .bucket(bucket)
        .key(key)
        .build();

    s3.deleteObject(del);
  }

  @Override
  public ImageApiDto uploadToArticle(Long articleId, Principal principal, MultipartFile file) {
      Article article = articleRepository.findById(articleId)
          .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

      requireCanEditImages(article, principal);

      String url;
      try {
          url = saveImageOnCloud(file).join();
      } catch (Exception e) {
          throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload fallito");
      }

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

      try {
          deleteImage(path);
      } catch (Exception e) {
      }
  }

  /** Solo l'autore dell'articolo o un ADMIN possono aggiungere/rimuovere immagini. */
  private void requireCanEditImages(Article article, Principal principal) {
      if (!SecurityUtils.canEditArticleImages(article, principal)) {
          throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                  "Non puoi modificare le immagini di questo articolo");
      }
  }
}
