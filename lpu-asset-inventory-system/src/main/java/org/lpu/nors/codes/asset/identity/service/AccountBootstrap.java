package org.lpu.nors.codes.asset.identity.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lpu.nors.codes.asset.config.SeedProperties;
import org.lpu.nors.codes.asset.identity.model.Role;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(0)
public class AccountBootstrap implements ApplicationRunner {

    private static final Logger log = LogManager.getLogger(AccountBootstrap.class);

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SeedProperties seedProperties;

    public AccountBootstrap(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            SeedProperties seedProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedProperties = seedProperties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String username = seedProperties.getAdminUsername() == null ? "admin" : seedProperties.getAdminUsername().trim();
        if (userAccountRepository.existsByUsernameIgnoreCase(username)) {
            return;
        }
        UserAccount admin = new UserAccount();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(seedProperties.getAdminPassword()));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        userAccountRepository.save(admin);
        log.info("Created initial administrator account {}", username);
    }
}
