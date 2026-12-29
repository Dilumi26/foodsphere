package com.foodsphere.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Application;
import com.foodsphere.user.account.ApplicationRepository;
import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.ApplicationType;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.common.ConflictException;
import com.foodsphere.user.common.NotFoundException;
import jakarta.validation.Validation;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Approve and reject, with fake repositories (Mockito) and a fixed clock. */
@ExtendWith(MockitoExtension.class)
class ApplicationReviewServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");
    private static final UUID APPLICATION_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final RejectRequest REASON = new RejectRequest("  The licence photo is unreadable ");

    @Mock
    private ApplicationRepository applications;
    @Mock
    private UserRepository users;

    private ApplicationReviewService service;
    private final Application application = new Application(USER_ID, ApplicationType.DRIVER, null);

    @BeforeEach
    void setUp() {
        service = new ApplicationReviewService(applications, users, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private User applicantWith(AccountStatus status) {
        var user = new User("sunil@example.com", "+94777654321", "hash", "Sunil Fernando", Role.DRIVER, status);
        when(applications.findById(APPLICATION_ID)).thenReturn(Optional.of(application));
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void approvingActivatesTheAccountAndRecordsTheReview() {
        var user = applicantWith(AccountStatus.PENDING_APPROVAL);

        service.approve(APPLICATION_ID, ADMIN_ID);

        assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(application.getReviewedBy()).isEqualTo(ADMIN_ID);
        assertThat(application.getReviewedAt()).isEqualTo(NOW);
        assertThat(application.getReason()).isNull();
    }

    @Test
    void rejectingRejectsBothAndKeepsTheReason() {
        var user = applicantWith(AccountStatus.PENDING_APPROVAL);

        service.reject(APPLICATION_ID, ADMIN_ID, REASON);

        assertThat(user.getStatus()).isEqualTo(AccountStatus.REJECTED);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(application.getReason()).isEqualTo("The licence photo is unreadable");
        assertThat(application.getReviewedBy()).isEqualTo(ADMIN_ID);
        assertThat(application.getReviewedAt()).isEqualTo(NOW);
    }

    @Test
    void aSecondReviewIsAConflictAndChangesNothing() {
        var user = applicantWith(AccountStatus.PENDING_APPROVAL);
        service.approve(APPLICATION_ID, ADMIN_ID);

        assertThatThrownBy(() -> service.reject(APPLICATION_ID, UUID.randomUUID(), REASON))
                .isInstanceOf(ConflictException.class).hasMessage("This application was already reviewed.");
        assertThatThrownBy(() -> service.approve(APPLICATION_ID, UUID.randomUUID()))
                .isInstanceOf(ConflictException.class);
        assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(application.getReviewedBy()).isEqualTo(ADMIN_ID);
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = "PENDING_APPROVAL", mode = EnumSource.Mode.EXCLUDE)
    void anAccountThatIsNoLongerWaitingIsNotTouched(AccountStatus status) {
        var user = applicantWith(status);

        assertThatThrownBy(() -> service.approve(APPLICATION_ID, ADMIN_ID))
                .isInstanceOf(ConflictException.class);
        assertThat(user.getStatus()).isEqualTo(status);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.PENDING);
    }

    @Test
    void unknownApplicationIsNotFound() {
        when(applications.findById(APPLICATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(APPLICATION_ID, ADMIN_ID)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.reject(APPLICATION_ID, ADMIN_ID, REASON))
                .isInstanceOf(NotFoundException.class);
    }

    @ParameterizedTest(name = "{0} characters -> valid: {1}")
    @CsvSource({"0, false", "4, false", "5, true", "500, true", "501, false"})
    void reasonMustBe5To500Characters(int length, boolean valid) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            // The spaces around it do not count
            var problems = factory.getValidator().validate(new RejectRequest(" " + "a".repeat(length) + " "));
            assertThat(problems.isEmpty()).isEqualTo(valid);
        }
    }
}
