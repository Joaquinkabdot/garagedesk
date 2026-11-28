package com.garagedesk.invoice;

/** Invoice numbers restart every fiscal year and must have no gaps: 2026-0001, 2026-0002... */
public record InvoiceNumber(int year, int sequence) {

    public InvoiceNumber {
        if (sequence < 1) {
            throw new IllegalArgumentException("sequence starts at 1");
        }
    }

    public String formatted() {
        return "%d-%04d".formatted(year, sequence);
    }
}
