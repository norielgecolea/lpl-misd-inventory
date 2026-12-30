package org.lpu.nors.codes.asset.report.service;

import java.time.LocalDate;
import java.util.List;
import org.lpu.nors.codes.asset.assignment.model.AssetAssignment;
import org.lpu.nors.codes.asset.assignment.repository.AssetAssignmentRepository;
import org.lpu.nors.codes.asset.disposal.model.DisposalRequest;
import org.lpu.nors.codes.asset.disposal.repository.DisposalRequestRepository;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
import org.lpu.nors.codes.asset.inventory.service.EndOfLife;
import org.lpu.nors.codes.asset.maintenance.model.MaintenanceRecord;
import org.lpu.nors.codes.asset.maintenance.repository.MaintenanceRecordRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReportService {

    private final AssetRepository assetRepository;
    private final AssetAssignmentRepository assignmentRepository;
    private final MaintenanceRecordRepository maintenanceRecordRepository;
    private final DisposalRequestRepository disposalRequestRepository;

    public ReportService(
            AssetRepository assetRepository,
            AssetAssignmentRepository assignmentRepository,
            MaintenanceRecordRepository maintenanceRecordRepository,
            DisposalRequestRepository disposalRequestRepository
    ) {
        this.assetRepository = assetRepository;
        this.assignmentRepository = assignmentRepository;
        this.maintenanceRecordRepository = maintenanceRecordRepository;
        this.disposalRequestRepository = disposalRequestRepository;
    }

    @Transactional(readOnly = true)
    public String csv(String name) {
        return switch (name) {
            case "inventory" -> inventory();
            case "accountability" -> accountability();
            case "eol" -> eol();
            case "warranty" -> warranty();
            case "maintenance" -> maintenance();
            case "disposal" -> disposal();
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown report");
        };
    }

    private String inventory() {
        StringBuilder csv = new StringBuilder("assetTag,type,description,department,location,status,acquiredOn,endOfLife,warrantyEnd,serialNumber\n");
        for (Asset asset : assetRepository.findAllForReport()) {
            csv.append(row(
                    asset.getAssetTag(),
                    asset.getAssetType().getName(),
                    asset.getDescription(),
                    asset.getDepartment().getName(),
                    asset.getLocation() == null ? "" : asset.getLocation().label(),
                    asset.getStatus().name(),
                    text(asset.getAcquiredOn()),
                    text(EndOfLife.date(asset)),
                    text(asset.getWarrantyEnd()),
                    nullToEmpty(asset.getSerialNumber())
            ));
        }
        return csv.toString();
    }

    private String accountability() {
        StringBuilder csv = new StringBuilder("assetTag,employeeNo,employeeName,department,assignedAt\n");
        List<Asset> assets = assetRepository.findAllForReport();
        for (Asset asset : assets) {
            assignmentRepository.findByAsset_IdAndReleasedAtIsNull(asset.getId()).ifPresent(assignment ->
                    csv.append(accountabilityRow(assignment)));
        }
        return csv.toString();
    }

    private String accountabilityRow(AssetAssignment assignment) {
        return row(
                assignment.getAsset().getAssetTag(),
                assignment.getPersonnel().getEmployeeNo(),
                assignment.getPersonnel().getName(),
                assignment.getAsset().getDepartment().getName(),
                assignment.getAssignedAt().toString()
        );
    }

    private String eol() {
        StringBuilder csv = new StringBuilder("assetTag,description,department,acquiredOn,endOfLife,past\n");
        LocalDate today = LocalDate.now();
        for (Asset asset : assetRepository.findActiveInventory(AssetStatus.DISPOSED)) {
            LocalDate end = EndOfLife.date(asset);
            if (end == null) {
                continue;
            }
            csv.append(row(
                    asset.getAssetTag(),
                    asset.getDescription(),
                    asset.getDepartment().getName(),
                    text(asset.getAcquiredOn()),
                    end.toString(),
                    Boolean.toString(!end.isAfter(today))
            ));
        }
        return csv.toString();
    }

    private String warranty() {
        StringBuilder csv = new StringBuilder("assetTag,description,department,warrantyStart,warrantyEnd\n");
        for (Asset asset : assetRepository.findActiveInventory(AssetStatus.DISPOSED)) {
            if (asset.getWarrantyEnd() == null) {
                continue;
            }
            csv.append(row(
                    asset.getAssetTag(),
                    asset.getDescription(),
                    asset.getDepartment().getName(),
                    text(asset.getWarrantyStart()),
                    text(asset.getWarrantyEnd())
            ));
        }
        return csv.toString();
    }

    private String maintenance() {
        StringBuilder csv = new StringBuilder("assetTag,kind,status,summary,vendor,cost,openedAt,closedAt\n");
        for (MaintenanceRecord record : maintenanceRecordRepository.findAllDetailed()) {
            csv.append(row(
                    record.getAsset().getAssetTag(),
                    record.getKind().name(),
                    record.getStatus().name(),
                    record.getSummary(),
                    nullToEmpty(record.getVendor()),
                    record.getCost() == null ? "" : record.getCost().toPlainString(),
                    record.getOpenedAt().toString(),
                    record.getClosedAt() == null ? "" : record.getClosedAt().toString()
            ));
        }
        return csv.toString();
    }

    private String disposal() {
        StringBuilder csv = new StringBuilder("assetTag,reason,method,status,requestedBy,requestedAt,completedAt\n");
        for (DisposalRequest request : disposalRequestRepository.findAllDetailed()) {
            csv.append(row(
                    request.getAsset().getAssetTag(),
                    request.getReason(),
                    request.getMethod().name(),
                    request.getStatus().name(),
                    request.getRequestedBy().getUsername(),
                    request.getRequestedAt().toString(),
                    request.getCompletedAt() == null ? "" : request.getCompletedAt().toString()
            ));
        }
        return csv.toString();
    }

    private static String row(String... values) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(escape(values[i]));
        }
        return line.append('\n').toString();
    }

    private static String escape(String value) {
        String text = value == null ? "" : value;
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }

    private static String text(LocalDate date) {
        return date == null ? "" : date.toString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
