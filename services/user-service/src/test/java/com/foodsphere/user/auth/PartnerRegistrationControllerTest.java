package com.foodsphere.user.auth;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.DriverDetails;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.UserSummary;
import com.foodsphere.user.account.VehicleType;
import com.foodsphere.user.common.ClockConfig;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** {@code /register/restaurant-owner} and {@code /register/driver} over HTTP; the service is a mock. */
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)   // security has its own tests (SecurityTest)
@Import(ClockConfig.class)
class PartnerRegistrationControllerTest {

    private static final UUID ID = UUID.fromString("3f6c0b9e-2d1a-4c55-9a51-6b1c2f7e8a10");

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private RegistrationService registrationService;
    @MockitoBean
    private LoginService loginService;

    private ResultActions register(String type, String extraFields) throws Exception {
        return mvc.perform(post("/api/v1/auth/register/" + type).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"fullName": "Sunil Fernando", "email": "sunil@example.com",
                         "phone": "0777654321", "password": "kandy2026"%s}""".formatted(extraFields)));
    }

    private static UserSummary summary(Role role, DriverDetails driver) {
        return new UserSummary(ID, "Sunil Fernando", "sunil@example.com", "+94777654321", role,
                AccountStatus.PENDING_APPROVAL, Instant.parse("2026-12-29T10:00:00Z"), driver);
    }

    @Test
    void ownerGets201WithAPendingAccountAndNoDriverProfile() throws Exception {
        when(registrationService.registerRestaurantOwner(any()))
                .thenReturn(summary(Role.RESTAURANT_OWNER, null));

        register("restaurant-owner", ", \"restaurantName\": \" Kandy Kitchen \"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("RESTAURANT_OWNER"))
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.length()").value(7));
        verify(registrationService).registerRestaurantOwner(new RegisterOwnerRequest("Sunil Fernando",
                "sunil@example.com", "0777654321", "kandy2026", "Kandy Kitchen"));
    }

    @Test
    void driverGets201WithTheDriverProfile() throws Exception {
        when(registrationService.registerDriver(any())).thenReturn(summary(Role.DRIVER,
                new DriverDetails(VehicleType.CAR, "WP CAB-1234", "B1234567")));

        register("driver", """
                , "vehicleType": "CAR", "licencePlate": "WP CAB-1234", "licenceNumber": "B1234567\"""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.driverProfile.vehicleType").value("CAR"))
                .andExpect(jsonPath("$.driverProfile.licencePlate").value("WP CAB-1234"))
                .andExpect(jsonPath("$.driverProfile.licenceNumber").value("B1234567"))
                .andExpect(jsonPath("$.length()").value(8));
    }

    /** Fails if someone adds a VehicleType but forgets the request's own list. */
    @ParameterizedTest
    @EnumSource(VehicleType.class)
    void everyVehicleTypeIsAccepted(VehicleType type) throws Exception {
        register("driver", """
                , "vehicleType": "%s", "licencePlate": "WP CAB-1234", "licenceNumber": "B1234567\""""
                .formatted(type)).andExpect(status().isCreated());
    }

    @Test
    void bicycleMayLeaveOutOrEmptyThePlateAndLicence() throws Exception {
        register("driver", ", \"vehicleType\": \"BICYCLE\"").andExpect(status().isCreated());
        register("driver", ", \"vehicleType\": \"BICYCLE\", \"licencePlate\": \"\", \"licenceNumber\": \" \"")
                .andExpect(status().isCreated());
    }

    @Test
    void anyOtherVehicleNeedsBothAndEachMissingFieldIsNamed() throws Exception {
        register("driver", ", \"vehicleType\": \"MOTORBIKE\", \"licencePlate\": \" \"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[*].field").value(contains("licenceNumber", "licencePlate")))
                .andExpect(jsonPath("$.details[*].message").value(contains("is required", "is required")));
        verifyNoInteractions(registrationService);
    }

    @ParameterizedTest(name = "{0} = \"{1}\"")
    @CsvSource(delimiter = '|', textBlock = """
            vehicleType   | LORRY       | must be MOTORBIKE, THREE_WHEELER, BICYCLE or CAR
            licencePlate  | HELLO       | must be a Sri Lankan number plate
            licenceNumber | B12         | must be 5 to 20 letters and digits
            licenceNumber | B12-34567   | must be 5 to 20 letters and digits
            """)
    void eachBrokenDriverRuleIsReportedOnItsField(String field, String value, String message) throws Exception {
        register("driver", ", \"vehicleType\": \"%s\", \"licencePlate\": \"%s\", \"licenceNumber\": \"%s\"".formatted(
                field.equals("vehicleType") ? value : "CAR",
                field.equals("licencePlate") ? value : "WP CAB-1234",
                field.equals("licenceNumber") ? value : "B1234567"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*].field").value(contains(field)))
                .andExpect(jsonPath("$.details[*].message").value(contains(message)));
        verifyNoInteractions(registrationService);
    }

    @Test
    void restaurantNameIsRequiredAndLimited() throws Exception {
        register("restaurant-owner", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*].field").value(contains("restaurantName")));
        register("restaurant-owner", ", \"restaurantName\": \"" + "a".repeat(121) + "\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].message").value("must be 2 to 120 characters"));
    }

    @ParameterizedTest
    @CsvSource({"restaurant-owner", "driver"})
    void sharedRulesApplyToBothRequests(String type) throws Exception {
        mvc.perform(post("/api/v1/auth/register/" + type).contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "N", "email": "nimal", "phone": "0112345678", "password": "short"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[?(@.field == 'fullName')].message").value(hasItem("must be 2 to 100 characters")))
                .andExpect(jsonPath("$.details[?(@.field == 'email')].message").value(hasItem("must be a valid email address")))
                .andExpect(jsonPath("$.details[?(@.field == 'phone')].message").value(hasItem("must be a Sri Lankan mobile number")))
                .andExpect(jsonPath("$.details[?(@.field == 'password')].message").value(hasItem("must be 8 to 72 characters")));
    }

    @Test
    void duplicatesGiveTheirOwn409Codes() throws Exception {
        String car = ", \"vehicleType\": \"CAR\", \"licencePlate\": \"WP CAB-1234\", \"licenceNumber\": \"B1234567\"";
        when(registrationService.registerDriver(any()))
                .thenThrow(new LicencePlateTakenException(), new LicenceNumberTakenException());

        register("driver", car).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("LICENCE_PLATE_TAKEN"));
        register("driver", car).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("LICENCE_NUMBER_TAKEN"));
    }
}
