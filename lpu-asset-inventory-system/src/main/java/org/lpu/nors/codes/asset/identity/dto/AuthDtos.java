package org.lpu.nors.codes.asset.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank @Size(max = 100) String username,
            @NotBlank @Size(max = 100) String password
    ) {
    }

    public record LoginResponse(
            String token,
            String tokenType,
            String username,
            String role,
            long expiresInMs
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) {
    }

    public record PasswordChangeResponse(String token, String tokenType, long expiresInMs) {
    }

    public record MeResponse(String username, String role) {
    }
}
