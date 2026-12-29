package com.foodsphere.user.account;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DriverProfileRepository extends JpaRepository<DriverProfile, UUID> {

    boolean existsByLicencePlate(String licencePlate);

    boolean existsByLicenceNumber(String licenceNumber);
}
