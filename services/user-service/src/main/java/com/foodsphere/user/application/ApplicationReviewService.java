package com.foodsphere.user.application;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Application;
import com.foodsphere.user.account.ApplicationRepository;
import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.common.ConflictException;
import com.foodsphere.user.common.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * An admin approves or rejects an application (FR-ADM-01).
 *
 * <p>The application and the account change in one transaction, so they can never disagree. When
 * two admins review the same application at the same moment, the {@code version} column of
 * {@code users} stops the second one, which becomes {@code 409 CONFLICT}.
 *
 * <p>This class does not check who is calling: the endpoints that use it must allow only
 * {@code ADMIN} (#38).
 */
@Service
public class ApplicationReviewService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationReviewService.class);

    private final ApplicationRepository applications;
    private final UserRepository users;
    private final Clock clock;

    public ApplicationReviewService(ApplicationRepository applications, UserRepository users, Clock clock) {
        this.applications = applications;
        this.users = users;
        this.clock = clock;
    }

    /**
     * The application becomes {@code APPROVED} and the account {@code ACTIVE}.
     *
     * @throws NotFoundException if there is no such application
     * @throws ConflictException if it was already reviewed, or the account is no longer waiting
     */
    @Transactional
    public void approve(UUID applicationId, UUID adminId) {
        Application application = pendingApplication(applicationId);
        User applicant = waitingApplicant(application);

        application.approve(adminId, Instant.now(clock));
        applicant.changeStatus(AccountStatus.ACTIVE);
        log.info("Admin {} approved application {}", adminId, applicationId);
    }

    /**
     * The application and the account both become {@code REJECTED}; the reason is kept for the
     * applicant to read.
     *
     * @throws NotFoundException if there is no such application
     * @throws ConflictException if it was already reviewed, or the account is no longer waiting
     */
    @Transactional
    public void reject(UUID applicationId, UUID adminId, RejectRequest request) {
        Application application = pendingApplication(applicationId);
        User applicant = waitingApplicant(application);

        application.reject(adminId, request.reason(), Instant.now(clock));
        applicant.changeStatus(AccountStatus.REJECTED);
        // The reason is about a person, so it stays out of the logs
        log.info("Admin {} rejected application {}", adminId, applicationId);
    }

    private Application pendingApplication(UUID id) {
        Application application = applications.findById(id)
                .orElseThrow(() -> new NotFoundException("Application not found."));
        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw new ConflictException("This application was already reviewed.");
        }
        return application;
    }

    /** Without this check, approving could bring back an account its owner has deleted meanwhile. */
    private User waitingApplicant(Application application) {
        User user = users.findById(application.getUserId())
                .orElseThrow(() -> new NotFoundException("Application not found."));
        if (user.getStatus() != AccountStatus.PENDING_APPROVAL) {
            throw new ConflictException("This account is no longer waiting for approval.");
        }
        return user;
    }
}
