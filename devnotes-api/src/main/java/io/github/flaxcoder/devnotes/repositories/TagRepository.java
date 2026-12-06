package io.github.flaxcoder.devnotes.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.Tag;
import jakarta.persistence.LockModeType;

public interface TagRepository extends JpaRepository<Tag, Long> {

    Optional<Tag> findByName(String name);

    List<Tag> findByNameIn(Collection<String> names);

    /**
     * Crea il tag se non c'è. Se un'altra richiesta lo sta creando in quello stesso momento,
     * aspetta che finisca e poi non fa niente: niente errore di chiave duplicata.
     */
    @Modifying
    @Query(nativeQuery = true, value = "INSERT IGNORE INTO tags (name) VALUES (:name)")
    void insertIfAbsent(@Param("name") String name);

    /**
     * Come findByNameIn, ma con una lettura "bloccante" (FOR SHARE): vede anche i tag appena
     * creati da altre transazioni, che una lettura normale non vedrebbe (MySQL legge una
     * fotografia del database presa all'inizio della transazione).
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT t FROM Tag t WHERE t.name IN :names")
    List<Tag> findByNameInLatest(@Param("names") Collection<String> names);

    /** Riga "tag + numero di articoli pubblicati" per tag popolari e suggerimenti. */
    interface TagUsage {
        String getName();
        Long getArticlesCount();
    }

    /** Tutti i tag usati, con il numero di articoli pubblicati, dal più usato (TagService lo tiene in memoria). */
    @Query("""
        SELECT t.name AS name, count(a) AS articlesCount
        FROM Article a JOIN a.tags t
        WHERE a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
        GROUP BY t.id, t.name
        ORDER BY count(a) DESC, t.name ASC
        """)
    List<TagUsage> findUsage();

    /** Note pubblicate in tutto il sito (per stimare quanto è diffuso un tag). */
    @Query("SELECT count(a) FROM Article a WHERE a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED")
    long countPublishedArticles();

    /** Profilo: i tag delle note pubblicate di un autore, dal più usato. */
    @Query("""
        SELECT t.name AS name, count(a) AS articlesCount
        FROM Article a JOIN a.tags t
        WHERE a.user.id = :userId
          AND a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
        GROUP BY t.id, t.name
        ORDER BY count(a) DESC, t.name ASC
        """)
    List<TagUsage> findTopByAuthor(@Param("userId") Long userId, Pageable pageable);

    /**
     * Autocomplete: nomi dei tag che iniziano con il prefisso, in ordine alfabetico (usa l'indice su name).
     * Il prefisso deve essere già normalizzato (Tags.normalize: solo a-z 0-9 -),
     * quindi non può contenere i caratteri jolly di LIKE (% e _).
     */
    @Query("SELECT t.name FROM Tag t WHERE t.name LIKE concat(:prefix, '%') ORDER BY t.name")
    List<String> findNamesByPrefix(@Param("prefix") String prefix, Pageable pageable);
}
