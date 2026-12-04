package io.github.flaxcoder.devnotes.controllers.api;

import io.github.flaxcoder.devnotes.services.ContentLimits;
import java.security.Principal;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.github.flaxcoder.devnotes.dtos.api.ImageApiDto;
import io.github.flaxcoder.devnotes.services.ImageService;

@RestController
@RequestMapping("/api")
public class ImageRestController {

  private final ContentLimits contentLimits;
  private final ImageService imageService;

  public ImageRestController(ImageService imageService, ContentLimits contentLimits) {
    this.contentLimits = contentLimits;
    this.imageService = imageService;
  }

  @PostMapping(
    value = "/articles/{articleId}/images",
    consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
    produces = MediaType.APPLICATION_JSON_VALUE
  )
  public ImageApiDto upload(
      @PathVariable Long articleId,
      Principal principal,
      @RequestParam("file") MultipartFile file
  ) {
    contentLimits.check(principal, ContentLimits.Action.IMAGE);
    return imageService.uploadToArticle(articleId, principal, file);
  }

  @GetMapping("/articles/{articleId}/images")
  public List<ImageApiDto> list(@PathVariable Long articleId) {
    return imageService.listByArticle(articleId);
  }

  @DeleteMapping("/images/{imageId}")
  public void delete(@PathVariable Long imageId, Principal principal) {
    imageService.delete(imageId, principal);
  }
}
