package org.lpu.nors.codes.asset.recommendation.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.lpu.nors.codes.asset.common.PageResponse;
import org.lpu.nors.codes.asset.recommendation.dto.RecommendationDtos.RecommendationRequest;
import org.lpu.nors.codes.asset.recommendation.dto.RecommendationDtos.RecommendationResponse;
import org.lpu.nors.codes.asset.recommendation.service.RecommendationService;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping
    public PageResponse<RecommendationResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return recommendationService.list(page, size);
    }

    @GetMapping("/{id}")
    public RecommendationResponse get(@PathVariable UUID id) {
        return recommendationService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecommendationResponse create(@Valid @RequestBody RecommendationRequest request) {
        return recommendationService.create(request, CurrentUser.require());
    }

    @PatchMapping("/{id}")
    public RecommendationResponse update(@PathVariable UUID id, @Valid @RequestBody RecommendationRequest request) {
        return recommendationService.update(id, request, CurrentUser.require());
    }

    @PostMapping("/{id}/issue")
    public RecommendationResponse issue(@PathVariable UUID id) {
        return recommendationService.issue(id, CurrentUser.require());
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        byte[] body = recommendationService.pdf(id);
        String filename = recommendationService.filename(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(body);
    }
}
