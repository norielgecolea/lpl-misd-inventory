package org.lpu.nors.codes.asset.disposal.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.disposal.dto.DisposalDtos.DisposalRequestBody;
import org.lpu.nors.codes.asset.disposal.dto.DisposalDtos.DisposalResponse;
import org.lpu.nors.codes.asset.disposal.dto.DisposalDtos.DisposalReviewRequest;
import org.lpu.nors.codes.asset.disposal.service.DisposalService;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DisposalController {

    private final DisposalService disposalService;

    public DisposalController(DisposalService disposalService) {
        this.disposalService = disposalService;
    }

    @GetMapping("/disposals")
    public List<DisposalResponse> list() {
        return disposalService.list();
    }

    @PostMapping("/assets/{assetId}/disposals")
    @ResponseStatus(HttpStatus.CREATED)
    public DisposalResponse request(@PathVariable UUID assetId, @Valid @RequestBody DisposalRequestBody body) {
        return disposalService.request(assetId, body, CurrentUser.require());
    }

    @PostMapping("/disposals/{id}/approve")
    public DisposalResponse approve(@PathVariable UUID id, @RequestBody(required = false) DisposalReviewRequest review) {
        return disposalService.approve(id, review, CurrentUser.require());
    }

    @PostMapping("/disposals/{id}/reject")
    public DisposalResponse reject(@PathVariable UUID id, @RequestBody(required = false) DisposalReviewRequest review) {
        return disposalService.reject(id, review, CurrentUser.require());
    }

    @PostMapping("/disposals/{id}/complete")
    public DisposalResponse complete(@PathVariable UUID id) {
        return disposalService.complete(id, CurrentUser.require());
    }
}
