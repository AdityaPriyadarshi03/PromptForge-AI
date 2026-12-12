package com.promptforge.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(max = 255) String displayName) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {}

    public record UserResponse(UUID id, String email, String displayName, String role, Instant createdAt) {
        public static UserResponse from(com.promptforge.entity.User u) {
            return new UserResponse(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole().name(), u.getCreatedAt());
        }
    }

    public record AuthResponse(String token, String tokenType, UserResponse user) {
        public static AuthResponse of(String token, com.promptforge.entity.User u) {
            return new AuthResponse(token, "Bearer", UserResponse.from(u));
        }
    }
}
