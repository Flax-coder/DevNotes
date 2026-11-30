package it.aulab.chronicles.services;

import java.security.Principal;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import it.aulab.chronicles.dtos.api.ArticleApiDto;
import it.aulab.chronicles.dtos.api.ImageApiDto;
import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.models.Image;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.UserRepository;
import it.aulab.chronicles.utils.SecurityUtils;

@Service
public class ArticleService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private ImageService imageService;

    private ArticleApiDto toApiDto(Article a) {
        ArticleApiDto dto = new ArticleApiDto();

        dto.setId(a.getId());
        dto.setTitle(a.getTitle());
        dto.setSubtitle(a.getSubtitle());
        dto.setBody(a.getBody());
        dto.setPublishDate(a.getPublishDate());
        dto.setIsAccepted(a.getIsAccepted());

        dto.setAuthorName(a.getUser() != null ? a.getUser().getUsername() : null);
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
        return articleRepository.findByIsAcceptedTrue()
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
                .filter(a -> Boolean.TRUE.equals(a.getIsAccepted()))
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

        article.setUser(user);
        article.setIsAccepted(null);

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

        a.setIsAccepted(null);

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

    public List<ArticleApiDto> readPendingApi() {
        return articleRepository.findByIsAcceptedNull()
                .stream()
                .map(this::toApiDto)
                .toList();
    }

    @Transactional
    public void setIsAccepted(Boolean result, Long id) {
        Article article = articleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Article not found"));
        article.setIsAccepted(result);
        articleRepository.save(article);
    }
}
