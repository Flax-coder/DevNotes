package io.github.flaxcoder.devnotes.dtos.api;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * Una pagina di risultati con un formato JSON stabile e semplice per il frontend
 * (Page di Spring Data serializzato direttamente espone dettagli interni e cambia tra versioni).
 */
public record PageDto<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        boolean hasNext
) {
    public static <E, T> PageDto<T> of(Page<E> page, Function<E, T> mapper) {
        return of(page, page.getContent().stream().map(mapper).toList());
    }

    /** Quando gli elementi sono già stati trasformati (es. arricchiti con conteggi). */
    public static <T> PageDto<T> of(Page<?> page, List<T> items) {
        return new PageDto<>(items, page.getNumber(), page.getSize(), page.getTotalElements(), page.hasNext());
    }
}
