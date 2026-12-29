package org.lpu.nors.codes.asset.identity.service;

import java.time.Instant;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.config.JwtProperties;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.ChangePasswordRequest;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.LoginRequest;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.LoginResponse;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.PasswordChangeResponse;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final AuditService auditService;

    public AuthService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtProperties jwtProperties,
            AuditService auditService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.auditService = auditService;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String username = request.username().trim();
        UserAccount user = userAccountRepository.findByUsernameIgnoreCase(username).orElse(null);
        if (user == null || !user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditService.record(null, username, "LOGIN_FAILED", "USER", null, "Rejected sign-in");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        auditService.record(user.getId(), user.getUsername(), "LOGIN", "USER", user.getId(), "Signed in");
        return new LoginResponse(
                jwtService.generateToken(user),
                "Bearer",
                user.getUsername(),
                user.getRole().name(),
                jwtProperties.getExpirationMs()
        );
    }

    @Transactional
    public PasswordChangeResponse changePassword(AuthenticatedUser principal, ChangePasswordRequest request) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        UserAccount user = userAccountRepository.findById(principal.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a different password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setSessionVersion(user.getSessionVersion() + 1);
        user.setUpdatedAt(Instant.now());
        userAccountRepository.save(user);
        auditService.record(user.getId(), user.getUsername(), "CHANGE_PASSWORD", "USER", user.getId(), "Password changed");
        return new PasswordChangeResponse(
                jwtService.generateToken(user),
                "Bearer",
                jwtProperties.getExpirationMs()
        );
    }
}
