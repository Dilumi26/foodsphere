package com.foodsphere.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.TestcontainersConfig;
import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Application;
import com.foodsphere.user.account.ApplicationRepository;
import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.DriverProfile;
import com.foodsphere.user.account.DriverProfileRepository;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.account.VehicleType;
import com.foodsphere.user.jwt.JwtService;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Apply, review and sign in against a real PostgreSQL (Testcontainers).
 *
 * <p>Not {@code @Transactional}, unlike the other integration tests: these check what is committed
 * and what is rolled back, so every request needs its own real transaction.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfig.class)
class ApplicationIntegrationTest {

    private static final UUID ADMIN_ID = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private ApplicationRepository applications;
    @MockitoSpyBean   // the real repository; one test makes one check answer wrongly
    private DriverProfileRepository driverProfiles;
    @Autowired
    private ApplicationReviewService reviews;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private TransactionTemplate transaction;

    @AfterEach
    void deleteEverything() {
        users.deleteAll();   // the database deletes applications, profiles and tokens with them
    }

    private ResultActions send(String path, String json) throws Exception {
        return mvc.perform(post("/api/v1/auth" + path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions registerDriver(String name, String phone, String vehicle) throws Exception {
        return send("/register/driver", """
                {"fullName": "Test Driver", "email": "%s@example.com", "phone": "%s",
                 "password": "kandy2026", %s}""".formatted(name, phone, vehicle));
    }

    private static String car(String plate, String licenceNumber) {
        return "\"vehicleType\": \"CAR\", \"licencePlate\": \"%s\", \"licenceNumber\": \"%s\""
                .formatted(plate, licenceNumber);
    }

    private Application onlyApplication() {
        assertThat(applications.findAll()).hasSize(1);
        return applications.findAll().getFirst();
    }

    private AccountStatus statusInNewToken(String name) throws Exception {
        String body = send("/login", """
                {"email": "%s@example.com", "password": "kandy2026"}""".formatted(name))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return jwtService.verify(JsonPath.read(body, "$.accessToken")).status();
    }

    @Test
    void approvedDriverSignsInAsActive() throws Exception {
        registerDriver("sunil", "0777654321", car("wp cab 1234", "b1234567"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.driverProfile.licencePlate").value("WP CAB-1234"));
        assertThat(statusInNewToken("sunil")).isEqualTo(AccountStatus.PENDING_APPROVAL);

        reviews.approve(onlyApplication().getId(), ADMIN_ID);

        assertThat(statusInNewToken("sunil")).isEqualTo(AccountStatus.ACTIVE);
        var application = onlyApplication();
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(application.getReviewedBy()).isEqualTo(ADMIN_ID);
        assertThat(application.getReviewedAt()).isNotNull();
    }

    @Test
    void rejectedOwnerSignsInAsRejectedAndTheReasonIsStored() throws Exception {
        send("/register/restaurant-owner", """
                {"fullName": "Kamala Silva", "email": "kamala@example.com", "phone": "0771234567",
                 "password": "kandy2026", "restaurantName": "Kandy Kitchen"}""")
                .andExpect(status().isCreated());
        assertThat(onlyApplication().getRestaurantName()).isEqualTo("Kandy Kitchen");

        reviews.reject(onlyApplication().getId(), ADMIN_ID, new RejectRequest("No such address"));

        assertThat(statusInNewToken("kamala")).isEqualTo(AccountStatus.REJECTED);
        assertThat(onlyApplication().getStatus()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(onlyApplication().getReason()).isEqualTo("No such address");
    }

    @Test
    void twoAdminsAtTheSameMomentOnlyTheFirstCounts() throws Exception {
        registerDriver("sunil", "0777654321", car("WP CAB-1234", "B1234567"));
        UUID id = onlyApplication().getId();
        UUID slowAdmin = UUID.randomUUID();

        assertThatThrownBy(() -> transaction.executeWithoutResult(tx -> {
            // The slow admin's transaction reads the application while it is still PENDING...
            users.findById(applications.findById(id).orElseThrow().getUserId()).orElseThrow();
            // ...another admin approves it in a separate transaction (another thread)...
            CompletableFuture.runAsync(() -> reviews.approve(id, ADMIN_ID)).join();
            // ...and the slow one rejects, based on what it read
            reviews.reject(id, slowAdmin, new RejectRequest("Too slow"));
        })).isInstanceOf(OptimisticLockingFailureException.class);   // the error handler's 409 CONFLICT

        assertThat(onlyApplication().getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(onlyApplication().getReviewedBy()).isEqualTo(ADMIN_ID);
        assertThat(statusInNewToken("sunil")).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void duplicatePlateOrLicenceNumberIsRefusedAndLeavesNoAccountBehind() throws Exception {
        registerDriver("sunil", "0777654321", car("WP CAB-1234", "B1234567")).andExpect(status().isCreated());

        registerDriver("ruwan", "0777000001", car("wpcab1234", "B7654321"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("LICENCE_PLATE_TAKEN"));
        registerDriver("ruwan", "0777000001", car("WP CAB-9999", "b1234567"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("LICENCE_NUMBER_TAKEN"));

        assertThat(users.count()).isEqualTo(1);
        assertThat(applications.count()).isEqualTo(1);
    }

    @Test
    void simultaneousDuplicatesAreStoppedByTheDatabaseWithTheSame409() throws Exception {
        registerDriver("sunil", "0777654321", car("WP CAB-1234", "B1234567")).andExpect(status().isCreated());

        // As in a race: the check does not see the other driver yet, so the INSERT itself fails
        doReturn(false).when(driverProfiles).existsByLicencePlate("WP CAB-1234");
        registerDriver("ruwan", "0777000001", car("WP CAB-1234", "B7654321"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("LICENCE_PLATE_TAKEN"));

        doReturn(false).when(driverProfiles).existsByLicenceNumber("B1234567");
        registerDriver("ruwan", "0777000001", car("WP CAB-9999", "B1234567"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("LICENCE_NUMBER_TAKEN"));

        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void severalBicyclesWithoutPlatesAreFineButACarNeedsOne() throws Exception {
        registerDriver("sunil", "0777654321", "\"vehicleType\": \"BICYCLE\"").andExpect(status().isCreated());
        registerDriver("ruwan", "0777000001", "\"vehicleType\": \"BICYCLE\"").andExpect(status().isCreated());
        assertThat(driverProfiles.count()).isEqualTo(2);

        // The database holds the rule too, even if some later code skips the validation
        UUID userId = users.findByEmail("ruwan@example.com").orElseThrow().getId();
        assertThatThrownBy(() -> driverProfiles.saveAndFlush(
                new DriverProfile(userId, VehicleType.CAR, null, null)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("driver_profiles_licence_required");
    }

    @Test
    void adminListsFiltersAndReviewsOverHttp() throws Exception {
        registerDriver("sunil", "0777654321", car("WP CAB-1234", "B1234567")).andExpect(status().isCreated());
        send("/register/restaurant-owner", """
                {"fullName": "Kamala Silva", "email": "kamala@example.com", "phone": "0771234567",
                 "password": "kandy2026", "restaurantName": "Kandy Kitchen"}""")
                .andExpect(status().isCreated());
        String admin = "Bearer "
                + jwtService.createAccessToken(ADMIN_ID, Role.ADMIN, AccountStatus.ACTIVE).value();
        String path = "/api/v1/users/applications";

        // Oldest first, one per page
        mvc.perform(get(path + "?size=1").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].applicant.email").value("sunil@example.com"))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        String drivers = mvc.perform(get(path + "?status=PENDING&type=DRIVER").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].applicant.driverProfile.licencePlate").value("WP CAB-1234"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(drivers, "$.content[0].id");

        mvc.perform(post(path + "/" + id + "/approve").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedBy").value(ADMIN_ID.toString()))
                .andExpect(jsonPath("$.applicant.status").value("ACTIVE"));
        mvc.perform(post(path + "/" + id + "/approve").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));

        mvc.perform(get(path + "?status=PENDING").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].restaurantName").value("Kandy Kitchen"));
        assertThat(statusInNewToken("sunil")).isEqualTo(AccountStatus.ACTIVE);
    }
}
