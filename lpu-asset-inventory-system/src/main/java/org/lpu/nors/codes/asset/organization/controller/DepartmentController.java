package org.lpu.nors.codes.asset.organization.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.organization.dto.DepartmentDtos.DepartmentRequest;
import org.lpu.nors.codes.asset.organization.dto.DepartmentDtos.DepartmentResponse;
import org.lpu.nors.codes.asset.organization.dto.DepartmentDtos.DepartmentUpdateRequest;
import org.lpu.nors.codes.asset.organization.service.DepartmentService;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/departments")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping
    public List<DepartmentResponse> list() {
        return departmentService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponse create(@Valid @RequestBody DepartmentRequest request) {
        return departmentService.create(request, CurrentUser.require());
    }

    @PatchMapping("/{id}")
    public DepartmentResponse update(@PathVariable UUID id, @Valid @RequestBody DepartmentUpdateRequest request) {
        return departmentService.update(id, request, CurrentUser.require());
    }
}
