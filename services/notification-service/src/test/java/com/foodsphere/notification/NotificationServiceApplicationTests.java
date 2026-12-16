package com.foodsphere.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class NotificationServiceApplicationTests {

    @Autowired
    private HealthEndpoint healthEndpoint;

    @Test
    void startsAndReportsHealthy() {
        var health = healthEndpoint.health();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");
    }
}
