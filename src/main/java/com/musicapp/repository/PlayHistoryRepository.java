package com.musicapp.repository;

import com.musicapp.entity.PlayHistory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PlayHistoryRepository extends JpaRepository<PlayHistory, Long> {

    @Query("select ph from PlayHistory ph join fetch ph.track where ph.user.id = :userId order by ph.playedAt desc")
    List<PlayHistory> findRecentWithTrackByUserId(@Param("userId") Long userId, Pageable pageable);
}
