package com.musicapp.repository;

import com.musicapp.entity.SpotifyToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpotifyTokenRepository extends JpaRepository<SpotifyToken, String> {
}
