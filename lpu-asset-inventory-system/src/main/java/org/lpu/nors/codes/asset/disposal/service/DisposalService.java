package org.lpu.nors.codes.asset.disposal.service;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.disposal.dto.DisposalDtos.DisposalRequestBody;
import org.lpu.nors.codes.asset.disposal.dto.DisposalDtos.DisposalResponse;
import org.lpu.nors.codes.asset.disposal.dto.DisposalDtos.DisposalReviewRequest;
import org.lpu.nors.codes.asset.disposal.model.DisposalMethod;
import org.lpu.nors.codes.asset.disposal.model.DisposalRequest;
import org.lpu.nors.codes.asset.disposal.model.DisposalStatus;
import org.lpu.nors.codes.asset.disposal.repository.DisposalRequestRepository;
import org.lpu.nors.codes.asset.identity.model.Role;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.service.AssetService;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DisposalService {

    private final DisposalRequestRepository disposalRequestRepository;
    private final AssetService assetService;
    private final UserAccountRepository userAccountRepository;
    private final AuditService auditService;

    public DisposalService(
            DisposalRequestRepository disposalRequestRepository,
            AssetService assetService,
            UserAccountRepository userAccountRepository,
            AuditService auditService
    ) {
        this.disposalRequestRepository = disposalRequestRepository;
        this.assetService = assetService;
        this.userAccountRepository = userAccountRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DisposalResponse> list() {
        return disposalRequestRepository.findAllDetailed().stream().map(DisposalResponse::from).toList();
    }

    @Transactional
    public DisposalResponse request(UUID assetId, DisposalRequestBody body, AuthenticatedUser actor) {
        Asset asset = assetService.require(assetId);
        if (asset.getStatus() == AssetStatus.DISPOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset is already disposed");
        }
        if (disposalRequestRepository.findFirstByAsset_IdAndStatusIn(
                assetId, EnumSet.of(DisposalStatus.REQUESTED, DisposalStatus.APPROVED)).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset already has an open disposal request");
        }
        UserAccount requester = requireUser(actor.getId());
        DisposalRequest request = new DisposalRequest();
        request.setAsset(asset);
        request.setReason(body.reason().trim());
        request.setMethod(body.method() == null ? DisposalMethod.SCRAP : body.method());
        request.setStatus(DisposalStatus.REQUESTED);
        request.setRequestedBy(requester);
        request.setRequestedAt(Instant.now());
        disposalRequestRepository.save(request);
        assetService.markPendingDisposal(asset, actor, request.getReason());
        auditService.record(actor, "REQUEST_DISPOSAL", "ASSET", asset.getId(), asset.getAssetTag());
        return DisposalResponse.from(request);
    }

    @Transactional
    public DisposalResponse approve(UUID id, DisposalReviewRequest review, AuthenticatedUser actor) {
        requireAdministrator(actor);
        DisposalRequest request = require(id);
        if (request.getStatus() != DisposalStatus.REQUESTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a requested disposal can be approved");
        }
        request.setStatus(DisposalStatus.APPROVED);
        request.setReviewedBy(requireUser(actor.getId()));
        request.setReviewedAt(Instant.now());
        request.setReviewNotes(review == null ? null : Texts.trimToNull(review.notes()));
        disposalRequestRepository.save(request);
        auditService.record(actor, "APPROVE_DISPOSAL", "ASSET", request.getAsset().getId(), request.getAsset().getAssetTag());
        return DisposalResponse.from(request);
    }

    @Transactional
    public DisposalResponse reject(UUID id, DisposalReviewRequest review, AuthenticatedUser actor) {
        requireAdministrator(actor);
        DisposalRequest request = require(id);
        if (request.getStatus() != DisposalStatus.REQUESTED && request.getStatus() != DisposalStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That disposal request cannot be rejected");
        }
        request.setStatus(DisposalStatus.REJECTED);
        request.setReviewedBy(requireUser(actor.getId()));
        request.setReviewedAt(Instant.now());
        request.setReviewNotes(review == null ? null : Texts.trimToNull(review.notes()));
        disposalRequestRepository.save(request);
        Asset asset = request.getAsset();
        if (asset.getStatus() == AssetStatus.PENDING_DISPOSAL) {
            assetService.restoreStatus(asset, AssetStatus.IN_STOCK, actor, "DISPOSAL_REJECTED", request.getReason());
        }
        auditService.record(actor, "REJECT_DISPOSAL", "ASSET", asset.getId(), asset.getAssetTag());
        return DisposalResponse.from(request);
    }

    @Transactional
    public DisposalResponse complete(UUID id, AuthenticatedUser actor) {
        requireAdministrator(actor);
        DisposalRequest request = require(id);
        if (request.getStatus() != DisposalStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Approve the disposal request before completing it");
        }
        request.setStatus(DisposalStatus.COMPLETED);
        request.setCompletedAt(Instant.now());
        disposalRequestRepository.save(request);
        assetService.markDisposed(request.getAsset(), actor, request.getReason());
        auditService.record(actor, "COMPLETE_DISPOSAL", "ASSET", request.getAsset().getId(), request.getAsset().getAssetTag());
        return DisposalResponse.from(request);
    }

    private DisposalRequest require(UUID id) {
        return disposalRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Disposal request was not found"));
    }

    private UserAccount requireUser(UUID id) {
        return userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    private static void requireAdministrator(AuthenticatedUser actor) {
        if (actor.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only a super administrator can review disposal");
        }
    }
}
