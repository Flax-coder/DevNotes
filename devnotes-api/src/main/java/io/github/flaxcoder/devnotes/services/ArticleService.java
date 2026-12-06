package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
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

    /**
     * Ricerca a pagine, come la home. Una ricerca vuota non restituisce niente
     * (prima restituiva tutte le note in una volta sola).
     */
    /** Parole più corte non sono nell'indice FULLTEXT (innodb_ft_min_token_size di MySQL). */
    static final int MIN_SEARCH_WORD = 3;
    /** Oltre, le parole in più si ignorano: nessuno cerca con 20 parole, e ognuna costa. */
    static final int MAX_SEARCH_WORDS = 8;

    /**
     * Ricerca nelle note: tutte le parole devono comparire. Parole di almeno 3 caratteri;
     * se non ne resta nessuna, nessun risultato. Tag e persone hanno le loro ricerche
     * (sezioni in cima alla pagina dei risultati).
     *
     * Prima si cercano le parole intere; solo se non c'è nessuna nota, l'inizio di parola
     * ("spri" trova "Spring"). Cercare sempre l'inizio di parola costava troppo: con 200.000 note
     * "css*" richiedeva 0,4 secondi e "java*" 1,5, contro 7 e 170 millisecondi delle parole intere.
     */
    @Transactional(readOnly = true)
    public PageDto<ArticleApiDto> searchPage(String keyword, int page, int size) {
        String words = toBooleanQuery(keyword, false);
        if (words.isEmpty()) return new PageDto<>(List.of(), 0, size, 0, false);

        Slice<Article> result = articleRepository.searchPublished(words, pageRequest(page, size));
        // Pagina vuota: o le parole intere non trovano niente (si passa all'inizio di parola),
        // o si è andati oltre l'ultima pagina (dalla seconda pagina in poi si controlla quale dei due).
        if (!result.hasContent() && (page <= 0 || articleRepository.countPublishedMatches(words) == 0)) {
            result = articleRepository.searchPublished(toBooleanQuery(keyword, true), pageRequest(page, size));
        }
        return PageDto.of(result, withCounts(result.getContent()));
    }

    /**
     * "Spring Boot, JWT!" -> "+spring +boot +jwt", oppure "+spring* +boot* +jwt*" con prefix
     * (sintassi BOOLEAN MODE di MySQL). Si tengono solo lettere e cifre:
     * + - * " ( ) ~ < > @ scritti da chi cerca non diventano operatori.
     */
    static String toBooleanQuery(String keyword, boolean prefix) {
        if (keyword == null) return "";
        return Arrays.stream(keyword.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(w -> w.length() >= MIN_SEARCH_WORD)
                .distinct()
                .limit(MAX_SEARCH_WORDS)
                .map(w -> "+" + w + (prefix ? "*" : ""))
                .collect(Collectors.joining(" "));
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

    /** Profilo pubblico: articoli pubblicati di un autore, una pagina alla volta; noteType null = tutti. */
    @Transactional(readOnly = true)
    public PageDto<ArticleApiDto> readPublishedByAuthorPage(Long userId, NoteType noteType, int page, int size) {
        Slice<Article> result = noteType == null
                ? articleRepository.findByUserIdAndStatusOrderByCreatedAtDescIdDesc(
                        userId, ArticleStatus.PUBLISHED, pageRequest(page, size))
                : articleRepository.findByUserIdAndStatusAndNoteTypeOrderByCreatedAtDescIdDesc(
                        userId, ArticleStatus.PUBLISHED, noteType, pageRequest(page, size));
        return PageDto.of(result, withCounts(result.getContent()));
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
    @Transactional(readOnly = true)
    public PageDto<ArticleApiDto> readPublishedPage(int page, int size, NoteType noteType) {
        Slice<Article> result = noteType == null
                ? articleRepository.findByStatusOrderByCreatedAtDescIdDesc(ArticleStatus.PUBLISHED, pageRequest(page, size))
                : articleRepository.findByStatusAndNoteTypeOrderByCreatedAtDescIdDesc(
                        ArticleStatus.PUBLISHED, noteType, pageRequest(page, size));
        return PageDto.of(result, withCounts(result.getContent()));
    }

    /**
     * Pagina /tag/{nome}: articoli pubblicati con quel tag, una pagina alla volta.
     *
     * Due modi di leggerli, si sceglie il più economico con i conteggi in memoria di TagService:
     * - scorrere le note del sito dalla più recente finché se ne trovano abbastanza con il tag:
     *   servono circa (pagine lette × size) × (note pubblicate / note col tag) righe;
     * - prendere tutte le note del tag e ordinarle: servono tante righe quante note col tag.
     * Il totale mostrato viene dagli stessi conteggi (al massimo di 10 minuti fa; -1 se il tag è nuovo):
     * contarlo ogni volta costava 0,7 secondi per un tag con 21.000 note.
     */
    @Transactional(readOnly = true)
    public PageDto<ArticleApiDto> readByTagPage(String tagName, int page, int size) {
        String name = Tags.normalize(tagName);
        Pageable pageable = pageRequest(page, size);
        long tagged = tagService.cachedArticlesCount(name);

        boolean newestFirst = false;
        if (tagged > 0) {
            long rowsByDate = (pageable.getPageNumber() + 1L) * pageable.getPageSize()
                    * tagService.cachedPublishedArticles() / tagged;
            newestFirst = rowsByDate < tagged;
        }
        Slice<Article> result = newestFirst
                ? articleRepository.findPublishedByTagNewestFirst(name, pageable)
                : articleRepository.findPublishedByTag(name, pageable);

        return new PageDto<>(withCounts(result.getContent()), result.getNumber(), result.getSize(),
                tagged >= 0 ? tagged : PageDto.NOT_COUNTED, result.hasNext());
    }

    /** Feed: articoli dell'utente e di chi segue, una pagina alla volta (con reazioni e commenti). */
    @Transactional(readOnly = true)
    public PageDto<ArticleApiDto> readFeedPage(User user, int page, int size) {
        Slice<Article> result = articleRepository.findFeed(user.getId(), pageRequest(page, size));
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
