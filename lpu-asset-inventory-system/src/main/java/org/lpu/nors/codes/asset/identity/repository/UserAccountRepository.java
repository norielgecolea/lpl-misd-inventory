package org.lpu.nors.codes.asset.identity.repository;

import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.identity.model.Role;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    long countByRoleAndActiveTrue(Role role);

    java.util.List<UserAccount> findByActiveTrue();
}
