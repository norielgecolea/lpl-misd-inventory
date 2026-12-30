package org.lpu.nors.codes.asset.lifecycle.service;

import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
import org.lpu.nors.codes.asset.lifecycle.dto.LifecycleDtos.LifecycleEventResponse;
import org.lpu.nors.codes.asset.lifecycle.model.LifecycleEvent;
import org.lpu.nors.codes.asset.lifecycle.repository.LifecycleEventRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LifecycleService {

    private final LifecycleEventRepository lifecycleEventRepository;
    private final AssetRepository assetRepository;
    private final UserAccountRepository userAccountRepository;

    public LifecycleService(
            LifecycleEventRepository lifecycleEventRepository,
            AssetRepository assetRepository,
            UserAccountRepository userAccountRepository
    ) {
        this.lifecycleEventRepository = lifecycleEventRepository;
        this.assetRepository = assetRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Transactional(readOnly = true)
    public List<LifecycleEventResponse> timeline(UUID assetId) {
        if (!assetRepository.existsById(assetId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset was not found");
        }
        return lifecycleEventRepository.findForAsset(assetId).stream().map(LifecycleEventResponse::from).toList();
    }

    @Transactional
    public void record(
            Asset asset,
            AuthenticatedUser actor,
            String eventType,
            AssetStatus fromStatus,
            AssetStatus toStatus,
            String details
    ) {
        LifecycleEvent event = new LifecycleEvent();
        event.setAsset(asset);
        event.setEventType(eventType);
        event.setFromStatus(fromStatus == null ? null : fromStatus.name());
        event.setToStatus(toStatus == null ? null : toStatus.name());
        event.setDetails(details);
        if (actor != null) {
            UserAccount user = userAccountRepository.findById(actor.getId()).orElse(null);
            event.setActor(user);
        }
        lifecycleEventRepository.save(event);
    }
}
