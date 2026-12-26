package com.musicapp.repository;

import com.musicapp.entity.PlaylistTrack;
import com.musicapp.entity.PlaylistTrackId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PlaylistTrackRepository extends JpaRepository<PlaylistTrack, PlaylistTrackId> {

    @Query("select pt from PlaylistTrack pt join fetch pt.track where pt.playlist.id = :playlistId order by pt.position asc")
    List<PlaylistTrack> findAllWithTrackByPlaylistId(@Param("playlistId") Long playlistId);

    @Query("select coalesce(max(pt.position), -1) from PlaylistTrack pt where pt.playlist.id = :playlistId")
    int findMaxPositionByPlaylistId(@Param("playlistId") Long playlistId);

    boolean existsByIdPlaylistIdAndIdTrackId(Long playlistId, Long trackId);

    void deleteByIdPlaylistIdAndIdTrackId(Long playlistId, Long trackId);
}
