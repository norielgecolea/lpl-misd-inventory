package org.lpu.nors.codes.asset.organization.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.lpu.nors.codes.asset.organization.model.Department;

public final class DepartmentDtos {

    private DepartmentDtos() {
    }

    public record DepartmentRequest(
            @NotBlank @Size(max = 40) String code,
            @NotBlank @Size(max = 200) String name
    ) {
    }

    public record DepartmentUpdateRequest(
            @NotBlank @Size(max = 200) String name,
            boolean active
    ) {
    }

    public record DepartmentResponse(
            UUID id,
            String code,
            String name,
            String source,
            boolean active
    ) {
        public static DepartmentResponse from(Department department) {
            return new DepartmentResponse(
                    department.getId(),
                    department.getCode(),
                    department.getName(),
                    department.getSource().name(),
                    department.isActive()
            );
        }
    }
}
