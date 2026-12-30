package com.example.auth.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 50) @Pattern(regexp = "[A-Za-z0-9._-]+") String username,
            // BCrypt accepts at most 72 bytes; printable ASCII keeps one character to one byte.
            @NotBlank @Size(min = 8, max = 72) @Pattern(regexp = "[ -~]+") String password,
            // Optional; dispatchers cannot sign themselves up.
            @Pattern(regexp = "CUSTOMER|DRIVER") String role) {
    }

    public record LoginRequest(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Size(max = 72) String password) {
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
    }
}
