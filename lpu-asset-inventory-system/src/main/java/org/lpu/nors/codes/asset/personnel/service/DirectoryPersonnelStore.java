package org.lpu.nors.codes.asset.personnel.service;

import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.organization.model.RecordSource;
import org.lpu.nors.codes.asset.organization.service.DepartmentService;
import org.lpu.nors.codes.asset.personnel.model.Personnel;
import org.lpu.nors.codes.asset.personnel.repository.PersonnelRepository;
import org.lpu.nors.codes.asset.personnel.service.RfidEmployeeDirectory.RfidEmployee;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Copies an RFID employee into the local personnel table at assignment time.
 * Later reads of assignment history use this copy and do not call the RFID database.
 */
@Service
public class DirectoryPersonnelStore {

    private final PersonnelRepository personnelRepository;
    private final DepartmentService departmentService;

    public DirectoryPersonnelStore(PersonnelRepository personnelRepository, DepartmentService departmentService) {
        this.personnelRepository = personnelRepository;
        this.departmentService = departmentService;
    }

    public Personnel remember(RfidEmployee employee) {
        String employeeNo = limit(Texts.trimToNull(employee.employeeNo()), 50);
        String name = limit(Texts.trimToNull(employee.name()), 200);
        if (employeeNo == null || name == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That employee record has no employee number or name");
        }
        Personnel bySource = personnelRepository.findBySourceId(employee.sourceId()).orElse(null);
        Personnel byNumber = personnelRepository.findByEmployeeNoIgnoreCase(employeeNo).orElse(null);
        if (bySource != null && byNumber != null && !bySource.getId().equals(byNumber.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "That employee number is already used by a different personnel record");
        }
        Personnel personnel = bySource != null ? bySource : byNumber;
        if (personnel == null) {
            personnel = new Personnel();
        }
        personnel.setEmployeeNo(employeeNo);
        personnel.setName(name);
        personnel.setLpuEmail(limit(Texts.trimToNull(employee.lpuEmail()), 255));
        personnel.setPosition(limit(Texts.trimToNull(employee.position()), 150));
        personnel.setDepartment(departmentService.findOrCreateByName(employee.department(), RecordSource.DIRECTORY));
        personnel.setSource(RecordSource.DIRECTORY);
        personnel.setHrAuthoritative(true);
        personnel.setSourceId(employee.sourceId());
        personnel.setDeleted(false);
        personnel.setActive(true);
        return personnelRepository.save(personnel);
    }

    private static String limit(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
