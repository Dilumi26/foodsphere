package com.foodsphere.user.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.foodsphere.user.TestcontainersConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfig.class)
@Transactional   // each test's rows are rolled back, so tests never see each other's data
class UserRepositoryTest {

    @Autowired
    private UserRepository users;

    @Test
    void savesAndFindsUserByEmail() {
        var saved = users.save(new User("nimal@example.com", "+94771234567", "hash",
                "Nimal Perera", Role.CUSTOMER, AccountStatus.ACTIVE));

        var found = users.findByEmail("nimal@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(saved.getId());
        assertThat(found.get().getCreatedAt()).isNotNull();
    }

    @Test
    void activeUserWithoutPhoneIsRejectedByTheDatabase() {
        var noPhone = new User("kamala@example.com", null, "hash",
                "Kamala Silva", Role.CUSTOMER, AccountStatus.ACTIVE);

        assertThatThrownBy(() -> users.saveAndFlush(noPhone))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
