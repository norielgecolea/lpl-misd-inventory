package org.lpu.nors.codes.asset.assignment.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.AssignAssetRequest;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.AssignmentResponse;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.DepartmentAccountability;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.EmployeeAccountability;
import org.lpu.nors.codes.asset.assignment.dto.AssignmentDtos.ReleaseAssignmentRequest;
import org.lpu.nors.codes.asset.assignment.service.AssignmentService;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssignmentController {

    private final AssignmentService assignmentService;

    public AssignmentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping("/api/personnel/{personnelId}/assignments")
    public EmployeeAccountability employee(@PathVariable UUID personnelId) {
        return assignmentService.forEmployee(personnelId);
    }

    @GetMapping("/api/departments/{departmentId}/accountability")
    public DepartmentAccountability department(@PathVariable UUID departmentId) {
        return assignmentService.forDepartment(departmentId);
    }

    @GetMapping("/api/assets/{assetId}/assignments")
    public List<AssignmentResponse> history(@PathVariable UUID assetId) {
        return assignmentService.history(assetId);
    }

    @PostMapping("/api/assets/{assetId}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse assign(@PathVariable UUID assetId, @Valid @RequestBody AssignAssetRequest request) {
        return assignmentService.assign(assetId, request, CurrentUser.require());
    }

    @PostMapping("/api/assignments/{assignmentId}/release")
    public AssignmentResponse release(
            @PathVariable UUID assignmentId,
            @RequestBody(required = false) ReleaseAssignmentRequest request
    ) {
        return assignmentService.release(assignmentId, request, CurrentUser.require());
    }
}
