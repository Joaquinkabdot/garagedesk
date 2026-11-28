package com.garagedesk.deliverynote.extraction;

import java.math.BigDecimal;

/** Parses amounts written the Spanish way ("1.234,50") as well as plain "1234.50". */
final class SpanishNumbers {

    private SpanishNumbers() {
    }

    static BigDecimal parse(String raw) {
        String s = raw.trim().replace("€", "").replace(" ", "");
        if (s.contains(",")) {
            // Comma is the decimal separator; dots are thousands separators.
            s = s.replace(".", "").replace(',', '.');
        } else if (s.chars().filter(c -> c == '.').count() > 1) {
            s = s.replace(".", "");
        }
        return new BigDecimal(s);
    }
}
