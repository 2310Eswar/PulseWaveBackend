package com.musicapp.repository;

import com.musicapp.entity.LikedTrack;
import com.musicapp.entity.LikedTrackId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface LikedTrackRepository extends JpaRepository<LikedTrack, LikedTrackId> {

    @Query("select lt from LikedTrack lt join fetch lt.track where lt.user.id = :userId order by lt.likedAt desc")
    List<LikedTrack> findAllWithTrackByUserId(@Param("userId") Long userId);

    @Query("select lt.id.trackId from LikedTrack lt where lt.user.id = :userId and lt.id.trackId in :trackIds")
    Set<Long> findLikedTrackIds(@Param("userId") Long userId, @Param("trackIds") Collection<Long> trackIds);

    boolean existsByIdUserIdAndIdTrackId(Long userId, Long trackId);

    void deleteByIdUserIdAndIdTrackId(Long userId, Long trackId);
}
