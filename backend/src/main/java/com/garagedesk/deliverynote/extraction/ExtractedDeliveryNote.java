package com.garagedesk.deliverynote.extraction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What an extractor read from a supplier delivery note (albarán), before it is matched against the
 * parts catalogue. Every field except the lines may be missing; problems are reported as warnings
 * instead of failing, because a person reviews the draft before anything touches stock.
 */
public record ExtractedDeliveryNote(
        String supplierName,
        String supplierTaxId,
        String noteNumber,
        LocalDate noteDate,
        List<Line> lines,
        List<String> warnings) {

    public ExtractedDeliveryNote {
        lines = List.copyOf(lines);
        warnings = List.copyOf(warnings);
    }

    public record Line(String supplierSku, String description, BigDecimal quantity, BigDecimal unitPrice) {
    }
}
