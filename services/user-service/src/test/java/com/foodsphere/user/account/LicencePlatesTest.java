package com.foodsphere.user.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LicencePlatesTest {

    @ParameterizedTest
    @CsvSource({
            "WP CAB-1234,   WP CAB-1234",
            "wp cab 1234,   WP CAB-1234",
            "WP-CAB-1234,   WP CAB-1234",
            "WPCAB1234,     WP CAB-1234",
            "'  WP CAB-1234 ', WP CAB-1234",
            "sp ka 9876,    SP KA-9876",
            "CAB-1234,      CAB-1234",
            "SPA1234,       SPA-1234",
            "19-1234,       19-1234",
            "3011234,       301-1234"
    })
    void everyWayOfTypingAPlateGivesOneStoredForm(String typed, String stored) {
        assertThat(LicencePlates.normalise(typed)).isEqualTo(stored);
        // Normalising twice changes nothing, and the result fits varchar(15)
        assertThat(LicencePlates.normalise(stored)).isEqualTo(stored);
        assertThat(stored).hasSizeLessThanOrEqualTo(15);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"CAB", "1234", "WP CAB-123", "WP CAB-12345", "WP  CAB-1234", "WP CABX-1234", "WP CAB_1234"})
    void anythingElseIsRefused(String typed) {
        assertThatIllegalArgumentException().isThrownBy(() -> LicencePlates.normalise(typed));
    }
}
