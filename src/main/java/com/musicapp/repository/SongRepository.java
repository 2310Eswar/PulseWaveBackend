package com.musicapp.repository;

import com.musicapp.entity.Song;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SongRepository extends JpaRepository<Song, Long> {

    boolean existsByFilePath(String filePath);

    List<Song> findAllByOrderByTitleAscIdAsc();

    @Query("""
            SELECT s FROM Song s
            WHERE LOWER(s.title) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(s.artist) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(COALESCE(s.album, '')) LIKE LOWER(CONCAT('%', :q, '%'))
            ORDER BY s.title ASC, s.id ASC
            """)
    List<Song> searchByQuery(@Param("q") String query);
}
