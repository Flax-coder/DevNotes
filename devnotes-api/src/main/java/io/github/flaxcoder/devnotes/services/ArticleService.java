package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.dtos.api.ImageApiDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Image;
import io.github.flaxcoder.devnotes.models.NoteType;
import io.github.flaxcoder.devnotes.models.ReactionType;
import io.github.flaxcoder.devnotes.models.Tag;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.utils.SecurityUtils;
import io.github.flaxcoder.devnotes.utils.Tags;

@Service
public class ArticleService {

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final ImageService imageService;
    private final ArticleReactionRepository reactionRepository;
    private final CommentRepository commentRepository;
    private final TagService tagService;
    private final ImageRepository imageRepository;
    private final StoredFiles storedFiles;

    public ArticleService(UserRepository userRepository,
                          ArticleRepository articleRepository,
                          ImageService imageService,
                          ArticleReactionRepository reactionRepository,
                          CommentRepository commentRepository,
                          TagService tagService,
                          ImageRepository imageRepository,
                          StoredFiles storedFiles) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.imageService = imageService;
        this.reactionRepository = reactionRepository;
        this.commentRepository = commentRepository;
        this.tagService = tagService;
        this.imageRepository = imageRepository;
        this.storedFiles = storedFiles;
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
        dto.setAuthorAvatarUrl(a.getUser() != null ? a.getUser().getAvatarUrl() : null);
        dto.setNoteType(a.getNoteType());
        dto.setTags(a.getTags() == null ? List.of()
                : a.getTags().stream().map(Tag::getName).sorted().toList());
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

