package org.lpu.nors.codes.asset.personnel.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.personnel.model.Personnel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PersonnelRepository extends JpaRepository<Personnel, UUID>, JpaSpecificationExecutor<Personnel> {

    Optional<Personnel> findByEmployeeNoIgnoreCase(String employeeNo);

    List<Personnel> findByDepartment_IdAndDeletedFalseOrderByNameAsc(UUID departmentId);

    Optional<Personnel> findBySourceId(Long sourceId);
}
