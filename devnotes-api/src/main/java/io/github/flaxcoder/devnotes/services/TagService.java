package io.github.flaxcoder.devnotes.services;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.TagUsageDto;
import io.github.flaxcoder.devnotes.models.Tag;
import io.github.flaxcoder.devnotes.repositories.TagRepository;
import io.github.flaxcoder.devnotes.utils.Tags;
import io.github.flaxcoder.devnotes.utils.TimedCache;

@Service
public class TagService {

    public static final int MAX_LIST = 20;
    /** Tentativi per creare un tag se MySQL segnala un deadlock con un'altra richiesta. */
    static final int MAX_ATTEMPTS = 4;

    /** Ogni quanto si ricontano le note di ogni tag: costa (tutte le note), e i numeri cambiano lentamente. */
    static final Duration USAGE_TTL = Duration.ofMinutes(10);
    /** Quanti argomenti mostra il profilo pubblico. */
    public static final int PROFILE_TOPICS = 12;

    private final TagRepository tagRepository;
    /**
     * Tutti i tag usati con il numero di note pubblicate (dal più usato e per nome),
     * più il totale delle note pubblicate: ricalcolati ogni 10 minuti.
     * Da qui escono i tag popolari, l'ordine dei suggerimenti e i numeri della pagina di un tag.
     */
    private final TimedCache<Usage> usage;

    private record Usage(List<TagUsageDto> ranked, Map<String, Long> byName, long publishedArticles) {}

    /** Transazione propria e brevissima per creare un tag: i lock durano un istante. */
    private final TransactionTemplate ownTx;