        return withCounts(articleRepository.findByUser(user));
    }

    public ArticleApiDto readMineOneApi(Long id, Principal principal) {

        User user = getUser(principal);

        Article a = articleRepository.findByIdAndUser(id, user)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND));

        return toApiDto(a);
    }

    /** tagNames: tag separati da virgola (es. "java, Spring Boot"), facoltativi. */
    @Transactional
    public ArticleApiDto create(Article article, Principal principal, MultipartFile[] file, String tagNames) {
        User user = getUser(principal);

        // Dal form arrivano solo i campi dell'articolo: id, stato e date li decide il server.
        // (Senza azzerare l'id, inviando l'id di un articolo altrui save() lo sovrascriverebbe.)
        article.setId(null);
        article.setUser(user);
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setPublishDate(null);
        article.setCreatedAt(null);
        // I tag li decide solo tagNames (ignorati eventuali "tags" legati dal form).
        article.setTags(tagService.resolve(tagNames));

        Article saved = articleRepository.save(article);

        if (file != null && file.length > ContentLimits.MAX_IMAGES_PER_NOTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Una nota può avere al massimo " + ContentLimits.MAX_IMAGES_PER_NOTE + " immagini");
        }
        if (file != null && file.length > 0) {
            for (MultipartFile f : file) {
                if (f == null || f.isEmpty()) continue;

                String url = imageService.store(f);   // controllo formato e via i metadati

                Image img = new Image();
                img.setPath(url);

                saved.addImage(img);
            }

            saved = articleRepository.save(saved);
        }
        
        return toApiDto(saved);
    }

    /** tagNames: null = tag invariati, "" = togli tutti i tag, "a, b" = sostituisci. */
    @Transactional
    public ArticleApiDto updateMine(Long id,
                                    Article incoming,
                                    Principal principal,
                                    String tagNames) {

        User user = getUser(principal);

        Article a = articleRepository.findByIdAndUser(id, user)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND));

        a.setTitle(incoming.getTitle());
        a.setSubtitle(incoming.getSubtitle());
        a.setBody(incoming.getBody());
        // Tipo assente nel form = invariato.
        if (incoming.getNoteType() != null) a.setNoteType(incoming.getNoteType());
        // Nessuna nuova revisione: con la moderazione a posteriori lo stato non cambia.

        if (tagNames != null) {
            a.getTags().clear();
            a.getTags().addAll(tagService.resolve(tagNames));
        }

        Article saved = articleRepository.save(a);

        return toApiDto(saved);
    }

    @Transactional
    public void deleteMine(Long id, Principal principal) {

        User user = getUser(principal);

        // Solo l'autore può cancellare il proprio articolo da qui;
        // l'admin usa DELETE /api/admin/articles/{id}.
        Article a = articleRepository.findByIdAndUser(id, user)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND));

        List<String> files = imageRepository.findPathsByArticleId(a.getId());
        articleRepository.delete(a);
        storedFiles.deleteAfterCommit(files);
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
        return withCounts(articleRepository
                .findByUserIdAndStatusOrderByCreatedAtDescIdDesc(userId, ArticleStatus.PUBLISHED));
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

    /** Massimo numero di articoli per pagina, qualunque cosa chieda il client. */
    public static final int MAX_PAGE_SIZE = 50;

    /** Home: articoli pubblicati di tutti, una pagina alla volta (con reazioni e commenti); noteType null = tutti i tipi. */
    public PageDto<ArticleApiDto> readPublishedPage(int page, int size, NoteType noteType) {
        Page<Article> result = noteType == null
                ? articleRepository.findByStatusOrderByCreatedAtDescIdDesc(ArticleStatus.PUBLISHED, pageRequest(page, size))
                : articleRepository.findByStatusAndNoteTypeOrderByCreatedAtDescIdDesc(
                        ArticleStatus.PUBLISHED, noteType, pageRequest(page, size));
        return PageDto.of(result, withCounts(result.getContent()));
    }

    /** Pagina /tag/{nome}: articoli pubblicati con quel tag, una pagina alla volta. */
    public PageDto<ArticleApiDto> readByTagPage(String tagName, int page, int size) {
        Page<Article> result = articleRepository
                .findPublishedByTag(Tags.normalize(tagName), pageRequest(page, size));
        return PageDto.of(result, withCounts(result.getContent()));
    }

    /** Feed: articoli dell'utente e di chi segue, una pagina alla volta (con reazioni e commenti). */
    public PageDto<ArticleApiDto> readFeedPage(User user, int page, int size) {
        Page<Article> result = articleRepository.findFeed(user.getId(), pageRequest(page, size));
        return PageDto.of(result, withCounts(result.getContent()));
    }

    private static Pageable pageRequest(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }

    /**
     * Aggiunge reazioni e commenti a una pagina di articoli con 2 query in tutto,
     * qualunque sia il numero di articoli (prima: una lista di like e una di commenti PER articolo).
     * Le card mostrano solo il totale e i tipi più usati: chi vuole reagire apre l'articolo.
     */
    private List<ArticleApiDto> withCounts(List<Article> articles) {
        if (articles.isEmpty()) return List.of();

        List<Long> ids = articles.stream().map(Article::getId).toList();
        Map<Long, Map<ReactionType, Long>> reactions = new HashMap<>();
        for (Object[] row : reactionRepository.countByArticleIdsAndType(ids)) {
            reactions.computeIfAbsent((Long) row[0], k -> new EnumMap<>(ReactionType.class))
                     .put((ReactionType) row[1], (Long) row[2]);
        }
        Map<Long, Long> comments = toCountMap(commentRepository.countByArticleIds(ids));

        return articles.stream().map(a -> {
            ArticleApiDto dto = toApiDto(a);
            Map<ReactionType, Long> mine = reactions.getOrDefault(a.getId(), Map.of());
            dto.setReactionsCount((int) mine.values().stream().mapToLong(Long::longValue).sum());
            dto.setTopReactions(topReactions(mine));
            dto.setCommentsCount(comments.getOrDefault(a.getId(), 0L).intValue());
            return dto;
        }).toList();
    }

    /** I 3 tipi più usati, dal più frequente; a parità vale l'ordine dell'enum (❤️ prima). */
    static List<ReactionType> topReactions(Map<ReactionType, Long> counts) {
        return counts.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Comparator.comparing(Map.Entry<ReactionType, Long>::getValue).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(3)
                .map(Map.Entry::getKey)
                .toList();
    }

    /** Righe [articleId, count] delle query aggregate -> mappa articleId -> count. */
    private static Map<Long, Long> toCountMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((Long) row[0], (Long) row[1]);
        }
        return map;
    }
}
