package com.garagedesk.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garagedesk.auth.AppUser;
import com.garagedesk.auth.AppUserRepository;
import com.garagedesk.auth.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Base class for API tests: the real application against PostgreSQL in a container, the clock
 * pinned to Monday 23 November 2026 08:00 in Madrid, and helpers to log in as each role.
 * The container is shared by every test class (singleton pattern), so tests create their own data.
 * Without Docker (outside CI) these tests are skipped, see {@link DockerAvailableCondition}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(DockerAvailableCondition.class)
@ActiveProfiles("test")
@Import(IntegrationTest.TestBeans.class)
public abstract class IntegrationTest {

    public static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    public static final Instant NOW = Instant.parse("2026-11-23T07:00:00Z");
    protected static final String PASSWORD = "s3cret-pass";

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    private static final AtomicInteger UNIQUE = new AtomicInteger();

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @TestConfiguration
    static class TestBeans {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    protected static int unique() {
        return UNIQUE.incrementAndGet();
    }

    protected static Instant madrid(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(MADRID).toInstant();
    }

    /** Creates a user with the given role and returns a bearer token for it. */
    protected String tokenFor(Role role) throws Exception {
        String email = role.name().toLowerCase() + unique() + "@test.garagedesk.dev";
        users.save(new AppUser(email, passwordEncoder.encode(PASSWORD), "Test " + role, role));
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("accessToken").asText();
    }

    protected MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder request, String token,
                                                     Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    protected JsonNode read(String body) throws Exception {
        return json.readTree(body);
    }

    /** Creates a customer with one vehicle through the API and returns the vehicle id. */
    protected long createVehicle(String token) throws Exception {
        int n = unique();
        String customer = mvc.perform(withJson(post("/api/customers"), token,
                        Map.of("fullName", "Cliente " + n, "phone", "+34 600 000 " + String.format("%03d", n % 1000))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long customerId = read(customer).get("id").asLong();
        String plate = String.format("%04d", n % 10000) + "TST";
        String vehicle = mvc.perform(withJson(post("/api/customers/" + customerId + "/vehicles"), token,
                        Map.of("plate", plate, "make", "SEAT", "model", "León")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return read(vehicle).get("id").asLong();
    }
}
