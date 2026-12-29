package org.lpu.nors.codes.asset.identity.controller;

import jakarta.validation.Valid;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.ChangePasswordRequest;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.LoginRequest;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.LoginResponse;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.MeResponse;
import org.lpu.nors.codes.asset.identity.dto.AuthDtos.PasswordChangeResponse;
import org.lpu.nors.codes.asset.identity.service.AuthService;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/change-password")
    public ResponseEntity<PasswordChangeResponse> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(authService.changePassword(user, request));
    }

    @GetMapping("/me")
    public ResponseEntity<MeResponse> me(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(new MeResponse(user.getUsername(), user.getRole().name()));
    }
}
