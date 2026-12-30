package com.foodsphere.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.foodsphere.user.account.ApplicationRepository;
import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.ApplicationType;
import com.foodsphere.user.account.DriverProfileRepository;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.common.NotFoundException;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Filters and sorting, with fake repositories; the query itself runs in ApplicationIntegrationTest. */
@ExtendWith(MockitoExtension.class)
class ApplicationQueryServiceTest {

    @Mock
    private ApplicationRepository applications;
    @Mock
    private UserRepository users;
    @Mock
    private DriverProfileRepository driverProfiles;
    @InjectMocks
    private ApplicationQueryService service;

    @Test
    void noFilterMeansEveryValueAndTheIdBreaksTies() {
        when(applications.findByStatusInAndTypeIn(any(), any(), any())).thenReturn(Page.empty());

        service.list(null, null, PageRequest.of(2, 10, Sort.by(Sort.Order.desc("reviewedAt").ignoreCase())));

        // ignoreCase is dropped: lower-casing a time would fail in the database
        verify(applications).findByStatusInAndTypeIn(EnumSet.allOf(ApplicationStatus.class),
                EnumSet.allOf(ApplicationType.class),
                PageRequest.of(2, 10, Sort.by(Sort.Order.desc("reviewedAt"), Sort.Order.asc("id"))));
    }

    @Test
    void sortingByAnotherFieldIsRefused() {
        var page = PageRequest.of(0, 20, Sort.by("passwordHash"));

        assertThatThrownBy(() -> service.list(null, null, page))
                .isInstanceOfSatisfying(InvalidSortException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("VALIDATION_FAILED"));
        verifyNoInteractions(applications);
    }

    @Test
    void unknownApplicationIsNotFound() {
        UUID id = UUID.randomUUID();
        when(applications.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(NotFoundException.class);
    }
}
