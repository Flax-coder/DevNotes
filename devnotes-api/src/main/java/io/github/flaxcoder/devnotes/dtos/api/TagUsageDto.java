package io.github.flaxcoder.devnotes.dtos.api;

/** Un tag con il numero di articoli pubblicati che lo usano (tag popolari, autocomplete). */
public record TagUsageDto(String name, long articlesCount) {}
