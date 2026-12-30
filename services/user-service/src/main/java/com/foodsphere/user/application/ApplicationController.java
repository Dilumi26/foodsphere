package com.foodsphere.user.application;

import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.ApplicationType;
import com.foodsphere.user.common.CurrentUser;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * An admin lists, approves and rejects applications (FR-ADM-01, agreement §4).
 *
 * <p>{@code @PreAuthorize} is on the class, so an endpoint added here later is admin-only too.
 */
@RestController
@RequestMapping("/api/v1/users/applications")
@PreAuthorize("hasRole('ADMIN')")
public class ApplicationController {

    private final ApplicationQueryService queries;
    private final ApplicationReviewService reviews;

    public ApplicationController(ApplicationQueryService queries, ApplicationReviewService reviews) {
        this.queries = queries;
        this.reviews = reviews;
    }

    /** Both filters are optional. The longest-waiting application comes first unless {@code sort} says otherwise. */
    @GetMapping
    public PagedModel<ApplicationSummary> list(@RequestParam(required = false) ApplicationStatus status,
                                               @RequestParam(required = false) ApplicationType type,
                                               @PageableDefault(size = 20, sort = "submittedAt") Pageable page) {
        return new PagedModel<>(queries.list(status, type, page));
    }

    /** {@code 200} with the approved application; {@code 404} or {@code 409 CONFLICT} otherwise. */
    @PostMapping("/{id}/approve")
    public ApplicationSummary approve(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser admin) {
        reviews.approve(id, admin.id());
        return queries.get(id);
    }

    /** {@code 200} with the rejected application; {@code 400}, {@code 404} or {@code 409 CONFLICT} otherwise. */
    @PostMapping("/{id}/reject")
    public ApplicationSummary reject(@PathVariable UUID id, @Valid @RequestBody RejectRequest request,
                                     @AuthenticationPrincipal CurrentUser admin) {
        reviews.reject(id, admin.id(), request);
        return queries.get(id);
    }
}
