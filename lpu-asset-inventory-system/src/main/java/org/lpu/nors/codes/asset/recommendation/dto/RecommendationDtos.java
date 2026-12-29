package org.lpu.nors.codes.asset.recommendation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.recommendation.model.Recommendation;
import org.lpu.nors.codes.asset.recommendation.model.RecommendationLine;

public final class RecommendationDtos {

    private RecommendationDtos() {
    }

    public record RecommendationLineRequest(
            @NotNull UUID assetId,
            @Size(max = 300) String remarks
    ) {
    }

    public record RecommendationRequest(
            @NotNull UUID departmentId,
            UUID personnelId,
            @NotBlank @Size(max = 500) String purpose,
            @NotEmpty @Valid List<RecommendationLineRequest> lines
    ) {
    }

    public record RecommendationLineResponse(
            UUID id,
            int lineNo,
            UUID assetId,
            String assetTag,
            String category,
            String description,
            String remarks
    ) {
        public static RecommendationLineResponse from(RecommendationLine line) {
            return new RecommendationLineResponse(
                    line.getId(),
                    line.getLineNo(),
                    line.getAsset().getId(),
                    line.getAsset().getAssetTag(),
                    line.getAsset().getCategory().name(),
                    line.getAsset().getDescription(),
                    line.getRemarks()
            );
        }
    }

    public record RecommendationResponse(
            UUID id,
            String recommendationNo,
            UUID departmentId,
            String departmentName,
            UUID personnelId,
            String personnelName,
            String employeeNo,
            String purpose,
            String status,
            Instant issuedAt,
            String issuedBy,
            String createdBy,
            Instant createdAt,
            List<RecommendationLineResponse> lines
    ) {
        public static RecommendationResponse from(Recommendation recommendation) {
            var personnel = recommendation.getPersonnel();
            return new RecommendationResponse(
                    recommendation.getId(),
                    recommendation.getRecommendationNo(),
                    recommendation.getDepartment().getId(),
                    recommendation.getDepartment().getName(),
                    personnel == null ? null : personnel.getId(),
                    personnel == null ? null : personnel.getName(),
                    personnel == null ? null : personnel.getEmployeeNo(),
                    recommendation.getPurpose(),
                    recommendation.getStatus().name(),
                    recommendation.getIssuedAt(),
                    recommendation.getIssuedBy() == null ? null : recommendation.getIssuedBy().getUsername(),
                    recommendation.getCreatedBy().getUsername(),
                    recommendation.getCreatedAt(),
                    recommendation.getLines().stream().map(RecommendationLineResponse::from).toList()
            );
        }
    }
}
