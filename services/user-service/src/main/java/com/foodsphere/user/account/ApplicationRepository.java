package com.foodsphere.user.account;

import java.util.Collection;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Search methods are added by the issue that needs them. */
public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    /** The admin's list (#37). To skip a filter, pass every value of that enum. */
    Page<Application> findByStatusInAndTypeIn(Collection<ApplicationStatus> statuses,
                                              Collection<ApplicationType> types, Pageable page);
}
