package org.lpu.nors.codes.asset.personnel.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.personnel.model.Personnel;

public final class PersonnelDtos {

    private PersonnelDtos() {
    }

    public record PersonnelRequest(
            @NotBlank @Size(max = 50) String employeeNo,
            @NotBlank @Size(max = 200) String name,
            @Email @Size(max = 255) String lpuEmail,
            @Size(max = 150) String position,
            UUID departmentId,
            boolean active
    ) {
    }

    public record PersonnelResponse(
            UUID id,
            String employeeNo,
            Long sourceId,
            String name,
            String lpuEmail,
            String position,
            UUID departmentId,
            String departmentName,
            String source,
            boolean hrAuthoritative,
            boolean active,
            boolean deleted,
            Instant updatedAt
    ) {
        public static PersonnelResponse from(Personnel personnel) {
            var department = personnel.getDepartment();
            return new PersonnelResponse(
                    personnel.getId(),
                    personnel.getEmployeeNo(),
                    personnel.getSourceId(),
                    personnel.getName(),
                    personnel.getLpuEmail(),
                    personnel.getPosition(),
                    department == null ? null : department.getId(),
                    department == null ? null : department.getName(),
                    personnel.getSource().name(),
                    personnel.isHrAuthoritative(),
                    personnel.isActive(),
                    personnel.isDeleted(),
                    personnel.getUpdatedAt()
            );
        }
    }

    public record DirectoryEmployeeResponse(
            long sourceId,
            String employeeNo,
            String name,
            String lpuEmail,
            String department,
            String position
    ) {
    }

    public record PersonnelImportResponse(int created, int updated, int duplicates, List<String> messages) {
    }

    public record PersonnelSyncResponse(
            int employeesApplied,
            int deletionsApplied,
            int skipped,
            int departmentsSynced,
            String employeeCursor,
            String deletionCursor
    ) {
    }
}
