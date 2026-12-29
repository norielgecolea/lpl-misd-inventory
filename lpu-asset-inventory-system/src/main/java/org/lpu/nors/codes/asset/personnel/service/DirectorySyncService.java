package org.lpu.nors.codes.asset.personnel.service;

import java.time.Instant;
import java.util.Optional;
import org.lpu.nors.codes.asset.assignment.service.AssignmentService;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.organization.model.RecordSource;
import org.lpu.nors.codes.asset.organization.repository.DepartmentRepository;
import org.lpu.nors.codes.asset.organization.service.DepartmentService;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.PersonnelSyncResponse;
import org.lpu.nors.codes.asset.personnel.model.DirectorySyncCursor;
import org.lpu.nors.codes.asset.personnel.model.Personnel;
import org.lpu.nors.codes.asset.personnel.repository.DirectorySyncCursorRepository;
import org.lpu.nors.codes.asset.personnel.repository.PersonnelRepository;
import org.lpu.nors.codes.asset.personnel.service.DirectoryClient.DirectoryDeletion;
import org.lpu.nors.codes.asset.personnel.service.DirectoryClient.DirectoryEmployee;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DirectorySyncService {

    private static final int MAX_PAGES = 200;

    private final DirectoryClient directoryClient;
    private final PersonnelRepository personnelRepository;
    private final DirectorySyncCursorRepository cursorRepository;
    private final DepartmentRepository departmentRepository;
    private final DepartmentService departmentService;
    private final AssignmentService assignmentService;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public DirectorySyncService(
            DirectoryClient directoryClient,
            PersonnelRepository personnelRepository,
            DirectorySyncCursorRepository cursorRepository,
            DepartmentRepository departmentRepository,
            DepartmentService departmentService,
            AssignmentService assignmentService,
            AuditService auditService,
            PlatformTransactionManager transactionManager
    ) {
        this.directoryClient = directoryClient;
        this.personnelRepository = personnelRepository;
        this.cursorRepository = cursorRepository;
        this.departmentRepository = departmentRepository;
        this.departmentService = departmentService;
        this.assignmentService = assignmentService;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public PersonnelSyncResponse sync(AuthenticatedUser actor) {
        if (!directoryClient.isConfigured()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Personnel directory API is not configured");
        }
        long departmentsBefore = departmentRepository.count();
        int[] employeesApplied = {0};
        int[] deletionsApplied = {0};
        int[] skipped = {0};
        String employeeCursor = pull("employees", employeesApplied, skipped, true, actor);
        String deletionCursor = pull("deletions", deletionsApplied, skipped, false, actor);
        int departmentsSynced = (int) (departmentRepository.count() - departmentsBefore);
        auditService.record(actor, "SYNC_PERSONNEL", "PERSONNEL", null,
                "employees=" + employeesApplied[0] + " deletions=" + deletionsApplied[0] + " skipped=" + skipped[0]);
        return new PersonnelSyncResponse(
                employeesApplied[0],
                deletionsApplied[0],
                skipped[0],
                departmentsSynced,
                employeeCursor,
                deletionCursor
        );
    }

    private String pull(String feed, int[] applied, int[] skipped, boolean employees, AuthenticatedUser actor) {
        String cursor = cursorRepository.findById(feed).map(DirectorySyncCursor::getCursorValue).orElse(null);
        for (int page = 0; page < MAX_PAGES; page++) {
            if (employees) {
                var batch = directoryClient.employees(cursor);
                if (batch.records().isEmpty()) {
                    break;
                }
                String next = batch.nextCursor();
                transactionTemplate.executeWithoutResult(status -> {
                    for (DirectoryEmployee record : batch.records()) {
                        if (applyEmployee(record, actor)) {
                            applied[0]++;
                        } else {
                            skipped[0]++;
                        }
                    }
                    if (next != null) {
                        saveCursor(feed, next);
                    }
                });
                cursor = next;
                if (!batch.hasMore() || next == null) {
                    break;
                }
            } else {
                var batch = directoryClient.deletions(cursor);
                if (batch.records().isEmpty()) {
                    break;
                }
                String next = batch.nextCursor();
                transactionTemplate.executeWithoutResult(status -> {
                    for (DirectoryDeletion record : batch.records()) {
                        if (applyDeletion(record, actor)) {
                            applied[0]++;
                        }
                    }
                    if (next != null) {
                        saveCursor(feed, next);
                    }
                });
                cursor = next;
                if (!batch.hasMore() || next == null) {
                    break;
                }
            }
        }
        return cursor;
    }

    private boolean applyEmployee(DirectoryEmployee record, AuthenticatedUser actor) {
        String employeeNo = Texts.trimToNull(record.employeeNo());
        String name = Texts.trimToNull(record.name());
        if (employeeNo == null || name == null) {
            return false;
        }
        Personnel bySource = record.sourceId() == null
                ? null
                : personnelRepository.findBySourceId(record.sourceId()).orElse(null);
        Personnel byNumber = personnelRepository.findByEmployeeNoIgnoreCase(employeeNo).orElse(null);
        if (bySource != null && byNumber != null && !bySource.getId().equals(byNumber.getId())) {
            return false;
        }
        Personnel personnel = bySource != null ? bySource : byNumber;
        if (personnel == null) {
            personnel = new Personnel();
        }
        boolean newlyDeleted = record.deleted() && !personnel.isDeleted();
        personnel.setEmployeeNo(limit(employeeNo, 50));
        personnel.setName(limit(name, 200));
        personnel.setLpuEmail(limit(Texts.trimToNull(record.lpuEmail()), 255));
        personnel.setPosition(limit(Texts.trimToNull(record.position()), 150));
        personnel.setDepartment(departmentService.findOrCreateByName(record.department(), RecordSource.DIRECTORY));
        personnel.setSource(RecordSource.DIRECTORY);
        personnel.setHrAuthoritative(true);
        personnel.setSourceId(record.sourceId());
        personnel.setDeleted(record.deleted());
        personnel.setActive(!record.deleted());
        personnelRepository.save(personnel);
        if (newlyDeleted) {
            assignmentService.releaseActiveForPersonnel(personnel, actor, "Personnel removed from directory");
        }
        return true;
    }

    private boolean applyDeletion(DirectoryDeletion record, AuthenticatedUser actor) {
        if (record.personType() == null || !record.personType().equalsIgnoreCase("EMPLOYEE")) {
            return false;
        }
        Optional<Personnel> found = record.sourceId() == null
                ? Optional.empty()
                : personnelRepository.findBySourceId(record.sourceId());
        if (found.isEmpty() && record.personNo() != null) {
            found = personnelRepository.findByEmployeeNoIgnoreCase(record.personNo());
        }
        if (found.isEmpty()) {
            return false;
        }
        Personnel personnel = found.get();
        if (personnel.isDeleted()) {
            return true;
        }
        personnel.setDeleted(true);
        personnel.setActive(false);
        personnel.setSource(RecordSource.DIRECTORY);
        personnel.setHrAuthoritative(true);
        personnelRepository.save(personnel);
        assignmentService.releaseActiveForPersonnel(personnel, actor, "Personnel removed from directory");
        return true;
    }

    private void saveCursor(String feed, String value) {
        DirectorySyncCursor cursor = cursorRepository.findById(feed).orElseGet(() -> {
            DirectorySyncCursor created = new DirectorySyncCursor();
            created.setFeed(feed);
            return created;
        });
        cursor.setCursorValue(value);
        cursor.setUpdatedAt(Instant.now());
        cursorRepository.save(cursor);
    }

    private static String limit(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
