package com.foodsphere.user.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/**
 * One application to become a restaurant owner or driver (table {@code applications}, agreement §3).
 * Kept in the account package so that Ridmal's application package starts empty (issue #30).
 */
@Entity
@Table(name = "applications")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status;

    /** Required for restaurant-owner applications (V1 check constraint). */
    @Column(name = "restaurant_name", length = 120)
    private String restaurantName;

    /** Required when rejected (V1 check constraint). */
    @Column(length = 500)
    private String reason;

    /** The admin who approved or rejected it. */
    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @CreationTimestamp
    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected Application() {
        // for JPA
    }

    /** A new application starts as PENDING. */
    public Application(UUID userId, ApplicationType type, String restaurantName) {
        this.userId = userId;
        this.type = type;
        this.restaurantName = restaurantName;
        this.status = ApplicationStatus.PENDING;
    }

    /** Marks it approved. The caller checks first that it is still PENDING. */
    public void approve(UUID adminId, Instant when) {
        this.status = ApplicationStatus.APPROVED;
        this.reviewedBy = adminId;
        this.reviewedAt = when;
    }

    /** Marks it rejected, with the reason. The caller checks first that it is still PENDING. */
    public void reject(UUID adminId, String reason, Instant when) {
        this.status = ApplicationStatus.REJECTED;
        this.reason = reason;
        this.reviewedBy = adminId;
        this.reviewedAt = when;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public ApplicationType getType() {
        return type;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public String getReason() {
        return reason;
    }

    public UUID getReviewedBy() {
        return reviewedBy;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }
}
