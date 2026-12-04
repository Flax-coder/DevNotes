package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.CommentApiDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.Comment;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.utils.SecurityUtils;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final ArticleRepository articleRepository;

    public CommentService(CommentRepository commentRepository,
                          ArticleRepository articleRepository) {
        this.commentRepository = commentRepository;
        this.articleRepository = articleRepository;
    }

    public CommentApiDto createComment(Long articleId, String body, User user) {

        // Si commentano solo articoli pubblicati.
        Article article = articleRepository.findById(articleId)
                .filter(Article::isPublished)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Comment comment = new Comment();
        comment.setBody(body.trim());
        comment.setUser(user);
        comment.setArticle(article);

        return toDto(commentRepository.save(comment));
    }

    public List<CommentApiDto> getCommentsByArticle(Long articleId, Principal principal) {

        // Stessa regola del dettaglio articolo: se non puoi vedere l'articolo,
        // non puoi vederne nemmeno i commenti.
        Article article = articleRepository.findById(articleId)
                .filter(a -> SecurityUtils.canViewArticle(a, principal))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        return commentRepository.findByArticleIdOrderByCreatedAtDescIdDesc(article.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    public void deleteComment(Long commentId, Principal principal) {

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // L'autore del commento può cancellarlo; moderatori e admin possono moderarlo.
        boolean allowed = SecurityUtils.isSameUser(comment.getUser(), principal)
                || SecurityUtils.hasAnyRole(principal, "ROLE_ADMIN", "ROLE_MODERATOR");

        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Non puoi cancellare questo commento");
        }

        commentRepository.delete(comment);
    }

    private CommentApiDto toDto(Comment c) {
        User author = c.getUser();
        return new CommentApiDto(
                c.getId(),
                c.getBody(),
                c.getCreatedAt(),
                author != null ? author.getUsername() : null,
                author != null ? author.getHandle() : null,
                author != null ? author.getAvatarUrl() : null
        );
    }
}
