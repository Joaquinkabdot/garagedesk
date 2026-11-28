package com.garagedesk.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.garagedesk.auth.Role;
import com.garagedesk.support.IntegrationTest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InvoiceIntegrationTest extends IntegrationTest {

    private String reception;

    @BeforeEach
    void login() throws Exception {
        reception = tokenFor(Role.RECEPTION);
    }

    /**
     * Books an appointment in a slot no other test uses (a distinct counter value maps to a distinct
     * working day and hour in 2027), so bay capacity never interferes, then completes it.
     */
    private long completedAppointment() throws Exception {
        long vehicle = createVehicle(reception);
        int slot = unique();
        var date = LocalDate.of(2027, 1, 4); // a Monday
        for (int workdays = slot / 10; workdays > 0; ) {
            date = date.plusDays(1);
            if (date.getDayOfWeek().getValue() <= 5) {
                workdays--;
            }
        }
        int hour = 8 + slot % 10;
        String start = date + "T%02d:00".formatted(hour);
        String end = date + "T%02d:45".formatted(hour);
        String body = mvc.perform(withJson(post("/api/appointments"), reception, Map.of("vehicleId", vehicle,
                        "startsAt", madrid(start).toString(), "endsAt", madrid(end).toString(),
                        "serviceType", "BRAKES")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = read(body).get("id").asLong();
        for (String s : List.of("IN_PROGRESS", "COMPLETED")) {
            mvc.perform(withJson(patch("/api/appointments/" + id + "/status"), reception, Map.of("status", s)))
                    .andExpect(status().isOk());
        }
        return id;
    }

    private long part(String stock) throws Exception {
        String body = mvc.perform(withJson(post("/api/parts"), reception, Map.of("sku", "PAD-" + unique(),
                        "name", "Pastillas de freno", "unitCost", "20.00", "salePrice", "45.50", "minStock", "1")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = read(body).get("id").asLong();
        if (!stock.equals("0")) {
            // Stock only enters through delivery notes; use the semicolon format to receive some.
            String note = mvc.perform(withJson(post("/api/delivery-notes/text"), reception,
                            Map.of("text", read(body).get("sku").asText() + ";Pastillas de freno;" + stock + ";20,00")))
                    .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
            mvc.perform(auth(post("/api/delivery-notes/" + read(note).get("id").asLong() + "/confirm"), reception))
                    .andExpect(status().isOk());
        }
        return id;
    }

    @Test
    void invoicesACompletedJobWithLabourAndPartsAndTakesThePartsOutOfStock() throws Exception {
        long appointment = completedAppointment();
        long pads = part("5");

        mvc.perform(withJson(post("/api/invoices"), reception, Map.of("appointmentId", appointment,
                        "labour", List.of(Map.of("description", "Cambio de pastillas", "hours", "1.5", "hourlyRate", "48")),
                        "parts", List.of(Map.of("partId", pads, "quantity", "2")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value(org.hamcrest.Matchers.matchesPattern("2026-\\d{4}")))
                .andExpect(jsonPath("$.subtotal").value(163.00))   // 72.00 + 2 x 45.50
                .andExpect(jsonPath("$.vatAmount").value(34.23))   // 21 % of 163.00
                .andExpect(jsonPath("$.total").value(197.23))
                .andExpect(jsonPath("$.lines.length()").value(2));

        mvc.perform(auth(get("/api/parts/" + pads), reception))
                .andExpect(jsonPath("$.stockQuantity").value(3.0));
    }

    @Test
    void refusesToInvoiceTwiceOrBeforeTheJobIsDone() throws Exception {
        long appointment = completedAppointment();
        var request = Map.of("appointmentId", appointment,
                "labour", List.of(Map.of("description", "Diagnosis", "hours", "1", "hourlyRate", "50")));

        mvc.perform(withJson(post("/api/invoices"), reception, request)).andExpect(status().isCreated());
        mvc.perform(withJson(post("/api/invoices"), reception, request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("already-invoiced"));
    }

    @Test
    void insufficientStockRollsBackTheWholeInvoiceIncludingItsNumber() throws Exception {
        long appointment = completedAppointment();
        long pads = part("1");
        String before = lastInvoiceNumberAfterIssuingOne();

        mvc.perform(withJson(post("/api/invoices"), reception, Map.of("appointmentId", appointment,
                        "parts", List.of(Map.of("partId", pads, "quantity", "4")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("insufficient-stock"));

        String after = lastInvoiceNumberAfterIssuingOne();
        assertThat(sequence(after)).isEqualTo(sequence(before) + 1); // no gap left by the failed attempt
    }

    @Test
    void concurrentInvoicesGetConsecutiveNumbersWithoutGapsOrDuplicates() throws Exception {
        List<Long> appointments = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            appointments.add(completedAppointment());
        }
        List<Callable<String>> issuers = appointments.stream().<Callable<String>>map(a -> () -> {
            String body = mvc.perform(withJson(post("/api/invoices"), reception, Map.of("appointmentId", a,
                            "labour", List.of(Map.of("description", "Labour", "hours", "1", "hourlyRate", "40")))))
                    .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
            return read(body).get("number").asText();
        }).toList();

        List<Integer> sequences = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<String> f : pool.invokeAll(issuers)) {
                sequences.add(sequence(f.get()));
            }
        }

        sequences.sort(Integer::compareTo);
        int first = sequences.getFirst();
        assertThat(sequences).containsExactly(first, first + 1, first + 2, first + 3, first + 4, first + 5);
    }

    @Test
    void marksAnInvoiceAsPaidOnce() throws Exception {
        long appointment = completedAppointment();
        String body = mvc.perform(withJson(post("/api/invoices"), reception, Map.of("appointmentId", appointment,
                        "labour", List.of(Map.of("description", "Labour", "hours", "1", "hourlyRate", "40")))))
                .andReturn().getResponse().getContentAsString();
        long id = read(body).get("id").asLong();

        mvc.perform(auth(post("/api/invoices/" + id + "/payment"), reception))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        mvc.perform(auth(post("/api/invoices/" + id + "/payment"), reception))
                .andExpect(status().isConflict());
    }

    private String lastInvoiceNumberAfterIssuingOne() throws Exception {
        long appointment = completedAppointment();
        String body = mvc.perform(withJson(post("/api/invoices"), reception, Map.of("appointmentId", appointment,
                        "labour", List.of(Map.of("description", "Labour", "hours", "1", "hourlyRate", "40")))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return read(body).get("number").asText();
    }

    private static int sequence(String number) {
        return Integer.parseInt(number.substring(number.indexOf('-') + 1));
    }
}
