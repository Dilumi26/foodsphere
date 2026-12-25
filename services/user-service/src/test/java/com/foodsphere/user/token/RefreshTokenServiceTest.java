package com.foodsphere.user.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final UUID USER_ID = UUID.fromString("3f6c0b9e-2d1a-4c55-9a51-6b1c2f7e8a10");

    @Mock
    private RefreshTokenRepository repository;

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(repository, new RefreshTokenProperties(Duration.ofDays(7)),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private RefreshToken saved() {
        var captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void tokenIs64UrlSafeCharacters() {
        var issued = service.issue(USER_ID);

        assertThat(issued.value()).hasSize(64).matches("[A-Za-z0-9_-]{64}");
    }

    @Test
    void storesOnlyTheSha256HashNeverTheToken() {
        var issued = service.issue(USER_ID);

        var row = saved();
        assertThat(row.getTokenHash())
                .isEqualTo(RefreshTokenService.hash(issued.value()))
                .matches("[0-9a-f]{64}")
                .isNotEqualTo(issued.value());
        assertThat(row.getUserId()).isEqualTo(USER_ID);
    }

    @Test
    void expiresSevenDaysAfterIssue() {
        var issued = service.issue(USER_ID);

        assertThat(issued.expiresAt()).isEqualTo(Instant.parse("2026-12-31T10:00:00Z"));
        assertThat(saved().getExpiresAt()).isEqualTo(issued.expiresAt());
    }

    @Test
    void eachSignInStartsANewFamilyAndANewToken() {
        var first = service.issue(USER_ID);
        var second = service.issue(USER_ID);

        var captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository, times(2)).save(captor.capture());
        var rows = captor.getAllValues();
        assertThat(rows.get(0).getFamilyId()).isNotNull().isNotEqualTo(rows.get(1).getFamilyId());
        assertThat(first.value()).isNotEqualTo(second.value());
    }

    @Test
    void rotationCanKeepTheFamily() {
        var family = UUID.randomUUID();

        service.issue(USER_ID, family);

        assertThat(saved().getFamilyId()).isEqualTo(family);
    }

    @Test
    void hashIsStandardSha256InHex() {
        // Known test value for SHA-256("abc") (FIPS 180-2)
        assertThat(RefreshTokenService.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void toStringHidesTheToken() {
        var issued = service.issue(USER_ID);

        assertThat(issued.toString()).doesNotContain(issued.value()).contains("****");
    }

    @Test
    void zeroLifetimeIsRefusedAtStartUp() {
        assertThatThrownBy(() -> new RefreshTokenProperties(Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
