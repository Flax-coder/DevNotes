package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.flaxcoder.devnotes.models.Tag;
import io.github.flaxcoder.devnotes.repositories.TagRepository;

/**
 * Più persone pubblicano nello stesso istante note con gli stessi tag nuovi:
 * nessuna deve ricevere un errore, e ogni tag deve esistere una volta sola.
 * Sul database vero e SENZA @Transactional sul test: ogni thread ha la sua transazione,
 * come richieste diverse. I tag creati si cancellano alla fine.
 */
@SpringBootTest
class TagConcurrencyIntegrationTest {

    private static final int THREADS = 8;
    private static final int ROUNDS = 10;

    @Autowired TagService tagService;
    @Autowired TagRepository tagRepository;
    @Autowired PlatformTransactionManager txManager;

    private final String prefix = "zc" + UUID.randomUUID().toString().substring(0, 6);

    @AfterEach
    void cleanUp() {
        List<Tag> created = tagRepository.findAll().stream()
                .filter(t -> t.getName().startsWith(prefix))
                .toList();
        tagRepository.deleteAll(created);
    }

    @Test
    void stessiTagNuoviInContemporaneaNessunErroreEUnaSolaRiga() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        ConcurrentLinkedQueue<Throwable> errors = new ConcurrentLinkedQueue<>();
        try {
            for (int round = 0; round < ROUNDS; round++) {
                // due tag nuovi per giro, scritti in ordine diverso da metà dei thread
                String a = prefix + "-a" + round;
                String b = prefix + "-b" + round;
                CyclicBarrier start = new CyclicBarrier(THREADS);
                List<Future<Set<Long>>> results = new ArrayList<>();

                for (int i = 0; i < THREADS; i++) {
                    String names = i % 2 == 0 ? a + "," + b : b + "," + a;
                    results.add(pool.submit(() -> {
                        start.await(5, TimeUnit.SECONDS);
                        try {
                            return tx.execute(s -> tagService.resolve(names).stream()
                                    .map(Tag::getId).collect(Collectors.toSet()));
                        } catch (RuntimeException e) {
                            errors.add(e);
                            throw e;
                        }
                    }));
                }

                Set<Long> first = null;
                for (Future<Set<Long>> f : results) {
                    try {
                        Set<Long> ids = f.get(20, TimeUnit.SECONDS);
                        if (first == null) first = ids;
                        assertEquals(first, ids, "tutti devono ricevere gli stessi tag");
                    } catch (java.util.concurrent.ExecutionException ignored) {
                        // l'errore è già in "errors"
                    }
                }
                assertEquals(1, tagRepository.findByName(a).stream().count());
                assertEquals(1, tagRepository.findByName(b).stream().count());
            }
        } finally {
            pool.shutdownNow();
        }
        assertTrue(errors.isEmpty(), () -> "errori in contemporanea: " + errors.size() + ", es. " + errors.peek());
    }
}
