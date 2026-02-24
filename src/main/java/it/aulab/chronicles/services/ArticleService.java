package it.aulab.chronicles.services;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import it.aulab.chronicles.dtos.ArticleDto;
import it.aulab.chronicles.dtos.api.ArticleApiDto;
import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.models.Category;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.CategoryRepository;
import it.aulab.chronicles.repositories.UserRepository;

@Service
public class ArticleService implements CrudService<ArticleDto, Article, Long> {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    private ImageService imageService;

    @Override
    public List<ArticleDto> readAll() {
        List<ArticleDto> dtos = new ArrayList<ArticleDto>();
        for (Article article : articleRepository.findAll()) {
            dtos.add(modelMapper.map(article, ArticleDto.class));
        }
        return dtos;
    }

    @Override
    public ArticleDto read(Long key) {
        Optional<Article> optArticle = articleRepository.findById(key);
        if (optArticle.isPresent()) {
            return modelMapper.map(optArticle.get(), ArticleDto.class);
        } else {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Author id=" + key + " not found"
            );
        }
    }

    @Override
    public ArticleDto create(Article article, Principal principal, MultipartFile file) {

        String url = "";

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated");
        }

        User user = userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        article.setUser(user);

        if (article.getCategory() == null || article.getCategory().getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category is required");
        }

        Category category = categoryRepository.findById(article.getCategory().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category not found"));

        article.setCategory(category);

        article.setIsAccepted(null);

        if (file != null && !file.isEmpty()) {
            try {
                CompletableFuture<String> futureUrl = imageService.saveImageOnCloud(file);
                url = futureUrl.get();
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Image upload failed", e);
            }
        }

        Article saved = articleRepository.save(article);

        if (file != null && !file.isEmpty()) {
            imageService.saveImageOnDB(url, saved);
        }

        return modelMapper.map(saved, ArticleDto.class);
    }

    @Override
    public ArticleDto update(Long key, Article updatedArticle, MultipartFile file) {
        String url = "";

        if (articleRepository.existsById(key)) {

            updatedArticle.setId(key);
            Article article = articleRepository.findById(key).get();
            updatedArticle.setUser(article.getUser());

            if (!file.isEmpty()) {
                try {
                    imageService.deleteImage(article.getImage().getPath());
                    try {
                        CompletableFuture<String> futureUrl = imageService.saveImageOnCloud(file);
                        url = futureUrl.get();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    imageService.saveImageOnDB(url, updatedArticle);
                    updatedArticle.setIsAccepted(null);

                    return modelMapper.map(articleRepository.save(updatedArticle), ArticleDto.class);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            } else if(article.getImage() == null) {
                updatedArticle.setIsAccepted(article.getIsAccepted());
            } else {
                updatedArticle.setImage(article.getImage());
                if (updatedArticle.equals(article) == false ) {
                    updatedArticle.setIsAccepted(null);
                } else {
                    updatedArticle.setIsAccepted(article.getIsAccepted());
                }
                
                return modelMapper.map(articleRepository.save(updatedArticle), ArticleDto.class);
            }
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        return null;
    }

    @Override
    public void delete(Long key) {
        if (articleRepository.existsById(key)) {
            
            Article article = articleRepository.findById(key).get();

            try {
                String path = article.getImage().getPath();
                article.getImage().setArticle(null);
                imageService.deleteImage(path);
            } catch (Exception e) {
                e.printStackTrace();
            }

            articleRepository.deleteById(key);

        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
    
    public List<ArticleDto> searchByCategory(Category category) {
        List<ArticleDto> dtos = new ArrayList<ArticleDto>();
        for (Article article : articleRepository.findByCategory(category)) {
            dtos.add(modelMapper.map(article, ArticleDto.class));
        }
        return dtos;
    }

    public List<ArticleDto> searchByAuthor(User user) {
        List<ArticleDto> dtos = new ArrayList<ArticleDto>();
        for (Article article : articleRepository.findByUser(user)) {
            dtos.add(modelMapper.map(article, ArticleDto.class));
        }
        return dtos;
    }

    @Transactional
    public void setIsAccepted(Boolean result, Long id) {
        Article article = articleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Article not found"));
        article.setIsAccepted(result);
        articleRepository.save(article);
    }
    
    public List<ArticleDto> search(String keyword) {
        List<ArticleDto> dtos = new ArrayList<ArticleDto>();
        for (Article article : articleRepository.search(keyword)) {
            dtos.add(modelMapper.map(article, ArticleDto.class));
        }
        return dtos;
    }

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
        dto.setImageUrl(a.getImage() != null ? a.getImage().getPath() : null);

        return dto;
    }

    public List<ArticleApiDto> readAllApi() {
        return articleRepository.findByIsAcceptedTrue()
            .stream()
            .map(this::toApiDto)
            .toList();
    }

    public ArticleApiDto readApi(Long id) {
        Article a = articleRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Article not found"));
        return toApiDto(a);
    }

        public List<ArticleApiDto> readPendingApi() {
        return articleRepository.findByIsAcceptedNull()
                .stream()
                .map(this::toApiDto)
                .toList();
    }

    public List<ArticleApiDto> readMineApi(Principal principal) {

    if (principal == null) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated");
    }

    String identity = principal.getName();

    User user = userRepository.findByEmail(identity);
    if (user == null) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
    }

    return articleRepository.findByUser(user)
            .stream()
            .map(this::toApiDto)
            .toList();
    }

    public ArticleApiDto readMineOneApi(Long id, Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated");
        }

        String identity = principal.getName();

        User user = userRepository.findByEmail(identity);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }

        Article a = articleRepository.findByIdAndUser(id, user)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Article not found"));

        return toApiDto(a);
    }

    public ArticleApiDto updateMine(Long id, Article incoming, Principal principal, MultipartFile file) {

        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated");
        }

        String identity = principal.getName();

        User user = userRepository.findByEmail(identity);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }

        Article a = articleRepository.findByIdAndUser(id, user)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Article not found"));

        a.setTitle(incoming.getTitle());
        a.setBody(incoming.getBody());

        if (incoming.getCategory() != null && incoming.getCategory().getId() != null) {
            var cat = categoryRepository.findById(incoming.getCategory().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid category"));
            a.setCategory(cat);
        }

        // TODO: gestione file come in create(...) se vuoi supportare immagine

        Article saved = articleRepository.save(a);
        return toApiDto(saved);
    }
}
