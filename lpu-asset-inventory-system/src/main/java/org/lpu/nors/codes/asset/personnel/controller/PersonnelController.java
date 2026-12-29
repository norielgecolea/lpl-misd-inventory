package org.lpu.nors.codes.asset.personnel.controller;

import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.common.PageResponse;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.DirectoryEmployeeResponse;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.PersonnelImportResponse;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.PersonnelRequest;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.PersonnelResponse;
import org.lpu.nors.codes.asset.personnel.dto.PersonnelDtos.PersonnelSyncResponse;
import org.lpu.nors.codes.asset.personnel.service.DirectorySyncService;
import org.lpu.nors.codes.asset.personnel.service.PersonnelService;
import org.lpu.nors.codes.asset.personnel.service.RfidEmployeeDirectory;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/personnel")
public class PersonnelController {

    private final PersonnelService personnelService;
    private final DirectorySyncService directorySyncService;
    private final RfidEmployeeDirectory rfidEmployeeDirectory;

    public PersonnelController(
            PersonnelService personnelService,
            DirectorySyncService directorySyncService,
            RfidEmployeeDirectory rfidEmployeeDirectory
    ) {
        this.personnelService = personnelService;
        this.directorySyncService = directorySyncService;
        this.rfidEmployeeDirectory = rfidEmployeeDirectory;
    }

    @GetMapping
    public PageResponse<PersonnelResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return personnelService.list(q, page, size);
    }

    @GetMapping("/directory")
    public List<DirectoryEmployeeResponse> directory(@RequestParam(required = false) String q) {
        return rfidEmployeeDirectory.search(q).stream()
                .map(employee -> new DirectoryEmployeeResponse(
                        employee.sourceId(),
                        employee.employeeNo(),
                        employee.name(),
                        employee.lpuEmail(),
                        employee.department(),
                        employee.position()
                ))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PersonnelResponse create(@Valid @RequestBody PersonnelRequest request) {
        return personnelService.create(request, CurrentUser.require());
    }

    @PatchMapping("/{id}")
    public PersonnelResponse update(@PathVariable UUID id, @Valid @RequestBody PersonnelRequest request) {
        return personnelService.update(id, request, CurrentUser.require());
    }

    @PostMapping("/import")
    public PersonnelImportResponse importFile(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a CSV or Excel file");
        }
        try {
            return personnelService.importFile(file.getOriginalFilename(), file.getBytes(), CurrentUser.require());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The file could not be read");
        }
    }

    @PostMapping("/sync")
    public PersonnelSyncResponse sync() {
        return directorySyncService.sync(CurrentUser.require());
    }
}
