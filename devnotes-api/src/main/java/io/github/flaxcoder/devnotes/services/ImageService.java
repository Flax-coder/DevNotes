package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import io.github.flaxcoder.devnotes.dtos.api.ImageApiDto;

public interface ImageService {

    ImageApiDto uploadToArticle(Long articleId,
                                Principal principal,
                                MultipartFile file);

    List<ImageApiDto> listByArticle(Long articleId);

    void delete(Long imageId,
                Principal principal);

}
