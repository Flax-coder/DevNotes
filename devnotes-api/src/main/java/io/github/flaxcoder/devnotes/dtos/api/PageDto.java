package io.github.flaxcoder.devnotes.dtos.api;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Slice;

/**
 * Una pagina di risultati con un formato JSON stabile e semplice per il frontend
 * (Page di Spring Data serializzato direttamente espone dettagli interni e cambia tra versioni).
 * totalElements vale -1 quando il totale non viene contato (Slice: home e feed, dove contare
 * tutte le note a ogni pagina costerebbe troppo).
 */
public record PageDto<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        boolean hasNext
) {
    public static final long NOT_COUNTED = -1;

    public static <E, T> PageDto<T> of(Slice<E> page, Function<E, T> mapper) {
        return of(page, page.getContent().stream().map(mapper).toList());
    }

    /** Quando gli elementi sono già stati trasformati (es. arricchiti con conteggi). */
    public static <T> PageDto<T> of(Slice<?> page, List<T> items) {
        long total = page instanceof Page<?> p ? p.getTotalElements() : NOT_COUNTED;
        return new PageDto<>(items, page.getNumber(), page.getSize(), total, page.hasNext());
    }
}
