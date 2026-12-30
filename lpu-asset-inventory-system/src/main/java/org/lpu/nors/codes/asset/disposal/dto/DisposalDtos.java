package org.lpu.nors.codes.asset.disposal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.lpu.nors.codes.asset.disposal.model.DisposalMethod;
import org.lpu.nors.codes.asset.disposal.model.DisposalRequest;
import org.lpu.nors.codes.asset.disposal.model.DisposalStatus;

public final class DisposalDtos {

    private DisposalDtos() {
    }

    public record DisposalRequestBody(
            @NotBlank @Size(max = 500) String reason,
            DisposalMethod method
    ) {
    }

    public record DisposalReviewRequest(@Size(max = 500) String notes) {
    }

    public record DisposalResponse(
            UUID id,
            UUID assetId,
            String assetTag,
            String reason,
            DisposalMethod method,
            DisposalStatus status,
            String requestedBy,
            Instant requestedAt,
            String reviewedBy,
            Instant reviewedAt,
            Instant completedAt,
            String reviewNotes
    ) {
        public static DisposalResponse from(DisposalRequest request) {
            return new DisposalResponse(
                    request.getId(),
                    request.getAsset().getId(),
                    request.getAsset().getAssetTag(),
                    request.getReason(),
                    request.getMethod(),
                    request.getStatus(),
                    request.getRequestedBy().getUsername(),
                    request.getRequestedAt(),
                    request.getReviewedBy() == null ? null : request.getReviewedBy().getUsername(),
                    request.getReviewedAt(),
                    request.getCompletedAt(),
                    request.getReviewNotes()
            );
        }
    }
}