    public TagService(TagRepository tagRepository, PlatformTransactionManager txManager) {
        this.tagRepository = tagRepository;
        this.usage = new TimedCache<>(USAGE_TTL, this::countUsage);
        this.ownTx = new TransactionTemplate(txManager);
        this.ownTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Crea i tag che non esistono ancora, ognuno nella sua transazione brevissima.
     * Va chiamato PRIMA della transazione che salva la nota (lo fa il controller): così, se più
     * persone pubblicano insieme lo stesso tag nuovo, nessuna tiene bloccato il tag mentre salva
     * il resto, e la nota trova poi i tag già pronti. 400 se un tag non è valido o se sono troppi.
     * Se la nota viene poi rifiutata, il tag resta (senza note): è innocuo.
     */
    public void createMissing(String commaSeparatedNames) {
        List<String> names = parse(commaSeparatedNames);
        if (names.isEmpty()) return;
        Map<String, Tag> existing = byName(tagRepository.findByNameIn(names));
        names.stream().filter(n -> !existing.containsKey(n)).sorted().forEach(this::createWithRetry);
    }

    /**
     * Da "Java, Spring Boot" ai Tag da collegare all'articolo, dentro la transazione della nota.
     * I tag nuovi li ha già creati createMissing (chiamato dal controller). Se qualcuno manca
     * ancora (chi chiama il service direttamente, come i test) si crea qui, nella stessa
     * transazione: niente seconda connessione al database, che con molte richieste insieme
     * esaurirebbe il pool. In questo caso però due richieste simultanee con lo stesso tag
     * nuovo possono andare in deadlock: per questo il controller chiama prima createMissing.
     */
    @Transactional
    public Set<Tag> resolve(String commaSeparatedNames) {
        List<String> names = parse(commaSeparatedNames);
        if (names.isEmpty()) return new LinkedHashSet<>();

        Map<String, Tag> existing = byName(tagRepository.findByNameIn(names));

        List<String> missing = names.stream().filter(n -> !existing.containsKey(n)).sorted().toList();
        if (!missing.isEmpty()) {
            missing.forEach(tagRepository::insertIfAbsent);
            existing.putAll(byName(tagRepository.findByNameInLatest(missing)));
        }

        Set<Tag> result = new LinkedHashSet<>();
        for (String name : names) result.add(existing.get(name));
        return result;
    }

    private static List<String> parse(String commaSeparatedNames) {
        try {
            return Tags.parse(commaSeparatedNames);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * INSERT IGNORE nella sua transazione. Con molte richieste insieme MySQL può comunque
     * dichiarare un deadlock (sceglie una transazione e la annulla): si riprova dopo una pausa
     * breve e casuale, così le richieste non si ripresentano tutte nello stesso istante.
     */
    private void createWithRetry(String name) {
        for (int attempt = 1; ; attempt++) {
            try {
                ownTx.executeWithoutResult(status -> tagRepository.insertIfAbsent(name));
                return;
            } catch (PessimisticLockingFailureException e) {
                if (attempt >= MAX_ATTEMPTS) throw e;
                pause(ThreadLocalRandom.current().nextInt(5, 25) * attempt);
            }
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrotto durante la creazione dei tag", e);
        }
    }

    private static Map<String, Tag> byName(List<Tag> tags) {
        return tags.stream().collect(Collectors.toMap(Tag::getName, Function.identity(), (x, y) -> x, HashMap::new));
    }

    /**
     * Tag più usati, dalla memoria (conteggi di al massimo 10 minuti fa).
     * Con 200.000 note contarli richiede più di un secondo, e la lista compare in ogni pagina.
     */
    public List<TagUsageDto> popular(int limit) {
        List<TagUsageDto> all = usage.get().ranked();
        return all.subList(0, Math.min(clamp(limit), all.size()));
    }

    /**
     * Autocomplete del form: tag che iniziano con quello che l'utente sta scrivendo, i più usati prima.
     * L'ordine viene dai conteggi in memoria (prima si contavano le note a ogni lettera digitata);
     * se non bastano, si aggiungono i tag mai usati o appena nati, in ordine alfabetico.
     */
    public List<TagUsageDto> suggest(String prefix, int limit) {
        String normalized = Tags.normalize(prefix);
        if (normalized.isEmpty()) return List.of();
        int n = clamp(limit);

        List<TagUsageDto> result = new ArrayList<>(usage.get().ranked().stream()
                .filter(t -> t.name().startsWith(normalized))
                .limit(n)
                .toList());
        if (result.size() < n) {
            Set<String> already = result.stream().map(TagUsageDto::name).collect(Collectors.toSet());
            for (String name : tagRepository.findNamesByPrefix(normalized, PageRequest.of(0, n * 2))) {
                if (result.size() >= n) break;
                if (already.add(name)) result.add(new TagUsageDto(name, 0));
            }
        }
        return result;
    }

    /** Il prossimo popular()/suggest() riconta subito (per i test). */
    void forgetCachedUsage() {
        usage.invalidate();
    }

    /**
     * Note pubblicate con questo tag, contate al massimo 10 minuti fa; -1 se il tag non compare
     * nei conteggi (appena nato, o senza note pubblicate).
     */
    public long cachedArticlesCount(String tagName) {
        return usage.get().byName().getOrDefault(Tags.normalize(tagName), -1L);
    }

    /** Note pubblicate in tutto il sito, contate al massimo 10 minuti fa. */
    public long cachedPublishedArticles() {
        return usage.get().publishedArticles();
    }

    private Usage countUsage() {
        List<TagUsageDto> ranked = tagRepository.findUsage()
                .stream()
                .map(t -> new TagUsageDto(t.getName(), t.getArticlesCount()))
                .toList();
        Map<String, Long> byName = ranked.stream()
                .collect(Collectors.toMap(TagUsageDto::name, TagUsageDto::articlesCount, (x, y) -> x, HashMap::new));
        return new Usage(ranked, byName, tagRepository.countPublishedArticles());
    }

    /** Profilo pubblico: gli argomenti di cui scrive un autore (i suoi tag, dal più usato). */
    public List<TagUsageDto> topByAuthor(Long userId) {
        return tagRepository.findTopByAuthor(userId, PageRequest.of(0, PROFILE_TOPICS))
                .stream()
                .map(t -> new TagUsageDto(t.getName(), t.getArticlesCount()))
                .toList();
    }

    private static int clamp(int limit) {
        return Math.min(Math.max(limit, 1), MAX_LIST);
    }
}
