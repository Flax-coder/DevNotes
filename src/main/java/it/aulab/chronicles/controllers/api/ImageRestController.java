package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import it.aulab.chronicles.dtos.api.ImageApiDto;
import it.aulab.chronicles.services.ImageService;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "http://localhost:4200")
public class ImageRestController {

  private final ImageService imageService;

  public ImageRestController(ImageService imageService) {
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
