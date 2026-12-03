package io.github.flaxcoder.devnotes.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.CareerRequest;

public interface CareerRequestRepository extends CrudRepository<CareerRequest, Long> {

    List<CareerRequest> findByIsCheckedFalseOrderByIdDesc();
    List<CareerRequest> findByIsCheckedFalse();

    long countByIsCheckedFalse();

    @Query("""
        SELECT cr FROM CareerRequest cr
        WHERE cr.isChecked = false AND
        (LOWER(cr.user.username) LIKE LOWER(CONCAT('%', :q, '%')) OR
        LOWER(cr.user.email) LIKE LOWER(CONCAT('%', :q, '%')) OR
        LOWER(cr.body) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY cr.id DESC
    """)
        List<CareerRequest> searchPending(@Param("q") String q);
        @Query("""
        select cr
        from CareerRequest cr
        join fetch cr.user u
        join fetch cr.role r
        where cr.isChecked = false
        order by cr.createdAt desc
    """)
    List<CareerRequest> findPendingWithUserAndRole();

    /** Cancellazione account: richieste di ruolo dell'utente. */
    @Modifying
    @Query("delete from CareerRequest cr where cr.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
