package com.garagedesk.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class InvoiceCalculatorTest {

    private static final BigDecimal VAT = new BigDecimal("0.21");

    record Line(BigDecimal quantity, BigDecimal unitPrice) implements InvoiceCalculator.Priced {
        static Line of(String qty, String price) {
            return new Line(new BigDecimal(qty), new BigDecimal(price));
        }
    }

    @Test
    void roundsEachLineThenAppliesVatOnTheSubtotal() {
        var totals = InvoiceCalculator.compute(List.of(
                Line.of("1.5", "48.00"),     // labour: 72.00
                Line.of("1", "11.50"),       // filter
                Line.of("0.333", "64.00")),  // 21.312 -> 21.31
                VAT);

        assertThat(totals.subtotal()).isEqualByComparingTo("104.81");
        assertThat(totals.vatAmount()).isEqualByComparingTo("22.01"); // 22.0101
        assertThat(totals.total()).isEqualByComparingTo("126.82");
    }

    @Test
    void halfCentsRoundUp() {
        var totals = InvoiceCalculator.compute(List.of(Line.of("1", "0.50")), VAT); // VAT 0.105

        assertThat(totals.vatAmount()).isEqualByComparingTo("0.11");
        assertThat(totals.total()).isEqualByComparingTo("0.61");
    }

    @Test
    void emptyInvoiceIsZero() {
        var totals = InvoiceCalculator.compute(List.of(), VAT);

        assertThat(totals.total()).isEqualByComparingTo("0.00");
        assertThat(totals.total().scale()).isEqualTo(2);
    }

    @Test
    void rejectsNonsenseVatRates() {
        assertThatThrownBy(() -> InvoiceCalculator.compute(List.of(), new BigDecimal("21")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void invoiceNumbersAreZeroPaddedPerYear() {
        assertThat(new InvoiceNumber(2026, 7).formatted()).isEqualTo("2026-0007");
        assertThat(new InvoiceNumber(2026, 12345).formatted()).isEqualTo("2026-12345");
    }
}
