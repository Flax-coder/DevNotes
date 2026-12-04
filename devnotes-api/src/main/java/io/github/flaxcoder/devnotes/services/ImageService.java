package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import io.github.flaxcoder.devnotes.dtos.api.ImageApiDto;

public interface ImageService {

    ImageApiDto uploadToArticle(Long articleId,
                                Principal principal,
                                MultipartFile file);

    /**
     * Controlla il file (formato dai primi byte, struttura integra), toglie i metadati
     * e lo salva nel bucket. Restituisce l'URL pubblico. Errori: 400, 413 o 415.
     */
    String store(MultipartFile file);

    List<ImageApiDto> listByArticle(Long articleId);

    void delete(Long imageId,
                Principal principal);

}
