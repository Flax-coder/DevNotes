package it.aulab.chronicles.services;

import java.security.Principal;
import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import it.aulab.chronicles.dtos.api.ImageApiDto;

public interface ImageService {

    ImageApiDto uploadToArticle(Long articleId,
                                Principal principal,
                                MultipartFile file);

    List<ImageApiDto> listByArticle(Long articleId);

    void delete(Long imageId,
                Principal principal);

}
