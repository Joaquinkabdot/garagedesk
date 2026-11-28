package com.garagedesk.deliverynote.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garagedesk.common.UnprocessableException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RuleBasedDeliveryNoteExtractorTest {

    private final RuleBasedDeliveryNoteExtractor extractor = new RuleBasedDeliveryNoteExtractor();

    static String sample() throws IOException {
        try (InputStream in = RuleBasedDeliveryNoteExtractorTest.class
                .getResourceAsStream("/samples/albaran-recambios-la-mancha.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void readsHeaderAndEveryItemLineOfATypicalAlbaran() throws IOException {
        ExtractedDeliveryNote note = extractor.extract(DeliveryNoteSource.ofText(sample()));

        assertThat(note.supplierName()).isEqualTo("RECAMBIOS LA MANCHA S.L.");
        assertThat(note.supplierTaxId()).isEqualTo("B13567890");
        assertThat(note.noteNumber()).isEqualTo("AL-2026-00871");
        assertThat(note.noteDate()).isEqualTo(LocalDate.of(2026, 11, 14));
        assertThat(note.lines()).hasSize(5);
        assertThat(note.lines().getFirst()).isEqualTo(new ExtractedDeliveryNote.Line(
                "W712/75", "Filtro aceite Mann W 712/75", new BigDecimal("10"), new BigDecimal("6.40")));
        assertThat(note.lines().get(2).description()).isEqualTo("Aceite Castrol Edge 5W-30 C3 5L");
        assertThat(note.warnings()).isEmpty();
    }

    @Test
    void warnsWhenALineAmountDoesNotMatchQuantityTimesPrice() {
        String text = """
                ACME RECAMBIOS
                CIF: B12345674  Nº Albarán: 4471  Fecha: 02/03/2026
                FLT-1      Filtro habitáculo       3      7,00      22,00
                """;
        ExtractedDeliveryNote note = extractor.extract(DeliveryNoteSource.ofText(text));

        assertThat(note.lines()).hasSize(1);
        assertThat(note.warnings()).singleElement().asString().contains("21.00").contains("22");
    }

    @Test
    void warnsWhenLinesDoNotAddUpToTheTaxableBase() {
        String text = """
                ACME RECAMBIOS
                CIF: B12345674
                Albarán nº 4471
                Fecha: 02/03/2026
                FLT-1      Filtro habitáculo       3      7,00
                BASE IMPONIBLE: 50,00
                """;
        ExtractedDeliveryNote note = extractor.extract(DeliveryNoteSource.ofText(text));

        assertThat(note.noteNumber()).isEqualTo("4471");
        assertThat(note.warnings()).anyMatch(w -> w.contains("taxable base"));
    }

    @Test
    void acceptsSemicolonSeparatedExportsWithThousandSeparators() {
        String text = """
                Distribuciones Norte
                REF;DESCRIPCION;CANT;PRECIO
                KIT-DIST-01;Kit distribución completo;1;1.249,90
                ;Líquido de frenos DOT4 1L;12;5,15
                """;
        ExtractedDeliveryNote note = extractor.extract(DeliveryNoteSource.ofText(text));

        assertThat(note.lines()).extracting(ExtractedDeliveryNote.Line::unitPrice)
                .containsExactly(new BigDecimal("1249.90"), new BigDecimal("5.15"));
        assertThat(note.lines().get(1).supplierSku()).isNull();
        assertThat(note.warnings()).contains("Supplier tax id (CIF) not found", "Delivery note number not found",
                "Delivery note date not found");
    }

    @Test
    void rejectsTextWithoutItemLines() {
        assertThatThrownBy(() -> extractor.extract(DeliveryNoteSource.ofText("Hola, adjunto el albarán.")))
                .isInstanceOf(UnprocessableException.class)
                .hasMessageContaining("No item lines");
    }

    @Test
    void refusesImagesAndExplainsHowToEnableThem() {
        var photo = new DeliveryNoteSource("albaran.jpg", "image/jpeg", new byte[] {1, 2, 3});

        assertThat(extractor.supports(photo)).isFalse();
        assertThatThrownBy(() -> extractor.extract(photo))
                .isInstanceOf(UnprocessableException.class)
                .hasMessageContaining("ANTHROPIC_API_KEY");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "6,40     | 6.40",
            "1.234,50 | 1234.50",
            "1234.50  | 1234.50",
            "12       | 12",
            "1.000.000 | 1000000"})
    void parsesSpanishAndPlainNumbers(String raw, String expected) {
        assertThat(SpanishNumbers.parse(raw)).isEqualByComparingTo(expected);
    }
}
