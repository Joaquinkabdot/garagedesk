package com.garagedesk.deliverynote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.garagedesk.auth.Role;
import com.garagedesk.support.IntegrationTest;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class DeliveryNoteIntegrationTest extends IntegrationTest {

    private String reception;

    @BeforeEach
    void login() throws Exception {
        reception = tokenFor(Role.RECEPTION);
    }

    /** The sample albarán, with the supplier and note number made unique for this test. */
    private String sample() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/samples/albaran-recambios-la-mancha.txt")) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return text.replace("AL-2026-00871", "AL-2026-" + unique());
        }
    }

    private long createPart(String sku, String name) throws Exception {
        String body = mvc.perform(withJson(post("/api/parts"), reception, Map.of("sku", sku, "name", name,
                        "unitCost", "1.00", "salePrice", "2.00", "minStock", "0")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return read(body).get("id").asLong();
    }

    @Test
    void uploadMatchReviewAndConfirmBooksTheNoteIntoStock() throws Exception {
        // References and descriptions carry a unique marker so other tests' parts cannot interfere.
        int n = unique();
        long filter = createPart("FLT-" + n, "Filtro de aceite Mann W712/75");
        long pads = createPart("PADS-" + n, "Pastillas de freno delanteras Bosch Z" + n);
        long wrongMatch = createPart("PADS2-" + n, "Pastillas de freno traseras Bosch Z" + n);
        String text = """
                RECAMBIOS LA MANCHA S.L.
                CIF: B13567890
                Nº Albarán: AL-T%1$d  Fecha: 20/11/2026
                FLT-%1$d          Filtro aceite Mann W 712/75          10     6,40     64,00
                P85020-%1$d       Pastillas freno del. Bosch Z%1$d       4    28,90    115,60
                TPC-%1$d          Tapacubos universales 15 pulgadas     2     9,15     18,30
                BASE IMPONIBLE: 197,90
                """.formatted(n);

        String body = mvc.perform(multipart("/api/delivery-notes")
                        .file(new MockMultipartFile("file", "albaran.txt", "text/plain",
                                text.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", "Bearer " + reception))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.extractionProvider").value("rule-based"))
                .andExpect(jsonPath("$.supplierTaxId").value("B13567890"))
                .andExpect(jsonPath("$.warnings.length()").value(0))
                .andExpect(jsonPath("$.lines.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        JsonNode note = read(body);
        long noteId = note.get("id").asLong();
        JsonNode lines = note.get("lines");
        assertThat(lines.get(0).get("matchMethod").asText()).isEqualTo("SKU");
        assertThat(lines.get(0).get("matchedPartId").asLong()).isEqualTo(filter);
        assertThat(lines.get(1).get("matchMethod").asText()).isEqualTo("NAME");
        assertThat(lines.get(1).get("matchedPartId").asLong()).isEqualTo(pads);
        assertThat(lines.get(2).get("matchMethod").asText()).isEqualTo("NONE");

        // Review: the reviewer re-links the pads line by hand (to the other part, then back).
        long padsLine = lines.get(1).get("id").asLong();
        mvc.perform(withJson(put("/api/delivery-notes/" + noteId + "/lines/" + padsLine), reception,
                        Map.of("partId", wrongMatch)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[1].matchMethod").value("MANUAL"));
        mvc.perform(withJson(put("/api/delivery-notes/" + noteId + "/lines/" + padsLine), reception,
                        Map.of("partId", pads)))
                .andExpect(status().isOk());

        mvc.perform(auth(post("/api/delivery-notes/" + noteId + "/confirm"), reception))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.confirmedBy").value(org.hamcrest.Matchers.startsWith("reception")));

        mvc.perform(auth(get("/api/parts/" + filter), reception))
                .andExpect(jsonPath("$.stockQuantity").value(10.0))
                .andExpect(jsonPath("$.unitCost").value(6.40));
        mvc.perform(auth(get("/api/parts/" + pads), reception))
                .andExpect(jsonPath("$.stockQuantity").value(4.0));
        mvc.perform(auth(get("/api/parts/" + wrongMatch), reception))
                .andExpect(jsonPath("$.stockQuantity").value(0.0));
        // The unmatched line became a catalogue part priced with the default 35 % markup.
        mvc.perform(auth(get("/api/parts?q=TPC-" + n), reception))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Tapacubos universales 15 pulgadas"))
                .andExpect(jsonPath("$.items[0].salePrice").value(12.35))
                .andExpect(jsonPath("$.items[0].stockQuantity").value(2.0));
    }

    @Test
    void clearingAMatchCreatesASeparatePartOnConfirmation() throws Exception {
        int n = unique();
        long existing = createPart("CLR-" + n, "Bujía NGK");
        String text = "CLR-%d;Bujía NGK BKR6E;8;3,10".formatted(n);
        JsonNode note = read(mvc.perform(withJson(post("/api/delivery-notes/text"), reception, Map.of("text", text)))
                .andExpect(jsonPath("$.lines[0].matchMethod").value("SKU"))
                .andReturn().getResponse().getContentAsString());
        Map<String, Object> clear = new HashMap<>();
        clear.put("partId", null);

        mvc.perform(withJson(put("/api/delivery-notes/" + note.get("id").asLong() + "/lines/"
                        + note.get("lines").get(0).get("id").asLong()), reception, clear))
                .andExpect(jsonPath("$.lines[0].matchMethod").value("NONE"));
        mvc.perform(auth(post("/api/delivery-notes/" + note.get("id").asLong() + "/confirm"), reception))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].matchedPartSku").value("DN" + note.get("id").asLong() + "-1"));
        mvc.perform(auth(get("/api/parts/" + existing), reception))
                .andExpect(jsonPath("$.stockQuantity").value(0.0));
    }

    @Test
    void theSameSupplierNoteCannotBeBookedTwice() throws Exception {
        String text = sample();
        long first = read(mvc.perform(withJson(post("/api/delivery-notes/text"), reception, Map.of("text", text)))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();
        long second = read(mvc.perform(withJson(post("/api/delivery-notes/text"), reception, Map.of("text", text)))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(auth(post("/api/delivery-notes/" + first + "/confirm"), reception)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/delivery-notes/" + second + "/confirm"), reception))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("duplicate-delivery-note"));
        mvc.perform(auth(post("/api/delivery-notes/" + first + "/confirm"), reception))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("already-confirmed"));
    }

    @Test
    void photosNeedTheAiProviderAndUnreadableTextIsA422() throws Exception {
        mvc.perform(multipart("/api/delivery-notes")
                        .file(new MockMultipartFile("file", "albaran.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                        .header("Authorization", "Bearer " + reception))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("ANTHROPIC_API_KEY")));
        mvc.perform(withJson(post("/api/delivery-notes/text"), reception, Map.of("text", "nothing to see")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(auth(get("/api/delivery-notes/ai-status"), reception))
                .andExpect(jsonPath("$.provider").value("rule-based"))
                .andExpect(jsonPath("$.readsImagesAndPdfs").value(false));
    }

    @Test
    void draftsCanBeDiscardedButConfirmedNotesCannot() throws Exception {
        long id = read(mvc.perform(withJson(post("/api/delivery-notes/text"), reception, Map.of("text", sample())))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(auth(delete("/api/delivery-notes/" + id), reception)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/delivery-notes/" + id), reception)).andExpect(status().isNotFound());
    }

    @Test
    void mechanicsCannotReceiveStock() throws Exception {
        String mechanic = tokenFor(Role.MECHANIC);
        mvc.perform(withJson(post("/api/delivery-notes/text"), mechanic, Map.of("text", sample())))
                .andExpect(status().isForbidden());
    }
}
