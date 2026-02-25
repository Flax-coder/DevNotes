package it.aulab.chronicles.services;

import java.util.List;
import it.aulab.chronicles.dtos.api.ArticleApiDto;

public interface AdminArticleService {
  List<ArticleApiDto> getAll();
  ArticleApiDto updateBasic(Long id, String title, Boolean isAccepted, Long categoryId);
  void delete(Long id);
}
