package com.garagedesk.deliverynote;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class DeliveryNoteDtos {

    private DeliveryNoteDtos() {
    }

    public record TextUpload(@NotBlank @Size(max = 50_000) String text) {
    }

    /** {@code partId = null} clears the match, so a new catalogue part is created on confirmation. */
    public record LineAssignment(Long partId) {
    }

    public record LineView(Long id, int position, String supplierSku, String description, BigDecimal quantity,
                           BigDecimal unitPrice, Long matchedPartId, String matchedPartSku, String matchedPartName,
                           MatchMethod matchMethod, BigDecimal matchConfidence) {

        static LineView of(DeliveryNoteLine l) {
            var p = l.getMatchedPart();
            return new LineView(l.getId(), l.getPosition(), l.getSupplierSku(), l.getDescription(), l.getQuantity(),
                    l.getUnitPrice(), p == null ? null : p.getId(), p == null ? null : p.getSku(),
                    p == null ? null : p.getName(), l.getMatchMethod(), l.getMatchConfidence());
        }
    }

    public record DeliveryNoteView(Long id, String supplierName, String supplierTaxId, String noteNumber,
                                   LocalDate noteDate, DeliveryNoteStatus status, String extractionProvider,
                                   String sourceFilename, List<String> warnings, Instant createdAt,
                                   Instant confirmedAt, String confirmedBy, List<LineView> lines) {

        static DeliveryNoteView of(DeliveryNote n) {
            return new DeliveryNoteView(n.getId(), n.getSupplierName(), n.getSupplierTaxId(), n.getNoteNumber(),
                    n.getNoteDate(), n.getStatus(), n.getExtractionProvider(), n.getSourceFilename(),
                    n.getWarnings(), n.getCreatedAt(), n.getConfirmedAt(), n.getConfirmedBy(),
                    n.getLines().stream().map(LineView::of).toList());
        }
    }

    public record DeliveryNoteSummary(Long id, String supplierName, String noteNumber, LocalDate noteDate,
                                      DeliveryNoteStatus status, String extractionProvider, Instant createdAt) {

        static DeliveryNoteSummary of(DeliveryNote n) {
            return new DeliveryNoteSummary(n.getId(), n.getSupplierName(), n.getNoteNumber(), n.getNoteDate(),
                    n.getStatus(), n.getExtractionProvider(), n.getCreatedAt());
        }
    }

    public record AiStatus(String provider, boolean readsImagesAndPdfs) {
    }
}
