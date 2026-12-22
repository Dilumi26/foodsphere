package com.foodsphere.user.account;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Search methods are added by the issue that needs them. */
public interface ApplicationRepository extends JpaRepository<Application, UUID> {
}
