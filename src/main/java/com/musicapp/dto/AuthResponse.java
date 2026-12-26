package com.musicapp.dto;

public record AuthResponse(
    String token,
    UserDto user
) {
}
