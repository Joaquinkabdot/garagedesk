package com.garagedesk.deliverynote.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garagedesk.common.UnprocessableException;
import com.garagedesk.deliverynote.extraction.ClaudeDeliveryNoteExtractor.ClaudeDeliveryNote;
import com.garagedesk.deliverynote.extraction.ClaudeDeliveryNoteExtractor.ClaudeDeliveryNote.Item;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The network call is not unit-tested; the mapping from Claude's structured output is. */
class ClaudeDeliveryNoteExtractorTest {

    @Test
    void mapsStructuredOutputToTheDomainAndNormalisesBlanks() {
        var output = new ClaudeDeliveryNote("Recambios La Mancha S.L.", "B-1356789 0", "AL-2026-00871", "2026-11-14",
                List.of(new Item("W712/75", " Filtro aceite ", new BigDecimal("10"), new BigDecimal("6.4")),
                        new Item("", "Escobilla 600mm", new BigDecimal("2"), new BigDecimal("9.15"))),
                List.of());

        ExtractedDeliveryNote note = ClaudeDeliveryNoteExtractor.toDomain(output);

        assertThat(note.supplierTaxId()).isEqualTo("B13567890");
        assertThat(note.noteDate()).isEqualTo(LocalDate.of(2026, 11, 14));
        assertThat(note.lines()).containsExactly(
                new ExtractedDeliveryNote.Line("W712/75", "Filtro aceite", new BigDecimal("10"), new BigDecimal("6.40")),
                new ExtractedDeliveryNote.Line(null, "Escobilla 600mm", new BigDecimal("2"), new BigDecimal("9.15")));
    }

    @Test
    void dropsImpossibleLinesWithAWarningAndToleratesABadDate() {
        var output = new ClaudeDeliveryNote("X", "", "", "14/11/2026",
                List.of(new Item("A", "Valid", BigDecimal.ONE, BigDecimal.TEN),
                        new Item("B", "Negative qty", new BigDecimal("-1"), BigDecimal.TEN)),
                List.of("Line 3 is blurred"));

        ExtractedDeliveryNote note = ClaudeDeliveryNoteExtractor.toDomain(output);

        assertThat(note.lines()).hasSize(1);
        assertThat(note.noteDate()).isNull();
        assertThat(note.supplierTaxId()).isNull();
        assertThat(note.warnings()).hasSize(2).first().isEqualTo("Line 3 is blurred");
    }

    @Test
    void failsWhenNothingUsableCameBack() {
        var output = new ClaudeDeliveryNote("X", "", "", "", List.of(), List.of());

        assertThatThrownBy(() -> ClaudeDeliveryNoteExtractor.toDomain(output))
                .isInstanceOf(UnprocessableException.class);
    }

    @Test
    void readsTextImagesAndPdfs() {
        var extractor = new ClaudeDeliveryNoteExtractor(null, "claude-opus-5-5");

        assertThat(extractor.name()).isEqualTo("claude:claude-opus-5-5");
        assertThat(extractor.supports(new DeliveryNoteSource("a.png", "image/png", new byte[0]))).isTrue();
        assertThat(extractor.supports(new DeliveryNoteSource("a.pdf", "application/pdf", new byte[0]))).isTrue();
        assertThat(extractor.supports(DeliveryNoteSource.ofText("x"))).isTrue();
        assertThat(extractor.supports(new DeliveryNoteSource("a.zip", "application/zip", new byte[0]))).isFalse();
    }
}
