package io.github.flaxcoder.devnotes.services;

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

@Service
public class TagService {

    public static final int MAX_LIST = 20;
    /** Tentativi per creare un tag se MySQL segnala un deadlock con un'altra richiesta. */
    static final int MAX_ATTEMPTS = 4;

    private final TagRepository tagRepository;
    /** Transazione propria e brevissima per creare un tag: i lock durano un istante. */
    private final TransactionTemplate ownTx;

    public TagService(TagRepository tagRepository, PlatformTransactionManager txManager) {
        this.tagRepository = tagRepository;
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

    public List<TagUsageDto> popular(int limit) {
        return tagRepository.findPopular(PageRequest.of(0, clamp(limit)))
                .stream()
                .map(t -> new TagUsageDto(t.getName(), t.getArticlesCount()))
                .toList();
    }

    /** Autocomplete del form: tag che iniziano con quello che l'utente sta scrivendo. */
    public List<TagUsageDto> suggest(String prefix, int limit) {
        String normalized = Tags.normalize(prefix);
        if (normalized.isEmpty()) return List.of();

        return tagRepository.findByPrefix(normalized, PageRequest.of(0, clamp(limit)))
                .stream()
                .map(t -> new TagUsageDto(t.getName(), t.getArticlesCount()))
                .toList();
    }

    private static int clamp(int limit) {
        return Math.min(Math.max(limit, 1), MAX_LIST);
    }
}
