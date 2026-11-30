package it.aulab.chronicles.services;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import it.aulab.chronicles.dtos.api.ArticleApiDto;
import it.aulab.chronicles.dtos.api.ImageApiDto;
import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.models.ArticleStatus;
import it.aulab.chronicles.models.Image;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.UserRepository;
import it.aulab.chronicles.utils.SecurityUtils;

@Service
public class ArticleService {

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final ImageService imageService;

    public ArticleService(UserRepository userRepository,
                          ArticleRepository articleRepository,
                          ImageService imageService) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.imageService = imageService;
    }

    private ArticleApiDto toApiDto(Article a) {
        ArticleApiDto dto = new ArticleApiDto();

        dto.setId(a.getId());
        dto.setTitle(a.getTitle());
        dto.setSubtitle(a.getSubtitle());
        dto.setBody(a.getBody());
        dto.setPublishDate(a.getPublishDate());
        dto.setStatus(a.getStatus() != null ? a.getStatus().name() : null);

        dto.setAuthorName(a.getUser() != null ? a.getUser().getUsername() : null);
        dto.setAuthorHandle(a.getUser() != null ? a.getUser().getHandle() : null);
        dto.setCategoryName(a.getCategory() != null ? a.getCategory().getName() : null);
        dto.setImages(
            a.getImages() == null ? List.of()
            : a.getImages().stream()
                .map(img -> ImageApiDto.builder()
                    .id(img.getId())
                    .path(img.getPath())
                    .build())
                .toList()
        );

        return dto;
    }

    public List<ArticleApiDto> readAllApi() {
        return articleRepository.findByStatusOrderByCreatedAtDescIdDesc(ArticleStatus.PUBLISHED)
                .stream()
                .map(this::toApiDto)
                .toList();
    }

    public ArticleApiDto readApi(Long id, Principal principal) {

        Article a = articleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Articolo in attesa o rifiutato e utente non autorizzato: 404,
        // così non riveliamo nemmeno che l'articolo esiste.
        if (!SecurityUtils.canViewArticle(a, principal)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return toApiDto(a);
    }

    public List<ArticleApiDto> searchApi(String keyword) {

        String q = keyword == null ? "" : keyword.trim();

        if (q.isEmpty())
            return readAllApi();

        return articleRepository.search(q)
                .stream()
                .filter(Article::isPublished)
                .map(this::toApiDto)
                .toList();
    }

    public List<ArticleApiDto> readMineApi(Principal principal) {

        User user = getUser(principal);

        return articleRepository.findByUser(user)
                .stream()
                .map(this::toApiDto)
                .toList();
    }

    public ArticleApiDto readMineOneApi(Long id, Principal principal) {

        User user = getUser(principal);

        Article a = articleRepository.findByIdAndUser(id, user)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND));

        return toApiDto(a);
    }

    public ArticleApiDto create(Article article, Principal principal, MultipartFile[] file) {
        User user = getUser(principal);

        // Dal form arrivano solo i campi dell'articolo: id, stato e date li decide il server.
        // (Senza azzerare l'id, inviando l'id di un articolo altrui save() lo sovrascriverebbe.)
        article.setId(null);
        article.setUser(user);
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setPublishDate(null);
        article.setCreatedAt(null);

        Article saved = articleRepository.save(article);

        if (file != null && file.length > 0) {
            for (MultipartFile f : file) {
                if (f == null || f.isEmpty()) continue;

                String url;
                try {
                    url = ((MinioImageServiceImpl) imageService).saveImageOnCloud(f).join();
                } catch (Exception e) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload MinIO fallito", e);
                }

                Image img = new Image();
                img.setPath(url);

                saved.addImage(img);
            }

            saved = articleRepository.save(saved);
        }
        
        return toApiDto(saved);
    }

    public ArticleApiDto updateMine(Long id,
                                    Article incoming,
                                    Principal principal,
                                    MultipartFile file) {

        User user = getUser(principal);

        Article a = articleRepository.findByIdAndUser(id, user)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND));

        a.setTitle(incoming.getTitle());
        a.setSubtitle(incoming.getSubtitle());
        a.setBody(incoming.getBody());
        a.setCategory(incoming.getCategory());
        // Nessuna nuova revisione: con la moderazione a posteriori lo stato non cambia.

        Article saved = articleRepository.save(a);

        return toApiDto(saved);
    }

    public void deleteMine(Long id, Principal principal) {

        User user = getUser(principal);

        // Solo l'autore può cancellare il proprio articolo da qui;
        // l'admin usa DELETE /api/admin/articles/{id}.
        Article a = articleRepository.findByIdAndUser(id, user)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND));

        articleRepository.delete(a);
    }


    private User getUser(Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        User user = userRepository.findByEmail(principal.getName());

        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        return user;
    }

    /** Profilo pubblico: articoli pubblicati di un autore, dal più recente. */
    public List<ArticleApiDto> readPublishedByAuthor(Long userId) {
        return articleRepository
                .findByUserIdAndStatusOrderByCreatedAtDescIdDesc(userId, ArticleStatus.PUBLISHED)
                .stream()
                .map(this::toApiDto)
                .toList();
    }

    /** Moderazione: articoli in un certo stato, dal più recente. */
    public List<ArticleApiDto> readByStatusApi(ArticleStatus status) {
        return articleRepository.findByStatusOrderByCreatedAtDescIdDesc(status)
                .stream()
                .map(this::toApiDto)
                .toList();
    }

    /** Moderazione: nasconde (HIDDEN) o ripristina (PUBLISHED) un articolo. */
    @Transactional
    public ArticleApiDto setStatus(Long id, ArticleStatus status) {
        Article article = articleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Articolo non trovato"));
        article.setStatus(status);
        return toApiDto(articleRepository.save(article));
    }

    public List<ArticleApiDto> getFeed(User currentUser) {
        List<Article> articles = articleRepository.findAllForFeed();

        List<ArticleApiDto> out = new ArrayList<>();

        for (Article article : articles) {
            ArticleApiDto dto = new ArticleApiDto();

            dto.setId(article.getId());
            dto.setTitle(article.getTitle());
            dto.setSubtitle(article.getSubtitle());
            dto.setBody(article.getBody());
            dto.setPublishDate(article.getPublishDate());
            dto.setStatus(article.getStatus().name());

            dto.setAuthorName(
                article.getUser() != null ? article.getUser().getUsername() : "Utente"
            );
            dto.setAuthorHandle(article.getUser() != null ? article.getUser().getHandle() : null);

            dto.setCategoryName(
                article.getCategory() != null ? article.getCategory().getName() : null
            );

            dto.setLikesCount(article.getLikes() != null ? article.getLikes().size() : 0);
            dto.setCommentsCount(article.getComments() != null ? article.getComments().size() : 0);

            boolean liked = article.getLikes() != null && article.getLikes().stream()
                .anyMatch(like ->
                    like.getUser() != null &&
                    like.getUser().getId().equals(currentUser.getId())
                );

            dto.setLikedByCurrentUser(liked);

            out.add(dto);
        }

        return out;
    }
}
