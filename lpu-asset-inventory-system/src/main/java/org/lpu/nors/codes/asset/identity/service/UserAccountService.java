package org.lpu.nors.codes.asset.identity.service;

import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.identity.dto.UserDtos.PasswordResetRequest;
import org.lpu.nors.codes.asset.identity.dto.UserDtos.UserRequest;
import org.lpu.nors.codes.asset.identity.dto.UserDtos.UserResponse;
import org.lpu.nors.codes.asset.identity.dto.UserDtos.UserUpdateRequest;
import org.lpu.nors.codes.asset.identity.model.Role;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserAccountService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserAccountService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return userAccountRepository.findAll().stream()
                .sorted((left, right) -> left.getUsername().compareToIgnoreCase(right.getUsername()))
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse create(UserRequest request, AuthenticatedUser actor) {
        if (userAccountRepository.existsByUsernameIgnoreCase(request.username().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That username is already in use");
        }
        UserAccount user = new UserAccount();
        user.setUsername(request.username().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        userAccountRepository.save(user);
        auditService.record(actor, "CREATE_USER", "USER", user.getId(), user.getUsername() + " " + user.getRole());
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse update(UUID id, UserUpdateRequest request, AuthenticatedUser actor) {
        UserAccount user = userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User was not found"));
        if (user.getId().equals(actor.getId()) && !request.active()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot deactivate your own account");
        }
        if (user.getRole() == Role.ADMIN && user.isActive()
                && (request.role() != Role.ADMIN || !request.active())
                && userAccountRepository.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "At least one active administrator is required");
        }
        user.setRole(request.role());
        user.setActive(request.active());
        userAccountRepository.save(user);
        auditService.record(actor, "UPDATE_USER", "USER", user.getId(),
                user.getUsername() + " role=" + user.getRole() + " active=" + user.isActive());
        return UserResponse.from(user);
    }

    @Transactional
    public void resetPassword(UUID id, PasswordResetRequest request, AuthenticatedUser actor) {
        UserAccount user = userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User was not found"));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setSessionVersion(user.getSessionVersion() + 1);
        userAccountRepository.save(user);
        auditService.record(actor, "RESET_PASSWORD", "USER", user.getId(), "Password reset for " + user.getUsername());
    }
}
