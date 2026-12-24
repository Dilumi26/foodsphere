package com.foodsphere.user.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumbersTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "0771234567,    +94771234567",
            "+94771234567,  +94771234567",
            "'  0711234567 ', +94711234567"
    })
    void acceptedFormsAreStoredWithTheCountryCode(String typed, String stored) {
        assertThat(PhoneNumbers.normalise(typed)).isEqualTo(stored);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "077123456",       // one digit short
            "07712345678",     // one digit long
            "0112345678",      // landline, not mobile
            "94771234567",     // country code without +
            "+9477123456a",
            "077 123 4567"     // spaces inside
    })
    @NullSource
    void anythingElseIsRefused(String typed) {
        assertThatThrownBy(() -> PhoneNumbers.normalise(typed))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void bothFormsOfTheSameNumberGiveTheSameValue() {
        assertThat(PhoneNumbers.normalise("0771234567"))
                .isEqualTo(PhoneNumbers.normalise("+94771234567"));
    }
}
