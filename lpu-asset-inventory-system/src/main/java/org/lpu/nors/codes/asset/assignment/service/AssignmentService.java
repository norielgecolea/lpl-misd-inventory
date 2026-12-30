package org.lpu.nors.codes.asset.assignment.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.AssignAssetRequest;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.AssignmentResponse;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.DepartmentAccountability;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.EmployeeAccountability;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.HeldAsset;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.ReleaseAssignmentRequest;
import org.lpu.nors.codes.asset.assignment.model.AssetAssignment;
import org.lpu.nors.codes.asset.assignment.repository.AssetAssignmentRepository;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
import org.lpu.nors.codes.asset.organization.model.Department;
import org.lpu.nors.codes.asset.organization.service.DepartmentService;
import org.lpu.nors.codes.asset.personnel.model.Personnel;
import org.lpu.nors.codes.asset.personnel.repository.PersonnelRepository;
import org.lpu.nors.codes.asset.lifecycle.service.LifecycleService;
import org.lpu.nors.codes.asset.personnel.service.DirectoryPersonnelStore;
import org.lpu.nors.codes.asset.personnel.service.RfidEmployeeDirectory;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssignmentService {

    private final AssetAssignmentRepository assignmentRepository;
    private final AssetRepository assetRepository;
    private final PersonnelRepository personnelRepository;
    private final RfidEmployeeDirectory rfidEmployees;
    private final DirectoryPersonnelStore directoryPersonnel;
    private final UserAccountRepository userAccountRepository;
    private final AuditService auditService;
    private final DepartmentService departmentService;
    private final LifecycleService lifecycleService;

    public AssignmentService(
            AssetAssignmentRepository assignmentRepository,
            AssetRepository assetRepository,
            PersonnelRepository personnelRepository,
            RfidEmployeeDirectory rfidEmployees,
            DirectoryPersonnelStore directoryPersonnel,
            UserAccountRepository userAccountRepository,
            AuditService auditService,
            DepartmentService departmentService,
            LifecycleService lifecycleService
    ) {
        this.assignmentRepository = assignmentRepository;
        this.assetRepository = assetRepository;
        this.personnelRepository = personnelRepository;
        this.rfidEmployees = rfidEmployees;
        this.directoryPersonnel = directoryPersonnel;
        this.userAccountRepository = userAccountRepository;
        this.auditService = auditService;
        this.departmentService = departmentService;
        this.lifecycleService = lifecycleService;
    }

    @Transactional(readOnly = true)
    public EmployeeAccountability forEmployee(UUID personnelId) {
        Personnel personnel = personnelRepository.findById(personnelId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee was not found"));
        return accountability(personnel, assignmentRepository.findOpenForPersonnel(personnelId));
    }

    @Transactional(readOnly = true)
    public DepartmentAccountability forDepartment(UUID departmentId) {
        Department department = departmentService.require(departmentId);
        Map<UUID, Personnel> people = new LinkedHashMap<>();
        for (Personnel person : personnelRepository.findByDepartment_IdAndDeletedFalseOrderByNameAsc(departmentId)) {
            people.put(person.getId(), person);
        }
        Map<UUID, List<AssetAssignment>> open = new HashMap<>();
        for (AssetAssignment assignment : assignmentRepository.findOpenForDepartment(departmentId)) {
            people.putIfAbsent(assignment.getPersonnel().getId(), assignment.getPersonnel());
            open.computeIfAbsent(assignment.getPersonnel().getId(), ignored -> new ArrayList<>()).add(assignment);
        }
        List<EmployeeAccountability> employees = people.values().stream()
                .sorted(Comparator.comparing(Personnel::getName, String.CASE_INSENSITIVE_ORDER))
                .map(person -> accountability(person, open.getOrDefault(person.getId(), List.of())))
                .toList();
        return new DepartmentAccountability(department.getId(), department.getName(), employees);
    }

    @Transactional(readOnly = true)
    public List<AssignmentResponse> history(UUID assetId) {
        requireAsset(assetId);
        return assignmentRepository.findHistory(assetId).stream().map(AssignmentResponse::from).toList();
    }

    @Transactional
    public AssignmentResponse assign(UUID assetId, AssignAssetRequest request, AuthenticatedUser actor) {
        Asset asset = requireAsset(assetId);
        if (asset.getStatus().blocksAssignment()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset cannot be assigned in its current status");
        }
        Personnel personnel = resolvePersonnel(request);
        if (!personnel.isActive() || personnel.isDeleted()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That employee cannot take custody of an asset");
        }
        if (personnel.getDepartment() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "That employee has no department, so the asset department cannot be set");
        }
        UserAccount processor = requireUser(actor.getId());
        AssetAssignment current = assignmentRepository.findByAsset_IdAndReleasedAtIsNull(assetId).orElse(null);
        if (current != null) {
            if (current.getPersonnel().getId().equals(personnel.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This employee is already the active accountability");
            }
            close(current, processor, "Transferred");
            assignmentRepository.saveAndFlush(current);
        }
        asset.setDepartment(personnel.getDepartment());
        if (asset.getStatus() == AssetStatus.IN_STOCK) {
            asset.setStatus(AssetStatus.IN_SERVICE);
        }
        assetRepository.saveAndFlush(asset);
        AssetAssignment created = new AssetAssignment();
        created.setAsset(asset);
        created.setPersonnel(personnel);
        created.setAssignedBy(processor);
        created.setAssignedAt(Instant.now());
        assignmentRepository.saveAndFlush(created);
        String action = current == null ? "ASSIGN_ASSET" : "TRANSFER_ASSET";
        lifecycleService.record(asset, actor, current == null ? "ASSIGNED" : "TRANSFERRED",
                asset.getStatus(), asset.getStatus(),
                personnel.getEmployeeNo() + " " + personnel.getName());
        auditService.record(actor, action, "ASSET", asset.getId(),
                asset.getAssetTag() + " -> " + personnel.getEmployeeNo()
                        + " (" + personnel.getDepartment().getName() + ")"
                        + (Texts.trimToNull(request.remarks()) == null ? "" : " " + request.remarks().trim()));
        return AssignmentResponse.from(created);
    }

    @Transactional
    public AssignmentResponse release(UUID assignmentId, ReleaseAssignmentRequest request, AuthenticatedUser actor) {
        AssetAssignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment was not found"));
        if (assignment.getReleasedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That assignment is already closed");
        }
        UserAccount processor = requireUser(actor.getId());
        String reason = Texts.trimToNull(request == null ? null : request.reason());
        close(assignment, processor, reason == null ? "Released" : reason);
        assignmentRepository.saveAndFlush(assignment);
        lifecycleService.record(assignment.getAsset(), actor, "RELEASED",
                assignment.getAsset().getStatus(), assignment.getAsset().getStatus(),
                assignment.getPersonnel().getEmployeeNo());
        auditService.record(actor, "RELEASE_ASSET", "ASSET", assignment.getAsset().getId(),
                assignment.getAsset().getAssetTag() + " released from " + assignment.getPersonnel().getEmployeeNo());
        return AssignmentResponse.from(assignment);
    }

    @Transactional
    public void releaseActiveForAsset(Asset asset, AuthenticatedUser actor, String reason) {
        AssetAssignment current = assignmentRepository.findByAsset_IdAndReleasedAtIsNull(asset.getId()).orElse(null);
        if (current == null) {
            return;
        }
        close(current, requireUser(actor.getId()), reason);
        assignmentRepository.saveAndFlush(current);
        auditService.record(actor, "RELEASE_ASSET", "ASSET", asset.getId(),
                asset.getAssetTag() + " released from " + current.getPersonnel().getEmployeeNo());
    }

    @Transactional
    public void releaseActiveForPersonnel(Personnel personnel, AuthenticatedUser actor, String reason) {
        List<AssetAssignment> open = assignmentRepository.findByPersonnel_IdAndReleasedAtIsNull(personnel.getId());
        if (open.isEmpty()) {
            return;
        }
        UserAccount processor = requireUser(actor.getId());
        for (AssetAssignment assignment : open) {
            close(assignment, processor, reason);
            assignmentRepository.saveAndFlush(assignment);
            auditService.record(actor, "RELEASE_ASSET", "ASSET", assignment.getAsset().getId(),
                    assignment.getAsset().getAssetTag() + " released from " + personnel.getEmployeeNo());
        }
    }

    private static EmployeeAccountability accountability(Personnel personnel, List<AssetAssignment> assignments) {
        String department = personnel.getDepartment() == null ? null : personnel.getDepartment().getName();
        return new EmployeeAccountability(
                personnel.getId(),
                personnel.getEmployeeNo(),
                personnel.getName(),
                department,
                assignments.stream().map(HeldAsset::from).toList()
        );
    }

    private void close(AssetAssignment assignment, UserAccount processor, String reason) {
        assignment.setReleasedAt(Instant.now());
        assignment.setReleasedBy(processor);
        assignment.setReleaseReason(reason);
    }

    private Personnel resolvePersonnel(AssignAssetRequest request) {
        String employeeNo = Texts.trimToNull(request.employeeNo());
        if (employeeNo != null) {
            return directoryPersonnel.remember(rfidEmployees.requireActive(employeeNo));
        }
        if (request.personnelId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an employee");
        }
        return personnelRepository.findById(request.personnelId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Personnel record was not found"));
    }

    private Asset requireAsset(UUID assetId) {
        return assetRepository.findById(assetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset was not found"));
    }

    private UserAccount requireUser(UUID id) {
        return userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }
}
