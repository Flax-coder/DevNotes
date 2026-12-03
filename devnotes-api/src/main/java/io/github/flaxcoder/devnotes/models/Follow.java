package io.github.flaxcoder.devnotes.models;

import java.io.Serializable;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * "follower segue followed". Usiamo gli id e non le relazioni @ManyToOne:
 * le query (feed, conteggi, liste) lavorano sugli id e così evitiamo caricamenti inutili.
 */
@Entity
@Table(name = "follows")
@IdClass(Follow.Key.class)
@Getter
@Setter
@NoArgsConstructor
public class Follow {

    @Id
    @Column(name = "follower_id")
    private Long followerId;

    @Id
    @Column(name = "followed_id")
    private Long followedId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Follow(Long followerId, Long followedId) {
        this.followerId = followerId;
        this.followedId = followedId;
    }

    /** Chiave composta (follower_id, followed_id). */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Key implements Serializable {
        private Long followerId;
        private Long followedId;
    }
}
