package com.foodsphere.user.application;

import com.foodsphere.user.account.Application;
import com.foodsphere.user.account.ApplicationRepository;
import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.ApplicationType;
import com.foodsphere.user.account.DriverProfile;
import com.foodsphere.user.account.DriverProfileRepository;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.account.UserSummary;
import com.foodsphere.user.common.NotFoundException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads applications for the admin (FR-ADM-01). Changing them is {@link ApplicationReviewService}.
 *
 * <p>Like that class, it does not check who is calling: the controller allows only {@code ADMIN}.
 */
@Service
@Transactional(readOnly = true)
public class ApplicationQueryService {

    private static final Set<String> SORTABLE = Set.of("submittedAt", "reviewedAt");

    private final ApplicationRepository applications;
    private final UserRepository users;
    private final DriverProfileRepository driverProfiles;

    public ApplicationQueryService(ApplicationRepository applications, UserRepository users,
                                   DriverProfileRepository driverProfiles) {
        this.applications = applications;
        this.users = users;
        this.driverProfiles = driverProfiles;
    }

    /**
     * One page of applications.
     *
     * @param status only this status, or null for all
     * @param type   only this type, or null for all
     * @throws InvalidSortException if the page asks for a sort field that is not allowed
     */
    public Page<ApplicationSummary> list(ApplicationStatus status, ApplicationType type, Pageable page) {
        Set<ApplicationStatus> statuses = status == null ? EnumSet.allOf(ApplicationStatus.class) : EnumSet.of(status);
        Set<ApplicationType> types = type == null ? EnumSet.allOf(ApplicationType.class) : EnumSet.of(type);

        Page<Application> found = applications.findByStatusInAndTypeIn(statuses, types, withSafeSort(page));

        // Two extra queries for the whole page, not two for every row
        List<UUID> userIds = found.getContent().stream().map(Application::getUserId).toList();
        Map<UUID, User> applicants = users.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<UUID, DriverProfile> vehicles = driverProfiles.findAllById(userIds).stream()
                .collect(Collectors.toMap(DriverProfile::getUserId, Function.identity()));

        return found.map(application -> ApplicationSummary.from(application, UserSummary.from(
                applicants.get(application.getUserId()), vehicles.get(application.getUserId()))));
    }

    /** @throws NotFoundException if there is no such application */
    public ApplicationSummary get(UUID applicationId) {
        Application application = applications.findById(applicationId).orElseThrow(ApplicationQueryService::notFound);
        User applicant = users.findById(application.getUserId()).orElseThrow(ApplicationQueryService::notFound);
        DriverProfile vehicle = driverProfiles.findById(applicant.getId()).orElse(null);
        return ApplicationSummary.from(application, UserSummary.from(applicant, vehicle));
    }

    /**
     * Allows only known fields; any other name would fail inside the query as a 500. The id comes
     * last, so rows with the same time keep one order and no row is repeated or missed between pages.
     */
    private static Pageable withSafeSort(Pageable page) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order asked : page.getSort()) {
            if (!SORTABLE.contains(asked.getProperty())) {
                throw new InvalidSortException();
            }
            orders.add(new Sort.Order(asked.getDirection(), asked.getProperty()));
        }
        orders.add(Sort.Order.asc("id"));
        return PageRequest.of(page.getPageNumber(), page.getPageSize(), Sort.by(orders));
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Application not found.");
    }
}
