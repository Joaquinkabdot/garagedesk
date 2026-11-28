package com.garagedesk.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.garagedesk.auth.Role;
import com.garagedesk.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AppointmentIntegrationTest extends IntegrationTest {

    private String reception;

    @BeforeEach
    void login() throws Exception {
        reception = tokenFor(Role.RECEPTION);
    }

    private Map<String, Object> booking(long vehicleId, String from, String to) {
        return Map.of("vehicleId", vehicleId, "startsAt", madrid(from).toString(), "endsAt", madrid(to).toString(),
                "serviceType", "OIL_SERVICE");
    }

    @Test
    void booksAnAppointmentAndListsItForThatDay() throws Exception {
        long vehicle = createVehicle(reception);

        mvc.perform(withJson(post("/api/appointments"), reception,
                        booking(vehicle, "2026-11-30T09:00", "2026-11-30T10:30")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.plate").exists());

        mvc.perform(auth(get("/api/appointments?from=2026-11-30&to=2026-11-30"), reception))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.vehicleId == " + vehicle + ")]").exists());
    }

    @Test
    void sameVehicleCannotBeInTwoPlacesAtOnce() throws Exception {
        long vehicle = createVehicle(reception);
        mvc.perform(withJson(post("/api/appointments"), reception, booking(vehicle, "2026-12-01T09:00", "2026-12-01T11:00")))
                .andExpect(status().isCreated());

        mvc.perform(withJson(post("/api/appointments"), reception, booking(vehicle, "2026-12-01T10:00", "2026-12-01T12:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("vehicle-double-booked"));
    }

    @Test
    void rejectsBookingsOutsideOpeningHoursWithAProblemDetail() throws Exception {
        long vehicle = createVehicle(reception);

        mvc.perform(withJson(post("/api/appointments"), reception, booking(vehicle, "2026-12-05T10:00", "2026-12-05T11:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("closed-day"))
                .andExpect(jsonPath("$.type").value("https://garagedesk.dev/problems/closed-day"));
    }

    @Test
    void concurrentBookingsNeverExceedTheNumberOfBays() throws Exception {
        // Default configuration: 3 bays. Eight receptionists try to book the same slot at once.
        List<Long> vehicles = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            vehicles.add(createVehicle(reception));
        }
        List<Callable<Integer>> attempts = vehicles.stream().<Callable<Integer>>map(v -> () -> mvc.perform(
                        withJson(post("/api/appointments"), reception, booking(v, "2026-12-02T15:00", "2026-12-02T16:00")))
                .andReturn().getResponse().getStatus()).toList();

        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> f : pool.invokeAll(attempts)) {
                statuses.add(f.get());
            }
        }

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(3);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(5);
    }

    @Test
    void statusMovesForwardOnlyAndCancelledJobsFreeTheirBay() throws Exception {
        long vehicle = createVehicle(reception);
        String body = mvc.perform(withJson(post("/api/appointments"), reception,
                        booking(vehicle, "2026-12-03T08:00", "2026-12-03T09:00")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = read(body).get("id").asLong();
        String mechanic = tokenFor(Role.MECHANIC);

        mvc.perform(withJson(patch("/api/appointments/" + id + "/status"), mechanic, Map.of("status", "COMPLETED")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("invalid-transition"));
        mvc.perform(withJson(patch("/api/appointments/" + id + "/status"), mechanic, Map.of("status", "CANCELLED")))
                .andExpect(status().isOk());

        // The cancelled slot can be booked again for the same vehicle.
        mvc.perform(withJson(post("/api/appointments"), reception, booking(vehicle, "2026-12-03T08:00", "2026-12-03T09:00")))
                .andExpect(status().isCreated());
    }

    @Test
    void validatesTheRequestBody() throws Exception {
        mvc.perform(withJson(post("/api/appointments"), reception, Map.of("serviceType", "BRAKES")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.vehicleId").exists())
                .andExpect(jsonPath("$.errors.startsAt").exists());
    }
}
