package com.foodsphere.user.token;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Search methods are added by the issue that needs them. */
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {
}
