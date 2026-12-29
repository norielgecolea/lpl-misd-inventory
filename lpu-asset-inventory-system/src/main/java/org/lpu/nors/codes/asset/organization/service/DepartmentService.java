package org.lpu.nors.codes.asset.organization.service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.organization.dto.DepartmentDtos.DepartmentRequest;
import org.lpu.nors.codes.asset.organization.dto.DepartmentDtos.DepartmentResponse;
import org.lpu.nors.codes.asset.organization.dto.DepartmentDtos.DepartmentUpdateRequest;
import org.lpu.nors.codes.asset.organization.model.Department;
import org.lpu.nors.codes.asset.organization.model.RecordSource;
import org.lpu.nors.codes.asset.organization.repository.DepartmentRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final AuditService auditService;

    public DepartmentService(DepartmentRepository departmentRepository, AuditService auditService) {
        this.departmentRepository = departmentRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> list() {
        return departmentRepository.findAllByOrderByNameAsc().stream().map(DepartmentResponse::from).toList();
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request, AuthenticatedUser actor) {
        String code = normalizeCode(request.code());
        String name = request.name().trim();
        ensureAvailable(code, name, null);
        Department department = new Department();
        department.setCode(code);
        department.setName(name);
        department.setSource(RecordSource.LOCAL);
        department.setActive(true);
        departmentRepository.save(department);
        auditService.record(actor, "CREATE_DEPARTMENT", "DEPARTMENT", department.getId(), code + " " + name);
        return DepartmentResponse.from(department);
    }

    @Transactional
    public DepartmentResponse update(UUID id, DepartmentUpdateRequest request, AuthenticatedUser actor) {
        Department department = require(id);
        if (department.getSource() != RecordSource.LOCAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Directory and imported departments are synchronized and cannot be edited here");
        }
        String name = request.name().trim();
        ensureAvailable(department.getCode(), name, department.getId());
        department.setName(name);
        department.setActive(request.active());
        departmentRepository.save(department);
        auditService.record(actor, "UPDATE_DEPARTMENT", "DEPARTMENT", department.getId(),
                department.getCode() + " active=" + department.isActive());
        return DepartmentResponse.from(department);
    }

    @Transactional
    public Department findOrCreateByName(String rawName, RecordSource source) {
        String name = Texts.trimToNull(rawName);
        if (name == null) {
            return null;
        }
        if (name.length() > 200) {
            name = name.substring(0, 200);
        }
        Department existing = departmentRepository.findByNameIgnoreCase(name).orElse(null);
        if (existing != null) {
            return existing;
        }
        String code = codeFromName(name);
        String candidate = code;
        int suffix = 2;
        while (departmentRepository.findByCodeIgnoreCase(candidate).isPresent()) {
            String tail = "-" + suffix++;
            candidate = code.substring(0, Math.min(code.length(), 40 - tail.length())) + tail;
        }
        Department department = new Department();
        department.setCode(candidate);
        department.setName(name);
        department.setSource(source);
        department.setActive(true);
        return departmentRepository.save(department);
    }

    @Transactional(readOnly = true)
    public Department requireActive(UUID id) {
        Department department = require(id);
        if (!department.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That department is inactive");
        }
        return department;
    }

    public Department require(UUID id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department was not found"));
    }

    private void ensureAvailable(String code, String name, UUID ignoreId) {
        departmentRepository.findByCodeIgnoreCase(code).ifPresent(found -> {
            if (ignoreId == null || !found.getId().equals(ignoreId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That department code is already in use");
            }
        });
        departmentRepository.findByNameIgnoreCase(name).ifPresent(found -> {
            if (ignoreId == null || !found.getId().equals(ignoreId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That department name is already in use");
            }
        });
    }

    static String normalizeCode(String raw) {
        String code = raw.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9][A-Z0-9-]{0,39}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Department code must use letters, numbers, and hyphens");
        }
        return code;
    }

    static String codeFromName(String name) {
        String code = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "-").replaceAll("^-|-$", "");
        if (code.isBlank()) {
            code = "DEPT";
        }
        return code.length() > 40 ? code.substring(0, 40) : code;
    }
}
