package com.foodsphere.gateway.security;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * The token check with real HTTP requests: client → gateway → a small fake user-service that
 * remembers the headers it received, or that it received nothing.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewaySecurityTest {

    private static final String PROTECTED = "/api/v1/users/me";
    private static final String OTHER_SECRET = "another-secret-0123456789abcdefghijklmnop";

    private static final AtomicReference<Headers> received = new AtomicReference<>();
    private static final HttpServer userService = startUserService();

    @LocalServerPort
    private int port;
    @Autowired
    private JwtProperties properties;

    private WebTestClient client;

    private static HttpServer startUserService() {
        try {
            var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", request -> {
                received.set(request.getRequestHeaders());
                request.sendResponseHeaders(200, -1);
                request.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Where lb://user-service leads in this test: a fixed list instead of Eureka. */
    @DynamicPropertySource
    static void routes(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.user-service[0].uri",
                () -> "http://localhost:" + userService.getAddress().getPort());
    }

    @BeforeEach
    void setUp() {
        received.set(null);
        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @AfterAll
    static void stopUserService() {
        userService.stop(0);
    }

    /** A token like the ones user-service creates (agreement §5). */
    private String token(String secret, Consumer<JwtClaimsSet.Builder> changes) {
        var key = new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA256");
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("foodsphere-user-service")
                .subject(UUID.randomUUID().toString()).claim("role", "CUSTOMER").claim("status", "ACTIVE")
                .issuedAt(now).expiresAt(now.plusSeconds(900)).id(UUID.randomUUID().toString());
        changes.accept(claims);
        return NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build()
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

    private String validToken() {
        return token(properties.secret(), claims -> { });
    }

    private String expiredToken() {
        Instant past = Instant.now().minusSeconds(1000);
        return token(properties.secret(), claims -> claims.issuedAt(past).expiresAt(past.plusSeconds(900)));
    }

    private WebTestClient.ResponseSpec get(String path, String authorization) {
        return client.get().uri(path).headers(headers -> {
            if (authorization != null) {
                headers.set(HttpHeaders.AUTHORIZATION, authorization);
            }
        }).exchange();
    }

    private void assertRefused(WebTestClient.ResponseSpec response, String path) {
        response.expectStatus().isUnauthorized()
                .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .expectHeader().doesNotExist(HttpHeaders.SET_COOKIE)
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("UNAUTHENTICATED")
                .jsonPath("$.message").isEqualTo("Sign in to continue.")
                .jsonPath("$.path").isEqualTo(path)
                .jsonPath("$.timestamp").value(time -> assertThat(Instant.parse((String) time)).isNotNull())
                .jsonPath("$.details").isEmpty()
                .jsonPath("$.length()").isEqualTo(6);
        assertThat(received.get()).as("the request must not reach the service").isNull();
    }

    @Test
    void validTokenPassesAndTheHeaderArrivesUnchanged() {
        String authorization = "Bearer " + validToken();

        get(PROTECTED, authorization).expectStatus().isOk();

        assertThat(received.get().get(HttpHeaders.AUTHORIZATION)).containsExactly(authorization);
    }

    @ParameterizedTest
    @ValueSource(strings = {PROTECTED, "/api/v1/orders/1", "/api/v1/auth/logout", "/actuator/info", "/unknown"})
    void withoutATokenOnlyPublicPathsAreOpen(String path) {
        assertRefused(get(path, null), path);
    }

    @Test
    void expiredTokenIsRefused() {
        assertRefused(get(PROTECTED, "Bearer " + expiredToken()), PROTECTED);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRefused() {
        assertRefused(get(PROTECTED, "Bearer " + token(OTHER_SECRET, claims -> { })), PROTECTED);
    }

    @Test
    void changedPayloadIsRefused() {
        String[] parts = validToken().split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), UTF_8).replace("CUSTOMER", "ADMIN");
        String forged = parts[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(UTF_8)) + "." + parts[2];
        assertRefused(get(PROTECTED, "Bearer " + forged), PROTECTED);
    }

    @Test
    void unsignedTokenIsRefused() {
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes(UTF_8));
        assertRefused(get(PROTECTED, "Bearer " + header + "." + validToken().split("\\.")[1] + "."), PROTECTED);
    }

    @Test
    void wrongIssuerOrMissingExpiryIsRefused() {
        assertRefused(get(PROTECTED, "Bearer "
                + token(properties.secret(), claims -> claims.issuer("someone-else"))), PROTECTED);
        assertRefused(get(PROTECTED, "Bearer "
                + token(properties.secret(), claims -> claims.claims(all -> all.remove("exp")))), PROTECTED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer", "Bearer not-a-jwt", "Bearer a b c", "Basic bmltYWw6cGFzcw=="})
    void anythingElseInTheHeaderIsRefused(String authorization) {
        assertRefused(get(PROTECTED, authorization), PROTECTED);
    }

    @Test
    void authPathsAndHealthNeedNoToken() {
        client.post().uri("/api/v1/auth/login").exchange().expectStatus().isOk();
        client.post().uri("/api/v1/auth/register/driver").exchange().expectStatus().isOk();
        get("/actuator/health", null).expectStatus().isOk();
    }

    @Test
    void anExpiredTokenDoesNotBlockRefresh() {
        client.post().uri("/api/v1/auth/refresh")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken())
                .exchange().expectStatus().isOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/auth/../users/me", "/api/v1/auth/%2e%2e/users/me",
            "/api/v1/auth/..%2fusers/me", "/api/v1/auth//logout", "/api/v1/auth/logout;x=1"})
    void trickPathsNeverReachTheServiceWithoutAToken(String path) {
        int status = client.get().uri(URI.create("http://localhost:" + port + path)).exchange()
                .returnResult(Void.class).getStatus().value();

        assertThat(status).isIn(400, 401);
        assertThat(received.get()).isNull();
    }

    @Test
    void identityHeadersFromTheClientAreRemoved() {
        client.get().uri(PROTECTED)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken())
                .header("X-User-Id", "someone-else").header("x-user-role", "ADMIN")
                .header("X-Request-Id", "42")
                .exchange().expectStatus().isOk();

        assertThat(received.get()).doesNotContainKeys("X-user-id", "X-user-role");
        assertThat(received.get().getFirst("X-Request-Id")).isEqualTo("42");
    }
}
