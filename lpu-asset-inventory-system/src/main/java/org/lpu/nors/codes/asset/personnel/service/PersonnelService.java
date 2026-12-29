package org.lpu.nors.codes.asset.personnel.service;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.lpu.nors.codes.asset.assignment.service.AssignmentService;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.PageResponse;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.organization.model.Department;
import org.lpu.nors.codes.asset.organization.model.RecordSource;
import org.lpu.nors.codes.asset.organization.service.DepartmentService;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.PersonnelImportResponse;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.PersonnelRequest;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.PersonnelResponse;
import org.lpu.nors.codes.asset.personnel.model.Personnel;
import org.lpu.nors.codes.asset.personnel.repository.PersonnelRepository;
import org.lpu.nors.codes.asset.personnel.service.PersonnelSpreadsheetParser.PersonnelRow;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PersonnelService {

    private final PersonnelRepository personnelRepository;
    private final DepartmentService departmentService;
    private final AssignmentService assignmentService;
    private final AuditService auditService;

    public PersonnelService(
            PersonnelRepository personnelRepository,
            DepartmentService departmentService,
            AssignmentService assignmentService,
            AuditService auditService
    ) {
        this.personnelRepository = personnelRepository;
        this.departmentService = departmentService;
        this.assignmentService = assignmentService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PersonnelResponse> list(String query, int page, int size) {
        int pageSize = Math.min(Math.max(size, 1), 500);
        int pageIndex = Math.max(page, 0);
        var result = personnelRepository.findAll(
                filter(query),
                PageRequest.of(pageIndex, pageSize, Sort.by("name").ascending())
        );
        return new PageResponse<>(
                result.getContent().stream().map(PersonnelResponse::from).toList(),
                result.getTotalElements(),
                pageIndex * pageSize,
                pageSize
        );
    }

    @Transactional
    public PersonnelResponse create(PersonnelRequest request, AuthenticatedUser actor) {
        String employeeNo = request.employeeNo().trim();
        if (personnelRepository.findByEmployeeNoIgnoreCase(employeeNo).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That employee ID already exists");
        }
        Personnel personnel = new Personnel();
        personnel.setEmployeeNo(employeeNo);
        personnel.setSource(RecordSource.LOCAL);
        personnel.setHrAuthoritative(false);
        personnel.setDeleted(false);
        applyLocal(personnel, request);
        personnelRepository.save(personnel);
        auditService.record(actor, "CREATE_PERSONNEL", "PERSONNEL", personnel.getId(), employeeNo);
        return PersonnelResponse.from(personnel);
    }

    @Transactional
    public PersonnelResponse update(UUID id, PersonnelRequest request, AuthenticatedUser actor) {
        Personnel personnel = personnelRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Personnel record was not found"));
        if (personnel.isHrAuthoritative()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Authoritative HR information cannot be edited in the inventory system");
        }
        String employeeNo = request.employeeNo().trim();
        personnelRepository.findByEmployeeNoIgnoreCase(employeeNo).ifPresent(found -> {
            if (!found.getId().equals(personnel.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That employee ID already exists");
            }
        });
        personnel.setEmployeeNo(employeeNo);
        boolean wasActive = personnel.isActive();
        applyLocal(personnel, request);
        personnelRepository.save(personnel);
        if (wasActive && !personnel.isActive()) {
            assignmentService.releaseActiveForPersonnel(personnel, actor, "Personnel record deactivated");
        }
        auditService.record(actor, "UPDATE_PERSONNEL", "PERSONNEL", personnel.getId(), employeeNo);
        return PersonnelResponse.from(personnel);
    }

    @Transactional
    public PersonnelImportResponse importFile(String filename, byte[] bytes, AuthenticatedUser actor) {
        List<PersonnelRow> rows = PersonnelSpreadsheetParser.parse(filename, bytes);
        int created = 0;
        int updated = 0;
        int duplicates = 0;
        List<String> messages = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (PersonnelRow row : rows) {
            String employeeNo = Texts.trimToNull(row.employeeNo());
            String name = Texts.trimToNull(row.name());
            if (employeeNo == null || name == null) {
                messages.add("Line " + row.line() + ": employee ID and name are required");
                continue;
            }
            if (employeeNo.length() > 50 || name.length() > 200) {
                messages.add("Line " + row.line() + ": employee ID or name is too long");
                continue;
            }
            if (!seen.add(employeeNo.toLowerCase(Locale.ROOT))) {
                duplicates++;
                messages.add("Line " + row.line() + ": duplicate employee ID " + employeeNo);
                continue;
            }
            Personnel existing = personnelRepository.findByEmployeeNoIgnoreCase(employeeNo).orElse(null);
            if (existing != null && !PersonnelImportPolicy.overwrites(existing.getSource())) {
                duplicates++;
                messages.add("Line " + row.line() + ": " + employeeNo + " already exists and was left unchanged");
                continue;
            }
            Personnel personnel = existing == null ? new Personnel() : existing;
            personnel.setEmployeeNo(employeeNo);
            personnel.setName(name);
            personnel.setLpuEmail(limit(Texts.trimToNull(row.email()), 255));
            personnel.setPosition(limit(Texts.trimToNull(row.position()), 150));
            personnel.setDepartment(departmentService.findOrCreateByName(row.department(), RecordSource.IMPORT));
            personnel.setSource(RecordSource.IMPORT);
            personnel.setHrAuthoritative(true);
            personnel.setDeleted(false);
            personnel.setActive(true);
            personnelRepository.save(personnel);
            if (existing == null) {
                created++;
            } else {
                updated++;
            }
        }
        auditService.record(actor, "IMPORT_PERSONNEL", "PERSONNEL", null,
                "created=" + created + " updated=" + updated + " duplicates=" + duplicates);
        return new PersonnelImportResponse(created, updated, duplicates, messages);
    }

    private void applyLocal(Personnel personnel, PersonnelRequest request) {
        personnel.setName(request.name().trim());
        personnel.setLpuEmail(Texts.trimToNull(request.lpuEmail()));
        personnel.setPosition(Texts.trimToNull(request.position()));
        personnel.setActive(request.active());
        if (request.departmentId() == null) {
            personnel.setDepartment(null);
        } else {
            personnel.setDepartment(departmentService.requireActive(request.departmentId()));
        }
    }

    private static String limit(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    private static Specification<Personnel> filter(String query) {
        return (root, criteria, builder) -> {
            String term = Texts.trimToNull(query);
            if (term == null) {
                return builder.conjunction();
            }
            String like = "%" + term.toLowerCase(Locale.ROOT) + "%";
            Predicate name = builder.like(builder.lower(root.get("name")), like);
            Predicate number = builder.like(builder.lower(root.get("employeeNo")), like);
            return builder.or(name, number);
        };
    }
}
