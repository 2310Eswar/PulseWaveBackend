package com.musicapp.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "liked_tracks")
public class LikedTrack {

    @EmbeddedId
    private LikedTrackId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("userId")
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("trackId")
    @JoinColumn(name = "track_id", nullable = false)
    private Track track;

    @Column(name = "liked_at", nullable = false, updatable = false)
    private Instant likedAt;

    @PrePersist
    void prePersist() {
        if (likedAt == null) {
            likedAt = Instant.now();
        }
    }

    public LikedTrackId getId() {
        return id;
    }

    public void setId(LikedTrackId id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Track getTrack() {
        return track;
    }

    public void setTrack(Track track) {
        this.track = track;
    }

    public Instant getLikedAt() {
        return likedAt;
    }

    public void setLikedAt(Instant likedAt) {
        this.likedAt = likedAt;
    }
}
