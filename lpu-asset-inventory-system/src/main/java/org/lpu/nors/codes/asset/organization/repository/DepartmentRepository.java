package org.lpu.nors.codes.asset.organization.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.organization.model.Department;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {

    Optional<Department> findByCodeIgnoreCase(String code);

    Optional<Department> findByNameIgnoreCase(String name);

    List<Department> findAllByOrderByNameAsc();
}
