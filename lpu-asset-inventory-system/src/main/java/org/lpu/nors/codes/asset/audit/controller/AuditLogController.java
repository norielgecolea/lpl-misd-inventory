package org.lpu.nors.codes.asset.audit.controller;

import org.lpu.nors.codes.asset.audit.dto.AuditLogResponse;
import org.lpu.nors.codes.asset.audit.repository.AuditLogRepository;
import org.lpu.nors.codes.asset.common.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;

    public AuditLogController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    public PageResponse<AuditLogResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        int pageSize = Math.min(Math.max(size, 1), 500);
        int pageIndex = Math.max(page, 0);
        var result = auditLogRepository.findAllByOrderByOccurredAtDesc(PageRequest.of(pageIndex, pageSize));
        return new PageResponse<>(
                result.getContent().stream().map(AuditLogResponse::from).toList(),
                result.getTotalElements(),
                pageIndex * pageSize,
                pageSize
        );
    }
}
