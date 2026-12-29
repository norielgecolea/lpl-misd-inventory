package org.lpu.nors.codes.asset.recommendation.service;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.PageResponse;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
import org.lpu.nors.codes.asset.organization.service.DepartmentService;
import org.lpu.nors.codes.asset.personnel.model.Personnel;
import org.lpu.nors.codes.asset.personnel.repository.PersonnelRepository;
import org.lpu.nors.codes.asset.recommendation.dto.RecommendationDtos.RecommendationRequest;
import org.lpu.nors.codes.asset.recommendation.dto.RecommendationDtos.RecommendationResponse;
import org.lpu.nors.codes.asset.recommendation.model.Recommendation;
import org.lpu.nors.codes.asset.recommendation.model.RecommendationLine;
import org.lpu.nors.codes.asset.recommendation.model.RecommendationStatus;
import org.lpu.nors.codes.asset.recommendation.repository.RecommendationRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RecommendationService {

    private final RecommendationRepository recommendationRepository;
    private final AssetRepository assetRepository;
    private final PersonnelRepository personnelRepository;
    private final UserAccountRepository userAccountRepository;
    private final DepartmentService departmentService;
    private final AuditService auditService;
    private final RecommendationPdfWriter pdfWriter;
    private final EntityManager entityManager;
    private final String zone;

    public RecommendationService(
            RecommendationRepository recommendationRepository,
            AssetRepository assetRepository,
            PersonnelRepository personnelRepository,
            UserAccountRepository userAccountRepository,
            DepartmentService departmentService,
            AuditService auditService,
            RecommendationPdfWriter pdfWriter,
            EntityManager entityManager,
            @Value("${app.zone:Asia/Manila}") String zone
    ) {
        this.recommendationRepository = recommendationRepository;
        this.assetRepository = assetRepository;
        this.personnelRepository = personnelRepository;
        this.userAccountRepository = userAccountRepository;
        this.departmentService = departmentService;
        this.auditService = auditService;
        this.pdfWriter = pdfWriter;
        this.entityManager = entityManager;
        this.zone = zone;
    }

    @Transactional(readOnly = true)
    public PageResponse<RecommendationResponse> list(int page, int size) {
        int pageSize = Math.min(Math.max(size, 1), 200);
        int pageIndex = Math.max(page, 0);
        var result = recommendationRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(pageIndex, pageSize));
        return new PageResponse<>(
                result.getContent().stream().map(RecommendationResponse::from).toList(),
                result.getTotalElements(),
                pageIndex * pageSize,
                pageSize
        );
    }

    @Transactional(readOnly = true)
    public RecommendationResponse get(UUID id) {
        return RecommendationResponse.from(require(id));
    }

    @Transactional
    public RecommendationResponse create(RecommendationRequest request, AuthenticatedUser actor) {
        Recommendation recommendation = new Recommendation();
        recommendation.setRecommendationNo(nextNumber());
        recommendation.setStatus(RecommendationStatus.DRAFT);
        recommendation.setCreatedBy(requireUser(actor.getId()));
        applyHeader(recommendation, request);
        recommendationRepository.saveAndFlush(recommendation);
        replaceLines(recommendation, request);
        recommendationRepository.save(recommendation);
        auditService.record(actor, "CREATE_RECOMMENDATION", "RECOMMENDATION", recommendation.getId(),
                recommendation.getRecommendationNo());
        return RecommendationResponse.from(recommendation);
    }

    @Transactional
    public RecommendationResponse update(UUID id, RecommendationRequest request, AuthenticatedUser actor) {
        Recommendation recommendation = require(id);
        if (recommendation.getStatus() != RecommendationStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Issued recommendations cannot be changed");
        }
        applyHeader(recommendation, request);
        replaceLines(recommendation, request);
        recommendationRepository.save(recommendation);
        auditService.record(actor, "UPDATE_RECOMMENDATION", "RECOMMENDATION", recommendation.getId(),
                recommendation.getRecommendationNo());
        return RecommendationResponse.from(recommendation);
    }

    @Transactional
    public RecommendationResponse issue(UUID id, AuthenticatedUser actor) {
        Recommendation recommendation = require(id);
        if (recommendation.getStatus() != RecommendationStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This recommendation is already issued");
        }
        if (recommendation.getLines().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Add at least one asset before issuing");
        }
        recommendation.setStatus(RecommendationStatus.ISSUED);
        recommendation.setIssuedAt(Instant.now());
        recommendation.setIssuedBy(requireUser(actor.getId()));
        recommendationRepository.save(recommendation);
        auditService.record(actor, "ISSUE_RECOMMENDATION", "RECOMMENDATION", recommendation.getId(),
                recommendation.getRecommendationNo());
        return RecommendationResponse.from(recommendation);
    }

    @Transactional(readOnly = true)
    public byte[] pdf(UUID id) {
        return pdfWriter.render(require(id));
    }

    @Transactional(readOnly = true)
    public String filename(UUID id) {
        return require(id).getRecommendationNo() + ".pdf";
    }

    private void applyHeader(Recommendation recommendation, RecommendationRequest request) {
        recommendation.setDepartment(departmentService.requireActive(request.departmentId()));
        recommendation.setPurpose(request.purpose().trim());
        if (request.personnelId() == null) {
            recommendation.setPersonnel(null);
            return;
        }
        Personnel personnel = personnelRepository.findById(request.personnelId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Personnel record was not found"));
        if (!personnel.isActive() || personnel.isDeleted()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That employee is not available for a recommendation");
        }
        recommendation.setPersonnel(personnel);
    }

    private void replaceLines(Recommendation recommendation, RecommendationRequest request) {
        recommendation.getLines().clear();
        recommendationRepository.saveAndFlush(recommendation);
        Set<UUID> seen = new HashSet<>();
        int lineNo = 1;
        for (var lineRequest : request.lines()) {
            if (!seen.add(lineRequest.assetId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Each asset can appear only once on a recommendation");
            }
            Asset asset = assetRepository.findById(lineRequest.assetId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset was not found"));
            RecommendationLine line = new RecommendationLine();
            line.setRecommendation(recommendation);
            line.setAsset(asset);
            line.setLineNo(lineNo++);
            line.setRemarks(Texts.trimToNull(lineRequest.remarks()));
            recommendation.getLines().add(line);
        }
    }

    private String nextNumber() {
        Object value = entityManager.createNativeQuery("select nextval('recommendation_no_seq')").getSingleResult();
        long sequence = ((Number) value).longValue();
        int year = Year.now(ZoneId.of(zone)).getValue();
        return "REC-" + year + "-" + String.format("%05d", sequence);
    }

    private Recommendation require(UUID id) {
        return recommendationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recommendation was not found"));
    }

    private UserAccount requireUser(UUID id) {
        return userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }
}
