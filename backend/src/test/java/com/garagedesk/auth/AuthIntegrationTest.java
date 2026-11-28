package com.garagedesk.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.garagedesk.support.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AuthIntegrationTest extends IntegrationTest {

    @Test
    void apiRequiresABearerToken() throws Exception {
        mvc.perform(get("/api/customers")).andExpect(status().isUnauthorized());
        mvc.perform(auth(get("/api/customers"), "not-a-jwt")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginReturnsATokenThatIdentifiesTheUser() throws Exception {
        String token = tokenFor(Role.RECEPTION);

        mvc.perform(auth(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("RECEPTION"))
                .andExpect(jsonPath("$.email").value(org.hamcrest.Matchers.startsWith("reception")));
    }

    @Test
    void wrongPasswordAndUnknownUserGetTheSameAnswer() throws Exception {
        tokenFor(Role.ADMIN);
        for (var credentials : new Map[] {
                Map.of("email", "admin1@test.garagedesk.dev", "password", "wrong"),
                Map.of("email", "nobody@test.garagedesk.dev", "password", "wrong")}) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(credentials)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        }
    }

    @Test
    void rolesAreEnforcedPerEndpoint() throws Exception {
        String mechanic = tokenFor(Role.MECHANIC);

        mvc.perform(auth(get("/api/customers"), mechanic)).andExpect(status().isOk());
        mvc.perform(withJson(post("/api/customers"), mechanic, Map.of("fullName", "X", "phone", "600000000")))
                .andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/invoices"), mechanic)).andExpect(status().isForbidden());
    }

    @Test
    void healthAndOpenApiArePublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("GarageDesk API"));
    }
}
