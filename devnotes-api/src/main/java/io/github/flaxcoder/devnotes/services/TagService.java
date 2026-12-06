package io.github.flaxcoder.devnotes.services;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.TagUsageDto;
import io.github.flaxcoder.devnotes.models.Tag;
import io.github.flaxcoder.devnotes.repositories.TagRepository;
import io.github.flaxcoder.devnotes.utils.Tags;

@Service
public class TagService {

    public static final int MAX_LIST = 20;

    private final TagRepository tagRepository;

    public TagService(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    /**
     * Da "Java, Spring Boot" ai Tag da collegare all'articolo: riusa quelli esistenti
     * e crea quelli nuovi. 400 se un tag non è valido o se sono troppi.
     */
    @Transactional
    public Set<Tag> resolve(String commaSeparatedNames) {
        List<String> names;
        try {
            names = Tags.parse(commaSeparatedNames);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        if (names.isEmpty()) return new LinkedHashSet<>();

        Map<String, Tag> existing = byName(tagRepository.findByNameIn(names));

        List<String> missing = names.stream().filter(n -> !existing.containsKey(n)).sorted().toList();
        if (!missing.isEmpty()) {
            // Più persone possono pubblicare insieme lo stesso tag nuovo: si crea "se non c'è"
            // (sempre in ordine alfabetico, così due richieste non si bloccano a vicenda)
            // e poi si rilegge, vedendo anche quelli creati dagli altri.
            missing.forEach(tagRepository::insertIfAbsent);
            existing.putAll(byName(tagRepository.findByNameInLatest(missing)));
        }

        Set<Tag> result = new LinkedHashSet<>();
        for (String name : names) result.add(existing.get(name));
        return result;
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
