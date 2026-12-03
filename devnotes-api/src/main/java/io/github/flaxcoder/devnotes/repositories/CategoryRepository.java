package io.github.flaxcoder.devnotes.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.ListCrudRepository;

import io.github.flaxcoder.devnotes.models.Category;

public interface CategoryRepository extends ListCrudRepository<Category, Long> {
    interface CategoryWithCount {
    Long getId();
    String getName();
    Long getNumberOfArticles();
  }

  @Query("""
    select c.id as id,
           c.name as name,
           count(a.id) as numberOfArticles
    from Category c
    left join c.articles a
    group by c.id, c.name
    order by c.id asc
  """)
  List<CategoryWithCount> findAllWithArticleCount();
}
