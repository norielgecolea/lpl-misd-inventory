package org.lpu.nors.codes.asset.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.lpu.nors.codes.asset.identity.model.Role;
import org.lpu.nors.codes.asset.identity.model.UserAccount;

public final class UserDtos {

    private UserDtos() {
    }

    public record UserRequest(
            @NotBlank
            @Size(min = 3, max = 100)
            @Pattern(regexp = "[A-Za-z0-9._-]+", message = "may contain letters, numbers, dots, underscores, and hyphens")
            String username,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotNull Role role
    ) {
    }

    public record UserUpdateRequest(@NotNull Role role, boolean active) {
    }

    public record PasswordResetRequest(@NotBlank @Size(min = 8, max = 100) String password) {
    }

    public record UserResponse(UUID id, String username, String role, boolean active, Instant createdAt) {
        public static UserResponse from(UserAccount user) {
            return new UserResponse(
                    user.getId(),
                    user.getUsername(),
                    user.getRole().name(),
                    user.isActive(),
                    user.getCreatedAt()
            );
        }
    }
}
